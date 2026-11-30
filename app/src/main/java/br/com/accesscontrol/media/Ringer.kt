package br.com.accesscontrol.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import br.com.accesscontrol.R
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.diag.Perf

/**
 * Toque próprio: "trrrim · trrrim" + voz "Tem alguém na portaria", ciclo de 5 s em loop
 * (res/raw/toque_portaria.wav — arquivo próprio, igual em todos os aparelhos; sem TTS).
 */
class Ringer(private val context: Context) {
    private var player: MediaPlayer? = null
    private val vibrator: Vibrator? by lazy {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    }

    fun start() {
        if (player?.isPlaying == true) return
        stopPlayer()
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        player = runCatching {
            MediaPlayer.create(context, R.raw.toque_portaria, attrs, 0)?.apply {
                isLooping = true
                start()
            }
        }.onFailure { AcLog.e(AcLog.MEDIA, "Falha ao iniciar o toque", it) }.getOrNull()
        runCatching {
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 250, 900, 2950), 0))
        }
        Perf.since(Perf.INVITE, "INVITE → toque iniciado")
    }

    fun stop() {
        stopPlayer()
        runCatching { vibrator?.cancel() }
    }

    private fun stopPlayer() {
        player?.let { p -> runCatching { p.stop() }; p.release() }
        player = null
    }
}
