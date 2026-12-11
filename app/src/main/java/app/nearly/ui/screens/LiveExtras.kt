package app.nearly.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.BatteryManager
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.nearly.engine.Fmt
import app.nearly.tracking.LiveTrip
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.theme.Nearly
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** Warnings that would stop the alarm from waking you: alarm volume off, battery low. */
@Composable
fun TripWarnings(trip: LiveTrip) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    var volume by remember { mutableIntStateOf(audio.getStreamVolume(AudioManager.STREAM_ALARM)) }
    var battery by remember { mutableStateOf(batteryPercent(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            volume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
            battery = batteryPercent(context)
        }
    }
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)

    if (volume <= max / 5) {
        WarningCard(
            Icons.Rounded.VolumeOff,
            if (volume == 0) "Alarm volume is off" else "Alarm volume is very low",
            "Tap to turn it up so the alarm can wake you.",
        ) {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, (max * 0.8).toInt().coerceAtLeast(1), AudioManager.FLAG_SHOW_UI) }
            volume = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        }
    }
    val eta = trip.snapshot.etaSeconds
    if (battery != null && battery!! <= 15 && !isCharging(context)) {
        WarningCard(
            Icons.Rounded.BatteryAlert,
            "Battery at ${battery}%",
            if (eta != null && eta > 45 * 60) "The trip has ${Fmt.duration(eta)} to go. Plug in if you can." else "Plug in if you can, so tracking doesn't stop.",
            null,
        )
    }
}

@Composable
private fun WarningCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, body: String, onClick: (() -> Unit)?) {
    NearlyCard(Modifier.fillMaxWidth(), color = Nearly.colors.coral.copy(alpha = 0.12f), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon, Nearly.colors.coral)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
                Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
            }
        }
    }
}

private fun batteryPercent(context: Context): Int? =
    context.getSystemService(BatteryManager::class.java)?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }

private fun isCharging(context: Context): Boolean =
    context.getSystemService(BatteryManager::class.java)?.isCharging == true

/** Opens the share sheet with where you're heading, how far, and when you'll arrive. */
fun shareEta(context: Context, trip: LiveTrip) {
    val s = trip.snapshot
    val dest = trip.plan.destination
    val arrive = s.etaSeconds?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(System.currentTimeMillis() + (it * 1000).toLong())) }
    val here = trip.position
    val text = buildString {
        append("On my way to ${dest.name} by ${trip.plan.mode.label.lowercase()}")
        s.distanceM?.let { append(", ${Fmt.distance(it)} to go") }
        if (arrive != null) append(". Should arrive around $arrive (${Fmt.duration(s.etaSeconds)})")
        append('.')
        if (here != null) append(String.format(Locale.US, "\nI'm here: https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=14/%.5f/%.5f", here.lat, here.lng, here.lat, here.lng))
    }
    context.startActivity(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share ETA")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
