package app.nearly.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import app.nearly.data.Favorite
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.engine.Suggestion
import app.nearly.widget.WidgetContent
import app.nearly.widget.WidgetModel
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the home-screen widget at its three sizes, live and idle, on a wallpaper-ish backdrop.
 * Run: ./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.WidgetRenders"  → app/build/renders/
 */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class WidgetRenders {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val live = WidgetModel(
        live = WidgetModel.Live("Mirigama Railway Station", TravelMode.TRAIN, 12_400.0, 1_180.0, 0.73f, 2000.0, false),
    )
    private val idle = WidgetModel(
        favorites = listOf(
            Favorite("f1", Place("Home", GeoPoint(7.2426, 80.1266)), emoji = "🏠"),
            Favorite("f2", Place("Office", GeoPoint(6.93, 79.85)), emoji = "🏢"),
            Favorite("f3", Place("Kandy", GeoPoint(7.29, 80.63)), defaultMode = TravelMode.BUS),
        ),
        usual = Suggestion("Colombo Fort", GeoPoint(6.9339, 79.85), TravelMode.TRAIN, 6, 79.0),
    )

    private val sizes = listOf(DpSize(180.dp, 70.dp), DpSize(180.dp, 180.dp), DpSize(360.dp, 180.dp))

    private fun render(name: String, dark: Boolean): Unit = runBlocking {
        val d = context.resources.displayMetrics.density
        val sheet = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(if (dark) Color.rgb(24, 30, 48) else Color.rgb(176, 196, 222))
            setPadding((16 * d).toInt(), (16 * d).toInt(), (16 * d).toInt(), 0)
        }
        for (model in listOf(live, idle)) {
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            for (size in sizes.take(2)) {
                row.addView(cell(model, size), LinearLayout.LayoutParams((size.width.value * d).toInt(), (size.height.value * d).toInt()).apply { marginEnd = (16 * d).toInt() })
            }
            sheet.addView(row, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = (16 * d).toInt() })
            val wide = sizes[2]
            sheet.addView(cell(model, wide), LinearLayout.LayoutParams((wide.width.value * d).toInt(), (wide.height.value * d).toInt()).apply { bottomMargin = (16 * d).toInt() })
        }
        val w = (411 * d).toInt()
        sheet.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        sheet.layout(0, 0, w, sheet.measuredHeight)
        val bmp = Bitmap.createBitmap(w, sheet.measuredHeight, Bitmap.Config.ARGB_8888)
        sheet.draw(Canvas(bmp))
        val out = File("build/renders").apply { mkdirs() }.resolve("$name-${if (dark) "dark" else "light"}.png")
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        Unit
    }

    private suspend fun cell(model: WidgetModel, size: DpSize): View {
        val rv = GlanceRemoteViews().compose(context, size) { WidgetContent(model, size) }.remoteViews
        val host = FrameLayout(context)
        host.addView(rv.apply(context, host))
        return host
    }

    @Test fun light() = render("18-widget", false)

    @Config(qualifiers = "w411dp-h891dp-night-xxhdpi")
    @Test fun dark() = render("18-widget", true)
}
