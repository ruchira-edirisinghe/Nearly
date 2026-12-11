package app.nearly.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.text.format.DateFormat as AndroidDateFormat
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlarmAdd
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.nearly.clock.ClockMath
import app.nearly.clock.ClockScheduler
import app.nearly.data.ClockAlarm
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.motion.bouncyClick
import app.nearly.ui.motion.reveal
import app.nearly.ui.theme.Nearly
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import java.util.UUID

/** "6:30" plus "AM"/"PM", or "18:30" with nothing, following the phone's 12/24-hour setting. */
fun clockParts(hour: Int, minute: Int, is24: Boolean): Pair<String, String> =
    if (is24) "%02d:%02d".format(hour, minute) to ""
    else "%d:%02d".format(if (hour % 12 == 0) 12 else hour % 12, minute) to (if (hour < 12) "AM" else "PM")

/** The alarm clock: a list of time alarms, each on or off, with a sheet to add or edit one. */
@Composable
fun AlarmsScreen(
    alarms: List<ClockAlarm>,
    onBack: () -> Unit,
    onSave: (ClockAlarm) -> Unit,
    onDelete: (ClockAlarm) -> Unit,
) {
    val c = Nearly.colors
    val context = LocalContext.current
    val is24 = remember { AndroidDateFormat.is24HourFormat(context) }
    var editing by remember { mutableStateOf<ClockAlarm?>(null) }
    // Ticks each minute so "Rings in…" stays right while the screen is open.
    val now by produceState(LocalDateTime.now()) { while (true) { delay(30_000); value = LocalDateTime.now() } }
    var canSchedule by remember { mutableStateOf(ClockScheduler.canSchedule(context)) }
    LaunchedEffect(Unit) { while (true) { delay(3_000); canSchedule = ClockScheduler.canSchedule(context) } }

    fun saved(a: ClockAlarm) {
        onSave(a)
        if (a.enabled) Toast.makeText(context, ClockMath.ringsIn(LocalDateTime.now(), ClockMath.next(a, LocalDateTime.now())), Toast.LENGTH_SHORT).show()
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton(Icons.Rounded.ArrowBack, "Back", onClick = onBack)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Alarms", style = MaterialTheme.typography.headlineMedium, color = c.text)
                        val next = ClockMath.soonest(alarms, now)
                        Text(
                            next?.let { (_, at) ->
                                val day = at.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                                val (t, ap) = clockParts(at.hour, at.minute, is24)
                                "Next: $day $t $ap".trim() + " · " + ClockMath.ringsIn(now, at).replaceFirstChar { it.lowercase() }
                            } ?: "A plain alarm clock, for when you're not on the move",
                            style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
                        )
                    }
                }
            }
            if (!canSchedule) {
                item {
                    NearlyCard(Modifier.fillMaxWidth(), color = c.amber.copy(alpha = 0.14f), onClick = {
                        if (Build.VERSION.SDK_INT >= 31) runCatching {
                            context.startActivity(
                                Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")),
                            )
                        }
                    }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Icon(Icons.Rounded.WarningAmber, null, tint = c.amber)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Allow \"Alarms & reminders\" so alarms ring exactly on time. Tap to open the setting.",
                                style = MaterialTheme.typography.bodyMedium, color = c.text,
                            )
                        }
                    }
                }
            }
            if (alarms.isEmpty()) {
                item {
                    NearlyCard(Modifier.fillMaxWidth().reveal(1)) {
                        Text("No alarms yet", style = MaterialTheme.typography.titleMedium, color = c.text)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Set one for a time, once or on the days you choose. It uses the same sound, voice and swipe-to-stop as the trip alarm.",
                            style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
                        )
                    }
                }
            }
            items(alarms.sortedBy { it.hour * 60 + it.minute }, key = { it.id }) { a ->
                AlarmRow(a, is24, now, Modifier.animateItem(), onClick = { editing = a }) { on -> saved(a.copy(enabled = on)) }
            }
        }

        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.bg.copy(alpha = 0.92f), c.bg), startY = 0f, endY = 80f))
                .navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 12.dp),
        ) {
            PrimaryButton(
                "New alarm", icon = Icons.Rounded.AlarmAdd, modifier = Modifier.fillMaxWidth(),
                onClick = { editing = ClockAlarm(UUID.randomUUID().toString(), 7, 0, listOf(1, 2, 3, 4, 5)) },
            )
        }
    }

    editing?.let { a ->
        AlarmEditorSheet(
            alarm = a, isNew = alarms.none { it.id == a.id }, is24 = is24,
            onDismiss = { editing = null },
            onSave = { saved(it.copy(enabled = true)); editing = null },
            onDelete = { onDelete(it); editing = null },
        )
    }
}

@Composable
private fun AlarmRow(a: ClockAlarm, is24: Boolean, now: LocalDateTime, modifier: Modifier, onClick: () -> Unit, onToggle: (Boolean) -> Unit) {
    val c = Nearly.colors
    val (time, ampm) = clockParts(a.hour, a.minute, is24)
    NearlyCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(time, fontSize = 40.sp, fontWeight = FontWeight.Bold, color = if (a.enabled) c.text else c.textMuted)
                    if (ampm.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Text(ampm, style = MaterialTheme.typography.titleMedium, color = c.textMuted, modifier = Modifier.padding(bottom = 7.dp))
                    }
                }
                Text(
                    listOfNotNull(a.label.takeIf { it.isNotBlank() }, ClockMath.repeatLabel(a.days)).joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium, color = c.textMuted,
                )
                if (a.enabled) {
                    Text(ClockMath.ringsIn(now, ClockMath.next(a, now)), style = MaterialTheme.typography.labelMedium, color = c.primary)
                }
            }
            Switch(
                checked = a.enabled, onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = c.primary, uncheckedTrackColor = c.surfaceHigh,
                    uncheckedBorderColor = c.outline, uncheckedThumbColor = c.textMuted,
                ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlarmEditorSheet(
    alarm: ClockAlarm,
    isNew: Boolean,
    is24: Boolean,
    onDismiss: () -> Unit,
    onSave: (ClockAlarm) -> Unit,
    onDelete: (ClockAlarm) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Nearly.colors.bg,
    ) { AlarmEditor(alarm, isNew, is24, onSave, onDelete) }
}

/** Time wheel, repeat days and a label. Separate from the sheet so it can be rendered. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmEditor(alarm: ClockAlarm, isNew: Boolean, is24: Boolean, onSave: (ClockAlarm) -> Unit, onDelete: (ClockAlarm) -> Unit) {
    val c = Nearly.colors
    val time = rememberTimePickerState(alarm.hour, alarm.minute, is24)
    var days by remember { mutableStateOf(alarm.days.toSet()) }
    var label by remember { mutableStateOf(alarm.label) }
    val draft = alarm.copy(hour = time.hour, minute = time.minute, days = days.sorted(), label = label.trim())
    val now = LocalDateTime.now()

    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()
            .padding(horizontal = 20.dp).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(if (isNew) "New alarm" else "Edit alarm", style = MaterialTheme.typography.titleLarge, color = c.text, modifier = Modifier.fillMaxWidth())
        TimePicker(
            state = time,
            colors = TimePickerDefaults.colors(
                clockDialColor = c.surface,
                selectorColor = c.primary,
                containerColor = c.bg,
                clockDialSelectedContentColor = Color.White,
                clockDialUnselectedContentColor = c.text,
                periodSelectorBorderColor = c.outline,
                periodSelectorSelectedContainerColor = c.primary.copy(alpha = 0.18f),
                periodSelectorSelectedContentColor = c.primary,
                periodSelectorUnselectedContentColor = c.textMuted,
                timeSelectorSelectedContainerColor = c.primary.copy(alpha = 0.18f),
                timeSelectorUnselectedContainerColor = c.surface,
                timeSelectorSelectedContentColor = c.primary,
                timeSelectorUnselectedContentColor = c.text,
            ),
        )

        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Repeat · ${ClockMath.repeatLabel(days.toList())}", style = MaterialTheme.typography.labelLarge, color = c.textMuted)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..7).forEach { d ->
                    val on = d in days
                    Box(
                        Modifier.size(42.dp).bouncyClick(pressed = 0.88f) { days = if (on) days - d else days + d }
                            .clip(CircleShape).background(if (on) c.primary else c.surface)
                            .border(1.dp, if (on) Color.Transparent else c.outline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            ClockMath.DAY_SHORT[d - 1].take(1), style = MaterialTheme.typography.labelLarge,
                            color = if (on) Color.White else c.text,
                        )
                    }
                }
            }
        }

        NearlyField(label, { label = it.take(40) }, "Label", placeholder = "Work, gym, catch the 6:10…")

        Text(
            ClockMath.ringsIn(now, ClockMath.next(draft, now)),
            style = MaterialTheme.typography.bodyMedium, color = c.primary, modifier = Modifier.fillMaxWidth(),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (!isNew) {
                PrimaryButton("Delete", onClick = { onDelete(alarm) }, icon = Icons.Rounded.DeleteOutline, color = c.coral, modifier = Modifier.weight(1f))
            }
            PrimaryButton(
                if (isNew) "Add alarm" else "Save", icon = if (isNew) Icons.Rounded.Add else Icons.Rounded.Check,
                modifier = Modifier.weight(1.4f), onClick = { onSave(draft) },
            )
        }
    }
}
