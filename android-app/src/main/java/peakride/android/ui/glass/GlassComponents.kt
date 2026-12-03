package peakride.android.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color as PeakColor
import kotlin.math.min

private val Accent = PeakColor.AccentPrimary

/** Base glass card. Depth and material are per-instance with global fallback. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    spec: GlassSpec? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    PeakGlassSurface(
        modifier = modifier.fillMaxWidth(),
        spec = spec,
        contentPadding = contentPadding,
        onClick = onClick
    ) {
        Column(content = content)
    }
}

/** Titled glass section used by settings and dashboards. */
@Composable
fun GlassSection(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    color = PeakColor.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle ?: "",
                    color = PeakColor.TextSecondary,
                    fontSize = 12.sp,
                    modifier = Modifier.height(if (subtitle != null) 16.dp else 0.dp)
                )
            }
            trailing?.invoke()
        }
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

/** Custom glass toggle row: title, description, icon and an animated switch. */
@Composable
fun GlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    spec: GlassSpec? = null
) {
    val haptic = LocalHapticFeedback.current
    GlassCard(
        modifier = modifier,
        spec = spec,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Accent.copy(alpha = if (checked) 0.16f else 0.06f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked) Accent else PeakColor.TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = if (enabled) PeakColor.TextPrimary else PeakColor.TextMuted,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (description != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = description, color = PeakColor.TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            GlassSwitch(
                checked = checked,
                enabled = enabled,
                label = title,
                onCheckedChange = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCheckedChange(it)
                }
            )
        }
    }
}

@Composable
fun GlassSwitch(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null
) {
    // Liquid pill: the knob stretches while it travels (squash and stretch), the track blends from
    // graphite to a cyan-violet gradient, and a soft glow follows the knob. Spring overshoot gives
    // it weight. The haptic tick confirms the change without looking.
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 380f),
        label = "switchProgress"
    )
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(120), label = "switchPress")
    val violet = PeakColor.AccentSecondary
    Box(
        modifier = modifier
            .size(58.dp, 32.dp)
            .clip(CircleShape)
            .drawBehind {
                val p = progress.coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            androidx.compose.ui.graphics.lerp(Color(0x14FFFFFF), Accent.copy(alpha = 0.45f), p),
                            androidx.compose.ui.graphics.lerp(Color(0x0AFFFFFF), violet.copy(alpha = 0.40f), p)
                        )
                    )
                )
                // Glow that travels with the knob.
                val cx = size.width * (0.28f + 0.44f * progress.coerceIn(0f, 1f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Accent.copy(alpha = 0.55f * p), Color.Transparent),
                        center = Offset(cx, size.height / 2f), radius = size.width * 0.5f
                    ),
                    radius = size.width * 0.5f, center = Offset(cx, size.height / 2f)
                )
            }
            .border(
                1.dp,
                androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.12f), Accent.copy(alpha = 0.60f), progress.coerceIn(0f, 1f)),
                CircleShape
            )
            .semantics { if (label != null) contentDescription = label }
            .then(
                if (enabled) {
                    Modifier.toggleable(
                        value = checked,
                        role = Role.Switch,
                        interactionSource = interaction,
                        indication = null,
                        onValueChange = {
                            haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            onCheckedChange(it)
                        }
                    )
                } else {
                    Modifier
                }
            )
    ) {
        val stretch = (1f - kotlin.math.abs(progress * 2f - 1f)).coerceAtLeast(0f)
        val knobW = 24f + 9f * stretch + 3f * press
        val knobH = 24f + 2f * press - 2f * stretch
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset(x = (4f + (58f - 8f - knobW) * progress.coerceIn(-0.05f, 1.05f)).dp)
                .size(knobW.dp, knobH.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White, androidx.compose.ui.graphics.lerp(Color(0xFFB9C2CE), Color(0xFFD9F3FF), progress.coerceIn(0f, 1f)))
                    )
                )
        )
    }
}

/** Custom glass slider with live value and glowing progress. */
@Composable
fun GlassSlider(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueLabel: String = value.asPercentLabel(),
    spec: GlassSpec? = null
) {
    val haptic = LocalHapticFeedback.current
    val global = LocalGlassConfig.current
    val glass = global.resolve(spec)
    var widthPx by remember { mutableIntStateOf(1) }
    val fraction = value.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(fraction, tween(120), label = "sliderFraction")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = PeakColor.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(
                text = valueLabel,
                color = Accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                .pointerInput(widthPx) {
                    awaitPointerEventScope {
                        while (true) {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            onValueChange((down.position.x / widthPx).coerceIn(0f, 1f))
                            down.consume()
                            drag(down.id) { change ->
                                onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val trackHeight = 8.dp.toPx()
                val thumbX = size.width * animatedFraction
                val thumbRadius = 10.dp.toPx()

                drawLine(
                    color = Color.White.copy(alpha = 0.08f),
                    start = Offset(trackHeight / 2f, cy),
                    end = Offset(size.width - trackHeight / 2f, cy),
                    strokeWidth = trackHeight,
                    cap = StrokeCap.Round
                )
                if (animatedFraction > 0.005f) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Accent.copy(alpha = 0.55f),
                                Accent,
                                PeakColor.AccentSecondary.copy(alpha = 0.9f)
                            )
                        ),
                        start = Offset(trackHeight / 2f, cy),
                        end = Offset(thumbX.coerceAtLeast(trackHeight / 2f), cy),
                        strokeWidth = trackHeight,
                        cap = StrokeCap.Round
                    )
                }
                // tick markers
                for (i in 0..4) {
                    val x = (size.width / 4f) * i
                    if (x < thumbX - thumbRadius || x > thumbX + thumbRadius) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.10f),
                            radius = 1.2.dp.toPx(),
                            center = Offset(x.coerceIn(6.dp.toPx(), size.width - 6.dp.toPx()), cy)
                        )
                    }
                }
                drawCircle(
                    color = Accent.copy(alpha = 0.18f + glass.glow * 0.12f),
                    radius = thumbRadius * 1.85f,
                    center = Offset(thumbX, cy)
                )
                drawCircle(color = Accent, radius = thumbRadius, center = Offset(thumbX, cy))
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = thumbRadius * 0.38f,
                    center = Offset(thumbX, cy)
                )
            }
        }
        if (fraction <= 0.005f || fraction >= 0.995f) {
            // Haptic at the rails only; avoids buzzing on every pixel of drag.
            androidx.compose.runtime.LaunchedEffect(fraction) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }
}

enum class GlassButtonState { IDLE, LOADING, SUCCESS, ERROR, DISABLED }

/** Custom glass button with press, loading, success and error states. */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    state: GlassButtonState = GlassButtonState.IDLE,
    primary: Boolean = true,
    icon: ImageVector? = null,
    spec: GlassSpec? = null
) {
    val enabled = state != GlassButtonState.DISABLED && state != GlassButtonState.LOADING
    val accent = when (state) {
        GlassButtonState.ERROR -> PeakColor.Danger
        GlassButtonState.SUCCESS -> PeakColor.Success
        else -> Accent
    }
    val tint = when {
        state == GlassButtonState.DISABLED -> PeakColor.TextMuted
        primary -> accent
        else -> PeakColor.TextSecondary
    }

    PeakGlassSurface(
        modifier = modifier.fillMaxWidth(),
        spec = spec ?: GlassSpec(
            material = if (primary) GlassMaterial.LIQUID else GlassMaterial.FROSTY,
            glow = if (primary) 0.55f else 0.20f,
            depth = if (primary) GlassDepth.FLOATING else GlassDepth.RAISED,
            cornerRadius = 16f
        ),
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 15.dp),
        onClick = if (enabled) onClick else null
    ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                when (state) {
                    GlassButtonState.LOADING -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = accent
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    GlassButtonState.SUCCESS -> {
                        Text("✓", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    GlassButtonState.ERROR -> {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    else -> {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                }
                Text(
                    text = text,
                    color = tint,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }
    }
}

/** Segmented glass selector (profile / mode switching). */
@Composable
fun GlassSegmented(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Color.White.copy(alpha = 0.07f), RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val selected = index == selectedIndex
            val background by animateColorAsState(
                targetValue = if (selected) Accent.copy(alpha = 0.20f) else Color.Transparent,
                animationSpec = tween(220),
                label = "segBg$index"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(background)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelect(index)
                    }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = option,
                    color = if (selected) Accent else PeakColor.TextMuted,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.4.sp
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .border(1.dp, Accent.copy(alpha = 0.35f), RoundedCornerShape(11.dp))
                    )
                }
            }
        }
    }
}

/** Metric tile with value, status and a trend sparkline. Honest empty state inside. */
@Composable
fun MetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    status: String = "Waiting",
    accent: Color = Accent,
    trend: List<Float> = emptyList(),
    icon: ImageVector? = null,
    spec: GlassSpec? = null
) {
    GlassCard(
        modifier = modifier,
        spec = spec ?: GlassSpec(depth = GlassDepth.RAISED, cornerRadius = 16f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label.uppercase(),
                color = PeakColor.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.9f))
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = PeakColor.TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )
            if (unit != null && value != "—") {
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = unit,
                    color = PeakColor.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Sparkline(
            points = trend,
            color = accent,
            modifier = Modifier.fillMaxWidth().height(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = status,
            color = if (status.contentEquals("Waiting", true)) PeakColor.TextMuted else accent,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp
        )
    }
}

@Composable
private fun Sparkline(
    points: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) {
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(0f, size.height / 2f),
                end = Offset(size.width, size.height / 2f),
                strokeWidth = 1.4f,
                cap = StrokeCap.Round
            )
            return@Canvas
        }
        val minV = points.minOrNull() ?: 0f
        val maxV = points.maxOrNull() ?: 1f
        val range = (maxV - minV).coerceAtLeast(1f)
        val step = size.width / (points.size - 1).coerceAtLeast(1)
        fun y(v: Float) = size.height - ((v - minV) / range) * (size.height * 0.85f) - size.height * 0.08f
        var prev = Offset(0f, y(points[0]))
        for (i in 1 until points.size) {
            val next = Offset(i * step, y(points[i]))
            drawLine(color, prev, next, strokeWidth = 1.8f, cap = StrokeCap.Round)
            prev = next
        }
        drawCircle(color.copy(alpha = 0.25f), radius = 4f, center = prev)
        drawCircle(color, radius = 2.2f, center = prev)
    }
}

/** Compact device status strip: battery ─ temperature ─ refresh ─ RAM. */
@Composable
fun DeviceStatusStrip(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        items.forEachIndexed { index, (label, value) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = value,
                    color = PeakColor.TextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = label.uppercase(),
                    color = PeakColor.TextMuted,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

/** Animated scanning empty state. Used when no game/telemetry is available yet. */
@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(modifier = modifier, spec = GlassSpec(depth = GlassDepth.FLOATING, glow = 0.35f)) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScanOrb()
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                color = PeakColor.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                color = PeakColor.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(12.dp))
                GlassButton(
                    text = actionLabel,
                    onClick = onAction,
                    primary = false,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ScanOrb(orbSize: Dp = 64.dp) {
    val transition = rememberInfiniteTransition(label = "scanOrb")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "scanOrbPhase"
    )
    Canvas(modifier = Modifier.size(orbSize)) {
        val r = min(size.width, size.height) / 2f
        val c = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = Accent.copy(alpha = 0.10f), radius = r, center = c)
        drawCircle(color = Accent.copy(alpha = 0.35f), radius = r * 0.72f, center = c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f))
        val angle = phase * 360f
        drawArc(
            color = Accent,
            startAngle = angle,
            sweepAngle = 70f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.9f, c.y - r * 0.9f),
            size = androidx.compose.ui.geometry.Size(r * 1.8f, r * 1.8f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(2.4f, cap = StrokeCap.Round)
        )
        drawCircle(color = Accent, radius = r * 0.16f, center = c)
    }
}

/** Shimmering skeleton placeholder. Never shows fake values. */
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    height: Dp = 72.dp
) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val phase by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "skeletonPhase"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.035f))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        start = Offset(size.width * phase, 0f),
                        end = Offset(size.width * phase + size.width * 0.45f, size.height)
                    )
                )
            }
    )
}

/** Structured error state: what happened, why, and what to do next. */
@Composable
fun ErrorState(
    title: String,
    why: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    GlassCard(
        modifier = modifier,
        spec = GlassSpec(glow = 0.25f, border = 0.6f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = PeakColor.Warning,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                color = PeakColor.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = why, color = PeakColor.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(12.dp))
            GlassButton(text = actionLabel, onClick = onAction, primary = false)
        }
    }
}

/** Small glass icon button. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PeakColor.TextSecondary
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}


