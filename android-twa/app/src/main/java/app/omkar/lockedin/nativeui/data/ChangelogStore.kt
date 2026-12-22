package app.omkar.lockedin.nativeui.data

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.net.toUri
import app.omkar.lockedin.BuildConfig
import app.omkar.lockedin.nativeui.ui.theme.GlassAlertDialog
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import org.json.JSONArray

/**
 * Post-update "What's new" changelog store & sheet (Group D2).
 * Never shows on fresh install or downgrade — only after a real versionCode bump.
 */
data class ChangelogEntry(
    val versionCode: Int,
    val versionName: String,
    val date: String = "",
    val highlights: List<String> = emptyList()
)

object ChangelogStore {

    const val PREFS_NAME = "lockedin_changelog_prefs"
    const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
    const val RELEASES_URL = "https://github.com/Omkar5144S/locked-in-study/releases"

    /**
     * Pure decision rule:
     * - fresh install (`lastSeen <= 0`) -> false (persist current silently)
     * - downgrade (`current < lastSeen`) -> false
     * - real upgrade (`current > lastSeen`) -> true
     */
    fun shouldShowChangelog(lastSeenVersionCode: Int, currentVersionCode: Int): Boolean {
        if (lastSeenVersionCode <= 0) return false
        return currentVersionCode > lastSeenVersionCode
    }

    fun checkAndMarkIfFreshInstall(context: Context, currentVersionCode: Int = BuildConfig.VERSION_CODE): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastSeen = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, -1)
        if (lastSeen <= 0) {
            prefs.edit { putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersionCode) }
            return false
        }
        return shouldShowChangelog(lastSeen, currentVersionCode)
    }

    fun markSeen(context: Context, currentVersionCode: Int = BuildConfig.VERSION_CODE) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit { putInt(KEY_LAST_SEEN_VERSION_CODE, currentVersionCode) }
    }

    fun loadForVersion(
        context: Context,
        versionCode: Int = BuildConfig.VERSION_CODE,
        versionName: String = BuildConfig.VERSION_NAME
    ): ChangelogEntry {
        val parsed = runCatching {
            val raw = context.assets.open("changelogs.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val highlightsArr = o.optJSONArray("highlights")
                val bullets = if (highlightsArr != null) {
                    (0 until highlightsArr.length()).mapNotNull { j ->
                        highlightsArr.optString(j).takeIf { it.isNotBlank() }
                    }
                } else emptyList()
                ChangelogEntry(
                    versionCode = o.optInt("versionCode", 0),
                    versionName = o.optString("versionName", ""),
                    date = o.optString("date", ""),
                    highlights = bullets
                )
            }
        }.getOrDefault(emptyList())

        return parsed.firstOrNull { it.versionCode == versionCode }
            ?: parsed.firstOrNull { it.versionName == versionName }
            ?: ChangelogEntry(
                versionCode = versionCode,
                versionName = versionName,
                highlights = listOf("Updated to v$versionName — see GitHub for details")
            )
    }
}

@Composable
fun ChangelogDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLockedInPalette.current
    val entry = remember(context) { ChangelogStore.loadForVersion(context) }
    GlassAlertDialog(
        onDismissRequest = {
            ChangelogStore.markSeen(context)
            onDismiss()
        },
        containerColor = palette.surface1,
        title = {
            Text(
                text = "What's new in v${entry.versionName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entry.highlights.forEach { bullet ->
                    Text(
                        text = "• $bullet",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, ChangelogStore.RELEASES_URL.toUri()).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("See all releases")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ChangelogStore.markSeen(context)
                onDismiss()
            }) {
                Text("Got it")
            }
        }
    )
}
