package peakride.android.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.session.SessionStore
import peakride.android.ui.glass.GlassIconButton
import peakride.android.ui.tokens.PeakTokens
import peakride.core.report.SessionReport

/**
 * Session history with an inline detail view. Reports come from [SessionStore]; an empty store
 * produces the honest empty state rather than a placeholder row.
 */
@Composable
fun ReportsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reports = remember(context) { SessionStore.load(context) }
    var selected by remember { mutableStateOf<SessionReport?>(null) }
    val current = selected

    if (current != null) {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                GlassIconButton(
                    icon = Icons.Filled.ArrowBack,
                    contentDescription = "Back to session list",
                    onClick = { selected = null }
                )
                Spacer(modifier = Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = (current.gameName ?: "SESSION").uppercase(),
                        color = PeakTokens.Color.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "Measured session report",
                        color = PeakTokens.Color.TextMuted,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp
                    )
                }
            }
            Box(modifier = Modifier.weight(1f)) {
                FullSessionReport(report = current)
            }
        }
    } else {
        SessionReportsScreen(modifier = modifier, reports = reports, onOpen = { selected = it })
    }
}
