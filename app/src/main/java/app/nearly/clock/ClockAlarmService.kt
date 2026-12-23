package app.nearly.clock

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import app.nearly.NearlyApp
import app.nearly.R
import app.nearly.alarm.AlarmPlayer
import app.nearly.data.ClockAlarm
import app.nearly.tracking.Notifications
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Calendar

/** An alarm clock that is ringing right now. */
data class ClockRinging(val alarm: ClockAlarm, val timeText: String)

/**
 * Rings an alarm clock: sound, vibration, voice and torch from the alarm settings, a full-screen
 * alarm over the lock screen, and Snooze / Stop. Gives up quietly after [RING_FOR_MS].
 */
class ClockAlarmService : LifecycleService() {
    private lateinit var player: AlarmPlayer
    private var timeout: Job? = null
    private val nm get() = getSystemService(NotificationManager::class.java)

    override fun onCreate() {
        super.onCreate()
        player = AlarmPlayer(this, lifecycleScope)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val id = intent?.getStringExtra(ClockAlarmReceiver.EXTRA_ID)
        when (intent?.action) {
            ACTION_RING -> id?.let(::ring) ?: stopSelf()
            ACTION_SNOOZE -> { current.value?.let { ClockScheduler.snooze(this, it.alarm.id) }; finish() }
            ACTION_STOP -> finish()
            else -> if (current.value == null) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ring(id: String) {
        val store = NearlyApp.store
        val alarm = store.data.value.clockAlarms.firstOrNull { it.id == id }
        if (alarm == null) {
            if (current.value == null) stopSelf()
            return
        }
        // A one-off alarm turns itself off; repeating ones are armed for their next day right away.
        if (alarm.days.isEmpty()) store.upsertClockAlarm(alarm.copy(enabled = false))
        else ClockScheduler.sync(this, alarm)

        player.stop()
        val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(Calendar.getInstance().time)
        val ringing = ClockRinging(alarm, time)
        _current.value = ringing

        Notifications.clearForAlarm(this)
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0
        val started = runCatching { ServiceCompat.startForeground(this, Notifications.ID_CLOCK, notification(ringing), type) }
        if (started.isFailure) nm.notify(Notifications.ID_CLOCK, notification(ringing))

        val defaults = store.data.value.settings.defaults
        val greeting = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..11 -> "Good morning."
            in 12..16 -> "Good afternoon."
            else -> "Good evening."
        }
        val label = alarm.label.takeIf { it.isNotBlank() }?.let { " $it." } ?: ""
        player.start(defaults, "$greeting It's $time.$label")
        runCatching {
            startActivity(Intent(this, ClockAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        timeout?.cancel()
        timeout = lifecycleScope.launch { delay(RING_FOR_MS); finish() }
    }

    private fun finish() {
        timeout?.cancel()
        player.stop()
        _current.value = null
        nm.cancel(Notifications.ID_CLOCK)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notification(r: ClockRinging): Notification {
        val full = PendingIntent.getActivity(
            this, 21,
            Intent(this, ClockAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, Notifications.CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_nearly)
            .setColor(0xFF1F5EFF.toInt())
            .setContentTitle(r.alarm.label.ifBlank { "Alarm" } + " · " + r.timeText)
            .setContentText("Swipe up on the alarm screen, or Stop here")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setOngoing(true)
            .addAction(0, "Snooze ${ClockScheduler.SNOOZE_MINUTES} min", action(ACTION_SNOOZE, 22))
            .addAction(0, "Stop", action(ACTION_STOP, 23))
            .build()
    }

    private fun action(action: String, code: Int) = PendingIntent.getService(
        this, code, Intent(this, ClockAlarmService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onDestroy() {
        player.stop()
        _current.value = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_RING = "app.nearly.clock.RING"
        const val ACTION_SNOOZE = "app.nearly.clock.SNOOZE"
        const val ACTION_STOP = "app.nearly.clock.STOP"
        private const val RING_FOR_MS = 10 * 60_000L

        private val _current = MutableStateFlow<ClockRinging?>(null)
        val current: StateFlow<ClockRinging?> = _current.asStateFlow()

        fun ring(context: Context, id: String) {
            // Alarm-clock broadcasts may start a foreground service even from the background.
            ContextCompat.startForegroundService(
                context, Intent(context, ClockAlarmService::class.java).setAction(ACTION_RING).putExtra(ClockAlarmReceiver.EXTRA_ID, id),
            )
        }

        fun send(context: Context, action: String) {
            context.startService(Intent(context, ClockAlarmService::class.java).setAction(action))
        }
    }
}
