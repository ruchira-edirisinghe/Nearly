package app.nearly.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import app.nearly.BuildConfig
import app.nearly.net.OpenServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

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

/**
 * Finds new versions on the project's GitHub releases, downloads the APK and hands it to
 * Android's package installer. Releases are signed with the same key, so they update in place.
 */
object Updater {
    const val REPO = "ruchira-edirisinghe/Nearly"
    private const val LATEST = "https://api.github.com/repos/$REPO/releases/latest"

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class GhAsset(val name: String, @SerialName("browser_download_url") val url: String, val size: Long = 0)

    @Serializable
    private data class GhRelease(
        @SerialName("tag_name") val tag: String,
        val body: String? = null,
        @SerialName("html_url") val htmlUrl: String = "",
        val draft: Boolean = false,
        val prerelease: Boolean = false,
        val assets: List<GhAsset> = emptyList(),
    )

    /** Turns GitHub's "latest release" JSON into a [Release], or null if it has no APK. */
    fun parse(text: String): Release? {
        val r = runCatching { json.decodeFromString(GhRelease.serializer(), text) }.getOrNull() ?: return null
        if (r.draft || r.prerelease) return null
        val apk = r.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: return null
        return Release(r.tag.removePrefix("v").removePrefix("V"), r.body.orEmpty().trim(), apk.url, apk.size, r.htmlUrl)
    }

    /** True if [candidate] is a later version than [current], comparing "0.10.2"-style numbers. */
    fun isNewer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate)
        val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private var lastCheck = 0L

    /** Automatic check when the app comes to the front, at most every half hour (GitHub rate-limits). */
    suspend fun checkOnOpen(): Release? {
        val now = System.currentTimeMillis()
        if (now - lastCheck < 30 * 60_000L) return null
        return check(manual = false)
    }

    /** Checks GitHub. Returns the newer release if there is one. */
    suspend fun check(manual: Boolean = true): Release? {
        val busy = _state.value
        if (busy is UpdateState.Downloading || busy is UpdateState.Installing) return null
        lastCheck = System.currentTimeMillis()
        _state.value = UpdateState.Checking
        val release = withContext(Dispatchers.IO) {
            runCatching {
                val conn = URL(LATEST).openConnection() as HttpURLConnection
                conn.setRequestProperty("User-Agent", OpenServices.USER_AGENT)
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                conn.connectTimeout = 10_000
                conn.readTimeout = 15_000
                try {
                    if (conn.responseCode !in 200..299) null
                    else parse(conn.inputStream.bufferedReader().use { it.readText() })
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
        val newer = release?.takeIf { isNewer(it.version, BuildConfig.VERSION_NAME) }
        _state.value = when {
            newer != null -> UpdateState.Available(newer, manual)
            release != null -> UpdateState.UpToDate
            else -> UpdateState.Failed(null, "Couldn't reach GitHub")
        }
        return newer
    }

    fun dismiss() {
        if (_state.value is UpdateState.Available || _state.value is UpdateState.Failed) _state.value = UpdateState.Idle
    }

    /** Downloads [release] with progress, then starts the system install. */
    suspend fun downloadAndInstall(context: Context, release: Release) {
        val app = context.applicationContext
        _state.value = UpdateState.Downloading(release, 0f)
        val file = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(app.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
                val out = File(dir, "Nearly-${release.version}.apk")
                // GitHub redirects asset downloads to its CDN (https to https, which is followed automatically).
                val conn = URL(release.apkUrl).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("User-Agent", OpenServices.USER_AGENT)
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: release.sizeBytes
                conn.inputStream.use { input ->
                    out.outputStream().use { output ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var last = 0f
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            done += n
                            val p = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
                            if (p - last >= 0.01f) { last = p; _state.value = UpdateState.Downloading(release, p) }
                        }
                    }
                }
                conn.disconnect()
                out
            }
        }.getOrElse {
            _state.value = UpdateState.Failed(release, "Download failed. Check your connection and try again.")
            return
        }
        _state.value = UpdateState.Installing(release)
        runCatching { install(app, file) }.onFailure {
            _state.value = UpdateState.Failed(release, "Couldn't start the installer")
        }
    }

    /** Streams the APK into a PackageInstaller session; [InstallReceiver] handles the result. */
    private suspend fun install(context: Context, apk: File) = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("nearly.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val callback = PendingIntent.getBroadcast(
                context, id, Intent(context, InstallReceiver::class.java).setAction(InstallReceiver.ACTION), flags,
            )
            session.commit(callback.intentSender)
        }
    }

    internal fun onInstallFailed(message: String) {
        val release = (_state.value as? UpdateState.Installing)?.release
        _state.value = UpdateState.Failed(release, message)
    }

    internal fun onUserActionShown() {
        // The system dialog is up; if the user backs out we come back to "available".
        val release = (_state.value as? UpdateState.Installing)?.release ?: return
        _state.value = UpdateState.Available(release)
    }
}
