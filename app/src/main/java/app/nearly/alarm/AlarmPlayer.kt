package app.nearly.alarm

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.Build
import app.nearly.data.AlarmConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Plays the alarm on the alarm audio stream (so it rings in silent mode), loops it,
 * optionally ramps the volume up, and vibrates.
 */
class AlarmPlayer(private val context: Context, private val scope: CoroutineScope) {
    private var player: MediaPlayer? = null
    private var ramp: Job? = null
    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)

    val isPlaying get() = player != null

    fun start(config: AlarmConfig) {
        stop()
        val uri = config.soundUri?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                setDataSource(context, uri)
                isLooping = true
                setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                prepare()
                val startVol = if (config.gradualVolume) 0.15f else 1f
                setVolume(startVol, startVol)
                start()
            }
        }.getOrNull()

        if (config.gradualVolume) {
            ramp = scope.launch {
                var v = 0.15f
                while (isActive && v < 1f) {
                    delay(1_000)
                    v = (v + 0.03f).coerceAtMost(1f)
                    player?.setVolume(v, v)
                }
            }
        }
        if (config.vibrate) {
            val pattern = longArrayOf(0, 700, 400, 700, 400, 1200, 800)
            vibrator.vibrate(
                VibrationEffect.createWaveform(pattern, 0),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
            )
        }
    }

    fun stop() {
        ramp?.cancel()
        ramp = null
        player?.runCatching { stop(); release() }
        player = null
        vibrator.cancel()
    }
}
