package app.omkar.lockedin.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SessionEntity::class,
        MistakeEntity::class,
        PyqAttemptEntity::class,
        SyllabusSubjectEntity::class,
        SyllabusChapterEntity::class,
        SyllabusTopicEntity::class,
        CardEntity::class,
        MockTestEntity::class,
        MockResultEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionEntityDao(): SessionEntityDao
    abstract fun mistakeEntityDao(): MistakeEntityDao
    abstract fun pyqAttemptEntityDao(): PyqAttemptEntityDao
    abstract fun syllabusSubjectDao(): SyllabusSubjectDao
    abstract fun syllabusChapterDao(): SyllabusChapterDao
    abstract fun syllabusTopicDao(): SyllabusTopicDao
    abstract fun cardEntityDao(): CardEntityDao
    abstract fun mockTestDao(): MockTestDao
    abstract fun mockResultDao(): MockResultDao

    companion object {
        const val DB_NAME = "lockedin.db"

        fun build(context: Context, name: String = DB_NAME): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, name)
                .build()
    }
}
