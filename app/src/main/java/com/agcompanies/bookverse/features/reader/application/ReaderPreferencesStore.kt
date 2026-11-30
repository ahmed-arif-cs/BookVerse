package com.agcompanies.bookverse.features.reader.application

import android.content.Context

enum class ReaderColorTheme { LIGHT, SEPIA, DARK }

enum class ReaderFontFamily { SYSTEM, SERIF, NASTALIQ }

data class ReaderPreferences(
    val fontSize: Float = 20f,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.NASTALIQ,
    val lineHeight: Float = 1.9f,
    val colorTheme: ReaderColorTheme = ReaderColorTheme.LIGHT,
    val brightness: Float = 1f,
)

class ReaderPreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): ReaderPreferences {
        return ReaderPreferences(
            fontSize = prefs.getFloat(KEY_FONT_SIZE, 20f).coerceIn(16f, 34f),
            fontFamily = parseEnum(prefs.getString(KEY_FONT_FAMILY, null), ReaderFontFamily.NASTALIQ),
            lineHeight = prefs.getFloat(KEY_LINE_HEIGHT, 1.9f).coerceIn(1.4f, 2.5f),
            colorTheme = parseEnum(prefs.getString(KEY_COLOR_THEME, null), ReaderColorTheme.LIGHT),
            brightness = prefs.getFloat(KEY_BRIGHTNESS, 1f).coerceIn(0.55f, 1f),
        )
    }

    fun save(preferences: ReaderPreferences) {
        prefs.edit()
            .putFloat(KEY_FONT_SIZE, preferences.fontSize)
            .putString(KEY_FONT_FAMILY, preferences.fontFamily.name)
            .putFloat(KEY_LINE_HEIGHT, preferences.lineHeight)
            .putString(KEY_COLOR_THEME, preferences.colorTheme.name)
            .putFloat(KEY_BRIGHTNESS, preferences.brightness)
            .apply()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
    }

    companion object {
        private const val PREFS_NAME = "bookverse_reader_prefs"
        private const val KEY_FONT_SIZE = "reader_font_size"
        private const val KEY_FONT_FAMILY = "reader_font_family"
        private const val KEY_LINE_HEIGHT = "reader_line_height"
        private const val KEY_COLOR_THEME = "reader_color_theme"
        private const val KEY_BRIGHTNESS = "reader_brightness"
    }
}
