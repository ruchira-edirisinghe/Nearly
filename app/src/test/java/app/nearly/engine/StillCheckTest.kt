package app.nearly.engine

import app.nearly.data.AlarmConfig
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StillCheckTest {
    private val fort = GeoPoint(6.9339, 79.8500)
    private val mirigama = GeoPoint(7.2414, 80.1270)

    @Test
    fun asksWhenThePositionStopsChanging() {
        val still = StillCheck()
        still.onPosition(fort, 0)
        assertFalse(still.due(119_000, 120_000))
        still.onPosition(fort, 120_000)
        assertTrue(still.due(120_000, 120_000))
        assertFalse("asked twice in a row", still.due(121_000, 120_000))
        assertTrue(still.due(240_000, 120_000))
    }

    @Test
    fun staysQuietWhileMoving() {
        val still = StillCheck()
        for (i in 0..60) {
            val t = i * 10_000L
            still.onPosition(Geo.interpolate(fort, mirigama, i / 100.0), t)
            assertFalse("asked at $t", still.due(t, 2_000))
        }
    }

    @Test
    fun neverAsksBeforeTheFirstPosition() {
        assertFalse(StillCheck().due(1_000_000, 2_000))
    }

    @Test
    fun noticesAStuckPositionUntilItMovesAgain() {
        val still = StillCheck()
        still.onPosition(fort, 0)
        still.onGps(Geo.interpolate(fort, mirigama, 0.001), 15.0) // about 46 m: just GPS noise
        assertFalse(still.stuck)
        still.onGps(Geo.interpolate(fort, mirigama, 0.05), 15.0)
        assertTrue(still.stuck)
        still.onPosition(Geo.interpolate(fort, mirigama, 0.06), 10_000)
        assertFalse(still.stuck)
    }

    /** Play services keeps repeating the platform while the train is already doing [kmh]. */
    private fun rideWithStuckPosition(kmh: Double): Double? {
        val plan = TripPlan("t", Place("Mirigama", mirigama), TravelMode.TRAIN, AlarmConfig())
        val engine = TripEngine(plan, 0)
        val still = StillCheck()
        val total = Geo.distance(fort, mirigama)
        fun at(t: Long) = Geo.interpolate(fort, mirigama, (kmh / 3.6 * t / 1000.0 / total).coerceAtMost(1.0))
        var stuckAt = 0L
        var gpsUntil = -1L
        var t = 0L
        while (kmh / 3.6 * t / 1000.0 < total) {
            val events = mutableListOf<TripEvent>()
            if (t >= stuckAt) {
                still.onPosition(fort, t)
                if (!still.stuck) events += engine.onFix(Fix(fort, 10.0, 0.0, t))
                stuckAt = t + engine.policy().intervalMs
            }
            if (still.due(t, engine.policy().intervalMs)) gpsUntil = t + 20_000
            if (t + 500 <= gpsUntil) {
                events += engine.onFix(Fix(at(t + 500), 10.0, kmh / 3.6, t + 500, direct = true))
                if (!engine.doubting) {
                    still.onGps(at(t + 500), 10.0)
                    gpsUntil = -1
                }
            }
            if (events.any { it is TripEvent.Alarm }) return Geo.distance(at(t), mirigama)
            t += 1_000
        }
        return null
    }

    @Test
    fun ringsEvenIfPlayServicesNeverNoticesTheTrainLeft() {
        for (kmh in listOf(60.0, 100.0, 200.0, 300.0)) {
            val at = rideWithStuckPosition(kmh)
            assertTrue("missed the stop at $kmh km/h", at != null)
            assertTrue("rang at $at at $kmh km/h", at!! in 1_000.0..2_050.0)
        }
    }
}
