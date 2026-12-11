package app.nearly.alarm

import app.nearly.ui.components.WakingCommuter
import app.nearly.ui.components.rememberSkyBrush
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.graphicsLayer
import app.nearly.ui.motion.RollingText
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.rememberBreath
import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nearly.NearlyApp
import app.nearly.engine.AlarmReason
import app.nearly.engine.Fmt
import app.nearly.tracking.ActiveTrip
import app.nearly.tracking.LiveTrip
import app.nearly.tracking.TrackingService
import app.nearly.ui.components.NightBackground
import app.nearly.ui.components.SwipeUpToConfirm
import app.nearly.ui.theme.NearlyTheme

/** Full-screen alarm shown over the lock screen when you're close. */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)

        setContent {
            NearlyTheme(forceDark = true) {
                val live by ActiveTrip.state.collectAsStateWithLifecycle()
                // Trip ended (dismissed from the notification) or snoozed elsewhere: close.
                LaunchedEffect(live?.ringing) {
                    if (live == null || live?.ringing == false) finish()
                }
                live?.let { trip ->
                    AlarmScreen(
                        trip = trip,
                        snoozeMeters = NearlyApp.store.data.value.settings.snoozeMeters,
                        onSnooze = {
                            TrackingService.send(this, TrackingService.ACTION_SNOOZE)
                            finish()
                        },
                        onAwake = {
                            TrackingService.send(this, TrackingService.ACTION_DISMISS)
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AlarmScreen(trip: LiveTrip, snoozeMeters: Int, onSnooze: () -> Unit, onAwake: () -> Unit) {
    val s = trip.snapshot
    NightBackground(brush = rememberSkyBrush()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.statusBarsPadding().height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.NotificationsActive, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    when (trip.ringReason) {
                        AlarmReason.ETA_REACHED -> "ABOUT ${trip.plan.alarm.minutesBefore} MIN TO GO"
                        AlarmReason.ESTIMATED_GPS_LOST -> "GPS WEAK · ESTIMATED"
                        else -> "INSIDE ${Fmt.distance(trip.boundaryMeters).uppercase()}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Wake up! ${trip.plan.destination.name} is near",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp),
            )
            Spacer(Modifier.height(6.dp))
            val breath = rememberBreath(periodMs = 1400)
            RollingText(
                Fmt.distance(s.distanceM),
                style = MaterialTheme.typography.displayLarge, color = Color.White,
                modifier = Modifier.graphicsLayer { scaleX = 1f + 0.04f * breath; scaleY = 1f + 0.04f * breath },
            )

            // Rings ripple out from the moon like the alarm's sound waves.
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                AlarmRipples(Modifier.fillMaxSize())
                WakingCommuter(Modifier.fillMaxHeight(0.92f).aspectRatio(1f))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Arriving in", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F5EFF))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Schedule, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(Fmt.duration(s.etaSeconds), style = MaterialTheme.typography.titleMedium, color = Color.White)
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .bouncyClick(onClick = onSnooze)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(Icons.Rounded.Snooze, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Snooze ${Fmt.distance(snoozeMeters.toDouble())} closer", style = MaterialTheme.typography.labelLarge, color = Color.White)
                }
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth()) {
                SwipeUpToConfirm("Swipe up, I'm awake", onConfirm = onAwake)
            }
        }
    }
}

/** Three rings that keep growing out from the centre and fading, staggered like sound waves. */
@Composable
internal fun AlarmRipples(modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "ripples")
    val phase by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "phase")
    Canvas(modifier) {
        val maxR = size.minDimension * 0.62f
        repeat(3) { i ->
            val p = (phase + i / 3f) % 1f
            drawCircle(
                color = Color(0xFFFF5268).copy(alpha = (1f - p) * 0.45f),
                radius = maxR * (0.25f + 0.75f * p),
                style = Stroke(width = (2.5f + 3f * (1f - p)) * density),
            )
        }
    }
}
