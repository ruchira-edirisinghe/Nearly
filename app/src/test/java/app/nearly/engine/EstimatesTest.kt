package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import app.nearly.net.OpenServices
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EstimatesTest {
    private val fort = GeoPoint(6.9339, 79.8500)
    private val mirigama = GeoPoint(7.2414, 80.1270)
    private val carRoute = OpenServices.Route(53_713.0, 3_804.5, emptyList())
    private val routes = mapOf(OpenServices.Profile.CAR to carRoute)

    @Test
    fun carUsesRoute() {
        val e = Estimates.forMode(TravelMode.CAR, fort, mirigama, routes, emptyList())
        assertEquals(EstimateSource.ROUTE, e.source)
        assertEquals(3_804.5, e.durationS, 0.1)
    }

    @Test
    fun busIsSlowerThanCar() {
        val bus = Estimates.forMode(TravelMode.BUS, fort, mirigama, routes, emptyList())
        assertTrue(bus.durationS > carRoute.durationS)
    }

    @Test
    fun trainFallsBackToTypicalSpeed() {
        val e = Estimates.forMode(TravelMode.TRAIN, fort, mirigama, routes, emptyList())
        assertEquals(EstimateSource.TYPICAL, e.source)
        // ~46 km * 1.15 at 40 km/h is about 79 minutes.
        assertTrue("was ${e.durationS / 60} min", e.durationS / 60 in 70.0..90.0)
    }

    @Test
    fun trainLearnsFromHistory() {
        val straight = Geo.distance(fort, mirigama)
        val past = TripRecord(
            id = "1", destinationName = "Mirigama", destination = mirigama, mode = TravelMode.TRAIN,
            startedAt = 0, alarmAt = 90 * 60_000L, endedAt = 92 * 60_000L,
            startDistanceMeters = straight, outcome = TripOutcome.ARRIVED, radiusMeters = 2000,
        )
        val e = Estimates.forMode(TravelMode.TRAIN, fort, mirigama, routes, listOf(past))
        assertEquals(EstimateSource.HISTORY, e.source)
        // 90 min to the 2 km ring, plus ~4 min for the last 2 km.
        assertTrue("was ${e.durationS / 60} min", e.durationS / 60 in 92.0..96.0)
    }

    @Test
    fun historyIgnoresOtherDestinations() {
        val past = TripRecord(
            id = "1", destinationName = "Kandy", destination = GeoPoint(7.29, 80.63), mode = TravelMode.TRAIN,
            startedAt = 0, alarmAt = 150 * 60_000L, startDistanceMeters = 90_000.0, outcome = TripOutcome.ARRIVED, radiusMeters = 2000,
        )
        val e = Estimates.forMode(TravelMode.TRAIN, fort, mirigama, routes, listOf(past))
        assertEquals(EstimateSource.TYPICAL, e.source)
    }
}
