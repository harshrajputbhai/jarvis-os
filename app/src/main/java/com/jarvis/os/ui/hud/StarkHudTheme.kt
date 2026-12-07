package com.jarvis.os.ui.hud

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val StarkBg = Color(0xFF02070D)
val StarkPanel = Color(0xCC061320)
val StarkCyan = Color(0xFF00F0FF)
val StarkGold = Color(0xFFFFB800)
val StarkCrimson = Color(0xFFFF2A55)
val StarkText = Color(0xFFE6FAFF)
val StarkMuted = Color(0xFF6B9EB3)

val StarkTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 2.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.5.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.4.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.2.sp)
)

@Composable
fun StarkLiveWallpaper(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "hud_bg")
    val scanY by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart),
        label = "scan"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0xFF072236), StarkBg),
                center = Offset(size.width * 0.5f, size.height * 0.22f),
                radius = size.maxDimension * 0.85f
            )
        )
        val step = 36.dp.toPx()
        var x = 0f
        while (x < size.width) {
            drawLine(StarkCyan.copy(alpha = 0.06f), Offset(x, 0f), Offset(x, size.height), 1f)
            x += step
        }
        var y = 0f
        while (y < size.height) {
            drawLine(StarkCyan.copy(alpha = 0.06f), Offset(0f, y), Offset(size.width, y), 1f)
            y += step
        }
        val sy = size.height * scanY
        drawLine(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, StarkCyan.copy(alpha = pulse), Color.Transparent)),
            start = Offset(0f, sy),
            end = Offset(size.width, sy),
            strokeWidth = 3f
        )
    }
}

@Composable
fun AnimatedArcReactor(modifier: Modifier = Modifier.size(64.dp), active: Boolean = true) {
    val inf = rememberInfiniteTransition(label = "reactor")
    val cw by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "cw")
    val ccw by inf.animateFloat(360f, 0f, infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "ccw")
    val glow by inf.animateFloat(0.45f, 1f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "glow")

    Canvas(modifier) {
        val r = size.minDimension / 2f
        drawCircle(StarkCyan.copy(alpha = if (active) 0.18f * glow else 0.05f), r)
        drawArc(StarkCyan, cw, 75f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawArc(StarkCyan, cw + 120f, 75f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        drawArc(StarkCyan, cw + 240f, 75f, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
        val inner = r * 0.72f
        val tl = Offset(center.x - inner, center.y - inner)
        val sz = androidx.compose.ui.geometry.Size(inner * 2f, inner * 2f)
        drawArc(StarkGold, ccw, 110f, false, topLeft = tl, size = sz, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        drawArc(StarkGold, ccw + 180f, 110f, false, topLeft = tl, size = sz, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(StarkCyan.copy(alpha = glow), r * 0.34f)
        drawCircle(Color.White, r * 0.16f)
    }
}
