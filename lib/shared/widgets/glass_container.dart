import 'dart:ui';

import 'package:flutter/material.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../core/theme/app_theme.dart';
import '../../features/settings/application/reduce_effects_provider.dart';

class GlassContainer extends ConsumerWidget {
  const GlassContainer({
    required this.child,
    this.padding,
    this.borderRadius = AppRadii.card,
    this.border = true,
    super.key,
  });

  final Widget child;
  final EdgeInsetsGeometry? padding;
  final double borderRadius;
  final bool border;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final bool reduceEffects = ref
        .watch(reduceEffectsProvider)
        .when(
          data: (bool enabled) => enabled,
          loading: () => true,
          error: (Object error, StackTrace stackTrace) => true,
        );
    final bool reduceMotion =
        MediaQuery.maybeOf(context)?.disableAnimations ?? false;
    final BorderRadius radius = BorderRadius.circular(borderRadius);
    final BoxDecoration decoration = BoxDecoration(
      color: reduceEffects || reduceMotion
          ? AppColors.surface
          : AppColors.glassSurface,
      borderRadius: radius,
      border: border ? Border.all(color: AppColors.glassBorder) : null,
    );
    final Widget content = Padding(
      padding: padding ?? EdgeInsets.zero,
      child: child,
    );

    if (reduceEffects || reduceMotion) {
      return Container(decoration: decoration, child: content);
    }

    return ClipRRect(
      borderRadius: radius,
      child: BackdropFilter(
        filter: ImageFilter.blur(
          sigmaX: AppEffects.blurSigma,
          sigmaY: AppEffects.blurSigma,
        ),
        child: Container(decoration: decoration, child: content),
      ),
    );
  }
}
