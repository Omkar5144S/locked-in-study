package app.omkar.lockedin.nativeui.ui.audio

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.omkar.lockedin.nativeui.ui.theme.Dimens
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette

/**
 * Zero-SDK, zero-auth music deep-links for focus/lo-fi playlists (Group B3).
 * Uses ACTION_VIEW search URIs; falls back to a toast + Play Store link when not installed.
 */
enum class MusicProvider(
    val displayName: String,
    val packageName: String,
    val searchUri: String,
    val playStoreUri: String
) {
    SPOTIFY(
        displayName = "Spotify",
        packageName = "com.spotify.music",
        searchUri = "spotify:search:lofi%20focus%20study",
        playStoreUri = "https://play.google.com/store/apps/details?id=com.spotify.music"
    ),
    YOUTUBE_MUSIC(
        displayName = "YouTube Music",
        packageName = "com.google.android.apps.youtube.music",
        searchUri = "https://music.youtube.com/search?q=lofi+study+focus",
        playStoreUri = "https://play.google.com/store/apps/details?id=com.google.android.apps.youtube.music"
    ),
    YOUTUBE(
        displayName = "YouTube",
        packageName = "com.google.android.youtube",
        searchUri = "https://www.youtube.com/results?search_query=lofi+study+focus+music",
        playStoreUri = "https://play.google.com/store/apps/details?id=com.google.android.youtube"
    )
}

object MusicShortcuts {

    fun isInstalled(context: Context, provider: MusicProvider): Boolean {
        return try {
            context.packageManager.getPackageInfo(provider.packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun openFocusSearch(context: Context, provider: MusicProvider) {
        if (isInstalled(context, provider)) {
            val intent = Intent(Intent.ACTION_VIEW, provider.searchUri.toUri()).apply {
                setPackage(provider.packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val launched = runCatching { context.startActivity(intent) }.isSuccess
            if (!launched) {
                openApp(context, provider)
            }
        } else {
            Toast.makeText(
                context,
                "${provider.displayName} not installed — opening Play Store",
                Toast.LENGTH_SHORT
            ).show()
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, provider.playStoreUri.toUri()).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }

    fun openApp(context: Context, provider: MusicProvider) {
        val launch = context.packageManager.getLaunchIntentForPackage(provider.packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(launch) }
        } else {
            openFocusSearch(context, provider)
        }
    }
}

@Composable
fun MusicShortcutsDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface1,
        title = {
            Text(
                text = "Focus Music",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Launch a lo-fi / focus search in your preferred app. No sign-in or keys required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
                Spacer(Modifier.height(4.dp))
                MusicProvider.entries.forEach { provider ->
                    val installed = MusicShortcuts.isInstalled(context, provider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(Dimens.radiusSm))
                            .background(palette.surface2)
                            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
                            .clickable {
                                MusicShortcuts.openFocusSearch(context, provider)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = provider.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (installed) "Installed · Open lo-fi search" else "Not installed · Play Store link",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (installed) palette.primaryBright else palette.textSecondary
                            )
                        }
                        if (installed) {
                            TextButton(onClick = {
                                MusicShortcuts.openApp(context, provider)
                                onDismiss()
                            }) {
                                Text("Open app", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
