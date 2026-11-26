import 'dart:async';
import 'dart:math' as math;
import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/logging/app_logger.dart';
import '../../../core/theme/app_theme.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/library_repository.dart';
import '../domain/comic_document.dart';
import '../domain/reader_document.dart';

class ComicReaderScreen extends ConsumerStatefulWidget {
  const ComicReaderScreen({
    required this.document,
    this.initialLocation,
    super.key,
  });

  final ReaderDocument document;
  final String? initialLocation;

  @override
  ConsumerState<ComicReaderScreen> createState() => _ComicReaderScreenState();
}

class _ComicReaderScreenState extends ConsumerState<ComicReaderScreen> {
  late final ComicDocument _comic;
  late final ComicPageWindowCache _pageCache;
  late final PageController _pageController;
  late final ScrollController _verticalScrollController;
  late final TransformationController _transformationController;
  late int _pageIndex;
  late double _progress;
  late ComicReadingDirection _direction;
  Timer? _saveTimer;
  ComicReadingMode _mode = ComicReadingMode.paged;
  ComicFitMode _fitMode = ComicFitMode.fitScreen;
  bool _controlsVisible = true;
  bool _bookmarkActive = false;

  @override
  void initState() {
    super.initState();
    _comic = widget.document.comicDocument!;
    _pageIndex = ReaderPosition.comicPage(
      widget.initialLocation ?? widget.document.location,
    ).clamp(0, _comic.pageCount - 1).toInt();
    _direction = widget.document.book.language.name == 'ur'
        ? ComicReadingDirection.rightToLeft
        : ComicReadingDirection.leftToRight;
    _progress = widget.initialLocation == null
        ? widget.document.percentage.clamp(0, 1).toDouble()
        : _comic.pageCount <= 1
        ? 0
        : _pageIndex / (_comic.pageCount - 1);
    _pageCache = ComicPageWindowCache(loader: _comic.loadPage);
    _pageController = PageController(initialPage: _pageIndex);
    _verticalScrollController = ScrollController()
      ..addListener(_onVerticalScroll);
    _transformationController = TransformationController();
    unawaited(_warmAround(_pageIndex));
    unawaited(_refreshBookmark(ReaderPosition.comic(_pageIndex)));
  }

  @override
  void dispose() {
    _saveTimer?.cancel();
    _pageController.dispose();
    _verticalScrollController
      ..removeListener(_onVerticalScroll)
      ..dispose();
    _transformationController.dispose();
    _pageCache.clear();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => PopScope(
    canPop: false,
    onPopInvokedWithResult: (bool didPop, Object? result) {
      if (!didPop) unawaited(_leave());
    },
    child: Scaffold(
      backgroundColor: AppColors.readerDarkBackground,
      body: SafeArea(
        child: Stack(
          fit: StackFit.expand,
          children: <Widget>[
            GestureDetector(
              behavior: HitTestBehavior.opaque,
              onTapUp: (TapUpDetails details) {
                final double height = MediaQuery.sizeOf(context).height;
                if (details.localPosition.dy > height * 0.2 &&
                    details.localPosition.dy < height * 0.8) {
                  setState(() => _controlsVisible = !_controlsVisible);
                }
              },
              child: _buildPages(),
            ),
            if (_controlsVisible) _buildControls(),
          ],
        ),
      ),
    ),
  );

  Widget _buildPages() {
    if (_mode == ComicReadingMode.vertical) {
      return ListView.builder(
        key: const ValueKey<ComicReadingMode>(ComicReadingMode.vertical),
        controller: _verticalScrollController,
        itemCount: _comic.pageCount,
        itemBuilder: (BuildContext context, int index) => LayoutBuilder(
          builder: (BuildContext context, BoxConstraints constraints) =>
              _ComicVerticalPage(
                key: ValueKey<int>(index),
                pageIndex: index,
                cache: _pageCache,
                width: constraints.maxWidth,
              ),
        ),
      );
    }
    return PageView.builder(
      key: const ValueKey<ComicReadingMode>(ComicReadingMode.paged),
      controller: _pageController,
      reverse: _direction.reversesPages,
      itemCount: _comic.pageCount,
      onPageChanged: _onPageChanged,
      itemBuilder: (BuildContext context, int index) => LayoutBuilder(
        builder: (BuildContext context, BoxConstraints constraints) =>
            _ComicPageViewport(
              key: ValueKey<int>(index),
              pageIndex: index,
              cache: _pageCache,
              fitMode: _fitMode,
              width: constraints.maxWidth,
              height: constraints.maxHeight,
              transformationController: _transformationController,
              onDoubleTap: _toggleZoom,
            ),
      ),
    );
  }

  Widget _buildControls() => Column(
    children: <Widget>[
      ColoredBox(
        color: AppColors.readerDarkBackground,
        child: Row(
          children: <Widget>[
            IconButton(
              tooltip: 'Back',
              color: AppColors.readerDarkText,
              onPressed: _leave,
              icon: const Icon(Icons.arrow_back),
            ),
            Expanded(
              child: Text(
                widget.document.book.title,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.titleMedium
                    ?.copyWith(color: AppColors.readerDarkText),
              ),
            ),
            IconButton(
              tooltip: _bookmarkActive ? 'Remove bookmark' : 'Add bookmark',
              color: AppColors.readerDarkText,
              onPressed: _toggleBookmark,
              icon: Icon(
                _bookmarkActive ? Icons.bookmark : Icons.bookmark_border,
              ),
            ),
            IconButton(
              tooltip: 'More',
              color: AppColors.readerDarkText,
              onPressed: _showMore,
              icon: const Icon(Icons.more_vert),
            ),
          ],
        ),
      ),
      const Spacer(),
      ColoredBox(
        color: AppColors.readerDarkBackground,
        child: SafeArea(
          top: false,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: <Widget>[
              Slider(value: _progress, onChanged: _seek),
              Padding(
                padding: const EdgeInsetsDirectional.only(
                  start: AppSpacing.small,
                  end: AppSpacing.small,
                  bottom: AppSpacing.small,
                ),
                child: Row(
                  children: <Widget>[
                    Text(
                      'Page ${_pageIndex + 1} / ${_comic.pageCount}',
                      style: const TextStyle(color: AppColors.readerDarkText),
                    ),
                    const Spacer(),
                    IconButton(
                      tooltip: _mode == ComicReadingMode.paged
                          ? 'Vertical scroll'
                          : 'Paged reading',
                      color: AppColors.readerDarkText,
                      onPressed: _toggleMode,
                      icon: Icon(
                        _mode == ComicReadingMode.paged
                            ? Icons.swap_vert
                            : Icons.menu_book,
                      ),
                    ),
                    IconButton(
                      tooltip: _direction == ComicReadingDirection.leftToRight
                          ? 'Switch to right-to-left'
                          : 'Switch to left-to-right',
                      color: AppColors.readerDarkText,
                      onPressed: _toggleDirection,
                      icon: const Icon(Icons.swap_horiz),
                    ),
                    IconButton(
                      tooltip: _fitMode == ComicFitMode.fitScreen
                          ? 'Fit width'
                          : 'Fit screen',
                      color: AppColors.readerDarkText,
                      onPressed: _toggleFitMode,
                      icon: const Icon(Icons.fit_screen),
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

  void _onPageChanged(int index) {
    _pageIndex = index;
    _progress = _comic.pageCount <= 1 ? 0 : index / (_comic.pageCount - 1);
    _transformationController.value = Matrix4.identity();
    final String location = ReaderPosition.comic(index);
    _setPosition(location, _progress);
    unawaited(_warmAround(index));
    unawaited(_refreshBookmark(location));
  }

  void _onVerticalScroll() {
    if (_mode != ComicReadingMode.vertical ||
        !_verticalScrollController.hasClients) {
      return;
    }
    final ScrollPosition position = _verticalScrollController.position;
    _progress = position.maxScrollExtent <= 0
        ? 0
        : (position.pixels / position.maxScrollExtent).clamp(0, 1).toDouble();
    final int index = (_progress * (_comic.pageCount - 1))
        .round()
        .clamp(0, _comic.pageCount - 1)
        .toInt();
    final bool pageChanged = index != _pageIndex;
    final String location = ReaderPosition.comic(index);
    _pageIndex = index;
    _setPosition(location, _progress);
    if (pageChanged) {
      unawaited(_warmAround(index));
      unawaited(_refreshBookmark(location));
    }
  }

  void _setPosition(String location, double percentage) {
    _saveTimer?.cancel();
    _saveTimer = Timer(const Duration(milliseconds: 650), () {
      unawaited(_persist(location, percentage));
    });
    if (mounted) setState(() {});
  }

  Future<void> _persist(String location, double percentage) async {
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.saveProgress(
        bookId: widget.document.book.id,
        location: location,
        percentage: percentage,
      );
      if (mounted) {
        ref.invalidate(continueReadingProvider);
        ref.invalidate(readingHistoryProvider);
      }
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not save comic reader position',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  Future<void> _leave() async {
    _saveTimer?.cancel();
    await _persist(ReaderPosition.comic(_pageIndex), _progress);
    if (mounted) context.pop();
  }

  Future<void> _toggleBookmark() async {
    final String location = ReaderPosition.comic(_pageIndex);
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.toggleBookmarkAt(widget.document.book.id, location);
      await _refreshBookmark(location);
      if (mounted) {
        ref.invalidate(readerBookmarksProvider);
        ref.invalidate(bookmarkedBooksProvider);
        ref.invalidate(bookmarkedProvider(widget.document.book.id));
      }
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not update comic bookmark',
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
      if (!mounted || location != ReaderPosition.comic(_pageIndex)) return;
      setState(() {
        _bookmarkActive = bookmarks.any(
          (ReaderBookmark bookmark) =>
              bookmark.bookId == widget.document.book.id &&
              bookmark.location == location,
        );
      });
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not load comic bookmarks',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  Future<void> _warmAround(int index) async {
    try {
      await _pageCache.warmAround(index, _comic.pageCount);
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not preload comic page window',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }

  void _seek(double value) {
    final int index = (value * (_comic.pageCount - 1))
        .round()
        .clamp(0, _comic.pageCount - 1)
        .toInt();
    if (_mode == ComicReadingMode.paged) {
      _pageController.jumpToPage(index);
      return;
    }
    _progress = value;
    _pageIndex = index;
    _setPosition(ReaderPosition.comic(index), value);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (_verticalScrollController.hasClients) {
        _verticalScrollController.jumpTo(
          _verticalScrollController.position.maxScrollExtent * value,
        );
      }
    });
  }

  void _toggleMode() {
    final ComicReadingMode nextMode = _mode == ComicReadingMode.paged
        ? ComicReadingMode.vertical
        : ComicReadingMode.paged;
    setState(() => _mode = nextMode);
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (nextMode == ComicReadingMode.vertical &&
          _verticalScrollController.hasClients) {
        _verticalScrollController.jumpTo(
          _verticalScrollController.position.maxScrollExtent * _progress,
        );
      } else if (nextMode == ComicReadingMode.paged &&
          _pageController.hasClients) {
        _pageController.jumpToPage(_pageIndex);
      }
    });
  }

  void _toggleDirection() {
    setState(() => _direction = _direction.toggled());
    _pageController.jumpToPage(_pageIndex);
  }

  void _toggleFitMode() {
    setState(() {
      _fitMode = _fitMode == ComicFitMode.fitScreen
          ? ComicFitMode.fitWidth
          : ComicFitMode.fitScreen;
    });
    _transformationController.value = Matrix4.identity();
  }

  void _toggleZoom() {
    final double scale = _transformationController.value.getMaxScaleOnAxis();
    if (scale > 1.01) {
      _transformationController.value = Matrix4.identity();
    } else {
      _transformationController.value = Matrix4.identity()
        ..setEntry(0, 0, 2)
        ..setEntry(1, 1, 2);
    }
  }

  Future<void> _showMore() async {
    await showModalBottomSheet<void>(
      context: context,
      useSafeArea: true,
      builder: (BuildContext context) => Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          ListTile(
            leading: const Icon(Icons.bookmark_outline),
            title: const Text('Saved bookmarks'),
            onTap: () {
              Navigator.of(context).pop();
              unawaited(context.push('/library/bookmarks'));
            },
          ),
          ListTile(
            leading: const Icon(Icons.center_focus_strong),
            title: const Text('Reset zoom'),
            onTap: () {
              Navigator.of(context).pop();
              _transformationController.value = Matrix4.identity();
            },
          ),
        ],
      ),
    );
  }
}

class _ComicVerticalPage extends StatefulWidget {
  const _ComicVerticalPage({
    required this.pageIndex,
    required this.cache,
    required this.width,
    super.key,
  });

  final int pageIndex;
  final ComicPageWindowCache cache;
  final double width;

  @override
  State<_ComicVerticalPage> createState() => _ComicVerticalPageState();
}

class _ComicVerticalPageState extends State<_ComicVerticalPage> {
  late final TransformationController _transformationController =
      TransformationController();

  @override
  void dispose() {
    _transformationController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ColoredBox(
    color: AppColors.readerDarkBackground,
    child: Center(
      child: GestureDetector(
        onDoubleTap: _toggleZoom,
        child: InteractiveViewer(
          transformationController: _transformationController,
          minScale: 1,
          maxScale: 4,
          child: FutureBuilder<Uint8List>(
            future: widget.cache.load(widget.pageIndex),
            builder: (BuildContext context, AsyncSnapshot<Uint8List> snapshot) {
              if (snapshot.hasError) {
                return _ComicPageError(message: snapshot.error.toString());
              }
              if (!snapshot.hasData) {
                return SizedBox(
                  width: widget.width,
                  height: 240,
                  child: const Center(child: CircularProgressIndicator()),
                );
              }
              final double pixelRatio = MediaQuery.devicePixelRatioOf(context);
              final int cacheWidth = math.min(
                (widget.width * pixelRatio).round(),
                2048,
              );
              return Image.memory(
                snapshot.data!,
                width: widget.width,
                fit: BoxFit.fitWidth,
                cacheWidth: cacheWidth > 0 ? cacheWidth : 1,
                errorBuilder: (
                  BuildContext context,
                  Object error,
                  StackTrace? stackTrace,
                ) => _ComicPageError(message: 'Image decode failed: $error'),
              );
            },
          ),
        ),
      ),
    ),
  );

  void _toggleZoom() {
    final double scale = _transformationController.value.getMaxScaleOnAxis();
    if (scale > 1.01) {
      _transformationController.value = Matrix4.identity();
    } else {
      _transformationController.value = Matrix4.identity()
        ..setEntry(0, 0, 2)
        ..setEntry(1, 1, 2);
    }
  }
}

class _ComicPageViewport extends StatelessWidget {
  const _ComicPageViewport({
    required this.pageIndex,
    required this.cache,
    required this.fitMode,
    required this.width,
    required this.height,
    required this.transformationController,
    required this.onDoubleTap,
    super.key,
  });

  final int pageIndex;
  final ComicPageWindowCache cache;
  final ComicFitMode fitMode;
  final double width;
  final double height;
  final TransformationController transformationController;
  final VoidCallback onDoubleTap;

  @override
  Widget build(BuildContext context) => ColoredBox(
    color: AppColors.readerDarkBackground,
    child: Center(
      child: GestureDetector(
        onDoubleTap: onDoubleTap,
        child: InteractiveViewer(
          transformationController: transformationController,
          minScale: 1,
          maxScale: 4,
          child: FutureBuilder<Uint8List>(
            future: cache.load(pageIndex),
            builder: (BuildContext context, AsyncSnapshot<Uint8List> snapshot) {
              if (snapshot.hasError) {
                return _ComicPageError(message: snapshot.error.toString());
              }
              if (!snapshot.hasData) {
                return const SizedBox.expand(
                  child: Center(child: CircularProgressIndicator()),
                );
              }
              final double pixelRatio = MediaQuery.devicePixelRatioOf(context);
              final int cacheWidth = math.min(
                (width * pixelRatio).round(),
                2048,
              );
              return Image.memory(
                snapshot.data!,
                width: width,
                height: height,
                fit: fitMode == ComicFitMode.fitScreen
                    ? BoxFit.contain
                    : BoxFit.fitWidth,
                cacheWidth: cacheWidth > 0 ? cacheWidth : 1,
                errorBuilder: (
                  BuildContext context,
                  Object error,
                  StackTrace? stackTrace,
                ) => _ComicPageError(message: 'Image decode failed: $error'),
              );
            },
          ),
        ),
      ),
    ),
  );
}

class _ComicPageError extends StatelessWidget {
  const _ComicPageError({required this.message});

  final String message;

  @override
  Widget build(BuildContext context) => Center(
    child: Padding(
      padding: const EdgeInsets.all(AppSpacing.large),
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const Icon(
            Icons.broken_image_outlined,
            color: AppColors.readerDarkText,
          ),
          const SizedBox(height: AppSpacing.small),
          Text(
            message,
            textAlign: TextAlign.center,
            style: const TextStyle(color: AppColors.readerDarkText),
          ),
        ],
      ),
    ),
  );
}
