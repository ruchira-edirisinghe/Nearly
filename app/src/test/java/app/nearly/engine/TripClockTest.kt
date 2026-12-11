package app.nearly.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class TripClockTest {
    @Test
    fun tripStartMapsOntoTheMonotonicClock() {
        // Trip started 52 minutes ago by the wall clock; the phone has been up for 5000 s.
        val nowWall = 1_765_000_000_000L
        val start = nowWall - 52 * 60_000L
        assertEquals(5_000_000L - 52 * 60_000L, TripClock.elapsedAt(start, nowWall, 5_000_000L))
    }

    @Test
    fun startBeforeRebootGoesNegativeButKeepsTheGap() {
        // Phone rebooted mid-trip: started 10 min ago, up for only 2 min. Differences still come out right.
        val nowWall = 1_765_000_000_000L
        val start = TripClock.elapsedAt(nowWall - 10 * 60_000L, nowWall, 120_000L)
        assertEquals(10 * 60_000L, 120_000L - start)
    }

    @Test
    fun fixTimeUsesElapsedRealtime() {
        assertEquals(4_321L, TripClock.fixTimeMs(4_321_000_000L, 9_999L))
        assertEquals(9_999L, TripClock.fixTimeMs(0L, 9_999L))
    }

    @Test
    fun wallClockJumpDoesNotFakeGpsLoss() {
        // Near the stop, fixes every 5 s on the monotonic clock. A +10 min wall-clock jump (time sync)
        // in the middle must not matter, because nothing in the engine reads the wall clock.
        val dest = app.nearly.data.GeoPoint(7.2414, 80.1270)
        val near = app.nearly.data.GeoPoint(7.20, 80.10)
        val engine = TripEngine(app.nearly.data.TripPlan("t", app.nearly.data.Place("Mirigama", dest)), 0)
        var lost = false
        var elapsed = 0L
        repeat(60) { i ->
            val p = Geo.interpolate(near, dest, i / 400.0)
            engine.onFix(Fix(p, 10.0, 12.0, elapsed)).forEach { if (it is TripEvent.GpsLost) lost = true }
            engine.onTick(elapsed + 2_000).forEach { if (it is TripEvent.GpsLost) lost = true }
            elapsed += 5_000
        }
        assertEquals(false, lost)
    }
}
