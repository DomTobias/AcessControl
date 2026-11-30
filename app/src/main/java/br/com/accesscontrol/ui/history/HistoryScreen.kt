package br.com.accesscontrol.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.accesscontrol.history.HistoryEntry
import br.com.accesscontrol.history.HistoryResult
import br.com.accesscontrol.ui.components.AcIcon
import br.com.accesscontrol.ui.components.Icons
import br.com.accesscontrol.ui.components.StrokeIcon
import br.com.accesscontrol.ui.components.tap
import br.com.accesscontrol.ui.theme.AcColors
import br.com.accesscontrol.ui.theme.AcFonts
import br.com.accesscontrol.ui.theme.Title
import br.com.accesscontrol.ui.theme.Txt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Estilo visual por resultado (Autorizado / Negado / Expirado). */
data class ResultStyle(val label: String, val icon: AcIcon, val bg: Color, val fg: Color) {
    companion object {
        fun of(r: HistoryResult) = when (r) {
            HistoryResult.AUTHORIZED -> ResultStyle("Autorizado", Icons.check, AcColors.greenSoft, AcColors.greenText)
            HistoryResult.DENIED -> ResultStyle("Negado", Icons.close, AcColors.redSoft, AcColors.redText)
            HistoryResult.EXPIRED -> ResultStyle("Expirado", AcIcon(listOf("M8 12h8")), AcColors.neutralSoft, AcColors.chipText)
        }

        fun who(e: HistoryEntry) = when (e.result) {
            HistoryResult.EXPIRED -> e.detail ?: "Chamada não atendida"
            else -> "Responsável: ramal ${e.extension}"
        }
    }
}

private enum class Filter(val label: String, val result: HistoryResult?) {
    ALL("Todos", null), OK("Autorizados", HistoryResult.AUTHORIZED), NO("Negados", HistoryResult.DENIED), EXP("Expirados", HistoryResult.EXPIRED)
}

private enum class Period(val label: String, val days: Int?) { ALL("todo o período", null), TODAY("hoje", 0), WEEK("últimos 7 dias", 7) }

/** Tela 4 — Histórico local do setor. */
@Composable
fun HistoryScreen(entries: List<HistoryEntry>, doorName: String, extension: String, modifier: Modifier = Modifier) {
    var filter by rememberSaveable { mutableStateOf(Filter.ALL) }
    var period by rememberSaveable { mutableStateOf(Period.ALL) }
    val inPeriod = remember(entries, period) {
        val days = period.days ?: return@remember entries
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -days)
        }
        entries.filter { it.atMs >= cal.timeInMillis }
    }
    val shown = remember(inPeriod, filter) { inPeriod.filter { filter.result == null || it.result == filter.result } }
    val date = remember { SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")) }
    val time = remember { SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR")) }

    Column(modifier.fillMaxSize().background(AcColors.bg)) {
        Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Title("Histórico")
                    Txt("$doorName · ramal $extension" + if (period != Period.ALL) " · ${period.label}" else "", size = 13.sp, color = AcColors.textMuted)
                }
                Box(
                    Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(AcColors.surface)
                        .border(1.dp, AcColors.borderStrong, RoundedCornerShape(13.dp))
                        .tap { period = Period.entries[(period.ordinal + 1) % Period.entries.size] }
                        .semantics { contentDescription = "Filtrar por período: ${period.label}" },
                    contentAlignment = Alignment.Center,
                ) { StrokeIcon(Icons.calendar, if (period == Period.ALL) AcColors.chipText else AcColors.green, 20.dp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Total(inPeriod.count { it.result == HistoryResult.AUTHORIZED }, "Autorizados", AcColors.greenText, Modifier.weight(1f))
                Total(inPeriod.count { it.result == HistoryResult.DENIED }, "Negados", AcColors.redText, Modifier.weight(1f))
                Total(inPeriod.count { it.result == HistoryResult.EXPIRED }, "Expirados", AcColors.chipText, Modifier.weight(1f))
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Filter.entries.forEach { f ->
                    val on = f == filter
                    Box(
                        Modifier.height(40.dp).clip(RoundedCornerShape(999.dp))
                            .background(if (on) AcColors.text else AcColors.surface)
                            .border(1.dp, if (on) AcColors.text else AcColors.borderStrong, RoundedCornerShape(999.dp))
                            .tap { filter = f }.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { Txt(f.label, size = 13.sp, weight = FontWeight.SemiBold, color = if (on) AcColors.bg else AcColors.chipText) }
                }
            }
        }

        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (shown.isEmpty()) item {
                Txt("Nenhum registro neste filtro.", Modifier.fillMaxWidth().padding(vertical = 40.dp), color = AcColors.textMuted, align = TextAlign.Center)
            }
            items(shown, key = { it.atMs }) { e -> Item(e, date.format(Date(e.atMs)), time.format(Date(e.atMs))) }
        }
    }
}

@Composable
private fun Total(n: Int, label: String, color: Color, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(AcColors.surface).border(1.dp, AcColors.border, RoundedCornerShape(14.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Txt(n.toString(), size = 22.sp, weight = FontWeight.Bold, color = color, family = AcFonts.grotesk)
        Txt(label, size = 12.sp, color = AcColors.textMuted)
    }
}

@Composable
private fun Item(e: HistoryEntry, date: String, time: String) {
    val st = ResultStyle.of(e.result)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AcColors.surface).border(1.dp, AcColors.border, RoundedCornerShape(16.dp)).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(st.bg), contentAlignment = Alignment.Center) {
            StrokeIcon(st.icon, st.fg, 18.dp, 2.4f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Txt(e.doorName, Modifier.weight(1f), size = 15.sp, weight = FontWeight.SemiBold, maxLines = 1)
                Box(Modifier.clip(RoundedCornerShape(999.dp)).background(st.bg).padding(horizontal = 9.dp, vertical = 3.dp)) {
                    Txt(st.label, size = 11.sp, weight = FontWeight.Bold, color = st.fg)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StrokeIcon(Icons.user, AcColors.textMuted, 13.dp, 2f)
                Txt(ResultStyle.who(e), size = 12.sp, color = AcColors.textMuted, maxLines = 1)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StrokeIcon(Icons.clock, AcColors.textMuted, 13.dp, 2f)
                Txt("$date · $time · chamada ${mmss(e.durationSec)}", size = 12.sp, color = AcColors.textMuted, family = AcFonts.mono)
            }
        }
    }
}

private fun mmss(s: Int) = "%02d:%02d".format(s / 60, s % 60)
