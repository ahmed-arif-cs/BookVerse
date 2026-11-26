import 'package:flutter/material.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/empty_state.dart';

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
                EmptyState(
                  icon: Icons.download_outlined,
                  title: 'No downloads yet',
                  description:
                      'Books you save for offline reading will appear here.',
                ),
                EmptyState(
                  icon: Icons.bookmark_border,
                  title: 'No bookmarks yet',
                  description: 'Save a page or a book and find it here later.',
                ),
                EmptyState(
                  icon: Icons.history,
                  title: 'Your reading history is clear',
                  description: 'Books you open will be listed here.',
                ),
                EmptyState(
                  icon: Icons.list_alt,
                  title: 'Create a reading list',
                  description:
                      'Group books by mood, topic, or whatever inspires you.',
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}
