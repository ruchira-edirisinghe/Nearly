package app.nearly

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.nearly.net.OpenServices
import kotlinx.coroutines.launch
import app.nearly.data.Favorite
import app.nearly.data.Place
import app.nearly.engine.CoordParser
import app.nearly.engine.Geo
import app.nearly.tracking.ActiveTrip
import app.nearly.tracking.TrackingService
import app.nearly.ui.map.MapContent
import app.nearly.ui.map.OsmMap
import app.nearly.ui.screens.LiveTripScreen
import app.nearly.ui.screens.Perms
import app.nearly.ui.screens.PermissionsScreen
import app.nearly.ui.screens.PlanScreen
import app.nearly.ui.theme.NearlyTheme
import java.util.UUID

class MainActivity : ComponentActivity() {
    /** A place handed to us by another app ("Share" / "Open with" from a map). */
    private var incoming by mutableStateOf<Place?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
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
                    trip != null -> LiveTripScreen(
                        trip,
                        onEnd = { TrackingService.send(this, TrackingService.ACTION_STOP) },
                        mapSlot = {
                            val dest = trip.plan.destination.point
                            OsmMap(
                                content = MapContent(
                                    destination = dest,
                                    radiusMeters = trip.boundaryMeters,
                                    me = trip.position,
                                    fit = listOfNotNull(trip.position, dest),
                                    fitKey = trip.recordId to (trip.position != null),
                                ),
                                initialCenter = dest,
                                initialZoom = 12.0,
                            )
                        },
                    )
                    else -> PlanScreen(
                        defaults = data.settings.defaults,
                        defaultMode = data.settings.defaultMode,
                        history = data.history,
                        favorites = data.favorites,
                        initial = incoming,
                        onToggleFavorite = { place, mode, radius ->
                            val existing = data.favorites.firstOrNull { Geo.distance(it.place.point, place.point) < 30 }
                            if (existing != null) store.deleteFavorite(existing.id)
                            else store.upsertFavorite(Favorite(UUID.randomUUID().toString(), place, defaultMode = mode, radiusMeters = radius))
                        },
                    ) { plan ->
                        incoming = null
                        TrackingService.startTrip(this, plan)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onResume() {
        super.onResume()
        // A trip was saved but its service is gone (process killed): resume it now that we're in front.
        val data = NearlyApp.store.data.value
        if (data.activePlan != null && ActiveTrip.state.value == null && Perms.location(this)) {
            TrackingService.resume(this)
        }
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        val text = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        } ?: return
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.takeIf { it.isNotBlank() && it.length < 60 }
        // Shared text is often "Place name\nhttps://maps.app.goo.gl/..."; the first line makes a good label.
        val firstLine = text.lineSequence().firstOrNull()?.trim()?.takeIf { !it.startsWith("http") && it.length in 2..60 }
        fun label(src: String) = CoordParser.label(src) ?: subject ?: firstLine ?: "Shared location"

        CoordParser.parse(text)?.let { incoming = Place(label(text), it); return }
        val link = Regex("""https?://\S+""").find(text)?.value ?: return
        lifecycleScope.launch {
            val full = OpenServices.expandLink(link) ?: return@launch
            CoordParser.parse(full)?.let { incoming = Place(label(full), it) }
        }
    }
}
