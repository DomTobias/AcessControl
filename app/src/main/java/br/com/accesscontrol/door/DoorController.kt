package br.com.accesscontrol.door

import android.os.SystemClock
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.diag.Perf
import br.com.accesscontrol.security.ProvisionedConfig
import br.com.accesscontrol.sip.DtmfMode
import br.com.accesscontrol.sip.SipEngine
import java.util.concurrent.ConcurrentHashMap

/** Montagem do comando DTMF (docs/analise/04-dtmf.md). Puro — testado em DtmfCommandTest. */
object DtmfCommand {
    /** Duração por dígito + intervalo (ms) usados para esperar o fim do envio antes do BYE. */
    private const val PER_DIGIT_MS = 160 + 100
    private const val TAIL_MS = 1200

    /**
     * RFC 2833: o SS 5531 exige `#` antes e depois do código (manual da Interface Web, exemplo `#123#`).
     * SIP INFO: o código como cadastrado no leitor.
     */
    fun build(code: String, mode: DtmfMode): String {
        require(code.matches(Regex("[0-9*]{1,9}"))) { "código inválido" }
        return if (mode == DtmfMode.RFC2833) "#$code#" else code
    }

    fun hangupDelayMs(sequence: String): Long = (sequence.length * PER_DIGIT_MS + TAIL_MS).toLong()
}

/**
 * Regras de liberação: chamada válida, anti-duplo acionamento por chamada, falha clara.
 * O código nunca aparece em log, tela ou mensagem de erro.
 */
class DoorController(
    private val engine: SipEngine,
    private val config: () -> ProvisionedConfig?,
) {
    private val sentFor = ConcurrentHashMap.newKeySet<String>()

    data class Outcome(val success: Boolean, val message: String?, val hangupDelayMs: Long)

    suspend fun open(callId: String): Outcome {
        val cfg = config() ?: return Outcome(false, "Celular sem configuração de abertura.", 0)
        if (!sentFor.add(callId)) {
            AcLog.w(AcLog.DOOR, "Acionamento duplicado ignorado ($callId)")
            return Outcome(true, null, 0)
        }
        val seq = runCatching { DtmfCommand.build(cfg.dtmfCode, cfg.dtmfMode) }.getOrElse {
            sentFor.remove(callId)
            return Outcome(false, "Código de abertura inválido na configuração.", 0)
        }
        val t0 = SystemClock.elapsedRealtime()
        val r = engine.sendDtmf(callId, seq, cfg.dtmfMode)
        val dt = SystemClock.elapsedRealtime() - t0
        return if (r.isSuccess) {
            AcLog.i(AcLog.DOOR, "Comando de abertura enviado (${cfg.dtmfMode}, ${seq.length} dígitos) em $dt ms")
            Perf.since(Perf.DOOR_CONFIRM, "Abrir porta confirmado → DTMF enviado", once = true)
            Outcome(true, null, DtmfCommand.hangupDelayMs(seq))
        } else {
            sentFor.remove(callId)    // permite "Tentar novamente" enquanto a chamada estiver ativa
            AcLog.w(AcLog.DOOR, "Falha no envio do comando de abertura: ${r.exceptionOrNull()?.message}")
            Outcome(false, "Falha ao enviar o comando de abertura. ${r.exceptionOrNull()?.message ?: ""}".trim(), 0)
        }
    }

    fun forget(callId: String) { sentFor.remove(callId) }
}
