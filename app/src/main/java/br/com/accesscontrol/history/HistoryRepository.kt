package br.com.accesscontrol.history

import android.content.Context
import br.com.accesscontrol.diag.AcLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class HistoryResult { AUTHORIZED, DENIED, EXPIRED }

data class HistoryEntry(
    val atMs: Long,
    val result: HistoryResult,
    val durationSec: Int,
    val extension: String,
    val doorName: String,
    /** true só se o equipamento confirmou a abertura (não há retorno nesta versão). */
    val confirmed: Boolean = false,
    val detail: String? = null,
)

/** Histórico apenas local (arquivo JSON pequeno, últimos [MAX] registros). */
class HistoryRepository(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "history.json")
    private val _entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) { _entries.value = load() }
    }

    fun add(entry: HistoryEntry) {
        val list = (listOf(entry) + _entries.value).take(MAX)
        _entries.value = list
        scope.launch(Dispatchers.IO) { save(list) }
    }

    fun clear() {
        _entries.value = emptyList()
        scope.launch(Dispatchers.IO) { file.delete() }
    }

    private fun load(): List<HistoryEntry> = runCatching {
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            HistoryEntry(
                atMs = o.getLong("at"),
                result = HistoryResult.valueOf(o.getString("r")),
                durationSec = o.getInt("d"),
                extension = o.getString("ext"),
                doorName = o.getString("door"),
                confirmed = o.optBoolean("ok", false),
                detail = if (o.has("det")) o.getString("det") else null,
            )
        }
    }.onFailure { AcLog.e(AcLog.CALL, "Histórico ilegível; recomeçando", it) }.getOrDefault(emptyList())

    @Synchronized
    private fun save(list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("at", e.atMs); put("r", e.result.name); put("d", e.durationSec)
                put("ext", e.extension); put("door", e.doorName); put("ok", e.confirmed)
                e.detail?.let { put("det", it) }
            })
        }
        val tmp = File(file.parentFile, "history.json.tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    private companion object { const val MAX = 500 }
}
