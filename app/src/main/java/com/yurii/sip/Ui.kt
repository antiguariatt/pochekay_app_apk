package com.yurii.sip
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import kotlin.math.sin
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

@Composable fun WaterCircle(progress: Float, title: String, subtitle: String, modifier: Modifier = Modifier) {
    val level by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1200), label = "level")
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(0f, 6.2832f,
        infiniteRepeatable(tween(3000, easing = LinearEasing)), label = "phase")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val circle = Path().apply { addOval(Rect(Offset.Zero, size)) }
            drawCircle(Color(0xFF283655))
            if (level > 0f) clipPath(circle) {
                val top = size.height * (1 - level)
                val amp = if (level < 1f) 7.dp.toPx() else 0f
                val wave = Path().apply {
                    moveTo(0f, size.height)
                    for (i in 0..60) lineTo(size.width * i / 60, top + amp * sin(phase + i / 60f * 6.2832f))
                    lineTo(size.width, size.height); close()
                }
                drawPath(wave, Brush.verticalGradient(listOf(Color(0xFF7FA6E0), Color(0xFF4D648D)), startY = top, endY = size.height))
            }
            drawCircle(Color(0xFF4D648D), style = Stroke(2.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, style = MaterialTheme.typography.displayMedium)
            Text(subtitle, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable fun DrinkButton(glyph: Int, label: String, description: String, enabled: Boolean = true, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(72.dp).clip(CircleShape).alpha(if (enabled) 1f else 0.4f)
            .background(Brush.linearGradient(listOf(Color(0xFF6F8FC4), Color(0xFF3A4D73))))
            .clickable(enabled = enabled, onClickLabel = description, onClick = onClick)
            .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
            Glyph(glyph, Color.White, Modifier.size(34.dp))
        }
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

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
            5, 6 -> {
                val cup = Path().apply { moveTo(4 * u, 10 * u); lineTo(17 * u, 10 * u); cubicTo(17 * u, 22 * u, 4 * u, 22 * u, 4 * u, 10 * u); close() }
                drawPath(cup, color, style = line)
                drawArc(color, -90f, 180f, false, o(14f, 11f), Size(7 * u, 6 * u), style = line)
                if (kind == 5) listOf(8f, 13f).forEach { drawLine(color, o(it, 3f), o(it, 7f), 2f * u, StrokeCap.Round) }
                else { drawLine(color, o(10f, 10f), o(14f, 4f), 1.5f * u); drawRect(color, o(13f, 2f), Size(5 * u, 4 * u)) }
            }
            else -> {
                val glass = Path().apply { moveTo(5 * u, 3 * u); lineTo(19 * u, 3 * u); lineTo(17 * u, 21 * u); lineTo(7 * u, 21 * u); close() }
                drawPath(glass, color, style = line)
                if (kind == 4) drawPath(Path().apply { moveTo(6 * u, 9 * u); lineTo(18 * u, 9 * u); lineTo(17 * u, 21 * u); lineTo(7 * u, 21 * u); close() }, color)
            }
        }
    }
}
