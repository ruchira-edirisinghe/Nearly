package app.nearly.clock

import app.nearly.data.ClockAlarm
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/** When alarm clocks ring next, and how to say it. Pure, so it's unit-tested. */
object ClockMath {
    /** The next time [alarm] rings strictly after [now]. */
    fun next(alarm: ClockAlarm, now: LocalDateTime): LocalDateTime {
        val time = LocalTime.of(alarm.hour, alarm.minute)
        var candidate = now.toLocalDate().atTime(time)
        if (!candidate.isAfter(now)) candidate = candidate.plusDays(1)
        if (alarm.days.isEmpty()) return candidate
        repeat(7) {
            if (candidate.dayOfWeek.value in alarm.days) return candidate
            candidate = candidate.plusDays(1)
        }
        return candidate
    }

    /** The enabled alarm that rings soonest, with its time. */
    fun soonest(alarms: List<ClockAlarm>, now: LocalDateTime): Pair<ClockAlarm, LocalDateTime>? =
        alarms.filter { it.enabled }.map { it to next(it, now) }.minByOrNull { it.second }

    /** "Rings in 2 d 6 h", "Rings in 7 h 12 min", "Rings in 25 min", "Rings in less than a minute". */
    fun ringsIn(from: LocalDateTime, at: LocalDateTime): String {
        val mins = Duration.between(from, at).toMinutes()
        val h = mins / 60
        val m = mins % 60
        val d = h / 24
        return when {
            mins < 1 -> "Rings in less than a minute"
            d >= 1 -> if (h % 24 == 0L) "Rings in ${d} d" else "Rings in ${d} d ${h % 24} h"
            h == 0L -> "Rings in $m min"
            m == 0L -> "Rings in $h h"
            else -> "Rings in $h h $m min"
        }
    }

    /** "Every day", "Weekdays", "Weekends", "Once", or "Mon, Wed, Fri". */
    fun repeatLabel(days: List<Int>): String {
        val set = days.toSet()
        return when {
            set.isEmpty() -> "Once"
            set.size == 7 -> "Every day"
            set == setOf(1, 2, 3, 4, 5) -> "Weekdays"
            set == setOf(6, 7) -> "Weekends"
            else -> set.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
        }
    }

    val DAY_SHORT = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
}
