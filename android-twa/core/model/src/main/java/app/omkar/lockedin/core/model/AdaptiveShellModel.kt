package app.omkar.lockedin.core.model

enum class FoldablePosture {
    FLAT,
    HALF_OPENED_BOOK,
    HALF_OPENED_TABLETOP
}

enum class AdaptiveShellTier {
    COMPACT,
    MEDIUM,
    EXPANDED,
    FOLDABLE_DUAL
}

data class AdaptiveShellLayout(
    val tier: AdaptiveShellTier,
    val posture: FoldablePosture,
    val useNavigationRail: Boolean,
    val useDualPane: Boolean,
    val copilotAsSidePanel: Boolean,
    val horizontalPaddingDp: Int,
    val maxContentWidthDp: Int
)

enum class CopilotShortcutAction {
    TOGGLE_COPILOT_OVERLAY,
    DISMISS_COPILOT_OVERLAY
}

object AdaptiveShellResolver {
    fun resolve(
        widthDp: Int,
        heightDp: Int,
        posture: FoldablePosture = FoldablePosture.FLAT
    ): AdaptiveShellLayout {
        if (posture == FoldablePosture.HALF_OPENED_BOOK && widthDp >= 540) {
            return AdaptiveShellLayout(
                tier = AdaptiveShellTier.FOLDABLE_DUAL,
                posture = posture,
                useNavigationRail = true,
                useDualPane = true,
                copilotAsSidePanel = true,
                horizontalPaddingDp = 20,
                maxContentWidthDp = 960
            )
        }
        return when {
            widthDp > 840 -> AdaptiveShellLayout(
                tier = AdaptiveShellTier.EXPANDED,
                posture = posture,
                useNavigationRail = true,
                useDualPane = heightDp >= 360,
                copilotAsSidePanel = true,
                horizontalPaddingDp = 28,
                maxContentWidthDp = 1040
            )
            widthDp >= 600 -> AdaptiveShellLayout(
                tier = AdaptiveShellTier.MEDIUM,
                posture = posture,
                useNavigationRail = true,
                useDualPane = widthDp >= 720 && heightDp >= 360,
                copilotAsSidePanel = widthDp >= 720,
                horizontalPaddingDp = 20,
                maxContentWidthDp = 780
            )
            else -> AdaptiveShellLayout(
                tier = AdaptiveShellTier.COMPACT,
                posture = posture,
                useNavigationRail = false,
                useDualPane = false,
                copilotAsSidePanel = false,
                horizontalPaddingDp = 16,
                maxContentWidthDp = 600
            )
        }
    }

    fun resolveCopilotShortcut(
        isCtrlPressed: Boolean,
        isShiftPressed: Boolean,
        isAltPressed: Boolean,
        isSlashOrQuestionKey: Boolean,
        isKeyA: Boolean,
        isEscape: Boolean,
        isCopilotOpen: Boolean,
        isTextFieldFocused: Boolean
    ): CopilotShortcutAction? {
        if (isEscape && isCopilotOpen) {
            return CopilotShortcutAction.DISMISS_COPILOT_OVERLAY
        }
        if (isTextFieldFocused) return null
        return when {
            isCtrlPressed && !isAltPressed && isSlashOrQuestionKey ->
                CopilotShortcutAction.TOGGLE_COPILOT_OVERLAY
            isCtrlPressed && isShiftPressed && !isAltPressed && isKeyA ->
                CopilotShortcutAction.TOGGLE_COPILOT_OVERLAY
            else -> null
        }
    }
}
