import 'dart:convert';
import 'dart:io';
import 'dart:isolate';
import 'dart:typed_data';

import 'package:crypto/crypto.dart';

import '../../catalogue/domain/book.dart';

const int maximumBookFileBytes = 100 * 1024 * 1024;
const int maximumArchiveEntries = 10000;
const int maximumArchiveUncompressedBytes = 500 * 1024 * 1024;
const int maximumArchiveCompressionRatio = 100;
const int maximumComicPageBytes = 25 * 1024 * 1024;

class ValidatedCbzPage {
  const ValidatedCbzPage({
    required this.name,
    required this.compressionMethod,
    required this.compressedSize,
    required this.uncompressedSize,
    required this.localHeaderOffset,
  });

  final String name;
  final int compressionMethod;
  final int compressedSize;
  final int uncompressedSize;
  final int localHeaderOffset;
}

class FileValidationException implements Exception {
  const FileValidationException(this.reason);

  final String reason;

  @override
  String toString() => reason;
}

class BookFileValidator {
  const BookFileValidator();

  Future<String> validateFile(File file, Book book) async {
    try {
      final int length = await file.length();
      if (length > maximumBookFileBytes) {
        throw const FileValidationException(
          'The book exceeds the 100 MiB limit.',
        );
      }
      final Uint8List bytes = await file.readAsBytes();
      return validateBytes(bytes, book);
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The downloaded file could not be read: ${error.message}',
      );
    }
  }

  Future<List<ValidatedCbzPage>> validateAndIndexCbz(
    File file,
    Book book,
  ) async {
    if (book.format != BookFormat.cbz) {
      throw const FileValidationException('This book is not a CBZ archive.');
    }
    try {
      final int length = await file.length();
      if (length > maximumBookFileBytes) {
        throw const FileValidationException(
          'The book exceeds the 100 MiB limit.',
        );
      }
      final Uint8List bytes = await file.readAsBytes();
      final List<ValidatedCbzPage> pages = await Isolate.run(
        () => _indexCbzBytes(bytes, book.toJson()),
      );
      if (pages.isEmpty) {
        throw const FileValidationException(
          'The CBZ archive contains no supported images.',
        );
      }
      return pages;
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The comic archive could not be read: ${error.message}',
      );
    }
  }

  String validateBytes(Uint8List bytes, Book book) {
    if (book.fileSizeBytes > maximumBookFileBytes ||
        bytes.length > maximumBookFileBytes) {
      throw const FileValidationException(
        'The book exceeds the 100 MiB limit.',
      );
    }
    if (bytes.isEmpty) {
      throw const FileValidationException('The downloaded file is empty.');
    }
    final Uri? uri = Uri.tryParse(book.fileUrl);
    if (uri == null || uri.scheme != 'https' || uri.host.isEmpty) {
      throw const FileValidationException(
        'Only HTTPS book sources are allowed.',
      );
    }
    final String expectedExtension = switch (book.format) {
      BookFormat.epub => '.epub',
      BookFormat.pdf => '.pdf',
      BookFormat.cbz => '.cbz',
    };
    if (!uri.path.toLowerCase().endsWith(expectedExtension)) {
      throw FileValidationException(
        'The source file extension must be $expectedExtension.',
      );
    }
    if (book.checksum.length != 64 ||
        !RegExp(r'^[a-fA-F0-9]{64}$').hasMatch(book.checksum)) {
      throw const FileValidationException(
        'The catalogue SHA-256 checksum is invalid.',
      );
    }

    switch (book.format) {
      case BookFormat.pdf:
        if (!_startsWith(bytes, const <int>[0x25, 0x50, 0x44, 0x46, 0x2d])) {
          throw const FileValidationException(
            'The file does not have a valid PDF header.',
          );
        }
      case BookFormat.epub:
        final _ZipArchive archive = _inspectZip(bytes);
        if (archive.entries.isEmpty ||
            archive.entries.first.name != 'mimetype' ||
            archive.entries.first.compressionMethod != 0 ||
            archive.entries.first.uncompressedSize != 20 ||
            utf8.decode(
                  _readStoredEntry(bytes, archive.entries.first),
                  allowMalformed: true,
                ) !=
                'application/epub+zip') {
          throw const FileValidationException(
            'The EPUB mimetype entry is missing or invalid.',
          );
        }
      case BookFormat.cbz:
        final _ZipArchive archive = _inspectZip(bytes);
        final bool hasImage = archive.entries.any(
          (_ZipEntry entry) => _isSupportedComicImage(entry.name),
        );
        if (!hasImage) {
          throw const FileValidationException(
            'The CBZ archive contains no supported images.',
          );
        }
    }

    final String digest = sha256.convert(bytes).toString();
    if (digest.toLowerCase() != book.checksum.toLowerCase()) {
      throw const FileValidationException(
        'The SHA-256 checksum does not match the catalogue.',
      );
    }
    return digest;
  }
}

List<ValidatedCbzPage> _indexCbzBytes(
  Uint8List bytes,
  Map<String, Object?> bookJson,
) {
  const BookFileValidator validator = BookFileValidator();
  validator.validateBytes(bytes, Book.fromJson(bookJson));
  final _ZipArchive archive = _inspectZip(bytes);
  return archive.entries
      .where((_ZipEntry entry) => _isSupportedComicImage(entry.name))
      .map((_ZipEntry entry) {
        if (entry.compressedSize > maximumComicPageBytes ||
            entry.uncompressedSize > maximumComicPageBytes) {
          throw const FileValidationException(
            'A comic page exceeds the 25 MiB page limit.',
          );
        }
        return ValidatedCbzPage(
          name: entry.name,
          compressionMethod: entry.compressionMethod,
          compressedSize: entry.compressedSize,
          uncompressedSize: entry.uncompressedSize,
          localHeaderOffset: entry.localHeaderOffset,
        );
      })
      .toList(growable: false);
}

bool _isSupportedComicImage(String name) {
  final String lowerName = name.toLowerCase();
  return const <String>[
    '.jpg',
    '.jpeg',
    '.png',
    '.webp',
  ].any(lowerName.endsWith);
}

bool _startsWith(Uint8List bytes, List<int> prefix) {
  if (bytes.length < prefix.length) return false;
  for (int index = 0; index < prefix.length; index++) {
    if (bytes[index] != prefix[index]) return false;
  }
  return true;
}

class _ZipEntry {
  const _ZipEntry({
    required this.name,
    required this.compressionMethod,
    required this.compressedSize,
    required this.uncompressedSize,
    required this.localHeaderOffset,
  });

  final String name;
  final int compressionMethod;
  final int compressedSize;
  final int uncompressedSize;
  final int localHeaderOffset;
}

class _ZipArchive {
  const _ZipArchive(this.entries);

  final List<_ZipEntry> entries;
}

_ZipArchive _inspectZip(Uint8List bytes) {
  final ByteData data = ByteData.sublistView(bytes);
  final int minimumEndRecord = bytes.length - 22 - 65535;
  int endRecord = -1;
  for (
    int offset = bytes.length - 22;
    offset >= minimumEndRecord && offset >= 0;
    offset--
  ) {
    if (data.getUint32(offset, Endian.little) == 0x06054b50) {
      endRecord = offset;
      break;
    }
  }
  if (endRecord < 0) {
    throw const FileValidationException(
      'The archive directory is missing or malformed.',
    );
  }
  final int diskNumber = data.getUint16(endRecord + 4, Endian.little);
  final int directoryDisk = data.getUint16(endRecord + 6, Endian.little);
  final int entriesOnDisk = data.getUint16(endRecord + 8, Endian.little);
  final int entryCount = data.getUint16(endRecord + 10, Endian.little);
  final int directorySize = data.getUint32(endRecord + 12, Endian.little);
  final int directoryOffset = data.getUint32(endRecord + 16, Endian.little);
  if (diskNumber != 0 ||
      directoryDisk != 0 ||
      entriesOnDisk != entryCount ||
      entryCount == 0xffff ||
      directorySize == 0xffffffff ||
      directoryOffset == 0xffffffff) {
    throw const FileValidationException(
      'Multi-disk and ZIP64 archives are not accepted.',
    );
  }
  if (entryCount > maximumArchiveEntries ||
      directoryOffset + directorySize > endRecord ||
      directoryOffset + directorySize > bytes.length) {
    throw const FileValidationException(
      'The archive exceeds the entry limit or is malformed.',
    );
  }

  final List<_ZipEntry> entries = <_ZipEntry>[];
  final Set<String> names = <String>{};
  int cursor = directoryOffset;
  int totalUncompressed = 0;
  for (int index = 0; index < entryCount; index++) {
    if (cursor + 46 > directoryOffset + directorySize ||
        data.getUint32(cursor, Endian.little) != 0x02014b50) {
      throw const FileValidationException(
        'The archive directory entry is malformed.',
      );
    }
    final int madeBy = data.getUint16(cursor + 4, Endian.little);
    final int flags = data.getUint16(cursor + 8, Endian.little);
    final int method = data.getUint16(cursor + 10, Endian.little);
    final int compressedSize = data.getUint32(cursor + 20, Endian.little);
    final int uncompressedSize = data.getUint32(cursor + 24, Endian.little);
    final int nameLength = data.getUint16(cursor + 28, Endian.little);
    final int extraLength = data.getUint16(cursor + 30, Endian.little);
    final int commentLength = data.getUint16(cursor + 32, Endian.little);
    final int diskStart = data.getUint16(cursor + 34, Endian.little);
    final int externalAttributes = data.getUint32(cursor + 38, Endian.little);
    final int localOffset = data.getUint32(cursor + 42, Endian.little);
    final int next = cursor + 46 + nameLength + extraLength + commentLength;
    if (next > directoryOffset + directorySize ||
        diskStart != 0 ||
        compressedSize == 0xffffffff ||
        uncompressedSize == 0xffffffff ||
        localOffset == 0xffffffff) {
      throw const FileValidationException(
        'ZIP64 or malformed archive entries are not accepted.',
      );
    }
    if ((flags & 1) != 0) {
      throw const FileValidationException(
        'Encrypted archives are not accepted.',
      );
    }
    if (method != 0 && method != 8) {
      throw const FileValidationException(
        'The archive uses an unsupported compression method.',
      );
    }
    final int nameStart = cursor + 46;
    final List<int> nameBytes = bytes.sublist(
      nameStart,
      nameStart + nameLength,
    );
    final String name = (flags & 0x800) != 0
        ? utf8.decode(nameBytes, allowMalformed: false)
        : latin1.decode(nameBytes);
    _validateArchivePath(name);
    if (!names.add(name)) {
      throw const FileValidationException(
        'The archive contains duplicate paths.',
      );
    }
    final int platform = madeBy >> 8;
    final int unixMode = externalAttributes >> 16;
    if (platform == 3 && (unixMode & 0xf000) == 0xa000) {
      throw const FileValidationException(
        'Symbolic links are not accepted in archives.',
      );
    }
    if (uncompressedSize > maximumArchiveUncompressedBytes) {
      throw const FileValidationException(
        'An archive entry exceeds the expansion limit.',
      );
    }
    totalUncompressed += uncompressedSize;
    if (totalUncompressed > maximumArchiveUncompressedBytes) {
      throw const FileValidationException(
        'The archive exceeds the total expansion limit.',
      );
    }
    if (uncompressedSize > 0 &&
        (compressedSize == 0 ||
            uncompressedSize >
                compressedSize * maximumArchiveCompressionRatio)) {
      throw const FileValidationException(
        'The archive compression ratio exceeds the safety limit.',
      );
    }
    if (localOffset + 30 > bytes.length ||
        data.getUint32(localOffset, Endian.little) != 0x04034b50) {
      throw const FileValidationException(
        'The archive local file header is malformed.',
      );
    }
    entries.add(
      _ZipEntry(
        name: name,
        compressionMethod: method,
        compressedSize: compressedSize,
        uncompressedSize: uncompressedSize,
        localHeaderOffset: localOffset,
      ),
    );
    cursor = next;
  }
  if (cursor > directoryOffset + directorySize) {
    throw const FileValidationException(
      'The archive directory size is inconsistent.',
    );
  }
  entries.sort(
    (_ZipEntry left, _ZipEntry right) =>
        left.localHeaderOffset.compareTo(right.localHeaderOffset),
  );
  return _ZipArchive(entries);
}

void _validateArchivePath(String name) {
  final String normalized = name.replaceAll('\\', '/');
  if (normalized.startsWith('/') ||
      RegExp(r'^[a-zA-Z]:').hasMatch(normalized) ||
      normalized
          .split('/')
          .any((String segment) => segment == '..' || segment == '.')) {
    throw const FileValidationException('The archive contains an unsafe path.');
  }
}

Uint8List _readStoredEntry(Uint8List bytes, _ZipEntry entry) {
  final ByteData data = ByteData.sublistView(bytes);
  final int offset = entry.localHeaderOffset;
  final int nameLength = data.getUint16(offset + 26, Endian.little);
  final int extraLength = data.getUint16(offset + 28, Endian.little);
  final int start = offset + 30 + nameLength + extraLength;
  final int end = start + entry.compressedSize;
  if (entry.compressionMethod != 0 ||
      start < 0 ||
      end > bytes.length ||
      entry.compressedSize != entry.uncompressedSize) {
    throw const FileValidationException('The EPUB mimetype data is malformed.');
  }
  return bytes.sublist(start, end);
}
