package com.thecrow.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1.75 (آرام's batch): settings cards more luxurious and their emoji
 * become real drawn artwork (gradient/shadow/highlight illustrations
 * rendered on Canvas — picture-like, not flat emoji glyphs);
 * «اسمك» and «عقل الغراب» get an extra hero treatment; the
 * capabilities / system-status list becomes a lavish animated
 * showcase (staggered entrances, pulsing live dots, glowing
 * medallions, travelling sheen). Appearance only: no section,
 * field, value or function is removed or changed.
 */

/** Which real artwork replaces a settings emoji. */
fun crow175ArtKind(emoji: String): String = when {
    emoji.contains("👤") -> "person"
    emoji.contains("🧠") -> "brain"
    emoji.contains("👁") -> "eye"
    emoji.contains("🐙") -> "github"
    emoji.contains("🛡") -> "shield"
    emoji.contains("📱") -> "phone"
    emoji.contains("✉") -> "mail"
    emoji.contains("🔗") -> "link"
    emoji.contains("📁") -> "folder"
    emoji.contains("🔑") -> "key"
    emoji.contains("🎨") -> "palette"
    emoji.contains("🐛") -> "bug"
    emoji.contains("🩸") -> "blood"
    else -> "blood"
}

/** The two hero sections آرام asked to make extra luxurious. */
fun crow175HeroSection(title: String): Boolean =
    title == "اسمك" || title == "عقل الغراب"

/** Staggered entrance delay for capability rows/tiles. */
fun crow175EntranceDelayMs(index: Int): Long =
    (index.coerceIn(0, 24) * 55).toLong()

/** Travelling-sheen strength: brighter while a card is open. */
fun crow175SheenAlpha(expanded: Boolean): Float =
    if (expanded) 0.95f else 0.55f

/* ---------------- real artwork instead of emoji ---------------- */

private fun DrawScope.p(x: Float, y: Float) =
    Offset(size.width * x, size.height * y)

private fun DrawScope.r(v: Float) = size.minDimension * v

private fun DrawScope.ball(x: Float, y: Float, rad: Float,
                           core: Color, edge: Color) {
    drawCircle(Brush.radialGradient(
        listOf(core, edge), center = p(x - rad * 0.35f, y - rad * 0.35f),
        radius = r(rad * 1.6f)), radius = r(rad), center = p(x, y))
}

private fun DrawScope.gloss(x: Float, y: Float, rad: Float,
                            alpha: Float = 0.75f) {
    drawOval(Color.White.copy(alpha = alpha),
        topLeft = p(x - rad, y - rad * 0.62f),
        size = Size(r(rad * 2f), r(rad * 1.24f)))
}

/** Picture-like artwork for one settings section (replaces emoji). */
@Composable
fun Crow175ArtImage(emoji: String, sizeDp: Int = 40) {
    val kind = crow175ArtKind(emoji)
    Canvas(Modifier.size(sizeDp.dp)) {
        // 1.80: picture scene behind the artwork — blood halo,
        // rim light and a reflective floor, so it reads as a
        // real picture 100%, never a flat emoji glyph.
        drawCircle(Brush.radialGradient(
            listOf(Color(0xFFFF5C74).copy(alpha = 0.34f),
                Blood.copy(alpha = 0.16f), Color.Transparent),
            center = p(0.50f, 0.44f), radius = r(0.52f)),
            radius = r(0.52f), center = p(0.50f, 0.44f))
        drawArc(Color.White.copy(alpha = 0.20f), 200f, 110f, false,
            topLeft = p(0.06f, 0.06f), size = Size(r(0.88f), r(0.88f)),
            style = Stroke(r(0.022f), cap = StrokeCap.Round))
        drawOval(Brush.radialGradient(
            listOf(Blood.copy(alpha = 0.30f), Color.Transparent),
            center = p(0.50f, 0.90f), radius = r(0.42f)),
            topLeft = p(0.12f, 0.82f), size = Size(r(0.76f), r(0.16f)))
        // soft ground shadow so the artwork sits like a real object
        drawOval(Color.Black.copy(alpha = 0.45f),
            topLeft = p(0.16f, 0.84f), size = Size(r(0.68f), r(0.11f)))
        when (kind) {
            "person" -> {
                // shoulders / suit
                drawPath(Path().apply {
                    moveTo(p(0.14f, 0.96f).x, p(0.14f, 0.96f).y)
                    cubicTo(p(0.16f, 0.70f).x, p(0.16f, 0.70f).y,
                        p(0.34f, 0.62f).x, p(0.34f, 0.62f).y,
                        p(0.50f, 0.62f).x, p(0.50f, 0.62f).y)
                    cubicTo(p(0.66f, 0.62f).x, p(0.66f, 0.62f).y,
                        p(0.84f, 0.70f).x, p(0.84f, 0.70f).y,
                        p(0.86f, 0.96f).x, p(0.86f, 0.96f).y)
                    close()
                }, Brush.linearGradient(listOf(
                    Color(0xFF7A0E26), Color(0xFF2A0E18)),
                    start = p(0.2f, 0.6f), end = p(0.8f, 1f)))
                // shirt V + tie
                drawPath(Path().apply {
                    moveTo(p(0.42f, 0.63f).x, p(0.42f, 0.63f).y)
                    lineTo(p(0.58f, 0.63f).x, p(0.58f, 0.63f).y)
                    lineTo(p(0.50f, 0.82f).x, p(0.50f, 0.82f).y); close()
                }, Color(0xFFF2EDE2))
                drawPath(Path().apply {
                    moveTo(p(0.50f, 0.66f).x, p(0.50f, 0.66f).y)
                    lineTo(p(0.545f, 0.74f).x, p(0.545f, 0.74f).y)
                    lineTo(p(0.50f, 0.92f).x, p(0.50f, 0.92f).y)
                    lineTo(p(0.455f, 0.74f).x, p(0.455f, 0.74f).y); close()
                }, Color(0xFFC40F31))
                // neck + head + hair
                drawRoundRect(Color(0xFFE0AC82),
                    topLeft = p(0.44f, 0.52f), size = Size(r(0.12f), r(0.14f)),
                    cornerRadius = CornerRadius(r(0.04f)))
                ball(0.50f, 0.36f, 0.21f, Color(0xFFF6C99B),
                    Color(0xFFD99A68))
                drawArc(Color(0xFF241611), startAngle = 180f,
                    sweepAngle = 180f, useCenter = true,
                    topLeft = p(0.285f, 0.13f),
                    size = Size(r(0.43f), r(0.40f)))
                drawCircle(Color(0xFF241611), r(0.035f), p(0.425f, 0.38f))
                drawCircle(Color(0xFF241611), r(0.035f), p(0.575f, 0.38f))
                drawArc(Color(0xFF9A5B3C), 20f, 140f, false,
                    topLeft = p(0.42f, 0.40f), size = Size(r(0.16f), r(0.12f)),
                    style = Stroke(r(0.022f), cap = StrokeCap.Round))
                gloss(0.42f, 0.24f, 0.05f, 0.35f)
            }
            "brain" -> {
                val core = Color(0xFFF2A7B8); val edge = Color(0xFFC85A78)
                ball(0.36f, 0.40f, 0.20f, core, edge)
                ball(0.62f, 0.36f, 0.22f, core, edge)
                ball(0.50f, 0.56f, 0.24f, core, edge)
                ball(0.30f, 0.60f, 0.16f, core, edge)
                ball(0.70f, 0.58f, 0.17f, core, edge)
                drawRoundRect(Color(0xFFD97E96), topLeft = p(0.45f, 0.74f),
                    size = Size(r(0.10f), r(0.18f)),
                    cornerRadius = CornerRadius(r(0.04f)))
                val groove = Color(0xFF9E3A56)
                listOf(0.34f to 0.34f, 0.60f to 0.30f, 0.46f to 0.52f,
                    0.66f to 0.56f, 0.32f to 0.60f).forEach { (x, y) ->
                    drawArc(groove, 200f, 220f, false,
                        topLeft = p(x - 0.07f, y - 0.055f),
                        size = Size(r(0.14f), r(0.11f)),
                        style = Stroke(r(0.026f), cap = StrokeCap.Round))
                }
                gloss(0.42f, 0.28f, 0.07f, 0.55f)
            }
            "eye" -> {
                drawPath(Path().apply {
                    moveTo(p(0.06f, 0.52f).x, p(0.06f, 0.52f).y)
                    cubicTo(p(0.28f, 0.18f).x, p(0.28f, 0.18f).y,
                        p(0.72f, 0.18f).x, p(0.72f, 0.18f).y,
                        p(0.94f, 0.52f).x, p(0.94f, 0.52f).y)
                    cubicTo(p(0.72f, 0.84f).x, p(0.72f, 0.84f).y,
                        p(0.28f, 0.84f).x, p(0.28f, 0.84f).y,
                        p(0.06f, 0.52f).x, p(0.06f, 0.52f).y); close()
                }, Brush.linearGradient(listOf(
                    Color.White, Color(0xFFF3D9DE)),
                    start = p(0.1f, 0.2f), end = p(0.9f, 0.85f)))
                ball(0.50f, 0.52f, 0.20f, Color(0xFFB06A2E),
                    Color(0xFF4A2408))
                drawCircle(Color(0xFF12060D), r(0.095f), p(0.50f, 0.52f))
                gloss(0.44f, 0.44f, 0.045f, 0.95f)
                gloss(0.58f, 0.62f, 0.025f, 0.6f)
                for (i in 0..4) {
                    val a = (200 + i * 35) * PI / 180.0
                    drawLine(Color(0xFF241611),
                        p(0.50f + 0.40f * cos(a).toFloat(),
                            0.52f + 0.30f * sin(a).toFloat()),
                        p(0.50f + 0.47f * cos(a).toFloat(),
                            0.52f + 0.37f * sin(a).toFloat()),
                        strokeWidth = r(0.028f), cap = StrokeCap.Round)
                }
            }
            // 1.81: original GitHub mark, not octopus art
            "github" -> crow181GithubMark()
            "shield" -> {
                fun shieldPath(s: Float) = Path().apply {
                    moveTo(p(0.50f, 0.06f + (1 - s) * 0.2f).x,
                        p(0.50f, 0.06f + (1 - s) * 0.2f).y)
                    cubicTo(p(0.50f + 0.34f * s, 0.16f).x,
                        p(0.50f + 0.34f * s, 0.16f).y,
                        p(0.50f + 0.36f * s, 0.30f).x,
                        p(0.50f + 0.36f * s, 0.30f).y,
                        p(0.50f + 0.34f * s, 0.52f).x,
                        p(0.50f + 0.34f * s, 0.52f).y)
                    cubicTo(p(0.50f + 0.30f * s, 0.78f).x,
                        p(0.50f + 0.30f * s, 0.78f).y,
                        p(0.50f + 0.14f * s, 0.90f).x,
                        p(0.50f + 0.14f * s, 0.90f).y,
                        p(0.50f, 0.97f).x, p(0.50f, 0.97f).y)
                    cubicTo(p(0.50f - 0.14f * s, 0.90f).x,
                        p(0.50f - 0.14f * s, 0.90f).y,
                        p(0.50f - 0.30f * s, 0.78f).x,
                        p(0.50f - 0.30f * s, 0.78f).y,
                        p(0.50f - 0.34f * s, 0.52f).x,
                        p(0.50f - 0.34f * s, 0.52f).y)
                    cubicTo(p(0.50f - 0.36f * s, 0.30f).x,
                        p(0.50f - 0.36f * s, 0.30f).y,
                        p(0.50f - 0.34f * s, 0.16f).x,
                        p(0.50f - 0.34f * s, 0.16f).y,
                        p(0.50f, 0.06f + (1 - s) * 0.2f).x,
                        p(0.50f, 0.06f + (1 - s) * 0.2f).y); close()
                }
                drawPath(shieldPath(1f), Brush.linearGradient(listOf(
                    Color(0xFFE8EEF6), Color(0xFF8FA6BE),
                    Color(0xFF4E6378)),
                    start = p(0.15f, 0.05f), end = p(0.85f, 0.95f)))
                drawPath(shieldPath(0.78f), Brush.linearGradient(listOf(
                    Color(0xFFC40F31), Color(0xFF5E0A1C)),
                    start = p(0.25f, 0.1f), end = p(0.75f, 0.9f)))
                drawPath(Path().apply {
                    moveTo(p(0.37f, 0.50f).x, p(0.37f, 0.50f).y)
                    lineTo(p(0.47f, 0.62f).x, p(0.47f, 0.62f).y)
                    lineTo(p(0.65f, 0.36f).x, p(0.65f, 0.36f).y)
                }, Color.White, style = Stroke(r(0.07f),
                    cap = StrokeCap.Round))
                gloss(0.36f, 0.22f, 0.07f, 0.5f)
            }
            "phone" -> {
                drawRoundRect(Brush.linearGradient(listOf(
                    Color(0xFF3A3A46), Color(0xFF101018)),
                    start = p(0.25f, 0f), end = p(0.75f, 1f)),
                    topLeft = p(0.27f, 0.04f), size = Size(r(0.46f), r(0.92f)),
                    cornerRadius = CornerRadius(r(0.09f)))
                drawRoundRect(Brush.linearGradient(listOf(
                    Color(0xFF7A0E26), Color(0xFF1A1A26),
                    Color(0xFF0D3A4A)),
                    start = p(0.3f, 0.08f), end = p(0.7f, 0.9f)),
                    topLeft = p(0.315f, 0.10f),
                    size = Size(r(0.37f), r(0.76f)),
                    cornerRadius = CornerRadius(r(0.05f)))
                drawRoundRect(Color.Black, topLeft = p(0.43f, 0.115f),
                    size = Size(r(0.14f), r(0.035f)),
                    cornerRadius = CornerRadius(r(0.02f)))
                val cols = listOf(Color(0xFF2ECC71), Color(0xFFFFC94D),
                    Color(0xFF4DA3FF), Color(0xFFFF6B81),
                    Color(0xFFB07DFF), Color(0xFFFF8A3D))
                cols.forEachIndexed { i, c ->
                    val x = 0.385f + (i % 3) * 0.115f
                    val y = 0.24f + (i / 3) * 0.17f
                    drawRoundRect(c, topLeft = p(x - 0.042f, y - 0.042f),
                        size = Size(r(0.084f), r(0.084f)),
                        cornerRadius = CornerRadius(r(0.025f)))
                }
                drawRoundRect(Color.White.copy(alpha = 0.85f),
                    topLeft = p(0.44f, 0.90f), size = Size(r(0.12f), r(0.02f)),
                    cornerRadius = CornerRadius(r(0.01f)))
                gloss(0.40f, 0.20f, 0.05f, 0.28f)
            }
            "mail" -> {
                drawRoundRect(Brush.linearGradient(listOf(
                    Color.White, Color(0xFFD9E4F2)),
                    start = p(0.05f, 0.2f), end = p(0.95f, 0.85f)),
                    topLeft = p(0.06f, 0.22f), size = Size(r(0.88f), r(0.58f)),
                    cornerRadius = CornerRadius(r(0.06f)))
                drawPath(Path().apply {
                    moveTo(p(0.06f, 0.26f).x, p(0.06f, 0.26f).y)
                    lineTo(p(0.50f, 0.58f).x, p(0.50f, 0.58f).y)
                    lineTo(p(0.94f, 0.26f).x, p(0.94f, 0.26f).y)
                }, Color(0xFF8FA6BE), style = Stroke(r(0.035f),
                    cap = StrokeCap.Round))
                drawLine(Color(0xFFB9C9DC), p(0.08f, 0.78f), p(0.42f, 0.52f),
                    strokeWidth = r(0.03f), cap = StrokeCap.Round)
                drawLine(Color(0xFFB9C9DC), p(0.92f, 0.78f), p(0.58f, 0.52f),
                    strokeWidth = r(0.03f), cap = StrokeCap.Round)
                ball(0.50f, 0.56f, 0.105f, Color(0xFFE0344F),
                    Color(0xFF7A0E26))
                gloss(0.465f, 0.52f, 0.03f, 0.8f)
            }
            "link" -> {
                fun ring(cx: Float, cy: Float, rot: Float, c1: Color,
                         c2: Color) {
                    val w = 0.52f; val h = 0.30f
                    val pts = (0..28).map { i ->
                        val a = i / 28f * 2f * PI.toFloat()
                        val lx = cos(a) * w / 2f; val ly = sin(a) * h / 2f
                        p(cx + lx * cos(rot) - ly * sin(rot),
                            cy + lx * sin(rot) + ly * cos(rot))
                    }
                    drawPath(Path().apply {
                        moveTo(pts[0].x, pts[0].y)
                        pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
                    }, Brush.linearGradient(listOf(c1, c2),
                        start = p(cx - 0.25f, cy - 0.2f),
                        end = p(cx + 0.25f, cy + 0.2f)),
                        style = Stroke(r(0.105f), cap = StrokeCap.Round))
                }
                ring(0.38f, 0.62f, -0.7f, Color(0xFFDDE6F2),
                    Color(0xFF7E93AC))
                ring(0.62f, 0.38f, -0.7f, Color(0xFFFFD9E0),
                    Color(0xFFC40F31))
                gloss(0.55f, 0.26f, 0.04f, 0.7f)
            }
            "folder" -> {
                drawPath(Path().apply {
                    moveTo(p(0.08f, 0.84f).x, p(0.08f, 0.84f).y)
                    lineTo(p(0.08f, 0.30f).x, p(0.08f, 0.30f).y)
                    quadraticBezierTo(p(0.08f, 0.22f).x, p(0.08f, 0.22f).y,
                        p(0.16f, 0.22f).x, p(0.16f, 0.22f).y)
                    lineTo(p(0.40f, 0.22f).x, p(0.40f, 0.22f).y)
                    lineTo(p(0.50f, 0.34f).x, p(0.50f, 0.34f).y)
                    lineTo(p(0.84f, 0.34f).x, p(0.84f, 0.34f).y)
                    quadraticBezierTo(p(0.92f, 0.34f).x, p(0.92f, 0.34f).y,
                        p(0.92f, 0.42f).x, p(0.92f, 0.42f).y)
                    lineTo(p(0.92f, 0.84f).x, p(0.92f, 0.84f).y); close()
                }, Color(0xFFD98E1E))
                drawRoundRect(Color.White, topLeft = p(0.18f, 0.30f),
                    size = Size(r(0.62f), r(0.42f)),
                    cornerRadius = CornerRadius(r(0.03f)))
                drawPath(Path().apply {
                    moveTo(p(0.08f, 0.86f).x, p(0.08f, 0.86f).y)
                    lineTo(p(0.14f, 0.44f).x, p(0.14f, 0.44f).y)
                    quadraticBezierTo(p(0.15f, 0.38f).x, p(0.15f, 0.38f).y,
                        p(0.22f, 0.38f).x, p(0.22f, 0.38f).y)
                    lineTo(p(0.86f, 0.38f).x, p(0.86f, 0.38f).y)
                    quadraticBezierTo(p(0.93f, 0.38f).x, p(0.93f, 0.38f).y,
                        p(0.92f, 0.45f).x, p(0.92f, 0.45f).y)
                    lineTo(p(0.86f, 0.86f).x, p(0.86f, 0.86f).y); close()
                }, Brush.linearGradient(listOf(
                    Color(0xFFFFC94D), Color(0xFFF0A41E)),
                    start = p(0.1f, 0.38f), end = p(0.9f, 0.88f)))
                gloss(0.34f, 0.52f, 0.09f, 0.35f)
            }
            "key" -> {
                val gold = Brush.linearGradient(listOf(
                    Color(0xFFFFE08A), Color(0xFFF0B41E),
                    Color(0xFFB97A08)),
                    start = p(0.1f, 0.1f), end = p(0.9f, 0.9f))
                drawCircle(gold, r(0.21f), p(0.32f, 0.32f),
                    style = Stroke(r(0.105f)))
                drawLine(gold, p(0.46f, 0.46f), p(0.86f, 0.86f),
                    strokeWidth = r(0.105f), cap = StrokeCap.Round)
                drawLine(gold, p(0.70f, 0.70f), p(0.70f, 0.88f),
                    strokeWidth = r(0.09f), cap = StrokeCap.Round)
                drawLine(gold, p(0.84f, 0.84f), p(0.84f, 0.98f),
                    strokeWidth = r(0.09f), cap = StrokeCap.Round)
                gloss(0.24f, 0.22f, 0.045f, 0.85f)
            }
            "palette" -> {
                ball(0.50f, 0.50f, 0.42f, Color(0xFFF0C08A),
                    Color(0xFFC98A4A))
                ball(0.66f, 0.68f, 0.13f, Color(0xFF2A0E18),
                    Color(0xFF12060D))
                listOf(0.34f to 0.30f to Color(0xFFC40F31),
                    0.56f to 0.24f to Color(0xFFFFC94D),
                    0.74f to 0.38f to Color(0xFF2ECC71),
                    0.28f to 0.52f to Color(0xFF4DA3FF),
                    0.44f to 0.68f to Color(0xFFB07DFF)).forEach { (pos, c) ->
                    ball(pos.first, pos.second, 0.085f, c,
                        c.copy(alpha = 0.75f))
                    gloss(pos.first - 0.03f, pos.second - 0.035f,
                        0.025f, 0.8f)
                }
                gloss(0.36f, 0.24f, 0.07f, 0.4f)
            }
            "bug" -> {
                val leg = Color(0xFF3A2410)
                for (i in 0..2) {
                    val y = 0.42f + i * 0.17f
                    drawLine(leg, p(0.34f, y), p(0.10f, y - 0.10f + i * 0.08f),
                        strokeWidth = r(0.045f), cap = StrokeCap.Round)
                    drawLine(leg, p(0.66f, y), p(0.90f, y - 0.10f + i * 0.08f),
                        strokeWidth = r(0.045f), cap = StrokeCap.Round)
                }
                drawOval(Brush.radialGradient(listOf(
                    Color(0xFFFF7A5C), Color(0xFFC40F31)),
                    center = p(0.40f, 0.34f), radius = r(0.55f)),
                    topLeft = p(0.26f, 0.26f), size = Size(r(0.48f), r(0.62f)))
                drawLine(Color(0xFF5E0A1C), p(0.50f, 0.28f), p(0.50f, 0.86f),
                    strokeWidth = r(0.035f), cap = StrokeCap.Round)
                listOf(0.38f to 0.48f, 0.62f to 0.44f, 0.40f to 0.68f,
                    0.60f to 0.66f).forEach { (x, y) ->
                    drawCircle(Color(0xFF2A0E18), r(0.05f), p(x, y))
                }
                ball(0.50f, 0.22f, 0.13f, Color(0xFF3A2410),
                    Color(0xFF180C04))
                drawLine(leg, p(0.44f, 0.13f), p(0.32f, 0.03f),
                    strokeWidth = r(0.035f), cap = StrokeCap.Round)
                drawLine(leg, p(0.56f, 0.13f), p(0.68f, 0.03f),
                    strokeWidth = r(0.035f), cap = StrokeCap.Round)
                gloss(0.40f, 0.38f, 0.06f, 0.55f)
            }
            else -> { // blood drop
                drawPath(Path().apply {
                    moveTo(p(0.50f, 0.04f).x, p(0.50f, 0.04f).y)
                    cubicTo(p(0.62f, 0.28f).x, p(0.62f, 0.28f).y,
                        p(0.82f, 0.48f).x, p(0.82f, 0.48f).y,
                        p(0.82f, 0.66f).x, p(0.82f, 0.66f).y)
                    cubicTo(p(0.82f, 0.85f).x, p(0.82f, 0.85f).y,
                        p(0.68f, 0.96f).x, p(0.68f, 0.96f).y,
                        p(0.50f, 0.96f).x, p(0.50f, 0.96f).y)
                    cubicTo(p(0.32f, 0.96f).x, p(0.32f, 0.96f).y,
                        p(0.18f, 0.85f).x, p(0.18f, 0.85f).y,
                        p(0.18f, 0.66f).x, p(0.18f, 0.66f).y)
                    cubicTo(p(0.18f, 0.48f).x, p(0.18f, 0.48f).y,
                        p(0.38f, 0.28f).x, p(0.38f, 0.28f).y,
                        p(0.50f, 0.04f).x, p(0.50f, 0.04f).y); close()
                }, Brush.radialGradient(listOf(
                    Color(0xFFFF5C74), Color(0xFFC40F31),
                    Color(0xFF5E0A1C)),
                    center = p(0.38f, 0.42f), radius = r(0.72f)))
                gloss(0.38f, 0.56f, 0.07f, 0.8f)
                gloss(0.62f, 0.78f, 0.035f, 0.45f)
            }
        }
    }
}

/** Travelling red sheen around a card border + top gloss line. */
fun Modifier.crow175Sheen(radiusDp: Int, phase: Float,
                          expanded: Boolean): Modifier =
    drawWithContent {
        drawContent()
        val w = size.width; val h = size.height
        val travel = phase * (w + h) * 1.4f - (w + h) * 0.2f
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(Color.Transparent,
                    Blood.copy(alpha = crow175SheenAlpha(expanded)),
                    Color(0xFFFFD9E0).copy(
                        alpha = crow175SheenAlpha(expanded) * 0.9f),
                    Blood.copy(alpha = crow175SheenAlpha(expanded)),
                    Color.Transparent),
                start = Offset(travel - w * 0.45f, -h * 0.2f),
                end = Offset(travel + w * 0.45f, h * 1.2f)),
            cornerRadius = CornerRadius(radiusDp.dp.toPx()),
            style = Stroke(1.6.dp.toPx()))
        drawLine(Color.White.copy(alpha = 0.14f),
            Offset(radiusDp.dp.toPx(), 1.dp.toPx()),
            Offset(w - radiusDp.dp.toPx(), 1.dp.toPx()),
            strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    }

/* ---------------- capabilities showcase ---------------- */

@Composable
fun Crow175CapsHero(busy: Boolean, subtitle: String,
                    onClose: () -> Unit,
                    onTap: () -> Unit = {}) {
    // 1.79: static list — one fixed frame, no pulsing/breathing.
    val ring = CROW179_STATIC_PHASE
    val breathe = 1f
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .clickable { onTap() }
        .background(Brush.linearGradient(listOf(
            Color(0xFF3D0714), Color(0xFF1A1A26), Color(0xFF0D0509)),
            start = Offset(0f, 0f), end = Offset(900f, 500f)))
        .border(1.dp, Blood.copy(alpha = 0.65f),
            RoundedCornerShape(20.dp))
        .padding(horizontal = 14.dp, vertical = 14.dp)) {
        // drifting blood-drop sparks behind the hero
        Canvas(Modifier.matchParentSize()) {
            for (i in 0..13) {
                val x = ((i * 0.173f + ring * 0.05f) % 1f)
                val y = ((i * 0.291f + ring * (0.10f + i % 3 * 0.05f)) % 1f)
                drawCircle(
                    if (i % 3 == 0) Color(0xFFFF5C74)
                    else Blood,
                    radius = size.minDimension * (0.008f + (i % 4) * 0.005f),
                    center = Offset(size.width * x, size.height * y),
                    alpha = 0.35f)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            // 1.99.58 (آرام): unopened guardian replies badge
            // his picture here in the Crow System list.
            val guardianUnread = Crow19926GuardianState
                .unread.value
            Box(contentAlignment = Alignment.Center) {
                Box(Modifier.size((58 * (1f + ring * 0.35f)).dp)
                    .clip(CircleShape)
                    .border(1.5.dp,
                        Blood.copy(alpha = (1f - ring) * 0.8f),
                        CircleShape))
                Box(Modifier.size(56.dp).clip(CircleShape)
                    .border(1.5.dp, Blood.copy(alpha = 0.85f),
                        CircleShape)) {
                    // 1.99.20 (آرام): his OWN guardian picture
                    // exactly as sent — no drawn approximation.
                    Crow19920GuardianPicture(
                        (56 * breathe).toInt().coerceAtLeast(50))
                }
                if (crow19958GuardianBadgeVisible(
                        guardianUnread)) {
                    Box(Modifier.align(Alignment.TopEnd)
                        .offset(x = 7.dp, y = (-7).dp)
                        .shadow(9.dp, CircleShape,
                            ambientColor = Blood,
                            spotColor = Blood)
                        .clip(CircleShape)
                        .background(Brush.radialGradient(
                            listOf(Color(0xFF3A3A44),
                                Color(0xFF141419),
                                Color(0xFF050507))))
                        .border(1.5.dp,
                            Color(0xFFE01B3C)
                                .copy(alpha = 0.95f),
                            CircleShape)
                        .padding(horizontal = 7.dp,
                            vertical = 2.dp),
                        contentAlignment = Alignment.Center) {
                        Text(crow19926BadgeText(
                                guardianUnread),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(CROW179_CAPS_TITLE, fontSize = 19.sp,
                    fontWeight = FontWeight.Bold, color = Bone)
                // 1.80: no talk under the title at all.
                if (subtitle.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(subtitle,
                        color = if (busy) Color(0xFFE8A0B0) else Dim,
                        fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
            Box(Modifier.size(36.dp).clip(CircleShape)
                .background(Color(0xFF12060D).copy(alpha = 0.75f))
                .border(1.dp, Blood.copy(alpha = 0.55f), CircleShape)
                .clickable { onClose() },
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Close, "إغلاق", tint = Bone,
                    modifier = Modifier.size(19.dp))
            }
        }
    }
}

@Composable
fun Crow175CapSectionTitle(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(4.dp).height(18.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Brush.verticalGradient(listOf(
                Color(0xFFFF5C74), Blood, Color(0xFF5E0A1C)))))
        Spacer(Modifier.width(8.dp))
        Text(text, color = Color(0xFFFFD9E0),
            fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

@Composable
private fun Crow175Entrance(index: Int,
                            content: @Composable () -> Unit) {
    // 1.79: static list — content appears already in place,
    // no staggered slide/scale/fade entrance.
    content()
}

@Composable
fun Crow175CapRow(icon: ImageVector, title: String, detail: String,
                  on: Boolean, index: Int) {
    Crow175Entrance(index) {
        // 1.79: static row — fixed dot halo and fixed sheen.
        val dot = 0.8f
        val phase = CROW179_STATIC_PHASE
        Row(Modifier.fillMaxWidth().padding(bottom = 7.dp)
            .shadow(if (on) 7.dp else 3.dp, RoundedCornerShape(16.dp),
                ambientColor = Blood.copy(alpha = if (on) 0.4f else 0.15f),
                spotColor = Blood.copy(alpha = if (on) 0.4f else 0.15f))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF241019), Color(0xFF171722),
                Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(800f, 300f)))
            .border(1.dp,
                if (on) Blood.copy(alpha = 0.55f)
                else Color(0xFF3A1220), RoundedCornerShape(16.dp))
            .crow175Sheen(16, phase, on)
            .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp)
                .shadow(6.dp, CircleShape,
                    ambientColor = Blood.copy(alpha = 0.5f),
                    spotColor = Blood.copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(crow174MedallionBrush())
                .border(1.dp, Blood.copy(alpha =
                    if (on) 0.85f else 0.4f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(icon, title,
                    tint = if (on) Color(0xFF9BE7C4)
                    else Color(0xFFE8A0B0),
                    modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(crow199BidiLabel(title), color = Bone,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold)
                Text(crow199BidiLabel(detail), color = Dim,
                    fontSize = 11.sp,
                    lineHeight = 15.sp, maxLines = 2)
            }
            Box(contentAlignment = Alignment.Center) {
                if (on) Box(Modifier.size((16 * dot + 6).dp)
                    .clip(CircleShape)
                    .background(Color(0xFF2ECC71)
                        .copy(alpha = (1f - dot) * 0.35f)))
                Box(Modifier.size(10.dp).clip(CircleShape)
                    .background(if (on) Color(0xFF2ECC71)
                    else Color(0xFF4A4A5E))
                    .border(1.dp, Color.White.copy(alpha = 0.25f),
                        CircleShape))
            }
        }
    }
}

@Composable
fun Crow175CapTile(icon: ImageVector, label: String, index: Int,
                   modifier: Modifier = Modifier) {
    Crow175Entrance(index) {
        // 1.81: every tile exactly the same size
        Column(modifier.height(CROW181_CAP_TILE_HEIGHT_DP.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp),
                ambientColor = Blood.copy(alpha = 0.35f),
                spotColor = Blood.copy(alpha = 0.35f))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF2A0E18), Color(0xFF171722),
                Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(300f, 300f)))
            .border(1.dp, Blood.copy(alpha = 0.45f),
                RoundedCornerShape(16.dp))
            .padding(horizontal = 6.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp).clip(CircleShape)
                .background(crow174MedallionBrush())
                .border(1.dp, Blood.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(icon, label, tint = Color(0xFFFFD9E0),
                    modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth()
                .height(CROW181_CAP_TILE_LABEL_HEIGHT_DP.dp),
                contentAlignment = Alignment.Center) {
                Text(crow199BidiLabel(label), color = Bone,
                    fontSize = 10.5.sp,
                    textAlign = TextAlign.Center, lineHeight = 14.sp,
                    maxLines = 2)
            }
        }
    }
}
