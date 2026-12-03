package peakride.android.ui.screens.settings

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.settings.rememberSetting
import peakride.android.ui.glass.*
import peakride.android.ui.tokens.PeakTokens
import kotlin.math.sqrt

@Composable
fun GyroCenterSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var enabled by rememberSetting("gyro.enabled", false)
    var sensitivity by rememberSetting("gyro.sensitivity", 1f)
    var reverseX by rememberSetting("gyro.reverseX", false)
    var reverseY by rememberSetting("gyro.reverseY", false)
    var x by remember { mutableFloatStateOf(0f) }
    var y by remember { mutableFloatStateOf(0f) }
    var z by remember { mutableFloatStateOf(0f) }
    DisposableEffect(enabled) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) { x = e.values[0]; y = e.values[1]; z = e.values[2] }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { manager.unregisterListener(listener) }
    }
    val magnitude = sqrt(x*x + y*y + z*z)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        GlassSection(title = "Gyro Center", subtitle = "Real Android gyroscope stream") {
            GlassToggle(checked = enabled, onCheckedChange = { enabled = it }, title = "Gyroscope", description = "Enable live sensor reading")
            Spacer(Modifier.height(10.dp))
            Text("X ${"%.2f".format(x)}  ·  Y ${"%.2f".format(y)}  ·  Z ${"%.2f".format(z)}  ·  |ω| ${"%.2f".format(magnitude)} rad/s", color = PeakTokens.Color.TextPrimary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "Sensitivity", subtitle = "Stored per-device preferences") {
            GlassSlider(label = "Master sensitivity", value = sensitivity, onValueChange = { sensitivity = it })
            GlassToggle(checked = reverseX, onCheckedChange = { reverseX = it }, title = "Reverse X", description = "Reverse horizontal axis")
            GlassToggle(checked = reverseY, onCheckedChange = { reverseY = it }, title = "Reverse Y", description = "Reverse vertical axis")
        }
        Spacer(Modifier.height(14.dp))
        GlassSection(title = "Game injection", subtitle = "Capability boundary") {
            Text("PeakRide can read the sensor and tune its own controls, but Android does not provide a universal API for rewriting a game's private gyro stream. Injection requires game-specific support, accessibility/root or OEM APIs. PeakRide will not fake it.", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
        }
    }
}
