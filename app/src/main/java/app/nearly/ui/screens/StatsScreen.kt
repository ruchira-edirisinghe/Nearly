package app.nearly.ui.screens

import app.nearly.ui.components.Art
import app.nearly.ui.components.EmptyState
import app.nearly.ui.motion.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nearly.data.TravelMode
import app.nearly.data.TripRecord
import app.nearly.engine.Fmt
import app.nearly.engine.StatsCalc
import app.nearly.ui.components.Bar
import app.nearly.ui.components.BarChart
import app.nearly.ui.components.DonutChart
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.InfoTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.components.Slice
import app.nearly.ui.theme.Nearly
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StatsScreen(history: List<TripRecord>, contentPadding: PaddingValues) {
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val s = remember(history) { StatsCalc.compute(history, today, zone) }
    val c = Nearly.colors
    val modeColors = mapOf(
        TravelMode.TRAIN to c.primary, TravelMode.BUS to c.violet, TravelMode.CAR to c.cyan,
        TravelMode.MOTORBIKE to c.amber, TravelMode.BICYCLE to c.green, TravelMode.WALK to c.coral,
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Stats", style = MaterialTheme.typography.headlineMedium, color = c.text)

        if (s.trips == 0) {
            EmptyState(
                Art.STATS, "Your stats wake up after your first trip",
                "Time on the move, how often you arrive, and your usual times to each place.",
                Modifier.reveal(1), height = 220.dp,
            )
            return@Column
        }

        // Headline number, in the kit's "24h 50m" style.
        NearlyCard(Modifier.reveal(1).fillMaxWidth()) {
            Text("Time on the move", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
            val h = (s.totalMinutes / 60).toInt()
            val m = (s.totalMinutes % 60).roundToInt()
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$h", style = MaterialTheme.typography.displayMedium, color = c.text)
                Text("h ", style = MaterialTheme.typography.titleLarge, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp))
                Text("$m", style = MaterialTheme.typography.displayMedium, color = c.text)
                Text("m", style = MaterialTheme.typography.titleLarge, color = c.textMuted, modifier = Modifier.padding(bottom = 6.dp))
            }
            Text(
                if (s.trips == 0) "Your first trip will start the count." else "Across ${s.trips} trips and ${s.totalKm.roundToInt()} km",
                style = MaterialTheme.typography.bodySmall, color = c.textMuted,
            )
        }

        Row(Modifier.reveal(2), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoTile(Icons.Rounded.Timeline, c.primary, "${s.trips}", "Trips", Modifier.weight(1f))
            InfoTile(Icons.Rounded.CheckCircle, c.green, if (s.trips == 0) "--" else "${(s.arrived * 100.0 / s.trips).roundToInt()}%", "Arrived", Modifier.weight(1f))
        }
        Row(Modifier.reveal(3), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            InfoTile(Icons.Rounded.AlarmOn, c.coral, s.avgHeadsUpMinutes?.let { Fmt.duration(it * 60) } ?: "--", "Avg warning", Modifier.weight(1f))
            InfoTile(Icons.Rounded.Schedule, c.amber, s.longestMinutes?.let { Fmt.duration(it * 60) } ?: "--", "Longest", Modifier.weight(1f))
        }

        NearlyCard(Modifier.reveal(4).fillMaxWidth()) {
            Text("Last 7 days", style = MaterialTheme.typography.titleMedium, color = c.text)
            Text("Minutes travelled per day", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            Spacer(Modifier.height(16.dp))
            BarChart(
                s.last7.map { d ->
                    Bar(
                        label = d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        value = d.minutes.toFloat(),
                        highlight = d.date == today,
                        caption = if (d.minutes > 0) "${d.minutes.roundToInt()}" else null,
                    )
                },
            )
        }

        NearlyCard(Modifier.reveal(5).fillMaxWidth()) {
            Text("How you travel", style = MaterialTheme.typography.titleMedium, color = c.text)
            Spacer(Modifier.height(14.dp))
            DonutChart(
                slices = TravelMode.entries.map { Slice(it.label, (s.byMode[it] ?: 0).toFloat(), modeColors.getValue(it)) },
                center = "${s.trips}",
                centerLabel = "trips",
            )
        }

        NearlyCard(Modifier.reveal(6).fillMaxWidth()) {
            Text("Your places", style = MaterialTheme.typography.titleMedium, color = c.text)
            Text("Typical time to get there", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
            Spacer(Modifier.height(8.dp))
            if (s.topPlaces.isEmpty()) {
                Text("Places you arrive at show up here.", style = MaterialTheme.typography.bodyMedium, color = c.textMuted)
            }
            s.topPlaces.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Place, c.violet, size = 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${p.trips} trip${if (p.trips == 1) "" else "s"}", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                    }
                    Text(p.typicalMinutes?.let { Fmt.duration(it * 60) } ?: "--", style = MaterialTheme.typography.titleSmall, color = c.primary)
                }
            }
        }

        NearlyCard(Modifier.reveal(7).fillMaxWidth(), color = c.primary.copy(alpha = 0.10f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.Route, c.primary)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Nearly learns from finished trips: train and bus times on the plan screen use your own past trips once you have one.",
                    style = MaterialTheme.typography.bodySmall, color = c.text,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
