package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * T1: Weekly review persistence + feedback submission (Firestore `feedback/{autoId}`)
 * with a SharedPreferences offline queue retried on the next app open.
 */
object WeeklyReviewRepository {
    private const val PREFS = "lockedin_weekly_review"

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
        markSubmitted(context, nowMs)
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        val entry = FeedbackEntry(
            uid = uid,
            rating = rating,
            comment = WeeklyReviewLogic.sanitizeComment(comment),
            createdAtMs = nowMs,
            appVersion = appVersion
        )
        if (uid.isBlank() || !isOnline(context)) {
            queue(context, entry)
            onDone(false)
            return
        }
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
        if (db == null) {
            queue(context, entry)
            onDone(false)
            return
        }
        runCatching {
            db.collection("feedback")
                .add(feedbackDocData(entry, uid))
                .addOnSuccessListener { onDone(true) }
                .addOnFailureListener {
                    queue(context, entry)
                    onDone(false)
                }
        }.onFailure {
            queue(context, entry)
            onDone(false)
        }
    }

    /** Retries queued feedback entries; stops on first failure or when offline. */
    fun flushQueue(context: Context) {
        val p = prefs(context)
        val queueJson = p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]") ?: "[]"
        if (WeeklyReviewLogic.peekAll(queueJson).isEmpty()) return
        val uid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        if (uid.isBlank() || !isOnline(context)) return
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull() ?: return
        val first = WeeklyReviewLogic.peekAll(queueJson).firstOrNull() ?: return
        runCatching {
            db.collection("feedback")
                .add(feedbackDocData(first, uid))
                .addOnSuccessListener {
                    p.edit { putString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, WeeklyReviewLogic.removeFirst(queueJson)) }
                    flushQueue(context)
                }
        }.onFailure {
            // Keep entry queued for next app open.
        }
    }
}
