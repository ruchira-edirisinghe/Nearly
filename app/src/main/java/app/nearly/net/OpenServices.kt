package app.nearly.net

import app.nearly.BuildConfig
import app.nearly.data.GeoPoint
import app.nearly.data.Place
import app.nearly.engine.Polyline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Free, key-less OpenStreetMap services:
 *  - Photon (komoot) for place search and reverse geocoding
 *  - FOSSGIS OSRM servers for car, bike and foot routes
 *
 * Both ask for a descriptive User-Agent and light use; Nearly debounces search and caches routes.
 */
object OpenServices {
    const val USER_AGENT = "Nearly/${BuildConfig.VERSION_NAME} (Android location alarm)"
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun get(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", USER_AGENT)
        conn.setRequestProperty("Accept", "application/json")
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    // --- Search ----------------------------------------------------------------------------

    data class SearchHit(val place: Place, val kind: String, val isStation: Boolean)

    suspend fun search(query: String, near: GeoPoint?): List<SearchHit> {
        val bias = near?.let { "&lat=${it.lat}&lon=${it.lng}" } ?: ""
        val body = get("https://photon.komoot.io/api/?q=${enc(query)}&limit=10&lang=en$bias")
        return parseFeatures(body)
    }

    suspend fun reverse(point: GeoPoint): Place? {
        val body = get("https://photon.komoot.io/reverse?lat=${point.lat}&lon=${point.lng}&lang=en&limit=1")
        return parseFeatures(body).firstOrNull()?.place?.copy(point = point)
    }

    internal fun parseFeatures(body: String): List<SearchHit> {
        val root = json.parseToJsonElement(body).jsonObject
        val seen = HashSet<String>()
        return root["features"]?.jsonArray.orEmpty().mapNotNull { f ->
            val obj = f.jsonObject
            val props = obj["properties"]?.jsonObject ?: return@mapNotNull null
            val coords = obj["geometry"]?.jsonObject?.get("coordinates")?.jsonArray ?: return@mapNotNull null
            val lng = coords.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val lat = coords.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            val name = props.str("name") ?: listOfNotNull(props.str("housenumber"), props.str("street")).joinToString(" ").ifBlank { null }
                ?: props.str("city") ?: return@mapNotNull null
            val area = listOfNotNull(props.str("street").takeIf { it != name }, props.str("city").takeIf { it != name }, props.str("state"))
                .distinct().joinToString(", ")
            val key = props.str("osm_key").orEmpty()
            val value = props.str("osm_value").orEmpty()
            val station = key == "railway" || key == "public_transport" || value in setOf("station", "halt", "bus_station", "bus_stop") ||
                name.contains("station", ignoreCase = true)
            // Photon often returns the same place twice (building + node); keep the first.
            if (!seen.add("${name.lowercase()}|${"%.3f".format(lat)}|${"%.3f".format(lng)}")) return@mapNotNull null
            SearchHit(Place(name, GeoPoint(lat, lng), area.ifBlank { null }), value.replace('_', ' '), station)
        }
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    /** Follows a short map link (e.g. maps.app.goo.gl/...) to the full URL, which usually has coordinates. */
    suspend fun expandLink(url: String): String? = withContext(Dispatchers.IO) {
        var current = url
        repeat(5) {
            val conn = URL(current).openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 8_000
            conn.readTimeout = 8_000
            try {
                val code = conn.responseCode
                val next = conn.getHeaderField("Location")
                if (code !in 300..399 || next == null) return@withContext current
                current = URL(URL(current), next).toString()
            } catch (e: Exception) {
                return@withContext null
            } finally {
                conn.disconnect()
            }
        }
        current
    }

    // --- Routing ---------------------------------------------------------------------------

    enum class Profile(val path: String) { CAR("routed-car"), BIKE("routed-bike"), FOOT("routed-foot") }

    data class Route(val distanceM: Double, val durationS: Double, val points: List<GeoPoint>)

    suspend fun route(from: GeoPoint, to: GeoPoint, profile: Profile): Route? {
        val body = get(
            "https://routing.openstreetmap.de/${profile.path}/route/v1/driving/" +
                "${from.lng},${from.lat};${to.lng},${to.lat}?overview=simplified&geometries=polyline",
        )
        return parseRoute(body)
    }

    internal fun parseRoute(body: String): Route? {
        val root = json.parseToJsonElement(body).jsonObject
        if (root["code"]?.jsonPrimitive?.contentOrNull != "Ok") return null
        val r = root["routes"]?.jsonArray?.firstOrNull()?.jsonObject ?: return null
        val dist = r["distance"]?.jsonPrimitive?.doubleOrNull ?: return null
        val dur = r["duration"]?.jsonPrimitive?.doubleOrNull ?: return null
        val geom = r["geometry"]?.jsonPrimitive?.contentOrNull
        return Route(dist, dur, geom?.let(Polyline::decode).orEmpty())
    }
}
