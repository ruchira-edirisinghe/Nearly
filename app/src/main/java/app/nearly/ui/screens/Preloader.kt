package app.nearly.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.nearly.R
import app.nearly.ui.components.NightBrush
import app.nearly.ui.motion.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private const val WORD = "Nearly"

/**
 * Opening animation. It starts from exactly what the system splash shows (the icon in a circle on
 * the night sky), so the hand-over is invisible, then:
 * the icon gives a little pulse while radius rings ripple out of the pin, it rises and shrinks as
 * "Nearly" writes itself in letter by letter over the maker's name, and the whole scene fades and zooms into the app.
 */
@Composable
fun Preloader(onFinished: () -> Unit) {
    val pulse = remember { Animatable(1f) }
    val rings = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            pulse.animateTo(1f, keyframes {
                durationMillis = 520
                1.08f at 200 using FastOutSlowInEasing
                0.98f at 380
            })
        }
        launch { rings.animateTo(1f, tween(1300, easing = Motion.Arrive)) }
        delay(380)
        launch { lift.animateTo(1f, tween(620, easing = Motion.Move)) }
        delay(160)
        word.animateTo(1f, tween(820, easing = Motion.Arrive))
        delay(380)
        exit.animateTo(1f, tween(380, easing = Motion.Leave))
        onFinished()
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - exit.value
                val s = 1f + 0.08f * exit.value
                scaleX = s; scaleY = s
            }
            .background(NightBrush),
        contentAlignment = Alignment.Center,
    ) {
        Stars(Modifier.fillMaxSize())
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(240.dp)
                    .graphicsLayer { translationY = -36.dp.toPx() * lift.value },
                contentAlignment = Alignment.Center,
            ) {
                // Radius rings rippling out of the icon, like the alarm circle on the map.
                Canvas(Modifier.fillMaxSize()) {
                    val base = 80.dp.toPx()
                    listOf(0f to Color(0xFFFF5268), 0.28f to Color(0xFF3FD0E0)).forEach { (lag, color) ->
                        val p = ((rings.value - lag) / (1f - lag)).coerceIn(0f, 1f)
                        if (p > 0f) {
                            drawCircle(
                                color.copy(alpha = (1f - p) * 0.9f),
                                radius = base * (1f + 0.5f * p),
                                style = Stroke((4.5f - 3f * p).dp.toPx()),
                            )
                        }
                    }
                }
                // 160 dp circle: the same size and crop the Android 12+ splash uses for the icon.
                Image(
                    painterResource(R.drawable.brand_art),
                    contentDescription = null,
                    modifier = Modifier
                        .size(160.dp)
                        .graphicsLayer {
                            val s = pulse.value * (1f - 0.25f * lift.value)
                            scaleX = s; scaleY = s
                        }
                        .clip(CircleShape),
                )
            }
            Box(Modifier.graphicsLayer { translationY = -56.dp.toPx() * lift.value }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row {
                        WORD.forEachIndexed { i, ch ->
                            // Each letter has its own slice of the timeline, so the word writes left to right.
                            val p = ((word.value * 1.6f) - i * 0.12f).coerceIn(0f, 1f)
                            Text(
                                ch.toString(),
                                style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                modifier = Modifier.graphicsLayer {
                                    alpha = p
                                    translationY = (1f - p) * 18.dp.toPx()
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Sleep through the ride",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF3FD0E0),
                        modifier = Modifier.graphicsLayer {
                            val p = ((word.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
                            alpha = p
                            translationY = (1f - p) * 10.dp.toPx()
                        },
                    )
                }
            }
        }
        // Who made it, at the foot of the screen, clear of the navigation bar.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer {
                    val p = (word.value / 0.5f).coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * 10.dp.toPx()
                },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Made by", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.7f))
            Text(AboutInfo.AUTHOR, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFF3FD0E0))
        }
    }
}

/** A quiet field of twinkling stars behind everything. */
@Composable
internal fun Stars(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "stars")
    val twinkle by t.animateFloat(0.3f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "twinkle")
    val stars = remember {
        val r = Random(11)
        List(60) { Triple(Offset(r.nextFloat(), r.nextFloat()), 0.6f + r.nextFloat() * 1.4f, r.nextInt(3)) }
    }
    Canvas(modifier) {
        stars.forEach { (pos, rad, group) ->
            val a = if (group == 0) twinkle else if (group == 1) 1.3f - twinkle else 0.5f
            drawCircle(Color.White.copy(alpha = a.coerceIn(0.15f, 1f)), rad.dp.toPx(), Offset(pos.x * size.width, pos.y * size.height))
        }
    }
}
