package app.omkar.lockedin.nativeui.ui.onboarding

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * 5-slide first-launch onboarding (v3.3.0.8 G7).
 * No Room migration; completion flag stored under `onboarding_completed`.
 */
enum class OnboardingSlide(val title: String, val body: String) {
    WELCOME(
        title = "Welcome to LOCKED-IN Study",
        body = "Calm, offline-first focus timer, revision, and study companion."
    ),
    PICK_EXAM(
        title = "Pick your exam",
        body = "Choose JEE or NEET and your class level. You can change this anytime."
    ),
    PICK_LANGUAGE(
        title = "Pick your language",
        body = "English and Hindi are independent of your exam track."
    ),
    FIRST_SESSION(
        title = "Start your first session",
        body = "Jump into a quick 25-minute focus block, or skip for now."
    ),
    MEET_SENSEI(
        title = "Meet Sensei",
        body = "Ask doubts, review mistakes, and plan your next revision block."
    )
}

interface OnboardingFlagBackend {
    fun getBoolean(key: String, default: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
}

class SharedPrefsOnboardingBackend(context: Context) : OnboardingFlagBackend {
    private val prefs = context.applicationContext.getSharedPreferences(
        OnboardingFlagStore.PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }
}

class OnboardingFlagStore(private val backend: OnboardingFlagBackend) {
    fun isCompleted(): Boolean = backend.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    fun markCompleted() = backend.putBoolean(KEY_ONBOARDING_COMPLETED, true)

    companion object {
        const val PREFS_NAME = "lockedin_onboarding_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

        fun shouldShowFirstSessionHint(onboardingCompleted: Boolean, totalSessions: Int): Boolean =
            onboardingCompleted && totalSessions <= 0
    }
}

data class OnboardingSelectionState(
    val currentIndex: Int = 0,
    val exam: String = "JEE",
    val classLevel: String = "12",
    val language: String = "en",
    val skippedSlides: Set<OnboardingSlide> = emptySet(),
    val completed: Boolean = false
)

class OnboardingController(private val flagStore: OnboardingFlagStore) {
    var state = OnboardingSelectionState(completed = flagStore.isCompleted())
        private set

    val slideCount: Int get() = OnboardingSlide.entries.size

    fun currentSlide(): OnboardingSlide = OnboardingSlide.entries[state.currentIndex.coerceIn(0, slideCount - 1)]

    fun selectExam(exam: String, classLevel: String) {
        state = state.copy(exam = exam, classLevel = classLevel)
    }

    fun selectLanguage(language: String) {
        state = state.copy(language = language)
    }

    fun next(): Boolean {
        return if (state.currentIndex < slideCount - 1) {
            state = state.copy(currentIndex = state.currentIndex + 1)
            false
        } else {
            finish()
            true
        }
    }

    fun skipCurrent(): Boolean {
        state = state.copy(skippedSlides = state.skippedSlides + currentSlide())
        return next()
    }

    fun skipAll() {
        state = state.copy(skippedSlides = OnboardingSlide.entries.toSet())
        finish()
    }

    fun finish() {
        flagStore.markCompleted()
        state = state.copy(completed = true)
    }
}

@Composable
fun OnboardingPagerScreen(
    controller: OnboardingController,
    onDone: () -> Unit,
    onStartFirstSession: () -> Unit = onDone,
    streamlined: Boolean = false,
    onOpenSampleNote: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val slides = if (streamlined) {
        listOf(OnboardingSlide.PICK_EXAM, OnboardingSlide.FIRST_SESSION)
    } else {
        OnboardingSlide.entries
    }
    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()
    val reducedMotion = app.omkar.lockedin.nativeui.motion.LocalReducedMotion.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(onClick = {
                controller.skipAll()
                onDone()
            }) {
                Text("Skip")
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            val slide = slides[page]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(slide.title, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(12.dp))
                Text(slide.body, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(20.dp))
                when (slide) {
                    OnboardingSlide.PICK_EXAM -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("JEE", "NEET").forEach { exam ->
                                FilterChip(
                                    selected = controller.state.exam == exam,
                                    onClick = { controller.selectExam(exam, controller.state.classLevel) },
                                    label = { Text(exam) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("11", "12", "Dropper").forEach { lvl ->
                                FilterChip(
                                    selected = controller.state.classLevel == lvl,
                                    onClick = { controller.selectExam(controller.state.exam, lvl) },
                                    label = { Text(lvl) }
                                )
                            }
                        }
                    }
                    OnboardingSlide.PICK_LANGUAGE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("en" to "English", "hi" to "Hindi").forEach { (code, label) ->
                                FilterChip(
                                    selected = controller.state.language == code,
                                    onClick = { controller.selectLanguage(code) },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    OnboardingSlide.FIRST_SESSION -> {
                        Button(onClick = {
                            controller.finish()
                            onStartFirstSession()
                        }) {
                            Text("Start 25m focus")
                        }
                        if (onOpenSampleNote != null) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = {
                                controller.finish()
                                onOpenSampleNote()
                            }) {
                                Text("Open starter note")
                            }
                        }
                    }
                    else -> Unit
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${pagerState.currentPage + 1} / ${slides.size}", style = MaterialTheme.typography.labelMedium)
            Button(onClick = {
                if (pagerState.currentPage < slides.lastIndex) {
                    controller.next()
                    scope.launch {
                        if (reducedMotion) pagerState.scrollToPage(pagerState.currentPage + 1)
                        else pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                } else {
                    controller.finish()
                    onDone()
                }
            }) {
                Text(if (pagerState.currentPage == slides.lastIndex) "Done" else "Next")
            }
        }
    }
}

@Composable
fun FirstSessionHintCard(
    onStartSession: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("No sessions yet — start one", style = MaterialTheme.typography.titleSmall)
            Text("Your focus streak and insights appear after your first session.", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onStartSession) {
                Text("Start focus")
            }
        }
    }
}
