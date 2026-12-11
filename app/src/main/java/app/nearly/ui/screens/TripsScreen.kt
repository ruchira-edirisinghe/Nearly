package app.nearly.ui.screens

import app.nearly.ui.components.Art
import app.nearly.ui.components.EmptyState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.Box
import app.nearly.ui.motion.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.launch
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nearly.data.Place
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import app.nearly.engine.Fmt
import app.nearly.engine.StatsCalc
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.theme.Nearly
import java.text.DateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date

@Composable
fun TripsScreen(
    history: List<TripRecord>,
    contentPadding: PaddingValues,
    onAgain: (Place) -> Unit,
    onDelete: (String) -> Unit,
    onRestore: (TripRecord) -> Unit = {},
) {
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val done = history.filter { it.outcome != TripOutcome.IN_PROGRESS }
    var query by rememberSaveable { mutableStateOf("") }
    val shownTrips = if (query.isBlank()) done else done.filter { it.destinationName.contains(query.trim(), ignoreCase = true) }
    val groups = shownTrips.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
    val dayFmt = remember { DateTimeFormatter.ofPattern("EEE d MMM") }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // Deleting is instant; the snackbar's Undo puts the trip back.
    fun delete(r: TripRecord) {
        onDelete(r.id)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val res = snackbar.showSnackbar("Deleted ${r.destinationName}", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (res == SnackbarResult.ActionPerformed) onRestore(r)
        }
    }

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize().background(Nearly.colors.bg).statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 20.dp, end = 20.dp, top = 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Trips", style = MaterialTheme.typography.headlineMedium, color = Nearly.colors.text)
            Text(
                "${done.size} trips · ${Fmt.duration(done.sumOf { StatsCalc.durationMinutes(it) ?: 0.0 } * 60)} on the move",
                style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.textMuted,
            )
        }
        if (done.size >= 5) {
            item(key = "search") {
                SearchField(query, { query = it }, Modifier.reveal(1))
            }
        }
        if (done.isNotEmpty() && shownTrips.isEmpty()) {
            item(key = "none") {
                Text(
                    "No trips to \"${query.trim()}\" yet.",
                    style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.textMuted,
                    modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }
        if (done.isEmpty()) {
            item {
                EmptyState(
                    Art.TRIPS, "Nothing here yet",
                    "Finished trips are listed here with their time, distance and when the alarm rang.",
                    Modifier.reveal(1), height = 220.dp,
                )
            }
        }
        var shown = 0
        groups.forEach { (date, trips) ->
            val headerIndex = shown++
            item(key = "h-$date") {
                Text(
                    when (date) {
                        today -> "Today"
                        today.minusDays(1) -> "Yesterday"
                        else -> date.format(dayFmt)
                    },
                    style = MaterialTheme.typography.labelLarge, color = Nearly.colors.textMuted,
                    modifier = Modifier.animateItem().reveal(minOf(headerIndex, 8)).padding(top = 8.dp),
                )
            }
            val first = shown
            shown += trips.size
            itemsIndexed(trips, key = { _, r -> r.id }) { i, r ->
                // Deleting a trip slides the rest up instead of jumping.
                Box(Modifier.animateItem().reveal(minOf(first + i, 8))) {
                    TripCard(r, onAgain = { onAgain(Place(r.destinationName, r.destination)) }, onDelete = { delete(r) })
                }
            }
        }
    }

    SnackbarHost(
        snackbar,
        Modifier.align(Alignment.BottomCenter).padding(bottom = contentPadding.calculateBottomPadding()),
    ) { data ->
        Snackbar(
            data,
            shape = RoundedCornerShape(16.dp),
            containerColor = Nearly.colors.text,
            contentColor = Nearly.colors.bg,
            actionColor = Nearly.colors.primary,
        )
    }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = Nearly.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.surface).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = c.textMuted)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search your trips", style = MaterialTheme.typography.bodyLarge, color = c.textMuted)
            BasicTextField(
                query, onQuery, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (query.isNotEmpty()) {
            Icon(
                Icons.Rounded.Close, "Clear", tint = c.textMuted,
                modifier = Modifier.clip(CircleShape).clickable { onQuery("") }.padding(2.dp),
            )
        }
    }
}

@Composable
private fun TripCard(r: TripRecord, onAgain: () -> Unit, onDelete: () -> Unit) {
    val timeFmt = remember { DateFormat.getTimeInstance(DateFormat.SHORT) }
    val arrived = r.outcome == TripOutcome.ARRIVED
    val minutes = StatsCalc.durationMinutes(r)
    NearlyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(r.mode.icon(), if (arrived) Nearly.colors.primary else Nearly.colors.textMuted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.destinationName, style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    timeFmt.format(Date(r.startedAt)) + (r.endedAt?.let { " – " + timeFmt.format(Date(it)) } ?: ""),
                    style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
                )
            }
            Badge(if (arrived) "Arrived" else "Ended early", if (arrived) Nearly.colors.green else Nearly.colors.amber)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Metric("Time", Fmt.duration(minutes?.times(60)), Modifier.weight(1f))
            Metric("Travelled", Fmt.distance(r.travelledMeters), Modifier.weight(1f))
            Metric(
                "Avg speed",
                minutes?.takeIf { it > 0.5 && r.travelledMeters > 100 }?.let { Fmt.speedKmh(r.travelledMeters / (it * 60)) } ?: "--",
                Modifier.weight(1f),
            )
        }
        val alarmAt = r.alarmAt
        val end = r.endedAt
        if (alarmAt != null && end != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                "Alarm rang at ${Fmt.distance(r.radiusMeters.toDouble())}, ${Fmt.duration((end - alarmAt) / 1000.0)} before you ended the trip.",
                style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallAction(Icons.Rounded.Replay, "Go again", Nearly.colors.primary, onAgain)
            SmallAction(Icons.Rounded.DeleteOutline, "Delete", Nearly.colors.textMuted, onDelete)
        }
    }
}

@Composable
private fun Metric(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Nearly.colors.surfaceHigh).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(value, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted, maxLines = 1)
    }
}

@Composable
private fun Badge(text: String, color: Color) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = Modifier.clip(CircleShape).background(color.copy(alpha = 0.14f)).padding(horizontal = 10.dp, vertical = 5.dp),
    )
}

@Composable
private fun SmallAction(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(end = 4.dp))
        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}
