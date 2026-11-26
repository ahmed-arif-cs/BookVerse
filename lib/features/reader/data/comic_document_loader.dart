import 'dart:convert';
import 'dart:io';
import 'dart:typed_data';

import '../../catalogue/domain/book.dart';
import '../../library/data/book_file_validator.dart';
import '../domain/comic_document.dart';

const int maximumComicFolderBytes = maximumBookFileBytes;
const int maximumComicFolderEntries = maximumArchiveEntries;

class ComicDocumentLoader {
  const ComicDocumentLoader({this._validator = const BookFileValidator()});

  final BookFileValidator _validator;

  Future<ComicDocument> load(String path, Book book) async {
    if (book.format != BookFormat.cbz) {
      throw const FileValidationException('This book is not a comic.');
    }
    final FileSystemEntityType type = await FileSystemEntity.type(
      path,
      followLinks: false,
    );
    if (type == FileSystemEntityType.file) {
      return _loadCbz(File(path), book);
    }
    if (type == FileSystemEntityType.directory) {
      return _loadFolder(Directory(path));
    }
    throw const FileValidationException(
      'The comic file or image folder is unavailable or unsafe.',
    );
  }

  Future<ComicDocument> _loadCbz(File file, Book book) async {
    final List<ValidatedCbzPage> pages = await _validator.validateAndIndexCbz(
      file,
      book,
    );
    pages.sort(
      (ValidatedCbzPage left, ValidatedCbzPage right) =>
          compareNaturalComicPageNames(left.name, right.name),
    );
    return ComicDocument(
      pageNames: pages.map((ValidatedCbzPage page) => page.name).toList(),
      loadPage: (int index) => _readCbzPage(file, pages[index]),
    );
  }

  Future<ComicDocument> _loadFolder(Directory directory) async {
    try {
      final List<_FolderPage> pages = <_FolderPage>[];
      int totalBytes = 0;
      int visitedEntries = 0;
      await for (final FileSystemEntity entity in directory.list(
        recursive: true,
        followLinks: false,
      )) {
        visitedEntries++;
        if (visitedEntries > maximumComicFolderEntries) {
          throw const FileValidationException(
            'The image folder exceeds the 10,000-entry limit.',
          );
        }
        if (await FileSystemEntity.type(entity.path, followLinks: false) !=
            FileSystemEntityType.file) {
          continue;
        }
        final String relativePath = entity.path
            .substring(directory.path.length)
            .replaceFirst(RegExp(r'^[/\\]+'), '');
        if (!_isSupportedComicImage(relativePath)) continue;
        final File file = File(entity.path);
        final int length = await file.length();
        if (length > maximumComicPageBytes) {
          throw const FileValidationException(
            'A comic page exceeds the 25 MiB page limit.',
          );
        }
        totalBytes += length;
        if (totalBytes > maximumComicFolderBytes) {
          throw const FileValidationException(
            'The image folder exceeds the 100 MiB total limit.',
          );
        }
        pages.add(_FolderPage(name: relativePath, file: file));
      }
      if (pages.isEmpty) {
        throw const FileValidationException(
          'The image folder contains no supported images.',
        );
      }
      pages.sort(
        (_FolderPage left, _FolderPage right) =>
            compareNaturalComicPageNames(left.name, right.name),
      );
      return ComicDocument(
        pageNames: pages.map((_FolderPage page) => page.name).toList(),
        loadPage: (int index) => _readFolderPage(pages[index]),
      );
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The image folder could not be read: ${error.message}',
      );
    }
  }

  Future<Uint8List> _readCbzPage(File file, ValidatedCbzPage page) async {
    if (page.compressedSize > maximumComicPageBytes ||
        page.uncompressedSize > maximumComicPageBytes) {
      throw const FileValidationException(
        'A comic page exceeds the 25 MiB page limit.',
      );
    }
    RandomAccessFile? archive;
    try {
      archive = await file.open();
      final int archiveLength = await archive.length();
      if (page.localHeaderOffset < 0 ||
          page.localHeaderOffset + 30 > archiveLength) {
        throw const FileValidationException(
          'The comic page header is malformed.',
        );
      }
      await archive.setPosition(page.localHeaderOffset);
      final Uint8List header = await archive.read(30);
      final ByteData headerData = ByteData.sublistView(header);
      if (header.length != 30 ||
          headerData.getUint32(0, Endian.little) != 0x04034b50 ||
          headerData.getUint16(8, Endian.little) != page.compressionMethod) {
        throw const FileValidationException(
          'The comic page header is malformed.',
        );
      }
      final int nameLength = headerData.getUint16(26, Endian.little);
      final int extraLength = headerData.getUint16(28, Endian.little);
      final int dataOffset =
          page.localHeaderOffset + 30 + nameLength + extraLength;
      if (dataOffset < 0 || dataOffset + page.compressedSize > archiveLength) {
        throw const FileValidationException(
          'The comic page data is truncated.',
        );
      }
      await archive.setPosition(dataOffset);
      final Uint8List compressed = await archive.read(page.compressedSize);
      if (compressed.length != page.compressedSize) {
        throw const FileValidationException(
          'The comic page data is truncated.',
        );
      }
      final Uint8List bytes;
      if (page.compressionMethod == 0) {
        bytes = compressed;
      } else if (page.compressionMethod == 8) {
        final _BoundedBytesSink output = _BoundedBytesSink(
          maximumComicPageBytes,
        );
        final ByteConversionSink decoder = ZLibDecoder(raw: true)
            .startChunkedConversion(output);
        decoder
          ..add(compressed)
          ..close();
        bytes = output.takeBytes();
      } else {
        throw const FileValidationException(
          'The comic page compression method is unsupported.',
        );
      }
      if (bytes.length != page.uncompressedSize ||
          !_hasExpectedImageSignature(page.name, bytes)) {
        throw const FileValidationException(
          'The comic page is corrupt or its image type does not match its name.',
        );
      }
      return bytes;
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The comic page could not be read: ${error.message}',
      );
    } on FormatException catch (error) {
      throw FileValidationException('The comic page is corrupt: $error');
    } on RangeError catch (error) {
      throw FileValidationException('The comic page is malformed: $error');
    } finally {
      await archive?.close();
    }
  }

  Future<Uint8List> _readFolderPage(_FolderPage page) async {
    try {
      final int length = await page.file.length();
      if (length <= 0 || length > maximumComicPageBytes) {
        throw const FileValidationException(
          'The image-folder page is empty or exceeds the 25 MiB limit.',
        );
      }
      final Uint8List bytes = await page.file.readAsBytes();
      if (!_hasExpectedImageSignature(page.name, bytes)) {
        throw const FileValidationException(
          'The image-folder page is corrupt or its type does not match its name.',
        );
      }
      return bytes;
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The image-folder page could not be read: ${error.message}',
      );
    }
  }
}

int compareNaturalComicPageNames(String left, String right) {
  final List<String> leftParts = _naturalParts(left);
  final List<String> rightParts = _naturalParts(right);
  final int sharedLength = leftParts.length < rightParts.length
      ? leftParts.length
      : rightParts.length;
  for (int index = 0; index < sharedLength; index++) {
    final String leftPart = leftParts[index];
    final String rightPart = rightParts[index];
    final bool leftNumeric = RegExp(r'^\d+$').hasMatch(leftPart);
    final bool rightNumeric = RegExp(r'^\d+$').hasMatch(rightPart);
    int comparison;
    if (leftNumeric && rightNumeric) {
      final String leftNumber = leftPart.replaceFirst(RegExp(r'^0+'), '');
      final String rightNumber = rightPart.replaceFirst(RegExp(r'^0+'), '');
      final String normalizedLeft = leftNumber.isEmpty ? '0' : leftNumber;
      final String normalizedRight = rightNumber.isEmpty ? '0' : rightNumber;
      comparison = normalizedLeft.length.compareTo(normalizedRight.length);
      if (comparison == 0) {
        comparison = normalizedLeft.compareTo(normalizedRight);
      }
      if (comparison == 0) {
        comparison = leftPart.length.compareTo(rightPart.length);
      }
    } else {
      comparison = leftPart.toLowerCase().compareTo(rightPart.toLowerCase());
      if (comparison == 0) comparison = leftPart.compareTo(rightPart);
    }
    if (comparison != 0) return comparison;
  }
  return leftParts.length.compareTo(rightParts.length);
}

List<String> _naturalParts(String value) =>
    RegExp(r'\d+|\D+')
        .allMatches(value)
        .map((RegExpMatch match) => match.group(0)!)
        .toList(growable: false);

bool _isSupportedComicImage(String name) => const <String>[
  '.jpg',
  '.jpeg',
  '.png',
  '.webp',
].any(name.toLowerCase().endsWith);

bool _hasExpectedImageSignature(String name, Uint8List bytes) {
  final String lowerName = name.toLowerCase();
  if (lowerName.endsWith('.jpg') || lowerName.endsWith('.jpeg')) {
    return bytes.length >= 3 &&
        bytes[0] == 0xff &&
        bytes[1] == 0xd8 &&
        bytes[2] == 0xff;
  }
  if (lowerName.endsWith('.png')) {
    const List<int> signature = <int>[
      0x89,
      0x50,
      0x4e,
      0x47,
      0x0d,
      0x0a,
      0x1a,
      0x0a,
    ];
    if (bytes.length < signature.length) return false;
    for (int index = 0; index < signature.length; index++) {
      if (bytes[index] != signature[index]) return false;
    }
    return true;
  }
  if (lowerName.endsWith('.webp')) {
    return bytes.length >= 12 &&
        ascii.decode(bytes.sublist(0, 4), allowInvalid: true) == 'RIFF' &&
        ascii.decode(bytes.sublist(8, 12), allowInvalid: true) == 'WEBP';
  }
  return false;
}

class _BoundedBytesSink implements Sink<List<int>> {
  _BoundedBytesSink(this.maximumBytes);

  final int maximumBytes;
  final BytesBuilder _builder = BytesBuilder(copy: false);
  int _length = 0;

  @override
  void add(List<int> chunk) {
    _length += chunk.length;
    if (_length > maximumBytes) {
      throw const FileValidationException(
        'A comic page expands beyond the 25 MiB safety limit.',
      );
    }
    _builder.add(chunk);
  }

  @override
  void close() {}

  Uint8List takeBytes() => _builder.takeBytes();
}

class _FolderPage {
  const _FolderPage({required this.name, required this.file});

  final String name;
  final File file;
}
