package app.nearly.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColor
import app.nearly.MainActivity
import app.nearly.NearlyApp
import app.nearly.R
import app.nearly.data.Favorite
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.engine.Fmt
import app.nearly.engine.Suggest
import app.nearly.engine.Suggestion
import app.nearly.tracking.ActiveTrip
import app.nearly.tracking.TripTrack
import java.time.LocalDateTime
import java.util.Locale

/** Everything the widget shows, gathered up front so the layout itself is a pure function of it. */
data class WidgetModel(
    val live: Live? = null,
    val favorites: List<Favorite> = emptyList(),
    val usual: Suggestion? = null,
) {
    data class Live(
        val name: String,
        val mode: TravelMode,
        val distanceM: Double?,
        val etaSeconds: Double?,
        val progress: Float,
        val ringsAtM: Double,
        val gpsLost: Boolean,
    )
}

/**
 * Home-screen widget. During a trip it's the live card (sky gradient, the sleeping commuter,
 * distance, progress and ETA); otherwise it's "Where to?" with your usual trip and saved places.
 * It adapts to small (2×1), medium (2×2) and wide (4×2) sizes.
 */
class NearlyWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(SMALL, MEDIUM, WIDE))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val model = currentModel()
        provideContent { WidgetContent(model, LocalSize.current) }
    }

    companion object {
        val SMALL = DpSize(120.dp, 60.dp)
        val MEDIUM = DpSize(160.dp, 150.dp)
        val WIDE = DpSize(260.dp, 150.dp)

        fun currentModel(): WidgetModel {
            val data = NearlyApp.store.data.value
            val live = ActiveTrip.state.value
            val plan = live?.plan ?: data.activePlan
            return WidgetModel(
                live = plan?.let {
                    val s = live?.snapshot
                    WidgetModel.Live(
                        name = it.destination.name,
                        mode = it.mode,
                        distanceM = s?.distanceM,
                        etaSeconds = s?.etaSeconds,
                        progress = s?.progress ?: 0f,
                        ringsAtM = live?.boundaryMeters ?: it.alarm.radiusMeters.toDouble(),
                        gpsLost = s?.gpsLost == true,
                    )
                },
                favorites = data.favorites,
                usual = Suggest.usual(data.history, LocalDateTime.now()),
            )
        }

        /** Opens the planner on [place], reusing the app's geo: link handling. */
        fun planIntent(context: Context, place: Place): Intent {
            val p = place.point
            val label = Uri.encode(place.name)
            val uri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", p.lat, p.lng, p.lat, p.lng, label))
            return Intent(Intent.ACTION_VIEW, uri).setComponent(ComponentName(context, MainActivity::class.java))
        }

        /** Opens the planner with nothing picked yet. */
        fun newTripIntent(context: Context): Intent =
            Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_NEW_TRIP)

        private var lastUpdate = 0L

        /** Refreshes the widget, at most every [minGapMs]. */
        suspend fun refresh(context: Context, minGapMs: Long = 30_000) {
            val now = System.currentTimeMillis()
            if (now - lastUpdate < minGapMs) return
            lastUpdate = now
            if (GlanceAppWidgetManager(context).getGlanceIds(NearlyWidget::class.java).isEmpty()) return
            NearlyWidget().updateAll(context)
        }
    }
}

private val White = FixedColor(Color.White)
private val WhiteSoft = FixedColor(Color.White.copy(alpha = 0.8f))
private val Ink = ColorProvider(day = Color(0xFF141A2E), night = Color.White)
private val Muted = ColorProvider(day = Color(0xFF6B7591), night = Color(0xFF9AA3BF))
private val Accent = ColorProvider(day = Color(0xFF1F5EFF), night = Color(0xFF8AA8FF))
private val Violet = ColorProvider(day = Color(0xFF7C6CF5), night = Color(0xFFA493FF))

private fun style(color: androidx.glance.unit.ColorProvider, size: TextUnit, bold: Boolean = false) =
    TextStyle(color = color, fontSize = size, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)

@Composable
fun WidgetContent(model: WidgetModel, size: DpSize) {
    val context = androidx.glance.LocalContext.current
    val open = actionStartActivity(Intent(context, MainActivity::class.java))
    val live = model.live
    if (live != null) LiveWidget(live, size, open) else IdleWidget(model, size, open)
}

@Composable
private fun LiveWidget(live: WidgetModel.Live, size: DpSize, open: Action) {
    val small = size.height < NearlyWidget.MEDIUM.height
    val wide = size.width >= NearlyWidget.WIDE.width
    Row(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg_live)).clickable(open)
            .padding(horizontal = 16.dp, vertical = if (small) 10.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(GlanceModifier.defaultWeight()) {
            if (!small) {
                Text(
                    if (live.gpsLost) "GPS WEAK · ESTIMATING" else "${TripTrack.emoji(live.mode)}  WAKING YOU NEAR",
                    style = style(WhiteSoft, 10.sp, bold = true), maxLines = 1,
                )
                Spacer(GlanceModifier.height(2.dp))
            }
            Text(live.name, style = style(White, if (small) 12.sp else 14.sp, bold = !small), maxLines = 1)
            Text(
                live.distanceM?.let { Fmt.distance(it) } ?: "Finding you…",
                style = style(White, if (small) 24.sp else 34.sp, bold = true), maxLines = 1,
            )
            if (!small) {
                Spacer(GlanceModifier.height(6.dp))
                LinearProgressIndicator(
                    progress = live.progress,
                    modifier = GlanceModifier.fillMaxWidth().height(6.dp),
                    color = White,
                    backgroundColor = FixedColor(Color.White.copy(alpha = 0.25f)),
                )
                Spacer(GlanceModifier.height(6.dp))
                Text(
                    listOfNotNull(live.etaSeconds?.let { "ETA ${Fmt.duration(it)}" }, "rings at ${Fmt.distance(live.ringsAtM)}").joinToString(" · "),
                    style = style(WhiteSoft, 11.sp), maxLines = 1,
                )
            }
        }
        if (wide || (!small && size.width >= 200.dp)) {
            Spacer(GlanceModifier.width(8.dp))
            Image(
                ImageProvider(R.drawable.char_sleeping), contentDescription = null,
                modifier = GlanceModifier.size(if (wide) 104.dp else 72.dp), contentScale = ContentScale.Fit,
            )
        }
    }
}

@Composable
private fun IdleWidget(model: WidgetModel, size: DpSize, open: Action) {
    val context = androidx.glance.LocalContext.current
    val small = size.height < NearlyWidget.MEDIUM.height
    val wide = size.width >= NearlyWidget.WIDE.width
    Column(
        GlanceModifier.fillMaxSize().background(ImageProvider(R.drawable.widget_bg)).clickable(open)
            .padding(horizontal = 14.dp, vertical = if (small) 10.dp else 14.dp),
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(ImageProvider(R.drawable.widget_brand), null, GlanceModifier.size(if (wide) 34.dp else 30.dp))
            Spacer(GlanceModifier.width(10.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text("Where to?", style = style(Ink, if (wide) 17.sp else 15.sp, bold = true), maxLines = 1)
                if (wide) Text("Sleep through the ride", style = style(Muted, 11.sp), maxLines = 1)
            }
            Spacer(GlanceModifier.width(6.dp))
            Box(
                GlanceModifier.size(if (small) 34.dp else 38.dp).background(ImageProvider(R.drawable.widget_plus_bg))
                    .clickable(actionStartActivity(NearlyWidget.newTripIntent(context))),
                contentAlignment = Alignment.Center,
            ) { Image(ImageProvider(R.drawable.ic_widget_plus), "New trip", GlanceModifier.size(20.dp)) }
        }
        if (small) return@Column

        Spacer(GlanceModifier.height(10.dp))
        val usual = model.usual
        val places = model.favorites.filter { f -> usual == null || f.place.name != usual.name }
        val rows = buildList<Pair<String, Place>> {
            usual?.let { add("⭐ " to Place(it.name, it.point)) }
            places.forEach { add((if (it.emoji != "📍") it.emoji + " " else "➜ ") to it.place) }
        }.let { all ->
            // As many chips as fit under the header: about 40dp each.
            val fit = ((size.height.value - 72) / 40).toInt().coerceAtLeast(1)
            all.take(if (wide) fit * 2 else fit)
        }
        if (rows.isEmpty()) {
            Text("Tap + to pin your stop. Saved places show up here.", style = style(Muted, 12.sp), maxLines = 3)
        } else if (wide) {
            // Wide: two columns of chips.
            rows.chunked(2).forEach { pair ->
                Row(GlanceModifier.fillMaxWidth()) {
                    pair.forEachIndexed { i, (icon, place) ->
                        if (i == 1) Spacer(GlanceModifier.width(6.dp))
                        PlaceChip(icon, place.name, highlight = icon == "⭐ ", GlanceModifier.defaultWeight(), context, place)
                    }
                    if (pair.size == 1) Spacer(GlanceModifier.defaultWeight())
                }
                Spacer(GlanceModifier.height(6.dp))
            }
        } else {
            rows.forEach { (icon, place) ->
                PlaceChip(icon, place.name, highlight = icon == "⭐ ", GlanceModifier.fillMaxWidth(), context, place)
                Spacer(GlanceModifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PlaceChip(icon: String, name: String, highlight: Boolean, modifier: GlanceModifier, context: Context, place: Place) {
    Row(
        modifier.background(ImageProvider(R.drawable.widget_chip)).padding(horizontal = 10.dp, vertical = 8.dp)
            .clickable(actionStartActivity(NearlyWidget.planIntent(context, place))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, style = style(if (highlight) Violet else Accent, 13.sp, bold = true))
        Text(name, style = style(Ink, 13.sp, bold = highlight), maxLines = 1)
    }
}

class NearlyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NearlyWidget()
}
