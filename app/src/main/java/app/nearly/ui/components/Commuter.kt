package app.nearly.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import app.nearly.R
import app.nearly.ui.motion.Motion
import app.nearly.ui.motion.rememberBreath
import java.time.LocalTime

/** Daytime sky for trip scenes: the app's royal blue easing into violet. */
val DayBrush = Brush.verticalGradient(listOf(Color(0xFF2F6BFF), Color(0xFF4F7CFF), Color(0xFF7C6CF5)))

/** Trips happen at any hour, so the sky behind them follows the clock: blue by day, navy at night. */
@Composable
fun rememberSkyBrush(): Brush {
    val hour = remember { LocalTime.now().hour }
    return if (hour in 6..17) DayBrush else NightBrush
}

/** Fades the bottom of the content out, so a half-length figure melts into the card instead of ending in a hard line. */
fun Modifier.fadeBottom(from: Float = 0.78f): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(from to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * The commuter fast asleep on a travel pillow, breathing slowly, with little z's drifting up from
 * their head. Shown while a trip is running.
 */
@Composable
fun SleepingCommuter(modifier: Modifier = Modifier) {
    val breath = rememberBreath(periodMs = 4200)
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Glow(Modifier.fillMaxSize())
        Image(
            painterResource(R.drawable.char_sleeping),
            contentDescription = "Asleep on the way",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .fadeBottom()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    val s = 1f + 0.025f * breath
                    scaleX = s; scaleY = s
                },
        )
        Snores(Modifier.fillMaxSize())
    }
}

/** The commuter jolted awake by the alarm, phone ringing in hand, with an excited little wiggle. */
@Composable
fun WakingCommuter(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "wake")
    val wiggle by t.animateFloat(-2.5f, 2.5f, infiniteRepeatable(tween(260, easing = Motion.Move), RepeatMode.Reverse), label = "wiggle")
    val hop by t.animateFloat(0f, 1f, infiniteRepeatable(tween(520, easing = Motion.Move), RepeatMode.Reverse), label = "hop")
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        Glow(Modifier.fillMaxSize())
        Image(
            painterResource(R.drawable.char_waking),
            contentDescription = "Awake and ready to get off",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .fadeBottom()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    rotationZ = wiggle
                    translationY = -hop * 4f * density
                },
        )
    }
}

/** Soft light behind the figure so it lifts off any sky. */
@Composable
private fun Glow(modifier: Modifier) {
    Canvas(modifier) {
        val c = Offset(size.width / 2, size.height * 0.55f)
        val r = size.minDimension * 0.55f
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.22f), Color.Transparent), c, r), r, c)
    }
}

/** Three z's that keep rising and growing from above the sleeper's head, each fading as it goes. */
@Composable
private fun Snores(modifier: Modifier) {
    val measurer = rememberTextMeasurer()
    val t = rememberInfiniteTransition(label = "snore")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3600, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        repeat(3) { i ->
            val p = (phase + i / 3f) % 1f
            val alpha = when {
                p < 0.2f -> p / 0.2f
                p > 0.7f -> (1f - p) / 0.3f
                else -> 1f
            }
            val x = size.width * (0.74f + 0.14f * p)
            val y = size.height * (0.16f - 0.16f * p)
            val fontSize = (10f + 12f * p) * (size.minDimension / 220f)
            drawText(
                measurer, "z",
                topLeft = Offset(x, y),
                style = TextStyle(color = Color.White.copy(alpha = alpha * 0.95f), fontSize = fontSize.sp, fontWeight = FontWeight.ExtraBold),
            )
        }
    }
}
