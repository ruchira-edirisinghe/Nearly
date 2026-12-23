package app.nearly.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.nearly.data.AlarmConfig
import app.nearly.data.TravelMode
import app.nearly.data.TriggerKind
import app.nearly.engine.Fmt
import app.nearly.ui.components.ChipRow
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.theme.Nearly
import kotlin.math.roundToInt

fun TravelMode.icon(): ImageVector = when (this) {
    TravelMode.TRAIN -> Icons.Rounded.Train
    TravelMode.BUS -> Icons.Rounded.DirectionsBus
    TravelMode.CAR -> Icons.Rounded.DirectionsCar
    TravelMode.MOTORBIKE -> Icons.Rounded.TwoWheeler
    TravelMode.BICYCLE -> Icons.Rounded.DirectionsBike
    TravelMode.WALK -> Icons.Rounded.DirectionsWalk
}

@Composable
fun ModePicker(mode: TravelMode, onMode: (TravelMode) -> Unit, subtitle: (TravelMode) -> String? = { null }) {
    NearlyCard(Modifier.fillMaxWidth()) {
        Text("Travelling by", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
        Spacer(Modifier.height(12.dp))
        ChipRow(
            items = TravelMode.entries,
            selected = mode,
            label = { m -> subtitle(m)?.let { "${m.label}\n$it" } ?: m.label },
            onSelect = onMode,
            icon = { it.icon() },
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        )
    }
}

/** "Wake me" card: distance radius or minutes before arrival, plus the early heads-up. */
@Composable
fun WakeMeCard(alarm: AlarmConfig, onChange: (AlarmConfig) -> Unit) {
    NearlyCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Wake me", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text, modifier = Modifier.weight(1f))
            ChipRow(
                items = TriggerKind.entries,
                selected = alarm.trigger,
                label = { if (it == TriggerKind.DISTANCE) "Distance" else "Time" },
                onSelect = { onChange(alarm.copy(trigger = it)) },
            )
        }
        Spacer(Modifier.height(16.dp))
        if (alarm.trigger == TriggerKind.DISTANCE) {
            BigValue(Fmt.distance(alarm.radiusMeters.toDouble()), "before I arrive")
            NearlySlider(
                value = alarm.radiusMeters.toFloat(),
                range = 300f..10_000f,
                onChange = { onChange(alarm.copy(radiusMeters = (it / 100).roundToInt() * 100)) },
            )
        } else {
            BigValue("${alarm.minutesBefore} min", "before I arrive")
            NearlySlider(
                value = alarm.minutesBefore.toFloat(),
                range = 2f..30f,
                onChange = { onChange(alarm.copy(minutesBefore = it.roundToInt())) },
            )
        }
        Spacer(Modifier.height(6.dp))
        val pre = alarm.preAlertMeters
        ToggleRow(
            Icons.Rounded.NotificationsActive, Nearly.colors.violet,
            "Early heads-up",
            if (pre != null) "A quiet notification at ${Fmt.distance(pre.toDouble())}" else "Off",
            checked = pre != null,
        ) { on -> onChange(alarm.copy(preAlertMeters = if (on) maxOf(alarm.radiusMeters * 2, 4000) else null)) }
    }
}

@Composable
fun AlarmOptionsCard(alarm: AlarmConfig, onChange: (AlarmConfig) -> Unit) {
    NearlyCard(Modifier.fillMaxWidth()) {
        Text("Alarm", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
        Spacer(Modifier.height(6.dp))
        ToggleRow(Icons.Rounded.Vibration, Nearly.colors.cyan, "Vibrate", "Strong repeating pattern", alarm.vibrate) { onChange(alarm.copy(vibrate = it)) }
        ToggleRow(Icons.Rounded.TrendingUp, Nearly.colors.amber, "Gentle start", "Volume rises over 30 seconds", alarm.gradualVolume) { onChange(alarm.copy(gradualVolume = it)) }
        ToggleRow(Icons.Rounded.RecordVoiceOver, Nearly.colors.green, "Say the stop out loud", "\"Wake up. Fort is 1.5 kilometres away.\"", alarm.speak) { onChange(alarm.copy(speak = it)) }
        ToggleRow(Icons.Rounded.FlashlightOn, Nearly.colors.primary, "Flash the torch", "Blinks the camera light while it rings", alarm.flash) { onChange(alarm.copy(flash = it)) }
        ToggleRow(Icons.Rounded.GpsOff, Nearly.colors.coral, "Ring if GPS drops", "Estimates where you are and rings to be safe", alarm.ringOnGpsLoss) { onChange(alarm.copy(ringOnGpsLoss = it)) }
    }
}

@Composable
fun BigValue(value: String, label: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.displaySmall, color = Nearly.colors.text)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.textMuted, modifier = Modifier.padding(bottom = 6.dp))
    }
}

@Composable
fun NearlySlider(value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Slider(
        value = value.coerceIn(range),
        onValueChange = onChange,
        valueRange = range,
        colors = SliderDefaults.colors(
            thumbColor = Nearly.colors.primary,
            activeTrackColor = Nearly.colors.primary,
            inactiveTrackColor = Nearly.colors.surfaceHigh,
        ),
    )
}

@Composable
fun ToggleRow(icon: ImageVector, tint: Color, title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon, tint, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Nearly.colors.primary,
                uncheckedTrackColor = Nearly.colors.surfaceHigh,
                uncheckedBorderColor = Nearly.colors.outline,
                uncheckedThumbColor = Nearly.colors.textMuted,
            ),
        )
    }
}

@Composable
fun NearlyField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        isError = isError,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Nearly.colors.primary,
            unfocusedBorderColor = Nearly.colors.outline,
            focusedContainerColor = Nearly.colors.surfaceHigh,
            unfocusedContainerColor = Nearly.colors.surfaceHigh,
            focusedTextColor = Nearly.colors.text,
            unfocusedTextColor = Nearly.colors.text,
            focusedLabelColor = Nearly.colors.primary,
            unfocusedLabelColor = Nearly.colors.textMuted,
        ),
    )
}
