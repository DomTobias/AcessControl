package br.com.accesscontrol.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.accesscontrol.ui.theme.AcColors
import br.com.accesscontrol.ui.theme.Txt

fun Modifier.tap(enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit): Modifier =
    this.clickable(enabled = enabled, role = role, onClick = onClick)

/** Botão principal verde (Entrar, Confirmar). Altura 56 dp. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailing: AcIcon? = null,
    weight: FontWeight = FontWeight.Bold,
) {
    Row(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) AcColors.green else AcColors.greenSoft)
            .tap(enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Txt(text, size = 16.sp, weight = weight, color = if (enabled) AcColors.onGreen else AcColors.greenLight, letterSpacing = 0.3.sp)
        if (trailing != null) {
            Spacer(Modifier.width(10.dp))
            StrokeIcon(trailing, if (enabled) AcColors.onGreen else AcColors.greenLight, 18.dp, 2.2f)
        }
    }
}

/** Botão neutro (Cancelar, Voltar ao início). */
@Composable
fun NeutralButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, height: Dp = 56.dp) {
    Box(
        modifier
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(AcColors.surfaceAlt)
            .border(1.dp, AcColors.borderStrong, RoundedCornerShape(16.dp))
            .tap(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Txt(text, size = 15.sp, weight = FontWeight.SemiBold) }
}

/** Ponto de status com pulso (registro ativo). */
@Composable
fun PulseDot(color: Color, size: Dp = 10.dp, pulse: Boolean = true) {
    val t = rememberInfiniteTransition(label = "pulse")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2000, easing = LinearEasing)), label = "p")
    Box(Modifier.size(size + 20.dp), contentAlignment = Alignment.Center) {
        if (pulse) {
            Canvas(Modifier.size(size + 20.dp)) {
                val k = (p / 0.7f).coerceAtMost(1f)
                drawCircle(color.copy(alpha = 0.55f * (1f - k)), radius = size.toPx() / 2 + 10.dp.toPx() * k)
            }
        }
        Box(Modifier.size(size).clip(CircleShape).background(color))
    }
}

/** Ponto piscando (AO VIVO, Chamando). */
@Composable
fun BlinkDot(color: Color, size: Dp = 6.dp) {
    val t = rememberInfiniteTransition(label = "blink")
    val a by t.animateFloat(1f, 0.3f, infiniteRepeatable(tween(500), RepeatMode.Reverse), label = "a")
    Box(Modifier.size(size).alpha(a).clip(CircleShape).background(color))
}

/** Selo arredondado (Online/Instável/Offline, resultado). */
@Composable
fun Pill(text: String, bg: Color, fg: Color, dot: Boolean = false, icon: AcIcon? = null, size: Int = 12) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(bg).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (dot) Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        if (icon != null) StrokeIcon(icon, fg, 13.dp, 2.2f)
        Txt(text, size = size.sp, weight = FontWeight.SemiBold, color = fg)
    }
}

/** Botão redondo de 80 dp da tela de chamada. */
@Composable
fun RoundCallButton(
    icon: AcIcon,
    label: String,
    bg: Color,
    iconColor: Color,
    labelColor: Color,
    onClick: () -> Unit,
    enabled: Boolean = true,
    iconModifier: Modifier = Modifier,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .size(80.dp)
                .shadow(18.dp, CircleShape, ambientColor = bg, spotColor = bg)
                .clip(CircleShape)
                .background(if (enabled) bg else bg.copy(alpha = 0.45f))
                .tap(enabled, onClick = onClick)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { StrokeIcon(icon, iconColor, 34.dp, 2.2f, iconModifier) }
        Txt(label, size = 14.sp, weight = FontWeight.SemiBold, color = labelColor)
    }
}

enum class NavTab { HOME, HISTORY }

/** Navegação inferior: Início · Histórico · Sair. */
@Composable
fun BottomNav(selected: NavTab, onHome: () -> Unit, onHistory: () -> Unit, onLogout: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(AcColors.navBg)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(AcColors.navBorder))
        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 14.dp)) {
            NavItem(Icons.home, "Início", selected == NavTab.HOME, onHome, Modifier.weight(1f))
            NavItem(Icons.history, "Histórico", selected == NavTab.HISTORY, onHistory, Modifier.weight(1f))
            NavItem(Icons.logout, "Sair", false, onLogout, Modifier.weight(1f))
        }
    }
}

@Composable
private fun NavItem(icon: AcIcon, label: String, active: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val c = if (active) AcColors.green else AcColors.textMuted
    Column(
        modifier.heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).tap(onClick = onClick).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        StrokeIcon(icon, c, 22.dp)
        Txt(label, size = 12.sp, weight = if (active) FontWeight.SemiBold else FontWeight.Medium, color = c)
    }
}

/** Aviso de permissão/configuração do sistema (mesmo estilo, cor âmbar). */
@Composable
fun NoticeRow(text: String, action: String?, onClick: (() -> Unit)?, color: Color = AcColors.amber, bg: Color = AcColors.amberSoft, border: Color = AcColors.amberBorder) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.tap(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StrokeIcon(Icons.alert, color, 18.dp)
        Txt(text, Modifier.weight(1f), size = 13.sp, color = AcColors.amberLight, lineHeight = 18.sp)
        if (action != null) Txt(action, size = 13.sp, weight = FontWeight.SemiBold, color = color)
    }
}
