package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import java.util.Locale

object AppLanguageManager {
    const val PREFS_NAME = "lockedin_prefs"
    const val KEY_APP_LANGUAGE = "app_language"
    const val KEY_LANGUAGE_DECOUPLED_MIGRATED = "language_decoupled_migrated_v1"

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

    /**
     * Returns true only for users who were in the old coupled state
     * (exam implied language via Sensei "auto" mode) and have not yet chosen explicitly.
     */
    fun shouldPromptLanguageMigration(
        prefs: SharedPreferences,
        senseiLangPref: String?,
        hasSelectedExam: Boolean
    ): Boolean {
        if (prefs.getBoolean(KEY_LANGUAGE_DECOUPLED_MIGRATED, false)) return false
        if (!hasSelectedExam) return false
        val normalizedSensei = senseiLangPref?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return normalizedSensei.isBlank() || normalizedSensei == "auto"
    }

    fun completeLanguageMigration(prefs: SharedPreferences, chosenLanguage: String) {
        val normalized = if (chosenLanguage.trim().equals(LANG_HINDI, ignoreCase = true)) {
            LANG_HINDI
        } else {
            LANG_ENGLISH
        }
        prefs.edit()
            .putString(KEY_APP_LANGUAGE, normalized)
            .putBoolean(KEY_LANGUAGE_DECOUPLED_MIGRATED, true)
            .commit()
    }

    fun markMigrationChecked(prefs: SharedPreferences) {
        prefs.edit()
            .putBoolean(KEY_LANGUAGE_DECOUPLED_MIGRATED, true)
            .commit()
    }

    fun resolveEffectiveLanguage(appLang: String, senseiLang: String?): String {
        val s = senseiLang?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            s == LANG_HINDI -> LANG_HINDI
            s == LANG_EN_SHORT -> LANG_ENGLISH
            appLang.trim().equals(LANG_HINDI, ignoreCase = true) -> LANG_HINDI
            else -> LANG_ENGLISH
        }
    }

    private const val LANG_EN_SHORT = "en"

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
