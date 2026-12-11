package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripOutcome
import app.nearly.data.TripRecord
import app.nearly.net.OpenServices.Profile
import app.nearly.net.OpenServices.Route

enum class EstimateSource(val label: String) {
    HISTORY("Your usual"),
    ROUTE("Route"),
    TYPICAL("Estimate"),
}

data class ModeEstimate(
    val mode: TravelMode,
    val distanceM: Double,
    val durationS: Double,
    val source: EstimateSource,
)

/**
 * Distance and time for each travel mode. Uses, in order of trust:
 *  1. your own past trips to the same place by the same mode (best for trains and buses),
 *  2. an OSRM road route (car, bike, foot; bus and motorbike are scaled from car),
 *  3. straight-line distance with a typical speed.
 */
object Estimates {
    fun profileFor(mode: TravelMode): Profile? = when (mode) {
        TravelMode.CAR, TravelMode.BUS, TravelMode.MOTORBIKE -> Profile.CAR
        TravelMode.BICYCLE -> Profile.BIKE
        TravelMode.WALK -> Profile.FOOT
        TravelMode.TRAIN -> null
    }

    fun forMode(
        mode: TravelMode,
        origin: GeoPoint,
        destination: GeoPoint,
        routes: Map<Profile, Route?>,
        history: List<TripRecord>,
    ): ModeEstimate {
        val straight = Geo.distance(origin, destination)
        val route = profileFor(mode)?.let { routes[it] }
        val distance = route?.distanceM ?: (straight * TripEngine.defaultRouteFactor(mode))

        fromHistory(mode, straight, destination, history)?.let { secs ->
            return ModeEstimate(mode, distance, secs, EstimateSource.HISTORY)
        }
        if (route != null) {
            val secs = when (mode) {
                TravelMode.BUS -> route.durationS * 1.6 // stops, traffic, slower vehicle
                TravelMode.MOTORBIKE -> route.durationS * 0.9 // filters through traffic
                else -> route.durationS
            }
            return ModeEstimate(mode, route.distanceM, secs, EstimateSource.ROUTE)
        }
        return ModeEstimate(mode, distance, distance / (mode.typicalKmh / 3.6), EstimateSource.TYPICAL)
    }

    /** Median time of up to 5 recent arrivals near [destination] from a similar distance, scaled to today's distance. */
    fun fromHistory(mode: TravelMode, straightNow: Double, destination: GeoPoint, history: List<TripRecord>): Double? {
        val samples = history.asSequence()
            .filter { it.mode == mode && it.outcome == TripOutcome.ARRIVED && it.startDistanceMeters > 1000 }
            .filter { Geo.distance(it.destination, destination) < 1500 }
            .filter { it.startDistanceMeters in straightNow * 0.75..straightNow * 1.33 }
            .mapNotNull { r ->
                val end = r.alarmAt ?: r.endedAt ?: return@mapNotNull null
                val secs = (end - r.startedAt) / 1000.0
                // Alarm rang at the radius, so add the last stretch at the trip's average pace.
                val pace = secs / (r.startDistanceMeters - r.radiusMeters).coerceAtLeast(500.0)
                val full = secs + r.radiusMeters * pace
                full * (straightNow / r.startDistanceMeters)
            }
            .filter { it > 60 }
            .take(5)
            .sorted()
            .toList()
        if (samples.isEmpty()) return null
        return samples[samples.size / 2]
    }
}
