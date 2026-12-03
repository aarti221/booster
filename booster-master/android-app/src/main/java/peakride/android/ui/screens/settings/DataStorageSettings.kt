package peakride.android.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.session.SessionStore
import peakride.android.settings.SettingsStore
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassButtonState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.MetricTile
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import java.io.File
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Data & storage. Every action here touches a real store and reports what it actually did.
 * Destructive actions arm first, then require a second tap, and disarm themselves after a moment.
 */
@Composable
fun DataStorageSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var sessionCount by remember { mutableIntStateOf(SessionStore.count(context)) }
    var cacheBytes by remember { mutableStateOf(directorySize(context.cacheDir)) }
    var settingCount by remember { mutableIntStateOf(SettingsStore.all(context).size) }
    var message by remember { mutableStateOf<String?>(null) }

    var armed by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(armed) {
        if (armed != null) {
            delay(4000)
            armed = null
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        Row {
            MetricTile(
                label = "SESSIONS",
                value = sessionCount.toString(),
                status = if (sessionCount == 0) "None stored" else "Stored",
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(9.dp))
            MetricTile(
                label = "CACHE",
                value = formatBytes(cacheBytes),
                status = "App cache",
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.size(9.dp))
            MetricTile(
                label = "SETTINGS",
                value = settingCount.toString(),
                status = "Keys",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        GlassSection(title = "Cache", subtitle = "Temporary files only — never your reports or settings") {
            StorageRow(
                title = "Clear app cache",
                description = if (cacheBytes == 0L) {
                    "The cache is already empty."
                } else {
                    "${formatBytes(cacheBytes)} of temporary files can be removed safely."
                },
                actionLabel = if (armed == "cache") "TAP TO CONFIRM" else "CLEAR CACHE",
                armedNow = armed == "cache",
                icon = Icons.Filled.Refresh,
                enabled = cacheBytes > 0L,
                onClick = {
                    if (armed == "cache") {
                        val freed = clearDirectory(context.cacheDir)
                        cacheBytes = directorySize(context.cacheDir)
                        armed = null
                        message = "Cleared ${formatBytes(freed)} of cache."
                    } else {
                        armed = "cache"
                        message = null
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Session history", subtitle = "Measured reports produced by detected games") {
            StorageRow(
                title = "Delete session history",
                description = if (sessionCount == 0) {
                    "There are no stored reports to delete."
                } else {
                    "$sessionCount report${if (sessionCount == 1) "" else "s"} will be removed. This cannot be undone."
                },
                actionLabel = if (armed == "sessions") "TAP TO CONFIRM" else "DELETE HISTORY",
                armedNow = armed == "sessions",
                icon = Icons.Filled.Delete,
                enabled = sessionCount > 0,
                onClick = {
                    if (armed == "sessions") {
                        val cleared = SessionStore.clear(context)
                        sessionCount = SessionStore.count(context)
                        armed = null
                        message = if (cleared) "Session history deleted." else "History could not be cleared."
                    } else {
                        armed = "sessions"
                        message = null
                    }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(depth = GlassDepth.FLAT, glow = 0.06f, cornerRadius = 14f),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(13.dp)
            ) {
                Text(
                    text = "Game profiles are not stored on disk — they are derived from live detection " +
                        "each time, so there is nothing to reset.",
                    color = PeakTokens.Color.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Reset", subtitle = "Returns appearance and preferences to defaults") {
            StorageRow(
                title = "Reset all settings",
                description = "Clears $settingCount stored preference${if (settingCount == 1) "" else "s"}, " +
                    "including glass appearance. Session history is kept.",
                actionLabel = if (armed == "settings") "TAP TO CONFIRM" else "RESET SETTINGS",
                armedNow = armed == "settings",
                icon = Icons.Filled.Storage,
                enabled = settingCount > 0,
                onClick = {
                    if (armed == "settings") {
                        val removed = SettingsStore.clearAll(context)
                        settingCount = SettingsStore.all(context).size
                        armed = null
                        message = "Reset $removed preference${if (removed == 1) "" else "s"}. " +
                            "Reopen the app to apply appearance defaults."
                    } else {
                        armed = "settings"
                        message = null
                    }
                }
            )
        }

        message?.let { text ->
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = text,
                color = PeakTokens.Color.Success,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Nothing on this screen deletes measured data silently: each action names exactly " +
                "what it removes, and asks twice.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun StorageRow(
    title: String,
    description: String,
    actionLabel: String,
    armedNow: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(
            depth = GlassDepth.RAISED,
            glow = if (armedNow) 0.30f else 0.12f,
            cornerRadius = 16f
        ),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(15.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (armedNow) PeakTokens.Color.Warning else PeakTokens.Color.AccentPrimary,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.size(9.dp))
                Text(
                    text = title,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = description,
                color = PeakTokens.Color.TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(11.dp))
            GlassButton(
                text = actionLabel,
                onClick = onClick,
                primary = false,
                state = when {
                    !enabled -> GlassButtonState.DISABLED
                    armedNow -> GlassButtonState.ERROR
                    else -> GlassButtonState.IDLE
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun directorySize(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}

private fun clearDirectory(dir: File?): Long {
    if (dir == null || !dir.exists()) return 0L
    var freed = 0L
    dir.listFiles()?.forEach { child ->
        val before = directorySize(child)
        val deleted = runCatching { child.deleteRecursively() }.getOrDefault(false)
        if (deleted) freed += before
    }
    return freed
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "0 KB"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.ROOT, "%.0f KB", bytes / 1024.0)
    else -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
}
