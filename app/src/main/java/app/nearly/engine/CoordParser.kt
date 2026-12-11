package app.nearly.engine

import app.nearly.data.GeoPoint

/**
 * Pulls a coordinate out of whatever the user pastes: "7.2414, 80.1270", a geo: URI,
 * or a map link containing "@lat,lng", "q=lat,lng", "ll=", "mlat=/mlon=" or "#map=zoom/lat/lng".
 */
object CoordParser {
    private const val NUM = """(-?\d{1,3}(?:\.\d+)?)"""
    private val patterns = listOf(
        Regex("""@$NUM,\s*$NUM"""),
        Regex("""[?&](?:q|query|ll|center|destination|daddr)=$NUM(?:,|%2C)\s*$NUM""", RegexOption.IGNORE_CASE),
        Regex("""mlat=$NUM&mlon=$NUM"""),
        Regex("""#map=\d+/$NUM/$NUM"""),
        Regex("""geo:$NUM,$NUM"""),
        Regex("""^\s*$NUM\s*[, ]\s*$NUM\s*$"""),
    )

    fun parse(text: String): GeoPoint? {
        for (p in patterns) {
            val m = p.find(text) ?: continue
            val lat = m.groupValues[1].toDoubleOrNull() ?: continue
            val lng = m.groupValues[2].toDoubleOrNull() ?: continue
            if (lat in -90.0..90.0 && lng in -180.0..180.0 && !(lat == 0.0 && lng == 0.0)) return GeoPoint(lat, lng)
        }
        return null
    }

    /** The label in "geo:0,0?q=lat,lng(Label)", if there is one. */
    fun label(text: String): String? = Regex("""\(([^)]+)\)""").find(text)?.groupValues?.get(1)
        ?.let { java.net.URLDecoder.decode(it, "UTF-8") }
}
