package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SessionEntity::class,
        MistakeEntity::class,
        PyqAttemptEntity::class,
        ChapterStatsEntity::class,
        SyllabusSubjectEntity::class,
        SyllabusChapterEntity::class,
        SyllabusTopicEntity::class,
        ChapterAliasEntity::class,
        CardEntity::class,
        MockTestEntity::class,
        MockResultEntity::class,
        StudentContextEntity::class,
        FormulaBankEntryEntity::class,
        SessionTemplateEntity::class,
        BookmarkEntity::class,
        LectureCheckpointEntity::class,
        PeerPodEntity::class,
        PodMembershipEntity::class,
        PodCheckInEntity::class,
        DoubtThreadEntity::class,
        DoubtMessageEntity::class,
        NotebookPageEntity::class,
        DefinitionEntity::class,
        LectureRecordingEntity::class,
        FriendEntity::class,
        FriendRequestEntity::class,
        PublicProfileEntity::class,
        GuildEntity::class,
        GuildMemberEntity::class,
        GuildInviteEntity::class,
        BodyCheckInEntity::class,
        StrokeGroupEntity::class,
        StrokeGroupSyllabusXrefEntity::class,
        SyllabusNodeEntity::class,
        SyllabusClosureEntity::class,
        MistakeEventEntity::class,
        DnaProfileLocalEntity::class,
        EconomyLedgerEntryEntity::class,
        FocusParkedThoughtEntity::class
    ],
    version = 22,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionEntityDao(): SessionEntityDao
    abstract fun mistakeEntityDao(): MistakeEntityDao
    abstract fun pyqAttemptEntityDao(): PyqAttemptEntityDao
    abstract fun chapterStatsDao(): ChapterStatsDao
    abstract fun syllabusSubjectDao(): SyllabusSubjectDao
    abstract fun syllabusChapterDao(): SyllabusChapterDao
    abstract fun syllabusTopicDao(): SyllabusTopicDao
    abstract fun chapterAliasDao(): ChapterAliasDao
    abstract fun cardEntityDao(): CardEntityDao
    abstract fun mockTestDao(): MockTestDao
    abstract fun mockResultDao(): MockResultDao
    abstract fun studentContextDao(): StudentContextDao
    abstract fun formulaBankDao(): FormulaBankDao
    abstract fun sessionTemplateDao(): SessionTemplateDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun lectureCheckpointDao(): LectureCheckpointDao
    abstract fun peerPodDao(): PeerPodDao
    abstract fun doubtThreadDao(): DoubtThreadDao
    abstract fun notebookPageDao(): NotebookPageDao
    abstract fun definitionBankDao(): DefinitionBankDao
    abstract fun lectureRecordingDao(): LectureRecordingDao
    abstract fun friendDao(): FriendDao
    abstract fun friendRequestDao(): FriendRequestDao
    abstract fun publicProfileDao(): PublicProfileDao
    abstract fun guildDao(): GuildDao
    abstract fun bodyCheckInDao(): BodyCheckInDao
    abstract fun strokeGroupDao(): StrokeGroupDao
    abstract fun syllabusNodeDao(): SyllabusNodeDao
    abstract fun mistakeDnaDao(): MistakeDnaDao
    abstract fun economyLedgerDao(): EconomyLedgerDao
    abstract fun focusParkedThoughtDao(): FocusParkedThoughtDao

    companion object {
        const val DB_NAME = "lockedin.db"

        /**
         * v1 -> v2: adds the per-chapter aggregate table populated from the
         * legacy stats_json blob by StorageMigrator v2.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `chapter_stats` (" +
                        "`subject` TEXT NOT NULL, " +
                        "`chapter` TEXT NOT NULL, " +
                        "`correctCount` INTEGER NOT NULL, " +
                        "`totalCount` INTEGER NOT NULL, " +
                        "`lastUpdatedMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`subject`, `chapter`))"
                )
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `ChapterAliasEntity` (" +
                        "`subject` TEXT NOT NULL, `freeChapter` TEXT NOT NULL, " +
                        "`canonicalChapterId` TEXT NOT NULL, PRIMARY KEY(`subject`, `freeChapter`))"
                )
            }
        }

        /**
         * v3 -> v4: adds query indices on hot lookup columns for pyq_attempts and sessions.
         * Additive only — no table rewrites, no data loss.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pyq_attempts_questionId` " +
                        "ON `pyq_attempts` (`questionId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pyq_attempts_subject_chapter` " +
                        "ON `pyq_attempts` (`subject`, `chapter`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pyq_attempts_timestampMs` " +
                        "ON `pyq_attempts` (`timestampMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sessions_dateKey` " +
                        "ON `sessions` (`dateKey`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_sessions_timestampMs` " +
                        "ON `sessions` (`timestampMs`)"
                )
            }
        }

        /** v4 -> v5: Milestone C5 cached student context table (additive only). */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `student_context` (" +
                        "`id` TEXT NOT NULL, " +
                        "`json` TEXT NOT NULL, " +
                        "`refreshedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Milestone D3: formula bank table (additive only). */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `formula_bank` (" +
                        "`id` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`chapter` TEXT NOT NULL, " +
                        "`formulaText` TEXT NOT NULL, " +
                        "`sourceId` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Milestone E1: session templates table (additive only). */
        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `session_templates` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`workMin` INTEGER NOT NULL, " +
                        "`breakMin` INTEGER NOT NULL, " +
                        "`cycles` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Milestone E15: bookmarks + lecture checkpoints tables (additive only). */
        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bookmarks` (" +
                        "`questionId` TEXT NOT NULL, " +
                        "`createdAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`questionId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lecture_checkpoints` (" +
                        "`id` TEXT NOT NULL, " +
                        "`dateKey` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`timestampMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Milestone F1: Peer Study Pods 2.0 tables (additive only). */
        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `peer_pods` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "`createdByUserId` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`active` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pod_memberships` (" +
                        "`podId` TEXT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`joinedAt` INTEGER NOT NULL, " +
                        "`streakDays` INTEGER NOT NULL, " +
                        "`minutesThisWeek` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`podId`, `userId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pod_checkins` (" +
                        "`id` TEXT NOT NULL, " +
                        "`podId` TEXT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`dateKey` TEXT NOT NULL, " +
                        "`minutes` INTEGER NOT NULL, " +
                        "`questionsCount` INTEGER NOT NULL, " +
                        "`timestampMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** Milestone F9: Persistent AI Doubt Threads (additive only). */
        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `doubt_threads` (" +
                        "`id` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`chapter` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`lastMessageAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `doubt_messages` (" +
                        "`id` TEXT NOT NULL, " +
                        "`threadId` TEXT NOT NULL, " +
                        "`role` TEXT NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`timestampMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v10 -> v11: Milestone G1 notebook_pages table for Rough-Work History. */
        val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `notebook_pages` (" +
                        "`id` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`chapter` TEXT, " +
                        "`pageText` TEXT NOT NULL, " +
                        "`savedAtMs` INTEGER NOT NULL, " +
                        "`sourceNoteId` TEXT, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v11 -> v12: Milestone G3 definition_bank table. */
        val MIGRATION_11_12: Migration = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `definition_bank` (" +
                        "`id` TEXT NOT NULL, " +
                        "`term` TEXT NOT NULL, " +
                        "`definition` TEXT NOT NULL, " +
                        "`subject` TEXT NOT NULL, " +
                        "`chapter` TEXT, " +
                        "`sourceType` TEXT NOT NULL, " +
                        "`sourceId` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v12 -> v13: Milestone G11 lecture_recordings table. */
        val MIGRATION_12_13: Migration = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `lecture_recordings` (" +
                        "`id` TEXT NOT NULL, " +
                        "`subject` TEXT, " +
                        "`chapter` TEXT, " +
                        "`audioPath` TEXT NOT NULL, " +
                        "`durationMs` INTEGER NOT NULL, " +
                        "`transcript` TEXT, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }

        /** v13 -> v14: Milestone V adds classLevel to syllabus_chapters and backfills JEE/NEET. */
        val MIGRATION_13_14: Migration = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `syllabus_chapters` ADD COLUMN `classLevel` TEXT NOT NULL DEFAULT 'both'"
                )
                for ((id, level) in app.omkar.lockedin.data.ChapterClassCatalog.ID_CLASS_LEVEL) {
                    db.execSQL(
                        "UPDATE `syllabus_chapters` SET `classLevel` = ? WHERE `id` = ?",
                        arrayOf(level, id)
                    )
                }
            }
        }

        /** v14 -> v15: v3.3.0.2 Friends model (friends, friend_requests, public_profiles). */
        val MIGRATION_14_15: Migration = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `friends` (" +
                        "`friendUid` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`inviteCode` TEXT NOT NULL, " +
                        "`streak` INTEGER NOT NULL DEFAULT 0, " +
                        "`xp` INTEGER NOT NULL DEFAULT 0, " +
                        "`focusMinutes` INTEGER NOT NULL DEFAULT 0, " +
                        "`chaptersDone` INTEGER NOT NULL DEFAULT 0, " +
                        "`lastSeenAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`isMutual` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`friendUid`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `friend_requests` (" +
                        "`fromUid` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`inviteCode` TEXT NOT NULL, " +
                        "`sentAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`status` TEXT NOT NULL DEFAULT 'PENDING', " +
                        "PRIMARY KEY(`fromUid`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `public_profiles` (" +
                        "`uid` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`inviteCode` TEXT NOT NULL, " +
                        "`streak` INTEGER NOT NULL DEFAULT 0, " +
                        "`xp` INTEGER NOT NULL DEFAULT 0, " +
                        "`focusMinutes` INTEGER NOT NULL DEFAULT 0, " +
                        "`chaptersDone` INTEGER NOT NULL DEFAULT 0, " +
                        "`examTarget` TEXT NOT NULL DEFAULT '', " +
                        "`classLevel` TEXT NOT NULL DEFAULT '11', " +
                        "`lastSyncedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`uid`))"
                )
            }
        }

        /** v15 -> v16: v3.3.0.3 Guilds model (guilds, guild_members, guild_invites). */
        val MIGRATION_15_16: Migration = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `guilds` (" +
                        "`guildId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`ownerUid` TEXT NOT NULL, " +
                        "`examTarget` TEXT NOT NULL, " +
                        "`classLevel` TEXT NOT NULL, " +
                        "`weeklyGoalMinutes` INTEGER NOT NULL DEFAULT 0, " +
                        "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                        "`inviteCode` TEXT NOT NULL DEFAULT '', " +
                        "`lastSyncedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`guildId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `guild_members` (" +
                        "`guildId` TEXT NOT NULL, " +
                        "`uid` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`joinedAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`guildId`, `uid`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `guild_invites` (" +
                        "`code` TEXT NOT NULL, " +
                        "`guildId` TEXT NOT NULL, " +
                        "`ownerUid` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL DEFAULT 0, " +
                        "PRIMARY KEY(`code`))"
                )
            }
        }

        /** v16 -> v17: v3.3.0.4 Body stats check-ins table (additive only). */
        val MIGRATION_16_17: Migration = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `body_checkins` (" +
                        "`date` TEXT NOT NULL, " +
                        "`sleepHrs` REAL NOT NULL, " +
                        "`waterGlasses` INTEGER NOT NULL, " +
                        "`exerciseMin` INTEGER NOT NULL, " +
                        "`xpAwarded` INTEGER NOT NULL, " +
                        "`checkedInAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`date`))"
                )
            }
        }

        /** v17 -> v18: v3.5.38 Living Syllabus Tier 0/1 stroke_groups + xref tables and indices. */
        val MIGRATION_17_18: Migration = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stroke_groups` (" +
                        "`id` TEXT NOT NULL, " +
                        "`page_id` TEXT NOT NULL, " +
                        "`notebook_id` TEXT NOT NULL, " +
                        "`kind` TEXT NOT NULL, " +
                        "`left` REAL NOT NULL, " +
                        "`top` REAL NOT NULL, " +
                        "`right` REAL NOT NULL, " +
                        "`bottom` REAL NOT NULL, " +
                        "`stroke_ids_csv` TEXT NOT NULL, " +
                        "`index_state` INTEGER NOT NULL, " +
                        "`detected_shape_tag` TEXT, " +
                        "`updated_at_ms` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stroke_groups_page_id_index_state` " +
                        "ON `stroke_groups` (`page_id`, `index_state`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stroke_group_syllabus_xref` (" +
                        "`stroke_group_id` TEXT NOT NULL, " +
                        "`node_id` TEXT NOT NULL, " +
                        "`confidence` REAL NOT NULL, " +
                        "`source_tier` INTEGER NOT NULL, " +
                        "`updated_at_ms` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`stroke_group_id`, `node_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stroke_group_syllabus_xref_node_id` " +
                        "ON `stroke_group_syllabus_xref` (`node_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stroke_group_syllabus_xref_node_id_confidence` " +
                        "ON `stroke_group_syllabus_xref` (`node_id`, `confidence`)"
                )
            }
        }

        /** v18 -> v19: v3.5.39 Mistake DNA tables (`mistake_events`, `dna_profile_local`) and indices. */
        val MIGRATION_18_19: Migration = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `mistake_events` (" +
                        "`id` TEXT NOT NULL, " +
                        "`questionId` TEXT NOT NULL, " +
                        "`conceptId` TEXT NOT NULL, " +
                        "`failureMode` INTEGER NOT NULL, " +
                        "`failureMask` INTEGER NOT NULL, " +
                        "`weight` REAL NOT NULL, " +
                        "`sourceType` TEXT NOT NULL, " +
                        "`timestampMs` INTEGER NOT NULL, " +
                        "`syncState` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mistake_events_failureMode_timestampMs` " +
                        "ON `mistake_events` (`failureMode`, `timestampMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mistake_events_syncState` " +
                        "ON `mistake_events` (`syncState`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mistake_events_conceptId_timestampMs` " +
                        "ON `mistake_events` (`conceptId`, `timestampMs`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `dna_profile_local` (" +
                        "`failureMode` INTEGER NOT NULL, " +
                        "`ewmaScore` REAL NOT NULL, " +
                        "`cleanSolveStreak` INTEGER NOT NULL, " +
                        "`lastTriggeredMs` INTEGER NOT NULL, " +
                        "`lastUpdatedMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`failureMode`))"
                )
            }
        }

        /** v19 -> v20: v3.5.43 Living Syllabus Tier 2/3 schema (`syllabus_nodes`, `syllabus_closure`, xref + OCR columns). */
        val MIGRATION_19_20: Migration = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `syllabus_nodes` (" +
                        "`node_id` TEXT NOT NULL, " +
                        "`parent_id` TEXT, " +
                        "`exam_code` TEXT NOT NULL, " +
                        "`syllabus_version` TEXT NOT NULL, " +
                        "`node_type` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`exam_weightage_pct` REAL NOT NULL, " +
                        "`is_active_in_exam` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`node_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_syllabus_nodes_parent_id` " +
                        "ON `syllabus_nodes` (`parent_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_syllabus_nodes_exam_code_syllabus_version_node_type` " +
                        "ON `syllabus_nodes` (`exam_code`, `syllabus_version`, `node_type`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `syllabus_closure` (" +
                        "`ancestor_id` TEXT NOT NULL, " +
                        "`descendant_id` TEXT NOT NULL, " +
                        "`depth` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`ancestor_id`, `descendant_id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_syllabus_closure_descendant_id` " +
                        "ON `syllabus_closure` (`descendant_id`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_syllabus_closure_ancestor_id_depth` " +
                        "ON `syllabus_closure` (`ancestor_id`, `depth`)"
                )
                db.execSQL("ALTER TABLE `stroke_groups` ADD COLUMN `recognized_text` TEXT")
                db.execSQL(
                    "ALTER TABLE `stroke_group_syllabus_xref` " +
                        "ADD COLUMN `signal_source` TEXT NOT NULL DEFAULT 'QDOLLAR_SHAPE'"
                )
                db.execSQL(
                    "ALTER TABLE `stroke_group_syllabus_xref` " +
                        "ADD COLUMN `is_user_confirmed` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /** v20 -> v21: v3.5.44 HLC Sync Engine (`deletedAtHlc` tombstones + immutable `economy_ledger`). */
        val MIGRATION_20_21: Migration = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val tombstonedTables = listOf(
                    "sessions",
                    "mistakes",
                    "pyq_attempts",
                    "cards",
                    "mock_tests",
                    "mock_results",
                    "formula_bank",
                    "session_templates",
                    "bookmarks",
                    "lecture_checkpoints",
                    "peer_pods",
                    "pod_checkins",
                    "doubt_threads",
                    "doubt_messages",
                    "notebook_pages",
                    "definition_bank",
                    "lecture_recordings",
                    "body_checkins"
                )
                for (table in tombstonedTables) {
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `deletedAtHlc` TEXT")
                }
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `economy_ledger` (" +
                        "`id` TEXT NOT NULL, " +
                        "`deltaCoins` INTEGER NOT NULL, " +
                        "`deltaTotalXp` INTEGER NOT NULL, " +
                        "`deltaPetXp` INTEGER NOT NULL, " +
                        "`deltaStreakFreezes` INTEGER NOT NULL, " +
                        "`reason` TEXT NOT NULL, " +
                        "`hlc` TEXT NOT NULL, " +
                        "`nodeId` TEXT NOT NULL, " +
                        "`createdAtMs` INTEGER NOT NULL, " +
                        "`syncedAtHlc` TEXT, " +
                        "`deletedAtHlc` TEXT, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_economy_ledger_hlc` " +
                        "ON `economy_ledger` (`hlc`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_economy_ledger_syncedAtHlc` " +
                        "ON `economy_ledger` (`syncedAtHlc`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_economy_ledger_deletedAtHlc` " +
                        "ON `economy_ledger` (`deletedAtHlc`)"
                )
            }
        }

        /**
         * v21 -> v22 (v3.6.6 G2): Adds `focus_parked_thoughts` table for crash-safe Focus timer
         * thought parking lot persistence (strictly local until explicitly reviewed).
         */
        val MIGRATION_21_22: Migration = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `focus_parked_thoughts` (" +
                        "`id` TEXT NOT NULL, " +
                        "`sessionId` TEXT NOT NULL, " +
                        "`noteId` TEXT, " +
                        "`text` TEXT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_parked_thoughts_sessionId` " +
                        "ON `focus_parked_thoughts` (`sessionId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_parked_thoughts_status` " +
                        "ON `focus_parked_thoughts` (`status`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_focus_parked_thoughts_createdAt` " +
                        "ON `focus_parked_thoughts` (`createdAt`)"
                )
            }
        }

        fun build(context: Context, name: String = DB_NAME): AppDatabase {
            // Milestone D10: Room deletes corrupt files itself, so detect a bad
            // header first and record the recovery notice before reopening.
            val dbFile = context.getDatabasePath(name)
            if (DbCorruptionRecovery.isCorruptFile(dbFile)) {
                DbCorruptionRecovery.markRecovered(context)
                DbCorruptionRecovery.backupAndDelete(context, name)
            }
            return try {
                open(context, name)
            } catch (e: Exception) {
                if (!DbCorruptionRecovery.isCorruption(e)) throw e
                DbCorruptionRecovery.markRecovered(context)
                runCatching { app.omkar.lockedin.CrashlyticsReporter.recordException(e) }
                DbCorruptionRecovery.backupAndDelete(context, name)
                open(context, name)
            }
        }

        private fun open(context: Context, name: String): AppDatabase {
            val db = Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12,
                    MIGRATION_12_13,
                    MIGRATION_13_14,
                    MIGRATION_14_15,
                    MIGRATION_15_16,
                    MIGRATION_16_17,
                    MIGRATION_17_18,
                    MIGRATION_18_19,
                    MIGRATION_19_20,
                    MIGRATION_20_21,
                    MIGRATION_21_22
                )
                .build()
            // Room opens lazily; force it so corruption is caught by the wrapper, not a later query.
            db.openHelper.writableDatabase
            return db
        }
    }
}
