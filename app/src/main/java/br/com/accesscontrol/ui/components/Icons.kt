package br.com.accesscontrol.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Ícones de traço fino, minimalistas (sem emojis), com os mesmos desenhos SVG do protótipo
 * (viewBox 24×24). Retângulos/círculos convertidos para path.
 */
class AcIcon(val paths: List<String>, val dots: List<Triple<Float, Float, Float>> = emptyList())

object Icons {
    private fun rect(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r} ${y}h${w - 2 * r}a$r $r 0 0 1 $r ${r}v${h - 2 * r}a$r $r 0 0 1 -$r ${r}h-${w - 2 * r}a$r $r 0 0 1 -$r -${r}v-${h - 2 * r}a$r $r 0 0 1 $r -${r}z"
    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 -${2 * r} 0"

    private const val SHIELD = "M12 3l7 3v5c0 4.5-3 8.2-7 10-4-1.8-7-5.5-7-10V6l7-3z"
    private const val HANDSET = "M22 16.9v3a2 2 0 01-2.2 2 19.8 19.8 0 01-8.6-3.1 19.5 19.5 0 01-6-6A19.8 19.8 0 012.1 4.2 2 2 0 014.1 2h3a2 2 0 012 1.7c.1.9.4 1.8.7 2.7a2 2 0 01-.5 2.1L8 9.8a16 16 0 006 6l1.3-1.3a2 2 0 012.1-.4c.9.3 1.8.6 2.7.7a2 2 0 011.7 2z"
    private const val SPEAKER = "M11 5L6 9H2v6h4l5 4V5z"

    val shieldLock = AcIcon(listOf(SHIELD, rect(9f, 10.5f, 6f, 5f, 1f), "M10.2 10.5V9a1.8 1.8 0 013.6 0v1.5"))
    val shieldCheck = AcIcon(listOf(SHIELD, "M9 12l2 2 4-4"))
    val phone = AcIcon(listOf(HANDSET))
    val lock = AcIcon(listOf(rect(5f, 11f, 14f, 10f, 2f), "M8 11V8a4 4 0 018 0v3"))
    val unlock = AcIcon(listOf(rect(5f, 11f, 14f, 10f, 2f), "M8 11V8a4 4 0 017.8-1.2"))
    val eye = AcIcon(listOf("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", circle(12f, 12f, 3f)))
    val eyeOff = AcIcon(listOf("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12z", circle(12f, 12f, 3f), "M4 4l16 16"))
    val smartphone = AcIcon(listOf(rect(6f, 2f, 12f, 20f, 2.5f), "M11 18h2"))
    val arrowRight = AcIcon(listOf("M5 12h14M13 6l6 6-6 6"))
    val wifi = AcIcon(listOf("M2 9a15 15 0 0120 0", "M5 12.5a10 10 0 0114 0", "M8.5 16a5 5 0 017 0"), listOf(Triple(12f, 19.5f, 0.8f)))
    val wifiOff = AcIcon(listOf("M2 9a15 15 0 0120 0", "M5 12.5a10 10 0 0114 0", "M8.5 16a5 5 0 017 0", "M3 3l18 18"))
    val door = AcIcon(listOf("M3 21h18", "M6 21V4a1 1 0 011-1h10a1 1 0 011 1v17"), listOf(Triple(14.5f, 12.5f, 0.9f)))
    val home = AcIcon(listOf("M3 10.5L12 3l9 7.5V20a1 1 0 01-1 1h-5v-6H9v6H4a1 1 0 01-1-1z"))
    val history = AcIcon(listOf("M3 12a9 9 0 109-9 9.5 9.5 0 00-6.6 2.7L3 8", "M3 3v5h5", "M12 7v5l3.5 2"))
    val logout = AcIcon(listOf("M9 21H5a2 2 0 01-2-2V5a2 2 0 012-2h4", "M16 17l5-5-5-5M21 12H9"))
    val calendar = AcIcon(listOf(rect(3f, 5f, 18f, 16f, 2f), "M3 10h18M8 3v4M16 3v4"))
    val user = AcIcon(listOf(circle(12f, 8f, 4f), "M4 21c0-4 3.6-7 8-7s8 3 8 7"))
    val clock = AcIcon(listOf(circle(12f, 12f, 9f), "M12 7v5l3 2"))
    val video = AcIcon(listOf("M23 7l-7 5 7 5V7z", rect(1f, 5f, 15f, 14f, 2f)))
    val volume = AcIcon(listOf(SPEAKER, "M15.5 8.5a5 5 0 010 7M19 5a10 10 0 010 14"))
    val volumeOff = AcIcon(listOf(SPEAKER, "M23 9l-6 6M17 9l6 6"))
    val headphones = AcIcon(listOf("M3 14v-2a9 9 0 0118 0v2", "M21 15a2 2 0 01-2 2h-1v-6h1a2 2 0 012 2zM3 15a2 2 0 002 2h1v-6H5a2 2 0 00-2 2z"))
    val mic = AcIcon(listOf(rect(9f, 2f, 6f, 12f, 3f), "M5 10a7 7 0 0014 0M12 17v4"))
    val close = AcIcon(listOf("M6 6l12 12M18 6L6 18"))
    val check = AcIcon(listOf("M5 12.5l4.5 4.5L19 7.5"))
    val timer = AcIcon(listOf(circle(12f, 13f, 8f), "M12 9v4l2.5 1.5M9.5 2.5h5"))
    val alert = AcIcon(listOf("M10.3 3.9L1.8 18a2 2 0 001.7 3h17a2 2 0 001.7-3L13.7 3.9a2 2 0 00-3.4 0z", "M12 9v4", "M12 17h.01"))
}

/**
 * SVG permite flags de arco coladas ("a2 2 0 01-2.2 2" = flags 0,1 e x=-2.2).
 * O PathParser do Compose lê "01" como um número só; aqui as flags são separadas.
 */
internal fun expandArcFlags(d: String): String {
    val out = StringBuilder()
    var i = 0
    val num = Regex("^[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?")
    fun skipSep() { while (i < d.length && (d[i] == ' ' || d[i] == ',')) i++ }
    fun readNum(): String? {
        skipSep()
        val m = num.find(d.substring(i)) ?: return null
        i += m.value.length
        return m.value
    }
    fun readFlag(): String? {
        skipSep()
        if (i < d.length && (d[i] == '0' || d[i] == '1')) return d[i++].toString()
        return null
    }
    while (i < d.length) {
        val c = d[i]
        if (c == 'a' || c == 'A') {
            out.append(c); i++
            while (true) {
                val save = i
                val rx = readNum(); val ry = readNum(); val rot = readNum()
                val f1 = readFlag(); val f2 = readFlag()
                val x = readNum(); val y = readNum()
                if (rx == null || ry == null || rot == null || f1 == null || f2 == null || x == null || y == null) { i = save; break }
                out.append("$rx $ry $rot $f1 $f2 $x $y ")
            }
        } else {
            out.append(c); i++
        }
    }
    return out.toString()
}

@Composable
fun StrokeIcon(
    icon: AcIcon,
    color: Color,
    size: Dp = 20.dp,
    strokeWidth: Float = 1.8f,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    val paths = remember(icon) { icon.paths.map { PathParser().parsePathString(expandArcFlags(it)).toPath() } }
    val m = if (contentDescription != null) modifier.semantics { this.contentDescription = contentDescription } else modifier
    Canvas(m.size(size)) {
        val k = this.size.minDimension / 24f
        scale(k, k, pivot = Offset.Zero) {
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            paths.forEach { p: Path -> drawPath(p, color, style = stroke) }
            icon.dots.forEach { (x, y, r) -> drawCircle(color, radius = r, center = Offset(x, y)) }
        }
    }
}
