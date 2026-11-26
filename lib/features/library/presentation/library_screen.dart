import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/theme/app_theme.dart';
import '../../../features/catalogue/domain/book.dart';
import '../../reader/domain/reader_document.dart';
import '../../../shared/widgets/empty_state.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/loading_skeleton.dart';
import '../application/library_providers.dart';
import '../data/app_database.dart';
import '../data/download_manager.dart';
import '../data/library_repository.dart';

class LibraryScreen extends StatelessWidget {
  const LibraryScreen({this.initialTabIndex = 0, super.key});

  final int initialTabIndex;

  @override
  Widget build(BuildContext context) {
    return DefaultTabController(
      length: 4,
      initialIndex: initialTabIndex,
      child: const Column(
        children: <Widget>[
          Padding(
            padding: EdgeInsets.symmetric(horizontal: AppSpacing.large),
            child: TabBar(
              isScrollable: true,
              tabs: <Widget>[
                Tab(text: 'Downloaded'),
                Tab(text: 'Bookmarks'),
                Tab(text: 'History'),
                Tab(text: 'Lists'),
              ],
            ),
          ),
          Expanded(
            child: TabBarView(
              children: <Widget>[
                _BookCollection(type: _BookCollectionType.downloads),
                _BookCollection(type: _BookCollectionType.bookmarks),
                _BookCollection(type: _BookCollectionType.history),
                _ReadingListsPanel(),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

enum _BookCollectionType { downloads, bookmarks, history }

class _BookmarkCollection extends ConsumerWidget {
  const _BookmarkCollection();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<List<ReaderBookmark>> state = ref.watch(
      readerBookmarksProvider,
    );
    return state.when(
      loading: () => const LoadingSkeleton(lines: 5),
      error: (Object error, StackTrace stackTrace) => ErrorState(
        title: 'Bookmarks could not be loaded',
        description: 'Check local storage and try again. $error',
      ),
      data: (List<ReaderBookmark> bookmarks) => bookmarks.isEmpty
          ? const EmptyState(
              icon: Icons.bookmark_border,
              title: 'No bookmarks yet',
              description: 'Save a position while reading to find it here.',
            )
          : ListView.builder(
              padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
              itemCount: bookmarks.length,
              itemBuilder: (BuildContext context, int index) {
                final ReaderBookmark bookmark = bookmarks[index];
                return Card(
                  child: ListTile(
                    leading: const Icon(Icons.bookmark_outline),
                    title: Text(
                      bookmark.bookTitle,
                      maxLines: 2,
                      overflow: TextOverflow.ellipsis,
                    ),
                    subtitle: Text(_bookmarkLabel(bookmark.location)),
                    onTap: () => context.push(
                      '/reader/${bookmark.bookId}',
                      extra: bookmark.location,
                    ),
                  ),
                );
              },
            ),
    );
  }
}

String _bookmarkLabel(String location) {
  if (location.startsWith('pdf:')) return 'Page ${location.substring(4)}';
  if (location.startsWith('epub:')) {
    final List<String> parts = location.split(':');
    final int chapter = parts.length > 1 ? int.tryParse(parts[1]) ?? 0 : 0;
    return 'Chapter ${chapter + 1}';
  }
  return 'Saved position';
}

class _BookCollection extends ConsumerWidget {
  const _BookCollection({required this.type});

  final _BookCollectionType type;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (type == _BookCollectionType.bookmarks) {
      return const _BookmarkCollection();
    }
    final AsyncValue<List<Book>> state = switch (type) {
      _BookCollectionType.downloads => ref.watch(downloadedBooksProvider),
      _BookCollectionType.bookmarks => ref.watch(bookmarkedBooksProvider),
      _BookCollectionType.history => ref.watch(readingHistoryProvider),
    };
    final String emptyTitle = switch (type) {
      _BookCollectionType.downloads => 'No downloads yet',
      _BookCollectionType.bookmarks => 'No bookmarks yet',
      _BookCollectionType.history => 'Your reading history is clear',
    };
    final String emptyDescription = switch (type) {
      _BookCollectionType.downloads =>
        'Books you save for offline reading will appear here.',
      _BookCollectionType.bookmarks =>
        'Save a book from its details to find it here later.',
      _BookCollectionType.history => 'Books you open will be listed here.',
    };
    return state.when(
      loading: () => const LoadingSkeleton(lines: 5),
      error: (Object error, StackTrace stackTrace) => ErrorState(
        title: 'Library could not be loaded',
        description: 'Check local storage and try again. $error',
      ),
      data: (List<Book> books) => books.isEmpty
          ? EmptyState(
              icon: _iconFor(type),
              title: emptyTitle,
              description: emptyDescription,
            )
          : ListView.builder(
              padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
              itemCount: books.length,
              itemBuilder: (BuildContext context, int index) => _BookTile(
                book: books[index],
                showDelete: type == _BookCollectionType.downloads,
              ),
            ),
    );
  }

  IconData _iconFor(_BookCollectionType type) => switch (type) {
    _BookCollectionType.downloads => Icons.download_outlined,
    _BookCollectionType.bookmarks => Icons.bookmark_border,
    _BookCollectionType.history => Icons.history,
  };
}

class _BookTile extends ConsumerWidget {
  const _BookTile({required this.book, this.showDelete = false});

  final Book book;
  final bool showDelete;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return Card(
      child: ListTile(
        leading: const Icon(Icons.menu_book_outlined),
        title: Text(book.title, maxLines: 2, overflow: TextOverflow.ellipsis),
        subtitle: Text(
          book.authorLabel,
          maxLines: 1,
          overflow: TextOverflow.ellipsis,
        ),
        onTap: () => context.push('/book/${book.id}'),
        trailing: showDelete
            ? IconButton(
                tooltip: 'Delete download',
                icon: const Icon(Icons.delete_outline),
                onPressed: () async {
                  final DownloadManager manager = await ref.read(
                    downloadManagerProvider.future,
                  );
                  await manager.delete(book.id);
                  ref.invalidate(downloadedBooksProvider);
                  ref.invalidate(downloadedSizeProvider);
                },
              )
            : null,
      ),
    );
  }
}

class _ReadingListsPanel extends ConsumerStatefulWidget {
  const _ReadingListsPanel();

  @override
  ConsumerState<_ReadingListsPanel> createState() => _ReadingListsPanelState();
}

class _ReadingListsPanelState extends ConsumerState<_ReadingListsPanel> {
  int? _selectedListId;

  @override
  Widget build(BuildContext context) {
    final int? selectedListId = _selectedListId;
    if (selectedListId != null) {
      return Column(
        children: <Widget>[
          ListTile(
            leading: const Icon(Icons.arrow_back),
            title: const Text('Reading list'),
            onTap: () => setState(() => _selectedListId = null),
          ),
          Expanded(child: _ListBooks(listId: selectedListId)),
        ],
      );
    }

    final AsyncValue<List<ReadingList>> state = ref.watch(readingListsProvider);
    return Column(
      children: <Widget>[
        Align(
          alignment: AlignmentDirectional.centerEnd,
          child: Padding(
            padding: const EdgeInsetsDirectional.only(
              end: AppSpacing.medium,
              top: AppSpacing.small,
            ),
            child: FilledButton.icon(
              onPressed: _createList,
              icon: const Icon(Icons.add),
              label: const Text('New list'),
            ),
          ),
        ),
        Expanded(
          child: state.when(
            loading: () => const LoadingSkeleton(lines: 4),
            error: (Object error, StackTrace stackTrace) => ErrorState(
              title: 'Reading lists could not be loaded',
              description: 'Check local storage and try again. $error',
            ),
            data: (List<ReadingList> lists) => lists.isEmpty
                ? const EmptyState(
                    icon: Icons.list_alt,
                    title: 'Create a reading list',
                    description:
                        'Group books by mood, topic, or whatever inspires you.',
                  )
                : ListView.builder(
                    padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
                    itemCount: lists.length,
                    itemBuilder: (BuildContext context, int index) {
                      final ReadingList list = lists[index];
                      return Card(
                        child: ListTile(
                          leading: const Icon(Icons.list_alt),
                          title: Text(list.name),
                          onTap: () =>
                              setState(() => _selectedListId = list.id),
                          trailing: PopupMenuButton<String>(
                            onSelected: (String action) =>
                                _handleListAction(action, list),
                            itemBuilder: (BuildContext context) =>
                                const <PopupMenuEntry<String>>[
                                  PopupMenuItem<String>(
                                    value: 'rename',
                                    child: Text('Rename'),
                                  ),
                                  PopupMenuItem<String>(
                                    value: 'delete',
                                    child: Text('Delete'),
                                  ),
                                ],
                          ),
                        ),
                      );
                    },
                  ),
          ),
        ),
      ],
    );
  }

  Future<void> _createList() async {
    final String? name = await _askForName(context, title: 'New reading list');
    if (name == null || name.trim().isEmpty) return;
    final LibraryRepository repository = await ref.read(
      libraryRepositoryProvider.future,
    );
    await repository.createReadingList(name);
    ref.invalidate(readingListsProvider);
  }

  Future<void> _handleListAction(String action, ReadingList list) async {
    final LibraryRepository repository = await ref.read(
      libraryRepositoryProvider.future,
    );
    if (!mounted) return;
    if (action == 'rename') {
      final String? name = await _askForName(
        context,
        title: 'Rename reading list',
        initialValue: list.name,
      );
      if (name == null || name.trim().isEmpty) return;
      await repository.renameReadingList(list.id, name);
    } else {
      final bool confirmed =
          await showDialog<bool>(
            context: context,
            builder: (BuildContext context) => AlertDialog(
              title: const Text('Delete reading list?'),
              content: Text(
                '“${list.name}” and its saved books will be removed.',
              ),
              actions: <Widget>[
                TextButton(
                  onPressed: () => Navigator.pop(context, false),
                  child: const Text('Cancel'),
                ),
                FilledButton(
                  onPressed: () => Navigator.pop(context, true),
                  child: const Text('Delete'),
                ),
              ],
            ),
          ) ??
          false;
      if (!confirmed) return;
      await repository.deleteReadingList(list.id);
    }
    ref.invalidate(readingListsProvider);
    ref.invalidate(readingListBooksProvider(list.id));
  }

  Future<String?> _askForName(
    BuildContext context, {
    required String title,
    String initialValue = '',
  }) async {
    final TextEditingController controller = TextEditingController(
      text: initialValue,
    );
    try {
      return await showDialog<String>(
        context: context,
        builder: (BuildContext context) => AlertDialog(
          title: Text(title),
          content: TextField(
            controller: controller,
            autofocus: true,
            maxLength: 50,
            decoration: const InputDecoration(labelText: 'List name'),
            onSubmitted: (String value) => Navigator.pop(context, value),
          ),
          actions: <Widget>[
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: const Text('Cancel'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, controller.text),
              child: const Text('Save'),
            ),
          ],
        ),
      );
    } finally {
      controller.dispose();
    }
  }
}

class _ListBooks extends ConsumerWidget {
  const _ListBooks({required this.listId});

  final int listId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return ref
        .watch(readingListBooksProvider(listId))
        .when(
          loading: () => const LoadingSkeleton(lines: 4),
          error: (Object error, StackTrace stackTrace) => const EmptyState(
            title: 'This list could not be loaded',
            description: 'Try opening the list again.',
          ),
          data: (List<Book> books) => books.isEmpty
              ? const EmptyState(
                  title: 'This list is empty',
                  description: 'Add a book from Book Details to get started.',
                )
              : ListView.builder(
                  padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
                  itemCount: books.length,
                  itemBuilder: (BuildContext context, int index) =>
                      _BookTile(book: books[index]),
                ),
        );
  }
}
