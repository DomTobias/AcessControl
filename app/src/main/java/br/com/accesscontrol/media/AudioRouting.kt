package br.com.accesscontrol.media

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import br.com.accesscontrol.diag.AcLog

/**
 * Áudio da chamada em MODE_IN_COMMUNICATION (ativa AEC/NS do aparelho na captura
 * VOICE_COMMUNICATION usada pelo PJSIP) e saída no alto-falante (uso tipo interfone).
 */
class AudioRouting(context: Context) {
    private val am = context.getSystemService(AudioManager::class.java)
    private var active = false

    fun enterCall() {
        if (active) return
        active = true
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val speaker = am.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
            val wired = am.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            (wired ?: speaker)?.let { am.setCommunicationDevice(it) }
        } else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = true
        }
        AcLog.d(AcLog.MEDIA, "Áudio: modo comunicação, alto-falante")
    }

    fun leaveCall() {
        if (!active) return
        active = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.clearCommunicationDevice()
        else {
            @Suppress("DEPRECATION")
            am.isSpeakerphoneOn = false
        }
        am.mode = AudioManager.MODE_NORMAL
        AcLog.d(AcLog.MEDIA, "Áudio liberado")
    }
}
