package app.nearly.tracking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import app.nearly.MainActivity
import app.nearly.R
import app.nearly.alarm.AlarmActivity
import app.nearly.engine.AlarmReason
import app.nearly.engine.Fmt

object Notifications {
    const val CH_TRIP = "trip"
    const val CH_ALARM = "alarm"
    const val CH_ALERT = "alert"

    const val ID_TRIP = 1
    const val ID_ALARM = 2
    const val ID_PRE = 3
    const val ID_GPS = 4
    const val ID_CLOCK = 5

    private const val BLUE = 0xFF1F5EFF.toInt()

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(CH_TRIP, context.getString(R.string.channel_trip), NotificationManager.IMPORTANCE_LOW).apply {
                    description = context.getString(R.string.channel_trip_desc)
                    setShowBadge(false)
                },
                NotificationChannel(CH_ALARM, context.getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_alarm_desc)
                    // The alarm sound is played by AlarmPlayer on the alarm stream, not by the notification.
                    setSound(null, null)
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                    setBypassDnd(true)
                },
                NotificationChannel(CH_ALERT, context.getString(R.string.channel_alert), NotificationManager.IMPORTANCE_HIGH).apply {
                    description = context.getString(R.string.channel_alert_desc)
                },
            ),
        )
    }

    private fun openApp(context: Context) = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun serviceAction(context: Context, action: String, code: Int) = PendingIntent.getService(
        context, code,
        Intent(context, TrackingService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun trip(context: Context, live: LiveTrip): Notification {
        val s = live.snapshot
        val name = live.plan.destination.name
        val title = if (s.distanceM == null) "Finding you… · $name" else "${Fmt.distance(s.distanceM)} to $name"
        val parts = buildList {
            s.etaSeconds?.let { add("ETA ${Fmt.duration(it)}") }
            if (s.speedMps > 0.5) add(Fmt.speedKmh(s.speedMps))
            add("rings at ${Fmt.distance(live.boundaryMeters)}")
            if (s.gpsLost) add("GPS weak, estimating")
        }
        val minutesIn = ((System.currentTimeMillis() - live.startedAt) / 60_000).coerceAtLeast(0)
        return NotificationCompat.Builder(context, CH_TRIP)
            .setSmallIcon(R.drawable.ic_stat_nearly)
            .setColor(BLUE)
            .setColorized(false)
            // Plain title and text stay for the lock screen, watches and screen readers.
            .setContentTitle(title)
            .setContentText(parts.joinToString(" · "))
            .setSubText("${live.plan.mode.label} · ${Fmt.duration(minutesIn * 60.0)} in")
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(TripViews.small(context, live))
            .setCustomBigContentView(TripViews.big(context, live))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp(context))
            .addAction(R.drawable.ic_stat_nearly, "Share ETA", shareEta(context))
            .addAction(R.drawable.ic_stat_nearly, "End trip", serviceAction(context, TrackingService.ACTION_STOP, 10))
            .build()
    }

    /** Opens the app straight into the share sheet with the live ETA. */
    private fun shareEta(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 13,
        Intent(context, MainActivity::class.java).setAction(ACTION_SHARE_ETA).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    const val ACTION_SHARE_ETA = "app.nearly.SHARE_ETA"

    /** Commuter artwork shrunk to notification-icon size. */
    private fun art(context: Context, res: Int): Bitmap? = runCatching {
        val full = BitmapFactory.decodeResource(context.resources, res) ?: return null
        Bitmap.createScaledBitmap(full, 192, 192, true).also { if (it !== full) full.recycle() }
    }.getOrNull()

    fun alarm(context: Context, live: LiveTrip): Notification {
        val fullScreen = PendingIntent.getActivity(
            context, 1,
            Intent(context, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val why = when (live.ringReason) {
            AlarmReason.ETA_REACHED -> "About ${live.plan.alarm.minutesBefore} min to go"
            AlarmReason.ESTIMATED_GPS_LOST -> "GPS is weak, you're probably close"
            else -> "${Fmt.distance(live.snapshot.distanceM)} to go"
        }
        return NotificationCompat.Builder(context, CH_ALARM)
            .setSmallIcon(R.drawable.ic_stat_nearly)
            .setColor(BLUE)
            .setContentTitle("Wake up! ${live.plan.destination.name} is near")
            .setLargeIcon(art(context, R.drawable.char_waking))
            .setContentText(why)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setFullScreenIntent(fullScreen, true)
            .setContentIntent(fullScreen)
            .setOngoing(true)
            .setAutoCancel(false)
            .addAction(0, "Snooze", serviceAction(context, TrackingService.ACTION_SNOOZE, 11))
            .addAction(0, "I'm awake", serviceAction(context, TrackingService.ACTION_DISMISS, 12))
            .build()
    }

    fun preAlert(context: Context, live: LiveTrip): Notification =
        NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_nearly)
            .setColor(BLUE)
            .setContentTitle("Getting close to ${live.plan.destination.name}")
            .setContentText("${Fmt.distance(live.snapshot.distanceM)} left. The alarm rings at ${Fmt.distance(live.boundaryMeters)}.")
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()

    fun gpsLost(context: Context, live: LiveTrip): Notification =
        NotificationCompat.Builder(context, CH_ALERT)
            .setSmallIcon(R.drawable.ic_stat_nearly)
            .setColor(BLUE)
            .setContentTitle("GPS signal lost")
            .setContentText(
                if (live.plan.alarm.ringOnGpsLoss) "Nearly keeps estimating and will ring if you may have reached ${live.plan.destination.name}."
                else "Nearly can't see where you are. Keep an eye out for ${live.plan.destination.name}.",
            )
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .build()

    /**
     * Call right before posting an alarm. Android 16 groups an app's notifications, and an alarm that
     * joins a group rings without lighting up the screen, so it has to be alone.
     */
    fun clearForAlarm(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.cancel(ID_PRE)
        nm.cancel(ID_GPS)
    }

    fun canUseFullScreen(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        return context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
    }
}
