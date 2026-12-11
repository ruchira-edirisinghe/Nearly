package app.nearly.clock

import app.nearly.data.ClockAlarm
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class ClockMathTest {
    // Thursday 11 Dec 2025, 07:00.
    private val now = LocalDateTime.of(2025, 12, 11, 7, 0)
    private fun alarm(h: Int, m: Int, days: List<Int> = emptyList(), on: Boolean = true) = ClockAlarm("a$h$m", h, m, days, enabled = on)

    @Test
    fun onceRingsTodayOrTomorrow() {
        assertEquals(LocalDateTime.of(2025, 12, 11, 7, 30), ClockMath.next(alarm(7, 30), now))
        assertEquals(LocalDateTime.of(2025, 12, 12, 6, 30), ClockMath.next(alarm(6, 30), now))
        // Exactly now counts as passed.
        assertEquals(LocalDateTime.of(2025, 12, 12, 7, 0), ClockMath.next(alarm(7, 0), now))
    }

    @Test
    fun repeatsSkipToTheNextChosenDay() {
        // Weekdays at 6:30 on Thursday 7:00 -> Friday.
        assertEquals(LocalDateTime.of(2025, 12, 12, 6, 30), ClockMath.next(alarm(6, 30, listOf(1, 2, 3, 4, 5)), now))
        // Weekends -> Saturday.
        assertEquals(LocalDateTime.of(2025, 12, 13, 9, 0), ClockMath.next(alarm(9, 0, listOf(6, 7)), now))
        // Thursdays only, later today.
        assertEquals(LocalDateTime.of(2025, 12, 11, 20, 0), ClockMath.next(alarm(20, 0, listOf(4)), now))
        // Thursdays only, already passed -> next week.
        assertEquals(LocalDateTime.of(2025, 12, 18, 6, 0), ClockMath.next(alarm(6, 0, listOf(4)), now))
    }

    @Test
    fun soonestIgnoresDisabled() {
        val list = listOf(alarm(7, 5, on = false), alarm(7, 20), alarm(8, 0))
        assertEquals(20, ClockMath.soonest(list, now)!!.first.minute)
    }

    @Test
    fun labels() {
        assertEquals("Rings in 7 h 12 min", ClockMath.ringsIn(now, now.plusMinutes(432)))
        assertEquals("Rings in 25 min", ClockMath.ringsIn(now, now.plusMinutes(25)))
        assertEquals("Rings in 2 h", ClockMath.ringsIn(now, now.plusHours(2)))
        assertEquals("Rings in 2 d 6 h", ClockMath.ringsIn(now, now.plusHours(54).plusMinutes(24)))
        assertEquals("Rings in 1 d", ClockMath.ringsIn(now, now.plusHours(24)))
        assertEquals("Weekdays", ClockMath.repeatLabel(listOf(5, 4, 3, 2, 1)))
        assertEquals("Mon, Wed, Fri", ClockMath.repeatLabel(listOf(5, 1, 3)))
        assertEquals("Once", ClockMath.repeatLabel(emptyList()))
    }
}
