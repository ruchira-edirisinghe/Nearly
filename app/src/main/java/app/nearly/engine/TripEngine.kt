package app.nearly.engine

import app.nearly.data.GeoPoint
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.data.TriggerKind
import kotlin.math.max
import kotlin.math.min

/** One location reading. */
data class Fix(
    val point: GeoPoint,
    val accuracyM: Double,
    /** Speed reported by the GPS chip, if any. */
    val speedMps: Double?,
    val timeMs: Long,
)

/** How the tracking service should ask for the next location updates. */
data class LocationPolicy(val intervalMs: Long, val highAccuracy: Boolean)

enum class AlarmReason { REACHED_RADIUS, ETA_REACHED, ESTIMATED_GPS_LOST, SNOOZE_OVER }

sealed interface TripEvent {
    data object PreAlert : TripEvent
    data class Alarm(val reason: AlarmReason) : TripEvent
    data object GpsLost : TripEvent
    data object GpsBack : TripEvent
}

/** Snapshot the UI and the notification show. */
data class TripSnapshot(
    val distanceM: Double? = null,
    /** Straight-line distance at the first fix, for the progress ring. */
    val startDistanceM: Double? = null,
    val etaSeconds: Double? = null,
    val speedMps: Double = 0.0,
    val accuracyM: Double? = null,
    val travelledM: Double = 0.0,
    val maxSpeedMps: Double = 0.0,
    val lastFixMs: Long? = null,
    val gpsLost: Boolean = false,
    val preAlertFired: Boolean = false,
    val alarmFired: Boolean = false,
    val snoozed: Boolean = false,
    /** True while the distance is a dead-reckoning estimate because GPS is silent. */
    val estimated: Boolean = false,
) {
    val progress: Float
        get() {
            val s = startDistanceM ?: return 0f
            val d = distanceM ?: return 0f
            if (s <= 0) return 1f
            return (1 - d / s).toFloat().coerceIn(0f, 1f)
        }
}

/**
 * Decides when to ring. Pure Kotlin: no Android types, so it is unit-tested directly.
 *
 * The approach:
 *  - Straight-line distance to the pin, minus half the GPS uncertainty, is compared with the
 *    radius, so a fuzzy fix rings slightly early rather than late.
 *  - The ETA uses the trip's own average speed once there is enough data (trains stop at stations,
 *    so the long-run average beats the instantaneous speed), times a route factor that turns the
 *    straight line into track/road distance.
 *  - Location update frequency follows the worst-case time to the boundary at the mode's top speed,
 *    so far away it checks rarely and near the boundary every couple of seconds.
 *  - If GPS goes quiet, it keeps estimating with the last speed and rings if we may have passed.
 */
class TripEngine(
    private val plan: TripPlan,
    private val startedAtMs: Long,
    private val batterySaver: Boolean = true,
    private val snoozeMeters: Int = 500,
) {
    var snapshot = TripSnapshot()
        private set

    private var lastAccepted: Fix? = null
    private var smoothedSpeed = 0.0
    private var snoozeUntilM: Double? = null
    private var snoozedAtMs: Long? = null
    private var routeFactor: Double = defaultRouteFactor(plan.mode)
    /** Update interval we asked for after the last good fix; GPS only counts as lost after missing a few of these. */
    private var expectedGapMs: Long = 0L

    private val alarm = plan.alarm
    private val mode = plan.mode

    /** Feed a new location. Returns the events it caused, in order. */
    fun onFix(fix: Fix): List<TripEvent> {
        val events = mutableListOf<TripEvent>()
        val prev = lastAccepted
        if (!accept(fix, prev)) return onTick(fix.timeMs)

        val dist = Geo.distance(fix.point, plan.destination.point)
        if (snapshot.startDistanceM == null) {
            routeFactor = initialRouteFactor(dist)
        }

        var travelled = snapshot.travelledM
        if (prev != null) {
            val hop = Geo.distance(prev.point, fix.point)
            val dt = (fix.timeMs - prev.timeMs) / 1000.0
            if (hop > max(15.0, min(prev.accuracyM, fix.accuracyM) * 0.5)) travelled += hop
            val derived = if (dt > 0) hop / dt else 0.0
            val instant = fix.speedMps?.takeIf { it >= 0 } ?: derived
            smoothedSpeed = if (smoothedSpeed == 0.0) instant else smoothedSpeed * 0.6 + instant * 0.4
        } else {
            smoothedSpeed = fix.speedMps?.takeIf { it >= 0 } ?: 0.0
        }
        lastAccepted = fix

        if (snapshot.gpsLost) events += TripEvent.GpsBack

        snapshot = snapshot.copy(
            distanceM = dist,
            startDistanceM = snapshot.startDistanceM ?: dist,
            speedMps = smoothedSpeed,
            accuracyM = fix.accuracyM,
            travelledM = travelled,
            maxSpeedMps = max(snapshot.maxSpeedMps, smoothedSpeed),
            lastFixMs = fix.timeMs,
            gpsLost = false,
            estimated = false,
        )
        snapshot = snapshot.copy(etaSeconds = eta(dist, fix.timeMs))
        events += evaluate(effective(dist, fix.accuracyM), fix.timeMs, estimated = false)
        expectedGapMs = policy().intervalMs
        return events
    }

    /** Call every few seconds even without fixes, so GPS loss and snooze timeouts are noticed. */
    fun onTick(nowMs: Long): List<TripEvent> {
        val events = mutableListOf<TripEvent>()
        val last = lastAccepted ?: return events
        val silentMs = nowMs - last.timeMs

        // Snooze also ends after a few minutes, in case we stopped moving (station stop).
        val snoozedAt = snoozedAtMs
        if (snapshot.snoozed && snoozedAt != null && nowMs - snoozedAt >= SNOOZE_MAX_MS) {
            events += ring(AlarmReason.SNOOZE_OVER)
        }

        if (silentMs < lostAfterMs()) return events
        if (!snapshot.gpsLost) events += TripEvent.GpsLost

        // Dead reckoning: assume we kept going at the faster of our recent and average speed.
        val lastDist = Geo.distance(last.point, plan.destination.point)
        val speed = max(smoothedSpeed, averageSpeed(nowMs) ?: 0.0)
        val estimate = max(0.0, lastDist - speed * silentMs / 1000.0 / routeFactor)
        snapshot = snapshot.copy(
            gpsLost = true,
            estimated = true,
            distanceM = estimate,
            etaSeconds = eta(estimate, nowMs),
        )
        if (alarm.ringOnGpsLoss) events += evaluate(estimate, nowMs, estimated = true)
        return events
    }

    /** Ring again after moving [snoozeMeters] closer, or after a few minutes, whichever is first. */
    fun snooze(nowMs: Long) {
        val d = snapshot.distanceM ?: return
        snoozeUntilM = max(MIN_SNOOZE_TARGET_M, d - snoozeMeters)
        snoozedAtMs = nowMs
        snapshot = snapshot.copy(snoozed = true)
    }

    fun policy(): LocationPolicy {
        val dist = snapshot.distanceM ?: return LocationPolicy(2_000, true)
        val toBoundary = dist - boundaryMeters()
        if (snapshot.alarmFired && !snapshot.snoozed) return LocationPolicy(5_000, true)
        // Worst case: how soon could we hit the boundary at this mode's top speed?
        val worstSeconds = max(0.0, toBoundary) / (mode.maxKmh / 3.6)
        val ceiling = if (batterySaver) 120_000L else 45_000L
        val interval = (worstSeconds * 1000 * 0.25).toLong().coerceIn(2_000L, ceiling)
        val high = toBoundary < 5_000 || worstSeconds < 8 * 60 || snapshot.snoozed
        return LocationPolicy(interval, high)
    }

    /**
     * How long without a fix before GPS counts as lost: 90 s, or two missed updates plus slack when
     * we're deliberately polling slowly far from the destination (battery saver asks every 2 min).
     */
    fun lostAfterMs(): Long = max(GPS_LOST_AFTER_MS, expectedGapMs * 2 + 30_000)

    /** Distance from the pin at which the main alarm is expected to ring. */
    fun boundaryMeters(): Double = when (alarm.trigger) {
        TriggerKind.DISTANCE -> alarm.radiusMeters.toDouble()
        TriggerKind.TIME -> {
            val speed = etaSpeed(lastAccepted?.timeMs ?: startedAtMs)
            max(MIN_TIME_TRIGGER_M, speed * alarm.minutesBefore * 60 / routeFactor)
        }
    }

    // --- internals ---------------------------------------------------------------------------

    private fun accept(fix: Fix, prev: Fix?): Boolean {
        if (fix.accuracyM > MAX_ACCURACY_M) {
            // Accept a coarse fix only when we have nothing recent: better than flying blind.
            return prev == null || fix.timeMs - prev.timeMs > lostAfterMs()
        }
        if (prev == null) return true
        val dt = (fix.timeMs - prev.timeMs) / 1000.0
        if (dt <= 0) return false
        // Reject teleports that a vehicle of this mode can't do, unless accuracy explains them.
        val hop = Geo.distance(prev.point, fix.point) - fix.accuracyM - prev.accuracyM
        return hop / dt <= mode.maxKmh / 3.6 * 1.5
    }

    private fun effective(dist: Double, accuracy: Double) = max(0.0, dist - min(accuracy, 300.0) * 0.5)

    private fun evaluate(effectiveDist: Double, nowMs: Long, estimated: Boolean): List<TripEvent> {
        val events = mutableListOf<TripEvent>()
        val pre = alarm.preAlertMeters
        if (!snapshot.preAlertFired && pre != null && pre > boundaryMeters() &&
            effectiveDist <= pre && (snapshot.startDistanceM ?: Double.MAX_VALUE) > pre
        ) {
            snapshot = snapshot.copy(preAlertFired = true)
            events += TripEvent.PreAlert
        }

        if (snapshot.alarmFired && !snapshot.snoozed) return events

        if (snapshot.snoozed) {
            val target = snoozeUntilM ?: return events
            if (effectiveDist <= target) events += ring(AlarmReason.SNOOZE_OVER)
            return events
        }

        val reached = when (alarm.trigger) {
            TriggerKind.DISTANCE -> effectiveDist <= alarm.radiusMeters
            TriggerKind.TIME -> {
                val e = snapshot.etaSeconds
                (e != null && e <= alarm.minutesBefore * 60) || effectiveDist <= MIN_TIME_TRIGGER_M
            }
        }
        if (reached) {
            val reason = when {
                estimated -> AlarmReason.ESTIMATED_GPS_LOST
                alarm.trigger == TriggerKind.TIME -> AlarmReason.ETA_REACHED
                else -> AlarmReason.REACHED_RADIUS
            }
            events += ring(reason)
        }
        return events
    }

    private fun ring(reason: AlarmReason): TripEvent {
        snapshot = snapshot.copy(alarmFired = true, snoozed = false)
        snoozeUntilM = null
        snoozedAtMs = null
        return TripEvent.Alarm(reason)
    }

    private fun eta(straightRemaining: Double, nowMs: Long): Double? {
        val speed = etaSpeed(nowMs)
        if (speed <= 0.3) return null
        return straightRemaining * routeFactor / speed
    }

    /** Average speed over the trip so far, once there's enough data to trust it. */
    private fun averageSpeed(nowMs: Long): Double? {
        val elapsed = (nowMs - startedAtMs) / 1000.0
        if (elapsed < 180 || snapshot.travelledM < 800) return null
        return snapshot.travelledM / elapsed
    }

    private fun etaSpeed(nowMs: Long): Double {
        val typical = mode.typicalKmh / 3.6
        val planned = plan.routeDurationSeconds?.takeIf { it > 0 }?.let { secs ->
            plan.routeDistanceMeters?.let { it.toDouble() / secs }
        }
        val avg = averageSpeed(nowMs)
        val base = avg ?: planned ?: typical
        // Blend in the current speed while moving, so the ETA reacts to a fast/slow stretch.
        return if (smoothedSpeed > 2.0) base * 0.7 + smoothedSpeed * 0.3 else base
    }

    private fun initialRouteFactor(straightAtStart: Double): Double {
        val route = plan.routeDistanceMeters?.toDouble()
        val origin = plan.origin
        if (route != null && origin != null) {
            val planned = Geo.distance(origin, plan.destination.point)
            if (planned > 500) return (route / planned).coerceIn(1.0, 2.5)
        }
        if (route != null && straightAtStart > 500) return (route / straightAtStart).coerceIn(1.0, 2.5)
        return defaultRouteFactor(mode)
    }

    companion object {
        const val MAX_ACCURACY_M = 400.0
        const val GPS_LOST_AFTER_MS = 90_000L
        const val SNOOZE_MAX_MS = 3 * 60_000L
        const val MIN_SNOOZE_TARGET_M = 150.0
        const val MIN_TIME_TRIGGER_M = 300.0

        fun defaultRouteFactor(mode: TravelMode) = when (mode) {
            TravelMode.TRAIN -> 1.15
            TravelMode.WALK -> 1.25
            else -> 1.3
        }
    }
}
