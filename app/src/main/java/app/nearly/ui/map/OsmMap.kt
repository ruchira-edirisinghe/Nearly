package app.nearly.ui.map

import android.content.Context
import android.graphics.Color as AColor
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.SystemClock
import android.view.ViewConfiguration
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.nearly.data.GeoPoint
import app.nearly.net.OpenServices
import app.nearly.ui.theme.Nearly
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.overlay.Polyline as OsmPolyline
import org.osmdroid.util.GeoPoint as OsmPoint

/**
 * OpenStreetMap's own tiles: free, no key, and detailed across Sri Lanka (roads, rail lines, stations).
 * Night mode recolours the same tiles to navy instead of using a second, keyed provider.
 */
object Tiles {
    val streets: OnlineTileSourceBase = XYTileSource(
        "OpenStreetMap", 0, 19, 256, ".png",
        arrayOf("https://tile.openstreetmap.org/"),
        "© OpenStreetMap contributors",
    )

    /** Railway lines and station names on a transparent layer, for train trips. */
    val railways: OnlineTileSourceBase = XYTileSource(
        "OpenRailwayMap", 2, 19, 256, ".png",
        arrayOf("https://tiles.openrailwaymap.org/standard/"),
        "© OpenRailwayMap",
    )

    /** Invert, turn the hues back round, then stretch from the app's navy to a soft white. */
    val night = ColorMatrixColorFilter(
        ColorMatrix(
            floatArrayOf(
                0.4997f, -1.2449f, -0.1254f, 0f, 235f,
                -0.3709f, -0.3744f, -0.1254f, 0f, 240f,
                -0.3692f, -1.2393f, 0.7419f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )

    private var configured = false
    fun configure(context: Context) {
        if (configured) return
        Configuration.getInstance().apply {
            userAgentValue = OpenServices.USER_AGENT
            // Keep plenty of tiles so a route looked at before the trip still shows without data.
            tileFileSystemCacheMaxBytes = 300L * 1024 * 1024
            tileFileSystemCacheTrimBytes = 250L * 1024 * 1024
            expirationOverrideDuration = 30L * 24 * 3600 * 1000
            isDebugMode = false
            osmdroidBasePath = context.filesDir
            osmdroidTileCache = context.cacheDir.resolve("tiles")
        }
        configured = true
    }
}

fun GeoPoint.osm() = OsmPoint(lat, lng)
fun OsmPoint.nearly() = GeoPoint(latitude, longitude)

/** One-off camera move; a new instance (new [key]) moves the camera again. */
data class CameraMove(val point: GeoPoint, val zoom: Double? = null, val key: Long = System.nanoTime())

/** What the map should show. Everything is optional. */
data class MapContent(
    val destination: GeoPoint? = null,
    val radiusMeters: Double? = null,
    val me: GeoPoint? = null,
    val route: List<GeoPoint> = emptyList(),
    /** Fit the camera to these points once (e.g. me + destination). */
    val fit: List<GeoPoint> = emptyList(),
    /** Change this value to make the map fit again. */
    val fitKey: Any? = null,
    /** Keep all [fit] points in view as they move (live trip): reframes when one nears the edge or they get small. */
    val follow: Boolean = false,
    /** Draw railway lines and station names over the map. */
    val railways: Boolean = false,
)

private class Holder {
    var circle: Polygon? = null
    var routeLine: OsmPolyline? = null
    var destMarker: Marker? = null
    var railLayer: TilesOverlay? = null
    var meMarker: Marker? = null
    var lastFitKey: Any? = Unit
    var lastMoveKey: Long? = null
    var lastDark: Boolean? = null
    var lastFollowMs = 0L
    var wasFollowing = false
    var downX = 0f
    var downY = 0f
    var gestureReported = false
    var onTap: ((GeoPoint) -> Unit)? = null
    var onGesture: (() -> Unit)? = null
    var interactive = true
}

private fun reportGesture(h: Holder) {
    if (h.gestureReported) return
    h.gestureReported = true
    h.onGesture?.invoke()
}

/**
 * OpenStreetMap view for Compose.
 *
 * @param move a one-off camera move, e.g. to a search result.
 * @param onCameraMoved called with the new centre after the user pans or zooms.
 * @param onTap called with the tapped (or long-pressed) point.
 * @param onUserGesture called when the user starts dragging or pinching the map.
 */
@Composable
fun OsmMap(
    content: MapContent,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    initialCenter: GeoPoint = GeoPoint(7.8731, 80.7718),
    initialZoom: Double = 8.0,
    move: CameraMove? = null,
    onCameraMoved: ((GeoPoint) -> Unit)? = null,
    onTap: ((GeoPoint) -> Unit)? = null,
    onUserGesture: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val colors = Nearly.colors
    val dark = colors.isDark
    val holder = remember { Holder() }
    val map = remember {
        Tiles.configure(context)
        MapView(context).apply {
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            // 256 px tiles: scale them up on dense screens so labels stay readable.
            isTilesScaledToDpi = true
            setTileSource(Tiles.streets)
            minZoomLevel = 3.0
            maxZoomLevel = 19.0
            controller.setZoom(initialZoom)
            controller.setCenter(initialCenter.osm())
            isVerticalMapRepetitionEnabled = false
            setScrollableAreaLimitLatitude(MapView.getTileSystem().maxLatitude, MapView.getTileSystem().minLatitude, 0)
            // Taps reach this only when no marker took them. Callbacks are read from the holder so they stay current.
            overlays.add(
                0,
                MapEventsOverlay(object : MapEventsReceiver {
                    override fun singleTapConfirmedHelper(p: OsmPoint): Boolean {
                        val cb = holder.onTap ?: return false
                        cb(p.nearly()); return true
                    }
                    override fun longPressHelper(p: OsmPoint): Boolean = singleTapConfirmedHelper(p)
                }),
            )
            val slop = ViewConfiguration.get(context).scaledTouchSlop
            setOnTouchListener { v, ev ->
                if (!holder.interactive) return@setOnTouchListener true
                when (ev.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        // Inside a scrolling screen, keep the drag for the map instead of the page.
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        holder.downX = ev.x; holder.downY = ev.y; holder.gestureReported = false
                    }
                    MotionEvent.ACTION_POINTER_DOWN -> reportGesture(holder)
                    MotionEvent.ACTION_MOVE ->
                        if (kotlin.math.hypot(ev.x - holder.downX, ev.y - holder.downY) > slop) reportGesture(holder)
                }
                false
            }
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> map.onResume()
                Lifecycle.Event.ON_PAUSE -> map.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose {
            lifecycle.removeObserver(obs)
            holder.railLayer?.onDetach(map)
            map.onDetach()
        }
    }

    DisposableEffect(onCameraMoved) {
        val listener = object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                onCameraMoved?.invoke((map.mapCenter as OsmPoint).nearly()); return false
            }
            override fun onZoom(event: ZoomEvent?): Boolean {
                onCameraMoved?.invoke((map.mapCenter as OsmPoint).nearly()); return false
            }
        }
        map.addMapListener(listener)
        onDispose { map.removeMapListener(listener) }
    }

    Box(modifier) {
        AndroidView(
            factory = { map },
            update = { m ->
                if (holder.lastDark != dark) {
                    m.overlayManager.tilesOverlay.setColorFilter(if (dark) Tiles.night else null)
                    m.overlayManager.tilesOverlay.setLoadingBackgroundColor(if (dark) colors.bg.toArgb() else AColor.rgb(242, 239, 233))
                    holder.lastDark = dark
                }
                railways(m, holder, content.railways)
                holder.interactive = interactive
                holder.onTap = onTap
                holder.onGesture = onUserGesture
                render(m, holder, content, colors.primary, colors.coral, dark)
                if (move != null && move.key != holder.lastMoveKey) {
                    holder.lastMoveKey = move.key
                    m.controller.animateTo(move.point.osm(), move.zoom ?: m.zoomLevelDouble, 700L)
                }
                if (content.fitKey != holder.lastFitKey && content.fit.size >= 2) {
                    holder.lastFitKey = content.fitKey
                    m.post {
                        val box = BoundingBox.fromGeoPointsSafe(content.fit.map { it.osm() })
                        m.zoomToBoundingBox(box.increaseByScale(1.35f), true, 80)
                    }
                } else if (content.fitKey != holder.lastFitKey && content.fit.size == 1) {
                    holder.lastFitKey = content.fitKey
                    m.controller.animateTo(content.fit[0].osm(), 15.0, 600L)
                }
                if (content.follow && content.fit.size >= 2) {
                    val force = !holder.wasFollowing
                    m.post { follow(m, holder, content.fit, force) }
                }
                holder.wasFollowing = content.follow
            },
        )
        Text(
            if (content.railways) "© OpenStreetMap contributors · OpenRailwayMap" else "© OpenStreetMap contributors",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .background(colors.bg.copy(alpha = 0.75f), RoundedCornerShape(50))
                .padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Adds or removes the transparent railway layer, just above the street tiles. */
private fun railways(m: MapView, h: Holder, show: Boolean) {
    val layer = h.railLayer
    if (show && layer == null) {
        val provider = MapTileProviderBasic(m.context, Tiles.railways)
        val overlay = TilesOverlay(provider, m.context).apply {
            setLoadingBackgroundColor(AColor.TRANSPARENT)
            setLoadingLineColor(AColor.TRANSPARENT)
        }
        provider.tileRequestCompleteHandlers.add(m.tileRequestCompleteHandler)
        m.overlays.add(0, overlay)
        h.railLayer = overlay
    } else if (!show && layer != null) {
        m.overlays.remove(layer)
        layer.onDetach(m)
        h.railLayer = null
    }
}

/** Reframe when a followed point nears the edge of the view, or they've become small in it (getting closer). */
private fun follow(m: MapView, h: Holder, points: List<GeoPoint>, force: Boolean) {
    if (m.width == 0 || m.height == 0) return
    val now = SystemClock.uptimeMillis()
    if (!force && now - h.lastFollowMs < 3_000) return
    val target = BoundingBox.fromGeoPointsSafe(points.map { it.osm() })
    val view = m.boundingBox
    val dLat = view.latitudeSpan * 0.12
    val dLon = view.longitudeSpan * 0.12
    val inner = BoundingBox(view.latNorth - dLat, view.lonEast - dLon, view.latSouth + dLat, view.lonWest + dLon)
    val nearEdge = points.any { !inner.contains(it.osm()) }
    val tooSmall = target.latitudeSpan < view.latitudeSpan * 0.3 && target.longitudeSpan < view.longitudeSpan * 0.3
    if (force || nearEdge || tooSmall) {
        h.lastFollowMs = now
        m.zoomToBoundingBox(target.increaseByScale(1.4f), true, 80)
    }
}

private fun render(m: MapView, h: Holder, c: MapContent, primary: Color, coral: Color, dark: Boolean) {
    // Route line under everything else.
    if (c.route.size >= 2) {
        val line = h.routeLine ?: OsmPolyline(m).also {
            it.outlinePaint.apply {
                strokeWidth = 12f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                isAntiAlias = true
            }
            it.infoWindow = null
            m.overlays.add(0, it)
            h.routeLine = it
        }
        line.outlinePaint.color = primary.copy(alpha = 0.85f).toArgb()
        line.setPoints(c.route.map { it.osm() })
    } else {
        h.routeLine?.let { m.overlays.remove(it) }
        h.routeLine = null
    }

    val dest = c.destination
    val radius = c.radiusMeters
    if (dest != null && radius != null) {
        val circle = h.circle ?: Polygon(m).also {
            it.infoWindow = null
            m.overlays.add(it)
            h.circle = it
        }
        circle.points = Polygon.pointsAsCircle(dest.osm(), radius)
        circle.fillPaint.color = primary.copy(alpha = 0.14f).toArgb()
        circle.outlinePaint.color = primary.copy(alpha = 0.7f).toArgb()
        circle.outlinePaint.strokeWidth = 4f
    } else {
        h.circle?.let { m.overlays.remove(it) }
        h.circle = null
    }

    if (dest != null) {
        val marker = h.destMarker ?: Marker(m).also {
            it.icon = dot(m.context, coral.toArgb(), 22, 5)
            it.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            it.infoWindow = null
            m.overlays.add(it)
            h.destMarker = it
        }
        marker.position = dest.osm()
    } else {
        h.destMarker?.let { m.overlays.remove(it) }
        h.destMarker = null
    }

    val me = c.me
    if (me != null) {
        val marker = h.meMarker ?: Marker(m).also {
            it.icon = dot(m.context, primary.toArgb(), 18, 4, halo = true)
            it.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            it.infoWindow = null
            m.overlays.add(it)
            h.meMarker = it
        }
        marker.position = me.osm()
    } else {
        h.meMarker?.let { m.overlays.remove(it) }
        h.meMarker = null
    }
    m.invalidate()
}

/** Round marker: coloured dot with a white ring (and an optional soft halo for "you are here"). */
private fun dot(context: Context, color: Int, sizeDp: Int, ringDp: Int, halo: Boolean = false): LayerDrawable {
    val d = context.resources.displayMetrics.density
    val size = (sizeDp * d).toInt()
    val inner = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke((ringDp * d).toInt(), AColor.WHITE)
        setSize(size, size)
    }
    if (!halo) return LayerDrawable(arrayOf(inner))
    val outerSize = (size * 2.2).toInt()
    val outer = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(AColor.argb(60, AColor.red(color), AColor.green(color), AColor.blue(color)))
        setSize(outerSize, outerSize)
    }
    val pad = (outerSize - size) / 2
    return LayerDrawable(arrayOf(outer, inner)).apply { setLayerInset(1, pad, pad, pad, pad) }
}
