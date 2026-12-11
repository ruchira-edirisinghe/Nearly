package app.nearly.engine

import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayBar(val date: LocalDate, val trips: Int, val minutes: Double)

data class PlaceStat(val name: String, val trips: Int, val typicalMinutes: Double?)

data class TripStats(
    val trips: Int,
    val arrived: Int,
    val totalMinutes: Double,
    val totalKm: Double,
    val byMode: Map<TravelMode, Int>,
    val last7: List<DayBar>,
    val topPlaces: List<PlaceStat>,
    /** Average minutes the alarm rang before the trip was ended at the destination. */
    val avgHeadsUpMinutes: Double?,
    val longestMinutes: Double?,
)

/** Numbers for the Stats screen. Pure so it's tested without Android. */
object StatsCalc {
    fun durationMinutes(r: TripRecord): Double? = r.endedAt?.let { (it - r.startedAt) / 60_000.0 }

    fun compute(history: List<TripRecord>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): TripStats {
        val done = history.filter { it.outcome != TripOutcome.IN_PROGRESS }
        val arrived = done.filter { it.outcome == TripOutcome.ARRIVED }
        fun dateOf(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

        val last7 = (6 downTo 0).map { back ->
            val day = today.minusDays(back.toLong())
            val those = done.filter { dateOf(it.startedAt) == day }
            DayBar(day, those.size, those.sumOf { durationMinutes(it) ?: 0.0 })
        }
        val topPlaces = arrived.groupBy { it.destinationName }
            .map { (name, trips) ->
                val mins = trips.mapNotNull(::durationMinutes).sorted()
                PlaceStat(name, trips.size, mins.getOrNull(mins.size / 2))
            }
            .sortedByDescending { it.trips }
            .take(5)
        val headsUp = arrived.mapNotNull { r ->
            val a = r.alarmAt ?: return@mapNotNull null
            val e = r.endedAt ?: return@mapNotNull null
            ((e - a) / 60_000.0).takeIf { it >= 0 }
        }
        return TripStats(
            trips = done.size,
            arrived = arrived.size,
            totalMinutes = done.sumOf { durationMinutes(it) ?: 0.0 },
            totalKm = done.sumOf { it.travelledMeters } / 1000.0,
            byMode = done.groupingBy { it.mode }.eachCount(),
            last7 = last7,
            topPlaces = topPlaces,
            avgHeadsUpMinutes = headsUp.takeIf { it.isNotEmpty() }?.average(),
            longestMinutes = done.mapNotNull(::durationMinutes).maxOrNull(),
        )
    }
}
