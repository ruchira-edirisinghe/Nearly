package app.nearly

import android.app.Application
import app.nearly.data.Store
import app.nearly.tracking.Notifications

class NearlyApp : Application() {
    lateinit var store: Store
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        store = Store(this)
        Notifications.createChannels(this)
    }

    companion object {
        lateinit var instance: NearlyApp
            private set
        val store: Store get() = instance.store
    }
}
