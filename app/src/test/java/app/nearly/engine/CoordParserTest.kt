package app.nearly.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoordParserTest {
    private fun check(text: String, lat: Double, lng: Double) {
        val p = CoordParser.parse(text) ?: error("no match for $text")
        assertEquals(lat, p.lat, 1e-6)
        assertEquals(lng, p.lng, 1e-6)
    }

    @Test fun plainPair() = check("7.2414, 80.1270", 7.2414, 80.1270)
    @Test fun spaceSeparated() = check("7.2414 80.1270", 7.2414, 80.1270)
    @Test fun googleAtLink() = check("https://www.google.com/maps/place/Mirigama/@7.2414,80.127,15z", 7.2414, 80.127)
    @Test fun queryLink() = check("https://maps.google.com/?q=7.2414,80.1270", 7.2414, 80.1270)
    @Test fun encodedComma() = check("https://maps.google.com/?q=7.2414%2C80.1270", 7.2414, 80.1270)
    @Test fun osmMarker() = check("https://www.openstreetmap.org/?mlat=7.2414&mlon=80.1270#map=15/7.2414/80.1270", 7.2414, 80.1270)
    @Test fun osmHash() = check("https://www.openstreetmap.org/#map=15/7.2414/80.1270", 7.2414, 80.1270)
    @Test fun geoUri() = check("geo:7.2414,80.1270?z=15", 7.2414, 80.1270)
    @Test fun geoUriWithQuery() = check("geo:0,0?q=7.2414,80.1270(Mirigama)", 7.2414, 80.1270)

    @Test fun labelFromGeo() = assertEquals("Mirigama Station", CoordParser.label("geo:0,0?q=7.2,80.1(Mirigama%20Station)"))
    @Test fun rejectsGarbage() = assertNull(CoordParser.parse("Mirigama"))
    @Test fun rejectsOutOfRange() = assertNull(CoordParser.parse("97.2, 80.1"))
}
