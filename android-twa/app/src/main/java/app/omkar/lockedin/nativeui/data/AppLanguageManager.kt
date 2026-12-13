package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

object AppLanguageManager {
    const val PREFS_NAME = "lockedin_prefs"
    const val KEY_APP_LANGUAGE = "app_language"

    const val LANG_SYSTEM = "system"
    const val LANG_ENGLISH = "en"
    const val LANG_HINDI = "hi"

    val supportedChoices = listOf(LANG_SYSTEM, LANG_ENGLISH, LANG_HINDI)

    fun normalizeChoice(choice: String?): String = when (choice?.lowercase(Locale.ROOT)) {
        LANG_ENGLISH -> LANG_ENGLISH
        LANG_HINDI -> LANG_HINDI
        else -> LANG_SYSTEM
    }

    fun resolveLanguageTag(choice: String?, systemLocale: Locale = Locale.getDefault()): String {
        return when (normalizeChoice(choice)) {
            LANG_HINDI -> LANG_HINDI
            LANG_ENGLISH -> LANG_ENGLISH
            else -> if (systemLocale.language.equals(LANG_HINDI, ignoreCase = true)) LANG_HINDI else LANG_ENGLISH
        }
    }

    fun getLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return getLanguage(prefs)
    }

    fun getLanguage(prefs: SharedPreferences): String {
        return normalizeChoice(prefs.getString(KEY_APP_LANGUAGE, LANG_SYSTEM))
    }

    fun setLanguage(context: Context, choice: String) {
        setLanguage(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), choice)
    }

    fun setLanguage(prefs: SharedPreferences, choice: String) {
        val normalized = normalizeChoice(choice)
        prefs.edit()
            .putString(KEY_APP_LANGUAGE, normalized)
            .commit()
    }

    @JvmStatic
    fun wrapContext(base: Context): Context = wrapContext(base, getLanguage(base))

    fun wrapContext(base: Context, choice: String): Context {
        val normalized = normalizeChoice(choice)
        if (normalized == LANG_SYSTEM) return base
        val locale = Locale.forLanguageTag(normalized)
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return base.createConfigurationContext(config)
    }
}
