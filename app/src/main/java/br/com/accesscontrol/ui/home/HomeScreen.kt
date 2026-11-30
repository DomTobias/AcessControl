package br.com.accesscontrol.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.accesscontrol.history.HistoryEntry
import br.com.accesscontrol.sip.RegistrationState
import br.com.accesscontrol.status.EquipmentStatus
import br.com.accesscontrol.status.Health
import br.com.accesscontrol.ui.components.Icons
import br.com.accesscontrol.ui.components.NoticeRow
import br.com.accesscontrol.ui.components.Pill
import br.com.accesscontrol.ui.components.PulseDot
import br.com.accesscontrol.ui.components.StrokeIcon
import br.com.accesscontrol.ui.components.tap
import br.com.accesscontrol.ui.history.ResultStyle
import br.com.accesscontrol.ui.theme.AcColors
import br.com.accesscontrol.ui.theme.Mono
import br.com.accesscontrol.ui.theme.Title
import br.com.accesscontrol.ui.theme.Txt
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class HomeUi(
    val sectorName: String,
    val sectorShort: String,
    val extension: String,
    val doorName: String,
    val doorLocation: String,
    val readerLabel: String,
    val readerHost: String,
    val lockLabel: String,
    val lockDetail: String,
    val registration: RegistrationState,
    val equipment: EquipmentStatus,
    val recent: List<HistoryEntry>,
    val notices: List<Notice>,
    val showSimulate: Boolean,
)

data class Notice(val text: String, val action: String, val onClick: () -> Unit)

/** Tela 2 — Início do setor. */
@Composable
fun HomeScreen(ui: HomeUi, onSeeAll: () -> Unit, onSimulate: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(AcColors.bg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Txt("${greeting()}, setor", size = 13.sp, color = AcColors.textMuted)
                Title(ui.sectorName)
            }
            Row(
                Modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(AcColors.chip)
                    .border(1.dp, AcColors.borderStrong, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StrokeIcon(Icons.phone, AcColors.chipText, 15.dp, 2f)
                Mono(ui.extension, size = 13.sp, color = AcColors.chipText, weight = FontWeight.Bold)
            }
        }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            RegistrationCard(ui.registration, ui.extension, ui.equipment.pbxLatencyMs)
            if (ui.notices.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ui.notices.forEach { NoticeRow(it.text, it.action, it.onClick) }
                }
            }
            DoorCard(ui)
            if (ui.showSimulate) SimulateButton(onSimulate)
            RecentCalls(ui, onSeeAll)
        }
    }
}

@Composable
private fun RegistrationCard(reg: RegistrationState, ext: String, latency: Long?) {
    data class S(val title: String, val sub: String, val fg: Color, val bg: Color, val bd: Color, val titleC: Color, val subC: Color, val pulse: Boolean, val wifiOk: Boolean)
    val s = when (reg) {
        is RegistrationState.Registered -> S(
            "Pronto para receber chamadas",
            "Ramal $ext registrado" + (latency?.let { " · latência $it ms" } ?: ""),
            AcColors.green, AcColors.greenSoft, AcColors.greenBorder, AcColors.greenPaler, AcColors.greenLight, true, true,
        )
        RegistrationState.Registering, RegistrationState.Idle -> S(
            "Registrando ramal…", "Conectando o ramal $ext ao PABX",
            AcColors.amber, AcColors.amberSoft, AcColors.amberBorder, AcColors.amberLight, AcColors.amber, true, true,
        )
        RegistrationState.NoNetwork -> S(
            "Sem rede", "Aguardando Wi-Fi ou dados móveis para registrar o ramal $ext",
            AcColors.red, AcColors.redSoft, AcColors.redBorder, AcColors.redLight, AcColors.redText, false, false,
        )
        is RegistrationState.Failed -> S(
            "Falha de registro", "Ramal $ext · ${reg.code} ${reg.reason}".trim(),
            AcColors.red, AcColors.redSoft, AcColors.redBorder, AcColors.redLight, AcColors.redText, false, false,
        )
        RegistrationState.LibraryMissing -> S(
            "Biblioteca SIP não incluída", "Este build só faz chamadas simuladas",
            AcColors.red, AcColors.redSoft, AcColors.redBorder, AcColors.redLight, AcColors.redText, false, false,
        )
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(s.bg).border(1.dp, s.bd, RoundedCornerShape(16.dp))
            .padding(start = 6.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PulseDot(s.fg, pulse = s.pulse)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(s.title, size = 14.sp, weight = FontWeight.SemiBold, color = s.titleC)
            Txt(s.sub, size = 12.sp, color = s.subC)
        }
        StrokeIcon(if (s.wifiOk) Icons.wifi else Icons.wifiOff, s.subC, 20.dp)
    }
}

@Composable
private fun DoorCard(ui: HomeUi) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt("Porta deste setor", size = 16.sp, weight = FontWeight.SemiBold)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(AcColors.surface)
                .border(1.dp, AcColors.border, RoundedCornerShape(20.dp)).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(AcColors.surfaceAlt), contentAlignment = Alignment.Center) {
                    StrokeIcon(Icons.door, AcColors.text, 28.dp, 1.6f)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Title(ui.doorName, size = 20.sp)
                    if (ui.doorLocation.isNotBlank()) Txt(ui.doorLocation, size = 12.sp, color = AcColors.textMuted)
                }
                // Sem sensor/retorno do equipamento: o app não afirma "Travada"/"Aberta".
                Pill("Sem retorno", AcColors.neutralSoft, AcColors.chipText, icon = Icons.lock)
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EquipmentRow(ui.readerLabel, ui.readerHost.ifBlank { "IP não informado" }, ui.equipment.reader)
                // A fechadura é acionada pelo relé do leitor: o alcance dela acompanha o do leitor.
                EquipmentRow(ui.lockLabel, ui.lockDetail, ui.equipment.reader)
            }
        }
    }
}

@Composable
private fun EquipmentRow(name: String, detail: String, h: Health) {
    val (label, bg, fg) = when (h) {
        Health.ONLINE -> Triple("Online", AcColors.greenSoft, AcColors.greenText)
        Health.UNSTABLE -> Triple("Instável", AcColors.amberSoft, AcColors.amber)
        Health.OFFLINE -> Triple("Offline", AcColors.redSoft, AcColors.redText)
        Health.UNKNOWN -> Triple("Verificando", AcColors.neutralSoft, AcColors.chipText)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(AcColors.bg).padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(name, size = 13.sp, weight = FontWeight.Medium)
            Mono(detail)
        }
        Pill(label, bg, fg, dot = true)
    }
}

@Composable
private fun SimulateButton(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRoundRect(
                    AcColors.greenBorderStrong, cornerRadius = CornerRadius(16.dp.toPx()),
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))),
                )
            }
            .tap(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StrokeIcon(Icons.phone, AcColors.greenText, 18.dp, 2f)
        Txt("  Simular chamada do vídeo porteiro", size = 14.sp, weight = FontWeight.SemiBold, color = AcColors.greenText)
    }
}

@Composable
private fun RecentCalls(ui: HomeUi, onSeeAll: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Txt("Últimas chamadas", size = 16.sp, weight = FontWeight.SemiBold)
            Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp)).tap(onClick = onSeeAll).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                Txt("Ver tudo", size = 13.sp, weight = FontWeight.SemiBold, color = AcColors.green)
            }
        }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(AcColors.surface).border(1.dp, AcColors.border, RoundedCornerShape(16.dp))) {
            if (ui.recent.isEmpty()) {
                Txt("Nenhuma chamada ainda.", Modifier.padding(16.dp), size = 13.sp, color = AcColors.textMuted)
            }
            val hhmm = SimpleDateFormat("HH:mm", Locale.forLanguageTag("pt-BR"))
            ui.recent.forEachIndexed { i, e ->
                val st = ResultStyle.of(e.result)
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(AcColors.border))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(st.bg), contentAlignment = Alignment.Center) {
                        StrokeIcon(st.icon, st.fg, 16.dp, 2.4f)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(e.doorName, size = 14.sp, weight = FontWeight.Medium)
                        Txt(ResultStyle.who(e), size = 12.sp, color = AcColors.textMuted, maxLines = 1)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Txt(st.label, size = 12.sp, weight = FontWeight.SemiBold, color = st.fg)
                        Mono(hhmm.format(Date(e.atMs)))
                    }
                }
            }
        }
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Bom dia"
    in 12..17 -> "Boa tarde"
    else -> "Boa noite"
}
