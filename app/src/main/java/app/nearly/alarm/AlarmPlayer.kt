package app.nearly.alarm

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import app.nearly.data.AlarmConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Plays the alarm on the alarm audio stream (so it rings in silent mode), loops it,
 * optionally ramps the volume up, vibrates, reads the stop out loud and flashes the torch.
 */
class AlarmPlayer(private val context: Context, private val scope: CoroutineScope) {
    private var player: MediaPlayer? = null
    private var ramp: Job? = null
    private var voice: Job? = null
    private var strobe: Job? = null
    private var tts: TextToSpeech? = null
    /** Ring volume the ramp has reached; speech ducks under it and then restores it. */
    private var volume = 1f
    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= 31) context.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)

    val isPlaying get() = player != null

    /** Starts ringing. [announcement] is read aloud every so often when the config asks for it. */
    fun start(config: AlarmConfig, announcement: String? = null) {
        stop()
        val uri = config.soundUri?.let(Uri::parse)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        volume = if (config.gradualVolume) 0.15f else 1f
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(ALARM_AUDIO)
                setDataSource(context, uri)
                isLooping = true
                setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
                prepare()
                setVolume(volume, volume)
                start()
            }
        }.getOrNull()

        if (config.gradualVolume) {
            ramp = scope.launch {
                while (isActive && volume < 1f) {
                    delay(1_000)
                    volume = (volume + 0.03f).coerceAtMost(1f)
                    if (!speaking) player?.setVolume(volume, volume)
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
        if (config.speak && announcement != null) speakEvery(announcement)
        if (config.flash) flashTorch()
    }

    fun stop() {
        ramp?.cancel()
        ramp = null
        voice?.cancel()
        voice = null
        // Only touch the torch if we were flashing it, so we never switch off someone's flashlight.
        strobe?.let { it.cancel(); torch(false) }
        strobe = null
        tts?.runCatching { stop(); shutdown() }
        tts = null
        speaking = false
        player?.runCatching { stop(); release() }
        player = null
        vibrator.cancel()
    }

    // --- spoken announcement -------------------------------------------------------------------

    @Volatile private var speaking = false

    private fun speakEvery(text: String) {
        val engine = TextToSpeech(context) { status ->
            if (status != TextToSpeech.SUCCESS) return@TextToSpeech
            scope.launch {
                val t = tts ?: return@launch
                t.setAudioAttributes(ALARM_AUDIO)
                if (t.isLanguageAvailable(Locale.getDefault()) >= TextToSpeech.LANG_AVAILABLE) t.language = Locale.getDefault()
                else t.language = Locale.UK
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        speaking = true
                        // Let the voice cut through: the tone drops to a murmur while it talks.
                        player?.setVolume(volume * 0.2f, volume * 0.2f)
                    }
                    override fun onDone(utteranceId: String?) = restore()
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = restore()
                })
                voice = scope.launch {
                    delay(2_500)
                    while (isActive) {
                        t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nearly-alarm")
                        delay(SPEAK_EVERY_MS)
                    }
                }
            }
        }
        tts = engine
    }

    private fun restore() {
        speaking = false
        player?.setVolume(volume, volume)
    }

    // --- torch -------------------------------------------------------------------------------

    private val cameras by lazy { context.getSystemService(CameraManager::class.java) }
    private val torchId: String? by lazy {
        runCatching {
            cameras?.cameraIdList?.firstOrNull { id ->
                val c = cameras!!.getCameraCharacteristics(id)
                c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                    c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
            }
        }.getOrNull()
    }

    private fun flashTorch() {
        if (torchId == null) return
        strobe = scope.launch {
            // Two quick blinks, then a pause: reads as an alarm rather than a broken light.
            val beat = longArrayOf(120, 160, 120, 900)
            var on = true
            while (isActive) {
                for (ms in beat) {
                    torch(on)
                    on = !on
                    delay(ms)
                }
            }
        }
    }

    private fun torch(on: Boolean) {
        val id = torchId ?: return
        runCatching { cameras?.setTorchMode(id, on) }
    }

    companion object {
        private const val SPEAK_EVERY_MS = 15_000L
        private val ALARM_AUDIO: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    }
}
