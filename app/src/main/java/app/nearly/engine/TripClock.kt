package app.nearly.engine

/**
 * The trip engine runs on Android's monotonic clock (milliseconds since boot), never the wall clock:
 * the wall clock can jump (network time sync, time zone or manual changes, a phone with the wrong
 * time), which would fake or hide GPS loss and skew the average speed. Fix times come from
 * Location.elapsedRealtimeNanos on the same clock.
 */
object TripClock {
    /** Monotonic time at which the wall-clock instant [wallMs] happened, given "now" on both clocks. */
    fun elapsedAt(wallMs: Long, nowWallMs: Long, nowElapsedMs: Long): Long = nowElapsedMs - (nowWallMs - wallMs)

    /** Monotonic fix time in ms, falling back to "now" when the location has no elapsed-realtime stamp. */
    fun fixTimeMs(elapsedRealtimeNanos: Long, nowElapsedMs: Long): Long =
        if (elapsedRealtimeNanos > 0) elapsedRealtimeNanos / 1_000_000 else nowElapsedMs
}
