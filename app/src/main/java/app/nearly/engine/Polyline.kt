package app.nearly.engine

import app.nearly.data.GeoPoint

/**
 * Decoder for the encoded polyline format used by OSRM (precision 5).
 *
 * A truncated string keeps every point that was fully decoded and drops the incomplete one, so a cut-off
 * geometry still leaves the route (and its distance and duration) usable instead of throwing.
 */
object Polyline {
    fun decode(encoded: String, precision: Int = 5): List<GeoPoint> {
        val factor = Math.pow(10.0, precision.toDouble())
        val out = ArrayList<GeoPoint>()
        var index = 0
        var lat = 0L
        var lng = 0L
        while (index < encoded.length) {
            val dLat = readValue(encoded, index) ?: break
            index = dLat.second
            val dLng = readValue(encoded, index) ?: break
            index = dLng.second
            lat += dLat.first
            lng += dLng.first
            out += GeoPoint(lat / factor, lng / factor)
        }
        return out
    }

    /** Reads one zig-zag varint starting at [start]; returns (value, next index), or null if the string ends mid-value. */
    private fun readValue(encoded: String, start: Int): Pair<Long, Int>? {
        var index = start
        var shift = 0
        var result = 0L
        while (true) {
            if (index >= encoded.length) return null
            val b = encoded[index++].code - 63
            result = result or ((b and 0x1f).toLong() shl shift)
            shift += 5
            if (b < 0x20) break
        }
        val value = if (result and 1L != 0L) (result shr 1).inv() else result shr 1
        return value to index
    }
}
