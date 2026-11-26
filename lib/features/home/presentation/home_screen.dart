import 'package:flutter/material.dart';
import 'package:go_router/go_router.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/app_card.dart';
import '../../../shared/widgets/pill_button.dart';
import '../../../shared/widgets/section_header.dart';

class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key});

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.fromLTRB(
        AppSpacing.pageHorizontal,
        AppSpacing.xlarge,
        AppSpacing.pageHorizontal,
        AppSpacing.xxlarge,
      ),
      children: <Widget>[
        Text(
          'YOUR PERSONAL READING SPACE',
          style: Theme.of(context).textTheme.labelLarge
              ?.copyWith(color: AppColors.primaryDark, letterSpacing: 1.4),
        ),
        const SizedBox(height: AppSpacing.medium),
        Text(
          'Make room for\na new world.',
          style: Theme.of(context).textTheme.displaySmall,
        ),
        const SizedBox(height: AppSpacing.small),
        Text(
          'A quieter place for the stories you love.',
          style: Theme.of(context).textTheme.bodyLarge,
        ),
        const SizedBox(height: AppSpacing.xlarge),
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: <Widget>[
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: AppSpacing.medium,
                  vertical: AppSpacing.small,
                ),
                decoration: BoxDecoration(
                  color: AppColors.secondary,
                  borderRadius: BorderRadius.circular(AppRadii.pill),
                ),
                child: Text(
                  'A FRESH START',
                  style: Theme.of(context).textTheme.labelLarge
                      ?.copyWith(color: AppColors.deepTeal, letterSpacing: 0.8),
                ),
              ),
              const SizedBox(height: AppSpacing.large),
              Text(
                'Your next favorite is out there.',
                style: Theme.of(context).textTheme.titleLarge,
              ),
              const SizedBox(height: AppSpacing.small),
              Text(
                'Explore the shelves and find a story worth staying up for.',
                style: Theme.of(context).textTheme.bodyMedium,
              ),
              const SizedBox(height: AppSpacing.large),
              PillButton(
                label: 'Explore books',
                icon: Icons.arrow_forward,
                onPressed: () => context.go('/discover'),
              ),
            ],
          ),
        ),
        const SizedBox(height: AppSpacing.xxlarge),
        const SectionHeader(title: 'Your reading nook'),
        const SizedBox(height: AppSpacing.medium),
        AppCard(
          child: Row(
            children: <Widget>[
              Container(
                width: 48,
                height: 48,
                decoration: BoxDecoration(
                  color: AppColors.secondary,
                  borderRadius: BorderRadius.circular(AppRadii.card),
                ),
                child: const Icon(
                  Icons.auto_stories_outlined,
                  color: AppColors.deepTeal,
                ),
              ),
              const SizedBox(width: AppSpacing.large),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: <Widget>[
                    Text(
                      'Your shelves are ready',
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                    const SizedBox(height: AppSpacing.xsmall),
                    Text(
                      'Books you keep will live here.',
                      style: Theme.of(context).textTheme.bodyMedium,
                    ),
                  ],
                ),
              ),
              IconButton(
                tooltip: 'Open library',
                onPressed: () => context.go('/library'),
                icon: const Icon(Icons.arrow_forward),
              ),
            ],
          ),
        ),
      ],
    );
  }
}
