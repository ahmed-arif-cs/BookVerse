import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../application/reader_preferences_provider.dart';

Future<void> showReaderSettings(BuildContext context) =>
    showModalBottomSheet<void>(
      context: context,
      isScrollControlled: true,
      useSafeArea: true,
      builder: (BuildContext context) => const ReaderSettingsPanel(),
    );

class ReaderSettingsPanel extends ConsumerWidget {
  const ReaderSettingsPanel({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final AsyncValue<ReaderPreferences> state = ref.watch(
      readerPreferencesProvider,
    );
    final ReaderPreferences settings = state.value ?? const ReaderPreferences();
    final ReaderPreferencesController controller = ref.read(
      readerPreferencesProvider.notifier,
    );

    return SingleChildScrollView(
      padding: const EdgeInsets.all(AppSpacing.pageHorizontal),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          Text(
            'Reader appearance',
            style: Theme.of(context).textTheme.titleLarge,
          ),
          const SizedBox(height: AppSpacing.medium),
          Text('Font size · ${settings.fontSize.round()}'),
          Slider(
            min: 16,
            max: 34,
            divisions: 18,
            value: settings.fontSize,
            onChanged: (double value) =>
                unawaited(controller.setFontSize(value)),
          ),
          DropdownButtonFormField<ReaderFontFamily>(
            initialValue: settings.fontFamily,
            decoration: const InputDecoration(labelText: 'Font family'),
            items: ReaderFontFamily.values
                .map(
                  (ReaderFontFamily family) =>
                      DropdownMenuItem<ReaderFontFamily>(
                        value: family,
                        child: Text(_fontLabel(family)),
                      ),
                )
                .toList(growable: false),
            onChanged: (ReaderFontFamily? value) {
              if (value != null) unawaited(controller.setFontFamily(value));
            },
          ),
          const SizedBox(height: AppSpacing.medium),
          Text('Line spacing · ${settings.lineHeight.toStringAsFixed(1)}'),
          Slider(
            min: 1.4,
            max: 2.5,
            divisions: 11,
            value: settings.lineHeight,
            onChanged: (double value) =>
                unawaited(controller.setLineHeight(value)),
          ),
          const SizedBox(height: AppSpacing.small),
          SegmentedButton<ReaderColorTheme>(
            segments: const <ButtonSegment<ReaderColorTheme>>[
              ButtonSegment<ReaderColorTheme>(
                value: ReaderColorTheme.light,
                label: Text('Light'),
              ),
              ButtonSegment<ReaderColorTheme>(
                value: ReaderColorTheme.sepia,
                label: Text('Sepia'),
              ),
              ButtonSegment<ReaderColorTheme>(
                value: ReaderColorTheme.dark,
                label: Text('Dark'),
              ),
            ],
            selected: <ReaderColorTheme>{settings.colorTheme},
            onSelectionChanged: (Set<ReaderColorTheme> selected) =>
                controller.setColorTheme(selected.single),
          ),
          const SizedBox(height: AppSpacing.medium),
          Text('Brightness · ${(settings.brightness * 100).round()}%'),
          Slider(
            min: 0.55,
            max: 1,
            divisions: 9,
            value: settings.brightness,
            onChanged: (double value) => controller.setBrightness(value),
          ),
          if (state.hasError)
            Text(
              'Reader settings could not be saved.',
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          const SizedBox(height: AppSpacing.large),
        ],
      ),
    );
  }
}

String _fontLabel(ReaderFontFamily family) => switch (family) {
  ReaderFontFamily.system => 'System',
  ReaderFontFamily.serif => 'Serif',
  ReaderFontFamily.nastaliq => 'Noto Nastaliq Urdu',
};
