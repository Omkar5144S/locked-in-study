package app.omkar.lockedin.reliability

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.db.GuildEntity
import app.omkar.lockedin.data.db.GuildInviteEntity
import app.omkar.lockedin.data.db.GuildMemberEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

@RunWith(RobolectricTestRunner::class)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [33])
class GuildMigrationTest {

    @Test
    fun freshInstallCreatesGuildTables() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.guildDao()
            dao.upsertGuild(
                GuildEntity(
                    guildId = "g1",
                    name = "JEE Warriors",
                    ownerUid = "u1",
                    examTarget = "JEE",
                    classLevel = "12",
                    weeklyGoalMinutes = 1200,
                    createdAt = 1_000L,
                    inviteCode = "ABC234",
                    lastSyncedAt = 1_000L
                )
            )
            dao.upsertMember(GuildMemberEntity("g1", "u1", "Arjun", 1_000L))
            dao.upsertInvite(GuildInviteEntity("ABC234", "g1", "u1", 1_000L))

            assertEquals("JEE Warriors", dao.getGuild("g1")?.name)
            assertEquals(1, dao.listMembers("g1").size)
            assertEquals("g1", dao.getInvite("ABC234")?.guildId)
        } finally {
            db.close()
        }
    }

    @Test
    fun migration15To16CreatesGuildTablesAndPreservesData() {
        val context = RuntimeEnvironment.getApplication()
        val name = "guild_migration_test.db"
        context.deleteDatabase(name)

        val config = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(name)
            .callback(object : SupportSQLiteOpenHelper.Callback(15) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL("CREATE TABLE IF NOT EXISTS `friends` (`friendUid` TEXT NOT NULL, PRIMARY KEY(`friendUid`))")
                    db.execSQL("INSERT INTO `friends` (`friendUid`) VALUES ('f1')")
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(config)
        val db = helper.writableDatabase
        AppDatabase.MIGRATION_15_16.migrate(db)

        db.execSQL(
            "INSERT INTO `guilds` (`guildId`,`name`,`ownerUid`,`examTarget`,`classLevel`,`weeklyGoalMinutes`,`createdAt`,`inviteCode`,`lastSyncedAt`) " +
                "VALUES ('g1','NEET Squad','u1','NEET','12',900,1000,'XYZ234',1000)"
        )
        db.execSQL(
            "INSERT INTO `guild_members` (`guildId`,`uid`,`displayName`,`joinedAt`) VALUES ('g1','u1','Meera',1000)"
        )
        db.execSQL(
            "INSERT INTO `guild_invites` (`code`,`guildId`,`ownerUid`,`createdAt`) VALUES ('XYZ234','g1','u1',1000)"
        )

        db.query("SELECT COUNT(*) FROM `friends`").use {
            assertTrue(it.moveToFirst())
            assertEquals(1, it.getInt(0))
        }
        db.query("SELECT `name`,`examTarget` FROM `guilds` WHERE `guildId`='g1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("NEET Squad", it.getString(0))
            assertEquals("NEET", it.getString(1))
        }
        db.query("SELECT `displayName` FROM `guild_members` WHERE `guildId`='g1' AND `uid`='u1'").use {
            assertTrue(it.moveToFirst())
            assertEquals("Meera", it.getString(0))
        }
        db.query("SELECT `guildId` FROM `guild_invites` WHERE `code`='XYZ234'").use {
            assertTrue(it.moveToFirst())
            assertEquals("g1", it.getString(0))
        }

        db.close()
        helper.close()
        context.deleteDatabase(name)
    }
}
