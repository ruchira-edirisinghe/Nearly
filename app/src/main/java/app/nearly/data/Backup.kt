package app.nearly.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What goes in a backup file: everything except the trip that's running right now. */
@Serializable
data class BackupFile(
    val app: String = "Nearly",
    val version: Int = 1,
    val exportedAt: Long,
    val settings: Settings,
    val favorites: List<Favorite>,
    val history: List<TripRecord>,
    val clockAlarms: List<ClockAlarm> = emptyList(),
)

/** Result of restoring a backup, for the message shown afterwards. */
data class RestoreSummary(val newTrips: Int, val newPlaces: Int, val newAlarms: Int = 0)

/** Saves and restores saved places, trip history and settings as a JSON file. Pure, so it's unit-tested. */
object Backup {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun export(data: AppData, now: Long): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            exportedAt = now,
            settings = data.settings,
            favorites = data.favorites,
            history = data.history.filter { it.outcome != TripOutcome.IN_PROGRESS },
            clockAlarms = data.clockAlarms,
        ),
    )

    fun parse(text: String): BackupFile? = runCatching { json.decodeFromString(BackupFile.serializer(), text) }
        .getOrNull()?.takeIf { it.app == "Nearly" }

    /**
     * Merges a backup into what's on the phone: trips and places are added (never removed, matched by id),
     * settings come from the backup, and a running trip is left alone.
     */
    fun merge(current: AppData, backup: BackupFile): Pair<AppData, RestoreSummary> {
        val tripIds = current.history.map { it.id }.toSet()
        val newTrips = backup.history.filter { it.id !in tripIds && it.outcome != TripOutcome.IN_PROGRESS }
        val placeIds = current.favorites.map { it.id }.toSet()
        val newPlaces = backup.favorites.filter { it.id !in placeIds }
        val alarmIds = current.clockAlarms.map { it.id }.toSet()
        val newAlarms = backup.clockAlarms.filter { it.id !in alarmIds }
        val merged = current.copy(
            clockAlarms = current.clockAlarms + newAlarms,
            settings = backup.settings.copy(
                onboardingDone = current.settings.onboardingDone,
                // Backups made before Nearly asked for a name don't have one.
                name = backup.settings.name.ifBlank { current.settings.name },
            ),
            favorites = current.favorites + newPlaces,
            history = (current.history + newTrips).sortedByDescending { it.startedAt }.take(Store.MAX_HISTORY),
        )
        return merged to RestoreSummary(newTrips.size, newPlaces.size, newAlarms.size)
    }
}
