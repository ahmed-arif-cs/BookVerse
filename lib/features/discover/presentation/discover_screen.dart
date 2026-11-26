import 'package:flutter/material.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/empty_state.dart';

class DiscoverScreen extends StatelessWidget {
  const DiscoverScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return const Padding(
      padding: EdgeInsets.all(AppSpacing.pageHorizontal),
      child: EmptyState(
        icon: Icons.explore_outlined,
        title: 'A world of stories awaits',
        description: 'Browse curated books and find your next favorite in a later phase.',
      ),
    );
  }
}
