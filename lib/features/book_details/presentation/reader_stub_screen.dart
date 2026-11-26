import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/logging/app_logger.dart';
import '../../../core/theme/app_theme.dart';
import '../../catalogue/application/catalogue_providers.dart';
import '../../catalogue/domain/book.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/library_repository.dart';

class ReaderStubScreen extends ConsumerStatefulWidget {
  const ReaderStubScreen({required this.bookId, super.key});

  final String bookId;

  @override
  ConsumerState<ReaderStubScreen> createState() => _ReaderStubScreenState();
}

class _ReaderStubScreenState extends ConsumerState<ReaderStubScreen> {
  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addPostFrameCallback((_) {
      unawaited(_recordOpen());
    });
  }

  @override
  Widget build(BuildContext context) {
    return const Center(
      child: Padding(
        padding: EdgeInsets.all(AppSpacing.pageHorizontal),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: <Widget>[
            Icon(Icons.menu_book_outlined, size: 56),
            SizedBox(height: AppSpacing.large),
            Text('READER STUB'),
            SizedBox(height: AppSpacing.small),
            Text(
              'Reading content is not implemented in this phase. This open is saved in your local reading history.',
              textAlign: TextAlign.center,
            ),
          ],
        ),
      ),
    );
  }

  Future<void> _recordOpen() async {
    try {
      final Book? book = await ref.read(
        catalogueBookProvider(widget.bookId).future,
      );
      if (book == null) return;
      final LibraryRepository repository = await ref.read(
        libraryRepositoryProvider.future,
      );
      await repository.cacheBook(book);
      await repository.recordHistory(book.id);
      await repository.saveProgress(
        bookId: book.id,
        location: 'start',
        percentage: 0,
      );
      ref.invalidate(readingHistoryProvider);
      ref.invalidate(continueReadingProvider);
    } catch (error, stackTrace) {
      appLogger.e(
        'Could not record reader open',
        error: error,
        stackTrace: stackTrace,
      );
    }
  }
}
