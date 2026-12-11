package app.nearly.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Fires an alarm clock, and re-arms all of them when the device boots or the clock changes. */
class ClockAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_RING -> intent.getStringExtra(EXTRA_ID)?.let { ClockAlarmService.ring(context, it) }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> ClockScheduler.syncAll(context)
        }
    }

    companion object {
        const val ACTION_RING = "app.nearly.CLOCK_RING"
        const val EXTRA_ID = "id"
    }
}
