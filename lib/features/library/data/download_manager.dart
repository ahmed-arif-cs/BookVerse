import 'dart:async';
import 'dart:convert';
import 'dart:io';

import 'package:crypto/crypto.dart';
import 'package:dio/dio.dart';
import 'package:flutter/foundation.dart';

import '../../../core/logging/app_logger.dart';
import '../../catalogue/domain/book.dart';
import 'app_database.dart';
import 'book_file_validator.dart';
import 'library_repository.dart';

const int _maximumResponseBytes = maximumBookFileBytes;

enum DownloadStatus {
  queued,
  downloading,
  paused,
  failed,
  completed,
  cancelled,
}

class DownloadStateMachine {
  static const Map<DownloadStatus, Set<DownloadStatus>> _transitions =
      <DownloadStatus, Set<DownloadStatus>>{
        DownloadStatus.queued: <DownloadStatus>{
          DownloadStatus.downloading,
          DownloadStatus.failed,
          DownloadStatus.cancelled,
        },
        DownloadStatus.downloading: <DownloadStatus>{
          DownloadStatus.paused,
          DownloadStatus.failed,
          DownloadStatus.completed,
          DownloadStatus.cancelled,
        },
        DownloadStatus.paused: <DownloadStatus>{
          DownloadStatus.downloading,
          DownloadStatus.failed,
          DownloadStatus.cancelled,
        },
        DownloadStatus.failed: <DownloadStatus>{
          DownloadStatus.queued,
          DownloadStatus.downloading,
          DownloadStatus.cancelled,
        },
        DownloadStatus.completed: <DownloadStatus>{DownloadStatus.cancelled},
        DownloadStatus.cancelled: <DownloadStatus>{DownloadStatus.queued},
      };

  static bool canTransition(DownloadStatus from, DownloadStatus to) =>
      _transitions[from]?.contains(to) ?? false;
}

class DownloadManager {
  DownloadManager({
    required this.repository,
    required this.storageDirectory,
    Dio? dio,
    this.validator = const BookFileValidator(),
  }) : _dio = dio ?? Dio();

  final LibraryRepository repository;
  final Directory storageDirectory;
  final Dio _dio;
  final BookFileValidator validator;
  final Map<String, CancelToken> _active = <String, CancelToken>{};
  final Map<String, Completer<void>> _finished = <String, Completer<void>>{};
  final Set<String> _pauseRequested = <String>{};
  final Set<String> _cancelRequested = <String>{};

  Future<void> download(Book book, {ValueChanged<double>? onProgress}) async {
    try {
      await _downloadBook(book, onProgress: onProgress);
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not initialize download for ${book.id}',
        error: error,
        stackTrace: stackTrace,
      );
      try {
        await repository.cacheBook(book);
        await _fail(
          book,
          'The download could not be prepared in private storage.',
        );
      } catch (persistError, persistStackTrace) {
        appLogger.e(
          'Could not persist download failure for ${book.id}',
          error: persistError,
          stackTrace: persistStackTrace,
        );
      }
    }
  }

  Future<void> _downloadBook(
    Book book, {
    ValueChanged<double>? onProgress,
  }) async {
    await repository.cacheBook(book);
    final Download? existing = await repository.getDownload(book.id);
    if (existing?.status == DownloadStatus.completed.name &&
        existing?.path != null &&
        await File(existing!.path!).exists()) {
      return;
    }
    if (_active.containsKey(book.id)) return;

    final Uri? uri = Uri.tryParse(book.fileUrl);
    if (uri == null || uri.scheme != 'https' || uri.host.isEmpty) {
      await _fail(book, 'Only HTTPS book sources are allowed.');
      return;
    }
    await storageDirectory.create(recursive: true);
    final String extension = switch (book.format) {
      BookFormat.epub => '.epub',
      BookFormat.pdf => '.pdf',
      BookFormat.cbz => '.cbz',
    };
    final String safeId = sha256.convert(utf8.encode(book.id)).toString();
    final File finalFile = File('${storageDirectory.path}/$safeId$extension');
    final File partialFile = File(
      '${storageDirectory.path}/$safeId$extension.part',
    );
    final CancelToken token = CancelToken();
    _active[book.id] = token;
    _finished[book.id] = Completer<void>();

    try {
      await repository.saveDownload(
        bookId: book.id,
        status: DownloadStatus.queued.name,
        sizeBytes: await _existingLength(partialFile),
      );
      final int existingBytes = await _existingLength(partialFile);
      final double initialProgress = book.fileSizeBytes == 0
          ? 0
          : (existingBytes / book.fileSizeBytes).clamp(0, 1);
      await repository.saveDownload(
        bookId: book.id,
        status: DownloadStatus.downloading.name,
        sizeBytes: existingBytes,
        progress: initialProgress,
      );
      onProgress?.call(initialProgress);
      final Map<String, Object> headers = <String, Object>{};
      if (existingBytes > 0) headers['Range'] = 'bytes=$existingBytes-';
      final Response<ResponseBody> response = await _dio.get<ResponseBody>(
        uri.toString(),
        cancelToken: token,
        options: Options(
          responseType: ResponseType.stream,
          headers: headers,
          receiveTimeout: const Duration(seconds: 45),
          validateStatus: (int? status) => status == 200 || status == 206,
        ),
      );
      final int status = response.statusCode ?? 0;
      final bool append = existingBytes > 0 && status == 206;
      if (status == 206 && !append) {
        throw const FileValidationException(
          'The server returned an invalid partial response.',
        );
      }
      if (append && !_rangeStartsAt(response.headers, existingBytes)) {
        throw const FileValidationException(
          'The server returned an invalid resume range.',
        );
      }
      _validateContentType(response.headers, book.format);
      final int? responseLength = int.tryParse(
        response.headers.value(Headers.contentLengthHeader) ?? '',
      );
      if (responseLength != null &&
          responseLength + (append ? existingBytes : 0) >
              _maximumResponseBytes) {
        throw const FileValidationException(
          'The book exceeds the 100 MiB limit.',
        );
      }

      final IOSink sink = partialFile.openWrite(
        mode: append ? FileMode.append : FileMode.write,
      );
      int receivedBytes = append ? existingBytes : 0;
      try {
        await for (final List<int> chunk in response.data!.stream) {
          receivedBytes += chunk.length;
          if (receivedBytes > _maximumResponseBytes) {
            throw const FileValidationException(
              'The book exceeds the 100 MiB limit.',
            );
          }
          sink.add(chunk);
          final double progress = book.fileSizeBytes <= 0
              ? 0
              : (receivedBytes / book.fileSizeBytes).clamp(0, 1);
          await repository.saveDownload(
            bookId: book.id,
            status: DownloadStatus.downloading.name,
            sizeBytes: receivedBytes,
            progress: progress,
          );
          onProgress?.call(progress);
        }
      } finally {
        await sink.flush();
        await sink.close();
      }
      if (book.fileSizeBytes > 0 && receivedBytes != book.fileSizeBytes) {
        throw const FileValidationException(
          'The downloaded size does not match the catalogue.',
        );
      }
      final String checksum = await validator.validateFile(partialFile, book);
      await partialFile.rename(finalFile.path);
      await repository.saveDownload(
        bookId: book.id,
        status: DownloadStatus.completed.name,
        path: finalFile.path,
        sizeBytes: receivedBytes,
        checksum: checksum,
        progress: 1,
      );
      onProgress?.call(1);
    } on DioException catch (error) {
      if (CancelToken.isCancel(error)) {
        if (_pauseRequested.remove(book.id)) {
          await repository.saveDownload(
            bookId: book.id,
            status: DownloadStatus.paused.name,
            sizeBytes: await _existingLength(partialFile),
          );
        } else if (_cancelRequested.remove(book.id)) {
          await _deleteIfExists(partialFile);
          await repository.saveDownload(
            bookId: book.id,
            status: DownloadStatus.cancelled.name,
          );
        } else {
          await _fail(book, 'Download was interrupted. Retry to continue.');
        }
      } else {
        await _fail(book, 'Download failed. Check your connection and retry.');
      }
    } on FileValidationException catch (error) {
      appLogger.e('Rejected download for ${book.id}: ${error.reason}');
      await _deleteIfExists(partialFile);
      await _deleteIfExists(finalFile);
      await _fail(book, error.reason);
    } on FileSystemException catch (error) {
      appLogger.e('File storage error for ${book.id}', error: error);
      await _fail(book, 'The book could not be saved to private storage.');
    } catch (error, stackTrace) {
      appLogger.e(
        'Unexpected download error for ${book.id}',
        error: error,
        stackTrace: stackTrace,
      );
      await _fail(book, 'The download could not be completed. Retry later.');
    } finally {
      _active.remove(book.id);
      _pauseRequested.remove(book.id);
      _cancelRequested.remove(book.id);
      _finished.remove(book.id)?.complete();
    }
  }

  Future<int> getDownloadedSize() async {
    if (!await storageDirectory.exists()) return 0;
    int total = 0;
    await for (final FileSystemEntity entity in storageDirectory.list()) {
      if (entity is! File || entity.path.endsWith('.part')) continue;
      try {
        total += await entity.length();
      } on FileSystemException catch (error) {
        appLogger.e('Could not read a downloaded file size', error: error);
      }
    }
    return total;
  }

  Future<void> clearDownloads() async {
    final List<String> activeIds = _active.keys.toList(growable: false);
    for (final String bookId in activeIds) {
      _cancelRequested.add(bookId);
      _active[bookId]?.cancel('cancelled');
    }
    await Future.wait<void>(
      activeIds.map(
        (String bookId) => _finished[bookId]?.future ?? Future<void>.value(),
      ),
    );
    try {
      if (await storageDirectory.exists()) {
        await for (final FileSystemEntity entity in storageDirectory.list()) {
          if (entity is File) await entity.delete();
        }
      }
      await repository.clearDownloads();
    } on FileSystemException catch (error) {
      appLogger.e('Could not clear downloaded books', error: error);
      rethrow;
    }
  }

  Future<void> pause(String bookId) async {
    _pauseRequested.add(bookId);
    _active[bookId]?.cancel('paused');
    await _finished[bookId]?.future;
  }

  Future<void> cancel(String bookId) async {
    _cancelRequested.add(bookId);
    _active[bookId]?.cancel('cancelled');
    await _finished[bookId]?.future;
    final Download? record = await repository.getDownload(bookId);
    if (record?.path != null) await _deleteIfExists(File(record!.path!));
    final String safeId = sha256.convert(utf8.encode(bookId)).toString();
    for (final BookFormat format in BookFormat.values) {
      final String extension = '.${format.name}';
      await _deleteIfExists(
        File('${storageDirectory.path}/$safeId$extension.part'),
      );
    }
    if (_active[bookId] == null) {
      await repository.saveDownload(
        bookId: bookId,
        status: DownloadStatus.cancelled.name,
      );
    }
  }

  Future<void> delete(String bookId) async {
    await cancel(bookId);
    final Download? record = await repository.getDownload(bookId);
    if (record?.path != null) await _deleteIfExists(File(record!.path!));
    await repository.saveDownload(
      bookId: bookId,
      status: DownloadStatus.cancelled.name,
    );
  }

  Future<void> _fail(Book book, String reason) async {
    appLogger.e('Download failed for ${book.id}: $reason');
    await repository.saveDownload(
      bookId: book.id,
      status: DownloadStatus.failed.name,
      sizeBytes: 0,
      error: reason,
    );
  }

  Future<int> _existingLength(File file) async {
    try {
      return await file.length();
    } on FileSystemException {
      return 0;
    }
  }

  Future<void> _deleteIfExists(File file) async {
    try {
      if (await file.exists()) await file.delete();
    } on FileSystemException catch (error) {
      appLogger.e('Could not remove unsafe or partial download', error: error);
    }
  }

  bool _rangeStartsAt(Headers headers, int expectedStart) {
    final String? range = headers.value('content-range');
    return range != null && range.startsWith('bytes $expectedStart-');
  }

  void _validateContentType(Headers headers, BookFormat format) {
    final String? contentType = headers
        .value(Headers.contentTypeHeader)
        ?.split(';')
        .first
        .trim()
        .toLowerCase();
    if (contentType == null || contentType == 'application/octet-stream') {
      return;
    }
    final Set<String> allowed = switch (format) {
      BookFormat.epub => <String>{'application/epub+zip', 'application/zip'},
      BookFormat.pdf => <String>{'application/pdf'},
      BookFormat.cbz => <String>{
        'application/vnd.comicbook+zip',
        'application/zip',
      },
    };
    if (!allowed.contains(contentType)) {
      throw const FileValidationException(
        'The server returned an unexpected file type.',
      );
    }
  }
}
