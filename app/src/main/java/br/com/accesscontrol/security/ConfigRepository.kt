package br.com.accesscontrol.security

import android.content.Context
import android.util.Base64
import br.com.accesscontrol.diag.AcLog
import br.com.accesscontrol.sip.DtmfMode
import br.com.accesscontrol.sip.SipTransport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile

/**
 * Configuração provisionada (cifrada) + importação do arquivo do administrador.
 *
 * Provisionamento: o administrador copia `provision.json` para
 * `/sdcard/Android/data/<pacote>/files/provision.json` (adb push). Ao abrir o app,
 * o arquivo é lido, validado, cifrado no Keystore e APAGADO (sobrescrito com zeros).
 */
class ConfigRepository(private val context: Context) {
    private val store = SecureStore(context)
    private val _config = MutableStateFlow<ProvisionedConfig?>(null)
    val config: StateFlow<ProvisionedConfig?> = _config.asStateFlow()
    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()
    private val _lastImport = MutableStateFlow<ImportResult>(ImportResult.None)
    val lastImport: StateFlow<ImportResult> = _lastImport.asStateFlow()

    sealed interface ImportResult {
        data object None : ImportResult
        data object Imported : ImportResult
        data class Invalid(val problems: List<String>) : ImportResult
    }

    /** Carrega a configuração e importa um novo arquivo, se houver. Chamar fora da main thread. */
    suspend fun refresh(): ImportResult = withContext(Dispatchers.IO) {
        val result = importIfPresent()
        if (result != ImportResult.None) _lastImport.value = result
        if (_config.value == null || result == ImportResult.Imported) {
            _config.value = runCatching { store.read()?.let { decode(JSONObject(String(it, Charsets.UTF_8))) } }
                .onFailure { AcLog.e(AcLog.SEC, "Falha ao ler configuração cifrada", it) }
                .getOrNull()
        }
        _loaded.value = true
        result
    }

    private fun importIfPresent(): ImportResult {
        val file = File(context.getExternalFilesDir(null), "provision.json")
        if (!file.exists()) return ImportResult.None
        return try {
            val json = JSONObject(file.readText(Charsets.UTF_8))
            val sip = json.getJSONObject("sip")
            val sector = json.optJSONObject("sector") ?: JSONObject()
            val door = json.optJSONObject("door") ?: JSONObject()
            val dtmf = json.getJSONObject("dtmf")
            val app = json.getJSONObject("app")

            val server = sip.optString("server").trim()
            val port = sip.optInt("port", 5060)
            val ext = sip.optString("extension").trim()
            val authId = sip.optString("authId").trim()
            val sipPwd = sip.optString("password")
            val code = dtmf.optString("code").trim()
            val appPwd = app.optString("password")
            val timeout = app.optInt("ringTimeoutSec", 30)
            val short = sector.optString("short", "").trim()
            val doorName = door.optString("name", "").trim()

            val problems = ProvisionedConfig.validate(server, port, ext, authId, sipPwd, code, appPwd, timeout, short, doorName)
            if (problems.isNotEmpty()) {
                AcLog.w(AcLog.SEC, "provision.json inválido: ${problems.joinToString()}")
                return ImportResult.Invalid(problems)
            }
            val cfg = ProvisionedConfig(
                sipServer = server,
                sipPort = port,
                sipTransport = if (sip.optString("transport", "tcp").equals("udp", true)) SipTransport.UDP else SipTransport.TCP,
                extension = ext,
                authId = authId,
                sipPassword = sipPwd,
                sectorName = sector.optString("name", short),
                sectorShort = short,
                doorName = doorName,
                doorLocation = door.optString("location", ""),
                readerLabel = door.optString("readerLabel", "Vídeo porteiro Intelbras"),
                readerHost = door.optString("readerHost", ""),
                readerProbePort = door.optInt("readerProbePort", 80),
                lockLabel = door.optString("lockLabel", "Fechadura"),
                lockDetail = door.optString("lockDetail", "Relé 1 · acionamento"),
                cameraLabel = door.optString("cameraLabel", "CAM · $doorName"),
                dtmfCode = code,
                dtmfMode = if (dtmf.optString("mode", "rfc2833").equals("sip_info", true)) DtmfMode.SIP_INFO else DtmfMode.RFC2833,
                ringTimeoutSec = timeout,
                appPassword = PasswordHasher.hash(appPwd.toCharArray()),
            )
            store.write(encode(cfg).toString().toByteArray(Charsets.UTF_8))
            AcLog.i(AcLog.SEC, "Configuração importada: $cfg")
            ImportResult.Imported
        } catch (t: Throwable) {
            AcLog.e(AcLog.SEC, "provision.json ilegível (${t.javaClass.simpleName})")
            ImportResult.Invalid(listOf("JSON ilegível"))
        } finally {
            wipe(file)
        }
    }

    /** Sobrescreve com zeros e apaga: o arquivo em texto claro não fica no aparelho. */
    private fun wipe(file: File) {
        runCatching {
            RandomAccessFile(file, "rws").use { raf -> raf.write(ByteArray(raf.length().toInt())) }
        }
        if (!file.delete()) AcLog.w(AcLog.SEC, "Não foi possível apagar provision.json")
    }

    fun clear() { store.clear(); _config.value = null }

    private fun encode(c: ProvisionedConfig) = JSONObject().apply {
        put("server", c.sipServer); put("port", c.sipPort); put("transport", c.sipTransport.name)
        put("ext", c.extension); put("authId", c.authId); put("sipPwd", c.sipPassword)
        put("sectorName", c.sectorName); put("sectorShort", c.sectorShort)
        put("doorName", c.doorName); put("doorLocation", c.doorLocation)
        put("readerLabel", c.readerLabel); put("readerHost", c.readerHost); put("readerProbePort", c.readerProbePort)
        put("lockLabel", c.lockLabel); put("lockDetail", c.lockDetail); put("cameraLabel", c.cameraLabel)
        put("dtmfCode", c.dtmfCode); put("dtmfMode", c.dtmfMode.name); put("ringTimeoutSec", c.ringTimeoutSec)
        put("pwSalt", b64(c.appPassword.salt)); put("pwHash", b64(c.appPassword.hash)); put("pwIter", c.appPassword.iterations)
    }

    private fun decode(j: JSONObject) = ProvisionedConfig(
        sipServer = j.getString("server"), sipPort = j.getInt("port"),
        sipTransport = SipTransport.valueOf(j.getString("transport")),
        extension = j.getString("ext"), authId = j.getString("authId"), sipPassword = j.getString("sipPwd"),
        sectorName = j.getString("sectorName"), sectorShort = j.getString("sectorShort"),
        doorName = j.getString("doorName"), doorLocation = j.getString("doorLocation"),
        readerLabel = j.getString("readerLabel"), readerHost = j.getString("readerHost"),
        readerProbePort = j.getInt("readerProbePort"),
        lockLabel = j.getString("lockLabel"), lockDetail = j.getString("lockDetail"), cameraLabel = j.getString("cameraLabel"),
        dtmfCode = j.getString("dtmfCode"), dtmfMode = DtmfMode.valueOf(j.getString("dtmfMode")),
        ringTimeoutSec = j.getInt("ringTimeoutSec"),
        appPassword = PasswordHasher.Hash(unb64(j.getString("pwSalt")), unb64(j.getString("pwHash")), j.getInt("pwIter")),
    )

    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)
    private fun unb64(s: String) = Base64.decode(s, Base64.NO_WRAP)
}
