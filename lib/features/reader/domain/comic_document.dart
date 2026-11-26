import 'dart:typed_data';

typedef ComicPageLoader = Future<Uint8List> Function(int index);

enum ComicReadingDirection { leftToRight, rightToLeft }

enum ComicReadingMode { paged, vertical }

enum ComicFitMode { fitScreen, fitWidth }

extension ComicReadingDirectionOrder on ComicReadingDirection {
  bool get reversesPages => this == ComicReadingDirection.rightToLeft;

  ComicReadingDirection toggled() => this == ComicReadingDirection.leftToRight
      ? ComicReadingDirection.rightToLeft
      : ComicReadingDirection.leftToRight;
}

class ComicDocument {
  ComicDocument({required List<String> pageNames, required this.loadPage})
    : pageNames = List<String>.unmodifiable(pageNames);

  final List<String> pageNames;
  final ComicPageLoader loadPage;

  int get pageCount => pageNames.length;
}

class ComicPageWindowCache {
  ComicPageWindowCache({required this._loader, this.capacity = 3}) {
    if (capacity < 1) {
      throw ArgumentError.value(capacity, 'capacity', 'Must be positive.');
    }
  }

  final ComicPageLoader _loader;
  final int capacity;
  final Map<int, Future<Uint8List>> _pages = <int, Future<Uint8List>>{};

  int get cachedPageCount => _pages.length;

  Future<Uint8List> load(int index) {
    final Future<Uint8List>? cached = _pages.remove(index);
    if (cached != null) {
      _pages[index] = cached;
      return cached;
    }
    final Future<Uint8List> pending = _loader(index);
    _pages[index] = pending;
    while (_pages.length > capacity) {
      _pages.remove(_pages.keys.first)?.ignore();
    }
    return pending;
  }

  Future<void> warmAround(int index, int pageCount) async {
    if (pageCount <= 0) return;
    final int start = (index - 1).clamp(0, pageCount - 1).toInt();
    final int end = (index + 1).clamp(0, pageCount - 1).toInt();
    if (end < start) return;
    await Future.wait(<Future<Uint8List>>[
      for (int page = start; page <= end; page++) load(page),
    ]);
  }

  void clear() => _pages.clear();
}
