package app.nearly.ui.screens

import app.nearly.ui.components.SleepingCommuter
import app.nearly.ui.components.rememberSkyBrush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import app.nearly.ui.motion.RollingText
import app.nearly.ui.motion.rememberBreath
import app.nearly.ui.motion.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.nearly.engine.Fmt
import app.nearly.tracking.LiveTrip
import app.nearly.ui.components.InfoTile
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.components.ProgressRing
import app.nearly.ui.components.SectionTitle
import app.nearly.ui.theme.Nearly
import java.text.DateFormat
import java.util.Date

/** The "sleep now" screen while a trip is running. */
@Composable
fun LiveTripScreen(trip: LiveTrip, onEnd: () -> Unit, mapSlot: (@Composable () -> Unit)? = null) {
    val s = trip.snapshot
    val context = LocalContext.current
    var confirmEnd by remember { mutableStateOf(false) }
    val timeFmt = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }

    Box(Modifier.fillMaxSize().background(Nearly.colors.bg)) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            // Room for the action bar pinned at the bottom.
            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Hero: night sky card with the big distance, like the kit's bedtime screen.
        Column(
            Modifier
                .reveal(0)
                .fillMaxWidth()
                .clip(RoundedCornerShape(32.dp))
                .background(rememberSkyBrush())
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Bedtime, null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "RINGS AT ${Fmt.distance(trip.boundaryMeters).uppercase()}",
                    style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (s.distanceM == null) "Sleep well" else "Sleep well, we'll wake you",
                style = MaterialTheme.typography.titleLarge, color = Color.White,
            )
            Spacer(Modifier.height(16.dp))
            // The ring breathes slowly while Nearly listens, like someone asleep.
            val breath = rememberBreath()
            Box(contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(270.dp)) {
                    val r = size.minDimension / 2 * (0.86f + 0.10f * breath)
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0xFF3E6BFF).copy(alpha = 0.18f + 0.16f * breath), Color.Transparent), center, r),
                        r,
                    )
                }
                ProgressRing(
                    s.progress,
                    Modifier.size(230.dp),
                    track = Color.White.copy(alpha = 0.10f),
                ) {
                    SleepingCommuter(
                        Modifier
                            .fillMaxSize()
                            .padding(18.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .padding(top = 14.dp),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            RollingText(
                if (s.distanceM == null) "Finding you…" else Fmt.distance(s.distanceM),
                style = MaterialTheme.typography.displayMedium, color = Color.White,
            )
            Text(
                "to ${trip.plan.destination.name}" + if (s.estimated) " (estimated)" else "",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f),
            )
        }

        TripWarnings(trip)

        mapSlot?.let {
            Box(Modifier.reveal(1).fillMaxWidth().aspectRatio(1.4f).clip(RoundedCornerShape(24.dp))) { it() }
        }

        SectionTitle("More info", Modifier.reveal(2))
        Row(Modifier.reveal(3), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoTile(Icons.Rounded.Schedule, Nearly.colors.primary, Fmt.duration(s.etaSeconds), "Time left", Modifier.weight(1f))
            InfoTile(Icons.Rounded.Speed, Nearly.colors.cyan, if (s.speedMps > 0.5) Fmt.speedKmh(s.speedMps) else "Stopped", "Speed", Modifier.weight(1f))
        }
        Row(Modifier.reveal(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoTile(Icons.Rounded.Route, Nearly.colors.violet, Fmt.distance(s.travelledM), "Travelled", Modifier.weight(1f))
            InfoTile(
                Icons.Rounded.NotificationsActive, Nearly.colors.amber,
                s.etaSeconds?.let { timeFmt.format(Date(System.currentTimeMillis() + (it * 1000).toLong())) } ?: "--",
                "Arrive about", Modifier.weight(1f),
            )
        }
        Row(Modifier.reveal(5), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoTile(Icons.Rounded.Bedtime, Nearly.colors.green, timeFmt.format(Date(trip.startedAt)), "Started", Modifier.weight(1f))
            InfoTile(
                if (s.gpsLost) Icons.Rounded.GpsOff else Icons.Rounded.GpsFixed,
                if (s.gpsLost) Nearly.colors.coral else Nearly.colors.green,
                when {
                    s.gpsLost -> "Lost"
                    s.accuracyM == null -> "Searching"
                    else -> "±${s.accuracyM.toInt()} m"
                },
                "GPS", Modifier.weight(1f),
            )
        }
        Text(
            "You can lock your phone. Keep it charged above 15% for longer trips.",
            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }

    TripActionBar(
        onShare = { shareEta(context, trip) },
        onEnd = { confirmEnd = true },
        modifier = Modifier.align(Alignment.BottomCenter),
    )
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this trip?") },
            text = { Text("The alarm for ${trip.plan.destination.name} won't ring.") },
            confirmButton = { TextButton(onClick = { confirmEnd = false; onEnd() }) { Text("End trip", color = Nearly.colors.coral) } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } },
            containerColor = Nearly.colors.surface,
        )
    }
}

/**
 * Share ETA and End trip, always within thumb's reach: a floating bar pinned to the bottom like
 * the tab bar, with the page fading out underneath it. Slides up into place when the trip opens.
 */
@Composable
private fun TripActionBar(onShare: () -> Unit, onEnd: () -> Unit, modifier: Modifier = Modifier) {
    val c = Nearly.colors
    Box(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, c.bg.copy(alpha = 0.92f), c.bg), startY = 0f, endY = 80f))
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
            .reveal(2, rise = 60),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(18.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.2f))
                .clip(RoundedCornerShape(24.dp))
                .background(c.surface)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PrimaryButton("Share ETA", onClick = onShare, icon = Icons.Rounded.Share, modifier = Modifier.weight(1f))
            PrimaryButton("End trip", onClick = onEnd, icon = Icons.Rounded.Stop, color = c.coral, modifier = Modifier.weight(1f))
        }
    }
}
