package app.nearly

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nearly.tracking.ActiveTrip
import app.nearly.tracking.TrackingService
import app.nearly.ui.screens.LiveTripScreen
import app.nearly.ui.screens.Perms
import app.nearly.ui.screens.PermissionsScreen
import app.nearly.ui.screens.PlanScreen
import app.nearly.ui.theme.NearlyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = NearlyApp.store
        setContent {
            val data by store.data.collectAsStateWithLifecycle()
            val live by ActiveTrip.state.collectAsStateWithLifecycle()
            NearlyTheme(data.settings.theme) {
                val trip = live
                when {
                    !data.settings.onboardingDone -> PermissionsScreen(onDone = {
                        store.updateSettings { it.copy(onboardingDone = true) }
                    })
                    trip != null -> LiveTripScreen(trip, onEnd = { TrackingService.send(this, TrackingService.ACTION_STOP) })
                    else -> PlanScreen(data.settings.defaults, data.settings.defaultMode) { plan ->
                        TrackingService.startTrip(this, plan)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // A trip was saved but its service is gone (process killed): resume it now that we're in front.
        val data = NearlyApp.store.data.value
        if (data.activePlan != null && ActiveTrip.state.value == null && Perms.location(this)) {
            TrackingService.resume(this)
        }
    }
}
