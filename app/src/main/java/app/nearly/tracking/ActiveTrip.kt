package app.nearly.tracking

import app.nearly.data.GeoPoint
import app.nearly.data.TripPlan
import app.nearly.engine.AlarmReason
import app.nearly.engine.TripSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The trip being tracked right now, as seen by the UI. Written only by [TrackingService]. */
data class LiveTrip(
    val plan: TripPlan,
    val recordId: String,
    val startedAt: Long,
    val snapshot: TripSnapshot = TripSnapshot(),
    val position: GeoPoint? = null,
    val ringing: Boolean = false,
    val ringReason: AlarmReason? = null,
    val boundaryMeters: Double = plan.alarm.radiusMeters.toDouble(),
)

object ActiveTrip {
    private val _state = MutableStateFlow<LiveTrip?>(null)
    val state: StateFlow<LiveTrip?> = _state.asStateFlow()

    internal fun set(value: LiveTrip?) {
        _state.value = value
    }
}
