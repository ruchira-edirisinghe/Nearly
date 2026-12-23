package app.nearly.update

/** A published release with an APK attached. */
data class Release(val version: String, val notes: String, val apkUrl: String, val sizeBytes: Long, val pageUrl: String)

/** Where the update flow is, for the update sheet and Settings. */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    /** [manual] is true when the user asked (Settings), so a skipped version is still shown. */
    data class Available(val release: Release, val manual: Boolean = false) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val release: Release?, val message: String) : UpdateState
}
