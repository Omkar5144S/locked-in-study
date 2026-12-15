package app.omkar.lockedin.nativeui.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.graphics.vector.ImageVector
import app.omkar.lockedin.R

enum class LockedInDestination(
    val route: String,
    val label: String,
    @StringRes val labelRes: Int,
    val icon: ImageVector
) {
    Focus("focus", "Focus", R.string.nav_focus, Icons.Rounded.Timer),
    Rooms("rooms", "Rooms", R.string.nav_rooms, Icons.Rounded.Groups),
    Notes("notes", "Notes", R.string.nav_notes, Icons.Rounded.MenuBook),
    Study("study", "Study", R.string.nav_study, Icons.Rounded.School),
    Usage("usage", "Usage", R.string.nav_usage, Icons.Rounded.BarChart),
    Analytics("analytics", "Analytics", R.string.nav_analytics, Icons.Rounded.QueryStats),
    Calendar("calendar", "Calendar", R.string.nav_calendar, Icons.Rounded.CalendarMonth)
}
