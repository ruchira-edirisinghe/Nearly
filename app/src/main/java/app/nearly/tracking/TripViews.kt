package app.nearly.tracking

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import app.nearly.R
import app.nearly.engine.Fmt
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

/** The custom collapsed and expanded layouts of the ongoing trip notification. */
object TripViews {
    fun small(context: Context, live: LiveTrip): RemoteViews {
        val s = live.snapshot
        return RemoteViews(context.packageName, R.layout.nt_trip_small).apply {
            setTextViewText(R.id.nt_distance, if (s.distanceM == null) "…" else Fmt.distance(s.distanceM))
            setTextViewText(R.id.nt_to, "to ${live.plan.destination.name}")
            setTextViewText(R.id.nt_eta, s.etaSeconds?.let { Fmt.duration(it) } ?: "")
            setImageViewBitmap(R.id.nt_track, track(context, live, heightDp = 22))
        }
    }

    fun big(context: Context, live: LiveTrip): RemoteViews {
        val s = live.snapshot
        return RemoteViews(context.packageName, R.layout.nt_trip_big).apply {
            setTextViewText(
                R.id.nt_label,
                when {
                    s.distanceM == null -> "FINDING YOU…"
                    s.snoozed -> "SNOOZING · WAKING YOU NEAR"
                    else -> "SLEEP WELL · WAKING YOU NEAR"
                },
            )
            setTextViewText(R.id.nt_name, live.plan.destination.name)
            setTextViewText(R.id.nt_distance, if (s.distanceM == null) "…" else Fmt.distance(s.distanceM))
            setTextViewText(
                R.id.nt_status,
                if (s.gpsLost) "GPS weak · estimating where you are"
                else "Rings at ${Fmt.distance(live.boundaryMeters)}" + (s.accuracyM?.let { " · GPS ±${it.roundToInt()} m" } ?: ""),
            )
            setTextColor(
                R.id.nt_status,
                ContextCompat.getColor(context, if (s.gpsLost) R.color.nt_warn else R.color.nt_muted),
            )
            setTextViewText(R.id.nt_stat_eta, Fmt.duration(s.etaSeconds))
            setTextViewText(
                R.id.nt_stat_arrive,
                s.etaSeconds?.let { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(System.currentTimeMillis() + (it * 1000).toLong())) } ?: "--",
            )
            setTextViewText(R.id.nt_stat_speed, if (s.speedMps > 0.5) Fmt.speedKmh(s.speedMps) else "--")
            setImageViewBitmap(R.id.nt_track, track(context, live, heightDp = 30))
        }
    }

    private var cacheKey: String? = null
    private var cache: Bitmap? = null

    /** Drawn at the size it's shown, so the circles stay round; reused while nothing visible changed. */
    private fun track(context: Context, live: LiveTrip, heightDp: Int): Bitmap {
        val s = live.snapshot
        // Capped at 2x: the bitmaps travel to the system UI with every update, so keep them light.
        val density = context.resources.displayMetrics.density.coerceAtMost(2f)
        val dark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val start = s.startDistanceM
        val ringFrom = start?.takeIf { it > 0 }?.let { (1 - live.boundaryMeters / it).toFloat() }
        val progress = s.progress
        val key = "$heightDp|${(progress * 400).roundToInt()}|${ringFrom?.times(200)?.roundToInt()}|$dark|${s.gpsLost}|${live.plan.mode}"
        if (heightDp == 30) cache?.takeIf { key == cacheKey }?.let { return it }
        val bmp = TripTrack.draw(
            widthPx = (340 * density).roundToInt(),
            heightPx = (heightDp * density).roundToInt(),
            progress = progress,
            ringFrom = ringFrom,
            mode = live.plan.mode,
            dark = dark,
            warn = s.gpsLost,
        )
        if (heightDp == 30) {
            cacheKey = key
            cache = bmp
        }
        return bmp
    }
}
