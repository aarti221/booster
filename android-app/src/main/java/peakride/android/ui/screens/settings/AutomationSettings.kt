package peakride.android.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.automation.AndroidAutomationCoordinator
import peakride.android.settings.rememberSetting
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens

@Composable
fun AutomationSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    remember(context) { AndroidAutomationCoordinator.ensureLoaded(context) }
    var masterEnabled by rememberSetting("automation.enabled", true)
    val rules by AndroidAutomationCoordinator.rules.collectAsState()
    val history by AndroidAutomationCoordinator.history.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        GlassPreferenceNotice(
            text = "Allow-listed rule engine only. Rules use safe built-in triggers and actions and never execute shell commands from imported data."
        )
        GlassSettingToggle(
            title = "Automation Engine",
            description = "Enable rule-based game session automation",
            checked = masterEnabled,
            onCheckedChange = { masterEnabled = it }
        )
        Spacer(Modifier.height(10.dp))
        GlassSection(title = "Rules", subtitle = "${rules.count { it.enabled }} of ${rules.size} active") {
            rules.forEach { rule ->
                GlassSettingToggle(
                    title = "${rule.trigger.name.replace('_', ' ')} → ${rule.action.name.replace('_', ' ')}",
                    description = "Rule ID: ${rule.id}",
                    checked = rule.enabled,
                    onCheckedChange = { enabled ->
                        AndroidAutomationCoordinator.setRuleEnabled(context, rule.id, enabled)
                    }
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassSection(title = "Recent Triggers", subtitle = "Latest automation events") {
            if (history.isEmpty()) {
                Text("No automation events triggered yet.", color = PeakTokens.Color.TextSecondary, fontSize = 12.sp)
            } else {
                history.take(10).forEach { entry ->
                    PeakGlassSurface(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.08f, cornerRadius = 14f),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Column {
                            Text("${entry.trigger.name} → ${entry.action.name}", color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(entry.detail, color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
