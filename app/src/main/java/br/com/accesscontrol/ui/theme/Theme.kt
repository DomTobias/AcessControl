package br.com.accesscontrol.ui.theme

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import br.com.accesscontrol.R

/** Tokens de design/design-tokens.json + tons auxiliares usados no protótipo. Somente tema escuro. */
object AcColors {
    val bg = Color(0xFF0E1014)
    val bgCall = Color(0xFF0A0C0F)
    val surface = Color(0xFF161A20)
    val surfaceAlt = Color(0xFF1F242C)
    val border = Color(0xFF232830)
    val borderStrong = Color(0xFF2A3038)
    val text = Color(0xFFE8EAED)
    val textMuted = Color(0xFF9AA1AC)
    val textSoft = Color(0xFFB6BCC6)
    val green = Color(0xFF22C55E)
    val onGreen = Color(0xFF06140B)
    val greenSoft = Color(0xFF13261A)
    val greenText = Color(0xFF4ADE80)
    val red = Color(0xFFEF4444)
    val redSoft = Color(0xFF2A1416)
    val redText = Color(0xFFF87171)
    val amber = Color(0xFFFBBF24)
    val amberSoft = Color(0xFF2E2410)

    // Tons auxiliares do protótipo
    val chip = Color(0xFF1C2129)
    val chipText = Color(0xFFC9CED6)
    val neutralSoft = Color(0xFF22262D)
    val icon = Color(0xFF7C8491)
    val greenBorder = Color(0xFF1F4A2E)
    val greenBorderStrong = Color(0xFF2F6B45)
    val greenPale = Color(0xFFBBF7D0)
    val greenPaler = Color(0xFFDCFCE7)
    val greenLight = Color(0xFF86EFAC)
    val redLight = Color(0xFFFCA5A5)
    val redBorder = Color(0xFF5A2226)
    val amberBorder = Color(0xFF5A4415)
    val amberLight = Color(0xFFFDE68A)
    val navBg = Color(0xFF111318)
    val navBorder = Color(0xFF22272F)
    val handle = Color(0xFF3A414B)
    val video = Color(0xFF050607)
    val scrim = Color(0xB8050608)
}

object AcFonts {
    val inter = FontFamily(
        Font(R.font.inter_400, FontWeight.Normal),
        Font(R.font.inter_500, FontWeight.Medium),
        Font(R.font.inter_600, FontWeight.SemiBold),
        Font(R.font.inter_700, FontWeight.Bold),
        Font(R.font.inter_800, FontWeight.ExtraBold),
    )
    val grotesk = FontFamily(Font(R.font.space_grotesk_700, FontWeight.Bold))
    val mono = FontFamily(
        Font(R.font.jetbrains_mono_500, FontWeight.Medium),
        Font(R.font.jetbrains_mono_700, FontWeight.Bold),
    )
}

/** Texto simples no padrão do app (Compose foundation, sem Material). */
@Composable
fun Txt(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 14.sp,
    weight: FontWeight = FontWeight.Normal,
    color: Color = AcColors.text,
    family: FontFamily = AcFonts.inter,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    align: TextAlign = TextAlign.Start,
    maxLines: Int = Int.MAX_VALUE,
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(
            fontSize = size, fontWeight = weight, color = color, fontFamily = family,
            letterSpacing = letterSpacing, lineHeight = lineHeight, textAlign = align,
        ),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

/** Título em Space Grotesk (telas). */
@Composable
fun Title(text: String, modifier: Modifier = Modifier, size: TextUnit = 26.sp, color: Color = AcColors.text) =
    Txt(text, modifier, size = size, weight = FontWeight.Bold, color = color, family = AcFonts.grotesk, letterSpacing = (-0.015).em)

/** Horários, IPs, ramal em JetBrains Mono. */
@Composable
fun Mono(text: String, modifier: Modifier = Modifier, size: TextUnit = 12.sp, color: Color = AcColors.textMuted, weight: FontWeight = FontWeight.Medium) =
    Txt(text, modifier, size = size, weight = weight, color = color, family = AcFonts.mono)
