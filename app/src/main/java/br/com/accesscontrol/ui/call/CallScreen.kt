package br.com.accesscontrol.ui.call

import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.text.BasicText
import br.com.accesscontrol.call.ActiveCall
import br.com.accesscontrol.call.CallState
import br.com.accesscontrol.call.DoorPhase
import br.com.accesscontrol.call.Outcome
import br.com.accesscontrol.ui.components.AcIcon
import br.com.accesscontrol.ui.components.BlinkDot
import br.com.accesscontrol.ui.components.Icons
import br.com.accesscontrol.ui.components.NeutralButton
import br.com.accesscontrol.ui.components.RoundCallButton
import br.com.accesscontrol.ui.components.StrokeIcon
import br.com.accesscontrol.ui.components.tap
import br.com.accesscontrol.ui.theme.AcColors
import br.com.accesscontrol.ui.theme.AcFonts
import br.com.accesscontrol.ui.theme.Mono
import br.com.accesscontrol.ui.theme.Title
import br.com.accesscontrol.ui.theme.Txt
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CallLabels(val doorName: String, val extension: String, val readerLabel: String, val cameraLabel: String)

interface CallActions {
    fun toggleRing()
    fun toggleListen()
    fun toggleTalk()
    fun askOpen()
    fun cancelOpen()
    fun confirmOpen()
    fun decline()
    fun backHome()
    fun simulateAgain()
    fun surface(surface: Surface?)
    fun audioLevel(): Int
}

/** Tela 3 — Chamada recebida (sem botão "Atender": vídeo já ao abrir). */
@Composable
fun CallScreen(state: CallState, labels: CallLabels, actions: CallActions, debug: Boolean) {
    Box(Modifier.fillMaxSize().background(AcColors.bgCall)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, 120.dp.toPx() + 300.dp.toPx())
            drawCircle(Brush.radialGradient(listOf(AcColors.green.copy(alpha = 0.12f), Color.Transparent), c, 300.dp.toPx() * 0.6f), 300.dp.toPx(), c)
        }
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            when (state) {
                is CallState.Ringing -> {
                    Ringing(state.call, labels, actions)
                    if (state.call.confirmSheet) ConfirmSheet(labels.doorName, actions)
                }
                is CallState.Finished -> Result(state, labels, actions, debug)
                CallState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun Ringing(c: ActiveCall, labels: CallLabels, a: CallActions) {
    Column(Modifier.fillMaxSize().padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StrokeIcon(Icons.video, AcColors.textMuted, 15.dp, 2f)
                Txt("Chamada de vídeo porteiro", size = 13.sp, color = AcColors.textMuted)
            }
            SoundToggle(c.ringOn, a::toggleRing)
        }

        VideoPanel(c, labels, a)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Title(labels.doorName)
                Txt("${labels.readerLabel} → ramal ${labels.extension}", size = 13.sp, color = AcColors.textSoft, maxLines = 1)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlinkDot(AcColors.green)
                    Txt(if (c.connected) "Chamando" else "Conectando", size = 12.sp, color = AcColors.greenText)
                }
                Mono("expira em %02d s".format(c.secondsLeft))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ToggleButton(Icons.headphones, if (c.listening) "Ouvindo" else "Ouvir áudio", c.listening, false, a::toggleListen, Modifier.weight(1f))
            ToggleButton(Icons.mic, if (c.talking) "Microfone aberto" else "Falar", c.talking, true, a::toggleTalk, Modifier.weight(1f))
        }

        when (val d = c.door) {
            is DoorPhase.Failed -> DoorFailure(d.message, retry = c.connected, onRetry = a::confirmOpen)
            DoorPhase.Sending -> Txt("Enviando comando de abertura…", Modifier.fillMaxWidth(), size = 13.sp, color = AcColors.greenLight, align = TextAlign.Center)
            else -> Unit
        }

        Spacer(Modifier.weight(1f))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.Top) {
            RoundCallButton(Icons.close, "Recusar", AcColors.red, Color.White, AcColors.redLight, a::decline,
                enabled = c.door != DoorPhase.Sending)
            val shake = rememberInfiniteTransition(label = "shake")
            val angle by shake.animateFloat(0f, 0f, infiniteRepeatable(keyframes {
                durationMillis = 1400
                0f at 0; -14f at 140; 14f at 280; -14f at 420; 14f at 560; 0f at 700; 0f at 1400
            }), label = "angle")
            RoundCallButton(Icons.unlock, "Abrir porta", AcColors.green, AcColors.onGreen, AcColors.greenLight, a::askOpen,
                enabled = c.door != DoorPhase.Sending, iconModifier = Modifier.rotate(if (c.door == DoorPhase.Idle) angle else 0f))
        }
    }
}

@Composable
private fun SoundToggle(on: Boolean, onClick: () -> Unit) {
    val (bg, bd, fg) = if (on) Triple(AcColors.greenSoft, AcColors.greenBorder, AcColors.greenLight)
    else Triple(AcColors.amberSoft, AcColors.amberBorder, AcColors.amberLight)
    val label = if (on) "Som ativo" else "Ativar som"
    Row(
        Modifier.height(44.dp).clip(RoundedCornerShape(999.dp)).tap(onClick = onClick)
            .semantics { contentDescription = if (on) "Silenciar toque" else "Ativar som do toque" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.height(36.dp).clip(RoundedCornerShape(999.dp)).background(bg).border(1.dp, bd, RoundedCornerShape(999.dp)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            StrokeIcon(if (on) Icons.volume else Icons.volumeOff, fg, 15.dp, 2f)
            Txt(label, size = 12.sp, weight = FontWeight.SemiBold, color = fg)
        }
    }
}

@Composable
private fun VideoPanel(c: ActiveCall, labels: CallLabels, a: CallActions) {
    val shape = RoundedCornerShape(22.dp)
    var clock by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val f = SimpleDateFormat("HH:mm:ss", Locale.forLanguageTag("pt-BR"))
        while (true) { clock = f.format(Date()); delay(1000) }
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(300.dp).clip(shape).background(AcColors.video).border(1.dp, AcColors.border, shape)
            .semantics { contentDescription = "Imagem ao vivo da câmera da ${labels.doorName}" },
        contentAlignment = Alignment.Center,
    ) {
        // Vídeo: SurfaceView (menor latência, sem cópia de quadros), com a proporção do leitor.
        val aspect = c.videoAspect
        val w = if (aspect != null) minOf(maxWidth, maxHeight * aspect) else maxWidth
        val h = if (aspect != null) minOf(maxHeight, maxWidth / aspect) else maxHeight
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) = a.surface(holder.surface)
                        override fun surfaceChanged(holder: SurfaceHolder, f: Int, w: Int, h: Int) = a.surface(holder.surface)
                        override fun surfaceDestroyed(holder: SurfaceHolder) = a.surface(null)
                    })
                }
            },
            modifier = Modifier.width(w).height(h),
        )
        if (!c.videoVisible) VideoPlaceholder(c.connected)

        // Cantos arredondados sobre a SurfaceView (ela ignora o clip do Compose).
        Canvas(Modifier.fillMaxSize()) { roundCornerMask(22.dp.toPx(), AcColors.bgCall) }

        Row(
            Modifier.align(Alignment.TopStart).padding(12.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x33EF4444)).padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            BlinkDot(AcColors.red)
            Txt("AO VIVO", size = 11.sp, weight = FontWeight.Bold, color = AcColors.redLight, letterSpacing = 0.6.sp)
        }
        OverlayTag(clock, Modifier.align(Alignment.TopEnd).padding(12.dp))
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
        ) {
            OverlayTag(labels.cameraLabel)
            if (c.listening) LevelMeter(a::audioLevel)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.roundCornerMask(r: Float, color: Color) {
    val p = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(androidx.compose.ui.geometry.Rect(Offset.Zero, size))
        addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r, r))
    }
    drawPath(p, color)
}

@Composable
private fun VideoPlaceholder(connected: Boolean) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(Brush.radialGradient(listOf(Color(0xFF1B2028), Color(0xFF08090B)), Offset(size.width / 2, size.height * 0.35f), size.width * 0.7f))
            val k = size.height / 300f
            val cx = size.width / 2
            drawCircle(Color(0xFF2A3038), 40f * k, Offset(cx, size.height - 210f * k + 72f * k))
            drawOval(Color(0xFF232830), Offset(cx - 77f * k, size.height - 86f * k), Size(154f * k, 172f * k))
        }
        Txt(if (connected) "Aguardando vídeo…" else "Conectando vídeo…", Modifier.align(Alignment.Center).padding(bottom = 40.dp), size = 12.sp, color = AcColors.textMuted)
    }
}

@Composable
private fun OverlayTag(text: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(6.dp)).background(Color(0x73000000)).padding(horizontal = 7.dp, vertical = 3.dp)) {
        Mono(text, size = 11.sp, color = AcColors.chipText)
    }
}

/** Indicador de nível do áudio do porteiro (nível real recebido). */
@Composable
private fun LevelMeter(level: () -> Int) {
    var lv by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { lv = level(); delay(100) } }
    val t = rememberInfiniteTransition(label = "lv")
    val wobble by t.animateFloat(0.6f, 1f, infiniteRepeatable(androidx.compose.animation.core.tween(350), RepeatMode.Reverse), label = "w")
    Row(
        Modifier.height(24.dp).clip(RoundedCornerShape(6.dp)).background(Color(0x73000000)).padding(horizontal = 8.dp, vertical = 5.dp)
            .semantics { contentDescription = "Áudio do porteiro ativo" },
        verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        val base = (lv / 255f).coerceIn(0.15f, 1f)
        listOf(0.8f, 1f, 0.7f, 0.9f).forEachIndexed { i, f ->
            val h = (base * f * (if (i % 2 == 0) wobble else 1.6f - wobble)).coerceIn(0.2f, 1f)
            Box(Modifier.width(3.dp).fillMaxHeight(h).clip(RoundedCornerShape(2.dp)).background(AcColors.greenText))
        }
    }
}

@Composable
private fun ToggleButton(icon: AcIcon, label: String, on: Boolean, strong: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val (bg, bd, fg) = when {
        on && strong -> Triple(AcColors.text, AcColors.text, AcColors.bg)
        on -> Triple(AcColors.greenSoft, AcColors.greenBorderStrong, AcColors.greenLight)
        else -> Triple(AcColors.surface, AcColors.borderStrong, AcColors.chipText)
    }
    Row(
        modifier.height(52.dp).clip(RoundedCornerShape(16.dp)).background(bg).border(1.dp, bd, RoundedCornerShape(16.dp))
            .tap(role = Role.Switch, onClick = onClick).semantics { stateDescription = if (on) "ligado" else "desligado" },
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        StrokeIcon(icon, fg, 18.dp, 2f)
        Spacer(Modifier.width(8.dp))
        Txt(label, size = 14.sp, weight = FontWeight.SemiBold, color = fg)
    }
}

@Composable
private fun DoorFailure(message: String, retry: Boolean, onRetry: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AcColors.redSoft).border(1.dp, AcColors.redBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StrokeIcon(Icons.alert, AcColors.redText, 18.dp)
        Txt(message, Modifier.weight(1f), size = 13.sp, color = AcColors.redLight, lineHeight = 18.sp)
        if (retry) {
            Box(Modifier.height(44.dp).clip(RoundedCornerShape(10.dp)).tap(onClick = onRetry).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                Txt("Tentar novamente", size = 13.sp, weight = FontWeight.SemiBold, color = AcColors.redText)
            }
        }
    }
}

@Composable
private fun ConfirmSheet(doorName: String, a: CallActions) {
    Box(Modifier.fillMaxSize().background(AcColors.scrim).tap(role = Role.Button, onClick = a::cancelOpen), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).background(AcColors.surface)
                .border(1.dp, AcColors.borderStrong, RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
                .tap(role = Role.Button) {}   // não fecha ao tocar dentro
                .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 30.dp)
                .semantics { contentDescription = "Confirmar abertura" },
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(Modifier.align(Alignment.CenterHorizontally).width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(AcColors.handle))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(AcColors.greenSoft), contentAlignment = Alignment.Center) {
                    StrokeIcon(Icons.shieldCheck, AcColors.greenText, 26.dp)
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Txt("Confirmar abertura?", size = 18.sp, weight = FontWeight.Bold)
                    BasicText(
                        buildAnnotatedString {
                            append("A ")
                            withStyle(SpanStyle(color = AcColors.text, fontWeight = FontWeight.Bold)) { append(doorName) }
                            append(" será liberada.")
                        },
                        style = TextStyle(fontSize = 13.sp, color = AcColors.textSoft, fontFamily = AcFonts.inter),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NeutralButton("Cancelar", a::cancelOpen, Modifier.weight(1f))
                Box(
                    Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(16.dp)).background(AcColors.green).tap(onClick = a::confirmOpen),
                    contentAlignment = Alignment.Center,
                ) { Txt("Confirmar", size = 15.sp, weight = FontWeight.ExtraBold, color = AcColors.onGreen) }
            }
        }
    }
}

@Composable
private fun Result(s: CallState.Finished, labels: CallLabels, a: CallActions, debug: Boolean) {
    data class R(val icon: AcIcon, val title: String, val text: String, val bg: Color, val fg: Color)
    val door = labels.doorName
    val r = when (s.outcome) {
        Outcome.DOOR_OPEN_CONFIRMED -> R(Icons.check, "Porta liberada", "O vídeo porteiro confirmou a abertura da $door.", AcColors.greenSoft, AcColors.greenText)
        Outcome.DOOR_COMMAND_SENT -> R(Icons.check, "Comando enviado",
            "O comando de abertura foi enviado ao vídeo porteiro da $door. Não há confirmação automática de que a porta abriu.",
            AcColors.greenSoft, AcColors.greenText)
        Outcome.DECLINED -> R(Icons.close, "Acesso recusado", "A chamada foi encerrada sem enviar comando de abertura.", AcColors.redSoft, AcColors.redText)
        Outcome.MISSED -> R(Icons.timer, "Chamada não atendida", "A solicitação da $door expirou. Nenhum comando de abertura foi enviado.", AcColors.neutralSoft, AcColors.chipText)
        Outcome.REMOTE_ENDED -> R(Icons.timer, "Chamada não atendida", "O vídeo porteiro encerrou a chamada antes de uma decisão.", AcColors.neutralSoft, AcColors.chipText)
        Outcome.BUSY -> R(Icons.timer, "Chamada não atendida", "O celular estava em outra ligação.", AcColors.neutralSoft, AcColors.chipText)
    }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Box(Modifier.size(104.dp).clip(CircleShape).background(r.bg).border(2.dp, r.fg, CircleShape), contentAlignment = Alignment.Center) {
            StrokeIcon(r.icon, r.fg, 46.dp, 2.2f)
        }
        Title(r.title, color = r.fg)
        Txt(r.text, size = 14.sp, color = AcColors.textSoft, lineHeight = 21.sp, align = TextAlign.Center)
        Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NeutralButton("Voltar ao início", a::backHome, Modifier.fillMaxWidth(), height = 54.dp)
            if (debug) {
                Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(12.dp)).tap(onClick = a::simulateAgain), contentAlignment = Alignment.Center) {
                    Txt("Simular nova chamada", size = 14.sp, weight = FontWeight.SemiBold, color = AcColors.greenText)
                }
            }
        }
    }
}
