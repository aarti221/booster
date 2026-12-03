package peakride.android.ui.nav

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import peakride.android.ui.glass.GlassDepth
import peakride.android.ui.glass.GlassSpec
import peakride.android.ui.glass.PeakGlassSurface
import peakride.android.ui.tokens.PeakTokens
import peakride.android.ui.tokens.PeakTokens.Color as PeakColor

private val Accent = PeakColor.AccentPrimary

/**
 * Five-zone floating glass navigation. The selected zone lifts into a lit glass capsule;
 * every zone keeps a 48dp+ touch target and a spoken content description.
 * Purely navigation: no destination performs work until the user picks it.
 */
@Composable
fun PeakBottomNavigation(
    items: List<NavDestination>,
    selected: Int,
    onDestinationSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        PeakGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            spec = GlassSpec(
                depth = GlassDepth.DEEP,
                cornerRadius = 26f,
                glow = 0.30f,
                reflection = 0.55f,
                density = 0.62f
            ),
            shape = RoundedCornerShape(26.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                items.forEachIndexed { index, item ->
                    NavItem(
                        item = item,
                        selected = selected == index,
                        onClick = { onDestinationSelected(index) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.NavItem(item: NavDestination, selected: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val tint by animateColorAsState(
        targetValue = if (selected) Accent else PeakColor.TextMuted,
        animationSpec = tween(220),
        label = "navTint"
    )
    val pillWidth by animateDpAsState(
        targetValue = if (selected) 56.dp else 44.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
        label = "navPill"
    )

    Column(
        modifier = Modifier
            .weight(1f)
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Tab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(vertical = 3.dp, horizontal = 1.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(width = pillWidth, height = 30.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.drawBehind {
                            if (size.width > 0f && size.height > 0f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Accent.copy(alpha = 0.30f),
                                            Accent.copy(alpha = 0.08f)
                                        )
                                    )
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Accent.copy(alpha = 0.55f),
                                            Color.Transparent
                                        ),
                                        center = Offset(size.width / 2f, size.height * 0.85f),
                                        radius = (size.width * 0.9f).coerceAtLeast(1f)
                                    )
                                )
                            }
                        }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (selected) {
                        Modifier.border(1.dp, Accent.copy(alpha = 0.35f), CircleShape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = tint,
                modifier = Modifier.size(if (selected) 19.dp else 18.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = item.label,
            color = if (selected) PeakColor.TextPrimary else PeakColor.TextMuted,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .size(if (selected) 14.dp else 0.dp, 2.dp)
                .clip(CircleShape)
                .background(if (selected) Accent else Color.Transparent)
        )
    }
}

enum class NavDestination(val label: String, val icon: ImageVector) {
    HOME("HOME", Icons.Filled.Home),
    GAMES("GAMES", Icons.Filled.SportsEsports),
    BOOST("BOOST", Icons.Filled.Bolt),
    INSIGHTS("INSIGHTS", Icons.Filled.Insights),
    SETTINGS("SETTINGS", Icons.Filled.Settings)
}

@Composable
fun PeakNavigationShell(
    modifier: Modifier = Modifier,
    selected: NavDestination,
    onDestinationSelected: (NavDestination) -> Unit,
    showNavigation: Boolean = true,
    content: @Composable (NavDestination) -> Unit
) {
    Box(modifier = modifier) {
        content(selected)
        // Always compose the navigation bar so the Compose slot table stays balanced
        // between compositions. Visibility is controlled by alpha instead of conditional
        // composition to avoid IntStack.peek2 crashes on composition state changes.
        PeakBottomNavigation(
            items = NavDestination.values().toList(),
            selected = selected.ordinal,
            onDestinationSelected = { onDestinationSelected(NavDestination.values()[it]) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .height(if (showNavigation) 68.dp else 0.dp)
        )
    }
}

/** Small glass destination header used by non-home zones. */
@Composable
fun ZoneHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            color = PeakColor.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = PeakColor.TextMuted,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 2.dp)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(
                        listOf(PeakTokens.Color.AccentPrimary, Color.Transparent)
                    )
                )
        )
    }
}
