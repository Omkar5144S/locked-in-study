package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.widget.Toast
import app.omkar.lockedin.PresenceAuth
import app.omkar.lockedin.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Pure progress payload (no Android/org.json deps in the model + mapping funs below, so local
 * JVM unit tests can exercise them). [isAdminUnlimited] is deliberately NOT part of the payload:
 * it is a local, admin-gated flag and cloud restore must never grant or revoke it.
 */
data class ProgressData(
    val coins: Int,
    val petXp: Int,
    val activeTheme: String,
    val activePet: String,
    val unlockedThemes: Set<String>,
    val unlockedPets: Set<String>,
    val unlockedAccessories: Set<String>,
    val equippedAccessories: Set<String>,
    val streakDays: Int,
    val totalFocusMinutes: Int,
    val lastStudyDate: String,
    val updatedAtMs: Long
)

/** Local -> cloud payload. Callers pass the upload stamp (max(now, state.updatedAtMs)). */
fun EconomyState.toProgressData(
    streakDays: Int,
    totalFocusMinutes: Int,
    lastStudyDate: String,
    updatedAtMs: Long
): ProgressData = ProgressData(
    coins = coins.coerceAtLeast(0),
    petXp = petXp.coerceAtLeast(0),
    activeTheme = activeTheme.id,
    activePet = activePet.id,
    unlockedThemes = unlockedThemes.map { it.id }.toSet(),
    unlockedPets = unlockedPets.map { it.id }.toSet(),
    unlockedAccessories = unlockedAccessories.map { it.id }.toSet(),
    equippedAccessories = equippedAccessories.map { it.id }.toSet(),
    streakDays = streakDays.coerceAtLeast(0),
    totalFocusMinutes = totalFocusMinutes.coerceAtLeast(0),
    lastStudyDate = lastStudyDate,
    updatedAtMs = updatedAtMs.coerceAtLeast(0L)
)

/**
 * Cloud -> local state. Unknown enum ids fall back via the enums' `fromId` defaults (accessory
 * ids filter to known entries only, never granting an unknown item). Preserves the local
 * [EconomyState.isAdminUnlimited] flag and local-only fields (XP totals, mood, pet name);
 * [EconomyState.petLevel] is derived from [ProgressData.petXp], ignoring any stored level.
 */
fun ProgressData.toEconomyState(current: EconomyState): EconomyState? {
    val themes = unlockedThemes
        .mapNotNull { id -> AppThemeId.entries.firstOrNull { it.id == id } }
        .toMutableSet()
        .apply { add(AppThemeId.MIDNIGHT_OBSIDIAN) }
    val pets = unlockedPets
        .mapNotNull { id -> StudyPetId.entries.firstOrNull { it.id == id } }
        .toMutableSet()
        .apply { add(StudyPetId.EMBER_FOX) }
    val accessories = unlockedAccessories
        .mapNotNull { id -> PetAccessory.entries.firstOrNull { it.id == id } }
        .toSet()
    val equipped = equippedAccessories
        .mapNotNull { id -> PetAccessory.entries.firstOrNull { it.id == id } }
        .filter { it in accessories }
        .toSet()
    val safePetXp = petXp.coerceAtLeast(0)
    return current.copy(
        coins = coins.coerceAtLeast(0),
        petXp = safePetXp,
        unlockedThemes = themes,
        activeTheme = AppThemeId.fromId(activeTheme).let {
            if (it in themes) it else AppThemeId.MIDNIGHT_OBSIDIAN
        },
        unlockedPets = pets,
        activePet = StudyPetId.fromId(activePet).let {
            if (it in pets) it else StudyPetId.EMBER_FOX
        },
        unlockedAccessories = accessories,
        equippedAccessories = equipped,
        lastEvolvedTier = PetEvolutionTier.forLevel(1 + safePetXp / 100),
        isAdminUnlimited = current.isAdminUnlimited,
        updatedAtMs = updatedAtMs.coerceAtLeast(0L)
    )
}

/** Last-write-wins by updatedAt only (cloud must be strictly newer to restore). */
fun shouldRestoreCloud(localUpdatedAtMs: Long, cloudUpdatedAtMs: Long): Boolean =
    cloudUpdatedAtMs > localUpdatedAtMs

/** Payload equality ignoring the upload stamp, so restamping alone never triggers an upload. */
fun sameProgressPayload(a: ProgressData, b: ProgressData): Boolean =
    a.copy(updatedAtMs = 0L) == b.copy(updatedAtMs = 0L)

internal fun strField(v: String) = JSONObject().put("stringValue", v)
internal fun intField(v: Int) = JSONObject().put("integerValue", v.toString())
internal fun intField(v: Long) = JSONObject().put("integerValue", v.toString())
internal fun strArrayField(values: Collection<String>): JSONObject =
    JSONObject().put(
        "arrayValue",
        JSONObject().put("values", JSONArray(values.map { JSONObject().put("stringValue", it) }))
    )

/** Firestore `fields` object for [data]. `petLevel` is written (derived) for plan fidelity. */
fun ProgressData.toFields(): JSONObject = JSONObject().apply {
    put("coins", intField(coins))
    put("petLevel", intField((1 + petXp.coerceAtLeast(0) / 100).coerceAtLeast(1)))
    put("petXp", intField(petXp))
    put("activeTheme", strField(activeTheme))
    put("activePet", strField(activePet))
    put("unlockedThemes", strArrayField(unlockedThemes))
    put("unlockedPets", strArrayField(unlockedPets))
    put("unlockedAccessories", strArrayField(unlockedAccessories))
    put("equippedAccessories", strArrayField(equippedAccessories))
    put("streakDays", intField(streakDays))
    put("totalFocusMinutes", intField(totalFocusMinutes))
    put("lastStudyDate", strField(lastStudyDate))
    put("updatedAt", intField(updatedAtMs))
}

/** Tolerant parse of a Firestore GET `fields` object: missing fields fall back to defaults. */
fun parseProgressFields(fields: JSONObject): ProgressData {
    fun readInt(key: String, default: Int): Int =
        fields.optJSONObject(key)?.optString("integerValue", "")?.toIntOrNull() ?: default
    fun readLong(key: String, default: Long): Long =
        fields.optJSONObject(key)?.optString("integerValue", "")?.toLongOrNull() ?: default
    fun readStr(key: String, default: String): String =
        fields.optJSONObject(key)?.optString("stringValue", default) ?: default
    fun readStrArray(key: String): Set<String> {
        val values = fields.optJSONObject(key)
            ?.optJSONObject("arrayValue")
            ?.optJSONArray("values") ?: return emptySet()
        val out = mutableSetOf<String>()
        for (i in 0 until values.length()) {
            val v = values.optJSONObject(i)?.optString("stringValue", "")?.trim().orEmpty()
            if (v.isNotBlank()) out.add(v)
        }
        return out
    }
    return ProgressData(
        coins = readInt("coins", 50).coerceAtLeast(0),
        petXp = readInt("petXp", 0).coerceAtLeast(0),
        activeTheme = readStr("activeTheme", AppThemeId.MIDNIGHT_OBSIDIAN.id),
        activePet = readStr("activePet", StudyPetId.EMBER_FOX.id),
        unlockedThemes = readStrArray("unlockedThemes"),
        unlockedPets = readStrArray("unlockedPets"),
        unlockedAccessories = readStrArray("unlockedAccessories"),
        equippedAccessories = readStrArray("equippedAccessories"),
        streakDays = readInt("streakDays", 0).coerceAtLeast(0),
        totalFocusMinutes = readInt("totalFocusMinutes", 0).coerceAtLeast(0),
        lastStudyDate = readStr("lastStudyDate", ""),
        updatedAtMs = readLong("updatedAt", 0L).coerceAtLeast(0L)
    )
}

/** Tri-state fetch result so a network failure is never mistaken for "no cloud doc". */
sealed class ProgressFetch {
    data class Found(val data: ProgressData) : ProgressFetch()
    object Missing : ProgressFetch()
    data class Failed(val httpCode: Int) : ProgressFetch()
}

/**
 * Firestore REST transport for `users/{uid}/progress/state`, following the established
 * FirebaseRoomsRepository / ReferralRepository pattern (api key query param + Bearer token,
 * one 401 retry with a fresh token). Cloud deletes for account deletion also live here.
 */
object ProgressSyncRepository {

    private const val PROJECT_ID = "my-study-project-c37cd"
    private const val BASE_URL =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"
    private const val CONNECT_TIMEOUT_MS = 8000
    private const val READ_TIMEOUT_MS = 8000

    /** Signed-in (non-guest) token+uid pair, or null. Guest uid must never be synced. */
    fun signedInTokenAndUid(context: Context): Pair<String, String>? {
        val appCtx = context.applicationContext
        if (AccountMigrationManager.getSignedInEmail(appCtx).isBlank()) return null
        if (AccountMigrationManager.isGuestMode(appCtx)) return null
        val pair = PresenceAuth.getTokenAndUid(appCtx)
        val token = pair.getOrNull(0).orEmpty()
        val uid = pair.getOrNull(1).orEmpty()
            .ifBlank { PresenceAuth.uidFromIdToken(token) }
        if (token.isBlank() || uid.isBlank()) return null
        return token to uid
    }

    fun progressPath(uid: String): String = "users/${urlEncode(uid)}/progress/state"

    suspend fun fetchProgress(context: Context): ProgressFetch =
        withContext(Dispatchers.IO) {
            val (token, uid) = signedInTokenAndUid(context)
                ?: return@withContext ProgressFetch.Failed(0)
            val result = request(context, "GET", "$BASE_URL/${progressPath(uid)}", null, token)
            when (result.status) {
                200 -> {
                    val fields = result.json?.optJSONObject("fields")
                        ?: return@withContext ProgressFetch.Missing
                    ProgressFetch.Found(parseProgressFields(fields))
                }
                404 -> ProgressFetch.Missing
                else -> ProgressFetch.Failed(result.status)
            }
        }

    suspend fun uploadProgress(context: Context, data: ProgressData): Boolean =
        withContext(Dispatchers.IO) {
            val (token, uid) = signedInTokenAndUid(context) ?: return@withContext false
            val body = JSONObject().put("fields", data.toFields()).toString()
            val result = request(context, "PATCH", "$BASE_URL/${progressPath(uid)}", body, token)
            result.status in 200..299
        }

    /** H-02: Spark write-quota safety cap per account deletion run. */
    internal const val MAX_DELETE_WRITES_PER_RUN = 15_000

    /**
     * H-02: Top-level collections where Firestore rules deny owner delete (require Admin SDK/CF,
     * which is Blaze-blocked). Left intact and reported transparently.
     */
    val ORPHANED_BY_RULES_COLLECTIONS: List<String> = listOf(
        "feedback",        // allow update, delete: if false (audit trail)
        "friend_requests", // allow update, delete: if false
        "wall_of_shame"    // allow delete: if isAdmin()
    )

    /** Non-PII deletion telemetry counters. */
    private val deletedDocsCount = java.util.concurrent.atomic.AtomicLong(0L)
    private val remainingDocsCount = java.util.concurrent.atomic.AtomicLong(0L)

    fun deletionTelemetry(): Map<String, Long> = mapOf(
        "deleted_docs" to deletedDocsCount.get(),
        "remaining_docs" to remainingDocsCount.get()
    )

    /** Testable REST hooks for JVM verification of H-02 deletion ordering & coverage. */
    internal var listDocsHook: ((context: Context, token: String, collectionPath: String) -> List<String>)? = null
    internal var deleteDocHook: ((context: Context, token: String, path: String) -> Boolean)? = null
    internal var runQueryHook: ((
        context: Context,
        token: String,
        collectionId: String,
        field: String,
        value: String,
        allDescendants: Boolean
    ) -> List<String>)? = null

    internal fun resetDeleteHooksForTest() {
        listDocsHook = null
        deleteDocHook = null
        runQueryHook = null
        deletedDocsCount.set(0L)
        remainingDocsCount.set(0L)
    }

    /** H-02: All subcollections directly under `users/{uid}` eligible for owner deletion. */
    internal fun userSubcollectionsForDeletion(): List<String> =
        (FirestoreDocCodec.COLLECTIONS + listOf("progress", "private", "referrals", "sync")).distinct()

    /** H-02: Top-level owner-deletable docs/subcollections tied to `uid`. */
    internal fun topLevelOwnerPathsForDeletion(uid: String): List<String> {
        val u = urlEncode(uid)
        return listOf(
            progressPath(uid),
            "leaderboard/daily/entries/$u",
            "leaderboard/weekly/entries/$u",
            "leaderboard/all_time/entries/$u",
            "native_presence/$u",
            "public_profiles/$u"
        )
    }

    /**
     * H-02: Deletes every owner-deletable cloud document owned by [uid] over REST (no CF):
     * 1. All 29 synced collections + progress/private/referrals/sync under `users/{uid}/<col>` (paginated)
     * 2. Top-level owner-deletable docs (leaderboard daily/weekly/all_time, native_presence, public_profiles)
     * 3. `friends/{uid}/list/<friendUid>`
     * 4. Parent `users/{uid}` document last
     * Enforces [MAX_DELETE_WRITES_PER_RUN] quota guard and records non-PII counters.
     * Note: `feedback`, `friend_requests`, and `wall_of_shame` deny owner delete in rules.
     */
    suspend fun deleteAllCloudData(context: Context, uid: String, token: String): Boolean =
        withContext(Dispatchers.IO) {
            var ok = true
            var writesDone = 0
            var remaining = 0L
            val u = urlEncode(uid)
            val lister = listDocsHook ?: { ctx, tok, col -> listAllDocIds(ctx, tok, col) }
            val deleter = deleteDocHook ?: { ctx, tok, path ->
                val result = request(ctx, "DELETE", "$BASE_URL/$path", null, tok)
                result.status in 200..299 || result.status == 404
            }

            fun deletePathGuarded(path: String): Boolean {
                if (writesDone >= MAX_DELETE_WRITES_PER_RUN) {
                    remaining++
                    return false
                }
                writesDone++
                val deleted = deleter(context, token, path)
                if (deleted) deletedDocsCount.incrementAndGet() else {
                    ok = false
                    remaining++
                }
                return deleted
            }

            deletedDocsCount.set(0L)
            remainingDocsCount.set(0L)

            // 1. Subcollections under users/{uid}/* (docs first, paginated 100/page).
            for (col in userSubcollectionsForDeletion()) {
                val colPath = "users/$u/$col"
                val ids = lister(context, token, colPath)
                for (id in ids) {
                    deletePathGuarded("$colPath/${urlEncode(id)}")
                }
            }

            // 2. Friends list subcollection.
            val friendsColPath = "friends/$u/list"
            for (friendId in lister(context, token, friendsColPath)) {
                deletePathGuarded("$friendsColPath/${urlEncode(friendId)}")
            }

            // 3. Top-level owner-deletable docs (includes leaderboard daily/weekly/all_time, presence, public profile).
            for (path in topLevelOwnerPathsForDeletion(uid)) {
                deletePathGuarded(path)
            }

            // 4. H-02 Completion (Rec #1 from 5b): Cross-user collections via REST runQuery.
            val querier = runQueryHook ?: { ctx, tok, colId, field, value, allDesc ->
                queryDocPathsByField(ctx, tok, colId, field, value, allDesc)
            }
            for (doubtPath in querier(context, token, "doubts", "authorUid", uid, false)) {
                for (answerId in lister(context, token, "$doubtPath/answers")) {
                    deletePathGuarded("$doubtPath/answers/${urlEncode(answerId)}")
                }
                deletePathGuarded(doubtPath)
            }
            for (answerPath in querier(context, token, "answers", "authorUid", uid, true)) {
                deletePathGuarded(answerPath)
            }
            for (guildPath in querier(context, token, "guilds", "ownerUid", uid, false)) {
                for (memberId in lister(context, token, "$guildPath/members")) {
                    deletePathGuarded("$guildPath/members/${urlEncode(memberId)}")
                }
                deletePathGuarded(guildPath)
            }
            for (invitePath in querier(context, token, "guild_invites", "ownerUid", uid, false)) {
                deletePathGuarded(invitePath)
            }
            // Rooms: delete participants/{uid} before members/{uid} (rules require !isRoomParticipant).
            for (roomId in lister(context, token, "rooms")) {
                val r = urlEncode(roomId)
                deletePathGuarded("rooms/$r/participants/$u")
                deletePathGuarded("rooms/$r/members/$u")
            }

            // 5. Parent users/{uid} document last (only if quota allows).
            deletePathGuarded("users/$u")

            remainingDocsCount.set(remaining)
            ok && remaining == 0L
        }

    internal const val QUERY_PAGE_SIZE = 100

    /** Pure pagination helper looping `offset` until a page returns fewer than [pageSize] items. */
    internal fun paginateQuery(
        pageSize: Int = QUERY_PAGE_SIZE,
        maxPages: Int = 160,
        fetchPage: (offset: Int, limit: Int) -> List<String>
    ): List<String> {
        val all = mutableListOf<String>()
        val safePageSize = pageSize.coerceAtLeast(1)
        for (page in 0 until maxPages) {
            val batch = fetchPage(page * safePageSize, safePageSize)
            if (batch.isEmpty()) break
            all.addAll(batch)
            if (batch.size < safePageSize) break
        }
        return all.distinct()
    }

    /** Paginated single-field REST `runQuery` returning all matching relative document paths. */
    private fun queryDocPathsByField(
        context: Context,
        token: String,
        collectionId: String,
        fieldPath: String,
        value: String,
        allDescendants: Boolean
    ): List<String> = paginateQuery(pageSize = QUERY_PAGE_SIZE) { offset, limit ->
        val fromObj = JSONObject().put("collectionId", collectionId)
        if (allDescendants) fromObj.put("allDescendants", true)
        val body = JSONObject().put(
            "structuredQuery",
            JSONObject()
                .put("from", org.json.JSONArray().put(fromObj))
                .put(
                    "where",
                    JSONObject().put(
                        "fieldFilter",
                        JSONObject()
                            .put("field", JSONObject().put("fieldPath", fieldPath))
                            .put("op", "EQUAL")
                            .put("value", JSONObject().put("stringValue", value))
                    )
                )
                .put("offset", offset)
                .put("limit", limit)
        )
        val result = request(context, "POST", "$BASE_URL:runQuery", body.toString(), token)
        if (result.status !in 200..299) return@paginateQuery emptyList()
        val docs = result.json?.optJSONArray("documents") ?: return@paginateQuery emptyList()
        val paths = mutableListOf<String>()
        for (i in 0 until docs.length()) {
            val name = docs.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
            val rel = name.substringAfter("/documents/", "")
            if (rel.isNotBlank()) paths.add(rel)
        }
        paths
    }

    /** Paginated REST listing (100 docs per page via `nextPageToken`). */
    private fun listAllDocIds(context: Context, token: String, collectionPath: String): List<String> {
        val ids = mutableListOf<String>()
        var pageToken = ""
        val maxPages = 160 // Safety cap (~16k docs, aligned with Spark write quota guard)
        for (page in 0 until maxPages) {
            val tokenParam = if (pageToken.isNotBlank()) "&pageToken=${urlEncode(pageToken)}" else ""
            val result = request(
                context,
                "GET",
                "$BASE_URL/$collectionPath?pageSize=100$tokenParam",
                null,
                token
            )
            if (result.status !in 200..299) break
            val docs = result.json?.optJSONArray("documents") ?: break
            for (i in 0 until docs.length()) {
                val name = docs.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
                val id = name.substringAfterLast('/')
                if (id.isNotBlank()) ids.add(id)
            }
            pageToken = result.json?.optString("nextPageToken", "")?.trim().orEmpty()
            if (pageToken.isBlank() || docs.length() == 0) break
        }
        return ids
    }

    private data class RequestResult(val status: Int, val json: JSONObject?)

    private fun request(
        context: Context,
        method: String,
        urlString: String,
        body: String?,
        token: String?,
        retryOnAuthError: Boolean = true
    ): RequestResult {
        val appCtx = context.applicationContext
        var conn: HttpURLConnection? = null
        return try {
            val sep = if (urlString.contains('?')) '&' else '?'
            val finalUrl = "$urlString${sep}key=${urlEncode(LeaderboardRepository.WEB_API_KEY)}"
            conn = (URL(finalUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty(
                    "Authorization",
                    PresenceAuth.authorizationHeader(token).orEmpty()
                )
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    val bytes = body.toByteArray(StandardCharsets.UTF_8)
                    setFixedLengthStreamingMode(bytes.size)
                    outputStream.use { it.write(bytes) }
                }
            }
            val code = conn.responseCode
            if (code == 401 && retryOnAuthError && !token.isNullOrBlank()) {
                conn.disconnect()
                conn = null
                PresenceAuth.invalidateToken(appCtx)
                val fresh = PresenceAuth.getTokenAndUid(appCtx).getOrNull(0)
                return request(appCtx, method, urlString, body, fresh, retryOnAuthError = false)
            }
            if (code == 404 || code !in 200..299) {
                RequestResult(code, null)
            } else if (method == "DELETE") {
                RequestResult(code, JSONObject())
            } else {
                val text = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).readText()
                RequestResult(code, if (text.isBlank()) JSONObject() else JSONObject(text))
            }
        } catch (e: Exception) {
            RequestResult(-1, null)
        } finally {
            conn?.disconnect()
        }
    }

    private fun urlEncode(v: String): String = URLEncoder.encode(v, "UTF-8")
}

/**
 * Debounced, last-write-wins progress sync. First sync for a uid does the cloud GET (restore
 * if strictly newer, otherwise upload); later syncs upload only when the payload (excluding
 * the stamp) changed. Failures keep the local payload dirty for the next emission / [retryNow]
 * (called on ON_RESUME and after sign-in). Never merges coin totals.
 */
object ProgressSyncCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    private val generation = AtomicLong(0)
    private val mutex = Mutex()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var syncedUid: String? = null

    @Volatile
    private var lastUploaded: ProgressData? = null

    /** Set during account deletion so a debounced/resume sync cannot resurrect deleted cloud docs. */
    @Volatile
    private var paused: Boolean = false

    fun setPaused(value: Boolean) {
        paused = value
    }

    /**
     * H-05 Step 1 (v3.5.31): Skip blind LWW overwrite of `StudyHistoryStore` streak/focus
     * counters when `FirestoreSyncManager` is active (Firestore enforces `maxOf` on streak).
     */
    internal fun shouldApplyProgressStudySnapshot(firestoreActive: Boolean): Boolean =
        !firestoreActive

    /**
     * H-05 Step 4 (v3.5.33): Pause `ProgressSyncCoordinator` economy uploads & restores
     * when `FirestoreSyncManager` is active (`users/{uid}/economy/state` is primary).
     */
    internal fun shouldSyncEconomyViaProgress(firestoreActive: Boolean): Boolean =
        !firestoreActive

    fun start(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        EconomyAndPetStore.init(appCtx)
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            EconomyAndPetStore.state.collect {
                val gen = generation.incrementAndGet()
                scope.launch {
                    delay(DEBOUNCE_MS)
                    if (generation.get() == gen) runSyncNow()
                }
            }
        }
    }

    /** Immediate (non-debounced) sync attempt; cheap and serialized. Used on resume/sign-in. */
    fun retryNow(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        EconomyAndPetStore.init(appCtx)
        if (!started.get()) {
            start(appCtx)
            return
        }
        generation.incrementAndGet()
        scope.launch { runSyncNow() }
    }

    private suspend fun runSyncNow() {
        val ctx = appContext ?: return
        if (paused) return
        mutex.withLock {
            if (paused) return@withLock
            // H-05 Step 4 (v3.5.33): Pause legacy progress/state economy uploads & restores
            // while FirestoreSyncManager is active (`users/{uid}/economy/state` is primary).
            if (!shouldSyncEconomyViaProgress(FirestoreSyncManager.isFirestoreActiveForDedupe(ctx))) {
                return@withLock
            }
            val pair = ProgressSyncRepository.signedInTokenAndUid(ctx)
            if (pair == null) {
                // Signed out / guest: keep local progress untouched, reset first-sync state.
                syncedUid = null
                lastUploaded = null
                return@withLock
            }
            val uid = pair.second
            if (syncedUid != null && syncedUid != uid) {
                syncedUid = null
                lastUploaded = null
            }
            val current = EconomyAndPetStore.state.value
            // Restore decision compares against the LOCAL stamp as-is; only the upload
            // payload is re-stamped to max(now, local) so its updatedAt always advances.
            val local = current.toProgressData(
                streakDays = StudyHistoryStore.getStreakDays(ctx),
                totalFocusMinutes = StudyHistoryStore.getTotalFocusMinutes(ctx),
                lastStudyDate = StudyHistoryStore.getLastStudyDate(ctx),
                updatedAtMs = current.updatedAtMs
            )
            val uploadData = local.copy(
                updatedAtMs = maxOf(System.currentTimeMillis(), local.updatedAtMs)
            )

            if (syncedUid != uid) {
                when (val fetch = ProgressSyncRepository.fetchProgress(ctx)) {
                    is ProgressFetch.Found -> {
                        val cloud = fetch.data
                        if (shouldRestoreCloud(local.updatedAtMs, cloud.updatedAtMs)) {
                            val restored = cloud.toEconomyState(current)
                            if (restored != null) {
                                val hadNoLocalProgress = current.updatedAtMs == 0L
                                EconomyAndPetStore.updateFromSync(restored)
                                // Apply the cloud streak/focus snapshot to the study store BEFORE
                                // computing the baseline below, so the baseline naturally includes
                                // restored values and the next genuine upload cannot overwrite the
                                // cloud snapshot with this device's zeros (v2.0.8 follow-up FIX B).
                                // H-05 Step 1 (v3.5.31): Do not regress maxOf streak/focus minutes with
                                // blind LWW when FirestoreSyncManager is active.
                                if (shouldApplyProgressStudySnapshot(
                                        FirestoreSyncManager.isFirestoreActiveForDedupe(ctx)
                                    )
                                ) {
                                    StudyHistoryStore.applyProgressSnapshot(
                                        ctx,
                                        streakDays = cloud.streakDays,
                                        totalFocusMinutes = cloud.totalFocusMinutes,
                                        lastStudyDate = cloud.lastStudyDate
                                    )
                                }
                                syncedUid = uid
                                // Baseline = the restored local payload, so the restore emission
                                // itself does not trigger an immediate re-upload.
                                lastUploaded = EconomyAndPetStore.state.value.toProgressData(
                                    streakDays = StudyHistoryStore.getStreakDays(ctx),
                                    totalFocusMinutes = StudyHistoryStore.getTotalFocusMinutes(ctx),
                                    lastStudyDate = StudyHistoryStore.getLastStudyDate(ctx),
                                    updatedAtMs = restored.updatedAtMs
                                )
                                if (hadNoLocalProgress) {
                                    withContext(Dispatchers.Main) {
                                        Toast.makeText(
                                            ctx,
                                            ctx.getString(R.string.progress_restored_toast),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                return@withLock
                            }
                        }
                        // Local newer/equal: upload local below.
                    }
                    is ProgressFetch.Missing -> Unit // upload local below
                    is ProgressFetch.Failed -> return@withLock // stay dirty; retry later
                }
                if (ProgressSyncRepository.uploadProgress(ctx, uploadData)) {
                    syncedUid = uid
                    lastUploaded = uploadData
                }
                return@withLock
            }

            val last = lastUploaded
            if (last == null || !sameProgressPayload(local, last)) {
                if (ProgressSyncRepository.uploadProgress(ctx, uploadData)) {
                    lastUploaded = uploadData
                }
                // On failure lastUploaded stays unchanged: next emission/retryNow re-uploads.
            }
        }
    }

    private const val DEBOUNCE_MS = 5_000L
}
