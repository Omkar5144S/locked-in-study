package app.omkar.lockedin.nativeui.ui.theme

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single icon abstraction (v3.3.0.8 G8).
 * Maps semantic [IconKey]s to Material Symbols/Rounded vectors by default so
 * v3.3.0.8.1 can swap in 2.5D assets in this one file.
 */
enum class IconKey {
    HOME,
    FOCUS_TIMER,
    STUDY,
    NOTES,
    ROOMS,
    INSIGHTS,
    SENSEI,
    PROFILE,
    SETTINGS,
    SEARCH,
    NOTIFICATIONS,
    CALENDAR,
    PLAY,
    REFRESH,
    SHARE,
    CHECK,
    CLOSE,
    STREAK,
    QUIZ,
    FORMULA_BOOK,
    BODY,
    GUILDS,
    FRIENDS,
    ADD,
    HEADPHONES,
    PALETTE,
    EXPAND_LESS,
    EXPAND_MORE,
    LOGOUT,
    COPY
}

fun IconKey.toImageVector(): ImageVector = when (this) {
    IconKey.HOME -> Icons.Rounded.Home
    IconKey.FOCUS_TIMER -> Icons.Rounded.Timer
    IconKey.STUDY -> Icons.Rounded.MenuBook
    IconKey.NOTES -> Icons.Rounded.EditNote
    IconKey.ROOMS -> Icons.Rounded.Groups
    IconKey.INSIGHTS -> Icons.Rounded.BarChart
    IconKey.SENSEI -> Icons.Rounded.AutoAwesome
    IconKey.PROFILE -> Icons.Rounded.Person
    IconKey.SETTINGS -> Icons.Rounded.Settings
    IconKey.SEARCH -> Icons.Rounded.Search
    IconKey.NOTIFICATIONS -> Icons.Rounded.Notifications
    IconKey.CALENDAR -> Icons.Rounded.CalendarMonth
    IconKey.PLAY -> Icons.Rounded.PlayArrow
    IconKey.REFRESH -> Icons.Rounded.Refresh
    IconKey.SHARE -> Icons.Rounded.Share
    IconKey.CHECK -> Icons.Rounded.CheckCircle
    IconKey.CLOSE -> Icons.Rounded.Close
    IconKey.STREAK -> Icons.Rounded.LocalFireDepartment
    IconKey.QUIZ -> Icons.Rounded.Quiz
    IconKey.FORMULA_BOOK -> Icons.Rounded.Book
    IconKey.BODY -> Icons.Rounded.Favorite
    IconKey.GUILDS -> Icons.Rounded.Groups
    IconKey.FRIENDS -> Icons.Rounded.Person
    IconKey.ADD -> Icons.Rounded.Add
    IconKey.HEADPHONES -> Icons.Rounded.Headphones
    IconKey.PALETTE -> Icons.Rounded.Palette
    IconKey.EXPAND_LESS -> Icons.Rounded.ExpandLess
    IconKey.EXPAND_MORE -> Icons.Rounded.ExpandMore
    IconKey.LOGOUT -> Icons.AutoMirrored.Rounded.ExitToApp
    IconKey.COPY -> Icons.Rounded.ContentCopy
}

@Composable
fun LockedInIcon(
    icon: IconKey,
    contentDescription: String? = null,
    size: Dp = 24.dp,
    tint: Color = LocalContentColor.current,
    modifier: Modifier = Modifier
) {
    Icon(
        imageVector = icon.toImageVector(),
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}
