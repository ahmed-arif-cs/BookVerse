package com.agcompanies.bookverse.core.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.os.LocaleListCompat
import java.util.Locale

enum class AppLanguageMode(val code: String?) {
    SYSTEM(null),
    ENGLISH("en"),
    URDU("ur");

    companion object {
        fun fromCode(value: String?): AppLanguageMode = when (value) {
            "en" -> ENGLISH
            "ur" -> URDU
            else -> SYSTEM
        }
    }
}

class AppLanguageManager(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadMode(): AppLanguageMode {
        return AppLanguageMode.fromCode(prefs.getString(KEY_LANGUAGE, null))
    }

    fun saveMode(mode: AppLanguageMode) {
        if (mode.code == null) {
            prefs.edit().remove(KEY_LANGUAGE).apply()
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        } else {
            prefs.edit().putString(KEY_LANGUAGE, mode.code).apply()
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(mode.code))
        }
    }

    fun resolveEffectiveLocale(mode: AppLanguageMode, systemLocale: Locale = Locale.getDefault()): Locale {
        return when (mode) {
            AppLanguageMode.ENGLISH -> Locale.forLanguageTag("en")
            AppLanguageMode.URDU -> Locale.forLanguageTag("ur")
            AppLanguageMode.SYSTEM -> {
                if (systemLocale.language == "ur") Locale.forLanguageTag("ur")
                else Locale.forLanguageTag("en")
            }
        }
    }

    fun createLocalizedContext(baseContext: Context, locale: Locale): Context {
        val configuration = Configuration(baseContext.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return baseContext.createConfigurationContext(configuration)
    }

    fun layoutDirectionFor(locale: Locale): LayoutDirection {
        return if (locale.language == "ur") LayoutDirection.Rtl else LayoutDirection.Ltr
    }

    companion object {
        private const val PREFS_NAME = "bookverse_settings"
        private const val KEY_LANGUAGE = "app_language_mode"
    }
}
