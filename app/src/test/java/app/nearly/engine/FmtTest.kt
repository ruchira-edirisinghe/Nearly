package app.nearly.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FmtTest {
    @Test
    fun spokenDistanceRoundsForTheEar() {
        assertEquals("50 metres", Fmt.spokenDistance(12.0))
        assertEquals("800 metres", Fmt.spokenDistance(790.0))
        assertEquals("2 kilometres", Fmt.spokenDistance(2010.0))
        assertEquals("1.5 kilometres", Fmt.spokenDistance(1480.0))
        assertEquals("12 kilometres", Fmt.spokenDistance(12_400.0))
        assertNull(Fmt.spokenDistance(null))
    }

    @Test
    fun announcementNamesTheStop() {
        assertEquals("Wake up. Fort is 1.5 kilometres away.", Fmt.announcement("Fort", 1500.0))
        assertEquals("Wake up. You're almost at Fort.", Fmt.announcement("Fort", null))
    }
}
