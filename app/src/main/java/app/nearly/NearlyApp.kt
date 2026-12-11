package app.nearly

import android.app.Application
import app.nearly.data.Store
import app.nearly.clock.ClockScheduler
import app.nearly.tracking.Notifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import app.nearly.widget.NearlyWidget

class NearlyApp : Application() {
    lateinit var store: Store
        private set

    /** Work that should outlive a screen or service, e.g. the last widget refresh after a trip ends. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(this)
        Notifications.createChannels(this)
        // Alarm clocks: arm what's on, disarm what was deleted, whenever the list changes.
        scope.launch {
            var before = emptyList<app.nearly.data.ClockAlarm>()
            store.data.map { it.clockAlarms }.distinctUntilChanged().collect { now ->
                val ids = now.map { it.id }.toSet()
                before.filter { it.id !in ids }.forEach { ClockScheduler.cancel(this@NearlyApp, it.id) }
                now.forEach { ClockScheduler.sync(this@NearlyApp, it) }
                before = now
            }
        }
        // Launcher shortcuts mirror the saved places.
        scope.launch {
            store.data.map { it.favorites }.distinctUntilChanged().collect { Shortcuts.publish(this@NearlyApp, it) }
        }
        // The widget lists saved places; keep it in step when they change.
        scope.launch {
            store.data.map { it.favorites }.distinctUntilChanged().drop(1).collect {
                NearlyWidget.refresh(this@NearlyApp, minGapMs = 0)
            }
        }
    }

    companion object {
        lateinit var instance: NearlyApp
            private set
        val store: Store get() = instance.store
    }
}
