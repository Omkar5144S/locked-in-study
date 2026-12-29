package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WeeklyReviewQueueTest {
    private lateinit var store: FakePrefs
    private lateinit var context: Context

    @Before
    fun setUp() {
        store = FakePrefs()
        context = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = store
        }
        WeeklyReviewRepository.resetForTest()
        WeeklyReviewRepository.uidProvider = { "uid-test" }
        WeeklyReviewRepository.onlineChecker = { true }
    }

    @After
    fun tearDown() {
        WeeklyReviewRepository.resetForTest()
    }

    @Test
    fun queueDeduplicatesAndCapsAtTenDroppingOldest() {
        var json = "[]"
        for (i in 1..12) {
            val entry = FeedbackEntry("uid", 5, "msg-$i", createdAtMs = i.toLong())
            json = WeeklyReviewLogic.enqueue(json, entry)
            // Duplicate immediately should not grow queue.
            json = WeeklyReviewLogic.enqueue(json, entry)
        }
        val items = WeeklyReviewLogic.peekAll(json)
        assertEquals(WeeklyReviewLogic.MAX_QUEUE_SIZE, items.size)
        assertEquals("msg-3", items.first().comment)
        assertEquals("msg-12", items.last().comment)
    }

    @Test
    fun submitQueuesWhenOfflineOrUnackedAndMarksSubmittedOnlyOnServerAck() {
        // Offline -> queued, not marked submitted.
        WeeklyReviewRepository.onlineChecker = { false }
        var done = true
        WeeklyReviewRepository.submit(context, 4, "offline note", "3.5.19", nowMs = 100L) { done = it }
        assertFalse(done)
        assertEquals(1, WeeklyReviewLogic.peekAll(store.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]")).size)

        // Online but failure/PERMISSION_DENIED/cache-only -> stays queued.
        WeeklyReviewRepository.onlineChecker = { true }
        WeeklyReviewRepository.feedbackWriter = WeeklyReviewRepository.FeedbackWriter { _, _, cb -> cb(false) }
        WeeklyReviewRepository.flushQueue(context, force = true)
        assertEquals(1, WeeklyReviewLogic.peekAll(store.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]")).size)

        // Second non-forced flush in same cold start is skipped.
        var writerCalls = 0
        WeeklyReviewRepository.feedbackWriter = WeeklyReviewRepository.FeedbackWriter { _, _, cb ->
            writerCalls++
            cb(true)
        }
        WeeklyReviewRepository.flushQueue(context, force = false)
        assertEquals(0, writerCalls)

        // Forced / next cold start with server ack removes entry.
        WeeklyReviewRepository.resetForTest()
        WeeklyReviewRepository.flushQueue(context, force = false)
        assertEquals(1, writerCalls)
        assertTrue(WeeklyReviewLogic.peekAll(store.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]")).isEmpty())
    }

    private class FakePrefs : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? = (data[key] as? String) ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = (data[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (data[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (data[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (data[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor(data)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    private class FakeEditor(private val backing: MutableMap<String, Any?>) : SharedPreferences.Editor {
        private val staged = linkedMapOf<String, Any?>()
        private var clear = false
        override fun putString(key: String?, value: String?) = apply { if (key != null) staged[key] = value }
        override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) staged[key] = values?.toSet() }
        override fun putInt(key: String?, value: Int) = apply { if (key != null) staged[key] = value }
        override fun putLong(key: String?, value: Long) = apply { if (key != null) staged[key] = value }
        override fun putFloat(key: String?, value: Float) = apply { if (key != null) staged[key] = value }
        override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) staged[key] = value }
        override fun remove(key: String?) = apply { if (key != null) staged[key] = REMOVED }
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean {
            apply()
            return true
        }
        override fun apply() {
            if (clear) {
                backing.clear()
                clear = false
            }
            for ((k, v) in staged) {
                if (v === REMOVED) backing.remove(k) else backing[k] = v
            }
            staged.clear()
        }
        private companion object { val REMOVED = Any() }
    }
}
