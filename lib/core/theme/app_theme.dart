import 'package:flutter/material.dart';

abstract final class AppColors {
  static const Color primary = Color(0xFF10B981);
  static const Color primaryDark = Color(0xFF047857);
  static const Color deepTeal = Color(0xFF064E3B);
  static const Color secondary = Color(0xFFA7F3D0);
  static const Color background = Color(0xFFF6FDFA);
  static const Color surface = Color(0xFFFFFFFF);
  static const Color textPrimary = Color(0xFF0F2A22);
  static const Color textSecondary = Color(0xFF5B7A6F);
  static const Color border = Color(0xFFD7EBE3);
  static const Color success = Color(0xFF16A34A);
  static const Color warning = Color(0xFFF59E0B);
  static const Color error = Color(0xFFDC2626);
  static const Color transparent = Color(0x00000000);
  static const Color glassSurface = Color(0xDFFFFFFF);
  static const Color glassBorder = Color(0xA6FFFFFF);
  static const Color skeleton = Color(0xFFE5F2EC);
  static const Color readerSepiaBackground = Color(0xFFF4ECD8);
  static const Color readerSepiaText = Color(0xFF3D3428);
  static const Color readerDarkBackground = Color(0xFF171A19);
  static const Color readerDarkText = Color(0xFFE8EEE9);
}

abstract final class AppRadii {
  static const double small = 10;
  static const double card = 16;
  static const double large = 24;
  static const double drawer = 28;
  static const double pill = 999;
}

abstract final class AppSpacing {
  static const double xsmall = 4;
  static const double small = 8;
  static const double medium = 12;
  static const double large = 16;
  static const double xlarge = 24;
  static const double xxlarge = 32;
  static const double pageHorizontal = 24;
  static const double drawerWidth = 330;
}

abstract final class AppEffects {
  static const double blurSigma = 16;
}

abstract final class AppTypography {
  static const TextTheme textTheme = TextTheme(
    displaySmall: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 36,
      fontWeight: FontWeight.w700,
      height: 1.12,
      letterSpacing: -0.8,
    ),
    headlineMedium: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 28,
      fontWeight: FontWeight.w700,
      height: 1.2,
      letterSpacing: -0.4,
    ),
    titleLarge: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 20,
      fontWeight: FontWeight.w700,
      height: 1.3,
    ),
    titleMedium: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 16,
      fontWeight: FontWeight.w600,
      height: 1.35,
    ),
    bodyLarge: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 16,
      height: 1.55,
    ),
    bodyMedium: TextStyle(
      color: AppColors.textSecondary,
      fontSize: 14,
      height: 1.5,
    ),
    labelLarge: TextStyle(
      color: AppColors.textPrimary,
      fontSize: 14,
      fontWeight: FontWeight.w600,
      height: 1.2,
    ),
  );
}

final ThemeData appTheme = ThemeData(
  useMaterial3: true,
  colorScheme: const ColorScheme.light(
    primary: AppColors.primary,
    onPrimary: AppColors.surface,
    primaryContainer: AppColors.secondary,
    onPrimaryContainer: AppColors.deepTeal,
    secondary: AppColors.primaryDark,
    onSecondary: AppColors.surface,
    secondaryContainer: AppColors.secondary,
    onSecondaryContainer: AppColors.deepTeal,
    surface: AppColors.surface,
    onSurface: AppColors.textPrimary,
    error: AppColors.error,
    onError: AppColors.surface,
  ),
  scaffoldBackgroundColor: AppColors.background,
  textTheme: AppTypography.textTheme,
  appBarTheme: AppBarTheme(
    backgroundColor: AppColors.background,
    foregroundColor: AppColors.textPrimary,
    surfaceTintColor: AppColors.transparent,
    centerTitle: false,
    titleTextStyle: AppTypography.textTheme.titleLarge,
  ),
  cardTheme: CardThemeData(
    color: AppColors.surface,
    elevation: 0,
    shape: RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(AppRadii.card),
      side: const BorderSide(color: AppColors.border),
    ),
  ),
  dividerTheme: const DividerThemeData(color: AppColors.border, thickness: 1),
  navigationBarTheme: const NavigationBarThemeData(
    backgroundColor: AppColors.transparent,
    surfaceTintColor: AppColors.transparent,
    indicatorColor: AppColors.secondary,
    elevation: 0,
    labelBehavior: NavigationDestinationLabelBehavior.alwaysShow,
  ),
  tabBarTheme: const TabBarThemeData(
    labelColor: AppColors.deepTeal,
    unselectedLabelColor: AppColors.textSecondary,
    indicatorColor: AppColors.primary,
    dividerColor: AppColors.border,
  ),
  switchTheme: SwitchThemeData(
    thumbColor: WidgetStateProperty.resolveWith((states) {
      if (states.contains(WidgetState.selected)) {
        return AppColors.surface;
      }
      return AppColors.textSecondary;
    }),
    trackColor: WidgetStateProperty.resolveWith((states) {
      if (states.contains(WidgetState.selected)) {
        return AppColors.primary;
      }
      return AppColors.border;
    }),
  ),
);
