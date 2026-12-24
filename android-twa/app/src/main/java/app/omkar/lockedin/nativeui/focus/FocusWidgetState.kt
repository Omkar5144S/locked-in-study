package app.omkar.lockedin.nativeui.focus

/**
 * Pure state resolver for the 4x2 LOCKED-IN Focus home-screen widget.
 */
data class FocusWidgetUiState(
    val title: String,
    val subtitle: String,
    val primaryCta: String,
    val deepLink: String
)

object FocusWidgetStateResolver {
    const val DEEP_LINK_TODAY = "lockedin://today"
    const val DEEP_LINK_ACTIVE_SESSION = "lockedin://focus?action=resume"
    const val DEEP_LINK_QUICK_CAPTURE = "lockedin://capture"

    fun resolve(
        isSessionActive: Boolean,
        remainingMinutes: Int,
        streakDays: Int,
        studyMinutesToday: Int
    ): FocusWidgetUiState {
        return when {
            isSessionActive && remainingMinutes > 0 -> FocusWidgetUiState(
                title = "Session ${remainingMinutes}m left",
                subtitle = if (streakDays > 0) "Streak ${streakDays}d active" else "Tap to resume focus",
                primaryCta = "Resume",
                deepLink = DEEP_LINK_ACTIVE_SESSION
            )
            streakDays > 0 || studyMinutesToday > 0 -> {
                val studyLabel = if (studyMinutesToday >= 60) {
                    val h = studyMinutesToday / 60
                    val m = studyMinutesToday % 60
                    if (m == 0) "${h}h" else "${h}h ${m}m"
                } else {
                    "${studyMinutesToday}m"
                }
                FocusWidgetUiState(
                    title = "Streak ${streakDays}d • Study $studyLabel",
                    subtitle = "Ready to focus",
                    primaryCta = "Start focus",
                    deepLink = DEEP_LINK_TODAY
                )
            }
            else -> FocusWidgetUiState(
                title = "Ready to focus",
                subtitle = "Start your first session today",
                primaryCta = "Start focus",
                deepLink = DEEP_LINK_TODAY
            )
        }
    }
}
