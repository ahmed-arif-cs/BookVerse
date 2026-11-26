import 'package:flutter/material.dart';

import '../../core/theme/app_theme.dart';

enum PillButtonVariant { primary, secondary, outlined }

class PillButton extends StatelessWidget {
  const PillButton({
    required this.label,
    required this.onPressed,
    this.variant = PillButtonVariant.primary,
    this.icon,
    super.key,
  }) : tooltip = null;

  const PillButton.icon({
    required this.icon,
    required this.tooltip,
    required this.onPressed,
    super.key,
  }) : label = null,
       variant = PillButtonVariant.primary;

  final String? label;
  final IconData? icon;
  final String? tooltip;
  final VoidCallback? onPressed;
  final PillButtonVariant variant;

  @override
  Widget build(BuildContext context) {
    final Color foreground = switch (variant) {
      PillButtonVariant.primary => AppColors.surface,
      PillButtonVariant.secondary => AppColors.deepTeal,
      PillButtonVariant.outlined => AppColors.primaryDark,
    };
    final ButtonStyle style = FilledButton.styleFrom(
      foregroundColor: foreground,
      backgroundColor: switch (variant) {
        PillButtonVariant.primary => AppColors.primaryDark,
        PillButtonVariant.secondary => AppColors.secondary,
        PillButtonVariant.outlined => AppColors.transparent,
      },
      side: variant == PillButtonVariant.outlined
          ? const BorderSide(color: AppColors.primaryDark)
          : BorderSide.none,
      padding: const EdgeInsets.symmetric(
        horizontal: AppSpacing.xlarge,
        vertical: AppSpacing.medium,
      ),
      shape: RoundedRectangleBorder(
        borderRadius: BorderRadius.circular(AppRadii.pill),
      ),
    );

    if (label == null) {
      return IconButton.filled(
        tooltip: tooltip,
        onPressed: onPressed,
        style: IconButton.styleFrom(
          foregroundColor: foreground,
          backgroundColor: AppColors.secondary,
        ),
        icon: Icon(icon),
      );
    }

    return FilledButton(
      onPressed: onPressed,
      style: style,
      child: Row(
        mainAxisSize: MainAxisSize.min,
        children: <Widget>[
          if (icon case final IconData iconData) ...<Widget>[
            Icon(iconData),
            const SizedBox(width: AppSpacing.small),
          ],
          Text(label!),
        ],
      ),
    );
  }
}
