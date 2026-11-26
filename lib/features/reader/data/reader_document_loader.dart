import 'dart:io';
import 'dart:isolate';
import 'dart:typed_data';

import 'package:epubx/epubx.dart';
import 'package:html/parser.dart' as html_parser;

import '../../catalogue/domain/book.dart';
import '../../library/data/book_file_validator.dart';
import '../domain/reader_document.dart';

class ReaderDocumentLoader {
  const ReaderDocumentLoader({this._validator = const BookFileValidator()});

  final BookFileValidator _validator;

  Future<List<ReaderChapter>> loadEpub(File file, Book book) async {
    if (book.format != BookFormat.epub) {
      throw const FileValidationException('This book is not an EPUB.');
    }
    try {
      final Uint8List bytes = await file.readAsBytes();
      _validator.validateBytes(bytes, book);
      final List<Map<String, String>> parsed = await Isolate.run(
        () => _parseEpub(bytes),
      );
      return parsed
          .map(
            (Map<String, String> chapter) =>
                ReaderChapter(title: chapter['title']!, text: chapter['text']!),
          )
          .toList(growable: false);
    } on FileValidationException {
      rethrow;
    } on FileSystemException catch (error) {
      throw FileValidationException(
        'The downloaded EPUB could not be read: ${error.message}',
      );
    } catch (error) {
      throw FileValidationException('The EPUB could not be opened: $error');
    }
  }

  Future<void> validatePdf(File file, Book book) async {
    if (book.format != BookFormat.pdf) {
      throw const FileValidationException('This book is not a PDF.');
    }
    await _validator.validateFile(file, book);
  }
}

Future<List<Map<String, String>>> _parseEpub(Uint8List bytes) async {
  final EpubBook book = await EpubReader.readBook(bytes);
  final List<Map<String, String>> chapters = <Map<String, String>>[];

  void addChapters(List<EpubChapter>? items) {
    for (final EpubChapter chapter in items ?? const <EpubChapter>[]) {
      final String title = chapter.Title?.trim().isNotEmpty == true
          ? chapter.Title!.trim()
          : 'Untitled chapter';
      final String text = _plainText(chapter.HtmlContent ?? '');
      if (text.isNotEmpty) {
        chapters.add(<String, String>{'title': title, 'text': text});
      }
      addChapters(chapter.SubChapters);
    }
  }

  addChapters(book.Chapters);
  if (chapters.isEmpty) {
    throw const FormatException('The EPUB contains no readable chapters.');
  }
  return chapters;
}

String _plainText(String source) {
  final String safeMarkup = source
      .replaceAll(
        RegExp(
          r'<(script|style|iframe|object|embed|noscript)\b[^>]*>[\s\S]*?</\1\s*>',
          caseSensitive: false,
        ),
        '',
      )
      .replaceAll(RegExp(r'<\s*br\s*/?\s*>', caseSensitive: false), '\n')
      .replaceAll(
        RegExp(
          r'</\s*(p|div|h[1-6]|li|blockquote|section|article|tr)\s*>',
          caseSensitive: false,
        ),
        '\n\n',
      );
  final String text =
      html_parser
          .parseFragment(safeMarkup)
          .textContent(convertBRsToNewlines: true) ??
      '';
  return text
      .replaceAll(RegExp(r'[\t ]+'), ' ')
      .replaceAll(RegExp(r'\n[\t ]+'), '\n')
      .replaceAll(RegExp(r'\n{3,}'), '\n\n')
      .trim();
}
