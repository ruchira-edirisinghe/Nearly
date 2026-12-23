package app.nearly.engine

import app.nearly.data.AlarmConfig
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.data.TriggerKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripEngineTest {
    // Colombo Fort station -> Mirigama station, about 46 km in a straight line (more by rail).
    private val fort = GeoPoint(6.9339, 79.8500)
    private val mirigama = GeoPoint(7.2414, 80.1270)

    private fun plan(alarm: AlarmConfig = AlarmConfig(), mode: TravelMode = TravelMode.TRAIN) =
        TripPlan("t", Place("Mirigama", mirigama), mode, alarm)

    /** Drives a straight-line trip at [kmh], one fix every [stepS] seconds, returning all events with their distance. */
    private fun ride(
        engine: TripEngine,
        kmh: Double = 45.0,
        stepS: Int = 10,
        accuracy: Double = 15.0,
        stopWhen: (TripEvent) -> Boolean = { it is TripEvent.Alarm },
    ): List<Pair<TripEvent, Double>> {
        val total = Geo.distance(fort, mirigama)
        val mps = kmh / 3.6
        val out = mutableListOf<Pair<TripEvent, Double>>()
        var t = 0L
        while (true) {
            val travelled = mps * t / 1000.0
            val f = (travelled / total).coerceAtMost(1.0)
            val p = Geo.interpolate(fort, mirigama, f)
            engine.onFix(Fix(p, accuracy, mps, t)).forEach { e ->
                out += e to Geo.distance(p, mirigama)
                if (stopWhen(e)) return out
            }
            if (f >= 1.0) return out
            t += stepS * 1000L
        }
    }

    @Test
    fun distanceColomboToMirigamaIsAbout46km() {
        val d = Geo.distance(fort, mirigama)
        assertTrue("was $d", d in 44_000.0..48_000.0)
    }

    @Test
    fun ringsInsideTwoKilometers() {
        val engine = TripEngine(plan(), 0)
        val events = ride(engine)
        val (alarm, at) = events.last()
        assertTrue(alarm is TripEvent.Alarm)
        assertEquals(AlarmReason.REACHED_RADIUS, (alarm as TripEvent.Alarm).reason)
        // Rings at most one fix-step (125 m at 45 km/h) after crossing 2 km, plus the accuracy margin.
        assertTrue("rang at $at", at in 1_800.0..2_010.0)
    }

    @Test
    fun preAlertComesBeforeAlarm() {
        val engine = TripEngine(plan(), 0)
        val events = ride(engine).map { it.first }
        val pre = events.indexOf(TripEvent.PreAlert)
        val alarm = events.indexOfFirst { it is TripEvent.Alarm }
        assertTrue(pre in 0 until alarm)
    }

    @Test
    fun ringsOnlyOnce() {
        val engine = TripEngine(plan(), 0)
        val alarms = ride(engine, stopWhen = { false }).count { it.first is TripEvent.Alarm }
        assertEquals(1, alarms)
    }

    @Test
    fun fuzzyFixRingsEarlyNotLate() {
        val engine = TripEngine(plan(), 0)
        // Half the 200 m uncertainty is taken off, so it rings around 2.1 km instead of 2.0 km.
        val (_, at) = ride(engine, stepS = 1, accuracy = 200.0).last()
        assertTrue("rang at $at", at in 2_050.0..2_101.0)
    }

    @Test
    fun timeTriggerRingsAboutEightMinutesOut() {
        val engine = TripEngine(plan(AlarmConfig(trigger = TriggerKind.TIME, minutesBefore = 8)), 0)
        val (alarm, at) = ride(engine, kmh = 45.0).last()
        assertEquals(AlarmReason.ETA_REACHED, (alarm as TripEvent.Alarm).reason)
        // 8 min at 45 km/h is 6 km of track; with the train route factor ~5.2 km straight line.
        assertTrue("rang at $at", at in 4_000.0..6_500.0)
    }

    @Test
    fun snoozeRingsAgainCloser() {
        val engine = TripEngine(plan(), 0, snoozeMeters = 500)
        var snoozed = false
        var secondAt: Double? = null
        ride(engine, stopWhen = { e ->
            if (e is TripEvent.Alarm && !snoozed) {
                snoozed = true
                engine.snooze(0)
                false
            } else e is TripEvent.Alarm
        }).lastOrNull { it.first is TripEvent.Alarm }?.let { secondAt = it.second }
        assertNotNull(secondAt)
        assertTrue("second ring at $secondAt", secondAt!! < 1_550.0)
    }

    @Test
    fun gpsLossStillRingsByEstimate() {
        val engine = TripEngine(plan(), 0)
        val mps = 45 / 3.6
        val total = Geo.distance(fort, mirigama)
        // Good fixes until 4 km out, then silence (tunnel, dead GPS).
        var t = 0L
        while (true) {
            val travelled = mps * t / 1000.0
            val p = Geo.interpolate(fort, mirigama, travelled / total)
            if (Geo.distance(p, mirigama) < 4_000) break
            engine.onFix(Fix(p, 15.0, mps, t))
            t += 10_000
        }
        var rang: TripEvent.Alarm? = null
        var lost = false
        repeat(60) {
            t += 10_000
            engine.onTick(t).forEach { e ->
                if (e is TripEvent.GpsLost) lost = true
                if (e is TripEvent.Alarm) rang = e
            }
            if (rang != null) return@repeat
        }
        assertTrue(lost)
        assertEquals(AlarmReason.ESTIMATED_GPS_LOST, rang?.reason)
    }

    @Test
    fun rejectsTeleportingFix() {
        val engine = TripEngine(plan(), 0)
        engine.onFix(Fix(fort, 10.0, 0.0, 0))
        val before = engine.snapshot.distanceM
        // 20 km jump in 10 s is impossible for a train.
        engine.onFix(Fix(Geo.interpolate(fort, mirigama, 0.5), 10.0, 0.0, 10_000))
        assertEquals(before, engine.snapshot.distanceM)
    }

    /** Leaves the station at rest, then holds [kmh], with fixes only as often as the engine asks for them. */
    private fun ridePolling(engine: TripEngine, kmh: Double): Pair<TripEvent.Alarm, Double>? {
        val total = Geo.distance(fort, mirigama)
        var t = 0L
        while (kmh / 3.6 * t / 1000.0 < total) {
            val p = Geo.interpolate(fort, mirigama, kmh / 3.6 * t / 1000.0 / total)
            engine.onFix(Fix(p, 15.0, if (t == 0L) 0.0 else kmh / 3.6, t)).forEach {
                if (it is TripEvent.Alarm) return it to Geo.distance(p, mirigama)
            }
            t += engine.policy().intervalMs
        }
        return null
    }

    @Test
    fun ringsInTimeOnAHighSpeedTrain() {
        for (kmh in listOf(160.0, 200.0, 300.0)) {
            val rang = ridePolling(TripEngine(plan(), 0), kmh)
            assertNotNull("missed the stop at $kmh km/h", rang)
            assertEquals(AlarmReason.REACHED_RADIUS, rang!!.first.reason)
            assertTrue("rang at ${rang.second} at $kmh km/h", rang.second in 1_500.0..2_010.0)
        }
    }

    @Test
    fun ringsWhenTheTripIsFasterThanTheChosenMode() {
        // "Walk" was picked, but they got on a bus.
        val rang = ridePolling(TripEngine(plan(mode = TravelMode.WALK), 0), 50.0)
        assertNotNull("missed the stop", rang)
        assertTrue("rang at ${rang!!.second}", rang.second in 1_500.0..2_010.0)
    }

    @Test
    fun ignoresAWrongPositionThatStaysPut() {
        // On-board Wi-Fi can report the place it was last mapped, over and over.
        val engine = TripEngine(plan(), 0)
        engine.onFix(Fix(fort, 15.0, 12.0, 0))
        for (t in 10_000L..120_000L step 10_000L) {
            val events = engine.onFix(Fix(mirigama, 40.0, null, t))
            assertTrue("rang after $t ms", events.none { it is TripEvent.Alarm })
        }
    }

    @Test
    fun pollsRarelyFarAwayAndOftenNearby() {
        val far = TripEngine(plan(), 0, batterySaver = true)
        far.onFix(Fix(fort, 10.0, 12.0, 0))
        val farPolicy = far.policy()
        assertTrue(farPolicy.intervalMs >= 60_000)
        assertFalse(farPolicy.highAccuracy)

        val near = TripEngine(plan(), 0)
        near.onFix(Fix(Geo.interpolate(fort, mirigama, 0.9), 10.0, 12.0, 0))
        val nearPolicy = near.policy()
        assertTrue(nearPolicy.highAccuracy)
        assertTrue(nearPolicy.intervalMs <= 30_000)
    }

    @Test
    fun noEtaBeforeMoving() {
        val engine = TripEngine(plan(mode = TravelMode.WALK).copy(routeDurationSeconds = null), 0)
        assertNull(engine.snapshot.etaSeconds)
    }

    /** Simulates the service: fixes arrive at the interval the engine asks for, ticks every 10 s. */
    private fun ridePolled(engine: TripEngine, minutes: Int, silentAfterMs: Long = Long.MAX_VALUE): List<Pair<Long, TripEvent>> {
        val total = Geo.distance(fort, mirigama)
        val out = mutableListOf<Pair<Long, TripEvent>>()
        var t = 0L
        var nextFix = 0L
        while (t <= minutes * 60_000L) {
            if (t >= nextFix && t < silentAfterMs) {
                val p = Geo.interpolate(fort, mirigama, (12.5 * t / 1000.0 / total).coerceAtMost(1.0))
                engine.onFix(Fix(p, 20.0, 12.5, t)).forEach { out += t to it }
                nextFix = t + engine.policy().intervalMs
            } else {
                engine.onTick(t).forEach { out += t to it }
            }
            t += 10_000
        }
        return out
    }

    @Test
    fun slowPollingFarAwayIsNotGpsLoss() {
        val engine = TripEngine(plan(), 0, batterySaver = true)
        val events = ridePolled(engine, minutes = 20)
        assertEquals(120_000L, engine.policy().intervalMs)
        assertTrue("false alerts: $events", events.none { it.second is TripEvent.GpsLost })
    }

    @Test
    fun realGpsLossFarAwayIsStillNoticed() {
        val engine = TripEngine(plan(), 0, batterySaver = true)
        // Fixes stop after 5 minutes, about 40 km out.
        val events = ridePolled(engine, minutes = 15, silentAfterMs = 5 * 60_000L)
        val lostAt = events.firstOrNull { it.second is TripEvent.GpsLost }?.first
        assertNotNull(lostAt)
        // Last fix was at or before 5 min; with a 2 min poll the alert comes within ~4.5 min of it.
        assertTrue("lost at $lostAt", lostAt!! <= 10 * 60_000L)
    }
}
