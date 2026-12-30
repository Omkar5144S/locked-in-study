package app.omkar.lockedin.nativeui.sync

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.CardEntity
import app.omkar.lockedin.data.db.EconomyLedgerEntryEntity
import app.omkar.lockedin.data.db.SessionEntity
import app.omkar.lockedin.nativeui.data.EconomyLedger
import app.omkar.lockedin.nativeui.data.EconomyLogic
import app.omkar.lockedin.nativeui.data.EconomyState
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * v3.5.44 HLC Sync Engine unit + Robolectric tests:
 * - G1: HLC monotonicity, rollover, receive rule, fixed-width string order, field-level LWW edge cases.
 * - G2: Firestore disk cache explicitly disabled via `memoryCacheSettings {}`; Room v21 tombstones.
 * - G3: Tombstone GC safety invariants & append-only economy ledger immutability.
 */
@RunWith(RobolectricTestRunner::class)
class HlcSyncEngineTest {

    // ---------- G1: HLC Core ----------

    @Test
    fun hlcFormatIsFixedWidthAndLexicographicallySortable() {
        val t1 = HlcTimestamp(1_700_000_000_000L, 0, "nodeaaaa")
        val t2 = HlcTimestamp(1_700_000_000_000L, 1, "nodeaaaa")
        val t3 = HlcTimestamp(1_700_000_000_000L, 1, "nodeaaab")
        val t4 = HlcTimestamp(1_700_000_000_001L, 0, "node0000")

        val s1 = t1.toHlcString()
        val s2 = t2.toHlcString()
        val s3 = t3.toHlcString()
        val s4 = t4.toHlcString()

        assertEquals("001700000000000-0000-nodeaaaa", s1)
        assertTrue(s1 < s2)
        assertTrue(s2 < s3)
        assertTrue(s3 < s4)
        assertEquals(t1, HlcTimestamp.parse(s1))
        assertNull(HlcTimestamp.parse("not-an-hlc"))
        assertNull(HlcTimestamp.parse(""))
        assertNull(HlcTimestamp.parse(null))
    }

    @Test
    fun hlcNowIsStrictlyMonotonicEvenOnBackwardClockJump() {
        var fakeMs = 1_700_000_100_000L
        val clock = HybridLogicalClock("dev11111") { fakeMs }

        val a = clock.now()
        val b = clock.now() // same physical ms
        fakeMs = 1_700_000_000_000L // clock jumps backwards 100s
        val c = clock.now()
        val d = clock.now()

        assertTrue(a < b)
        assertTrue(b < c)
        assertTrue(c < d)
        assertEquals(1_700_000_100_000L, c.physicalMs)
        assertEquals(2, c.counter)
        assertEquals(3, d.counter)
    }

    @Test
    fun hlcCounterRolloverBumpsPhysicalMsWithoutLosingOrder() {
        val fakeMs = 1_700_000_000_000L
        val clock = HybridLogicalClock("dev11111") { fakeMs }
        clock.seedFrom(HlcTimestamp(fakeMs, HlcTimestamp.MAX_COUNTER, "dev00000").toHlcString())

        val rolled = clock.now()
        assertEquals(fakeMs + 1L, rolled.physicalMs)
        assertEquals(0, rolled.counter)
    }

    @Test
    fun hlcReceiveAdvancesPastBothLocalAndRemote() {
        val fakeMs = 1_700_000_000_000L
        val clock = HybridLogicalClock("devA0001") { fakeMs }
        val local = clock.now()
        val remoteFuture = HlcTimestamp(fakeMs + 50_000L, 7, "devB0002")

        val merged = clock.receive(remoteFuture)
        assertTrue(merged > local)
        assertTrue(merged > remoteFuture)
        assertEquals(remoteFuture.physicalMs, merged.physicalMs)
        assertEquals(8, merged.counter)
        assertEquals("devA0001", merged.nodeId)
    }

    // ---------- G1: Field-Level LWW ----------

    @Test
    fun fieldLevelLwwPreservesConcurrentDisjointEdits() {
        val t1 = HlcTimestamp(1_700_000_000_000L, 0, "devA0001").toHlcString()
        val t2 = HlcTimestamp(1_700_000_000_005L, 0, "devB0002").toHlcString()
        val t3 = HlcTimestamp(1_700_000_000_008L, 0, "devA0001").toHlcString()

        val local = JSONObject().put("title", "Electrostatics").put("notes", "Local edit").put("minutes", 25)
        val localHlcs = mapOf("title" to t1, "notes" to t3, "minutes" to t1)

        val remote = JSONObject().put("title", "Gauss Law").put("notes", "Old note").put("minutes", 25)
        val remoteHlcs = mapOf("title" to t2, "notes" to t1, "minutes" to t1)

        val res = FieldLevelLwwResolver.mergeJsonObjects(local, localHlcs, remote, remoteHlcs)
        assertEquals("Gauss Law", res.merged.getString("title"))
        assertEquals("Local edit", res.merged.getString("notes"))
        assertEquals(25, res.merged.getInt("minutes"))
        assertTrue(res.localWonAny)
        assertTrue(res.remoteWonAny)
        assertEquals(t3, res.winningHlc)
    }

    @Test
    fun fieldLevelLwwDeleteWinsTieAndSupportsRecreate() {
        val tDel = HlcTimestamp(1_700_000_000_010L, 0, "devA0001").toHlcString()
        val tRecreate = HlcTimestamp(1_700_000_000_020L, 0, "devB0002").toHlcString()

        val mergedTie = FieldLevelLwwResolver.mergeFields(
            localFields = mapOf(FieldLevelLwwResolver.FIELD_DELETED_AT_HLC to HlcFieldValue(null, tDel)),
            remoteFields = mapOf(FieldLevelLwwResolver.FIELD_DELETED_AT_HLC to HlcFieldValue(tDel, tDel))
        )
        assertEquals(tDel, mergedTie[FieldLevelLwwResolver.FIELD_DELETED_AT_HLC]?.value)
        assertTrue(HlcTimestamp.isDeleted(tDel, tDel))
        assertFalse(HlcTimestamp.isDeleted(tDel, tRecreate))
    }

    @Test
    fun fieldLevelLwwNodeIdBreaksEqualPhysicalAndCounterTies() {
        val hlcLow = HlcTimestamp(1_700_000_000_000L, 3, "nodeA").toHlcString()
        val hlcHigh = HlcTimestamp(1_700_000_000_000L, 3, "nodeB").toHlcString()

        val winner = FieldLevelLwwResolver.resolveField(
            local = HlcFieldValue("fromA", hlcLow),
            remote = HlcFieldValue("fromB", hlcHigh)
        )
        assertEquals("fromB", winner?.value)
    }

    // ---------- G2: Firestore Memory Cache Guard ----------

    @Test
    fun firestorePersistenceDisabledExplicitlyViaMemoryCacheSettings() {
        val syncSrc = File("src/main/java/app/omkar/lockedin/nativeui/data/FirestoreSyncManager.kt").readText()
        assertTrue(
            "FirestoreSyncManager must configure memoryCacheSettings {}",
            syncSrc.contains("memoryCacheSettings {}")
        )
        assertFalse(
            "FirestoreSyncManager must NOT enable PersistentCacheSettings",
            syncSrc.contains("PersistentCacheSettings")
        )
        val appSrc = File("src/main/java/app/omkar/lockedin/Application.java").readText()
        assertTrue(
            "Application.onCreate must invoke ensureMemoryCacheConfigured()",
            appSrc.contains("ensureMemoryCacheConfigured()")
        )
    }

    // ---------- G2 + G3: Room v21 Migration, Tombstone GC & Append-Only Ledger ----------

    @Test
    fun migration20To21PreservesRowsAndAddsTombstonesAndLedgerTable() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "hlc_v20_to_v21_test.db"
        context.deleteDatabase(dbName)

        val schema20 = JSONObject(File("schemas/app.omkar.lockedin.data.db.AppDatabase/20.json").readText())
        val database = schema20.getJSONObject("database")
        val entities = database.getJSONArray("entities")
        val setupQueries = database.getJSONArray("setupQueries")

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(20) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        for (i in 0 until entities.length()) {
                            val entity = entities.getJSONObject(i)
                            val tableName = entity.getString("tableName")
                            val createSql = entity.getString("createSql").replace("\${TABLE_NAME}", tableName)
                            db.execSQL(createSql)
                            val indices = entity.optJSONArray("indices")
                            if (indices != null) {
                                for (j in 0 until indices.length()) {
                                    val idxSql = indices.getJSONObject(j).getString("createSql")
                                        .replace("\${TABLE_NAME}", tableName)
                                    db.execSQL(idxSql)
                                }
                            }
                        }
                        for (i in 0 until setupQueries.length()) {
                            db.execSQL(setupQueries.getString(i))
                        }
                        db.execSQL(
                            "INSERT INTO `sessions` VALUES ('s1', '2026-12-20', 45, 'Physics', 'POMODORO', 1700000000000, 12, '[]')"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                })
                .build()
        )
        helper.writableDatabase.close()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_20_21, AppDatabase.MIGRATION_21_22)
            .allowMainThreadQueries()
            .build()
        try {
            val session = db.sessionEntityDao().getAll().singleOrNull()
            assertNotNull(session)
            assertEquals("s1", session?.id)
            assertNull(session?.deletedAtHlc)

            val inserted = db.economyLedgerDao().append(
                EconomyLedgerEntryEntity(
                    id = "e1",
                    deltaCoins = 50,
                    deltaTotalXp = 100,
                    deltaPetXp = 40,
                    reason = "SEED",
                    hlc = HlcTimestamp(1_700_000_000_000L, 0, "dev1").toHlcString(),
                    nodeId = "dev1",
                    createdAtMs = 1_700_000_000_000L
                )
            )
            assertTrue(inserted > 0L)
            assertEquals(50, db.economyLedgerDao().sumCoins())
        } finally {
            db.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun tombstoneGcRefusesUnsyncedAndPurgesOnlyConfirmedExpiredRecords() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val nowMs = 1_800_000_000_000L
            val tenDaysAgoHlc = HlcTimestamp(nowMs - 10L * 86_400_000L, 0, "devA").toHlcString()
            val threeDaysAgoHlc = HlcTimestamp(nowMs - 3L * 86_400_000L, 0, "devA").toHlcString()
            val eightDaysAgoHlc = HlcTimestamp(nowMs - 8L * 86_400_000L, 0, "devA").toHlcString()
            val nineDaysAgoHlc = HlcTimestamp(nowMs - 9L * 86_400_000L, 0, "devB").toHlcString()

            db.sessionEntityDao().insertAll(
                listOf(
                    SessionEntity("live", "2026-12-30", 30, "Maths", "FOCUS", nowMs, 5, emptyList(), deletedAtHlc = null),
                    SessionEntity("old_confirmed", "2026-12-20", 30, "Maths", "FOCUS", nowMs, 5, emptyList(), deletedAtHlc = tenDaysAgoHlc),
                    SessionEntity("old_unsynced", "2026-12-22", 30, "Maths", "FOCUS", nowMs, 5, emptyList(), deletedAtHlc = eightDaysAgoHlc),
                    SessionEntity("recent_deleted", "2026-12-27", 30, "Maths", "FOCUS", nowMs, 5, emptyList(), deletedAtHlc = threeDaysAgoHlc)
                )
            )
            db.cardEntityDao().insert(
                CardEntity("c_old", "NOTE", "n1", "F", "B", 2.5f, 1, 1, nowMs, 0, 0f, 0f, nowMs, nowMs, deletedAtHlc = tenDaysAgoHlc)
            )

            // 1. Missing/empty watermarks -> MUST skip safely
            val skippedEmpty = TombstoneGarbageCollector.purgeNow(db, nowMs, emptyList())
            assertTrue(skippedEmpty.skipped)
            assertEquals(4, db.sessionEntityDao().count())

            // 2. Any invalid replica watermark -> MUST skip safely
            val skippedInvalid = TombstoneGarbageCollector.purgeNow(db, nowMs, listOf(eightDaysAgoHlc, "invalid"))
            assertTrue(skippedInvalid.skipped)
            assertEquals(4, db.sessionEntityDao().count())

            // 3. Slowest replica confirmed at 9 days ago -> only `old_confirmed` (10d) purged; `old_unsynced` (8d), `recent_deleted` (3d), and `live` MUST remain
            val res = TombstoneGarbageCollector.purgeNow(
                db = db,
                nowMs = nowMs,
                confirmedReplicaHlcs = listOf(threeDaysAgoHlc, nineDaysAgoHlc)
            )
            assertFalse(res.skipped)
            assertEquals(1, res.purgedByTable["sessions"])
            assertEquals(1, res.purgedByTable["cards"])
            val remainingIds = db.sessionEntityDao().getAll().map { it.id }.toSet()
            assertEquals(setOf("live", "old_unsynced", "recent_deleted"), remainingIds)
            assertEquals(0, db.cardEntityDao().count())
        } finally {
            db.close()
        }
    }

    @Test
    fun economyLedgerIsStrictlyAppendOnlyAndIdempotent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val clock = HybridLogicalClock("devLedger") { 1_700_000_000_000L }
            val emitted = mutableListOf<EconomyLedgerEntry>()
            val ledger = EconomyLedger(
                initialState = EconomyState(coins = 0, totalXp = 0, petXp = 0)
            ).also {
                it.attachLedgerSink(clock = clock) { entry -> emitted.add(entry) }
            }
            ledger.update { EconomyLogic.applyFocusAward(it, EconomyLogic.focusCoinAward(20, 0), nowMs = 1_700_000_000_000L) }
            ledger.update { EconomyLogic.spendCoins(it, 10) ?: it }

            assertEquals(2, emitted.size)
            assertEquals(20, emitted[0].deltaCoins)
            assertEquals(-10, emitted[1].deltaCoins)

            // Duplicate replay must be idempotent both in pure fold and in Room DAO.
            val derived = EconomyLedgerLogic.deriveBalance(emitted + emitted.first())
            assertEquals(ledger.value.coins, derived.coins)
            assertEquals(ledger.value.totalXp, derived.totalXp)
            assertEquals(ledger.value.petXp, derived.petXp)
            assertEquals(2, derived.entryCount)

            val entities = emitted.map {
                EconomyLedgerEntryEntity(
                    id = it.id,
                    deltaCoins = it.deltaCoins,
                    deltaTotalXp = it.deltaTotalXp,
                    deltaPetXp = it.deltaPetXp,
                    deltaStreakFreezes = it.deltaStreakFreezes,
                    reason = it.reason,
                    hlc = it.hlc,
                    nodeId = it.nodeId,
                    createdAtMs = it.createdAtMs
                )
            }
            val dao = db.economyLedgerDao()
            assertTrue(dao.append(entities[0]) > 0L)
            assertEquals(-1L, dao.append(entities[0])) // IGNORE duplicate PK
            assertTrue(dao.append(entities[1]) > 0L)
            assertEquals(10, dao.sumCoins())
            assertEquals(2, dao.countActive())

            // Static source guard: EconomyLedgerDao must never contain @Update or UPDATE SQL.
            val daosSrc = File("src/main/java/app/omkar/lockedin/data/db/Daos.kt").readText()
            val ledgerDaoBlock = daosSrc.substringAfter("interface EconomyLedgerDao")
            assertFalse(ledgerDaoBlock.contains("@Update"))
            assertFalse(ledgerDaoBlock.contains("UPDATE economy_ledger", ignoreCase = true))
            assertFalse(ledgerDaoBlock.contains("DELETE FROM economy_ledger", ignoreCase = true))
        } finally {
            db.close()
        }
    }
}
