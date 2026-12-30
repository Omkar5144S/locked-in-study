package app.omkar.lockedin.data.spatial

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL

/**
 * v3.5.41 G2/G3/G4: Dedicated offline Spatial Memory Room database backed by
 * [BundledSQLiteDriver] so `rtree_i32`, FTS5, JSONB, and STAT4 are available on every Android
 * API level without altering the 19-version legacy `AppDatabase`.
 */
@Database(
    entities = [
        StrokeClusterEntity::class,
        ClusterPayloadEntity::class,
        BrushEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class SpatialMemoryDatabase : RoomDatabase() {
    abstract fun spatialMemoryDao(): SpatialMemoryDao

    companion object {
        const val DB_NAME = "spatial_memory.db"
        const val COORD_SCALE = 1_000_000

        const val CREATE_RTREE_SQL = """
            CREATE VIRTUAL TABLE IF NOT EXISTS cluster_rtree USING rtree_i32(
                cluster_id, min_x, max_x,
                min_y, max_y,
                min_topic, max_topic
            )
        """

        const val CREATE_TRIGGER_AI_SQL = """
            CREATE TRIGGER IF NOT EXISTS trg_cluster_ai
            AFTER INSERT ON stroke_clusters
            BEGIN
                INSERT INTO cluster_rtree(cluster_id, min_x, max_x, min_y, max_y, min_topic, max_topic)
                VALUES (NEW.cluster_id, NEW.min_x, NEW.max_x, NEW.min_y, NEW.max_y, NEW.topic_id, NEW.topic_id);
            END
        """

        const val CREATE_TRIGGER_AU_SQL = """
            CREATE TRIGGER IF NOT EXISTS trg_cluster_au
            AFTER UPDATE OF min_x, max_x, min_y, max_y, topic_id ON stroke_clusters
            BEGIN
                DELETE FROM cluster_rtree WHERE cluster_id = OLD.cluster_id;
                INSERT INTO cluster_rtree(cluster_id, min_x, max_x, min_y, max_y, min_topic, max_topic)
                VALUES (NEW.cluster_id, NEW.min_x, NEW.max_x, NEW.min_y, NEW.max_y, NEW.topic_id, NEW.topic_id);
            END
        """

        const val CREATE_TRIGGER_AD_SQL = """
            CREATE TRIGGER IF NOT EXISTS trg_cluster_ad
            AFTER DELETE ON stroke_clusters
            BEGIN
                DELETE FROM cluster_rtree WHERE cluster_id = OLD.cluster_id;
            END
        """

        fun normalizeCoord(value: Float): Int =
            (value.coerceIn(0f, 1f) * COORD_SCALE).toInt().coerceIn(0, COORD_SCALE)

        fun denormalizeCoord(value: Int): Float =
            value.coerceIn(0, COORD_SCALE).toFloat() / COORD_SCALE.toFloat()

        /**
         * Creates the `SQLiteConnection`-based Room callback configuring:
         * - `onCreate`: 3D `rtree_i32` virtual table and 3 sync triggers (runs once on initial creation).
         * - `onOpen`: lightweight WAL, timeout, FK, and recursive-trigger PRAGMAs only (no repeated DDL).
         */
        fun createCallback(
            onDdlCreated: (() -> Unit)? = null,
            onOpened: (() -> Unit)? = null
        ): Callback = object : Callback() {
            override fun onCreate(connection: SQLiteConnection) {
                ensureRtreeAndTriggers(connection)
                onDdlCreated?.invoke()
            }

            override fun onOpen(connection: SQLiteConnection) {
                connection.execSQL("PRAGMA journal_mode=WAL")
                connection.execSQL("PRAGMA synchronous=NORMAL")
                connection.execSQL("PRAGMA busy_timeout=5000")
                connection.execSQL("PRAGMA wal_autocheckpoint=1000")
                connection.execSQL("PRAGMA foreign_keys=ON")
                connection.execSQL("PRAGMA recursive_triggers=ON")
                onOpened?.invoke()
            }
        }

        private fun ensureRtreeAndTriggers(connection: SQLiteConnection) {
            connection.execSQL(CREATE_RTREE_SQL)
            connection.execSQL(CREATE_TRIGGER_AI_SQL)
            connection.execSQL(CREATE_TRIGGER_AU_SQL)
            connection.execSQL(CREATE_TRIGGER_AD_SQL)
        }

        fun build(
            context: Context,
            name: String = DB_NAME,
            driver: SQLiteDriver = BundledSQLiteDriver()
        ): SpatialMemoryDatabase =
            Room.databaseBuilder(context.applicationContext, SpatialMemoryDatabase::class.java, name)
                .setDriver(driver)
                .addCallback(createCallback())
                .build()

        fun buildInMemory(
            context: Context,
            driver: SQLiteDriver = BundledSQLiteDriver()
        ): SpatialMemoryDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, SpatialMemoryDatabase::class.java)
                .setDriver(driver)
                .addCallback(createCallback())
                .build()
    }
}
