package app.nearly

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.BackHandler
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.nearly.ui.screens.Preloader
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.unit.IntOffset
import app.nearly.tracking.LiveTrip
import app.nearly.ui.motion.Motion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import app.nearly.ui.screens.RoundIconButton
import app.nearly.ui.BottomBar
import app.nearly.ui.Tab
import app.nearly.ui.screens.HomeScreen
import app.nearly.ui.screens.SettingsScreen
import app.nearly.ui.screens.StatsScreen
import app.nearly.ui.screens.TripsScreen
import app.nearly.ui.theme.Nearly
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.nearly.net.OpenServices
import kotlinx.coroutines.launch
import app.nearly.data.Favorite
import app.nearly.data.TravelMode
import app.nearly.data.Place
import app.nearly.engine.CoordParser
import app.nearly.engine.Geo
import app.nearly.tracking.ActiveTrip
import app.nearly.tracking.TrackingService
import app.nearly.tracking.Notifications
import app.nearly.ui.screens.shareEta
import app.nearly.ui.map.MapContent
import app.nearly.ui.map.OsmMap
import app.nearly.ui.screens.LiveTripScreen
import app.nearly.ui.screens.Perms
import app.nearly.ui.screens.OnboardingScreen
import app.nearly.ui.screens.PermissionsScreen
import app.nearly.ui.screens.PlanScreen
import app.nearly.ui.theme.NearlyTheme
import app.nearly.ui.theme.isDark
import app.nearly.ui.screens.UpdateSheet
import app.nearly.ui.screens.AlarmsScreen
import app.nearly.ui.screens.AboutScreen
import app.nearly.update.UpdateState
import app.nearly.update.Updater
import java.util.UUID

/** Behind the three-button navigation bar; the same values Android uses by default. */
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

class MainActivity : ComponentActivity() {
    /** A place handed to us by another app ("Share" / "Open with" from a map). */
    private var incoming by mutableStateOf<Place?>(null)
    /** The widget's "+" asks for a fresh planner. */
    private var newTrip by mutableStateOf(false)
    /** The alarm-clock icon in the status bar asks for the alarm list. */
    private var openAlarms by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        // The system splash shows the icon on the night sky; the Compose preloader takes it from there.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val coldStart = savedInstanceState == null
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        val store = NearlyApp.store
        setContent {
            val data by store.data.collectAsStateWithLifecycle()
            val live by ActiveTrip.state.collectAsStateWithLifecycle()
            var preloading by rememberSaveable { mutableStateOf(coldStart) }
            // Status bar icons follow the theme picked in Nearly, which can differ from the phone's.
            // The welcome is always at night.
            val dark = isDark(data.settings.theme) || !data.settings.onboardingDone
            LaunchedEffect(dark) {
                enableEdgeToEdge(
                    SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
            }
            Box(Modifier.fillMaxSize()) {
            NearlyTheme(data.settings.theme) {
                var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
                var planOpen by rememberSaveable { mutableStateOf(false) }
                var planFor by remember { mutableStateOf<Place?>(null) }
                var liveOpen by rememberSaveable { mutableStateOf(true) }
                var permsOpen by rememberSaveable { mutableStateOf(false) }
                var alarmsOpen by rememberSaveable { mutableStateOf(false) }
                var aboutOpen by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(openAlarms) { if (openAlarms) { alarmsOpen = true; openAlarms = false } }
                val trip = live

                // A place shared from another app opens the planner straight away.
                LaunchedEffect(incoming) {
                    incoming?.let { planFor = it; planOpen = true; incoming = null }
                }
                fun openPlan(place: Place?) { planFor = place; planOpen = true }
                LaunchedEffect(newTrip) {
                    if (newTrip) { if (trip == null) openPlan(null) else liveOpen = true; newTrip = false }
                }

                val screen = when {
                    !data.settings.onboardingDone -> Screen.WELCOME
                    permsOpen -> Screen.SETUP
                    aboutOpen -> Screen.ABOUT
                    alarmsOpen -> Screen.ALARMS
                    trip != null && liveOpen -> Screen.LIVE
                    planOpen -> Screen.PLAN
                    else -> Screen.TABS
                }
                // The live screen keeps showing the last trip while it animates away after the trip ends.
                val lastTrip = remember { arrayOfNulls<LiveTrip>(1) }
                if (trip != null) lastTrip[0] = trip

                AnimatedContent(
                    targetState = screen,
                    modifier = Modifier.fillMaxSize().background(Nearly.colors.bg),
                    transitionSpec = { screenTransition(initialState, targetState) },
                    label = "screen",
                ) { shown ->
                when (shown) {
                    Screen.WELCOME -> OnboardingScreen(
                        settings = data.settings,
                        started = !preloading,
                        onChange = { f -> store.updateSettings(f) },
                        onDone = { store.updateSettings { it.copy(onboardingDone = true) } },
                    )
                    Screen.SETUP -> {
                        BackHandler { permsOpen = false }
                        PermissionsScreen(onDone = { permsOpen = false })
                    }
                    Screen.LIVE -> {
                        val trip = trip ?: lastTrip[0] ?: return@AnimatedContent
                        BackHandler { liveOpen = false }
                        LiveTripScreen(
                            trip,
                            onEnd = { TrackingService.send(this@MainActivity, TrackingService.ACTION_STOP) },
                            mapSlot = {
                                val dest = trip.plan.destination.point
                                // Follows you and the stop until you move the map yourself; Recenter turns it back on.
                                var following by rememberSaveable(trip.recordId) { mutableStateOf(true) }
                                Box(Modifier.fillMaxSize()) {
                                    OsmMap(
                                        content = MapContent(
                                            destination = dest,
                                            radiusMeters = trip.boundaryMeters,
                                            me = trip.position,
                                            fit = listOfNotNull(trip.position, dest),
                                            follow = following,
                                            railways = trip.plan.mode == TravelMode.TRAIN,
                                        ),
                                        modifier = Modifier.fillMaxSize(),
                                        initialCenter = dest,
                                        initialZoom = 12.0,
                                        onUserGesture = { following = false },
                                    )
                                    if (!following) {
                                        RoundIconButton(
                                            Icons.Rounded.CenterFocusStrong, "Recenter",
                                            Modifier.align(Alignment.TopEnd).padding(12.dp),
                                        ) { following = true }
                                    }
                                }
                            },
                        )
                    }
                    Screen.ABOUT -> {
                        BackHandler { aboutOpen = false }
                        AboutScreen(onBack = { aboutOpen = false })
                    }
                    Screen.ALARMS -> {
                        BackHandler { alarmsOpen = false }
                        AlarmsScreen(
                            alarms = data.clockAlarms,
                            onBack = { alarmsOpen = false },
                            onSave = store::upsertClockAlarm,
                            onDelete = { store.deleteClockAlarm(it.id) },
                        )
                    }
                    Screen.PLAN -> {
                        BackHandler { planOpen = false }
                        key(planFor) { PlanScreen(
                            defaults = data.settings.defaults,
                            defaultMode = data.settings.defaultMode,
                            history = data.history,
                            favorites = data.favorites,
                            initial = planFor,
                            onToggleFavorite = { place, mode, radius ->
                                val existing = data.favorites.firstOrNull { Geo.distance(it.place.point, place.point) < 30 }
                                if (existing != null) store.deleteFavorite(existing.id)
                                else store.upsertFavorite(Favorite(UUID.randomUUID().toString(), place, defaultMode = mode, radiusMeters = radius))
                            },
                            onBack = { planOpen = false },
                        ) { plan ->
                            planOpen = false
                            liveOpen = true
                            TrackingService.startTrip(this@MainActivity, plan)
                        } }
                    }
                    Screen.TABS -> Box(Modifier.fillMaxSize().background(Nearly.colors.bg)) {
                        val pad = PaddingValues(bottom = 110.dp)
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = { tabTransition(initialState, targetState) },
                            label = "tab",
                        ) { shownTab ->
                        when (shownTab) {
                            Tab.HOME -> HomeScreen(
                                live = trip,
                                favorites = data.favorites,
                                history = data.history,
                                contentPadding = pad,
                                onPlan = ::openPlan,
                                onOpenTrip = { liveOpen = true },
                                onSeeAllTrips = { tab = Tab.TRIPS },
                                clockAlarms = data.clockAlarms,
                                onOpenAlarms = { alarmsOpen = true },
                                onSaveFavorite = store::upsertFavorite,
                                onDeleteFavorite = { store.deleteFavorite(it.id) },
                                name = data.settings.name,
                            )
                            Tab.TRIPS -> TripsScreen(data.history, pad, onAgain = ::openPlan, onDelete = store::deleteRecord, onRestore = store::upsertRecord)
                            Tab.STATS -> StatsScreen(data.history, pad)
                            Tab.SETTINGS -> SettingsScreen(
                                data.settings, pad,
                                onChange = { f -> store.updateSettings(f) },
                                onOpenPermissions = { permsOpen = true },
                                onOpenAbout = { aboutOpen = true },
                            )
                        }
                        }
                        if (tab != Tab.HOME) BackHandler { tab = Tab.HOME }
                        BottomBar(
                            current = tab,
                            onTab = { tab = it },
                            onAdd = { if (trip != null) liveOpen = true else openPlan(null) },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
                }
            }
            // New version on GitHub: offered once the opening animation is out of the way.
            val update by Updater.state.collectAsStateWithLifecycle()
            val offer = when (val u = update) {
                is UpdateState.Available -> u.manual || u.release.version != data.settings.skippedUpdate
                is UpdateState.Downloading, is UpdateState.Installing -> true
                is UpdateState.Failed -> u.release != null
                else -> false
            }
            if (offer && !preloading && data.settings.onboardingDone) NearlyTheme(data.settings.theme) {
                UpdateSheet(
                    state = update,
                    tripRunning = live != null,
                    onUpdate = { r -> lifecycleScope.launch { Updater.downloadAndInstall(this@MainActivity, r) } },
                    onLater = Updater::dismiss,
                    onSkip = { r -> store.updateSettings { it.copy(skippedUpdate = r.version) }; Updater.dismiss() },
                )
            }
            // Plays once per launch on top of the app, which is already loading underneath.
            if (preloading) NearlyTheme(data.settings.theme) { Preloader(onFinished = { preloading = false }) }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    override fun onStart() {
        super.onStart()
        // Every time the app comes to the front, look for a newer release (throttled inside).
        if (NearlyApp.store.data.value.settings.checkUpdates) lifecycleScope.launch { Updater.checkOnOpen() }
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
        if (intent.action == ACTION_OPEN_ALARMS) {
            openAlarms = true
            return
        }
        if (intent.action == ACTION_NEW_TRIP) {
            newTrip = true
            return
        }
        if (intent.action == Notifications.ACTION_SHARE_ETA) {
            ActiveTrip.state.value?.let { shareEta(this, it) }
            return
        }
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

    companion object {
        const val ACTION_NEW_TRIP = "app.nearly.NEW_TRIP"
        const val ACTION_OPEN_ALARMS = "app.nearly.OPEN_ALARMS"
    }
}

private enum class Screen { WELCOME, SETUP, TABS, PLAN, LIVE, ALARMS, ABOUT }

/**
 * Planner and live trip rise up over the tabs like sheets and sink back down when closed.
 * Everything else fades through, with a slight zoom so it never feels like a hard cut.
 */
private fun screenTransition(from: Screen, to: Screen): ContentTransform {
    val rise = tween<IntOffset>(Motion.LONG, easing = Motion.Arrive)
    val sink = tween<IntOffset>(Motion.MEDIUM, easing = Motion.Leave)
    val sheets = setOf(Screen.PLAN, Screen.LIVE, Screen.ALARMS, Screen.ABOUT)
    return when {
        to in sheets && from == Screen.TABS ->
            (slideInVertically(rise) { it / 5 } + fadeIn(tween(Motion.MEDIUM)))
                .togetherWith(scaleOut(tween(Motion.LONG), targetScale = 0.94f) + fadeOut(tween(Motion.LONG)))
        from in sheets && to == Screen.TABS ->
            (scaleIn(tween(Motion.LONG, easing = Motion.Arrive), initialScale = 0.94f) + fadeIn(tween(Motion.MEDIUM)))
                .togetherWith(slideOutVertically(sink) { it / 5 } + fadeOut(tween(Motion.SHORT)))
                .apply { targetContentZIndex = -1f }
        else ->
            (fadeIn(tween(Motion.MEDIUM, delayMillis = 90)) + scaleIn(tween(Motion.LONG, easing = Motion.Arrive), initialScale = 0.97f))
                .togetherWith(fadeOut(tween(Motion.SHORT)))
    }
}

/** Tabs slide a little in the direction you're moving along the bar. */
private fun tabTransition(from: Tab, to: Tab): ContentTransform {
    val dir = if (to.ordinal > from.ordinal) 1 else -1
    return (slideInHorizontally(tween(Motion.MEDIUM, easing = Motion.Arrive)) { dir * it / 8 } + fadeIn(tween(Motion.MEDIUM, delayMillis = 40)))
        .togetherWith(slideOutHorizontally(tween(Motion.SHORT, easing = Motion.Leave)) { -dir * it / 8 } + fadeOut(tween(Motion.SHORT)))
}
