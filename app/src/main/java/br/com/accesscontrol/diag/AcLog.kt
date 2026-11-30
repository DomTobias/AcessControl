package br.com.accesscontrol.diag

import android.content.Context
import android.os.SystemClock
import android.util.Log
import br.com.accesscontrol.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Logs de diagnóstico com tags por módulo.
 *
 * Regras: nunca registrar senhas, Auth ID, código DTMF ou conteúdo de credenciais.
 * No build de debug os logs também vão para arquivo em
 * `/sdcard/Android/data/br.com.accesscontrol.debug/files/logs/` (exportável com `adb pull`).
 * No release, `Log.v/d/i` são removidos pelo R8 (proguard-rules.pro).
 */
object AcLog {
    const val SIP = "AC-SIP"
    const val MEDIA = "AC-MEDIA"
    const val CALL = "AC-CALL"
    const val DOOR = "AC-DOOR"
    const val UI = "AC-UI"
    const val PERF = "AC-PERF"
    const val SEC = "AC-SEC"

    private var logDir: File? = null
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "ac-log").apply { isDaemon = true } }
    private val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private const val MAX_FILE_BYTES = 2L * 1024 * 1024

    fun init(context: Context) {
        if (!BuildConfig.DEBUG) return
        logDir = context.getExternalFilesDir("logs")?.apply { mkdirs() }
    }

    fun d(tag: String, msg: String) { Log.d(tag, msg); toFile("D", tag, msg) }
    fun i(tag: String, msg: String) { Log.i(tag, msg); toFile("I", tag, msg) }
    fun w(tag: String, msg: String, t: Throwable? = null) {
        Log.w(tag, msg, t); toFile("W", tag, msg + (t?.let { " | ${it.javaClass.simpleName}: ${it.message}" } ?: ""))
    }
    fun e(tag: String, msg: String, t: Throwable? = null) {
        Log.e(tag, msg, t); toFile("E", tag, msg + (t?.let { " | ${it.javaClass.simpleName}: ${it.message}" } ?: ""))
    }

    private fun toFile(level: String, tag: String, msg: String) {
        val dir = logDir ?: return
        val line = "${stamp.format(Date())} $level/$tag: $msg\n"
        writer.execute {
            runCatching {
                val f = File(dir, "accesscontrol.log")
                if (f.length() > MAX_FILE_BYTES) f.renameTo(File(dir, "accesscontrol.1.log"))
                f.appendText(line)
            }
        }
    }
}

/** Medições de latência (ms) da seção 7.2, registradas com a tag AC-PERF. */
object Perf {
    const val INVITE = "invite"
    const val AUDIO_REQ = "audio-req"
    const val DOOR_CONFIRM = "door-confirm"

    private val marks = ConcurrentHashMap<String, Long>()

    fun mark(key: String) { marks[key] = SystemClock.elapsedRealtime() }

    /** Registra "label: X ms" desde a marca [key]. Retorna o tempo ou -1. */
    fun since(key: String, label: String, once: Boolean = false): Long {
        val t0 = (if (once) marks.remove(key) else marks[key]) ?: return -1
        val dt = SystemClock.elapsedRealtime() - t0
        AcLog.i(AcLog.PERF, "$label: $dt ms")
        return dt
    }
}
