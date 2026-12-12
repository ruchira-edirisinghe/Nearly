package app.nearly.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineTest {
    // Reference example from the encoded polyline format specification.
    private val sample = "_p~iF~ps|U_ulLnnqC_mqNvxq`@"

    @Test
    fun decodesReferenceExample() {
        val pts = Polyline.decode(sample)
        assertEquals(3, pts.size)
        assertEquals(38.5, pts[0].lat, 1e-9); assertEquals(-120.2, pts[0].lng, 1e-9)
        assertEquals(40.7, pts[1].lat, 1e-9); assertEquals(-120.95, pts[1].lng, 1e-9)
        assertEquals(43.252, pts[2].lat, 1e-9); assertEquals(-126.453, pts[2].lng, 1e-9)
    }

    @Test
    fun emptyStringIsNoPoints() {
        assertTrue(Polyline.decode("").isEmpty())
    }

    @Test
    fun precisionSixScalesCoordinates() {
        val p5 = Polyline.decode(sample)
        val p6 = Polyline.decode(sample, precision = 6)
        assertEquals(p5[0].lat / 10, p6[0].lat, 1e-9)
        assertEquals(p5[0].lng / 10, p6[0].lng, 1e-9)
    }

    @Test
    fun truncatedInputKeepsTheCompletePoints() {
        // Cut in the middle of the third point: the first two must survive instead of throwing.
        val pts = Polyline.decode(sample.dropLast(3))
        assertEquals(2, pts.size)
        assertEquals(40.7, pts[1].lat, 1e-9); assertEquals(-120.95, pts[1].lng, 1e-9)
    }

    @Test
    fun danglingContinuationByteIsIgnored() {
        // A trailing character with the continuation bit set and nothing after it.
        assertEquals(3, Polyline.decode(sample + "_").size)
    }
}
