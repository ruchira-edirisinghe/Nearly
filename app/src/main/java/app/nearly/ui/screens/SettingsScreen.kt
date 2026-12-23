package app.nearly.ui.screens

import app.nearly.ui.motion.reveal
import androidx.compose.foundation.layout.Box
import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.collectAsState
import app.nearly.update.Updater
import app.nearly.BuildConfig
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import app.nearly.NearlyApp
import app.nearly.data.Backup
import app.nearly.data.RestoreSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import app.nearly.alarm.AlarmPlayer
import app.nearly.data.Settings
import app.nearly.data.ThemeChoice
import app.nearly.engine.Fmt
import app.nearly.ui.components.ChipRow
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.NearlyCard
import app.nearly.ui.theme.Nearly
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: Settings,
    contentPadding: PaddingValues,
    onChange: ((Settings) -> Settings) -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenAbout: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player = remember { AlarmPlayer(context, scope) }
    var testing by remember { mutableStateOf(false) }
    var testJob by remember { mutableStateOf<Job?>(null) }
    DisposableEffect(Unit) { onDispose { player.stop() } }

    val soundTitle = remember(settings.defaults.soundUri) {
        val uri = settings.defaults.soundUri?.let(Uri::parse) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        runCatching { RingtoneManager.getRingtone(context, uri)?.getTitle(context) }.getOrNull() ?: "Default alarm"
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri: Uri? = if (Build.VERSION.SDK_INT >= 33) {
            res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION") res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
        }
        onChange { it.copy(defaults = it.defaults.copy(soundUri = uri?.toString())) }
    }

    val update by Updater.state.collectAsState()
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val text = Backup.export(NearlyApp.store.data.value, System.currentTimeMillis())
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) "Backup saved" else "Couldn't save the backup", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                    .getOrNull()?.let(Backup::parse)
            }
            val message = if (file == null) {
                "That isn't a Nearly backup"
            } else {
                var summary: RestoreSummary? = null
                NearlyApp.store.update { current -> Backup.merge(current, file).also { summary = it.second }.first }
                summary!!.let { "Restored ${it.newTrips} trips, ${it.newPlaces} places and ${it.newAlarms} alarms" }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Nearly.colors.bg)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, color = Nearly.colors.text)

        NearlyCard(Modifier.reveal(0).fillMaxWidth()) {
            var name by remember(settings.name) { mutableStateOf(settings.name) }
            NearlyField(name, { v -> name = v.take(Settings.MAX_NAME); onChange { it.copy(name = name) } }, "Your name")
            Spacer(Modifier.height(8.dp))
            Text("Greets you on Home. It stays on this phone.", style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }

        NearlyCard(Modifier.reveal(1).fillMaxWidth()) {
            Text("Appearance", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            Spacer(Modifier.height(12.dp))
            ChipRow(
                items = ThemeChoice.entries,
                selected = settings.theme,
                label = { when (it) { ThemeChoice.SYSTEM -> "Auto"; ThemeChoice.LIGHT -> "Day"; ThemeChoice.DARK -> "Night" } },
                onSelect = { t -> onChange { it.copy(theme = t) } },
            )
        }

        Text("New trips start with", style = MaterialTheme.typography.labelLarge, color = Nearly.colors.textMuted)
        Box(Modifier.reveal(2)) { ModePicker(settings.defaultMode, { m -> onChange { it.copy(defaultMode = m) } }) }
        Box(Modifier.reveal(3)) { WakeMeCard(settings.defaults) { a -> onChange { it.copy(defaults = a) } } }
        Box(Modifier.reveal(4)) { AlarmOptionsCard(settings.defaults) { a -> onChange { it.copy(defaults = a) } } }

        NearlyCard(Modifier.reveal(2).fillMaxWidth()) {
            Text("Alarm sound", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            LinkRow(Icons.Rounded.MusicNote, Nearly.colors.violet, soundTitle, "Tap to change") {
                picker.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, settings.defaults.soundUri?.let(Uri::parse)),
                )
            }
            LinkRow(
                if (testing) Icons.Rounded.StopCircle else Icons.Rounded.PlayCircle, Nearly.colors.coral,
                if (testing) "Stop test" else "Test the alarm",
                "Plays it for 8 seconds at alarm volume",
            ) {
                if (testing) {
                    testJob?.cancel(); player.stop(); testing = false
                } else {
                    testing = true
                    player.start(settings.defaults, Fmt.announcement("Your stop", 1500.0))
                    testJob = scope.launch { delay(8_000); player.stop(); testing = false }
                }
            }
        }

        NearlyCard(Modifier.reveal(3).fillMaxWidth()) {
            Text("Snooze", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconTile(Icons.Rounded.Snooze, Nearly.colors.cyan, size = 38.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Ring again ${Fmt.distance(settings.snoozeMeters.toDouble())} closer (or after 3 minutes)",
                    style = MaterialTheme.typography.bodyMedium, color = Nearly.colors.text,
                )
            }
            NearlySlider(settings.snoozeMeters.toFloat(), 200f..2000f) { v ->
                onChange { it.copy(snoozeMeters = (v / 100).roundToInt() * 100) }
            }
        }

        NearlyCard(Modifier.reveal(4).fillMaxWidth()) {
            Text("Battery & reliability", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            ToggleRow(
                Icons.Rounded.BatterySaver, Nearly.colors.green, "Battery saver",
                "Check less often while you're far away", settings.batterySaver,
            ) { on -> onChange { it.copy(batterySaver = on) } }
            LinkRow(Icons.Rounded.Shield, Nearly.colors.primary, "Permissions check", "Make sure the alarm can always ring", onOpenPermissions)
        }

        NearlyCard(Modifier.reveal(5).fillMaxWidth()) {
            Text("Your data", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            LinkRow(Icons.Rounded.Upload, Nearly.colors.green, "Back up", "Save places, trips, alarms and settings to a file") {
                exporter.launch("nearly-backup-${LocalDate.now()}.json")
            }
            LinkRow(Icons.Rounded.Download, Nearly.colors.amber, "Restore", "Add places and trips from a backup file") {
                importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
        }

        if (BuildConfig.SELF_UPDATE) NearlyCard(Modifier.reveal(5).fillMaxWidth()) {
            Text("Updates", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            ToggleRow(
                Icons.Rounded.Autorenew, Nearly.colors.primary, "Check when the app opens",
                "Looks for a new version on GitHub", settings.checkUpdates,
            ) { on -> onChange { it.copy(checkUpdates = on) } }
            LinkRow(Icons.Rounded.SystemUpdate, Nearly.colors.violet, "Check now", updateStatusLine(update)) {
                scope.launch { Updater.check(manual = true) }
            }
        }

        NearlyCard(Modifier.reveal(5).fillMaxWidth()) {
            Text("About", style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text)
            LinkRow(Icons.Rounded.Info, Nearly.colors.primary, "About Nearly", "Version ${BuildConfig.VERSION_NAME}, licence and credits", onOpenAbout)
            LinkRow(Icons.Rounded.Language, Nearly.colors.violet, "Made by ${AboutInfo.AUTHOR}", "Visit my portfolio") {
                openUrl(context, AboutInfo.PORTFOLIO)
            }
        }
        Text(
            AboutInfo.copyright(),
            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LinkRow(icon: ImageVector, tint: Color, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text)
            Text(body, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Nearly.colors.textMuted)
    }
}
