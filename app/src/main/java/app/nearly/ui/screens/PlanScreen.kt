package app.nearly.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import app.nearly.ui.motion.Motion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nearly.data.AlarmConfig
import app.nearly.data.Favorite
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.data.TravelMode
import app.nearly.data.TripPlan
import app.nearly.data.TripRecord
import app.nearly.data.TriggerKind
import app.nearly.engine.CoordParser
import app.nearly.engine.EstimateSource
import app.nearly.engine.Estimates
import app.nearly.engine.Fmt
import app.nearly.engine.Geo
import app.nearly.engine.ModeEstimate
import app.nearly.net.OpenServices
import app.nearly.tracking.LocationOnce
import app.nearly.ui.components.IconTile
import app.nearly.ui.components.PrimaryButton
import app.nearly.ui.map.CameraMove
import app.nearly.ui.map.MapContent
import app.nearly.ui.map.OsmMap
import app.nearly.ui.theme.Nearly
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/** Pick a destination on the map, see how long each way of travelling takes, set the alarm, go. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    defaults: AlarmConfig,
    defaultMode: TravelMode,
    history: List<TripRecord>,
    favorites: List<Favorite>,
    initial: Place? = null,
    onToggleFavorite: (Place, TravelMode, Int) -> Unit = { _, _, _ -> },
    onBack: (() -> Unit)? = null,
    onStart: (TripPlan) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    var me by remember { mutableStateOf<GeoPoint?>(null) }
    var center by remember { mutableStateOf(initial?.point) }
    var move by remember { mutableStateOf(initial?.let { CameraMove(it.point, 15.0) }) }
    var place by remember { mutableStateOf(initial) }
    var picked by remember { mutableStateOf(initial) }
    var resolving by remember { mutableStateOf(false) }
    // Matched by distance, not equality: a place opened from a shortcut or link comes back slightly rounded.
    val initialFav = remember { initial?.let { p -> favorites.firstOrNull { Geo.distance(it.place.point, p.point) < 30 } } }
    var mode by remember { mutableStateOf(initialFav?.defaultMode ?: defaultMode) }
    var alarm by remember { mutableStateOf(initialFav?.let { defaults.copy(radiusMeters = it.radiusMeters) } ?: defaults) }
    val routes = remember { mutableStateMapOf<OpenServices.Profile, OpenServices.Route?>() }
    var routesFor by remember { mutableStateOf<GeoPoint?>(null) }
    var routesLoading by remember { mutableStateOf(false) }
    // The pin lifts while the map is moving and drops back once it settles.
    var mapMoving by remember { mutableStateOf(true) }
    LaunchedEffect(center) {
        mapMoving = true
        delay(260)
        mapMoving = false
    }

    // Where am I? Centre the map on me unless a destination was handed in.
    LaunchedEffect(Unit) {
        val here = LocationOnce.get(context)
        me = here
        if (initial == null && here != null) {
            move = CameraMove(here, 13.0)
            center = here
        }
    }

    // Name the pinned spot once the map stops moving, unless it's the place we picked from search.
    LaunchedEffect(center) {
        val c = center ?: return@LaunchedEffect
        // The map animates to a search result, so intermediate centres arrive first; keep the picked name.
        val p = picked
        if (p != null && Geo.distance(p.point, c) < 40) {
            place = p
            return@LaunchedEffect
        }
        place = Place("Dropped pin", c)
        delay(700)
        resolving = true
        val named = runCatching { OpenServices.reverse(c) }.getOrNull()
        resolving = false
        place = named?.copy(point = c) ?: Place(String.format("%.5f, %.5f", c.lat, c.lng), c)
    }

    // Routes for the pinned spot, once it settles. Car always (car, bus and bike modes use it); bike/foot on demand.
    LaunchedEffect(center, me, mode) {
        val c = center ?: return@LaunchedEffect
        val from = me ?: return@LaunchedEffect
        delay(900)
        if (routesFor == null || Geo.distance(routesFor!!, c) > 50) {
            routes.clear()
            routesFor = c
        }
        val needed = listOfNotNull(OpenServices.Profile.CAR, Estimates.profileFor(mode)).distinct()
            .filterNot { routes.containsKey(it) }
        if (needed.isEmpty() || Geo.distance(from, c) < 50) return@LaunchedEffect
        routesLoading = true
        for (p in needed) routes[p] = runCatching { OpenServices.route(from, c, p) }.getOrNull()
        routesLoading = false
    }

    val estimates: Map<TravelMode, ModeEstimate> = run {
        val from = me
        val to = center
        if (from == null || to == null) emptyMap()
        else TravelMode.entries.associateWith { Estimates.forMode(it, from, to, routes, history) }
    }
    val selected = estimates[mode]
    val straight = if (me != null && center != null) Geo.distance(me!!, center!!) else null
    val insideAlready = straight != null && alarm.trigger == TriggerKind.DISTANCE && straight <= alarm.radiusMeters
    val isFavorite = place?.let { p -> favorites.any { Geo.distance(it.place.point, p.point) < 30 } } == true

    val sheet = rememberBottomSheetScaffoldState(
        bottomSheetState = rememberStandardBottomSheetState(initialValue = SheetValue.PartiallyExpanded),
    )

    Box(Modifier.fillMaxSize()) {
        BottomSheetScaffold(
            scaffoldState = sheet,
            sheetPeekHeight = 300.dp,
            sheetContainerColor = Nearly.colors.bg,
            sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            sheetDragHandle = {
                Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).clip(CircleShape).background(Nearly.colors.outline))
            },
            sheetContent = {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 640.dp)
                        .padding(horizontal = 20.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    PlaceHeader(
                        place = place, resolving = resolving, straight = straight, estimate = selected,
                        loading = routesLoading, favorite = isFavorite,
                        onFavorite = { place?.let { onToggleFavorite(it, mode, alarm.radiusMeters) } },
                    )
                    if (insideAlready) {
                        Text(
                            "You're already within ${Fmt.distance(alarm.radiusMeters.toDouble())} of this spot. The alarm would ring right away.",
                            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.coral,
                        )
                    }
                    ModePicker(mode, { mode = it }) { m ->
                        estimates[m]?.let { e -> Fmt.duration(e.durationS) }
                    }
                    WakeMeCard(alarm) { alarm = it }
                    AlarmOptionsCard(alarm) { alarm = it }
                }
            },
            containerColor = Nearly.colors.bg,
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding() - 24.dp)) {
                OsmMap(
                    content = MapContent(
                        destination = center,
                        radiusMeters = if (alarm.trigger == TriggerKind.DISTANCE) alarm.radiusMeters.toDouble() else null,
                        me = me,
                        route = Estimates.profileFor(mode)?.let { routes[it]?.points }.orEmpty(),
                        railways = mode == TravelMode.TRAIN,
                    ),
                    modifier = Modifier.fillMaxSize(),
                    initialCenter = initial?.point ?: GeoPoint(7.8731, 80.7718),
                    initialZoom = if (initial != null) 15.0 else 8.0,
                    move = move,
                    onCameraMoved = { center = it },
                    // Tapping (or long-pressing) a spot glides it under the pin.
                    onTap = { tapped -> move = CameraMove(tapped) },
                )
                CenterPin(lifted = mapMoving, modifier = Modifier.align(Alignment.Center))
                RoundIconButton(
                    Icons.Rounded.MyLocation, "My location",
                    Modifier.align(Alignment.BottomEnd).padding(16.dp),
                ) {
                    scope.launch {
                        val here = LocationOnce.get(context) ?: return@launch
                        me = here
                        move = CameraMove(here, 15.0)
                    }
                }
            }
        }

        SearchBox(
            near = me ?: center,
            favorites = favorites,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            onPick = { chosen, fav ->
                focus.clearFocus()
                place = chosen
                picked = chosen
                center = chosen.point
                move = CameraMove(chosen.point, 15.0)
                if (fav != null) {
                    mode = fav.defaultMode
                    alarm = alarm.copy(radiusMeters = fav.radiusMeters)
                }
                scope.launch { sheet.bottomSheetState.partialExpand() }
            },
        )

        PrimaryButton(
            text = when {
                center == null -> "Pick a spot on the map"
                else -> "Start · wake me ${if (alarm.trigger == TriggerKind.DISTANCE) "at " + Fmt.distance(alarm.radiusMeters.toDouble()) else "${alarm.minutesBefore} min before"}"
            },
            icon = Icons.Rounded.PlayArrow,
            enabled = center != null,
            onClick = {
                val dest = place ?: return@PrimaryButton
                val c = center ?: return@PrimaryButton
                val est = selected?.takeIf { it.source != EstimateSource.TYPICAL }
                onStart(
                    TripPlan(
                        id = UUID.randomUUID().toString(),
                        destination = dest.copy(point = c),
                        mode = mode,
                        alarm = alarm,
                        routeDistanceMeters = est?.distanceM?.toInt(),
                        routeDurationSeconds = est?.durationS?.toInt(),
                        origin = me,
                    ),
                )
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .shadow(16.dp, RoundedCornerShape(18.dp), spotColor = Nearly.colors.primary),
        )
    }
}

@Composable
private fun PlaceHeader(
    place: Place?,
    resolving: Boolean,
    straight: Double?,
    estimate: ModeEstimate?,
    loading: Boolean,
    favorite: Boolean,
    onFavorite: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconTile(Icons.Rounded.Place, Nearly.colors.coral, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                place?.name ?: "Move the map to pick a spot",
                style = MaterialTheme.typography.titleLarge, color = Nearly.colors.text,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val sub = buildList {
                if (resolving) add("Finding the name…") else place?.address?.let(::add)
            }.joinToString()
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (place != null) {
            Icon(
                if (favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                if (favorite) "Remove from saved" else "Save place",
                tint = if (favorite) Nearly.colors.amber else Nearly.colors.textMuted,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onFavorite).padding(8.dp).size(26.dp),
            )
        }
    }
    if (straight != null) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatPill("Distance", Fmt.distance(estimate?.distanceM ?: straight), Modifier.weight(1f))
            StatPill(
                estimate?.source?.label ?: "Time",
                if (loading && estimate?.source == EstimateSource.TYPICAL) "…" else Fmt.duration(estimate?.durationS),
                Modifier.weight(1f),
            )
            StatPill("As the crow flies", Fmt.distance(straight), Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Nearly.colors.surface).padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = Nearly.colors.text, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted, maxLines = 1)
    }
}

/** Pin fixed in the middle of the map; the map moves under it. */
@Composable
private fun CenterPin(lifted: Boolean, modifier: Modifier = Modifier) {
    val lift by animateDpAsState(
        if (lifted) (-14).dp else 0.dp,
        if (lifted) tween(Motion.SHORT, easing = Motion.Move) else spring(dampingRatio = 0.38f, stiffness = Spring.StiffnessMediumLow),
        label = "pinLift",
    )
    val shadowScale by animateFloatAsState(if (lifted) 0.6f else 1f, tween(Motion.MEDIUM), label = "pinShadow")
    Box(modifier, contentAlignment = Alignment.Center) {
        // Soft shadow on the ground under the pin's tip; it shrinks as the pin rises.
        Box(
            Modifier
                .size(width = 18.dp, height = 7.dp)
                .graphicsLayer { scaleX = shadowScale; scaleY = shadowScale; alpha = 0.25f + 0.25f * shadowScale }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)),
        )
    }
    Box(modifier.offset(y = (-22).dp + lift), contentAlignment = Alignment.TopCenter) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(36.dp).shadow(8.dp, CircleShape).clip(CircleShape).background(Nearly.colors.coral),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White))
            }
            Box(Modifier.size(width = 3.dp, height = 12.dp).background(Nearly.colors.coral))
        }
    }
}

@Composable
fun RoundIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .size(48.dp)
            .shadow(6.dp, CircleShape)
            .clip(CircleShape)
            .background(Nearly.colors.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = Nearly.colors.primary)
    }
}

/** Floating search: places from OpenStreetMap, pasted coordinates/links, and saved places. */
@Composable
private fun SearchBox(
    near: GeoPoint?,
    favorites: List<Favorite>,
    onBack: (() -> Unit)?,
    onPick: (Place, Favorite?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var hits by remember { mutableStateOf<List<OpenServices.SearchHit>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    fun runSearch(q: String, immediate: Boolean) {
        job?.cancel()
        if (q.trim().length < 3) { hits = emptyList(); loading = false; return }
        job = scope.launch {
            if (!immediate) delay(450) // Photon asks clients not to fire on every keystroke.
            loading = true
            error = false
            val result = runCatching { OpenServices.search(q.trim(), near) }
            hits = result.getOrDefault(emptyList())
            error = result.isFailure
            loading = false
        }
    }

    val coord = CoordParser.parse(query)
    val favMatches = if (query.isBlank()) favorites else favorites.filter { it.place.name.contains(query.trim(), ignoreCase = true) }

    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(10.dp, RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .background(Nearly.colors.surface)
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Icon(
                    Icons.Rounded.ArrowBack, "Back", tint = Nearly.colors.text,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onBack).padding(6.dp),
                )
            } else {
                Icon(Icons.Rounded.Search, null, tint = Nearly.colors.textMuted)
            }
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it; runSearch(it, immediate = false) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Nearly.colors.text),
                cursorBrush = SolidColor(Nearly.colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch(query, immediate = true) }),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 14.dp)
                    .onFocusChangedCompat { focused = it },
                decorationBox = { field ->
                    if (query.isEmpty()) Text("Where are you going?", style = MaterialTheme.typography.bodyLarge, color = Nearly.colors.textMuted)
                    field()
                },
            )
            if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Nearly.colors.primary)
            if (query.isNotEmpty()) {
                Icon(
                    Icons.Rounded.Close, "Clear", tint = Nearly.colors.textMuted,
                    modifier = Modifier.clip(CircleShape).clickable { query = ""; hits = emptyList() }.padding(6.dp),
                )
            }
        }

        AnimatedVisibility(focused && (coord != null || hits.isNotEmpty() || favMatches.isNotEmpty() || error)) {
            LazyColumn(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .shadow(10.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Nearly.colors.surface),
            ) {
                if (coord != null) {
                    item {
                        ResultRow(Icons.Rounded.Place, Nearly.colors.coral, "Go to coordinates", String.format("%.5f, %.5f", coord.lat, coord.lng)) {
                            onPick(Place(CoordParser.label(query) ?: "Pinned location", coord), null)
                            focused = false
                        }
                    }
                }
                items(favMatches, key = { "fav-" + it.id }) { f ->
                    ResultRow(Icons.Rounded.Star, Nearly.colors.amber, f.place.name, f.place.address ?: "Saved place") {
                        onPick(f.place, f)
                        focused = false
                    }
                }
                items(hits, key = { "hit-${it.place.point.lat}-${it.place.point.lng}-${it.place.name}" }) { h ->
                    ResultRow(
                        if (h.isStation) Icons.Rounded.Train else Icons.Rounded.Place,
                        if (h.isStation) Nearly.colors.primary else Nearly.colors.violet,
                        h.place.name,
                        listOfNotNull(h.place.address, near?.let { Fmt.distance(Geo.distance(it, h.place.point)) }).joinToString(" · "),
                    ) {
                        onPick(h.place, null)
                        focused = false
                    }
                }
                if (error) {
                    item {
                        Text(
                            "Search needs an internet connection. You can still move the map or paste coordinates.",
                            style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon, tint, size = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Nearly.colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Nearly.colors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

private fun Modifier.onFocusChangedCompat(onFocus: (Boolean) -> Unit) =
    this.then(Modifier.onFocusChanged { onFocus(it.isFocused) })
