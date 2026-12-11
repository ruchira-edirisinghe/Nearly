package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 11)
    private fun at(day: LocalDate, hour: Int) = day.atTime(hour, 0).toInstant(zone).toEpochMilli()

    private fun trip(id: String, day: LocalDate, minutes: Long, outcome: TripOutcome, name: String = "Mirigama", mode: TravelMode = TravelMode.TRAIN) =
        TripRecord(
            id = id, destinationName = name, destination = GeoPoint(7.24, 80.12), mode = mode,
            startedAt = at(day, 8), endedAt = at(day, 8) + minutes * 60_000,
            alarmAt = at(day, 8) + (minutes - 4) * 60_000,
            startDistanceMeters = 46_000.0, travelledMeters = 50_000.0, outcome = outcome, radiusMeters = 2000,
        )

    @Test
    fun totalsAndBars() {
        val history = listOf(
            trip("a", today, 80, TripOutcome.ARRIVED),
            trip("b", today.minusDays(1), 90, TripOutcome.ARRIVED),
            trip("c", today.minusDays(1), 20, TripOutcome.CANCELLED, name = "Kandy", mode = TravelMode.BUS),
            trip("old", today.minusDays(30), 70, TripOutcome.ARRIVED),
            trip("live", today, 5, TripOutcome.IN_PROGRESS),
        )
        val s = StatsCalc.compute(history, today, zone)
        assertEquals(4, s.trips)
        assertEquals(3, s.arrived)
        assertEquals(260.0, s.totalMinutes, 0.01)
        assertEquals(200.0, s.totalKm, 0.01)
        assertEquals(7, s.last7.size)
        assertEquals(today, s.last7.last().date)
        assertEquals(1, s.last7.last().trips)
        assertEquals(2, s.last7[5].trips)
        assertEquals(110.0, s.last7[5].minutes, 0.01)
        assertEquals("Mirigama", s.topPlaces.first().name)
        assertEquals(80.0, s.topPlaces.first().typicalMinutes!!, 0.01)
        assertEquals(4.0, s.avgHeadsUpMinutes!!, 0.01)
        assertEquals(3, s.byMode[TravelMode.TRAIN])
        assertEquals(90.0, s.longestMinutes!!, 0.01)
    }

    @Test
    fun emptyHistory() {
        val s = StatsCalc.compute(emptyList(), today, zone)
        assertEquals(0, s.trips)
        assertEquals(null, s.avgHeadsUpMinutes)
        assertEquals(7, s.last7.size)
    }
}
