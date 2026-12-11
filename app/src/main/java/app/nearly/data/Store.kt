package app.nearly.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Everything Nearly remembers, saved as one small JSON file. */
@Serializable
data class AppData(
    val settings: Settings = Settings(),
    val favorites: List<Favorite> = emptyList(),
    val history: List<TripRecord> = emptyList(),
    /** The trip being tracked right now, so tracking survives the service being restarted. */
    val activePlan: TripPlan? = null,
    val activeRecordId: String? = null,
    /** Time-of-day alarms, separate from the location alarm. */
    val clockAlarms: List<ClockAlarm> = emptyList(),
)

/**
 * A tiny JSON-file store. Reads once at start, then every update writes the whole file
 * atomically. The data is a few KB, so this is simpler and safer than a database.
 */
class Store(context: Context) {
    private val file = File(context.filesDir, "nearly.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    private fun load(): AppData = runCatching {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText()) else AppData()
    }.getOrElse { AppData() }

    @Synchronized
    fun update(transform: (AppData) -> AppData) {
        _data.update(transform)
        save(_data.value)
    }

    private fun save(value: AppData) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), value))
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    fun updateSettings(transform: (Settings) -> Settings) = update { it.copy(settings = transform(it.settings)) }

    fun upsertRecord(record: TripRecord) = update { d ->
        val rest = d.history.filterNot { it.id == record.id }
        d.copy(history = (listOf(record) + rest).sortedByDescending { it.startedAt }.take(MAX_HISTORY))
    }

    fun deleteRecord(id: String) = update { d -> d.copy(history = d.history.filterNot { it.id == id }) }

    fun upsertFavorite(fav: Favorite) = update { d ->
        val i = d.favorites.indexOfFirst { it.id == fav.id }
        d.copy(favorites = if (i >= 0) d.favorites.toMutableList().also { it[i] = fav } else d.favorites + fav)
    }

    fun deleteFavorite(id: String) = update { d -> d.copy(favorites = d.favorites.filterNot { it.id == id }) }

    fun upsertClockAlarm(alarm: ClockAlarm) = update { d ->
        val i = d.clockAlarms.indexOfFirst { it.id == alarm.id }
        d.copy(clockAlarms = if (i >= 0) d.clockAlarms.toMutableList().also { it[i] = alarm } else d.clockAlarms + alarm)
    }

    fun deleteClockAlarm(id: String) = update { d -> d.copy(clockAlarms = d.clockAlarms.filterNot { it.id == id }) }

    companion object {
        const val MAX_HISTORY = 300
    }
}
