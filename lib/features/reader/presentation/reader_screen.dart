import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';
import 'package:pdfx/pdfx.dart';

import '../../../core/logging/app_logger.dart';
import '../../../core/theme/app_theme.dart';
import '../../catalogue/domain/book.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/library_repository.dart';
import '../application/reader_document_provider.dart';
import '../application/reader_preferences_provider.dart';
import '../domain/reader_document.dart';
import 'comic_reader_screen.dart';
import 'reader_settings_panel.dart';

class ReaderScreen extends ConsumerStatefulWidget {
  const ReaderScreen({required this.bookId, this.initialLocation, super.key});

  final String bookId;
  final String? initialLocation;

  @override
  ConsumerState<ReaderScreen> createState() => _ReaderScreenState();
}

class _ReaderScreenState extends ConsumerState<ReaderScreen> {
  Timer? _saveTimer;
  PdfController? _pdfController;
  PageController? _epubPageController;
  String? _location;
  double _progress = 0;
  int _chapterIndex = 0;
  int _pdfPage = 1;
  int? _pdfPageCount;
  bool _controlsVisible = true;
  bool _bookmarkActive = false;
  bool _initialized = false;

  @override
  void dispose() {
    _saveTimer?.cancel();
    _pdfController?.dispose();
    _epubPageController?.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final AsyncValue<ReaderDocument> document = ref.watch(
      readerDocumentProvider(widget.bookId),
    );
    final ReaderPreferences preferences =
        ref.watch(readerPreferencesProvider).value ?? const ReaderPreferences();

    return document.when(
      loading: () =>
          const Scaffold(body: Center(child: CircularProgressIndicator())),
      error: (Object error, StackTrace stackTrace) => Scaffold(
        backgroundColor: AppColors.background,
        appBar: AppBar(
          leading: IconButton(
            tooltip: 'Back',
            icon: const Icon(Icons.arrow_back),
            onPressed: () => context.pop(),
          ),
          title: const Text('Reader'),
        ),
        body: Center(
          child: Padding(
            padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: <Widget>[
                const Icon(
                  Icons.menu_book_outlined,
                  size: 48,
                  color: AppColors.error,
                ),
                const SizedBox(height: AppSpacing.medium),
                Text(
                  'This book could not be opened',
                  style: Theme.of(context).textTheme.titleLarge,
                  textAlign: TextAlign.center,
                ),
                const SizedBox(height: AppSpacing.small),
                Text(error.toString(), textAlign: TextAlign.center),
                const SizedBox(height: AppSpacing.large),
                FilledButton(
                  onPressed: () =>
                      ref.invalidate(readerDocumentProvider(widget.bookId)),
                  child: const Text('Try again'),
                ),
              ],
            ),
          ),
        ),
      ),
      data: (ReaderDocument value) => value.isComic
          ? ComicReaderScreen(
              document: value,
              initialLocation: widget.initialLocation,
            )
          : _buildReader(value, preferences),
    );
  }

  Widget _buildReader(ReaderDocument document, ReaderPreferences preferences) {
    if (!_initialized) {
      final String restored = widget.initialLocation ?? document.location;
      _location = restored;
      _progress = document.percentage;
      _chapterIndex = document.isEpub
          ? ReaderPosition.epubChapter(restored)
                .clamp(0, (document.chapters.length - 1).clamp(0, 1 << 30))
                .toInt()
          : 0;
      _pdfPage = ReaderPosition.pdfPage(restored);
      if (document.isEpub) {
        _epubPageController = PageController(initialPage: _chapterIndex);
      } else {
        _pdfController = PdfController(
          document: PdfDocument.openFile(document.filePath),
          initialPage: _pdfPage,
        );
      }
      _initialized = true;
      unawaited(_refreshBookmark(restored));
    }

    final _ReaderPalette palette = _palette(preferences.colorTheme);
    final bool isUrdu = document.book.language == BookLanguage.ur;

    return PopScope(
      canPop: false,
      onPopInvokedWithResult: (bool didPop, Object? result) {
        if (!didPop) unawaited(_leave());
      },
      child: Scaffold(
        backgroundColor: palette.background,
        body: SafeArea(
          child: Stack(
            fit: StackFit.expand,
            children: <Widget>[
              GestureDetector(
                behavior: HitTestBehavior.translucent,
                onTapUp: (TapUpDetails details) {
                  final double height = MediaQuery.sizeOf(context).height;
                  if (details.localPosition.dy > height * 0.2 &&
                      details.localPosition.dy < height * 0.8) {
                    setState(() => _controlsVisible = !_controlsVisible);
                  }
                },
                child: document.isEpub
                    ? _buildEpub(document, preferences, palette, isUrdu)
                    : _buildPdf(document, palette, isUrdu),
              ),
              if (preferences.brightness < 0.99)
                IgnorePointer(
                  child: ColoredBox(
                    color: Colors.black.withValues(
                      alpha: (1 - preferences.brightness) * 0.6,
                    ),
                  ),
                ),
              if (_controlsVisible)
                _ReaderControls(
                  title: document.book.title,
                  isBookmarked: _bookmarkActive,
                  progress: _progress,
                  chapterLabel: document.isEpub
                      ? '${_chapterIndex + 1} / ${document.chapters.length}'
                      : _pdfPageCount == null
                      ? 'Page $_pdfPage'
                      : '$_pdfPage / $_pdfPageCount',
                  onBack: _leave,
                  onBookmark: _toggleBookmark,
                  onProgressChanged: (double value) => _seek(value, document),
                  onChapters: () => document.isEpub
                      ? _showChapters(document)
                      : _showPdfPageJump(),
                  onSettings: () => showReaderSettings(context),
                  onMore: () => _showMore(document),
                ),
            ],
          ),
        ),
      ),
    );
  }

  Widget _buildEpub(
    ReaderDocument document,
    ReaderPreferences preferences,
    _ReaderPalette palette,
    bool isUrdu,
  ) {
    if (document.chapters.isEmpty) {
      return const Center(child: Text('This EPUB has no readable chapters.'));
    }
    return Directionality(
      textDirection: isUrdu ? TextDirection.rtl : TextDirection.ltr,
      child: PageView.builder(
        controller: _epubPageController,
        reverse: isUrdu,
        itemCount: document.chapters.length,
        onPageChanged: (int index) {
          _chapterIndex = index;
          _bookmarkActive = false;
          final double percentage = document.chapters.length <= 1
              ? 0
              : index / (document.chapters.length - 1);
          _setPosition(ReaderPosition.epub(index, 0), percentage);
          unawaited(_refreshBookmark(ReaderPosition.epub(index, 0)));
        },
        itemBuilder: (BuildContext context, int index) => _ChapterContent(
          key: ValueKey<int>(index),
          chapter: document.chapters[index],
          initialOffset: index == _chapterIndex
              ? ReaderPosition.epubOffset(_location)
              : 0,
          fontSize: preferences.fontSize,
          lineHeight: preferences.lineHeight,
          fontFamily: _fontFamily(preferences.fontFamily, isUrdu),
          textColor: palette.foreground,
          onScroll: (double offset, double maxExtent) {
            if (index != _chapterIndex) return;
            final double chapterFraction = maxExtent <= 0
                ? 0
                : (offset / maxExtent).clamp(0, 1);
            final double percentage = document.chapters.length <= 1
                ? chapterFraction
                : (index + chapterFraction) / document.chapters.length;
            _setPosition(ReaderPosition.epub(index, offset), percentage);
          },
        ),
      ),
    );
  }

  Widget _buildPdf(
    ReaderDocument document,
    _ReaderPalette palette,
    bool isUrdu,
  ) {
    return Directionality(
      textDirection: isUrdu ? TextDirection.rtl : TextDirection.ltr,
      child: PdfView(
        controller: _pdfController!,
        reverse: isUrdu,
        scrollDirection: Axis.horizontal,
        backgroundDecoration: BoxDecoration(color: palette.background),
        onPageChanged: (int page) {
          _pdfPage = page;
          final int count = _pdfPageCount ?? page;
          _setPosition(
            ReaderPosition.pdf(page),
            count <= 1 ? 0 : (page - 1) / (count - 1),
          );
          unawaited(_refreshBookmark(ReaderPosition.pdf(page)));
        },
        onDocumentLoaded: (PdfDocument pdf) {
          _pdfPageCount = pdf.pagesCount;
          _pdfPage = _pdfController!.page;
          if (mounted) setState(() {});
        },
        builders: PdfViewBuilders<DefaultBuilderOptions>(
          options: const DefaultBuilderOptions(),
          documentLoaderBuilder: (BuildContext context) =>
              const Center(child: CircularProgressIndicator()),
          errorBuilder: (BuildContext context, Exception error) => Center(
            child: Padding(
              padding: const EdgeInsets.all(AppSpacing.large),
              child: Text(
                'This PDF could not be opened. ${error.toString()}',
                textAlign: TextAlign.center,
              ),
            ),
          ),
        ),
      ),
    );
  }

  void _setPosition(String location, double percentage) {
    _location = location;
    final double normalizedProgress = percentage.clamp(0, 1).toDouble();
    _progress = normalizedProgress;
    _saveTimer?.cancel();
    _saveTimer = Timer(const Duration(milliseconds: 650), () {
      unawaited(_persist(location, normalizedProgress));
    });
    if (mounted) setState(() {});
  }

  Future<void> _persist(String location, double percentage) async {
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.saveProgress(
        bookId: widget.bookId,
        location: location,
        percentage: percentage,
      );
      if (mounted) {
        ref.invalidate(continueReadingProvider);
        ref.invalidate(readingHistoryProvider);
      }
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not save reader position',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  Future<void> _leave() async {
    _saveTimer?.cancel();
    final String? location = _location;
    if (location != null) await _persist(location, _progress);
    if (mounted) context.pop();
  }

  Future<void> _toggleBookmark() async {
    final String? location = _location;
    if (location == null) return;
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.toggleBookmarkAt(widget.bookId, location);
      final List<ReaderBookmark> bookmarks = await repository
          .getReaderBookmarks();
      _bookmarkActive = bookmarks.any(
        (ReaderBookmark item) =>
            item.bookId == widget.bookId && item.location == location,
      );
      if (mounted) {
        setState(() {});
        ref.invalidate(readerBookmarksProvider);
        ref.invalidate(bookmarkedBooksProvider);
        ref.invalidate(bookmarkedProvider(widget.bookId));
      }
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not update reader bookmark',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  Future<void> _refreshBookmark(String location) async {
    try {
      final List<ReaderBookmark> bookmarks = await ref.read(
        readerBookmarksProvider.future,
      );
      if (!mounted || _location != location) return;
      setState(() {
        _bookmarkActive = bookmarks.any(
          (ReaderBookmark item) =>
              item.bookId == widget.bookId && item.location == location,
        );
      });
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not load reader bookmarks',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  Future<void> _showChapters(ReaderDocument document) async {
    final int? selected = await showModalBottomSheet<int>(
      context: context,
      useSafeArea: true,
      builder: (BuildContext context) => ListView.builder(
        itemCount: document.chapters.length,
        itemBuilder: (BuildContext context, int index) => ListTile(
          title: Text(document.chapters[index].title),
          onTap: () => Navigator.of(context).pop(index),
        ),
      ),
    );
    if (selected != null && mounted) {
      _epubPageController?.jumpToPage(selected);
      if (selected == _chapterIndex) {
        _setPosition(ReaderPosition.epub(selected, 0), _progress);
      }
    }
  }

  Future<void> _showPdfPageJump() async {
    final int? total = _pdfPageCount;
    if (total == null || !mounted) return;
    final int? selected = await showDialog<int>(
      context: context,
      builder: (BuildContext context) =>
          _PdfPageJumpDialog(currentPage: _pdfPage, pageCount: total),
    );
    if (selected != null && mounted) _pdfController?.jumpToPage(selected);
  }

  Future<void> _showMore(ReaderDocument document) async {
    await showModalBottomSheet<void>(
      context: context,
      useSafeArea: true,
      builder: (BuildContext context) => Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          if (document.isEpub)
            ListTile(
              leading: const Icon(Icons.list_alt),
              title: const Text('Table of contents'),
              onTap: () {
                Navigator.of(context).pop();
                unawaited(_showChapters(document));
              },
            ),
          ListTile(
            leading: const Icon(Icons.bookmark_outline),
            title: const Text('Saved bookmarks'),
            onTap: () {
              Navigator.of(context).pop();
              unawaited(context.push('/library/bookmarks'));
            },
          ),
        ],
      ),
    );
  }

  void _seek(double value, ReaderDocument document) {
    if (document.isEpub) {
      final int index = (value * document.chapters.length)
          .floor()
          .clamp(0, document.chapters.length - 1)
          .toInt();
      _epubPageController?.jumpToPage(index);
      if (index == _chapterIndex) {
        _setPosition(ReaderPosition.epub(index, 0), value);
      }
    } else {
      final int? count = _pdfPageCount;
      if (count == null) return;
      final int page = (value * (count - 1)).round() + 1;
      _pdfController?.jumpToPage(page);
    }
  }

  _ReaderPalette _palette(ReaderColorTheme theme) => switch (theme) {
    ReaderColorTheme.light => const _ReaderPalette(
      background: AppColors.surface,
      foreground: AppColors.textPrimary,
    ),
    ReaderColorTheme.sepia => const _ReaderPalette(
      background: AppColors.readerSepiaBackground,
      foreground: AppColors.readerSepiaText,
    ),
    ReaderColorTheme.dark => const _ReaderPalette(
      background: AppColors.readerDarkBackground,
      foreground: AppColors.readerDarkText,
    ),
  };

  String? _fontFamily(ReaderFontFamily family, bool isUrdu) => switch (family) {
    ReaderFontFamily.system => null,
    ReaderFontFamily.serif => 'serif',
    ReaderFontFamily.nastaliq => isUrdu ? 'NotoNastaliqUrdu' : null,
  };
}

class _ChapterContent extends StatefulWidget {
  const _ChapterContent({
    required this.chapter,
    required this.initialOffset,
    required this.fontSize,
    required this.lineHeight,
    required this.fontFamily,
    required this.textColor,
    required this.onScroll,
    super.key,
  });

  final ReaderChapter chapter;
  final double initialOffset;
  final double fontSize;
  final double lineHeight;
  final String? fontFamily;
  final Color textColor;
  final void Function(double offset, double maxExtent) onScroll;

  @override
  State<_ChapterContent> createState() => _ChapterContentState();
}

class _ChapterContentState extends State<_ChapterContent> {
  late final ScrollController _controller;

  @override
  void initState() {
    super.initState();
    _controller = ScrollController(initialScrollOffset: widget.initialOffset)
      ..addListener(_handleScroll);
    WidgetsBinding.instance.addPostFrameCallback((_) => _handleScroll());
  }

  @override
  void didUpdateWidget(covariant _ChapterContent oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.chapter != widget.chapter && _controller.hasClients) {
      _controller.jumpTo(0);
    }
  }

  @override
  void dispose() {
    _controller
      ..removeListener(_handleScroll)
      ..dispose();
    super.dispose();
  }

  void _handleScroll() {
    if (!_controller.hasClients) return;
    widget.onScroll(_controller.offset, _controller.position.maxScrollExtent);
  }

  @override
  Widget build(BuildContext context) => ColoredBox(
    color: AppColors.transparent,
    child: SingleChildScrollView(
      controller: _controller,
      padding: const EdgeInsetsDirectional.fromSTEB(
        AppSpacing.pageHorizontal,
        AppSpacing.xxlarge,
        AppSpacing.pageHorizontal,
        120,
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: <Widget>[
          Text(
            widget.chapter.title,
            style: TextStyle(
              color: widget.textColor,
              fontSize: widget.fontSize + 4,
              fontWeight: FontWeight.w700,
              height: widget.lineHeight,
              fontFamily: widget.fontFamily,
            ),
          ),
          const SizedBox(height: AppSpacing.large),
          SelectableText(
            widget.chapter.text,
            style: TextStyle(
              color: widget.textColor,
              fontSize: widget.fontSize,
              height: widget.lineHeight,
              fontFamily: widget.fontFamily,
            ),
          ),
        ],
      ),
    ),
  );
}

class _ReaderControls extends StatelessWidget {
  const _ReaderControls({
    required this.title,
    required this.isBookmarked,
    required this.progress,
    required this.chapterLabel,
    required this.onBack,
    required this.onBookmark,
    required this.onProgressChanged,
    required this.onChapters,
    required this.onSettings,
    required this.onMore,
  });

  final String title;
  final bool isBookmarked;
  final double progress;
  final String chapterLabel;
  final VoidCallback onBack;
  final VoidCallback onBookmark;
  final ValueChanged<double> onProgressChanged;
  final VoidCallback onChapters;
  final VoidCallback onSettings;
  final VoidCallback onMore;

  @override
  Widget build(BuildContext context) => Column(
    children: <Widget>[
      Material(
        color: AppColors.surface,
        child: Row(
          children: <Widget>[
            IconButton(
              tooltip: 'Back',
              onPressed: onBack,
              icon: const Icon(Icons.arrow_back),
            ),
            Expanded(
              child: Text(
                title,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.titleMedium,
              ),
            ),
            IconButton(
              tooltip: isBookmarked ? 'Remove bookmark' : 'Add bookmark',
              onPressed: onBookmark,
              icon: Icon(isBookmarked ? Icons.bookmark : Icons.bookmark_border),
            ),
            IconButton(
              tooltip: 'More',
              onPressed: onMore,
              icon: const Icon(Icons.more_vert),
            ),
          ],
        ),
      ),
      const Spacer(),
      Material(
        color: AppColors.surface,
        child: SafeArea(
          top: false,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              Slider(value: progress.clamp(0, 1), onChanged: onProgressChanged),
              Padding(
                padding: const EdgeInsetsDirectional.only(
                  start: AppSpacing.medium,
                  end: AppSpacing.medium,
                  bottom: AppSpacing.small,
                ),
                child: Row(
                  children: <Widget>[
                    Text(chapterLabel),
                    const Spacer(),
                    IconButton(
                      tooltip: 'Chapters or pages',
                      onPressed: onChapters,
                      icon: const Icon(Icons.list),
                    ),
                    IconButton(
                      tooltip: 'Reader appearance',
                      onPressed: onSettings,
                      icon: const Icon(Icons.text_fields),
                    ),
                  ],
                ),
              ),
            ],
          ),
        ),
      ),
    ],
  );
}

class _PdfPageJumpDialog extends StatefulWidget {
  const _PdfPageJumpDialog({
    required this.currentPage,
    required this.pageCount,
  });

  final int currentPage;
  final int pageCount;

  @override
  State<_PdfPageJumpDialog> createState() => _PdfPageJumpDialogState();
}

class _PdfPageJumpDialogState extends State<_PdfPageJumpDialog> {
  late final TextEditingController _controller;

  @override
  void initState() {
    super.initState();
    _controller = TextEditingController(text: widget.currentPage.toString());
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => AlertDialog(
    title: const Text('Go to page'),
    content: TextField(
      controller: _controller,
      keyboardType: TextInputType.number,
      decoration: InputDecoration(labelText: '1 – ${widget.pageCount}'),
    ),
    actions: <Widget>[
      TextButton(
        onPressed: () => Navigator.of(context).pop(),
        child: const Text('Cancel'),
      ),
      FilledButton(
        onPressed: () {
          final int? page = int.tryParse(_controller.text);
          if (page != null && page >= 1 && page <= widget.pageCount) {
            Navigator.of(context).pop(page);
          }
        },
        child: const Text('Go'),
      ),
    ],
  );
}

class _ReaderPalette {
  const _ReaderPalette({required this.background, required this.foreground});

  final Color background;
  final Color foreground;
}
