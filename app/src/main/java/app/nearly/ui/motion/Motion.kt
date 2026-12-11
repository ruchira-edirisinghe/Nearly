package app.nearly.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Shared timing so every screen moves with the same feel. */
object Motion {
    /** Fast out, soft landing: for things arriving on screen. */
    val Arrive = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    /** Quick start, no lingering: for things leaving. */
    val Leave = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    /** Balanced curve for moves between two places on screen. */
    val Move = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    const val SHORT = 180
    const val MEDIUM = 320
    const val LONG = 480

    /** Delay between siblings in a staggered entrance. */
    const val STAGGER = 55L
}

/** Shrinks a little while pressed and springs back with a small bounce. */
fun Modifier.pressScale(interaction: MutableInteractionSource, pressed: Float = 0.96f): Modifier = composed {
    val down by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (down) pressed else 1f,
        spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Clickable with a springy press and a light haptic tick. Put it before clip/background in the
 * chain so the whole surface scales together.
 */
fun Modifier.bouncyClick(enabled: Boolean = true, pressed: Float = 0.96f, onClick: () -> Unit): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    this
        .pressScale(interaction, pressed)
        .clickable(interaction, LocalIndication.current, enabled = enabled) {
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onClick()
        }
}

/**
 * Fades and rises into place the first time it's shown. [index] staggers siblings so a screen
 * builds from top to bottom instead of popping in all at once.
 */
fun Modifier.reveal(index: Int = 0, rise: Int = 22): Modifier = composed {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * Motion.STAGGER)
        progress.animateTo(1f, tween(Motion.LONG, easing = Motion.Arrive))
    }
    graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * rise.dp.toPx()
    }
}

/** Slow up-and-down float for illustrations, so they feel alive without being busy. */
fun Modifier.floating(amplitude: Int = 5, periodMs: Int = 3200): Modifier = composed {
    val t = rememberInfiniteTransition(label = "float")
    val y by t.animateFloat(-1f, 1f, infiniteRepeatable(tween(periodMs / 2, easing = Motion.Move), RepeatMode.Reverse), label = "y")
    graphicsLayer { translationY = y * amplitude.dp.toPx() }
}

/** Gentle breathing scale and glow, for things that are "listening" (a live trip, the alarm). */
@Composable
fun rememberBreath(periodMs: Int = 2600): Float {
    val t = rememberInfiniteTransition(label = "breath")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(periodMs / 2, easing = Motion.Move), RepeatMode.Reverse), label = "v")
    return v
}

/**
 * Text that rolls like an odometer when its value changes: the old value slides up and out,
 * the new one slides in from below. Good for distances and times that tick over.
 */
@Composable
fun RollingText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = text,
        modifier = modifier,
        transitionSpec = { roll() },
        label = "roll",
    ) { value -> Text(value, style = style, color = color, maxLines = 1) }
}

private fun roll(): ContentTransform =
    (slideInVertically(tween(Motion.MEDIUM, easing = Motion.Arrive)) { it / 2 } + fadeIn(tween(Motion.MEDIUM)))
        .togetherWith(slideOutVertically(tween(Motion.SHORT, easing = Motion.Leave)) { -it / 2 } + fadeOut(tween(Motion.SHORT)))
