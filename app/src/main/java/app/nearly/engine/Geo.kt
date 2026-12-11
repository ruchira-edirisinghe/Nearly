package app.nearly.engine

import app.nearly.data.GeoPoint
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    private const val EARTH_RADIUS_M = 6_371_008.8

    /** Great-circle distance in meters. */
    fun distance(a: GeoPoint, b: GeoPoint): Double {
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Straight-line interpolation between two nearby points; used by tests and the route simulator. */
    fun interpolate(a: GeoPoint, b: GeoPoint, fraction: Double): GeoPoint =
        GeoPoint(a.lat + (b.lat - a.lat) * fraction, a.lng + (b.lng - a.lng) * fraction)
}

object Fmt {
    fun distance(meters: Double?): String = when {
        meters == null -> "--"
        meters < 1000 -> "${(meters / 10).roundToInt() * 10} m"
        meters < 10_000 -> String.format("%.1f km", meters / 1000)
        else -> "${(meters / 1000).roundToInt()} km"
    }

    fun duration(seconds: Double?): String {
        if (seconds == null || seconds.isNaN() || seconds.isInfinite()) return "--"
        val total = seconds.roundToInt().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        return when {
            h > 0 -> "${h}h ${m}m"
            m > 0 -> "${m} min"
            else -> "<1 min"
        }
    }

    fun speedKmh(mps: Double): String = "${(mps * 3.6).roundToInt()} km/h"

    /** Distance as it should be read aloud: "800 metres", "2.5 kilometres", "12 kilometres". */
    fun spokenDistance(meters: Double?): String? = when {
        meters == null -> null
        meters < 1000 -> "${maxOf(50, (meters / 50).roundToInt() * 50)} metres"
        meters < 10_000 -> {
            val km = (meters / 100).roundToInt() / 10.0
            if (km == km.toInt().toDouble()) "${km.toInt()} kilometres" else "$km kilometres"
        }
        else -> "${(meters / 1000).roundToInt()} kilometres"
    }

    /** What the alarm says out loud, e.g. "Wake up. Fort Station is 1.5 kilometres away." */
    fun announcement(place: String, meters: Double?): String =
        spokenDistance(meters)?.let { "Wake up. $place is $it away." } ?: "Wake up. You're almost at $place."
}
