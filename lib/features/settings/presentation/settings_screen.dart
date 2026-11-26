import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/section_header.dart';
import '../application/reduce_effects_provider.dart';

class SettingsScreen extends ConsumerWidget {
  const SettingsScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<bool> effects = ref.watch(reduceEffectsProvider);
    final bool reduceEffects = effects.value ?? false;

    return ListView(
      padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
      children: <Widget>[
        const SectionHeader(title: 'Preferences'),
        const SizedBox(height: AppSpacing.small),
        const _PlaceholderSetting(
          icon: Icons.language,
          title: 'Language',
          subtitle: 'English · Urdu coming soon',
        ),
        const _PlaceholderSetting(
          icon: Icons.palette_outlined,
          title: 'Theme',
          subtitle: 'Mint light appearance',
        ),
        const _PlaceholderSetting(
          icon: Icons.menu_book_outlined,
          title: 'Reader defaults',
          subtitle: 'Reading preferences will be available later',
        ),
        const _PlaceholderSetting(
          icon: Icons.storage_outlined,
          title: 'Storage',
          subtitle: 'Manage offline books in a later phase',
        ),
        SwitchListTile.adaptive(
          contentPadding: const EdgeInsets.symmetric(
            horizontal: AppSpacing.medium,
          ),
          secondary: const Icon(Icons.blur_off_outlined),
          title: const Text('Reduce effects'),
          subtitle: const Text('Turn off glass blur for a simpler display'),
          value: reduceEffects,
          onChanged: effects.isLoading
              ? null
              : (bool enabled) => unawaited(
                  ref.read(reduceEffectsProvider.notifier).setEnabled(enabled),
                ),
        ),
        if (effects.hasError)
          const ErrorState(
            title: 'Preference could not be saved',
            description:
                'Check device storage and try changing this setting again.',
          ),
        const SizedBox(height: AppSpacing.large),
        const SectionHeader(title: 'About and support'),
        const SizedBox(height: AppSpacing.small),
        const _PlaceholderSetting(
          icon: Icons.privacy_tip_outlined,
          title: 'About / Privacy',
          subtitle: 'Project and privacy information',
        ),
        const _PlaceholderSetting(
          icon: Icons.copyright_outlined,
          title: 'Report copyright',
          subtitle: 'Copyright reporting details will be added later',
        ),
      ],
    );
  }
}

class _PlaceholderSetting extends StatelessWidget {
  const _PlaceholderSetting({
    required this.icon,
    required this.title,
    required this.subtitle,
  });

  final IconData icon;
  final String title;
  final String subtitle;

  @override
  Widget build(BuildContext context) {
    return ListTile(
      contentPadding: const EdgeInsets.symmetric(horizontal: AppSpacing.medium),
      leading: Icon(icon, color: AppColors.primaryDark),
      title: Text(title),
      subtitle: Text(subtitle),
      trailing: const Icon(Icons.chevron_right),
    );
  }
}
