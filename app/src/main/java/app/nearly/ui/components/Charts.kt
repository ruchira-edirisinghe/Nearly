package app.nearly.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.nearly.ui.theme.Nearly

data class Bar(val label: String, val value: Float, val highlight: Boolean = false, val caption: String? = null)

/** Rounded vertical bars, highlighted bar in the primary colour, like the kit's stats charts. */
@Composable
fun BarChart(bars: List<Bar>, modifier: Modifier = Modifier, height: Dp = 150.dp) {
    val max = (bars.maxOfOrNull { it.value } ?: 0f).coerceAtLeast(1f)
    val grow = remember { Animatable(0f) }
    LaunchedEffect(bars) {
        grow.snapTo(0f)
        grow.animateTo(1f, tween(700))
    }
    val c = Nearly.colors
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(height), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            bars.forEach { b ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    b.caption?.takeIf { b.value > 0 }?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = if (b.highlight) c.primary else c.textMuted, maxLines = 1)
                        Spacer(Modifier.height(4.dp))
                    }
                    Canvas(Modifier.width(22.dp).height(height - 22.dp)) {
                        val r = CornerRadius(size.width / 2, size.width / 2)
                        drawRoundRect(c.surfaceHigh, cornerRadius = r)
                        val h = size.height * (b.value / max) * grow.value
                        if (b.value > 0) {
                            val barH = h.coerceAtLeast(size.width)
                            drawRoundRect(
                                if (b.highlight) c.primary else c.primary.copy(alpha = 0.35f),
                                topLeft = Offset(0f, size.height - barH),
                                size = Size(size.width, barH),
                                cornerRadius = r,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            bars.forEach { b ->
                Text(
                    b.label, Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (b.highlight) c.text else c.textMuted,
                )
            }
        }
    }
}

data class Slice(val label: String, val value: Float, val color: Color)

/** Donut with a legend, for the share of trips per travel mode. */
@Composable
fun DonutChart(slices: List<Slice>, center: String, centerLabel: String, modifier: Modifier = Modifier) {
    val total = slices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.0001f)
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(slices) { sweep.snapTo(0f); sweep.animateTo(1f, tween(800)) }
    val track = Nearly.colors.surfaceHigh
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(120.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 16.dp.toPx()
                val inset = stroke / 2
                val arc = Size(size.width - stroke, size.height - stroke)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
                var start = -90f
                slices.filter { it.value > 0 }.forEach { s ->
                    val angle = 360f * (s.value / total) * sweep.value
                    drawArc(s.color, start, (angle - 3f).coerceAtLeast(0.5f), false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
                    start += angle
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(center, style = MaterialTheme.typography.headlineSmall, color = Nearly.colors.text)
                Text(centerLabel, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
            }
        }
        Spacer(Modifier.width(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.filter { it.value > 0 }.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(s.color))
                    Spacer(Modifier.width(8.dp))
                    Text(s.label, style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.text, modifier = Modifier.width(70.dp))
                    Text("${s.value.toInt()}", style = MaterialTheme.typography.titleSmall, color = Nearly.colors.textMuted)
                }
            }
        }
    }
}
