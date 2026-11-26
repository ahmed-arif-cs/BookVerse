import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/theme/app_theme.dart';
import '../application/catalogue_providers.dart';

class CatalogueDebugControls extends ConsumerWidget {
  const CatalogueDebugControls({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (!kDebugMode) {
      return const SizedBox.shrink();
    }
    final CatalogueDebugState selected = ref.watch(catalogueDebugProvider);

    return Padding(
      padding: const EdgeInsets.only(bottom: AppSpacing.medium),
      child: DropdownButtonFormField<CatalogueDebugState>(
        key: const ValueKey<String>('catalogue-debug-state'),
        initialValue: selected,
        decoration: const InputDecoration(
          labelText: 'Debug state',
          border: OutlineInputBorder(),
          contentPadding: EdgeInsets.symmetric(
            horizontal: AppSpacing.medium,
            vertical: AppSpacing.small,
          ),
        ),
        items: CatalogueDebugState.values
            .map(
              (CatalogueDebugState state) =>
                  DropdownMenuItem<CatalogueDebugState>(
                    value: state,
                    child: Text(state.name),
                  ),
            )
            .toList(),
        onChanged: (CatalogueDebugState? state) {
          if (state != null) {
            ref.read(catalogueDebugProvider.notifier).select(state);
          }
        },
      ),
    );
  }
}
