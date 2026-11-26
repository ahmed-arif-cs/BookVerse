import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';
import 'glass_container.dart';

class AppCard extends StatelessWidget {
  const AppCard({
    required this.child,
    this.padding = const EdgeInsets.all(AppSpacing.large),
    super.key,
  });

  final Widget child;
  final EdgeInsetsGeometry padding;

  @override
  Widget build(BuildContext context) {
    return GlassContainer(
      padding: padding,
      borderRadius: AppRadii.card,
      child: child,
    );
  }
}
