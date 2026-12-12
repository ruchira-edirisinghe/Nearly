package app.nearly.engine

import app.nearly.data.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    private val fort = GeoPoint(6.9339, 79.8500)
    private val mirigama = GeoPoint(7.2414, 80.1270)

    @Test
    fun samePointIsZero() {
        assertEquals(0.0, Geo.distance(fort, fort), 1e-9)
    }

    @Test
    fun oneDegreeOfLatitudeIsAbout111Km() {
        assertEquals(111_195.0, Geo.distance(GeoPoint(0.0, 0.0), GeoPoint(1.0, 0.0)), 5.0)
    }

    @Test
    fun distanceIsSymmetric() {
        assertEquals(Geo.distance(fort, mirigama), Geo.distance(mirigama, fort), 1e-6)
    }

    @Test
    fun fortToMirigamaStraightLine() {
        // Straight line is about 45.9 km; the road route used in EstimatesTest is 53.7 km.
        assertEquals(45_863.0, Geo.distance(fort, mirigama), 5.0)
    }

    @Test
    fun antipodesDoNotProduceNaN() {
        val d = Geo.distance(GeoPoint(0.0, 0.0), GeoPoint(0.0, 180.0))
        assertEquals(Math.PI * 6_371_008.8, d, 1.0)
    }

    @Test
    fun interpolateEndsAndMiddle() {
        assertEquals(fort, Geo.interpolate(fort, mirigama, 0.0))
        assertEquals(mirigama, Geo.interpolate(fort, mirigama, 1.0))
        val mid = Geo.interpolate(fort, mirigama, 0.5)
        assertEquals((fort.lat + mirigama.lat) / 2, mid.lat, 1e-12)
        assertEquals((fort.lng + mirigama.lng) / 2, mid.lng, 1e-12)
    }
}
