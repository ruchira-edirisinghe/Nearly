package app.nearly.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import app.nearly.NearlyApp
import app.nearly.data.Backup
import app.nearly.data.RestoreSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Returns an action that picks a backup file and merges it in. [onRestored] runs only if that worked. */
@Composable
fun rememberRestore(onRestored: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
                    .getOrNull()?.let(Backup::parse)
            }
            val message = if (file == null) {
                "That isn't a Nearly backup"
            } else {
                var summary: RestoreSummary? = null
                NearlyApp.store.update { current -> Backup.merge(current, file).also { summary = it.second }.first }
                onRestored()
                summary!!.let { "Restored ${it.newTrips} trips, ${it.newPlaces} places and ${it.newAlarms} alarms" }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    return { picker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
}
