package app.nearly.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import app.nearly.alarm.AlarmScreen
import app.nearly.data.AlarmConfig
import app.nearly.data.Favorite
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.Settings
import app.nearly.data.ThemeChoice
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripPlan
import app.nearly.data.TripRecord
import app.nearly.engine.AlarmReason
import app.nearly.engine.TripSnapshot
import app.nearly.tracking.LiveTrip
import app.nearly.ui.screens.HomeScreen
import app.nearly.ui.screens.PlaceEditor
import app.nearly.ui.screens.LiveTripScreen
import app.nearly.ui.screens.PermissionsScreen
import app.nearly.ui.screens.OnboardingScreen
import app.nearly.ui.screens.Preloader
import app.nearly.ui.screens.SettingsScreen
import app.nearly.ui.screens.StatsScreen
import app.nearly.ui.screens.TripsScreen
import app.nearly.ui.theme.Nearly
import app.nearly.ui.theme.NearlyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every main screen to PNG with sample data, without an emulator.
 * Run: ./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.ScreenRenders"  → app/build/renders/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class ScreenRenders {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val now = System.currentTimeMillis()
    private val day = 24 * 3600 * 1000L
    private val mirigama = Place("Mirigama Railway Station", GeoPoint(7.2426, 80.1266), "Pasyala - Giriulla Road, Mirigama")
    private val fort = Place("Colombo Fort", GeoPoint(6.9339, 79.8500), "Colombo 01")
    private val kandy = Place("Kandy", GeoPoint(7.2906, 80.6337), "Central Province")

    private fun rec(id: String, place: Place, daysAgo: Int, minutes: Long, mode: TravelMode = TravelMode.TRAIN, outcome: TripOutcome = TripOutcome.ARRIVED) =
        TripRecord(
            id = id, destinationName = place.name, destination = place.point, mode = mode,
            startedAt = now - daysAgo * day - minutes * 60_000 - 3_600_000, endedAt = now - daysAgo * day - 3_600_000,
            alarmAt = now - daysAgo * day - 3_600_000 - 4 * 60_000,
            startDistanceMeters = 46_000.0, travelledMeters = minutes * 650.0, outcome = outcome, radiusMeters = 2000,
        )

    private val history = listOf(
        rec("1", mirigama, 0, 82),
        rec("2", fort, 1, 79),
        rec("3", mirigama, 2, 91),
        rec("4", kandy, 3, 165, TravelMode.BUS),
        rec("5", fort, 4, 74),
        rec("6", mirigama, 5, 22, TravelMode.CAR, TripOutcome.CANCELLED),
        rec("7", mirigama, 6, 86),
    )
    private val favorites = listOf(
        Favorite("f1", mirigama, defaultMode = TravelMode.TRAIN),
        Favorite("f2", fort, defaultMode = TravelMode.TRAIN),
        Favorite("f3", kandy, defaultMode = TravelMode.BUS, radiusMeters = 3000),
    )
    private val live = LiveTrip(
        plan = TripPlan("p", mirigama, TravelMode.TRAIN, AlarmConfig()),
        recordId = "r",
        startedAt = now - 52 * 60_000,
        snapshot = TripSnapshot(
            distanceM = 12_400.0, startDistanceM = 46_000.0, etaSeconds = 1_180.0, speedMps = 13.2,
            accuracyM = 8.0, travelledM = 36_300.0, lastFixMs = now, preAlertFired = false,
        ),
        position = GeoPoint(7.17, 80.06),
        boundaryMeters = 2000.0,
    )

    private fun render(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NearlyTheme(if (dark) ThemeChoice.DARK else ThemeChoice.LIGHT) {
                Box(Modifier.fillMaxSize().background(Nearly.colors.bg)) { content() }
            }
        }
        rule.mainClock.advanceTimeBy(2_000)
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val out = File("build/renders").apply { mkdirs() }.resolve("$name-${if (dark) "dark" else "light"}.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable
    private fun Shell(tab: Tab, content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize()) {
            content()
            BottomBar(tab, {}, {}, Modifier.align(Alignment.BottomCenter))
        }
    }

    private val pad = PaddingValues(bottom = 110.dp)

    private fun home(dark: Boolean) = render("01-home", dark) {
        Shell(Tab.HOME) { HomeScreen(null, favorites, history, pad, {}, {}, {}) }
    }
    @Test fun homeLight() = home(false)
    @Test fun homeDark() = home(true)

    private fun homeLive(dark: Boolean) = render("02-home-live-trip", dark) {
        Shell(Tab.HOME) { HomeScreen(live, favorites, history, pad, {}, {}, {}) }
    }
    @Test fun homeLiveLight() = homeLive(false)

    private fun liveTrip(dark: Boolean) = render("03-live-trip", dark) { LiveTripScreen(live, onEnd = {}) }
    @Test fun liveLight() = liveTrip(false)
    @Test fun liveDark() = liveTrip(true)

    @Test fun alarm() = render("04-alarm", true) {
        AlarmScreen(live.copy(ringing = true, ringReason = AlarmReason.REACHED_RADIUS, snapshot = live.snapshot.copy(distanceM = 1_940.0, etaSeconds = 170.0)), 500, {}, {})
    }

    private fun trips(dark: Boolean) = render("05-trips", dark) { Shell(Tab.TRIPS) { TripsScreen(history, pad, {}, {}) } }
    @Test fun tripsLight() = trips(false)
    @Test fun tripsDark() = trips(true)

    private fun stats(dark: Boolean) = render("06-stats", dark) { Shell(Tab.STATS) { StatsScreen(history, pad) } }
    @Test fun statsLight() = stats(false)
    @Test fun statsDark() = stats(true)

    private fun settings(dark: Boolean) = render("07-settings", dark) { Shell(Tab.SETTINGS) { SettingsScreen(Settings(), pad, {}, {}) } }
    @Test fun settingsLight() = settings(false)

    @Test fun permissions() = render("08-permissions", false) { PermissionsScreen(onDone = {}) }

    private fun welcome(name: String, step: Int, settings: Settings = Settings(name = "Ruchira")) = render(name, true) {
        OnboardingScreen(settings, started = true, onChange = {}, onDone = {}, firstStep = step)
    }
    @Test fun welcome() = welcome("25-welcome", 0)
    @Test fun welcomeName() = welcome("26-welcome-name", 1)
    @Test fun welcomeTravel() = welcome("27-welcome-travel", 2)
    @Test fun welcomePermissions() = welcome("28-welcome-permissions", 3)
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    @Test fun welcomeSmall() = welcome("29-welcome-small", 0)
    @Config(qualifiers = "w320dp-h568dp-xhdpi")
    @Test fun welcomeTravelSmall() = welcome("30-welcome-travel-small", 2)

    /** Frames of the opening animation, as a filmstrip. */
    @Test fun preloader() {
        rule.mainClock.autoAdvance = false
        rule.setContent { NearlyTheme(ThemeChoice.DARK) { Preloader(onFinished = {}) } }
        var t = 0L
        listOf(0L, 250L, 600L, 1000L, 1500L, 2050L).forEachIndexed { i, at ->
            rule.mainClock.advanceTimeBy(at - t); t = at
            rule.waitForIdle()
            val view = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File("build/renders").apply { mkdirs() }.resolve("00-preloader-$i.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    // First run: no trips or places yet, so the illustrated empty states show.
    @Test fun homeEmpty() = render("11-home-empty", true) { Shell(Tab.HOME) { HomeScreen(null, emptyList(), emptyList(), pad, {}, {}, {}) } }
    @Test fun tripsEmpty() = render("12-trips-empty", false) { Shell(Tab.TRIPS) { TripsScreen(emptyList(), pad, {}, {}) } }
    // Trips started at about this time of day on earlier days, so Home suggests the usual one.
    private val routine = listOf(1, 2, 3, 4, 7, 8).map { d ->
        val start = now - d * day - 15 * 60_000
        TripRecord(
            id = "u$d", destinationName = fort.name, destination = fort.point, mode = TravelMode.TRAIN,
            startedAt = start, endedAt = start + 79 * 60_000, startDistanceMeters = 46_000.0,
            travelledMeters = 51_000.0, outcome = TripOutcome.ARRIVED, radiusMeters = 2000,
        )
    }
    private val emojiFavorites = listOf(
        Favorite("f1", mirigama.copy(name = "Home"), emoji = "🏠", defaultMode = TravelMode.TRAIN),
        Favorite("f2", fort.copy(name = "Office"), emoji = "🏢", defaultMode = TravelMode.TRAIN),
        Favorite("f3", kandy, defaultMode = TravelMode.BUS, radiusMeters = 3000),
    )

    @Test fun homeUsual() = render("14-home-usual", false) {
        Shell(Tab.HOME) { HomeScreen(null, emojiFavorites, routine + history, pad, {}, {}, {}) }
    }

    @Test fun placeEditor() = render("15-place-editor", true) {
        PlaceEditor(emojiFavorites[0], {}, {})
    }

    @Config(qualifiers = "w393dp-h2600dp-xxhdpi")
    @Test fun settingsTall() = render("16-settings-full", false) { Shell(Tab.SETTINGS) { SettingsScreen(Settings(), pad, {}, {}) } }

    private val update = app.nearly.update.Release(
        "0.3.0",
        "## What's new\n- **Spoken alarm**: hears your stop's name out loud\n- A home-screen widget that adapts to its size\n- A richer trip notification with a journey line\n- Edit saved places, launcher shortcuts\n- Backup and restore",
        "", 14_800_000, "",
    )

    @Test fun updateAvailable() = render("19-update", false) {
        app.nearly.ui.screens.UpdateCard(app.nearly.update.UpdateState.Available(update), false, {}, {}, {})
    }

    @Test fun updateDownloading() = render("19-update", true) {
        app.nearly.ui.screens.UpdateCard(app.nearly.update.UpdateState.Downloading(update, 0.42f), false, {}, {}, {})
    }

    private val clocks = listOf(
        app.nearly.data.ClockAlarm("c1", 6, 30, listOf(1, 2, 3, 4, 5), "Work"),
        app.nearly.data.ClockAlarm("c2", 8, 0, listOf(6, 7), "Weekend run", enabled = false),
        app.nearly.data.ClockAlarm("c3", 21, 45, emptyList(), "Pack for Kandy"),
    )

    @Test fun alarms() = render("20-alarms", false) { app.nearly.ui.screens.AlarmsScreen(clocks, {}, {}, {}) }

    @Test fun alarmEditor() = render("21-alarm-editor", true) {
        app.nearly.ui.screens.AlarmEditor(clocks[0], isNew = false, is24 = false, onSave = {}, onDelete = {})
    }

    @Test fun clockRinging() = render("22-clock-alarm", true) {
        app.nearly.clock.ClockAlarmScreen(app.nearly.clock.ClockRinging(clocks[0], "6:30 AM"), {}, {})
    }

    @Test fun homeWithAlarm() = render("23-home-alarm", true) {
        Shell(Tab.HOME) { HomeScreen(null, favorites, history, pad, {}, {}, {}, clockAlarms = clocks) }
    }

    @Config(qualifiers = "w393dp-h2400dp-xxhdpi")
    @Test fun about() = render("24-about", false) { app.nearly.ui.screens.AboutScreen(onBack = {}) }

    @Test fun statsEmpty() = render("13-stats-empty", true) { Shell(Tab.STATS) { StatsScreen(emptyList(), pad) } }
}
