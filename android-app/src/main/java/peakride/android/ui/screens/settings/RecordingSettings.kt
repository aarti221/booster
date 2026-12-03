package peakride.android.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.recording.RecordingController
import peakride.android.recording.RecordingResolution
import peakride.android.ui.tokens.PeakTokens

@Composable
fun RecordingSettings(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val isRecording by RecordingController.isRecording.collectAsState()
    val elapsed by RecordingController.elapsedSeconds.collectAsState()
    val lastOutput by RecordingController.lastOutputPath.collectAsState()
    val lastError by RecordingController.lastError.collectAsState()

    var resolution by remember { mutableStateOf(RecordingController.selectedResolution(context)) }
    var fps by remember { mutableStateOf(RecordingController.selectedFps(context)) }
    var mic by remember { mutableStateOf(RecordingController.micEnabled(context)) }
    var internalAudio by remember { mutableStateOf(RecordingController.internalAudioEnabled(context)) }
    val micGranted = context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        GlassPreferenceNotice(
            text = "Uses Android MediaProjection. Fresh system screen-capture consent is requested for each capture session."
        )
        Text("Resolution", color = PeakTokens.Color.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            RecordingResolution.values().forEach { res ->
                OutlinedButton(
                    onClick = {
                        resolution = res
                        RecordingController.setResolution(context, res)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (resolution == res) "● ${res.label}" else res.label, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Frame Rate", color = PeakTokens.Color.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(30, 60).forEach { target ->
                OutlinedButton(
                    onClick = {
                        fps = target
                        RecordingController.setFps(context, target)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (fps == target) "● ${target} FPS" else "$target FPS", fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        GlassSettingToggle(
            title = "Microphone Audio",
            description = if (micGranted) "Record microphone commentary" else "Requires Microphone permission in Android Settings",
            checked = mic,
            onCheckedChange = {
                mic = it
                RecordingController.setMicEnabled(context, it)
            }
        )
        GlassSettingToggle(
            title = "Internal Audio (Android 10+)",
            description = "Depends on source app AudioPlaybackCapture policy",
            checked = internalAudio,
            onCheckedChange = {
                internalAudio = it
                RecordingController.setInternalAudioEnabled(context, it)
            }
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { RecordingController.requestScreenshot(context) },
                modifier = Modifier.weight(1f)
            ) {
                Text("SCREENSHOT", fontSize = 11.sp)
            }
            Button(
                onClick = {
                    if (isRecording) RecordingController.stopRecording(context)
                    else RecordingController.requestStartRecording(context)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isRecording) "STOP (${elapsed}s)" else "START RECORDING", fontSize = 11.sp)
            }
        }
        lastError?.let {
            Spacer(Modifier.height(8.dp))
            Text("Status: $it", color = PeakTokens.Color.Warning, fontSize = 12.sp)
        }
        lastOutput?.let {
            Spacer(Modifier.height(6.dp))
            Text("Saved: $it", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
        }
        Spacer(Modifier.height(24.dp))
    }
}
