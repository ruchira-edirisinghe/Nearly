package app.nearly.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BackupTest {
    private val fort = Place("Colombo Fort", GeoPoint(6.9339, 79.8500))
    private fun trip(id: String, at: Long, outcome: TripOutcome = TripOutcome.ARRIVED) = TripRecord(
        id = id, destinationName = "Fort", destination = fort.point, mode = TravelMode.TRAIN,
        startedAt = at, endedAt = at + 60_000, startDistanceMeters = 1000.0, outcome = outcome, radiusMeters = 2000,
    )

    @Test
    fun roundTripsWithoutTheRunningTrip() {
        val data = AppData(
            settings = Settings(snoozeMeters = 800, onboardingDone = true),
            favorites = listOf(Favorite("f1", fort, emoji = "🚉")),
            history = listOf(trip("a", 2), trip("live", 3, TripOutcome.IN_PROGRESS)),
        )
        val file = Backup.parse(Backup.export(data, now = 10))!!
        assertEquals(800, file.settings.snoozeMeters)
        assertEquals("🚉", file.favorites.single().emoji)
        assertEquals(listOf("a"), file.history.map { it.id })
    }

    @Test
    fun mergeAddsWithoutDuplicatesAndKeepsTheActiveTrip() {
        val plan = TripPlan("p", fort)
        val current = AppData(
            settings = Settings(onboardingDone = true),
            favorites = listOf(Favorite("f1", fort)),
            history = listOf(trip("a", 5)),
            activePlan = plan,
            clockAlarms = listOf(ClockAlarm("c1", 6, 30)),
        )
        val backup = BackupFile(
            exportedAt = 0,
            settings = Settings(snoozeMeters = 1200, onboardingDone = false),
            favorites = listOf(Favorite("f1", fort), Favorite("f2", fort.copy(name = "Home"))),
            history = listOf(trip("a", 5), trip("b", 9), trip("c", 1)),
            clockAlarms = listOf(ClockAlarm("c1", 6, 30), ClockAlarm("c2", 7, 15, listOf(6, 7))),
        )
        val (merged, summary) = Backup.merge(current, backup)
        assertEquals(RestoreSummary(newTrips = 2, newPlaces = 1, newAlarms = 1), summary)
        assertEquals(listOf("c1", "c2"), merged.clockAlarms.map { it.id })
        assertEquals(listOf("b", "a", "c"), merged.history.map { it.id })
        assertEquals(listOf("f1", "f2"), merged.favorites.map { it.id })
        assertEquals(1200, merged.settings.snoozeMeters)
        assertEquals(true, merged.settings.onboardingDone)
        assertNotNull(merged.activePlan)
    }

    @Test
    fun restoringBringsTheNameBackButNeverBlanksIt() {
        val here = AppData(settings = Settings(name = "Ruchira"))
        fun restored(name: String) = Backup.merge(here, BackupFile(exportedAt = 0, settings = Settings(name = name), favorites = emptyList(), history = emptyList())).first.settings.name
        assertEquals("Ruchira", restored(""))
        assertEquals("Nimal", restored("Nimal"))
    }

    @Test
    fun rejectsOtherFiles() {
        assertNull(Backup.parse("""{"hello": 1}"""))
        assertNull(Backup.parse("not json"))
    }
}
