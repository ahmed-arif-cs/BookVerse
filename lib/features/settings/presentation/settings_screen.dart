import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../../../shared/widgets/error_state.dart';
import '../../../shared/widgets/section_header.dart';
import '../../library/application/library_providers.dart';
import '../../library/data/download_manager.dart';
import '../../reader/presentation/reader_settings_panel.dart';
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
        _PlaceholderSetting(
          icon: Icons.menu_book_outlined,
          title: 'Reader defaults',
          subtitle: 'Font, spacing, theme, and brightness',
          onTap: () => showReaderSettings(context),
        ),
        const _StorageSettingsTile(),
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

class _StorageSettingsTile extends ConsumerWidget {
  const _StorageSettingsTile();

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<int> size = ref.watch(downloadedSizeProvider);
    return Card(
      child: ListTile(
        contentPadding: const EdgeInsets.symmetric(
          horizontal: AppSpacing.medium,
          vertical: AppSpacing.small,
        ),
        leading: const Icon(
          Icons.storage_outlined,
          color: AppColors.primaryDark,
        ),
        title: const Text('Storage'),
        subtitle: Text(
          size.when(
            loading: () => 'Checking downloaded storage…',
            error: (Object error, StackTrace stackTrace) =>
                'Downloaded storage is unavailable',
            data: (int bytes) => '${_formatBytes(bytes)} used by downloads',
          ),
        ),
        trailing: TextButton(
          onPressed: size.value == null || size.value == 0
              ? null
              : () => _confirmClear(context, ref),
          child: const Text('Clear downloads'),
        ),
      ),
    );
  }

  Future<void> _confirmClear(BuildContext context, WidgetRef ref) async {
    final bool confirmed =
        await showDialog<bool>(
          context: context,
          builder: (BuildContext context) => AlertDialog(
            title: const Text('Clear downloaded books?'),
            content: const Text(
              'This removes downloaded files from this device. Bookmarks, history, and reading lists are kept.',
            ),
            actions: <Widget>[
              TextButton(
                onPressed: () => Navigator.pop(context, false),
                child: const Text('Cancel'),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(context, true),
                child: const Text('Clear downloads'),
              ),
            ],
          ),
        ) ??
        false;
    if (!confirmed) return;
    try {
      final DownloadManager manager = await ref.read(
        downloadManagerProvider.future,
      );
      await manager.clearDownloads();
      ref.invalidate(downloadedSizeProvider);
      ref.invalidate(downloadedBooksProvider);
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Downloaded files were cleared.')),
        );
      }
    } catch (error) {
      if (context.mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Could not clear downloads: $error')),
        );
      }
    }
  }
}

String _formatBytes(int bytes) {
  if (bytes < 1024) return '$bytes B';
  final double kibibytes = bytes / 1024;
  if (kibibytes < 1024) return '${kibibytes.toStringAsFixed(1)} KiB';
  final double mebibytes = kibibytes / 1024;
  if (mebibytes < 1024) return '${mebibytes.toStringAsFixed(1)} MiB';
  return '${(mebibytes / 1024).toStringAsFixed(2)} GiB';
}

class _PlaceholderSetting extends StatelessWidget {
  const _PlaceholderSetting({
    required this.icon,
    required this.title,
    required this.subtitle,
    this.onTap,
  });

  final IconData icon;
  final String title;
  final String subtitle;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    return ListTile(
      contentPadding: const EdgeInsets.symmetric(horizontal: AppSpacing.medium),
      leading: Icon(icon, color: AppColors.primaryDark),
      title: Text(title),
      subtitle: Text(subtitle),
      trailing: const Icon(Icons.chevron_right),
      onTap: onTap,
    );
  }
}
