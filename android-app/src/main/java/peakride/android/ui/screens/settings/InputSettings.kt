package peakride.android.ui.screens.settings

import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.input.InputCoordinator
import peakride.android.ui.glass.EmptyState
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens

private data class InputPeripheral(
    val id: Int,
    val name: String,
    val kinds: List<String>,
    val gameController: Boolean,
    val axes: List<String>
)

/**
 * Input devices. AETHER reads real physical HID devices and their axis ranges. Shared mapping math
 * exists in core, but this screen does not claim cross-app touch injection is available.
 */
@Composable
fun InputSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val devices = remember(context) { readInputDevices(context) }
    val controllers = devices.filter { it.gameController }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp)
    ) {
        if (devices.isEmpty()) {
            EmptyState(
                title = "NO INPUT DEVICES",
                message = "Android reported no input devices. That usually means the input service " +
                    "is unavailable in this environment."
            )
            return@Column
        }

        GlassSection(
            title = "Connected",
            subtitle = if (controllers.isEmpty()) {
                "No game controller attached"
            } else {
                "${controllers.size} controller${if (controllers.size == 1) "" else "s"} attached"
            }
        ) {
            devices.forEachIndexed { index, device ->
                PeripheralCard(device)
                if (index != devices.lastIndex) Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        val backends = remember(context) { InputCoordinator.inspectAllBackends(context) }
        val activeBackend by InputCoordinator.activeBackendId.collectAsState()
        val backendCap by InputCoordinator.backendCapability.collectAsState()
        var backendTick by remember { mutableStateOf(0) }

        GlassSection(title = "Input Backends", subtitle = "Active: $activeBackend (${backendCap.state.name})") {
            backends.forEach { (id, cap) ->
                PeakGlassSurface(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    spec = GlassSpec(depth = GlassDepth.RAISED, glow = if (id == activeBackend) 0.25f else 0.08f, cornerRadius = 14f),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${id.uppercase()} · ${cap.state.name}", color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(cap.detail, color = PeakTokens.Color.TextSecondary, fontSize = 10.sp, lineHeight = 14.sp)
                        }
                        OutlinedButton(onClick = {
                            InputCoordinator.ensureInitialized(context, id)
                            backendTick++
                        }) {
                            Text(if (id == activeBackend) "ACTIVE" else "SELECT", fontSize = 10.sp)
                        }
                    }
                }
            }
            Button(onClick = { InputCoordinator.emergencyReleaseAll() }, modifier = Modifier.fillMaxWidth()) {
                Text("EMERGENCY RELEASE ALL INPUTS", fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GlassSection(title = "Backend Limitations", subtitle = "Stated plainly instead of faked") {
            PeakGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 16f),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(15.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Build,
                            contentDescription = null,
                            tint = PeakTokens.Color.Warning,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.size(9.dp))
                        Text(
                            text = "Cross-app touch mapping is not available",
                            color = PeakTokens.Color.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "AETHER now includes shared binding, modifier, dead-zone and editor-state logic, " +
                            "but it is not yet connected to a verified cross-app injection backend. " +
                            "Physical input detection does not grant touch injection. Accessibility gestures " +
                            "are limited and are not a gaming-grade multi-touch API.",
                        color = PeakTokens.Color.TextSecondary,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "This list is refreshed each time the screen opens.",
            color = PeakTokens.Color.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun PeripheralCard(device: InputPeripheral) {
    val accent = if (device.gameController) PeakTokens.Color.Success else PeakTokens.Color.TextSecondary
    PeakGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        spec = GlassSpec(depth = GlassDepth.RAISED, glow = 0.10f, cornerRadius = 15f),
        shape = RoundedCornerShape(15.dp),
        contentPadding = PaddingValues(13.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Gamepad,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.size(9.dp))
                Text(
                    text = device.name,
                    color = PeakTokens.Color.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(accent, CircleShape)
                )
                Spacer(modifier = Modifier.size(5.dp))
                Text(
                    text = if (device.gameController) "CONTROLLER" else "INPUT",
                    color = accent,
                    fontSize = 8.sp,
                    letterSpacing = 0.8.sp
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = device.kinds.joinToString(" · ") + "  ·  id ${device.id}",
                color = PeakTokens.Color.TextMuted,
                fontSize = 9.sp,
                lineHeight = 14.sp
            )
            if (device.axes.isNotEmpty()) {
                Text("AXES  ${device.axes.joinToString(" · ")}", color = PeakTokens.Color.TextSecondary, fontSize = 8.sp, lineHeight = 12.sp)
            }
        }
    }
}

private fun readInputDevices(context: Context): List<InputPeripheral> {
    val manager = context.getSystemService(InputManager::class.java) ?: return emptyList()
    val devices = mutableListOf<InputPeripheral>()
    for (id in manager.inputDeviceIds) {
        val device = runCatching { InputDevice.getDevice(id) }.getOrNull() ?: continue
        if (device.id == 0 || device.isVirtual) continue
        val sources = device.sources
        val kinds = buildList {
            if (sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) add("Gamepad")
            if (sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) add("Joystick")
            if (sources and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD) add("Keyboard")
            if (sources and InputDevice.SOURCE_MOUSE == InputDevice.SOURCE_MOUSE) add("Mouse")
            if (sources and InputDevice.SOURCE_TOUCHSCREEN == InputDevice.SOURCE_TOUCHSCREEN) add("Touch")
            if (sources and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD) add("D-pad")
        }
        devices.add(
            InputPeripheral(
                id = device.id,
                name = device.name ?: "Unnamed device",
                kinds = if (kinds.isEmpty()) listOf("Unknown source") else kinds,
                gameController = sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
                    sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK,
                axes = device.motionRanges.map { range ->
                    "${android.view.MotionEvent.axisToString(range.axis)} ${String.format(java.util.Locale.ROOT, "%.1f..%.1f", range.min, range.max)}"
                }
            )
        )
    }
    return devices
}
