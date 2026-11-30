package br.com.accesscontrol.security

import br.com.accesscontrol.sip.DtmfMode
import br.com.accesscontrol.sip.SipTransport

/**
 * Configuração do celular do setor, enviada uma única vez pelo administrador (arquivo via ADB)
 * e guardada cifrada. O usuário nunca vê a senha SIP nem o código de abertura.
 */
data class ProvisionedConfig(
    val sipServer: String,
    val sipPort: Int,
    val sipTransport: SipTransport,
    val extension: String,
    val authId: String,
    val sipPassword: String,
    val sectorName: String,
    val sectorShort: String,
    val doorName: String,
    val doorLocation: String,
    val readerLabel: String,
    val readerHost: String,
    val readerProbePort: Int,
    val lockLabel: String,
    val lockDetail: String,
    val cameraLabel: String,
    val dtmfCode: String,
    val dtmfMode: DtmfMode,
    val ringTimeoutSec: Int,
    val appPassword: PasswordHasher.Hash,
) {
    /** Nunca expõe segredos em logs/exceções. */
    override fun toString(): String =
        "ProvisionedConfig(server=$sipServer:$sipPort/$sipTransport, ext=$extension, sector=$sectorShort, door=$doorName, dtmfMode=$dtmfMode)"

    companion object {
        /** Valida os campos. Retorna a lista de problemas (nomes de campos, nunca valores). */
        fun validate(
            server: String, port: Int, extension: String, authId: String, sipPassword: String,
            dtmfCode: String, appPassword: String, ringTimeoutSec: Int, sectorShort: String, doorName: String,
        ): List<String> = buildList {
            if (server.isBlank()) add("sip.server")
            if (port !in 1..65535) add("sip.port")
            if (!extension.matches(Regex("[0-9]{2,8}"))) add("sip.extension (só dígitos)")
            if (authId.isBlank()) add("sip.authId")
            if (sipPassword.isEmpty()) add("sip.password")
            if (!dtmfCode.matches(Regex("[0-9*]{1,9}"))) add("dtmf.code (1 a 9 dígitos)")
            if (appPassword.isEmpty()) add("app.password")
            if (ringTimeoutSec !in 10..120) add("app.ringTimeoutSec (10 a 120)")
            if (sectorShort.isBlank()) add("sector.short")
            if (doorName.isBlank()) add("door.name")
        }
    }
}
