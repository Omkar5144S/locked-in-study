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
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * T1 / M-01: Weekly review persistence + feedback submission (Firestore `feedback/{autoId}`)
 * with a SharedPreferences offline queue that only removes entries after server acknowledgement.
 */
object WeeklyReviewRepository {
    private const val PREFS = "lockedin_weekly_review"
    internal const val ACK_TIMEOUT_MS = 10_000L

    private val timeoutExecutor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "WeeklyReviewAckTimeout").apply { isDaemon = true }
    }

    internal fun interface FeedbackWriter {
        fun write(entry: FeedbackEntry, uid: String, onResult: (serverAcked: Boolean) -> Unit)
    }

    @Volatile
    private var flushedThisColdStart: Boolean = false

    private val flushInFlight = AtomicBoolean(false)

    // Non-PII diagnostic counters (visible in crash/dev diagnostics; no UI).
    private val ackTimeoutCount = AtomicLong(0L)
    private val ackPermissionDeniedCount = AtomicLong(0L)
    private val ackNetworkErrorCount = AtomicLong(0L)

    fun diagnosticCounters(): Map<String, Long> = mapOf(
        "ack_timeout_count" to ackTimeoutCount.get(),
        "ack_permission_denied_count" to ackPermissionDeniedCount.get(),
        "ack_network_error_count" to ackNetworkErrorCount.get()
    )

    internal fun classifyAndRecordAckFailure(err: Throwable?) {
        val msg = err?.message.orEmpty().uppercase()
        when {
            msg.contains("PERMISSION_DENIED") -> ackPermissionDeniedCount.incrementAndGet()
            err is java.io.IOException ||
                msg.contains("UNAVAILABLE") ||
                msg.contains("NETWORK") ||
                msg.contains("DEADLINE_EXCEEDED") ||
                msg.contains("TIMEOUT") -> ackNetworkErrorCount.incrementAndGet()
            else -> ackNetworkErrorCount.incrementAndGet()
        }
    }

    @Volatile
    internal var ackTimeoutMs: Long = ACK_TIMEOUT_MS

    @Volatile
    internal var uidProvider: () -> String = {
        runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
    }

    @Volatile
    internal var onlineChecker: (Context) -> Boolean = { context -> isOnline(context) }

    /**
     * Invokes [block] with a single-settlement timeout guard so hanging writes/acks
     * cannot fire [onResult] twice or stall queue flushing indefinitely.
     */
    internal fun runWithAckTimeout(
        timeoutMs: Long = ackTimeoutMs,
        onResult: (Boolean) -> Unit,
        block: (finish: (Boolean) -> Unit) -> Unit
    ) {
        val settled = AtomicBoolean(false)
        val timeoutFuture = timeoutExecutor.schedule({
            if (settled.compareAndSet(false, true)) {
                ackTimeoutCount.incrementAndGet()
                onResult(false)
            }
        }, timeoutMs.coerceAtLeast(1L), TimeUnit.MILLISECONDS)

        val finish: (Boolean) -> Unit = { acked ->
            if (settled.compareAndSet(false, true)) {
                timeoutFuture.cancel(false)
                onResult(acked)
            }
        }
        runCatching { block(finish) }.onFailure { finish(false) }
    }

    @Volatile
    internal var feedbackWriter: FeedbackWriter = FeedbackWriter { entry, uid, onResult ->
        val db = runCatching { FirebaseFirestore.getInstance() }.getOrNull()
        if (db == null) {
            onResult(false)
            return@FeedbackWriter
        }
        runWithAckTimeout(ackTimeoutMs, onResult) { finish ->
            db.collection("feedback")
                .add(feedbackDocData(entry, uid))
                .addOnSuccessListener { docRef ->
                    // M-01: Only treat write as acked once confirmed from server (not local SDK cache).
                    docRef.get(Source.SERVER)
                        .addOnSuccessListener { snap ->
                            finish(!snap.metadata.isFromCache)
                        }
                        .addOnFailureListener { err ->
                            classifyAndRecordAckFailure(err)
                            finish(false)
                        }
                }
                .addOnFailureListener { err ->
                    classifyAndRecordAckFailure(err)
                    finish(false)
                }
        }
    }

    internal fun resetForTest() {
        flushedThisColdStart = false
        flushInFlight.set(false)
        ackTimeoutMs = ACK_TIMEOUT_MS
        ackTimeoutCount.set(0L)
        ackPermissionDeniedCount.set(0L)
        ackNetworkErrorCount.set(0L)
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
        if (!flushInFlight.compareAndSet(false, true)) return
        val p = prefs(context)
        val queueJson = p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]") ?: "[]"
        val first = WeeklyReviewLogic.peekAll(queueJson).firstOrNull()
        if (first == null) {
            flushInFlight.set(false)
            return
        }
        val uid = uidProvider()
        if (uid.isBlank() || !onlineChecker(context)) {
            flushInFlight.set(false)
            return
        }
        flushedThisColdStart = true
        feedbackWriter.write(first, uid) { serverAcked ->
            flushInFlight.set(false)
            if (serverAcked) {
                val updated = WeeklyReviewLogic.removeFirst(p.getString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, "[]"))
                p.edit { putString(WeeklyReviewLogic.KEY_FEEDBACK_QUEUE, updated) }
                flushQueue(context, force = true)
            }
            // Otherwise leave entry queued for the next cold start.
        }
    }
}
