package app.nearly.net

import app.nearly.engine.Polyline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpenServicesTest {
    @Test
    fun decodesGooglesReferencePolyline() {
        val pts = Polyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@")
        assertEquals(3, pts.size)
        assertEquals(38.5, pts[0].lat, 1e-5)
        assertEquals(-120.2, pts[0].lng, 1e-5)
        assertEquals(43.252, pts[2].lat, 1e-5)
        assertEquals(-126.453, pts[2].lng, 1e-5)
    }

    @Test
    fun parsesPhotonAndDropsDuplicates() {
        val body = """
            {"type":"FeatureCollection","features":[
             {"type":"Feature","properties":{"osm_key":"building","osm_value":"yes","name":"Railway Station Mirigama","street":"Pasyala - Giriulla Road","city":"Mirigama","state":"Western Province"},"geometry":{"type":"Point","coordinates":[80.1265512,7.242604]}},
             {"type":"Feature","properties":{"osm_key":"building","osm_value":"yes","name":"Railway Station Mirigama","city":"Mirigama"},"geometry":{"type":"Point","coordinates":[80.1265600,7.242610]}},
             {"type":"Feature","properties":{"osm_key":"railway","osm_value":"station","name":"Mirigama"},"geometry":{"type":"Point","coordinates":[80.127,7.2414]}}
            ]}
        """.trimIndent()
        val hits = OpenServices.parseFeatures(body)
        assertEquals(2, hits.size)
        assertEquals("Railway Station Mirigama", hits[0].place.name)
        assertEquals("Pasyala - Giriulla Road, Mirigama, Western Province", hits[0].place.address)
        assertTrue(hits[0].isStation)
        assertTrue(hits[1].isStation)
        assertEquals(7.2414, hits[1].place.point.lat, 1e-6)
    }

    @Test
    fun parsesOsrmRoute() {
        val r = OpenServices.parseRoute("""{"code":"Ok","routes":[{"duration":3804.5,"distance":53713,"geometry":"_p~iF~ps|U"}]}""")!!
        assertEquals(53_713.0, r.distanceM, 0.1)
        assertEquals(3_804.5, r.durationS, 0.1)
        assertEquals(1, r.points.size)
    }

    @Test
    fun osrmErrorIsNull() = assertNull(OpenServices.parseRoute("""{"code":"NoRoute","routes":[]}"""))
}
