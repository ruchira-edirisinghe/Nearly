package app.nearly.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.nearly.data.AlarmConfig
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.engine.CoordParser
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.theme.Nearly
import kotlinx.serialization.json.Json
import java.util.UUID

private val json = Json { ignoreUnknownKeys = true }

/** Plan a trip by pasting coordinates or a map link. */
@Composable
fun PlanScreen(defaults: AlarmConfig, defaultMode: TravelMode, onStart: (TripPlan) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var coords by rememberSaveable { mutableStateOf("") }
    var mode by rememberSaveable { mutableStateOf(defaultMode) }
    var alarmJson by rememberSaveable { mutableStateOf(json.encodeToString(AlarmConfig.serializer(), defaults)) }
    val alarm = json.decodeFromString(AlarmConfig.serializer(), alarmJson)
    val point = CoordParser.parse(coords)

    Box(Modifier.fillMaxSize().background(Nearly.colors.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(top = 16.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Plan a trip", style = MaterialTheme.typography.headlineMedium, color = Nearly.colors.text)
            NearlyCard(Modifier.fillMaxWidth()) {
                Text("Where to?", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
                Spacer(Modifier.height(10.dp))
                NearlyField(name, { name = it }, "Name", placeholder = "Mirigama station")
                Spacer(Modifier.height(10.dp))
                NearlyField(
                    coords,
                    {
                        coords = it
                        if (name.isBlank()) CoordParser.label(it)?.let { l -> name = l }
                    },
                    "Coordinates or map link",
                    placeholder = "7.2414, 80.1270",
                    isError = coords.isNotBlank() && point == null,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (coords.isNotBlank() && point == null) "Couldn't find coordinates in that." else "Paste \"lat, lng\" or a share link from any map app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Nearly.colors.textMuted,
                )
            }
            ModePicker(mode, { mode = it })
            WakeMeCard(alarm) { alarmJson = json.encodeToString(AlarmConfig.serializer(), it) }
            AlarmOptionsCard(alarm) { alarmJson = json.encodeToString(AlarmConfig.serializer(), it) }
        }
        PrimaryButton(
            "Start trip",
            icon = Icons.Rounded.PlayArrow,
            enabled = point != null,
            onClick = {
                val p = point ?: return@PrimaryButton
                onStart(
                    TripPlan(
                        id = UUID.randomUUID().toString(),
                        destination = Place(name.ifBlank { "Destination" }, p),
                        mode = mode,
                        alarm = alarm,
                    ),
                )
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(20.dp),
        )
    }
}
