import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:go_router/go_router.dart';

import '../../../core/theme/app_theme.dart';
import '../../catalogue/application/catalogue_providers.dart';
import '../../catalogue/domain/book.dart';
import '../../catalogue/presentation/book_cover.dart';
import '../../catalogue/presentation/catalogue_debug_controls.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/app_database.dart';
import '../../library/data/download_manager.dart';
import '../../library/data/library_repository.dart';
import '../../../shared/widgets/empty_state.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/loading_skeleton.dart';
import '../../../shared/widgets/pill_button.dart';

class BookDetailsScreen extends ConsumerWidget {
  const BookDetailsScreen({required this.bookId, super.key});

  final String bookId;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<Book?> bookState = ref.watch(
      catalogueBookProvider(bookId),
    );
    final CatalogueDebugState debugState = ref.watch(catalogueDebugProvider);

    if (debugState == CatalogueDebugState.loading) {
      return const Padding(
        padding: EdgeInsets.all(AppSpacing.pageHorizontal),
        child: LoadingSkeleton(lines: 7),
      );
    }
    if (debugState == CatalogueDebugState.empty) {
      return const EmptyState(
        title: 'Book not found',
        description: 'This sample book is not available in the catalogue.',
      );
    }
    if (debugState == CatalogueDebugState.error) {
      return _DetailsErrorState(
        onRetry: () => ref.invalidate(catalogueBookProvider(bookId)),
      );
    }

    return bookState.when(
      loading: () => const Padding(
        padding: EdgeInsets.all(AppSpacing.pageHorizontal),
        child: LoadingSkeleton(lines: 7),
      ),
      error: (Object error, StackTrace stackTrace) => _DetailsErrorState(
        onRetry: () => ref.invalidate(catalogueBookProvider(bookId)),
      ),
      data: (Book? book) => book == null
          ? const EmptyState(
              title: 'Book not found',
              description:
                  'This sample book is not available in the catalogue.',
            )
          : _BookDetails(
              book: book,
              showOffline: debugState == CatalogueDebugState.offline,
            ),
    );
  }
}

class _BookDetails extends ConsumerStatefulWidget {
  const _BookDetails({required this.book, required this.showOffline});

  final Book book;
  final bool showOffline;

  @override
  ConsumerState<_BookDetails> createState() => _BookDetailsState();
}

class _BookDetailsState extends ConsumerState<_BookDetails> {
  bool _downloadRunning = false;
  double _progress = 0;
  bool _operationRunning = false;

  Book get book => widget.book;

  @override
  Widget build(BuildContext context) {
    final AsyncValue<Download?> downloadState = ref.watch(
      downloadRecordProvider(book.id),
    );
    final AsyncValue<bool> bookmarkState = ref.watch(
      bookmarkedProvider(book.id),
    );
    final Download? download = downloadState.value;
    final bool completed = download?.status == DownloadStatus.completed.name;
    final bool active =
        _downloadRunning ||
        download?.status == DownloadStatus.downloading.name ||
        download?.status == DownloadStatus.queued.name;
    final bool paused = download?.status == DownloadStatus.paused.name;

    return ListView(
      padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
      children: <Widget>[
        const CatalogueDebugControls(),
        if (widget.showOffline)
          Container(
            margin: const EdgeInsets.only(bottom: AppSpacing.large),
            padding: const EdgeInsets.all(AppSpacing.medium),
            decoration: BoxDecoration(
              color: AppColors.secondary,
              borderRadius: BorderRadius.circular(AppRadii.card),
            ),
            child: const Text('Offline simulation · showing MOCK details'),
          ),
        Center(
          child: SizedBox(
            width: 208,
            child: AspectRatio(aspectRatio: 0.68, child: BookCover(book: book)),
          ),
        ),
        const SizedBox(height: AppSpacing.large),
        Text(book.title, style: Theme.of(context).textTheme.headlineMedium),
        const SizedBox(height: AppSpacing.xsmall),
        Text(book.authorLabel, style: Theme.of(context).textTheme.bodyLarge),
        const SizedBox(height: AppSpacing.small),
        Text(
          'MOCK DATA · ${book.language.name.toUpperCase()} · ${book.format.name.toUpperCase()}',
        ),
        const SizedBox(height: AppSpacing.large),
        if (active || paused)
          Padding(
            padding: const EdgeInsets.only(bottom: AppSpacing.medium),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                LinearProgressIndicator(
                  value: _downloadRunning ? _progress : download?.progress,
                ),
                const SizedBox(height: AppSpacing.xsmall),
                Text(
                  '${((_downloadRunning ? _progress : download?.progress ?? 0) * 100).round()}% downloaded',
                ),
              ],
            ),
          ),
        if (download?.error != null)
          Padding(
            padding: const EdgeInsets.only(bottom: AppSpacing.medium),
            child: Text(
              download!.error!,
              style: Theme.of(context).textTheme.bodyMedium
                  ?.copyWith(color: Theme.of(context).colorScheme.error),
            ),
          ),
        Wrap(
          spacing: AppSpacing.small,
          runSpacing: AppSpacing.small,
          children: <Widget>[
            if (completed)
              FilledButton.icon(
                onPressed: () => context.push('/reader/${book.id}'),
                icon: const Icon(Icons.menu_book_outlined),
                label: const Text('Read'),
              )
            else
              FilledButton.icon(
                onPressed: _operationRunning || active
                    ? null
                    : () => _startDownload(),
                icon: Icon(paused ? Icons.play_arrow : Icons.download_outlined),
                label: Text(
                  paused
                      ? 'Resume'
                      : download?.status == DownloadStatus.failed.name
                      ? 'Retry'
                      : 'Download',
                ),
              ),
            if (active || paused)
              OutlinedButton.icon(
                onPressed: _operationRunning
                    ? null
                    : () => active ? _pauseDownload() : _cancelDownload(),
                icon: Icon(active ? Icons.pause : Icons.close),
                label: Text(active ? 'Pause' : 'Cancel'),
              ),
            if (completed)
              OutlinedButton.icon(
                onPressed: _operationRunning ? null : _deleteDownload,
                icon: const Icon(Icons.delete_outline),
                label: const Text('Delete'),
              ),
            OutlinedButton.icon(
              onPressed: bookmarkState.isLoading ? null : _toggleBookmark,
              icon: Icon(
                bookmarkState.value == true
                    ? Icons.bookmark
                    : Icons.bookmark_border,
              ),
              label: Text(
                bookmarkState.value == true ? 'Bookmarked' : 'Bookmark',
              ),
            ),
            OutlinedButton.icon(
              onPressed: _operationRunning ? null : _addToList,
              icon: const Icon(Icons.playlist_add),
              label: const Text('Add to list'),
            ),
          ],
        ),
        const SizedBox(height: AppSpacing.xlarge),
        Text('About this book', style: Theme.of(context).textTheme.titleLarge),
        const SizedBox(height: AppSpacing.small),
        Text(book.description, style: Theme.of(context).textTheme.bodyLarge),
        const SizedBox(height: AppSpacing.xlarge),
        Text(
          'License and attribution',
          style: Theme.of(context).textTheme.titleLarge,
        ),
        const SizedBox(height: AppSpacing.small),
        Card(
          child: Padding(
            padding: const EdgeInsets.all(AppSpacing.large),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: <Widget>[
                _MetadataRow(label: 'Source', value: book.source),
                const Divider(),
                _MetadataRow(label: 'License', value: book.license),
                const Divider(),
                _MetadataRow(label: 'Attribution', value: book.attribution),
                const Divider(),
                _MetadataRow(
                  label: 'Permission status',
                  value: book.permissionStatus,
                ),
              ],
            ),
          ),
        ),
      ],
    );
  }

  Future<void> _startDownload() async {
    setState(() {
      _operationRunning = true;
      _downloadRunning = true;
      _progress = 0;
    });
    try {
      final DownloadManager manager = await ref.read(
        downloadManagerProvider.future,
      );
      await manager.download(
        book,
        onProgress: (double progress) {
          if (mounted) setState(() => _progress = progress);
        },
      );
    } catch (error) {
      _showMessage('Download could not start: $error');
    } finally {
      if (mounted) {
        setState(() {
          _operationRunning = false;
          _downloadRunning = false;
        });
        _refreshLocalData();
      }
    }
  }

  Future<void> _pauseDownload() async {
    await _runManagerAction(
      (DownloadManager manager) => manager.pause(book.id),
    );
  }

  Future<void> _cancelDownload() async {
    await _runManagerAction(
      (DownloadManager manager) => manager.cancel(book.id),
    );
  }

  Future<void> _deleteDownload() async {
    await _runManagerAction(
      (DownloadManager manager) => manager.delete(book.id),
    );
  }

  Future<void> _runManagerAction(
    Future<void> Function(DownloadManager manager) action,
  ) async {
    setState(() => _operationRunning = true);
    try {
      final DownloadManager manager = await ref.read(
        downloadManagerProvider.future,
      );
      await action(manager);
    } catch (error) {
      _showMessage('The download action failed: $error');
    } finally {
      if (mounted) {
        setState(() => _operationRunning = false);
        _refreshLocalData();
      }
    }
  }

  Future<void> _toggleBookmark() async {
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.cacheBook(book);
      await repository.toggleBookmark(book.id);
      ref.invalidate(bookmarkedProvider(book.id));
      ref.invalidate(bookmarkedBooksProvider);
    } catch (error) {
      _showMessage('Bookmark could not be saved: $error');
    }
  }

  Future<void> _addToList() async {
    try {
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.cacheBook(book);
      final List<ReadingList> lists = await repository.getReadingLists();
      if (!mounted) return;
      if (lists.isEmpty) {
        _showMessage('Create a reading list in My Library first.');
        return;
      }
      final int? selected = await showDialog<int>(
        context: context,
        builder: (BuildContext context) => SimpleDialog(
          title: const Text('Add to reading list'),
          children: <Widget>[
            for (final ReadingList list in lists)
              SimpleDialogOption(
                onPressed: () => Navigator.pop(context, list.id),
                child: Text(list.name),
              ),
          ],
        ),
      );
      if (selected == null) return;
      await repository.addBookToList(selected, book.id);
      ref.invalidate(readingListBooksProvider(selected));
      _showMessage('Added to reading list.');
    } catch (error) {
      _showMessage('The book could not be added to a list: $error');
    }
  }

  void _refreshLocalData() {
    ref.invalidate(downloadRecordProvider(book.id));
    ref.invalidate(downloadedBooksProvider);
    ref.invalidate(downloadedSizeProvider);
  }

  void _showMessage(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(message)));
  }
}

class _MetadataRow extends StatelessWidget {
  const _MetadataRow({required this.label, required this.value});

  final String label;
  final String value;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: AppSpacing.small),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: <Widget>[
          Text(label, style: Theme.of(context).textTheme.labelLarge),
          const SizedBox(height: AppSpacing.xsmall),
          Text(value, style: Theme.of(context).textTheme.bodyMedium),
        ],
      ),
    );
  }
}

class _DetailsErrorState extends StatelessWidget {
  const _DetailsErrorState({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          const ErrorState(
            title: 'Book details are unavailable',
            description: 'Please retry loading this sample book.',
          ),
          PillButton(label: 'Retry', onPressed: onRetry),
        ],
      ),
    );
  }
}
