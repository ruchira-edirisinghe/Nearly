package app.nearly.data

import kotlinx.serialization.Serializable

@Serializable
data class GeoPoint(val lat: Double, val lng: Double)

@Serializable
data class Place(
    val name: String,
    val point: GeoPoint,
    val address: String? = null,
)

/** How you are travelling. Drives the speed fallback and, later, the Routes API mode. */
@Serializable
enum class TravelMode(
    val label: String,
    /** Typical average speed in km/h, used when GPS speed and route data are missing. */
    val typicalKmh: Double,
    /** Fastest realistic speed in km/h, used to make sure we never sleep past the boundary. */
    val maxKmh: Double,
) {
    TRAIN("Train", 40.0, 100.0),
    BUS("Bus", 25.0, 80.0),
    CAR("Car", 40.0, 120.0),
    MOTORBIKE("Bike", 35.0, 100.0),
    BICYCLE("Cycle", 14.0, 35.0),
    WALK("Walk", 4.8, 8.0),
}

/** What makes the main alarm ring. */
@Serializable
enum class TriggerKind { DISTANCE, TIME }

@Serializable
data class AlarmConfig(
    /** Main alarm rings inside this radius (DISTANCE) ... */
    val radiusMeters: Int = 2000,
    /** ... or this many minutes before the estimated arrival (TIME). */
    val minutesBefore: Int = 8,
    val trigger: TriggerKind = TriggerKind.DISTANCE,
    /** Gentle heads-up notification further out, or null for none. */
    val preAlertMeters: Int? = 5000,
    val vibrate: Boolean = true,
    /** Start quiet and ramp the volume up over ~30 s. */
    val gradualVolume: Boolean = true,
    /** Ring tone URI, or null for the system default alarm sound. */
    val soundUri: String? = null,
    /** If GPS goes silent long enough that we may have passed the boundary, ring anyway. */
    val ringOnGpsLoss: Boolean = true,
    /** Read the stop's name and distance out loud between rings. */
    val speak: Boolean = true,
    /** Flash the camera torch while ringing, for noisy carriages and deep sleepers. */
    val flash: Boolean = false,
)

@Serializable
data class TripPlan(
    val id: String,
    val destination: Place,
    val mode: TravelMode = TravelMode.TRAIN,
    val alarm: AlarmConfig = AlarmConfig(),
    /** Road/rail distance from the Routes API at planning time, if known. */
    val routeDistanceMeters: Int? = null,
    /** Route duration from the Routes API at planning time, if known. */
    val routeDurationSeconds: Int? = null,
    val origin: GeoPoint? = null,
)

@Serializable
enum class TripOutcome { ARRIVED, CANCELLED, IN_PROGRESS }

/** A finished (or interrupted) trip, kept for history and stats. */
@Serializable
data class TripRecord(
    val id: String,
    val destinationName: String,
    val destination: GeoPoint,
    val mode: TravelMode,
    val startedAt: Long,
    val endedAt: Long? = null,
    val alarmAt: Long? = null,
    val startDistanceMeters: Double,
    val travelledMeters: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val outcome: TripOutcome = TripOutcome.IN_PROGRESS,
    val radiusMeters: Int,
)

@Serializable
data class Favorite(
    val id: String,
    val place: Place,
    val emoji: String = "📍",
    val defaultMode: TravelMode = TravelMode.TRAIN,
    val radiusMeters: Int = 2000,
)

@Serializable
enum class ThemeChoice { SYSTEM, LIGHT, DARK }

@Serializable
data class Settings(
    /** What to call you, or blank. Only ever shown in the app. */
    val name: String = "",
    val defaults: AlarmConfig = AlarmConfig(),
    val defaultMode: TravelMode = TravelMode.TRAIN,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    /** Trade a little accuracy far from the destination for battery. */
    val batterySaver: Boolean = true,
    /** Distance the "snooze" button adds before ringing again, in meters. */
    val snoozeMeters: Int = 500,
    val onboardingDone: Boolean = false,
    /** Look for a new version on GitHub every time the app opens. */
    val checkUpdates: Boolean = true,
    /** A version the user chose to skip, so it isn't offered again on every open. */
    val skippedUpdate: String? = null,
) {
    companion object {
        const val MAX_NAME = 30
    }
}

/** A plain alarm clock: rings at a time of day, once or on chosen weekdays. */
@Serializable
data class ClockAlarm(
    val id: String,
    val hour: Int,
    val minute: Int,
    /** ISO weekdays it repeats on (1 = Monday ... 7 = Sunday); empty means ring once. */
    val days: List<Int> = emptyList(),
    val label: String = "",
    val enabled: Boolean = true,
)
