package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

/**
 * T1 / M-01: Weekly review persistence + feedback submission (Firestore `feedback/{autoId}`)
 * with a SharedPreferences offline queue that only removes entries after server acknowledgement.
 */
object WeeklyReviewRepository {
    private const val PREFS = "lockedin_weekly_review"

    internal fun interface FeedbackWriter {
        fun write(entry: FeedbackEntry, uid: String, onResult: (serverAcked: Boolean) -> Unit)
    }

    @Volatile
    private var flushedThisColdStart: Boolean = false

    @Volatile
    internal var uidProvider: () -> String = {
        runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    }

    @Volatile
    internal var onlineChecker: (Context) -> Boolean = { context -> isOnline(context) }

    @Volatile
    internal var feedbackWriter: FeedbackWriter = FeedbackWriter { entry, uid, onResult ->
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
        if (db == null) {
            onResult(false)
            return@FeedbackWriter
        }
        runCatching {
            db.collection("feedback")
                .add(feedbackDocData(entry, uid))
                .addOnSuccessListener { docRef ->
                    // M-01: Only treat write as acked once confirmed from server (not local SDK cache).
                    docRef.get(Source.SERVER)
                        .addOnSuccessListener { snap ->
                            onResult(!snap.metadata.isFromCache)
                        }
                        .addOnFailureListener {
                            onResult(false)
                        }
                }
                .addOnFailureListener {
                    onResult(false)
                }
        }.onFailure {
            onResult(false)
        }
    }

    internal fun resetForTest() {
        flushedThisColdStart = false
    }

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun isOnline(context: Context): Boolean = runCatching {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@runCatching false
        val network = cm.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    fun shouldShow(context: Context, nowMs: Long = System.currentTimeMillis()): Boolean {
        val p = prefs(context)
        val todayKey = WeeklyReviewLogic.dateKey(nowMs)
        val alreadyShown = p.getBoolean(WeeklyReviewLogic.shownKey(todayKey), false) ||
            p.getBoolean(WeeklyReviewLogic.submittedKey(todayKey), false)
        return WeeklyReviewLogic.shouldShow(
            nowMs = nowMs,
            alreadyShownToday = alreadyShown,
            lastPromptAtMs = p.getLong(WeeklyReviewLogic.KEY_LAST_PROMPT_AT_MS, 0L),
            lastReviewAtMs = p.getLong(WeeklyReviewLogic.KEY_LAST_REVIEW_AT_MS, 0L)
        )
    }

    fun markShown(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val dateKey = WeeklyReviewLogic.dateKey(nowMs)
        prefs(context).edit {
            putBoolean(WeeklyReviewLogic.shownKey(dateKey), true)
            putLong(WeeklyReviewLogic.KEY_LAST_PROMPT_AT_MS, nowMs)
        }
    }

    fun markSubmitted(context: Context, nowMs: Long = System.currentTimeMillis()) {
        val dateKey = WeeklyReviewLogic.dateKey(nowMs)
        prefs(context).edit {
            putBoolean(WeeklyReviewLogic.submittedKey(dateKey), true)
            putLong(WeeklyReviewLogic.KEY_LAST_REVIEW_AT_MS, nowMs)
        }
    }

    private fun feedbackDocData(entry: FeedbackEntry, uid: String): Map<String, Any?> = mapOf(
        "uid" to uid,
        "rating" to entry.rating.coerceIn(1, 5),
        "comment" to WeeklyReviewLogic.sanitizeComment(entry.comment),
        "createdAtMs" to entry.createdAtMs,
        "appVersion" to entry.appVersion,
        "platform" to entry.platform,
        "createdAt" to FieldValue.serverTimestamp()
    )

    private fun queue(context: Context, entry: FeedbackEntry) {
        val p = prefs(context)
        val next = WeeklyReviewLogic.enqueue(p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]"), entry)
        p.edit { putString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, next) }
    }

    /**
     * Submit weekly feedback. Writes to Firestore `feedback` when signed in + online;
     * otherwise/en route to failure, queues in SharedPreferences for retry next open.
     */
    fun submit(
        context: Context,
        rating: Int,
        comment: String,
        appVersion: String,
        nowMs: Long = System.currentTimeMillis(),
        onDone: (Boolean) -> Unit = {}
    ) {
        if (!WeeklyReviewLogic.isValidSubmission(rating, comment)) {
            onDone(false)
            return
        }
        val uid = uidProvider()
        val entry = FeedbackEntry(
            uid = uid,
            rating = rating,
            comment = WeeklyReviewLogic.sanitizeComment(comment),
            createdAtMs = nowMs,
            appVersion = appVersion
        )
        if (uid.isBlank() || !onlineChecker(context)) {
            queue(context, entry)
            onDone(false)
            return
        }
        feedbackWriter.write(entry, uid) { serverAcked ->
            if (serverAcked) {
                markSubmitted(context, nowMs)
                onDone(true)
            } else {
                queue(context, entry)
                onDone(false)
            }
        }
    }

    /**
     * Retries queued feedback entries at most once per cold start unless [force] is true.
     * Removes an entry only after server acknowledgement; re-queues / keeps on failure or cache-only write.
     */
    fun flushQueue(context: Context, force: Boolean = false) {
        if (!force && flushedThisColdStart) return
        val p = prefs(context)
        val queueJson = p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]") ?: "[]"
        val first = WeeklyReviewLogic.peekAll(queueJson).firstOrNull() ?: return
        val uid = uidProvider()
        if (uid.isBlank() || !onlineChecker(context)) return
        flushedThisColdStart = true
        feedbackWriter.write(first, uid) { serverAcked ->
            if (serverAcked) {
                val updated = WeeklyReviewLogic.removeFirst(p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]"))
                p.edit { putString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, updated) }
                flushQueue(context, force = true)
            }
            // Otherwise leave entry queued for the next cold start.
        }
    }
}
