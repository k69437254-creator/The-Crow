package com.thecrow.app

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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1.77 (آرام's mid-execution additions): the status word (يفكّر /
 * ينفّذ / يفحص …) shows with NO three dots and with luxurious
 * crow-consistent visual effects — a travelling crimson shimmer
 * through the letters, a blood glow and a gentle breathing scale —
 * in the header and the typing bubble, for every state. The
 * header sparkles icon becomes a professional capabilities /
 * system-status emblem: a live gauge dial with needle, status
 * bars and a crow-eye core inside a pulsing blood medallion.
 */

/** Status word with the three dots deleted, whatever the state. */
fun crow177StatusWordArabic(text: String): String {
    var t = crow173StatusOnly(text).trim()
    while (t.endsWith("…") || t.endsWith("...") || t.endsWith("..") ||
        t.endsWith(".")) {
        t = t.removeSuffix("…").removeSuffix("...")
            .removeSuffix("..").removeSuffix(".").trim()
    }
    return t.ifBlank { "يكتب" }
}

/** Status word in English (1.84 addition, آرام). */
fun crow177StatusWord(text: String): String =
    crow184EnglishStatus(text)

/** Shimmer travel offset for a phase (pure, testable). */
fun crow177ShimmerOffset(phase: Float, widthPx: Float): Float =
    (phase.coerceIn(0f, 1f) * 2.4f - 0.7f) * widthPx

/** The status word itself, dressed in crow luxury effects. */
@Composable
fun Crow177StatusWord(text: String, fontSizeSp: Int = 12) {
    val word = crow177StatusWord(text)
    // 1.84: previous effect back — travelling shimmer + breathing.
    val transition = rememberInfiniteTransition(label = "crow184")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW184_SHIMMER_MS, easing = LinearEasing),
            RepeatMode.Restart), label = "shimmer")
    val breathePhase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW184_BREATHE_MS, easing = LinearEasing),
            RepeatMode.Restart), label = "breathe")
    val breathe = crow184BreatheScale(breathePhase)
    val travel = crow177ShimmerOffset(phase, 220f)
    val dotsPhase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW184_DOTS_MS, easing = LinearEasing),
            RepeatMode.Restart), label = "dots")
    Text(word + crow184Dots(dotsPhase), maxLines = 1,
        modifier = Modifier.graphicsLayer(
            scaleX = breathe, scaleY = breathe),
        style = TextStyle(
            brush = Brush.linearGradient(
                colors = listOf(Color(0xFF8F0A24), Blood,
                    Color(0xFFFFD9E0), Color(0xFFFF5C74), Blood,
                    Color(0xFF8F0A24)),
                start = Offset(travel - 160f, 0f),
                end = Offset(travel + 160f, 40f)),
            fontSize = fontSizeSp.sp, fontWeight = FontWeight.Bold,
            shadow = Shadow(Blood.copy(alpha = 0.75f),
                Offset(0f, 0f), blurRadius = 14f)))
}

/**
 * Professional capabilities / system-status emblem replacing the
 * plain sparkles: gauge dial + needle + status bars + crow-eye
 * core in a blood-glass medallion with a pulsing ring.
 */
@Composable
fun Crow177CapsButton(onClick: () -> Unit) {
    // 1.79: static emblem — fixed ring, needle at rest.
    val ring = CROW179_STATIC_PHASE
    val needle = 0.1f
    Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size((42 + ring * 12).dp).clip(CircleShape)
            .border(1.5.dp, Blood.copy(alpha = (1f - ring) * 0.7f),
                CircleShape))
        Box(Modifier.size(42.dp)
            .shadow(10.dp, CircleShape,
                ambientColor = Blood.copy(alpha = 0.6f),
                spotColor = Blood.copy(alpha = 0.6f))
            .clip(CircleShape)
            .background(crow174MedallionBrush())
            .border(1.5.dp, Blood.copy(alpha = 0.85f), CircleShape)
            .clickable { onClick() },
            contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(30.dp)) {
                val w = size.width; val h = size.height
                val cx = w * 0.5f; val cy = h * 0.56f
                val rad = w * 0.36f
                // gauge arc with ticks
                drawArc(
                    Brush.sweepGradient(listOf(
                        Color(0xFF2ECC71), Color(0xFFFFC94D),
                        Color(0xFFE01B3C), Color(0xFF2ECC71)),
                        center = Offset(cx, cy)),
                    startAngle = 150f, sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(cx - rad, cy - rad),
                    size = androidx.compose.ui.geometry.Size(
                        rad * 2f, rad * 2f),
                    style = Stroke(w * 0.085f, cap = StrokeCap.Round))
                for (i in 0..6) {
                    val a = (150f + i * 40f) * PI.toFloat() / 180f
                    drawLine(Color(0xFFFFD9E0).copy(alpha = 0.85f),
                        Offset(cx + cos(a) * rad * 0.78f,
                            cy + sin(a) * rad * 0.78f),
                        Offset(cx + cos(a) * rad * 0.92f,
                            cy + sin(a) * rad * 0.92f),
                        strokeWidth = w * 0.035f, cap = StrokeCap.Round)
                }
                // needle sweeping like a live system gauge
                val na = (270f + needle * 105f) * PI.toFloat() / 180f
                drawLine(Color.White, Offset(cx, cy),
                    Offset(cx + cos(na) * rad * 0.82f,
                        cy + sin(na) * rad * 0.82f),
                    strokeWidth = w * 0.055f, cap = StrokeCap.Round)
                // crow-eye core
                drawCircle(Brush.radialGradient(listOf(
                    Color(0xFFFF5C74), Blood, Color(0xFF5E0A1C)),
                    center = Offset(cx - rad * 0.1f, cy - rad * 0.1f),
                    radius = rad * 0.42f),
                    radius = rad * 0.30f, center = Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.9f),
                    radius = rad * 0.09f,
                    center = Offset(cx - rad * 0.10f, cy - rad * 0.12f))
                // three status bars under the dial
                val bars = listOf(0.16f, 0.26f, 0.36f)
                bars.forEachIndexed { i, bh ->
                    val bx = w * (0.30f + i * 0.17f)
                    drawRoundRect(
                        if (i == 2) Color(0xFF2ECC71)
                        else Color(0xFFE8A0B0),
                        topLeft = Offset(bx, h * 0.96f - h * bh * 0.55f),
                        size = androidx.compose.ui.geometry.Size(
                            w * 0.10f, h * bh * 0.55f),
                        cornerRadius =
                            androidx.compose.ui.geometry.CornerRadius(
                                w * 0.03f))
                }
            }
        }
    }
}
