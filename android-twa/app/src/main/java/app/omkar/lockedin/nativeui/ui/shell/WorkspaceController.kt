package app.omkar.lockedin.nativeui.ui.shell

import android.content.Context
import app.omkar.lockedin.nativeui.ui.ai.SplitTab
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import androidx.core.content.edit

enum class WorkspaceResponsiveTier {
    COMPACT,
    MEDIUM,
    EXPANDED
}

/**
 * Pure JVM-testable layout & policy rules for the Stay-in-Flow Landscape Workspace.
 */
object WorkspaceLayoutPolicy {
    const val EXPANDED_MIN_WIDTH_DP = 841
    const val MEDIUM_MIN_WIDTH_DP = 600
    const val LANDSCAPE_DECK_MIN_WIDTH_DP = 720
    const val LANDSCAPE_DECK_MIN_HEIGHT_DP = 360
    const val MAX_MICRO_GOAL_CHARS = 48

    fun tierFor(widthDp: Int): WorkspaceResponsiveTier = when {
        widthDp > 840 -> WorkspaceResponsiveTier.EXPANDED
        widthDp >= MEDIUM_MIN_WIDTH_DP -> WorkspaceResponsiveTier.MEDIUM
        else -> WorkspaceResponsiveTier.COMPACT
    }

    /**
     * Multi-pane command center only activates on wide landscape/tablet widths with enough
     * vertical room so we never cram desktop panes onto portrait or ultra-short split windows.
     */
    fun shouldUseLandscapeCommandCenter(widthDp: Int, heightDp: Int): Boolean =
        widthDp >= LANDSCAPE_DECK_MIN_WIDTH_DP && heightDp >= LANDSCAPE_DECK_MIN_HEIGHT_DP

    fun bentoColumns(widthDp: Int): Int =
        if (widthDp >= LANDSCAPE_DECK_MIN_WIDTH_DP) 2 else 1

    fun pinnedTopBarVisible(
        tier: WorkspaceResponsiveTier,
        isLandscape: Boolean,
        isNotesImmersive: Boolean,
        hasActiveVideo: Boolean
    ): Boolean = isLandscape && !isNotesImmersive && !hasActiveVideo && tier != WorkspaceResponsiveTier.COMPACT

    fun sanitizeMicroGoal(raw: String): String =
        raw.replace('\n', ' ')
            .replace('\r', ' ')
            .trim()
            .take(MAX_MICRO_GOAL_CHARS)
}

data class WorkspaceState(
    val activeDestination: LockedInDestination = LockedInDestination.Focus,
    val activeStudySubTab: String = "ai",
    val activeSplitTab: SplitTab = SplitTab.NOTES,
    val microGoal: String = "",
    val showPinnedFocusBar: Boolean = true,
    val soundscapeMiniPillExpanded: Boolean = false,
    val reducedMotion: Boolean = false,
    val screenWidthDp: Int = 412,
    val screenHeightDp: Int = 800,
    val isTextInputFocused: Boolean = false,
    val videoPlayPauseToggleToken: Int = 0,
    val openTimestampNoteToken: Int = 0
) {
    val responsiveTier: WorkspaceResponsiveTier
        get() = WorkspaceLayoutPolicy.tierFor(screenWidthDp)

    val isLandscapeCommandCenter: Boolean
        get() = WorkspaceLayoutPolicy.shouldUseLandscapeCommandCenter(screenWidthDp, screenHeightDp)

    val insightsBentoColumns: Int
        get() = WorkspaceLayoutPolicy.bentoColumns(screenWidthDp)
}

/**
 * Shell-level single source of truth for workspace pane state, micro-goal, soundscape mini-pill,
 * active study/split tabs, and hardware shortcut coordination.
 */
class WorkspaceController(
    initialMicroGoal: String = "",
    private val persistMicroGoal: (String) -> Unit = {}
) {
    private val _state = MutableStateFlow(
        WorkspaceState(microGoal = WorkspaceLayoutPolicy.sanitizeMicroGoal(initialMicroGoal))
    )
    val state: StateFlow<WorkspaceState> = _state.asStateFlow()

    fun setDestination(destination: LockedInDestination) {
        _state.update { it.copy(activeDestination = destination, soundscapeMiniPillExpanded = false) }
    }

    fun setStudySubTab(subTab: String) {
        _state.update { it.copy(activeStudySubTab = subTab) }
    }

    fun setSplitTab(tab: SplitTab) {
        _state.update { it.copy(activeSplitTab = tab) }
    }

    fun setMicroGoal(goal: String) {
        val clean = WorkspaceLayoutPolicy.sanitizeMicroGoal(goal)
        _state.update { it.copy(microGoal = clean) }
        persistMicroGoal(clean)
    }

    fun setPinnedFocusBarVisible(visible: Boolean) {
        _state.update { it.copy(showPinnedFocusBar = visible) }
    }

    fun setSoundscapeMiniPillExpanded(expanded: Boolean) {
        _state.update { it.copy(soundscapeMiniPillExpanded = expanded) }
    }

    fun toggleSoundscapeMiniPill() {
        _state.update { it.copy(soundscapeMiniPillExpanded = !it.soundscapeMiniPillExpanded) }
    }

    fun updateViewport(widthDp: Int, heightDp: Int, reducedMotion: Boolean) {
        _state.update {
            if (it.screenWidthDp == widthDp &&
                it.screenHeightDp == heightDp &&
                it.reducedMotion == reducedMotion
            ) {
                it
            } else {
                it.copy(
                    screenWidthDp = widthDp,
                    screenHeightDp = heightDp,
                    reducedMotion = reducedMotion
                )
            }
        }
    }

    fun setTextInputFocused(focused: Boolean) {
        _state.update {
            if (it.isTextInputFocused == focused) it else it.copy(isTextInputFocused = focused)
        }
    }

    fun requestVideoPlayPauseToggle() {
        _state.update { it.copy(videoPlayPauseToggleToken = it.videoPlayPauseToggleToken + 1) }
    }

    fun requestOpenTimestampNote() {
        _state.update {
            it.copy(
                activeSplitTab = SplitTab.NOTES,
                openTimestampNoteToken = it.openTimestampNoteToken + 1
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "lockedin_native_prefs"
        private const val KEY_MICRO_GOAL = "workspace_micro_goal"

        fun createForContext(context: Context): WorkspaceController {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_MICRO_GOAL, "") ?: ""
            return WorkspaceController(
                initialMicroGoal = saved,
                persistMicroGoal = { goal ->
                    prefs.edit { putString(KEY_MICRO_GOAL, goal) }
                }
            )
        }
    }
}
