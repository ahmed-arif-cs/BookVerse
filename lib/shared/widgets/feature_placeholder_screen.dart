import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';
import 'empty_state.dart';

class FeaturePlaceholderScreen extends StatelessWidget {
  const FeaturePlaceholderScreen({
    required this.title,
    this.isStub = false,
    super.key,
  });

  final String title;
  final bool isStub;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
      child: EmptyState(
        title: isStub ? '$title · STUB' : 'Coming soon',
        description: isStub
            ? 'STUB: This action is intentionally not implemented in this phase.'
            : '$title will be available in a future phase.',
      ),
    );
  }
}
