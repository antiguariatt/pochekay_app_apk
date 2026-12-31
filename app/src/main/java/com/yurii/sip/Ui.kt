package com.yurii.sip
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*

val AppShapes = Shapes(extraSmall = RoundedCornerShape(18.dp), medium = RoundedCornerShape(26.dp), extraLarge = RoundedCornerShape(32.dp))

@OptIn(ExperimentalTextApi::class)
private val Manrope = FontFamily(listOf(400, 500, 600, 700).map {
    Font(R.font.manrope, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })

val AppType = Typography().run {
    fun TextStyle.m() = copy(fontFamily = Manrope)
    copy(displayMedium = displayMedium.m(), headlineMedium = headlineMedium.m(), headlineSmall = headlineSmall.m(),
        titleLarge = titleLarge.m(), titleMedium = titleMedium.m(), bodyLarge = bodyLarge.m(), bodyMedium = bodyMedium.m(),
        bodySmall = bodySmall.m(), labelLarge = labelLarge.m(), labelMedium = labelMedium.m(), labelSmall = labelSmall.m())
}

val Gloss = Brush.linearGradient(listOf(Color(0x30FFFFFF), Color(0x0DFFFFFF)))

fun Modifier.appBackground() = drawBehind {
    drawRect(Color(0xFF0E0F14))
    drawRect(Brush.radialGradient(0f to Color(0xFF7090CC), 0.2f to Color(0xFF4D648D), 0.45f to Color(0xFF283655),
        0.7f to Color(0xFF1E1F26), 1f to Color.Transparent, center = Offset.Zero, radius = size.height * 0.9f))
}

@Composable fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Gloss)
        .border(1.dp, Color(0x22FFFFFF), MaterialTheme.shapes.medium).padding(18.dp), Arrangement.spacedBy(8.dp), content = content)

/** Round glass button; selected = white, as the active state across the app. */
@Composable fun Orb(label: String, selected: Boolean, size: Dp = 52.dp, ring: Boolean = false, enabled: Boolean = true,
                    onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(size).alpha(if (enabled) 1f else 0.4f).clip(CircleShape)
        .background(if (selected) SolidColor(Color.White) else Gloss)
        .border(if (ring) 2.dp else 1.dp, if (ring) Violet else Color(0x22FFFFFF), CircleShape)
        .clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = label }, Alignment.Center) {
        CompositionLocalProvider(LocalContentColor provides if (selected) Midnight else Color.White, content = content)
    }
}

@Composable fun PillNav(tab: Int, select: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 10.dp), Alignment.Center) {
        Row(Modifier.clip(CircleShape).background(Gloss).padding(6.dp), Arrangement.spacedBy(10.dp)) {
            listOf(R.string.today, R.string.stats, R.string.settings).forEachIndexed { i, name ->
                Orb(stringResource(name), tab == i, 56.dp, onClick = { select(i) }) { Glyph(i) }
            }
        }
    }
}

/** 3-litre jar with a kitchen tap. A change of [pour] opens the tap. */
@Composable fun Jar(progress: Float, pour: Int, stream: Color, modifier: Modifier) {
    val level by animateFloatAsState(progress.coerceIn(0f, 1f), tween(1600), label = "level")
    val t = remember { Animatable(1f) }
    LaunchedEffect(pour) { if (pour > 0) { t.snapTo(0f); t.animateTo(1f, tween(1800, easing = LinearEasing)) } }
    Canvas(modifier) {
        val k = minOf(size.width / 220f, size.height / 320f)
        translate((size.width - 220 * k) / 2, (size.height - 320 * k) / 2) { scale(k, k, Offset.Zero) {
            val body = Path().apply {
                moveTo(80f, 72f); lineTo(80f, 84f); cubicTo(80f, 102f, 35f, 100f, 35f, 135f); lineTo(35f, 288f)
                quadraticTo(35f, 312f, 62f, 312f); lineTo(158f, 312f); quadraticTo(185f, 312f, 185f, 288f)
                lineTo(185f, 135f); cubicTo(185f, 100f, 140f, 102f, 140f, 84f); lineTo(140f, 72f); close()
            }
            drawOval(Color(0x66000000), Offset(30f, 302f), Size(160f, 18f))
            drawPath(body, Color(0x1AD0E1F9))
            val top = 310f - 205f * level
            clipPath(body) {
                if (level > 0f) {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF8DB2EE), Color(0xFF4D648D), Color(0xFF283655)), top, 312f),
                        Offset(30f, top), Size(160f, 320f - top))
                    drawOval(Color(0x99D0E1F9), Offset(35f, top - 6f), Size(150f, 12f))
                }
                drawRect(Brush.horizontalGradient(0f to Color(0x77000000), 0.2f to Color.Transparent,
                    0.75f to Color.Transparent, 1f to Color(0x88000000), startX = 35f, endX = 185f), Offset(35f, 60f), Size(150f, 260f))
            }
            drawPath(body, Color(0x99D0E1F9), style = Stroke(2f))
            drawLine(Color(0x88FFFFFF), Offset(49f, 140f), Offset(49f, 272f), 7f, StrokeCap.Round)
            drawLine(Color(0x44FFFFFF), Offset(171f, 150f), Offset(171f, 230f), 3f, StrokeCap.Round)
            for (y in listOf(62f, 72f)) drawRoundRect(Color(0xCCD0E1F9), Offset(75f, y), Size(70f, 6f), CornerRadius(3f), style = Stroke(2f))
            // water stream and drops
            val p = t.value
            if (p in 0.1f..0.8f) {
                drawLine(stream, Offset(110f, 46f), Offset(110f, top), 7f, StrokeCap.Round)
                for (i in 0..2) {
                    val f = (p * 4 + i / 3f) % 1f
                    drawCircle(stream, 3.5f, Offset(110f - 22f * f - 4f, top - 24f * f * (1 - f) * 2))
                    drawCircle(stream, 3f, Offset(114f + 22f * f, top - 20f * f * (1 - f) * 2))
                }
            }
            // chrome tap
            val chrome = Brush.verticalGradient(listOf(Color.White, Color(0xFF8D9BB5), Color(0xFF3D4761)), 6f, 40f)
            drawRoundRect(chrome, Offset(100f, 12f), Size(130f, 18f), CornerRadius(9f))
            drawRoundRect(chrome, Offset(101f, 14f), Size(18f, 32f), CornerRadius(6f))
            drawRoundRect(chrome, Offset(145f, 2f), Size(10f, 14f), CornerRadius(3f))
            rotate(if (p < 1f) 360f * p else 0f, Offset(150f, 6f)) {
                drawLine(Color(0xFF8DB2EE), Offset(132f, 6f), Offset(168f, 6f), 8f, StrokeCap.Round)
                drawCircle(Color.White, 4f, Offset(150f, 6f))
            }
        } }
    }
}

/** 0 drop, 1 bars, 2 sliders, 5 coffee, 6 tea */
@Composable fun Glyph(kind: Int, color: Color = LocalContentColor.current, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val u = size.minDimension / 24f
        val line = Stroke(1.8f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)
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
                drawPath(Path().apply { moveTo(4 * u, 10 * u); lineTo(17 * u, 10 * u); cubicTo(17 * u, 22 * u, 4 * u, 22 * u, 4 * u, 10 * u); close() }, color, style = line)
                drawArc(color, -90f, 180f, false, o(14f, 11f), Size(7 * u, 6 * u), style = line)
                if (kind == 5) listOf(8f, 13f).forEach { drawLine(color, o(it, 3f), o(it, 7f), 2f * u, StrokeCap.Round) }
                else { drawLine(color, o(10f, 10f), o(14f, 4f), 1.5f * u); drawRect(color, o(13f, 2f), Size(5 * u, 4 * u)) }
            }
        }
    }
}
