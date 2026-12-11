package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class SuggestTest {
    private val zone: ZoneId = ZoneOffset.ofHoursMinutes(5, 30)
    private val fort = GeoPoint(6.9339, 79.8500)
    private val mirigama = GeoPoint(7.2414, 80.1270)

    private fun trip(at: LocalDateTime, to: GeoPoint, name: String, mode: TravelMode = TravelMode.TRAIN, outcome: TripOutcome = TripOutcome.ARRIVED): TripRecord {
        val start = at.atZone(zone).toInstant().toEpochMilli()
        return TripRecord(
            id = "$name-$at", destinationName = name, destination = to, mode = mode,
            startedAt = start, endedAt = start + 80 * 60_000L, startDistanceMeters = 50_000.0,
            outcome = outcome, radiusMeters = 2000,
        )
    }

    // Mon 8 Dec 2025 onward.
    private fun day(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2025, 12, d, h, m)

    @Test
    fun picksTheMorningCommute() {
        val history = listOf(
            trip(day(8, 7, 40), fort, "Colombo Fort"),
            trip(day(9, 7, 55), fort, "Colombo Fort"),
            trip(day(10, 7, 30), GeoPoint(6.9345, 79.8505), "Fort"),
            trip(day(9, 18, 10), mirigama, "Mirigama"),
            trip(day(10, 18, 0), mirigama, "Mirigama"),
        )
        val s = Suggest.usual(history, day(11, 8, 0), zone)!!
        assertEquals("Fort", s.name)
        assertEquals(3, s.times)
        assertEquals(TravelMode.TRAIN, s.mode)
        assertEquals(80.0, s.typicalMinutes!!, 0.01)

        assertEquals("Mirigama", Suggest.usual(history, day(11, 17, 30), zone)!!.name)
    }

    @Test
    fun needsARoutineNotAOneOff() {
        val history = listOf(
            trip(day(8, 7, 40), fort, "Colombo Fort"),
            trip(day(9, 7, 50), fort, "Colombo Fort", outcome = TripOutcome.CANCELLED),
        )
        assertNull(Suggest.usual(history, day(11, 8, 0), zone))
    }

    @Test
    fun weekendsAreTheirOwnRoutine() {
        val history = listOf(trip(day(8, 7, 40), fort, "Fort"), trip(day(9, 7, 50), fort, "Fort"))
        // Saturday 13 Dec.
        assertNull(Suggest.usual(history, day(13, 8, 0), zone))
    }

    @Test
    fun windowWrapsPastMidnight() {
        val history = listOf(trip(day(8, 23, 40), mirigama, "Mirigama"), trip(day(9, 0, 10), mirigama, "Mirigama"))
        assertEquals("Mirigama", Suggest.usual(history, day(10, 23, 55), zone)?.name)
    }
}
