package app.nearly.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import app.nearly.data.AlarmConfig
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.ThemeChoice
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.engine.TripSnapshot
import app.nearly.tracking.LiveTrip
import app.nearly.ui.map.MapContent
import app.nearly.ui.map.OsmMap
import app.nearly.ui.screens.LiveTripScreen
import app.nearly.ui.screens.PlanScreen
import app.nearly.ui.theme.Nearly
import app.nearly.ui.theme.NearlyTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the map screens with real OpenStreetMap tiles (needs internet), without an emulator.
 * Run: ./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.MapRenders"  → app/build/renders/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class MapRenders {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val mirigama = Place("Mirigama Railway Station", GeoPoint(7.2426, 80.1266), "Pasyala - Giriulla Road, Mirigama")
    private val live = LiveTrip(
        plan = TripPlan("p", mirigama, TravelMode.TRAIN, AlarmConfig()),
        recordId = "r",
        startedAt = System.currentTimeMillis() - 52 * 60_000,
        snapshot = TripSnapshot(
            distanceM = 12_400.0, startDistanceM = 46_000.0, etaSeconds = 1_180.0, speedMps = 13.2,
            accuracyM = 8.0, travelledM = 36_300.0, lastFixMs = System.currentTimeMillis(), preAlertFired = false,
        ),
        position = GeoPoint(7.1655, 80.0560),
        boundaryMeters = 2000.0,
    )

    private fun render(name: String, dark: Boolean, scrollToMap: Boolean = false, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NearlyTheme(if (dark) ThemeChoice.DARK else ThemeChoice.LIGHT) {
                Box(Modifier.fillMaxSize().background(Nearly.colors.bg)) { content() }
            }
        }
        // Tiles download on background threads and post back to the main looper.
        // The map asks for tiles while it draws, so keep drawing until they have arrived.
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        repeat(30) {
            view.draw(Canvas(bmp))
            Thread.sleep(500)
            rule.mainClock.advanceTimeBy(500)
            shadowOf(Looper.getMainLooper()).idle()
        }
        view.draw(Canvas(bmp))
        val out = File("build/renders").apply { mkdirs() }.resolve("$name-${if (dark) "dark" else "light"}.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun liveMap(dark: Boolean) = render("09-live-map", dark) {
        OsmMap(
            content = MapContent(
                destination = mirigama.point, radiusMeters = 2000.0, me = live.position,
                fit = listOf(live.position!!, mirigama.point), follow = true, railways = true,
            ),
            modifier = Modifier.fillMaxSize(),
            initialCenter = mirigama.point,
            initialZoom = 12.0,
        )
    }
    @Test fun liveMapLight() = liveMap(false)
    @Test fun liveMapDark() = liveMap(true)

    private fun plan(dark: Boolean) = render("10-plan", dark) {
        PlanScreen(AlarmConfig(), TravelMode.TRAIN, emptyList(), emptyList(), initial = mirigama, onStart = {})
    }
    @Test fun planLight() = plan(false)
    @Test fun planDark() = plan(true)
}
