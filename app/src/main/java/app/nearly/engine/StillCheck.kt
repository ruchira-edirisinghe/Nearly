package app.nearly.engine

import app.nearly.data.GeoPoint
import kotlin.math.max

/**
 * Decides when to ask the GPS chip directly.
 *
 * When a phone seems to lie still, Play services turns GPS off and repeats the last position as if
 * it were new. A smooth train can look exactly like that, above all when the trip was started at
 * the platform. So while the position doesn't change, we check it ourselves, no more often than we
 * would have asked for a position anyway.
 */
class StillCheck {
    private var anchor: GeoPoint? = null
    private var checkedAtMs = 0L
    /** True while Play services keeps repeating a place the GPS chip says we've left. */
    var stuck = false
        private set

    /** Feed every position from Play services. */
    fun onPosition(point: GeoPoint, nowMs: Long) {
        val a = anchor
        if (a == null || Geo.distance(a, point) > MOVED_M) {
            anchor = point
            checkedAtMs = nowMs
            stuck = false
        }
    }

    /** Feed a settled position from the GPS chip. */
    fun onGps(point: GeoPoint, accuracyM: Double) {
        val a = anchor ?: return
        if (Geo.distance(a, point) > max(STUCK_M, accuracyM * 2)) stuck = true
    }

    /** True when it's time for a check. Counts as done once it has returned true. */
    fun due(nowMs: Long, intervalMs: Long): Boolean {
        if (anchor == null || nowMs - checkedAtMs < max(MIN_GAP_MS, intervalMs)) return false
        checkedAtMs = nowMs
        return true
    }

    companion object {
        const val MOVED_M = 50.0
        const val STUCK_M = 200.0
        const val MIN_GAP_MS = 10_000L
    }
}
