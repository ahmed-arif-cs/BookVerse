import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';

class LoadingSkeleton extends StatelessWidget {
  const LoadingSkeleton({this.lines = 3, super.key});

  final int lines;

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: List<Widget>.generate(
        lines,
        (int index) => Padding(
          padding: const EdgeInsets.only(bottom: AppSpacing.medium),
          child: FractionallySizedBox(
            widthFactor: index == lines - 1 ? 0.62 : 1,
            child: Container(
              height: AppSpacing.large,
              decoration: BoxDecoration(
                color: AppColors.skeleton,
                borderRadius: BorderRadius.circular(AppRadii.small),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
