package app.nearly.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RemoteViews
import androidx.test.core.app.ApplicationProvider
import app.nearly.data.AlarmConfig
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.engine.TripSnapshot
import app.nearly.tracking.LiveTrip
import app.nearly.tracking.TripViews
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the trip notification's custom layouts the way the shade shows them (approximately:
 * the real header and actions come from the system).
 * Run: ./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.NotificationRenders"  → app/build/renders/
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-xxhdpi")
class NotificationRenders {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val now = System.currentTimeMillis()

    private fun live(mode: TravelMode = TravelMode.TRAIN, gpsLost: Boolean = false) = LiveTrip(
        plan = TripPlan("p", Place("Mirigama Railway Station", GeoPoint(7.2426, 80.1266)), mode, AlarmConfig()),
        recordId = "r",
        startedAt = now - 52 * 60_000,
        snapshot = TripSnapshot(
            distanceM = 12_400.0, startDistanceM = 46_000.0, etaSeconds = 1_180.0, speedMps = 13.2,
            accuracyM = 8.0, travelledM = 36_300.0, lastFixMs = now, gpsLost = gpsLost,
        ),
        boundaryMeters = 2000.0,
    )

    private fun render(name: String, dark: Boolean, vararg views: RemoteViews) {
        val d = context.resources.displayMetrics.density
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (dark) Color.rgb(16, 18, 26) else Color.rgb(226, 229, 238))
            setPadding((12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt(), (12 * d).toInt())
        }
        views.forEach { rv ->
            val card = FrameLayout(context).apply {
                setBackgroundColor(if (dark) Color.rgb(40, 42, 52) else Color.WHITE)
                setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            }
            card.addView(rv.apply(context, card))
            column.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (12 * d).toInt() })
        }
        val w = (393 * d).toInt()
        column.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        column.layout(0, 0, w, column.measuredHeight)
        val bmp = Bitmap.createBitmap(w, column.measuredHeight, Bitmap.Config.ARGB_8888)
        column.draw(Canvas(bmp))
        val out = File("build/renders").apply { mkdirs() }.resolve("$name-${if (dark) "dark" else "light"}.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun light() = render("17-notification", false, TripViews.small(context, live()), TripViews.big(context, live()))

    @Config(qualifiers = "w393dp-h852dp-night-xxhdpi")
    @Test fun dark() = render("17-notification", true, TripViews.small(context, live(TravelMode.BUS)), TripViews.big(context, live(TravelMode.BUS, gpsLost = true)))
}
