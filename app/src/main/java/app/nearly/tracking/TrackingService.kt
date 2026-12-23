package app.nearly.tracking

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationListenerCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.nearly.NearlyApp
import app.nearly.alarm.AlarmActivity
import app.nearly.alarm.AlarmPlayer
import app.nearly.data.GeoPoint
import app.nearly.data.TripOutcome
import app.nearly.data.TripPlan
import app.nearly.data.TripRecord
import app.nearly.engine.Fix
import app.nearly.engine.Fmt
import app.nearly.engine.Geo
import app.nearly.engine.LocationPolicy
import app.nearly.engine.StillCheck
import app.nearly.engine.TripClock
import app.nearly.engine.TripEngine
import app.nearly.engine.TripEvent
import app.nearly.widget.NearlyWidget
import app.nearly.widget.TripTileService
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Foreground service that follows the phone's location during a trip and rings the alarm.
 *
 * A foreground service with type "location" started while the app is open keeps location access
 * with the screen off, without needing "Allow all the time".
 */
class TrackingService : LifecycleService() {

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var player: AlarmPlayer
    private var engine: TripEngine? = null
    private var live: LiveTrip? = null
    private var currentPolicy: LocationPolicy? = null
    private var ticker: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var still = StillCheck()
    private var gpsLook: Job? = null
    private val store get() = NearlyApp.store
    private val nm get() = getSystemService(NotificationManager::class.java)

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.locations.forEach {
                still.onPosition(GeoPoint(it.latitude, it.longitude), SystemClock.elapsedRealtime())
                if (!still.stuck) onLocation(it)
            }
            checkIfStill()
        }
    }

    /** Positions straight from the GPS chip, only while [lookWithGps] runs. */
    private val gpsListener = LocationListenerCompat { loc ->
        onLocation(loc, direct = true)
        // One good look is enough. After an unlikely jump, stay on until it's settled.
        if (engine?.doubting != true) {
            still.onGps(GeoPoint(loc.latitude, loc.longitude), if (loc.hasAccuracy()) loc.accuracy.toDouble() else 100.0)
            gpsLook?.cancel()
        }
    }

    override fun onCreate() {
        super.onCreate()
        fused = LocationServices.getFusedLocationProviderClient(this)
        player = AlarmPlayer(this, lifecycleScope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> finish(TripOutcome.CANCELLED)
            ACTION_DISMISS -> finish(TripOutcome.ARRIVED)
            ACTION_SNOOZE -> snooze()
            // ACTION_START, or a null intent when the system restarts us after killing the process.
            else -> start()
        }
        return START_STICKY
    }

    private fun start() {
        if (engine != null) return
        val data = store.data.value
        val plan = data.activePlan
        if (plan == null || !hasLocationPermission()) {
            stopSelf()
            return
        }
        val now = System.currentTimeMillis()
        val existing = data.history.firstOrNull { it.id == data.activeRecordId }
        val record = existing ?: TripRecord(
            id = UUID.randomUUID().toString(),
            destinationName = plan.destination.name,
            destination = plan.destination.point,
            mode = plan.mode,
            startedAt = now,
            startDistanceMeters = plan.origin?.let { Geo.distance(it, plan.destination.point) } ?: 0.0,
            radiusMeters = plan.alarm.radiusMeters,
        )
        if (existing == null) {
            store.upsertRecord(record)
            store.update { it.copy(activeRecordId = record.id) }
        }

        val settings = data.settings
        // The engine runs on the monotonic clock; map the trip's wall-clock start onto it.
        val startElapsed = TripClock.elapsedAt(record.startedAt, System.currentTimeMillis(), SystemClock.elapsedRealtime())
        engine = TripEngine(plan, startElapsed, settings.batterySaver, settings.snoozeMeters)
        live = LiveTrip(plan, record.id, record.startedAt, boundaryMeters = plan.alarm.radiusMeters.toDouble())
        publish()

        val type = if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0
        val started = runCatching {
            ServiceCompat.startForeground(this, Notifications.ID_TRIP, Notifications.trip(this, live!!), type)
        }
        if (started.isFailure) {
            // Android can refuse a location service started from the background (e.g. a restart
            // after the process was killed). Keep the trip saved so opening the app resumes it.
            engine = null
            live = null
            stopSelf()
            return
        }

        applyPolicy(engine!!.policy())
        ticker = lifecycleScope.launch {
            while (isActive) {
                delay(TICK_MS)
                val e = engine ?: break
                handle(e.onTick(SystemClock.elapsedRealtime()))
                publish()
                applyPolicy(e.policy())
                checkIfStill()
            }
        }
    }

    /** Play services can miss that a smooth train has left, so look for ourselves (see [StillCheck]). */
    private fun checkIfStill() {
        val e = engine ?: return
        if (live?.ringing == true || gpsLook?.isActive == true) return
        if (still.due(SystemClock.elapsedRealtime(), e.policy().intervalMs)) lookWithGps()
    }

    @SuppressLint("MissingPermission")
    private fun lookWithGps() {
        val fine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED) return
        val lm = getSystemService(LocationManager::class.java)
        val awake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Nearly:gps")
        gpsLook = lifecycleScope.launch {
            awake.acquire(GPS_LOOK_MS + 5_000)
            try {
                // Fails on phones without a GPS chip, where Play services is all there is.
                runCatching {
                    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, gpsListener, Looper.getMainLooper())
                }
                delay(GPS_LOOK_MS)
            } finally {
                lm.removeUpdates(gpsListener)
                if (awake.isHeld) awake.release()
            }
        }
    }

    private fun onLocation(loc: Location, direct: Boolean = false) {
        val e = engine ?: return
        val fix = Fix(
            point = GeoPoint(loc.latitude, loc.longitude),
            accuracyM = if (loc.hasAccuracy()) loc.accuracy.toDouble() else 100.0,
            speedMps = if (loc.hasSpeed()) loc.speed.toDouble() else null,
            timeMs = TripClock.fixTimeMs(loc.elapsedRealtimeNanos, SystemClock.elapsedRealtime()),
            direct = direct,
        )
        live = live?.copy(position = fix.point)
        handle(e.onFix(fix))
        publish()
        applyPolicy(e.policy())
    }

    private fun handle(events: List<TripEvent>) {
        val current = live ?: return
        for (event in events) when (event) {
            TripEvent.PreAlert -> nm.notify(Notifications.ID_PRE, Notifications.preAlert(this, current))
            TripEvent.GpsLost -> nm.notify(Notifications.ID_GPS, Notifications.gpsLost(this, current))
            TripEvent.GpsBack -> nm.cancel(Notifications.ID_GPS)
            is TripEvent.Alarm -> ring(event)
        }
    }

    private fun ring(event: TripEvent.Alarm) {
        val current = live ?: return
        live = current.copy(ringing = true, ringReason = event.reason)
        publish()
        player.start(current.plan.alarm, Fmt.announcement(current.plan.destination.name, current.snapshot.distanceM))
        Notifications.clearForAlarm(this)
        nm.notify(Notifications.ID_ALARM, Notifications.alarm(this, live!!))
        store.data.value.activeRecordId?.let { id ->
            store.data.value.history.firstOrNull { it.id == id }?.let {
                if (it.alarmAt == null) store.upsertRecord(it.copy(alarmAt = System.currentTimeMillis()))
            }
        }
        // The full-screen intent shows the alarm over the lock screen; when the phone is in use,
        // open the alarm screen directly too (allowed while the app is visible or the FSI is granted).
        runCatching {
            startActivity(Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun snooze() {
        val e = engine ?: return
        player.stop()
        nm.cancel(Notifications.ID_ALARM)
        e.snooze(SystemClock.elapsedRealtime())
        live = live?.copy(ringing = false, snapshot = e.snapshot)
        publish()
        applyPolicy(e.policy())
    }

    private fun finish(outcome: TripOutcome) {
        player.stop()
        ticker?.cancel()
        gpsLook?.cancel()
        still = StillCheck()
        fused.removeLocationUpdates(callback)
        releaseWakeLock()
        val snap = engine?.snapshot
        val recordId = store.data.value.activeRecordId
        val record = store.data.value.history.firstOrNull { it.id == recordId }
        if (record != null) {
            store.upsertRecord(
                record.copy(
                    endedAt = System.currentTimeMillis(),
                    outcome = outcome,
                    travelledMeters = snap?.travelledM ?: record.travelledMeters,
                    maxSpeedMps = snap?.maxSpeedMps ?: record.maxSpeedMps,
                    startDistanceMeters = snap?.startDistanceM ?: record.startDistanceMeters,
                ),
            )
        }
        store.update { it.copy(activePlan = null, activeRecordId = null) }
        engine = null
        live = null
        ActiveTrip.set(null)
        refreshSurfaces(force = true)
        nm.cancel(Notifications.ID_ALARM)
        nm.cancel(Notifications.ID_PRE)
        nm.cancel(Notifications.ID_GPS)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publish() {
        val e = engine ?: return
        val current = live ?: return
        live = current.copy(snapshot = e.snapshot, boundaryMeters = e.boundaryMeters())
        ActiveTrip.set(live)
        refreshSurfaces(force = false)
        if (!current.ringing) nm.notify(Notifications.ID_TRIP, Notifications.trip(this, live!!))
        // Keep the CPU awake only when the boundary might be close or GPS is gone, so the
        // dead-reckoning ticks keep running in deep sleep without draining the battery all trip.
        val snap = e.snapshot
        val close = snap.distanceM?.let { it - e.boundaryMeters() < 15_000 } ?: false
        if (close || snap.gpsLost || current.ringing) acquireWakeLock() else releaseWakeLock()
    }

    /** Home-screen widget and Quick Settings tile follow the trip, throttled to spare the battery. */
    private fun refreshSurfaces(force: Boolean) {
        TripTileService.refresh(applicationContext)
        val ctx = applicationContext
        // Runs on the app-wide scope so the final "trip over" update survives the service stopping.
        NearlyApp.instance.scope.launch { NearlyWidget.refresh(ctx, if (force) 0 else 30_000) }
    }

    @SuppressLint("MissingPermission")
    private fun applyPolicy(policy: LocationPolicy) {
        val old = currentPolicy
        // Only re-subscribe on a meaningful change; every re-request resets the GPS pipeline.
        if (old != null && old.highAccuracy == policy.highAccuracy &&
            policy.intervalMs in (old.intervalMs * 2 / 3)..(old.intervalMs * 3 / 2)
        ) return
        if (!hasLocationPermission()) return
        currentPolicy = policy
        val priority = if (policy.highAccuracy) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
        val request = LocationRequest.Builder(priority, policy.intervalMs)
            .setMinUpdateIntervalMillis(minOf(policy.intervalMs, 2_000L))
            .setMaxUpdateDelayMillis(0)
            .setWaitForAccurateLocation(false)
            .build()
        fused.removeLocationUpdates(callback)
        fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
    }

    private fun hasLocationPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Nearly:trip")
            .apply { acquire(3 * 60 * 60 * 1000L) }
    }

    private fun releaseWakeLock() {
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
    }

    override fun onDestroy() {
        player.stop()
        fused.removeLocationUpdates(callback)
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "app.nearly.START"
        const val ACTION_STOP = "app.nearly.STOP"
        const val ACTION_SNOOZE = "app.nearly.SNOOZE"
        const val ACTION_DISMISS = "app.nearly.DISMISS"
        private const val TICK_MS = 10_000L
        /** Long enough for a first position outdoors, short enough to spare the battery indoors. */
        private const val GPS_LOOK_MS = 20_000L

        /** Saves [plan] as the active trip and starts tracking. Call while the app is in the foreground. */
        fun startTrip(context: Context, plan: TripPlan) {
            NearlyApp.store.update { it.copy(activePlan = plan, activeRecordId = null) }
            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackingService::class.java).setAction(ACTION_START),
            )
        }

        /** Restarts tracking for the saved active trip, keeping its history record. */
        fun resume(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackingService::class.java).setAction(ACTION_START),
            )
        }

        fun send(context: Context, action: String) {
            context.startService(Intent(context, TrackingService::class.java).setAction(action))
        }
    }
}
