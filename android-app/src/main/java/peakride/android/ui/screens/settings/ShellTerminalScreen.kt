package peakride.android.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import peakride.android.settings.rememberSetting
import peakride.android.shizuku.ShizukuManager
import peakride.android.ui.glass.GlassButton
import peakride.android.ui.glass.GlassSection
import peakride.android.ui.tokens.PeakTokens

private val QUICK_COMMANDS = listOf(
    "id",
    "getprop ro.build.version.release",
    "head -1 /proc/stat",
    "cat /sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
    "cat /sys/class/kgsl/kgsl-3d0/gpubusy",
    "dumpsys SurfaceFlinger --list",
    "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp'",
    "dumpsys activity activities | grep topResumedActivity"
)

/**
 * Developer terminal running inside the Shizuku shell service (UID 2000, or root if Shizuku runs
 * as root). Disarmed by default: the user must switch it on, and every command is shown in the log.
 */
@Composable
fun ShellTerminalScreen(modifier: Modifier = Modifier) {
    var armed by rememberSetting("terminal.armed", false)
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(ShizukuManager.statusLine()) }
    var identity by remember { mutableStateOf<String?>(null) }
    var lastError by remember { mutableStateOf<String?>(null) }
    val log = remember { mutableStateListOf("PeakRide shell. Commands run in the Shizuku service, not in the app.") }
    val listState: LazyListState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // Keep the status line honest: re-check the real service state every second.
    LaunchedEffect(Unit) {
        while (true) {
            val (s, id, err) = withContext(Dispatchers.IO) {
                Triple(ShizukuManager.statusLine(), ShizukuManager.serviceInfo(), ShizukuManager.lastError)
            }
            status = s
            identity = id
            lastError = err
            delay(1000)
        }
    }
    LaunchedEffect(log.size) {
        if (log.isNotEmpty()) listState.animateScrollToItem(log.lastIndex)
    }

    fun run(command: String) {
        val cmd = command.trim()
        if (cmd.isEmpty() || busy || !armed) return
        busy = true
        log += "$ $cmd"
        input = ""
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                if (!ShizukuManager.isAvailable) ShizukuManager.verifyService()
                ShizukuManager.runTerminal(cmd)
            }
            if (result == null) {
                log += "[not connected] ${ShizukuManager.statusLine()}"
                ShizukuManager.lastError?.let { log += "[reason] $it" }
            } else {
                if (result.stdout.isNotBlank()) log += result.stdout.trimEnd().lines()
                if (result.stderr.isNotBlank()) log += result.stderr.trimEnd().lines().map { "! $it" }
                log += "[exit ${result.exitCode}]"
            }
            busy = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(bottom = 12.dp)
    ) {
        GlassSection(title = "Shell service", subtitle = "Shizuku user service") {
            GlassSettingToggle(
                title = "Enable terminal",
                description = "Runs free-form commands with Shizuku's shell identity. Only turn on if you understand each command you type.",
                checked = armed,
                onCheckedChange = { armed = it }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = status,
                color = if (ShizukuManager.shellReady) PeakTokens.Color.Success else PeakTokens.Color.Warning,
                fontSize = 11.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
            )
            identity?.let { Text(it, color = PeakTokens.Color.TextSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
            if (!ShizukuManager.shellReady) {
                lastError?.let { Text(it, color = PeakTokens.Color.TextSecondary, fontSize = 10.sp) }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GlassButton(text = "REQUEST ACCESS", onClick = { ShizukuManager.requestPermission() }, primary = false, modifier = Modifier.weight(1f))
                    GlassButton(text = "RECONNECT", onClick = { scope.launch(Dispatchers.IO) { ShizukuManager.restartShell() } }, modifier = Modifier.weight(1f))
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_COMMANDS.forEach { cmd ->
                Text(
                    text = cmd.trim(),
                    color = PeakTokens.Color.AccentPrimary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PeakTokens.Color.SurfaceGraphite)
                        .clickable(enabled = armed) { input = cmd }
                        .padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PeakTokens.Color.SurfaceDeep)
                .padding(10.dp)
        ) {
            items(log) { line ->
                Text(
                    text = line,
                    color = when {
                        line.startsWith("$ ") -> PeakTokens.Color.AccentPrimary
                        line.startsWith("! ") || line.startsWith("[not connected]") || line.startsWith("[reason]") -> PeakTokens.Color.Warning
                        line.startsWith("[exit") -> PeakTokens.Color.TextMuted
                        else -> PeakTokens.Color.TextPrimary
                    },
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(PeakTokens.Color.SurfaceGraphite)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Text("$ ", color = PeakTokens.Color.AccentPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    enabled = armed && !busy,
                    singleLine = true,
                    textStyle = TextStyle(color = PeakTokens.Color.TextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(PeakTokens.Color.AccentPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { run(input) }),
                    modifier = Modifier.weight(1f)
                )
            }
            GlassButton(
                text = if (busy) "..." else "RUN",
                onClick = { run(input) },
                modifier = Modifier.width(96.dp)
            )
        }
        if (!armed) {
            Text("Terminal is disabled. Turn on \"Enable terminal\" above to run commands.", color = PeakTokens.Color.TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}
