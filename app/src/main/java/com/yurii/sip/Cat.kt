package com.yurii.sip
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*

enum class Mood { IDLE, HAPPY, SLEEPY, ALERT }

@Composable fun BlackCat(mood: Mood, modifier: Modifier = Modifier) {
    val loop = rememberInfiniteTransition(label = "cat")
    val breath by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(if (mood == Mood.SLEEPY) 2800 else 1700), RepeatMode.Reverse), label = "b")
    val blink by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "k")
    val stretch by animateFloatAsState(if (mood == Mood.HAPPY) 1.1f else 1f, spring(dampingRatio = 0.3f), label = "s")
    val fur = Color(0xFF0B0B10); val rim = Color(0xFF4D648D); val eye = Color(0xFFD0E1F9)
    val label = stringResource(R.string.cat)
    Canvas(modifier.semantics { contentDescription = label }) {
        val u = size.minDimension / 100f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        fun s(w: Float, h: Float) = Size(w * u, h * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color = eye) = drawLine(c, o(x1, y1), o(x2, y2), 2f * u, StrokeCap.Round)
        val asleep = mood == Mood.SLEEPY
        val drop = if (asleep) 18f else 0f
        scale(1f, stretch * (1f + breath * 0.025f), o(50f, 95f)) {
            // tail
            drawArc(rim, if (asleep) 0f else -70f, if (asleep) 180f else 150f, false,
                o(if (asleep) 30f else 58f, 62f), s(if (asleep) 56f else 34f, 32f), style = Stroke(9f * u, cap = StrokeCap.Round))
            drawOval(fur, o(if (asleep) 14f else 27f, 50f + drop), s(if (asleep) 72f else 46f, 46f - drop))
            val ear = if (mood == Mood.ALERT) 0f else 7f
            for (x in listOf(27f, 73f)) drawPath(Path().apply {
                moveTo(x * u, (ear + drop) * u); lineTo((x - 9) * u, (35 + drop) * u)
                lineTo((x + 9) * u, (30 + drop) * u); close()
            }, fur)
            drawCircle(rim, 27f * u, o(50f, 41f + drop), style = Stroke(1.5f * u))
            drawCircle(fur, 26.5f * u, o(50f, 41f + drop))
            val y = 39f + drop
            for (x in listOf(39f, 61f)) when {
                asleep -> line(x - 5, y, x + 5, y)
                mood == Mood.HAPPY -> { line(x - 5, y + 2, x, y - 2); line(x, y - 2, x + 5, y + 2) }
                else -> {
                    val h = if (blink > 0.95f) 1f else if (mood == Mood.ALERT) 12f else 9f
                    drawOval(eye, o(x - 5, y - h / 2), s(10f, h))
                    if (h > 1f) drawOval(fur, o(x - 1.5f, y - h / 2), s(3f, h))
                }
            }
            drawCircle(rim, 2f * u, o(50f, 49f + drop))
            for (side in listOf(-1f, 1f)) for (dy in listOf(-2f, 4f))
                line(50 + side * 9, 50 + drop, 50 + side * 33, 50 + drop + dy, rim)
        }
    }
}
