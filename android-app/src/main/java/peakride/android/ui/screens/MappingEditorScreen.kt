package peakride.android.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.input.InputCoordinator
import peakride.android.profiles.AndroidProfilePersistence
import peakride.android.ui.tokens.PeakTokens
import peakride.core.input.BindingMode
import peakride.core.input.MappingEditorHistory
import peakride.core.input.MappingEditorState
import peakride.core.input.MappingElement
import peakride.core.input.MappingInputKind
import peakride.core.input.NormalizedRect
import peakride.core.profiles.GameProfileDocument
import kotlin.math.roundToInt

/**
 * Interactive Mapping Editor using normalized coordinates, undo/redo history,
 * Edit Mode vs Play/Test Mode, and validated JSON profile import/export.
 */
@Composable
fun MappingEditorScreen(
    modifier: Modifier = Modifier,
    initialPackage: String = "com.example.game"
) {
    val context = LocalContext.current
    val repo = remember(context) { AndroidProfilePersistence(context) }
    var profiles by remember { mutableStateOf(repo.readAll()) }
    var gamePackage by remember { mutableStateOf(profiles.firstOrNull()?.gamePackage ?: initialPackage) }
    var profileName by remember { mutableStateOf(profiles.firstOrNull()?.profileName ?: "Default") }
    var playMode by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var importExportJson by remember { mutableStateOf("") }
    var showJsonBox by remember { mutableStateOf(false) }
    var lastTestEvent by remember { mutableStateOf("Press any key/button in Play Mode") }

    val initialElements = remember(gamePackage, profileName) {
        repo.findForPackage(gamePackage)?.mappings ?: listOf(
            MappingElement("wasd_1", MappingInputKind.ANALOG_STICK, "KEY_W", NormalizedRect(0.10f, 0.50f, 0.28f, 0.80f)),
            MappingElement("fire_1", MappingInputKind.MOUSE_BUTTON, "MOUSE_LEFT", NormalizedRect(0.75f, 0.60f, 0.90f, 0.82f))
        )
    }
    var history by remember(gamePackage, profileName) {
        mutableStateOf(MappingEditorHistory(MappingEditorState(initialElements, initialElements.firstOrNull()?.id)))
    }
    var stateTick by remember { mutableStateOf(0) }
    val currentState = remember(history, stateTick) { history.current }
    val selected = currentState.elements.firstOrNull { it.id == currentState.selectedId }
    val testFocus = remember { FocusRequester() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (playMode) "PLAY / TEST MODE" else "EDIT MODE",
                color = if (playMode) PeakTokens.Color.Success else PeakTokens.Color.AccentPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    playMode = !playMode
                    if (playMode) {
                        InputCoordinator.ensureInitialized(context, "native")
                        InputCoordinator.loadMappings(currentState.elements)
                        runCatching { testFocus.requestFocus() }
                    } else {
                        InputCoordinator.emergencyReleaseAll()
                    }
                }) {
                    Text(if (playMode) "EDIT" else "TEST", fontSize = 11.sp)
                }
                Button(onClick = {
                    val now = System.currentTimeMillis()
                    val existing = repo.findForPackage(gamePackage)
                    val doc = GameProfileDocument(
                        schemaVersion = GameProfileDocument.CURRENT_SCHEMA,
                        gamePackage = gamePackage.trim(),
                        profileName = profileName.trim().ifEmpty { "Default" },
                        mappings = currentState.elements,
                        backendId = InputCoordinator.activeBackendId.value,
                        createdAtMs = existing?.createdAtMs ?: now,
                        updatedAtMs = now
                    )
                    val errors = doc.validate()
                    if (errors.isEmpty()) {
                        val updated = profiles.filterNot { it.gamePackage == doc.gamePackage && it.profileName == doc.profileName } + doc
                        repo.writeAll(updated)
                        profiles = updated
                        statusMessage = "Saved profile '${doc.profileName}' (${doc.mappings.size} elements)"
                    } else {
                        statusMessage = "Validation error: ${errors.joinToString()}"
                    }
                }) {
                    Text("SAVE", fontSize = 11.sp)
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = gamePackage,
                onValueChange = { gamePackage = it },
                label = { Text("Game Package", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = profileName,
                onValueChange = { profileName = it },
                label = { Text("Profile Name", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        statusMessage?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
        }

        Spacer(Modifier.height(8.dp))

        // Interactive Normalized Canvas
        val density = LocalDensity.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .background(Color(0xFF0B1220), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(16.dp))
                .focusRequester(testFocus)
                .focusTarget()
                .onPreviewKeyEvent { keyEvent ->
                    if (!playMode) return@onPreviewKeyEvent false
                    val keyName = keyEvent.key.toString()
                    when (keyEvent.type) {
                        KeyEventType.KeyDown -> {
                            val actions = InputCoordinator.onKeyDown(keyName, elements = currentState.elements)
                            lastTestEvent = "DOWN $keyName -> ${actions.size} action(s)"
                            true
                        }
                        KeyEventType.KeyUp -> {
                            val actions = InputCoordinator.onKeyUp(keyName)
                            lastTestEvent = "UP $keyName -> ${actions.size} released"
                            true
                        }
                        else -> false
                    }
                }
        ) {
            val canvasW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
            val canvasH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)

            currentState.elements.forEach { el ->
                val isSel = el.id == currentState.selectedId
                val leftPx = (el.bounds.left * canvasW).roundToInt()
                val topPx = (el.bounds.top * canvasH).roundToInt()
                val wDp = with(density) { ((el.bounds.right - el.bounds.left) * canvasW).toDp() }
                val hDp = with(density) { ((el.bounds.bottom - el.bounds.top) * canvasH).toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(leftPx, topPx) }
                        .size(wDp, hDp)
                        .rotate(el.rotationDeg)
                        .alpha(el.opacity)
                        .background(
                            if (isSel) Color(0xAA2563EB) else Color(0x881E293B),
                            RoundedCornerShape(12.dp)
                        )
                        .border(
                            width = if (isSel) 2.dp else 1.dp,
                            color = if (isSel) Color(0xFF38BDF8) else Color(0xFF64748B),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable {
                            history.edit { it.copy(selectedId = el.id) }
                            stateTick++
                        }
                        .pointerInput(el.id, playMode) {
                            if (playMode) return@pointerInput
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val dx = dragAmount.x / canvasW
                                val dy = dragAmount.y / canvasH
                                val w = el.bounds.right - el.bounds.left
                                val h = el.bounds.bottom - el.bounds.top
                                val nl = (el.bounds.left + dx).coerceIn(0f, 1f - w)
                                val nt = (el.bounds.top + dy).coerceIn(0f, 1f - h)
                                history.edit { st ->
                                    st.update(el.copy(bounds = NormalizedRect(nl, nt, nl + w, nt + h)))
                                }
                                stateTick++
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = el.binding,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (playMode) {
            Spacer(Modifier.height(6.dp))
            Text("Test Pad: $lastTestEvent", color = PeakTokens.Color.AccentSecondary, fontSize = 11.sp)
        }

        Spacer(Modifier.height(8.dp))

        // Toolbar: Add / Undo / Redo / Duplicate / Remove / Import-Export
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                val id = "btn_${System.currentTimeMillis() % 10000}"
                history.edit {
                    it.add(MappingElement(id, MappingInputKind.KEYBOARD_KEY, "KEY_SPACE", NormalizedRect(0.42f, 0.42f, 0.56f, 0.58f)))
                }
                stateTick++
            }, modifier = Modifier.weight(1f)) { Text("+ KEY", fontSize = 10.sp) }
            OutlinedButton(onClick = {
                val id = "stick_${System.currentTimeMillis() % 10000}"
                history.edit {
                    it.add(MappingElement(id, MappingInputKind.ANALOG_STICK, "AXIS_XY", NormalizedRect(0.12f, 0.45f, 0.30f, 0.78f)))
                }
                stateTick++
            }, modifier = Modifier.weight(1f)) { Text("+ STICK", fontSize = 10.sp) }
            OutlinedButton(onClick = {
                val id = "aim_${System.currentTimeMillis() % 10000}"
                history.edit {
                    it.add(MappingElement(id, MappingInputKind.AIM_ZONE, "MOUSE_DELTA", NormalizedRect(0.55f, 0.15f, 0.90f, 0.60f)))
                }
                stateTick++
            }, modifier = Modifier.weight(1f)) { Text("+ AIM", fontSize = 10.sp) }
        }

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { history.undo(); stateTick++ }, enabled = history.canUndo(), modifier = Modifier.weight(1f)) {
                Text("UNDO", fontSize = 10.sp)
            }
            OutlinedButton(onClick = { history.redo(); stateTick++ }, enabled = history.canRedo(), modifier = Modifier.weight(1f)) {
                Text("REDO", fontSize = 10.sp)
            }
            OutlinedButton(onClick = {
                selected?.let { sel ->
                    history.edit { it.duplicate(sel.id, "${sel.id}_c${System.currentTimeMillis() % 100}") }
                    stateTick++
                }
            }, enabled = selected != null, modifier = Modifier.weight(1f)) { Text("DUP", fontSize = 10.sp) }
            OutlinedButton(onClick = {
                selected?.let { sel ->
                    history.edit { it.remove(sel.id) }
                    stateTick++
                }
            }, enabled = selected != null, modifier = Modifier.weight(1f)) { Text("DEL", fontSize = 10.sp) }
        }

        if (selected != null) {
            Spacer(Modifier.height(10.dp))
            Text("Selected: ${selected.id} (${selected.kind.name})", color = PeakTokens.Color.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = selected.binding,
                onValueChange = { nb ->
                    if (nb.isNotBlank()) {
                        history.edit { it.update(selected.copy(binding = nb.take(64))) }
                        stateTick++
                    }
                },
                label = { Text("Assigned Key / Button / Axis", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BindingMode.values().forEach { mode ->
                    OutlinedButton(onClick = {
                        history.edit { it.update(selected.copy(bindingMode = mode)) }
                        stateTick++
                    }, modifier = Modifier.weight(1f)) {
                        Text(if (selected.bindingMode == mode) "● ${mode.name}" else mode.name, fontSize = 10.sp)
                    }
                }
            }
            Text("Sensitivity: ${String.format("%.2f", selected.sensitivity)}", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
            Slider(
                value = selected.sensitivity,
                onValueChange = { v -> history.edit { it.update(selected.copy(sensitivity = v)) }; stateTick++ },
                valueRange = 0.2f..5f
            )
            Text("Dead Zone: ${String.format("%.2f", selected.deadZone)}", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
            Slider(
                value = selected.deadZone,
                onValueChange = { v -> history.edit { it.update(selected.copy(deadZone = v)) }; stateTick++ },
                valueRange = 0f..0.6f
            )
            Text("Opacity: ${String.format("%.2f", selected.opacity)}", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
            Slider(
                value = selected.opacity,
                onValueChange = { v -> history.edit { it.update(selected.copy(opacity = v)) }; stateTick++ },
                valueRange = 0.2f..1f
            )
            Text("Rotation: ${selected.rotationDeg.toInt()}°", color = PeakTokens.Color.TextSecondary, fontSize = 11.sp)
            Slider(
                value = selected.rotationDeg,
                onValueChange = { v -> history.edit { it.update(selected.copy(rotationDeg = v)) }; stateTick++ },
                valueRange = -180f..180f
            )
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                val now = System.currentTimeMillis()
                val doc = GameProfileDocument(
                    schemaVersion = GameProfileDocument.CURRENT_SCHEMA,
                    gamePackage = gamePackage.trim(),
                    profileName = profileName.trim().ifEmpty { "Default" },
                    mappings = currentState.elements,
                    createdAtMs = now,
                    updatedAtMs = now
                )
                runCatching { repo.exportProfile(doc) }
                    .onSuccess { importExportJson = it; showJsonBox = true; statusMessage = "Exported JSON" }
                    .onFailure { statusMessage = "Export failed: ${it.message}" }
            }, modifier = Modifier.weight(1f)) { Text("EXPORT JSON", fontSize = 10.sp) }
            OutlinedButton(onClick = { showJsonBox = !showJsonBox }, modifier = Modifier.weight(1f)) {
                Text(if (showJsonBox) "HIDE JSON" else "IMPORT JSON", fontSize = 10.sp)
            }
        }

        if (showJsonBox) {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = importExportJson,
                onValueChange = { importExportJson = it },
                label = { Text("Profile JSON (data-only, validated)", fontSize = 11.sp) },
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Button(onClick = {
                runCatching { repo.importProfile(importExportJson) }
                    .onSuccess { imported ->
                        gamePackage = imported.gamePackage
                        profileName = imported.profileName
                        history = MappingEditorHistory(MappingEditorState(imported.mappings, imported.mappings.firstOrNull()?.id))
                        stateTick++
                        statusMessage = "Imported '${imported.profileName}' (${imported.mappings.size} elements)"
                    }
                    .onFailure { statusMessage = "Import rejected: ${it.message}" }
            }, modifier = Modifier.fillMaxWidth()) {
                Text("VALIDATE & IMPORT")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
