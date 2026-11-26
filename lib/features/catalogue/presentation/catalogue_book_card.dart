import 'package:flutter/material.dart';

import '../../../core/theme/app_theme.dart';
import '../domain/book.dart';
import 'book_cover.dart';

class CatalogueBookCard extends StatelessWidget {
  const CatalogueBookCard({
    required this.book,
    required this.onTap,
    this.compact = false,
    super.key,
  });

  final Book book;
  final VoidCallback onTap;
  final bool compact;

  @override
  Widget build(BuildContext context) {
    return Card(
      clipBehavior: Clip.antiAlias,
      child: InkWell(
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(AppSpacing.small),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Expanded(
                child: SizedBox.expand(child: BookCover(book: book)),
              ),
              const SizedBox(height: AppSpacing.small),
              Text(
                book.title,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.titleMedium,
              ),
              Text(
                book.authorLabel,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.bodyMedium,
              ),
              if (!compact) ...<Widget>[
                const SizedBox(height: AppSpacing.xsmall),
                Text(
                  _licenseBadge(book),
                  maxLines: 1,
                  overflow: TextOverflow.ellipsis,
                  style: Theme.of(context).textTheme.labelLarge
                      ?.copyWith(color: AppColors.primaryDark),
                ),
              ],
            ],
          ),
        ),
      ),
    );
  }
}

String _licenseBadge(Book book) {
  if (book.license.startsWith('MOCK')) {
    return 'MOCK · Public Domain';
  }
  return book.license;
}
