package peakride.android.ui.screens.settings

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting
import peakride.android.ui.glass.GlassButton

@Composable
fun CallModeSettings(modifier: Modifier = Modifier) {
    var callMode by rememberSetting("callmode.callMode", false)
    val context = LocalContext.current
    Column(modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
        GlassPreferenceNotice(
            text = "Gaming Call Mode is opt-in. PeakRide can request Android's default-dialer role; it never silently answers calls or changes Telecom policy."
        )
        SettingRow("Gaming Call Mode", "OFF by default; never silently answers", callMode) { callMode = it }
        if (Build.VERSION.SDK_INT >= 29) {
            GlassButton(text = "REQUEST DEFAULT DIALER ROLE", onClick = {
                val roleManager = context.getSystemService(Context.ROLE_SERVICE) as RoleManager
                if (roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                    context.startActivity(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER))
                }
            }, modifier = Modifier.fillMaxWidth())
        }
        Spacer(modifier = Modifier.height(PeakTokens.Spacing.Lg))
        Text("Modes: Normal · Ask Before Answering · Auto Answer · Speaker · Bluetooth/Headset · Selected Contacts.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
        Text("Respects Android Telecom/default-dialer limitations. Phone permissions only when enabled.", style = MaterialTheme.typography.bodySmall.copy(color = Color.TextSecondary))
    }
}

@Composable
private fun SettingRow(title: String, desc: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    GlassSettingToggle(
        title = title,
        description = desc,
        checked = checked,
        onCheckedChange = onChecked
    )
}
