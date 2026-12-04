package app.omkar.lockedin.nativeui.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector

enum class LockedInDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Focus("focus", "Focus", Icons.Rounded.Timer),
    Usage("usage", "Usage", Icons.Rounded.BarChart),
    Rooms("rooms", "Rooms", Icons.Rounded.Groups),
    Calendar("calendar", "Calendar", Icons.Rounded.CalendarMonth)
}
