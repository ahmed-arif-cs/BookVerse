import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:shared_preferences/shared_preferences.dart';

enum ReaderColorTheme { light, sepia, dark }

enum ReaderFontFamily { system, serif, nastaliq }

class ReaderPreferences {
  const ReaderPreferences({
    this.fontSize = 20,
    this.fontFamily = ReaderFontFamily.nastaliq,
    this.lineHeight = 1.9,
    this.colorTheme = ReaderColorTheme.light,
    this.brightness = 1,
  });

  final double fontSize;
  final ReaderFontFamily fontFamily;
  final double lineHeight;
  final ReaderColorTheme colorTheme;
  final double brightness;

  ReaderPreferences copyWith({
    double? fontSize,
    ReaderFontFamily? fontFamily,
    double? lineHeight,
    ReaderColorTheme? colorTheme,
    double? brightness,
  }) => ReaderPreferences(
    fontSize: fontSize ?? this.fontSize,
    fontFamily: fontFamily ?? this.fontFamily,
    lineHeight: lineHeight ?? this.lineHeight,
    colorTheme: colorTheme ?? this.colorTheme,
    brightness: brightness ?? this.brightness,
  );
}

final AsyncNotifierProvider<ReaderPreferencesController, ReaderPreferences>
readerPreferencesProvider =
    AsyncNotifierProvider<ReaderPreferencesController, ReaderPreferences>(
      ReaderPreferencesController.new,
    );

class ReaderPreferencesController extends AsyncNotifier<ReaderPreferences> {
  static const String _fontSizeKey = 'reader_font_size';
  static const String _fontFamilyKey = 'reader_font_family';
  static const String _lineHeightKey = 'reader_line_height';
  static const String _colorThemeKey = 'reader_color_theme';
  static const String _brightnessKey = 'reader_brightness';

  @override
  Future<ReaderPreferences> build() async {
    final SharedPreferences preferences = await SharedPreferences.getInstance();
    return ReaderPreferences(
      fontSize: preferences.getDouble(_fontSizeKey) ?? 20,
      fontFamily: _enumValue(
        ReaderFontFamily.values,
        preferences.getString(_fontFamilyKey),
        ReaderFontFamily.nastaliq,
      ),
      lineHeight: preferences.getDouble(_lineHeightKey) ?? 1.9,
      colorTheme: _enumValue(
        ReaderColorTheme.values,
        preferences.getString(_colorThemeKey),
        ReaderColorTheme.light,
      ),
      brightness: preferences.getDouble(_brightnessKey) ?? 1,
    );
  }

  Future<void> setFontSize(double value) async => _save(
    (ReaderPreferences current) => current.copyWith(fontSize: value),
    (SharedPreferences preferences) =>
        preferences.setDouble(_fontSizeKey, value),
  );

  Future<void> setFontFamily(ReaderFontFamily value) async => _save(
    (ReaderPreferences current) => current.copyWith(fontFamily: value),
    (SharedPreferences preferences) =>
        preferences.setString(_fontFamilyKey, value.name),
  );

  Future<void> setLineHeight(double value) async => _save(
    (ReaderPreferences current) => current.copyWith(lineHeight: value),
    (SharedPreferences preferences) =>
        preferences.setDouble(_lineHeightKey, value),
  );

  Future<void> setColorTheme(ReaderColorTheme value) async => _save(
    (ReaderPreferences current) => current.copyWith(colorTheme: value),
    (SharedPreferences preferences) =>
        preferences.setString(_colorThemeKey, value.name),
  );

  Future<void> setBrightness(double value) async => _save(
    (ReaderPreferences current) => current.copyWith(brightness: value),
    (SharedPreferences preferences) =>
        preferences.setDouble(_brightnessKey, value),
  );

  Future<void> _save(
    ReaderPreferences Function(ReaderPreferences current) update,
    Future<bool> Function(SharedPreferences preferences) persist,
  ) async {
    try {
      final SharedPreferences preferences =
          await SharedPreferences.getInstance();
      if (!await persist(preferences)) {
        throw StateError('The reader preference could not be saved.');
      }
      state = AsyncData<ReaderPreferences>(
        update(state.value ?? const ReaderPreferences()),
      );
    } catch (error, stackTrace) {
      state = AsyncError<ReaderPreferences>(error, stackTrace);
    }
  }
}

T _enumValue<T extends Enum>(List<T> values, String? value, T fallback) {
  for (final T candidate in values) {
    if (candidate.name == value) return candidate;
  }
  return fallback;
}
