package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

/** A trip you tend to take around this time of day. */
data class Suggestion(
    val name: String,
    val point: GeoPoint,
    val mode: TravelMode,
    /** How many past trips back this up. */
    val times: Int,
    val typicalMinutes: Double?,
)

/**
 * Spots routines in the trip history: same kind of day (weekday or weekend), started within
 * [windowMinutes] of the current time, at least [minTrips] times. Pure, so it's unit-tested.
 */
object Suggest {
    fun usual(
        history: List<TripRecord>,
        now: LocalDateTime,
        zone: ZoneId = ZoneId.systemDefault(),
        windowMinutes: Int = 90,
        minTrips: Int = 2,
    ): Suggestion? {
        val nowMin = now.hour * 60 + now.minute
        val weekend = now.dayOfWeek.isWeekend()
        val matching = history.filter { r ->
            if (r.outcome != TripOutcome.ARRIVED) return@filter false
            val t = Instant.ofEpochMilli(r.startedAt).atZone(zone).toLocalDateTime()
            if (t.dayOfWeek.isWeekend() != weekend) return@filter false
            val diff = abs(t.hour * 60 + t.minute - nowMin)
            minOf(diff, 24 * 60 - diff) <= windowMinutes
        }
        // Group trips that ended up at the same spot, even if the pin moved a little.
        val groups = mutableListOf<MutableList<TripRecord>>()
        for (r in matching) {
            val g = groups.firstOrNull { Geo.distance(it.first().destination, r.destination) < 500 }
            if (g != null) g += r else groups += mutableListOf(r)
        }
        val best = groups.filter { it.size >= minTrips }
            .maxWithOrNull(compareBy<List<TripRecord>> { it.size }.thenBy { g -> g.maxOf { it.startedAt } })
            ?: return null
        val latest = best.maxBy { it.startedAt }
        val mode = best.groupingBy { it.mode }.eachCount().maxBy { it.value }.key
        val minutes = best.mapNotNull(StatsCalc::durationMinutes).sorted()
        return Suggestion(latest.destinationName, latest.destination, mode, best.size, minutes.getOrNull(minutes.size / 2))
    }

    private fun DayOfWeek.isWeekend() = this == DayOfWeek.SATURDAY || this == DayOfWeek.SUNDAY
}
