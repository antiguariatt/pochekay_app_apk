package com.yurii.sip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

val AppShapes = Shapes(extraSmall = RoundedCornerShape(16.dp), medium = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(32.dp))
val AppType = Typography().let { it.copy(
    displayMedium = it.displayMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-1).sp),
    headlineMedium = it.headlineMedium.copy(fontWeight = FontWeight.Bold),
    titleMedium = it.titleMedium.copy(fontWeight = FontWeight.SemiBold)) }

@Composable fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Surface(modifier.fillMaxWidth(), MaterialTheme.shapes.medium, MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(8.dp), content = content)
    }

/** kind: 0 drop, 1 bars, 2 sliders, 3 glass outline, 4 glass filled */
@Composable fun Glyph(kind: Int, color: Color = LocalContentColor.current, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val line = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        when (kind) {
            0 -> drawPath(Path().apply {
                moveTo(12 * u, 3 * u); cubicTo(12 * u, 3 * u, 19 * u, 11 * u, 19 * u, 15 * u)
                cubicTo(19 * u, 23 * u, 5 * u, 23 * u, 5 * u, 15 * u); cubicTo(5 * u, 11 * u, 12 * u, 3 * u, 12 * u, 3 * u); close()
            }, color, style = line)
            1 -> listOf(6f to 13f, 12f to 5f, 18f to 9f).forEach { (x, y) -> drawLine(color, o(x, 20f), o(x, y), 3f * u, StrokeCap.Round) }
            2 -> listOf(6f to 15f, 12f to 8f, 18f to 13f).forEach { (y, x) ->
                drawLine(color, o(3f, y), o(21f, y), 2f * u, StrokeCap.Round); drawCircle(color, 3f * u, o(x, y)) }
            else -> {
                val glass = Path().apply { moveTo(5 * u, 3 * u); lineTo(19 * u, 3 * u); lineTo(17 * u, 21 * u); lineTo(7 * u, 21 * u); close() }
                drawPath(glass, color, style = line)
                if (kind == 4) drawPath(Path().apply { moveTo(6 * u, 9 * u); lineTo(18 * u, 9 * u); lineTo(17 * u, 21 * u); lineTo(7 * u, 21 * u); close() }, color)
            }
        }
    }
}
