package app.nearly.update

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The Play Store keeps this edition up to date, so it has no updater of its own:
 * nothing is checked, downloaded or installed here. The GitHub edition has the real one.
 */
@Suppress("UNUSED_PARAMETER")
object Updater {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    suspend fun checkOnOpen(): Release? = null
    suspend fun check(manual: Boolean = true): Release? = null
    suspend fun downloadAndInstall(context: Context, release: Release) = Unit
    fun dismiss() = Unit
}
