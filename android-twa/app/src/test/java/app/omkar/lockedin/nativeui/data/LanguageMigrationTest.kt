package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageMigrationTest {

    private class FakePrefs : SharedPreferences {
        private val map = mutableMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = map[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = map[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = map[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = map[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = map[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            override fun putString(key: String?, value: String?) = apply { map[key!!] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = this
            override fun putInt(key: String?, value: Int) = apply { map[key!!] = value }
            override fun putLong(key: String?, value: Long) = apply { map[key!!] = value }
            override fun putFloat(key: String?, value: Float) = apply { map[key!!] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { map[key!!] = value }
            override fun remove(key: String?) = apply { map.remove(key) }
            override fun clear() = apply { map.clear() }
            override fun commit(): Boolean = true
            override fun apply() {}
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    @Test
    fun coupledUserGetsPromptOnce() {
        val prefs = FakePrefs()
        assertTrue(AppLanguageManager.shouldPromptLanguageMigration(prefs, "auto", hasSelectedExam = true))
        AppLanguageManager.completeLanguageMigration(prefs, "hi")
        assertEquals("hi", prefs.getString(AppLanguageManager.KEY_APP_LANGUAGE, null))
        assertFalse(AppLanguageManager.shouldPromptLanguageMigration(prefs, "auto", hasSelectedExam = true))
    }

    @Test
    fun explicitUserDoesNotGetPrompt() {
        val prefs = FakePrefs()
        assertFalse(AppLanguageManager.shouldPromptLanguageMigration(prefs, "en", hasSelectedExam = true))
        assertFalse(AppLanguageManager.shouldPromptLanguageMigration(prefs, "hi", hasSelectedExam = true))
    }
}
