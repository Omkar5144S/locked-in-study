package app.omkar.lockedin.nativeui

import app.omkar.lockedin.data.search.NoteSearchFts5Store
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackend
import app.omkar.lockedin.nativeui.ai.local.LiteRtBackendEngine
import app.omkar.lockedin.nativeui.ai.local.LiteRtInferenceSession
import app.omkar.lockedin.nativeui.ai.local.LocalModelSpec
import app.omkar.lockedin.nativeui.ai.local.ThermalBudget
import app.omkar.lockedin.nativeui.ui.notebook.StudyAidPromptBuilder
import app.omkar.lockedin.nativeui.ui.notebook.StudyAidViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * v3.6.22 ("Local Brain") pure-JVM verification suite:
 * - FTS5 context snippet edge cases (start/end/short/missing/blank query)
 * - Strict Gemma 4 E2B JSON parser & streaming chunker
 * - Off-main execution proof for generateFlashcards and askAi
 * - Stable LazyColumn keys, graphicsLayer FAB fade, version & ProGuard pins
 */
class V3622LocalBrainTest {

    private fun resolveRepoFile(relativeFromApp: String, relativeFromRoot: String): File = listOf(
        File(relativeFromApp),
        File("app/$relativeFromApp"),
        File(relativeFromRoot)
    ).firstOrNull { it.exists() }
        ?: error("Could not locate $relativeFromRoot from ${File(".").absolutePath}")

    @Test
    fun fts5ContextSnippetHandlesAllEdgeCases() {
        // Blank inputs
        assertEquals("", NoteSearchFts5Store.extractContextSnippet("", "thermodynamics"))
        assertEquals("", NoteSearchFts5Store.extractContextSnippet("   \n\t ", "heat"))

        // Match at very start of document (no leading ellipsis, trailing ellipsis when clipped)
        val longDoc = "Thermodynamics deals with heat, work, and temperature in macroscopic systems. " +
            "Entropy increases in isolated spontaneous processes according to the second law of thermodynamics."
        val startSnap = NoteSearchFts5Store.extractContextSnippet(longDoc, "Thermodynamics", radiusChars = 50)
        assertTrue("Start match must wrap <mark>: $startSnap", startSnap.startsWith("<mark>Thermodynamics</mark>"))
        assertTrue("Long start match must end with ellipsis: $startSnap", startSnap.endsWith("…"))

        // Match at very end of document (leading ellipsis, no trailing ellipsis)
        val endDoc = "Work done in an isothermal reversible expansion of an ideal gas depends on volume ratio. " +
            "Remember the exact constant for adiabatic gamma."
        val endSnap = NoteSearchFts5Store.extractContextSnippet(endDoc, "gamma", radiusChars = 50)
        assertTrue("Long end match must start with ellipsis: $endSnap", endSnap.startsWith("…"))
        assertTrue("End match must wrap <mark>: $endSnap", endSnap.contains("<mark>gamma</mark>"))
        assertFalse("End match must not add trailing ellipsis: $endSnap", endSnap.endsWith("…"))

        // Very short document
        val shortSnap = NoteSearchFts5Store.extractContextSnippet("Ohm law V=IR", "Ohm", radiusChars = 50)
        assertEquals("<mark>Ohm</mark> law V=IR", shortSnap)

        // Missing query token does not crash
        val missSnap = NoteSearchFts5Store.extractContextSnippet("Simple harmonic motion obeys restoring force.", "quantum", radiusChars = 50)
        assertTrue(missSnap.isNotBlank())

        // Blank query returns clipped preview safely
        val blankQuerySnap = NoteSearchFts5Store.extractContextSnippet(longDoc, "   ", radiusChars = 25)
        assertTrue(blankQuerySnap.isNotBlank())
    }

    @Test
    fun studyAidPromptBuilderParsesValidJsonAndRejectsMalformed() {
        val validJson = """
            {"items":[
              {"question":"SI unit of force?","options":["Newton","Joule","Watt","Pascal"],"answerIndex":0,"explanation":"Force is mass times acceleration (kg·m/s² = N)."},
              {"question":"Bad index","options":["A","B","C","D"],"answerIndex":9,"explanation":"Should be filtered out."}
            ]}
        """.trimIndent()
        val parsed = StudyAidPromptBuilder.parseMcqJson(validJson)
        assertEquals(1, parsed.size)
        assertEquals("SI unit of force?", parsed[0].question)
        assertEquals(0, parsed[0].answerIndex)
        assertTrue(parsed[0].id.isNotBlank())

        assertTrue(StudyAidPromptBuilder.parseMcqJson("not-json").isEmpty())
        assertTrue(StudyAidPromptBuilder.parseMcqJson("").isEmpty())
        assertEquals("F = ma", StudyAidPromptBuilder.parseDoubtAnswerJson("""{"answer":"F = ma"}"""))

        val chunks = StudyAidPromptBuilder.splitForStreaming("Line one is here.\n\nLine two is also here for JEE.")
        assertTrue(chunks.isNotEmpty())
        assertEquals(chunks.map { it.id }.toSet().size, chunks.size)
        assertTrue(chunks.last().isDone)
    }

    @Test
    fun generateFlashcardsAndAskAiExecuteOffMainThread() = runBlocking {
        val callerThreadName = Thread.currentThread().name
        val workerExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "local-ai-worker-test")
        }
        val ioExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "local-ai-io-test")
        }
        val inferenceDispatcher = workerExecutor.asCoroutineDispatcher()
        val ioDispatcher = ioExecutor.asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob())
        val observedThread = AtomicReference<String>("")

        val fakeEngine = object : LiteRtBackendEngine {
            override val backend: LiteRtBackend = LiteRtBackend.CPU_XNNPACK
            override val isLoaded: Boolean = true
            override suspend fun loadModel(spec: LocalModelSpec, budget: ThermalBudget): Boolean = true
            override suspend fun generateJsonStream(
                systemPrompt: String,
                userPrompt: String,
                temperature: Float,
                maxOutputTokens: Int,
                onToken: (String) -> Boolean
            ): String {
                observedThread.set(Thread.currentThread().name)
                return if (userPrompt.contains("MCQs")) {
                    """{"items":[{"question":"Q1","options":["A","B","C","D"],"answerIndex":1,"explanation":"Because B."}]}"""
                } else {
                    """{"answer":"Momentum is conserved when net external force is zero."}"""
                }
            }
            override fun unload() = Unit
        }
        val session = LiteRtInferenceSession(
            cpuEngine = fakeEngine,
            registerForTrimMemory = false
        )
        val vm = StudyAidViewModel(
            inferenceDispatcher = inferenceDispatcher,
            ioDispatcher = ioDispatcher,
            inferenceSession = session,
            externalScope = scope
        )

        try {
            val sample = "Newton's second law states that force equals rate of change of momentum. " +
                "Conservation of momentum holds whenever net external force acting on a system is zero."

            val genJob = vm.generateFlashcards(sample, count = 3)
            genJob.join()
            assertTrue("Inference must run off caller thread", observedThread.get().isNotBlank())
            assertNotEquals(callerThreadName, observedThread.get())
            assertEquals(1, vm.uiState.value.mcqs.size)
            assertTrue(vm.uiState.value.usedLocalLlm)

            observedThread.set("")
            val askJob = vm.askAi(sample, "When is momentum conserved?", streamDelayMs = 0L)
            askJob.join()
            assertTrue("askAi must run off caller thread", observedThread.get().isNotBlank())
            assertNotEquals(callerThreadName, observedThread.get())
            assertTrue(vm.uiState.value.streamChunks.isNotEmpty())
            assertFalse(vm.uiState.value.isStreaming)
        } finally {
            session.close()
            scope.cancel()
            workerExecutor.shutdown()
            ioExecutor.shutdown()
        }
    }

    @Test
    fun studyAidUiUsesStableKeysGraphicsLayerAndPinsAligned() {
        val sheetSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookStudyAidSheet.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookStudyAidSheet.kt"
        ).readText()
        assertTrue(sheetSrc.contains("key = { it.id }"))
        assertTrue(sheetSrc.contains("contentType = { \"stream_chunk\" }"))
        assertTrue(sheetSrc.contains("contentType = { \"mcq_card\" }"))
        assertTrue(sheetSrc.contains(".graphicsLayer {"))
        assertTrue(sheetSrc.contains("StudyAidFloatingActionButton"))

        val notebookSrc = resolveRepoFile(
            "src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt",
            "android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/notebook/NotebookScreen.kt"
        ).readText()
        assertTrue(notebookSrc.contains("result.contextSnippet.ifBlank { result.snippet }"))
        assertTrue(notebookSrc.contains("StudyAidFloatingActionButton("))
        assertTrue(notebookSrc.contains("NotebookStudyAidBottomSheet("))
        assertTrue(notebookSrc.contains("collectAsStateWithLifecycle()"))

        val gradle = resolveRepoFile("build.gradle", "android-twa/app/build.gradle").readText()
        assertTrue(gradle.contains("versionCode 417"))
        assertTrue(gradle.contains("versionName \"3.6.22\""))
        assertTrue(gradle.contains("getDefaultProguardFile('proguard-android.txt')"))

        val proguard = resolveRepoFile("proguard-rules.pro", "android-twa/app/proguard-rules.pro").readText()
        assertTrue(Regex("""(?m)^\s*-dontoptimize\s*$""").containsMatchIn(proguard))

        val props = resolveRepoFile("../gradle.properties", "android-twa/gradle.properties").readText()
        assertTrue(props.contains("android.enableR8.fullMode=false"))
    }
}
