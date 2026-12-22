package app.omkar.lockedin.reliability

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.omkar.lockedin.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class FriendMigrationTest {

    @Test
    fun migration14To15CreatesFriendsTablesAndPreservesData() {
        val context = RuntimeEnvironment.getApplication()
        val name = "friend_migration_test.db"
        context.deleteDatabase(name)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(14) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `sessions` (`id` TEXT NOT NULL, PRIMARY KEY(`id`))")
                    db.execSQL("INSERT INTO `sessions` (`id`) VALUES ('s1')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_14_15.migrate(db)

        // Verify all 3 new tables exist and accept inserts
        db.execSQL(
            "INSERT INTO `friends` (`friendUid`,`displayName`,`inviteCode`,`streak`,`xp`,`focusMinutes`,`chaptersDone`,`lastSeenAt`,`isMutual`) " +
                "VALUES ('u2','Riya','ABC123',7,420,120,5,1000,1)"
        )
        db.execSQL(
            "INSERT INTO `friend_requests` (`fromUid`,`displayName`,`inviteCode`,`sentAt`,`status`) " +
                "VALUES ('u3','Kabir','XYZ789',2000,'PENDING')"
        )
        db.execSQL(
            "INSERT INTO `public_profiles` (`uid`,`displayName`,`inviteCode`,`streak`,`xp`,`focusMinutes`,`chaptersDone`,`examTarget`,`classLevel`,`lastSyncedAt`) " +
                "VALUES ('u2','Riya','ABC123',7,420,120,5,'JEE 2028','11',3000)"
        )

        db.query("SELECT COUNT(*) FROM `sessions`").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT `displayName`,`isMutual` FROM `friends` WHERE `friendUid`='u2'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Riya", it.getString(0))
            assertEquals(1, it.getInt(1))
        }
        db.query("SELECT `status` FROM `friend_requests` WHERE `fromUid`='u3'").use {
            assertTrue(it.moveToFirst())
            assertEquals("PENDING", it.getString(0))
        }
        db.query("SELECT `examTarget` FROM `public_profiles` WHERE `uid`='u2'").use {
            assertTrue(it.moveToFirst())
            assertEquals("JEE 2028", it.getString(0))
        }

        db.close()
        helper.close()
        context.deleteDatabase(name)
    }
}
