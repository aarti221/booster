package peakride.android.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.design.PeakBackground
import peakride.android.ui.glass.GlassSegmented
import peakride.android.ui.nav.ZoneHeader

/**
 * Insights zone. Two honest sub-views over the same engines: measured session reports and live
 * device diagnostics. Switching tabs changes nothing about the data sources.
 */
@Composable
fun InsightsScreen(modifier: Modifier = Modifier) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Box(modifier = modifier.fillMaxSize()) {
        PeakBackground()
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp)
            ) {
                ZoneHeader(
                    title = "Insights",
                    subtitle = "Measured sessions and live diagnostics"
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassSegmented(
                    options = listOf("REPORTS", "DIAGNOSTICS"),
                    selectedIndex = tab,
                    onSelect = { tab = it }
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            Box(modifier = Modifier.weight(1f).padding(bottom = 104.dp)) {
                if (tab == 0) {
                    ReportsScreen(modifier = Modifier.fillMaxSize())
                } else {
                    PerformanceScreen(modifier = Modifier.fillMaxSize())
                }
            }
        }
    }
}
