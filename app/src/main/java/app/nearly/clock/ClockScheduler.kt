package app.nearly.clock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.nearly.MainActivity
import app.nearly.NearlyApp
import app.nearly.data.ClockAlarm
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Hands alarm clocks to Android's AlarmManager as real alarm clocks (setAlarmClock), so they fire
 * on time in Doze and show in the status bar and on the lock screen like any clock app's alarm.
 */
object ClockScheduler {
    const val SNOOZE_MINUTES = 10L

    /** Re-arms every alarm from the saved list: after edits, a reboot, a time change or an update. */
    fun syncAll(context: Context) {
        val app = context.applicationContext
        NearlyApp.store.data.value.clockAlarms.forEach { sync(app, it) }
    }

    fun sync(context: Context, alarm: ClockAlarm) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(ringIntent(context, alarm.id, snooze = false))
        if (!alarm.enabled) return
        val at = ClockMath.next(alarm, LocalDateTime.now()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        set(context, at, ringIntent(context, alarm.id, snooze = false))
    }

    fun cancel(context: Context, id: String) {
        val am = context.getSystemService(AlarmManager::class.java)
        am.cancel(ringIntent(context, id, snooze = false))
        am.cancel(ringIntent(context, id, snooze = true))
    }

    fun snooze(context: Context, id: String) {
        set(context, System.currentTimeMillis() + SNOOZE_MINUTES * 60_000, ringIntent(context, id, snooze = true))
    }

    /** False on Android 12 when the user has turned off "Alarms & reminders" for Nearly. */
    fun canSchedule(context: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun set(context: Context, atMs: Long, op: PendingIntent) {
        val am = context.getSystemService(AlarmManager::class.java)
        runCatching {
            if (canSchedule(context)) am.setAlarmClock(AlarmManager.AlarmClockInfo(atMs, showIntent(context)), op)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atMs, op)
        }
    }

    private fun ringIntent(context: Context, id: String, snooze: Boolean): PendingIntent = PendingIntent.getBroadcast(
        context,
        id.hashCode() xor (if (snooze) 0x5A5A5A else 0),
        Intent(context, ClockAlarmReceiver::class.java).setAction(ClockAlarmReceiver.ACTION_RING)
            .putExtra(ClockAlarmReceiver.EXTRA_ID, id)
            .setData(android.net.Uri.parse("nearly://clock/$id/${if (snooze) "snooze" else "ring"}")),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Tapping the alarm icon in the status bar opens the alarm list. */
    private fun showIntent(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 7,
        Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_ALARMS),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
