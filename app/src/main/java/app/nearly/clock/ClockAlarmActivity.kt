package app.nearly.clock

import android.app.KeyguardManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nearly.alarm.AlarmRipples
import app.nearly.ui.components.NightBackground
import app.nearly.ui.components.SwipeUpToConfirm
import app.nearly.ui.components.WakingCommuter
import app.nearly.ui.components.rememberSkyBrush
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.rememberBreath
import app.nearly.ui.theme.NearlyTheme

/** Full-screen alarm clock, shown over the lock screen while [ClockAlarmService] rings. */
class ClockAlarmActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)
        setContent {
            NearlyTheme(forceDark = true) {
                val ringing by ClockAlarmService.current.collectAsStateWithLifecycle()
                LaunchedEffect(ringing) { if (ringing == null) finish() }
                ringing?.let { r ->
                    ClockAlarmScreen(
                        r,
                        onSnooze = { ClockAlarmService.send(this, ClockAlarmService.ACTION_SNOOZE); finish() },
                        onStop = { ClockAlarmService.send(this, ClockAlarmService.ACTION_STOP); finish() },
                    )
                }
            }
        }
    }
}

@Composable
fun ClockAlarmScreen(r: ClockRinging, onSnooze: () -> Unit, onStop: () -> Unit) {
    NightBackground(brush = rememberSkyBrush()) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.statusBarsPadding().height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Alarm, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    ClockMath.repeatLabel(r.alarm.days).uppercase() + " ALARM",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(8.dp))
            val breath = rememberBreath(periodMs = 1400)
            Text(
                r.timeText,
                style = MaterialTheme.typography.displayLarge, color = Color.White,
                modifier = Modifier.graphicsLayer { scaleX = 1f + 0.04f * breath; scaleY = 1f + 0.04f * breath },
            )
            Text(
                r.alarm.label.ifBlank { "Time to get up" },
                style = MaterialTheme.typography.headlineSmall, color = Color.White,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp),
            )

            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                AlarmRipples(Modifier.fillMaxSize())
                WakingCommuter(Modifier.fillMaxHeight(0.92f).aspectRatio(1f))
            }

            Row(
                Modifier.bouncyClick(onClick = onSnooze).clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 18.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Snooze, null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Snooze ${ClockScheduler.SNOOZE_MINUTES} min", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth()) { SwipeUpToConfirm("Swipe up to stop the alarm", onConfirm = onStop) }
        }
    }
}
