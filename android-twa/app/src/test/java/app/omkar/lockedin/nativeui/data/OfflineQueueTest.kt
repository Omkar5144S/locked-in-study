package app.omkar.lockedin.nativeui.data

import android.content.SharedPreferences
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pure JVM test for [SyncOfflineQueue] using an in-memory [SharedPreferences] implementation
 * so it runs identically on Termux/aarch64 and CI without Robolectric native libs.
 */
class OfflineQueueTest {

    @Test
    fun offlineWrite_reconnectFlush_leavesZeroPending() = runBlocking {
        val prefs = InMemorySharedPreferences()
        SyncOfflineQueue.clear(prefs)

        SyncOfflineQueue.enqueue(prefs, "session:1", nowMs = 100L)
        SyncOfflineQueue.enqueue(prefs, "mistake:2", nowMs = 200L)
        // Deduplicate same tag
        SyncOfflineQueue.enqueue(prefs, "session:1", nowMs = 300L)

        assertEquals(2, SyncOfflineQueue.pendingCount(prefs))

        // Failed upload retains queue
        val remainingAfterFail = SyncOfflineQueue.flush(prefs) { false }
        assertEquals(2, remainingAfterFail)
        assertEquals(2, SyncOfflineQueue.pendingCount(prefs))

        // Reconnect succeeds -> 0 pending
        var uploadedCount = 0
        val remainingAfterOk = SyncOfflineQueue.flush(prefs) { items ->
            uploadedCount = items.size
            true
        }
        assertEquals(2, uploadedCount)
        assertEquals(0, remainingAfterOk)
        assertEquals(0, SyncOfflineQueue.pendingCount(prefs))
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? =
            (map[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (map[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class EditorImpl : SharedPreferences.Editor {
            private val pending = linkedMapOf<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) pending[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) map.clear()
                for ((k, v) in pending) {
                    if (v == null) map.remove(k) else map[k] = v
                }
            }
        }
    }
}
