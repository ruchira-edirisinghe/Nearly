package app.nearly.ui.screens

import app.nearly.ui.components.SleepingCommuter
import app.nearly.ui.components.Art
import app.nearly.ui.components.EmptyState
import app.nearly.ui.motion.RollingText
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.reveal
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ChevronRight
import app.nearly.data.ClockAlarm
import app.nearly.clock.ClockMath
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nearly.data.Favorite
import app.nearly.data.Place
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import app.nearly.engine.Fmt
import app.nearly.engine.Geo
import app.nearly.engine.StatsCalc
import app.nearly.engine.Suggest
import app.nearly.engine.Suggestion
import app.nearly.tracking.LiveTrip
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.components.SectionTitle
import app.nearly.ui.theme.Nearly
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun HomeScreen(
    live: LiveTrip?,
    favorites: List<Favorite>,
    history: List<TripRecord>,
    contentPadding: PaddingValues,
    onPlan: (Place?) -> Unit,
    onOpenTrip: () -> Unit,
    onSeeAllTrips: () -> Unit,
    clockAlarms: List<ClockAlarm> = emptyList(),
    onOpenAlarms: () -> Unit = {},
    onSaveFavorite: (Favorite) -> Unit = {},
    onDeleteFavorite: (Favorite) -> Unit = {},
    name: String = "",
) {
    var editing by remember { mutableStateOf<Favorite?>(null) }
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val greeting = when (LocalTime.now(zone).hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val recent = history.filter { it.outcome != TripOutcome.IN_PROGRESS }.take(4)

    Column(
        Modifier
            .fillMaxSize()
            .background(Nearly.colors.bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column(Modifier.reveal(0)) {
            Text(if (name.isBlank()) greeting else "$greeting, ${name.trim()}", style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.textMuted)
            Text(if (live != null) "Rest easy, we're watching" else "Where to next?", style = MaterialTheme.typography.headlineMedium, color = Nearly.colors.text)
        }

        Box(Modifier.reveal(1)) { HeroCard(live, onPlan = { onPlan(null) }, onOpenTrip = onOpenTrip) }

        val usual = remember(history) { Suggest.usual(history, LocalDateTime.now(zone), zone) }
        if (live == null && usual != null) {
            Box(Modifier.reveal(2)) { UsualCard(usual) { onPlan(Place(usual.name, usual.point)) } }
        }

        Box(Modifier.reveal(2)) { AlarmClockCard(clockAlarms, onOpenAlarms) }

        Box(Modifier.reveal(3)) { WeekStrip(today, history, zone) }

        SectionTitle("Saved places", Modifier.reveal(3))
        if (favorites.isEmpty()) {
            EmptyState(
                Art.PLACES, "No saved places yet",
                "Tap the star on a place to keep it here. Home, work, your usual station.",
                Modifier.reveal(4), height = 150.dp,
            )
        } else {
            LazyRow(Modifier.reveal(4), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(favorites, key = { it.id }) { f ->
                    val usual = history.filter { it.outcome == TripOutcome.ARRIVED && Geo.distance(it.destination, f.place.point) < 1500 }
                        .mapNotNull(StatsCalc::durationMinutes).sorted().let { it.getOrNull(it.size / 2) }
                    NearlyCard(Modifier.animateItem().width(170.dp), onClick = { onPlan(f.place) }) {
                        Row(verticalAlignment = Alignment.Top) {
                            PlaceBadge(f)
                            Spacer(Modifier.weight(1f))
                            Icon(
                                Icons.Rounded.MoreHoriz, "Edit ${f.place.name}", tint = Nearly.colors.textMuted,
                                modifier = Modifier.clip(CircleShape).clickable { editing = f }.padding(4.dp).size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(f.place.name, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(f.defaultMode.label, usual?.let { "~" + Fmt.duration(it * 60) }).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
                        )
                    }
                }
            }
        }

        SectionTitle("Recent trips", Modifier.reveal(5), action = if (history.isNotEmpty()) "See all" else null, onAction = onSeeAllTrips)
        if (recent.isEmpty()) {
            EmptyState(
                Art.TRIPS, "No trips yet",
                "Pin a stop and take a nap. Your trips, times and distances show up here.",
                Modifier.reveal(6),
            )
        } else {
            recent.forEachIndexed { i, r ->
                Box(Modifier.reveal(6 + i)) { RecentRow(r, today, zone) { onPlan(Place(r.destinationName, r.destination)) } }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    editing?.let { f ->
        PlaceEditorSheet(
            fav = f,
            onDismiss = { editing = null },
            onSave = { onSaveFavorite(it); editing = null },
            onDelete = { onDeleteFavorite(it); editing = null },
        )
    }
}

@Composable
private fun HeroCard(live: LiveTrip?, onPlan: () -> Unit, onOpenTrip: () -> Unit) {
    val c = Nearly.colors
    Row(
        Modifier
            .fillMaxWidth()
            .bouncyClick(pressed = 0.97f, onClick = if (live != null) onOpenTrip else onPlan)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(c.primary, Color(0xFF4E7BFF), c.violet)))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (live != null) {
                Text("Waking you near", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
                Text(live.plan.destination.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                RollingText(Fmt.distance(live.snapshot.distanceM), style = MaterialTheme.typography.displaySmall, color = Color.White)
                Text("ETA ${Fmt.duration(live.snapshot.etaSeconds)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            } else {
                Text("Sleep through the ride", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.height(4.dp))
                Text("Pin your stop. Nearly wakes you before you get there.", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f))
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(Color.White).padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (live != null) "Open trip" else "Plan a trip", style = MaterialTheme.typography.labelLarge, color = c.primary)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.ArrowForward, null, tint = c.primary, modifier = Modifier.size(16.dp))
            }
        }
        Box(Modifier.size(120.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.10f))) {
            SleepingCommuter(Modifier.fillMaxSize().padding(top = 8.dp))
        }
    }
}

/** "Your usual around now": one tap to plan the trip you take most at this time of day. */
@Composable
private fun UsualCard(s: Suggestion, onGo: () -> Unit) {
    val c = Nearly.colors
    NearlyCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = onGo) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(s.mode.icon(), c.violet)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Your usual around now", style = MaterialTheme.typography.labelMedium, color = c.violet)
                Text(s.name, style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(s.mode.label, s.typicalMinutes?.let { "~" + Fmt.duration(it * 60) }, "${s.times} trips").joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = c.textMuted,
                )
            }
            Row(
                Modifier.clip(RoundedCornerShape(12.dp)).background(c.violet).padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Go", style = MaterialTheme.typography.labelLarge, color = Color.White)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Rounded.ArrowForward, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Alarm clock shortcut: the next time alarm, or an invitation to set one. */
@Composable
private fun AlarmClockCard(alarms: List<ClockAlarm>, onOpen: () -> Unit) {
    val c = Nearly.colors
    val context = androidx.compose.ui.platform.LocalContext.current
    val is24 = remember { android.text.format.DateFormat.is24HourFormat(context) }
    val now = LocalDateTime.now()
    val next = ClockMath.soonest(alarms, now)
    NearlyCard(Modifier.fillMaxWidth(), padding = 14.dp, onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Alarm, c.amber)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Alarm clock", style = MaterialTheme.typography.labelMedium, color = c.amber)
                if (next != null) {
                    val (a, at) = next
                    val (t, ap) = clockParts(at.hour, at.minute, is24)
                    val day = if (at.toLocalDate() == now.toLocalDate()) "Today" else if (at.toLocalDate() == now.toLocalDate().plusDays(1)) "Tomorrow"
                        else at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    Text("$day $t $ap".trim() + (a.label.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.titleSmall, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ClockMath.ringsIn(now, at), style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                } else {
                    Text("Set an alarm for a time", style = MaterialTheme.typography.titleSmall, color = c.text)
                    Text("For mornings that don't start on a train", style = MaterialTheme.typography.bodySmall, color = c.textMuted)
                }
            }
            Icon(Icons.Rounded.ChevronRight, null, tint = c.textMuted)
        }
    }
}

/** "This week" strip in the kit's day-chip style; dots mark days with trips. */
@Composable
private fun WeekStrip(today: LocalDate, history: List<TripRecord>, zone: ZoneId) {
    val days = (3 downTo -3).map { today.minusDays(it.toLong()) }
    val tripDays = history.map { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }.toSet()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        days.forEach { d ->
            val isToday = d == today
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isToday) Nearly.colors.coral else Nearly.colors.surface)
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isToday) Color.White.copy(alpha = 0.85f) else Nearly.colors.textMuted,
                )
                Text("${d.dayOfMonth}", style = MaterialTheme.typography.titleMedium, color = if (isToday) Color.White else Nearly.colors.text)
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                d !in tripDays -> Color.Transparent
                                isToday -> Color.White
                                else -> Nearly.colors.primary
                            },
                        ),
                )
            }
        }
    }
}

@Composable
fun RecentRow(r: TripRecord, today: LocalDate, zone: ZoneId, onAgain: () -> Unit) {
    val date = Instant.ofEpochMilli(r.startedAt).atZone(zone).toLocalDate()
    val day = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " ${date.dayOfMonth}"
    }
    NearlyCard(Modifier.fillMaxWidth(), padding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(r.mode.icon(), if (r.outcome == TripOutcome.ARRIVED) Nearly.colors.primary else Nearly.colors.textMuted)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.destinationName, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(day, StatsCalc.durationMinutes(r)?.let { Fmt.duration(it * 60) }, if (r.outcome == TripOutcome.CANCELLED) "Ended early" else null)
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
                )
            }
            Row(
                Modifier.bouncyClick(pressed = 0.9f, onClick = onAgain).clip(RoundedCornerShape(12.dp)).background(Nearly.colors.surfaceHigh)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Replay, null, tint = Nearly.colors.primary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Again", style = MaterialTheme.typography.labelMedium, color = Nearly.colors.primary)
            }
        }
    }
}
