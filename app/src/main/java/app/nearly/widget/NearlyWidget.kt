package app.nearly.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.nearly.MainActivity
import app.nearly.NearlyApp
import app.nearly.data.Place
import app.nearly.engine.Fmt
import app.nearly.tracking.ActiveTrip
import java.util.Locale

/** Home-screen widget: the live trip when one is running, otherwise one-tap saved places. */
class NearlyWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = NearlyApp.store.data.value
        val live = ActiveTrip.state.value
        val favorites = data.favorites.take(3)
        val activeName = live?.plan?.destination?.name ?: data.activePlan?.destination?.name
        provideContent {
            Column(
                GlanceModifier
                    .fillMaxSize()
                    .cornerRadius(24.dp)
                    .background(ColorProvider(NAVY))
                    .padding(14.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java))),
            ) {
                Text("NEARLY", style = TextStyle(color = ColorProvider(MUTED), fontSize = 10.sp, fontWeight = FontWeight.Bold))
                Spacer(GlanceModifier.height(4.dp))
                if (activeName != null) {
                    Text("Waking you near", style = TextStyle(color = ColorProvider(MUTED), fontSize = 12.sp))
                    Text(activeName, style = TextStyle(color = ColorProvider(Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                    Spacer(GlanceModifier.height(6.dp))
                    val s = live?.snapshot
                    Text(
                        s?.distanceM?.let { Fmt.distance(it) } ?: "Tracking…",
                        style = TextStyle(color = ColorProvider(Color.White), fontSize = 28.sp, fontWeight = FontWeight.Bold),
                    )
                    s?.etaSeconds?.let {
                        Text("ETA ${Fmt.duration(it)}", style = TextStyle(color = ColorProvider(CYAN), fontSize = 12.sp))
                    }
                } else {
                    Text("Where to?", style = TextStyle(color = ColorProvider(Color.White), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(8.dp))
                    if (favorites.isEmpty()) {
                        Text("Tap to plan a trip", style = TextStyle(color = ColorProvider(MUTED), fontSize = 12.sp))
                    }
                    favorites.forEach { f ->
                        Row(
                            GlanceModifier
                                .fillMaxWidth()
                                .cornerRadius(12.dp)
                                .background(ColorProvider(CHIP))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .clickable(actionStartActivity(planIntent(context, f.place))),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("➜", style = TextStyle(color = ColorProvider(BLUE), fontSize = 12.sp))
                            Spacer(GlanceModifier.width(6.dp))
                            Text(f.place.name, style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp), maxLines = 1)
                        }
                        Spacer(GlanceModifier.height(5.dp))
                    }
                }
            }
        }
    }

    companion object {
        private val NAVY = Color(0xFF161C30)
        private val CHIP = Color(0xFF1F2742)
        private val MUTED = Color(0xFF8D97B5)
        private val CYAN = Color(0xFF3FD0E0)
        private val BLUE = Color(0xFF5B8CFF)

        /** Opens the planner on [place], reusing the app's geo: link handling. */
        fun planIntent(context: Context, place: Place): Intent {
            val p = place.point
            val label = Uri.encode(place.name)
            val uri = Uri.parse(String.format(Locale.US, "geo:%.6f,%.6f?q=%.6f,%.6f(%s)", p.lat, p.lng, p.lat, p.lng, label))
            return Intent(Intent.ACTION_VIEW, uri).setComponent(ComponentName(context, MainActivity::class.java))
        }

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

class NearlyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NearlyWidget()
}
