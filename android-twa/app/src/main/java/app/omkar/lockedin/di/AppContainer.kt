package app.omkar.lockedin.di

import android.content.Context
import app.omkar.lockedin.data.db.AppDatabase
import app.omkar.lockedin.data.repository.CardRepository
import app.omkar.lockedin.data.repository.FormulaBankRepository
import app.omkar.lockedin.data.repository.MistakeRepository
import app.omkar.lockedin.data.repository.MockResultRepository
import app.omkar.lockedin.data.repository.MockTestRepository
import app.omkar.lockedin.data.repository.PyqAttemptRepository
import app.omkar.lockedin.data.repository.SessionRepository
import app.omkar.lockedin.data.repository.SyllabusRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual service locator. Existing ViewModels are intentionally not wired to it
 * in Phase 1; new Phase 2-4 code uses these repositories.
 */
class AppContainer @JvmOverloads constructor(
    context: Context,
    databaseOverride: AppDatabase? = null
) {
    private val appContext = context.applicationContext
    private val providedDatabase: AppDatabase? = databaseOverride

    val applicationScope: CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { providedDatabase ?: AppDatabase.build(appContext) }

    val sessionRepository: SessionRepository by lazy {
        SessionRepository(database.sessionEntityDao())
    }
    val mistakeRepository: MistakeRepository by lazy {
        MistakeRepository(database.mistakeEntityDao())
    }
    val pyqAttemptRepository: PyqAttemptRepository by lazy {
        PyqAttemptRepository(
            database.pyqAttemptEntityDao(),
            database.chapterStatsDao(),
            database,
            onLocalWrite = { tag ->
                runCatching { app.omkar.lockedin.nativeui.data.SyncRepository.notifyLocalWrite(appContext, tag) }
            }
        )
    }
    val syllabusRepository: SyllabusRepository by lazy {
        SyllabusRepository(
            database.syllabusSubjectDao(),
            database.syllabusChapterDao(),
            database.syllabusTopicDao(),
            database.chapterAliasDao(),
            database.chapterStatsDao()
        )
    }
    val cardRepository: CardRepository by lazy {
        CardRepository(database.cardEntityDao())
    }
    val mockTestRepository: MockTestRepository by lazy {
        MockTestRepository(database.mockTestDao())
    }
    val mockResultRepository: MockResultRepository by lazy {
        MockResultRepository(database.mockResultDao())
    }
    /** Milestone D3: auto-banked formula cards. */
    val formulaBankRepository: FormulaBankRepository by lazy {
        FormulaBankRepository(
            database.formulaBankDao(),
            onLocalWrite = { tag ->
                runCatching { app.omkar.lockedin.nativeui.data.SyncRepository.notifyLocalWrite(appContext, tag) }
            }
        )
    }
    /** Milestone C5: cached student context aggregate. */
    val studentContextRepository: app.omkar.lockedin.nativeui.data.StudentContextRepository by lazy {
        app.omkar.lockedin.nativeui.data.StudentContextRepository(appContext, database)
    }

    /** Milestone C4: encrypted BYOK key store + shared client (LRU cache + circuit breaker). */
    val aiKeyStore: app.omkar.lockedin.nativeui.ai.AiKeyStore by lazy {
        app.omkar.lockedin.nativeui.ai.AiKeyStore(appContext)
    }
    val byokClient: app.omkar.lockedin.nativeui.ai.ByokClient by lazy {
        app.omkar.lockedin.nativeui.ai.ByokClient(aiKeyStore)
    }

    /** Milestone F1: Peer Study Pods 2.0 (local-first async check-in groups). */
    val podRepository: app.omkar.lockedin.nativeui.data.PodRepository by lazy {
        app.omkar.lockedin.nativeui.data.PodRepository(database.peerPodDao())
    }

    /** Milestone F9: persistent AI doubt threads repository. */
    val doubtThreadRepository: app.omkar.lockedin.nativeui.data.DoubtThreadRepository by lazy {
        app.omkar.lockedin.nativeui.data.DoubtThreadRepository(database.doubtThreadDao())
    }

    /** Milestone G1: Rough-Work History repository. */
    val notebookPageRepository: app.omkar.lockedin.nativeui.data.NotebookPageRepository by lazy {
        app.omkar.lockedin.nativeui.data.NotebookPageRepository(database.notebookPageDao())
    }

    /** Milestone G3: Definition Bank repository. */
    val definitionBankRepository: app.omkar.lockedin.nativeui.data.DefinitionBankRepository by lazy {
        app.omkar.lockedin.nativeui.data.DefinitionBankRepository(database.definitionBankDao())
    }

    /** Milestone G11: Basic Lecture Recorder repository. */
    val lectureRecordingRepository: app.omkar.lockedin.nativeui.data.LectureRecordingRepository by lazy {
        app.omkar.lockedin.nativeui.data.LectureRecordingRepository(database.lectureRecordingDao())
    }
}
