package app.nearly.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.nearly.ui.motion.Motion
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.theme.Nearly
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

/** Rounded card, the basic building block of every screen. */
@Composable
fun NearlyCard(
    modifier: Modifier = Modifier,
    color: Color = Nearly.colors.surface,
    padding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .then(if (onClick != null) Modifier.bouncyClick(pressed = 0.97f, onClick = onClick) else Modifier)
            .clip(RoundedCornerShape(24.dp))
            .background(color)
            .padding(padding),
        content = content,
    )
}

/** Small tinted square holding an icon, like the kit's list-row and info-grid icons. */
@Composable
fun IconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.32f))
            .background(tint.copy(alpha = if (Nearly.colors.isDark) 0.18f else 0.12f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Two-line stat: big value over a muted label, with an icon tile. Used in the "More info" grid. */
@Composable
fun InfoTile(icon: ImageVector, tint: Color, value: String, label: String, modifier: Modifier = Modifier) {
    NearlyCard(modifier, color = Nearly.colors.surfaceHigh, padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, tint, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text, maxLines = 1)
                Text(label, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted, maxLines = 1)
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = Nearly.colors.text, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action,
                style = MaterialTheme.typography.labelLarge,
                color = Nearly.colors.primary,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp),
            )
        }
    }
}

/** Ring showing trip progress, with content in the middle. */
@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 14.dp,
    track: Color = Nearly.colors.surfaceHigh,
    brush: Brush = Brush.sweepGradient(listOf(Nearly.colors.cyan, Nearly.colors.primary, Nearly.colors.violet, Nearly.colors.cyan)),
    content: @Composable () -> Unit = {},
) {
    val anim = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(progress) { anim.animateTo(progress, tween(900)) }
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val inset = s / 2
            val arcSize = Size(size.width - s, size.height - s)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(s, cap = StrokeCap.Round))
            drawArc(brush, -90f, 360f * anim.value.coerceIn(0.001f, 1f), false, Offset(inset, inset), arcSize, style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

/**
 * Night sky with a crescent moon, drifting clouds and twinkling stars, drawn in code so it scales
 * and themes cleanly. Used on the live trip and alarm screens.
 */
@Composable
fun MoonScene(modifier: Modifier = Modifier, glow: Color = Color(0xFF3E6BFF)) {
    val t = rememberInfiniteTransition(label = "sky")
    val twinkle by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "twinkle")
    val drift by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(9000), RepeatMode.Reverse), label = "drift")
    val stars = remember {
        val r = Random(7)
        List(26) { Triple(r.nextFloat(), r.nextFloat() * 0.75f, 0.6f + r.nextFloat() * 1.6f) }
    }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        stars.forEachIndexed { i, (x, y, rad) ->
            val a = if (i % 3 == 0) twinkle else 0.55f
            drawCircle(Color.White.copy(alpha = a), rad.dp.toPx(), Offset(x * w, y * h))
        }
        sparkle(Offset(w * 0.22f, h * 0.30f), 7.dp.toPx(), twinkle)
        sparkle(Offset(w * 0.80f, h * 0.18f), 6.dp.toPx(), 1.3f - twinkle)
        sparkle(Offset(w * 0.74f, h * 0.70f), 5.dp.toPx(), twinkle)

        val c = Offset(w * 0.5f, h * 0.5f)
        val r = minOf(w, h) * 0.26f
        drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.35f), Color.Transparent), c, r * 2.2f), r * 2.2f, c)
        // Crescent: a full moon with a sky-coloured disc bitten out of it.
        val moon = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(c - Offset(r, r), Size(r * 2, r * 2)))
        }
        val bite = Path().apply {
            val bc = c + Offset(r * 0.45f, -r * 0.30f)
            addOval(androidx.compose.ui.geometry.Rect(bc - Offset(r * 0.88f, r * 0.88f), Size(r * 1.76f, r * 1.76f)))
        }
        val crescent = Path().apply { op(moon, bite, androidx.compose.ui.graphics.PathOperation.Difference) }
        drawPath(crescent, Brush.linearGradient(listOf(Color.White, Color(0xFFD9E2FF)), c - Offset(r, r), c + Offset(r, r)))

        cloud(Offset(w * 0.30f + drift * 8.dp.toPx(), h * 0.60f), r * 0.55f, Color(0xFF5B6A96))
        cloud(Offset(w * 0.68f - drift * 6.dp.toPx(), h * 0.40f), r * 0.42f, Color(0xFF4A5884))
    }
}

private fun DrawScope.sparkle(center: Offset, size: Float, alpha: Float) {
    val a = alpha.coerceIn(0f, 1f)
    val s = size
    drawLine(Color.White.copy(alpha = a), center - Offset(s, 0f), center + Offset(s, 0f), 1.5f.dp.toPx(), StrokeCap.Round)
    drawLine(Color.White.copy(alpha = a), center - Offset(0f, s), center + Offset(0f, s), 1.5f.dp.toPx(), StrokeCap.Round)
}

private fun DrawScope.cloud(base: Offset, r: Float, color: Color) {
    drawCircle(color, r * 0.62f, base + Offset(-r * 0.6f, 0f))
    drawCircle(color, r * 0.85f, base + Offset(0f, -r * 0.25f))
    drawCircle(color, r * 0.58f, base + Offset(r * 0.7f, r * 0.05f))
    drawRoundRect(
        color,
        topLeft = base + Offset(-r * 1.2f, 0f),
        size = Size(r * 2.5f, r * 0.62f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.31f),
    )
}

/**
 * "Swipe up to wake up" handle from the kit's bedtime screen. Needs a deliberate drag, so a
 * pocket bump can't dismiss the alarm.
 */
@Composable
fun SwipeUpToConfirm(
    label: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    trackHeight: Dp = 150.dp,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val maxPx = with(density) { (trackHeight - 64.dp).toPx() }
    val offset = remember { Animatable(0f) }
    val t = rememberInfiniteTransition(label = "hint")
    val bob by t.animateFloat(0f, -8f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "bob")

    Box(modifier.fillMaxWidth().height(trackHeight), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier
                .offset { IntOffset(0, offset.value.roundToInt()) }
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Color.White)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(-maxPx, 0f)) }
                    },
                    onDragStopped = {
                        if (offset.value < -maxPx * 0.6f) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        } else {
                            offset.animateTo(0f, spring(dampingRatio = 0.55f))
                        }
                    },
                )
                .padding(top = 14.dp, bottom = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(Color(0xFFD5DAE8)))
            Icon(
                Icons.Rounded.KeyboardDoubleArrowUp, null, tint = Color(0xFF8D97B5),
                modifier = Modifier.padding(top = 8.dp).offset(y = bob.dp),
            )
            Text(label, style = MaterialTheme.typography.labelLarge, color = Color(0xFF59627F), textAlign = TextAlign.Center)
        }
    }
}

/** Segmented choice chips, e.g. travel modes or Distance/Time trigger. */
@Composable
fun <T> ChipRow(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    icon: ((T) -> ImageVector)? = null,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            val on = item == selected
            val bg by animateColorAsState(if (on) Nearly.colors.primary else Nearly.colors.surfaceHigh, tween(Motion.MEDIUM), label = "chipBg")
            val fg by animateColorAsState(if (on) Color.White else Nearly.colors.text, tween(Motion.MEDIUM), label = "chipFg")
            val iconTint by animateColorAsState(if (on) Color.White else Nearly.colors.textMuted, tween(Motion.MEDIUM), label = "chipIcon")
            Column(
                Modifier
                    .bouncyClick(pressed = 0.92f) { onSelect(item) }
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (icon != null) {
                    Icon(icon(item), null, tint = iconTint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(4.dp))
                }
                Text(label(item), style = MaterialTheme.typography.labelMedium, color = fg)
            }
        }
    }
}

/** Big primary button with the kit's rounded-rect shape. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = Nearly.colors.primary, enabled: Boolean = true) {
    val bg by animateColorAsState(if (enabled) color else color.copy(alpha = 0.35f), tween(Motion.MEDIUM), label = "buttonBg")
    Row(
        modifier
            .height(56.dp)
            .bouncyClick(enabled = enabled, onClick = onClick)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = Color.White)
    }
}

/** Night gradient background used behind full-screen night scenes. */
val NightBrush = Brush.verticalGradient(listOf(Color(0xFF0B1020), Color(0xFF1A2347), Color(0xFF2B3A6B)))

@Composable
fun NightBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier.fillMaxSize().background(NightBrush)) { content() }
}
