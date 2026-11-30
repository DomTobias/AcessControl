package br.com.accesscontrol.ui.login

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import br.com.accesscontrol.ui.components.AcIcon
import br.com.accesscontrol.ui.components.Icons
import br.com.accesscontrol.ui.components.NoticeRow
import br.com.accesscontrol.ui.components.PrimaryButton
import br.com.accesscontrol.ui.components.StrokeIcon
import br.com.accesscontrol.ui.components.tap
import br.com.accesscontrol.ui.theme.AcColors
import br.com.accesscontrol.ui.theme.AcFonts
import br.com.accesscontrol.ui.theme.Title
import br.com.accesscontrol.ui.theme.Txt

data class LoginUi(
    val provisioned: Boolean,
    val extension: String,
    val sectorShort: String,
    val error: String? = null,
    val importProblem: String? = null,
)

/** Tela 1 — Login por ramal. */
@Composable
fun LoginScreen(ui: LoginUi, versionLabel: String, onLogin: (String, CharArray) -> Unit) {
    var ramal by rememberSaveable(ui.extension) { mutableStateOf(ui.extension) }
    var senha by rememberSaveable { mutableStateOf("") }
    var show by rememberSaveable { mutableStateOf(false) }
    val submit = {
        if (ui.provisioned && ramal.isNotBlank() && senha.isNotEmpty()) {
            onLogin(ramal, senha.toCharArray())
            senha = ""
        }
    }

    Box(Modifier.fillMaxSize().background(AcColors.bg)) {
        // Brilho radial verde no topo (protótipo)
        Canvas(Modifier.fillMaxWidth().height(360.dp)) {
            drawCircle(
                Brush.radialGradient(
                    listOf(AcColors.green.copy(alpha = 0.10f), Color.Transparent),
                    center = Offset(size.width / 2, 100.dp.toPx()), radius = 260.dp.toPx() * 0.65f,
                ),
                radius = 260.dp.toPx(), center = Offset(size.width / 2, 100.dp.toPx()),
            )
        }
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()
                .verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, bottom = 24.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(top = 72.dp, bottom = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(22.dp)).background(AcColors.surface)
                        .border(1.dp, AcColors.borderStrong, RoundedCornerShape(22.dp)),
                    contentAlignment = Alignment.Center,
                ) { StrokeIcon(Icons.shieldLock, AcColors.green, 38.dp, 1.6f) }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Title("Access Control", size = 30.sp)
                    Txt("Acesse com o ramal do seu setor", color = AcColors.textMuted)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Field("Ramal", Icons.phone, ramal, { v -> ramal = v.filter(Char::isDigit).take(8) }, "Ex.: 101",
                    mono = true, keyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next))
                Field("Senha", Icons.lock, senha, { senha = it }, "Ex.: Rh",
                    visual = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboard = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    onDone = submit,
                    trailing = {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).tap { show = !show }
                                .semantics { contentDescription = "Mostrar ou ocultar senha" },
                            contentAlignment = Alignment.Center,
                        ) { StrokeIcon(if (show) Icons.eyeOff else Icons.eye, AcColors.textMuted, 18.dp) }
                    })

                when {
                    ui.provisioned -> SectorNotice(ui.sectorShort, ui.extension)
                    ui.importProblem != null -> NoticeRow("Arquivo de configuração inválido: ${ui.importProblem}", null, null)
                    else -> NoticeRow("Celular ainda não configurado. Peça ao administrador para enviar o arquivo de configuração.", null, null)
                }
                if (ui.error != null) {
                    NoticeRow(ui.error, null, null, color = AcColors.redText, bg = AcColors.redSoft, border = AcColors.redBorder)
                }

                PrimaryButton("Entrar", submit, Modifier.fillMaxWidth(),
                    enabled = ui.provisioned && ramal.isNotBlank() && senha.isNotEmpty(), trailing = Icons.arrowRight)
            }
            Spacer(Modifier.height(28.dp))
            Txt(versionLabel, Modifier.fillMaxWidth(), size = 12.sp, color = AcColors.icon, align = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun SectorNotice(sector: String, ext: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AcColors.greenSoft)
            .border(1.dp, AcColors.greenBorder, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StrokeIcon(Icons.smartphone, AcColors.greenText, 20.dp)
        BasicText(
            buildAnnotatedString {
                append("Este celular será vinculado ao setor ")
                withStyle(SpanStyle(color = AcColors.greenPaler, fontWeight = FontWeight.Bold)) { append(sector) }
                append(" · ramal ")
                withStyle(SpanStyle(color = AcColors.greenPaler, fontWeight = FontWeight.Bold, fontFamily = AcFonts.mono)) { append(ext) }
            },
            style = TextStyle(fontSize = 13.sp, color = AcColors.greenPale, fontFamily = AcFonts.inter, lineHeight = 18.sp),
        )
    }
}

@Composable
private fun Field(
    label: String,
    icon: AcIcon,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    mono: Boolean = false,
    visual: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    onDone: () -> Unit = {},
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt(label, size = 13.sp, weight = FontWeight.Medium, color = AcColors.textSoft)
        BasicTextField(
            value = value,
            onValueChange = onChange,
            singleLine = true,
            visualTransformation = visual,
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            cursorBrush = SolidColor(AcColors.green),
            textStyle = TextStyle(
                color = AcColors.text,
                fontSize = if (mono) 17.sp else 15.sp,
                fontFamily = if (mono) AcFonts.mono else AcFonts.inter,
                fontWeight = if (mono) FontWeight.Medium else FontWeight.Normal,
                letterSpacing = if (mono) 1.sp else 0.sp,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(14.dp)).background(AcColors.surface)
                        .border(1.dp, AcColors.borderStrong, RoundedCornerShape(14.dp)).padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StrokeIcon(icon, AcColors.icon, 18.dp)
                    Box(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
                        if (value.isEmpty()) Txt(placeholder, size = 15.sp, color = Color(0xFF6B7280))
                        inner()
                    }
                    trailing?.invoke()
                }
            },
        )
    }
}
