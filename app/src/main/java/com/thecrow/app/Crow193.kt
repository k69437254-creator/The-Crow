package com.thecrow.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Crow Agent 1.93.0 — آرام's batch of twenty (2026-12-25) plus the
// stopped execution he folded back in (one repo per app task was
// already 1.92; app quality is completed here). His chosen icon
// pictures are redrawn as blood-glass artwork fused into Crow's
// design (never pasted flat, never emoji), settings names become
// short luxurious English, every settings result appears inside
// its own slot with a luxurious visual effect, settings cards and
// chat bubbles carry the composer's travelling red line, Crow
// never says «كملت» when finishing something, and message time is
// English 12-hour Mecca time. Generated apps get luxurious
// English brand names without Crow's name, a deterministic
// quality gate over EVERY stack (ready base and Flutter no longer
// bypass it), a design-enhancement layer, and a rich proven
// template fallback (hero, search, category chips, luxury cards,
// detail, favourites/cart, bottom navigation, cinematic motion).

const val CROW193_BATCH = true

/** Short luxurious English settings names (items 15+16). */
val CROW193_SETTINGS_TITLES = listOf(
    "Identity", "Crow Mind", "Crow Power", "Vision", "GitHub Link", "Consent",
    "Agent Phone", "Crow Mail", "موصلات التطبيقات", "Device Files",
    "Model Keys", "Media Key", "Local Log", "Crow Skills")

fun crow193HeroSection(title: String): Boolean =
    title == "Identity" || title == "Crow Mind" ||
        title == "اسمك" || title == "عقل الغراب"

/** Which of آرام's chosen pictures a settings slot carries. */
fun crow193IconKind(title: String, emoji: String = ""): String =
    when {
        title == "Identity" || emoji.contains("👤") -> "identity"
        title == "Crow Mind" || emoji.contains("🧠") -> "mind"
        title == "Vision" || emoji.contains("👁") -> "vision"
        title == "GitHub Link" || emoji.contains("🐙") -> "github"
        title == "Consent" || emoji.contains("🛡") -> "consent"
        title == "Agent Phone" || emoji.contains("📱") -> "phone"
        title == "Crow Mail" || emoji.contains("✉") -> "mail"
        title == "موصلات التطبيقات" || emoji.contains("🔗") -> "social"
        title == "Device Files" || emoji.contains("📁") -> "files"
        title == "Model Keys" || emoji.contains("🔑") -> "api"
        title == "Media Key" || emoji.contains("🎨") -> "media"
        title == "Crow Skills" || emoji.contains("🩸") -> "skills"
        title == "Settings" -> "settings"
        title == "My Computer" -> "computer"
        else -> "skills"
    }

/** Message time: English, 12-hour, Mecca (Asia/Riyadh). Pure. */
fun crow193MessageTime(ms: Long): String =
    SimpleDateFormat("h:mm a", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("Asia/Riyadh")
    }.format(Date(ms))

/** Crow never says «كملت» when finishing something (item 19):
 *  the completion verb is stripped from his own lines, old
 *  stored progress included; آرام's words are never touched. */
fun crow193CleanAgentText(text: String): String = text
    .replace(Regex("(?m)^[ \\t]*كملت[ \\t]*[:：][ \\t]*"), "")
    .replace(Regex("(?m)^[ \\t]*كملت[ \\t]+"), "")
    .replace(Regex("[ \\t]+كملت[ \\t]*[:：][ \\t]*"), " ")
    .replace(Regex("\\n{3,}"), "\n\n").trim()

/* ---------------- travelling red line (item 17) ---------------- */

/** The composer's own travelling red line, same colour stops,
 *  transparency, contrast and 3200ms sweep, for any rounded
 *  frame (settings cards, chat bubbles). */
@Composable
fun rememberCrow193TravellingBorder(radiusDp: Int): Modifier {
    val transition = rememberInfiniteTransition(
        label = "crow193Border")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW182_COMPOSER_SWEEP_MS,
                easing = LinearEasing), RepeatMode.Restart),
        label = "crow193Phase")
    return Modifier.drawWithContent {
        drawContent()
        val stops = listOf(
            0f to Blood.copy(alpha = 0.30f),
            0.18f to Color(0xFFFF1F3D).copy(alpha = 0.95f),
            0.32f to Color.White.copy(alpha = 0.20f),
            0.50f to Blood.copy(alpha = 0.35f),
            0.68f to Color(0xFFFF5C7A).copy(alpha = 0.85f),
            0.82f to Blood.copy(alpha = 0.30f),
            1f to Blood.copy(alpha = 0.30f))
        val shifted = stops.map { (pos, c) ->
            ((pos + phase) % 1f) to c }.sortedBy { it.first }
        drawRoundRect(
            brush = Brush.sweepGradient(
                colorStops = shifted.toTypedArray(), center = center),
            cornerRadius = CornerRadius(
                radiusDp.dp.toPx(), radiusDp.dp.toPx()),
            style = Stroke(width = 1.6.dp.toPx()))
    }
}

/* ---------------- inline result in its own slot ---------------- */

/** Luxurious in-slot result (items 12-14): blood-glass card,
 *  travelling red line, check medallion, cinematic reveal —
 *  inside the very slot whose button was pressed. */
@Composable
fun Crow193InlineNote(note: String) {
    AnimatedVisibility(note.isNotBlank(),
        enter = fadeIn(tween(320)) + expandVertically(tween(320)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(180))) {
        val border = rememberCrow193TravellingBorder(16)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp)
            .shadow(10.dp, RoundedCornerShape(16.dp),
                ambientColor = Blood.copy(alpha = 0.45f),
                spotColor = Blood.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF3D0714), Color(0xFF1A1A26),
                Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(700f, 220f)))
            .then(border)
            .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFFF5C74), Blood, Color(0xFF5E0A1C))))
                .border(1.dp, Color.White.copy(alpha = 0.35f),
                    CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.CheckCircle, null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(9.dp))
            Text(note, color = Bone, fontSize = 13.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f))
        }
    }
}

/* ---------------- آرام's chosen icons, fused ---------------- */

private fun DrawScope.q(x: Float, y: Float) =
    Offset(size.width * x, size.height * y)
private fun DrawScope.rr(v: Float) = size.minDimension * v

private val c193Ink = Color(0xFFF2EDE2)
private val c193Red = Color(0xFFFF1F3D)
private val c193Deep = Color(0xFF5E0A1C)
private val c193Gold = Color(0xFFE8B34B)

private fun DrawScope.c193Gear(cx: Float, cy: Float, rad: Float,
                              color: Color, filled: Boolean = false) {
    val teeth = 8
    val path = Path()
    for (i in 0 until teeth * 4) {
        val a = (i * PI / (teeth * 2)).toFloat()
        val rOut = if (i % 4 in 1..2) rad else rad * 0.78f
        val x = cx + cos(a) * rOut; val y = cy + sin(a) * rOut
        if (i == 0) path.moveTo(size.width * x, size.height * y)
        else path.lineTo(size.width * x, size.height * y)
    }
    path.close()
    if (filled) drawPath(path, color)
    else drawPath(path, color,
        style = Stroke(rr(0.045f), cap = StrokeCap.Round))
    drawCircle(color, rr(rad * 0.34f), q(cx, cy),
        style = Stroke(rr(0.045f)))
}

private fun DrawScope.c193Spark(cx: Float, cy: Float, rad: Float,
                               color: Color) {
    drawPath(Path().apply {
        moveTo(q(cx, cy - rad).x, q(cx, cy - rad).y)
        quadraticBezierTo(q(cx, cy).x, q(cx, cy).y,
            q(cx + rad, cy).x, q(cx + rad, cy).y)
        quadraticBezierTo(q(cx, cy).x, q(cx, cy).y,
            q(cx, cy + rad).x, q(cx, cy + rad).y)
        quadraticBezierTo(q(cx, cy).x, q(cx, cy).y,
            q(cx - rad, cy).x, q(cx - rad, cy).y)
        quadraticBezierTo(q(cx, cy).x, q(cx, cy).y,
            q(cx, cy - rad).x, q(cx, cy - rad).y)
        close()
    }, color)
}

private fun DrawScope.c193Circuit(x: Float, y: Float,
                                  dx: Float, dy: Float) {
    drawLine(c193Ink, q(x, y), q(x + dx, y),
        strokeWidth = rr(0.035f), cap = StrokeCap.Round)
    drawLine(c193Ink, q(x + dx, y), q(x + dx, y + dy),
        strokeWidth = rr(0.035f), cap = StrokeCap.Round)
    drawCircle(c193Red, rr(0.045f), q(x + dx, y + dy))
    drawCircle(Color.White, rr(0.018f), q(x + dx, y + dy))
}

/** One of آرام's chosen pictures redrawn in blood-glass. */
@Composable
fun Crow193IconArt(kind: String, sizeDp: Int = 47) {
    Box(Modifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(sizeDp.dp)) {
            // blood halo + reflective floor: fused, not pasted
            drawCircle(Brush.radialGradient(
                listOf(c193Red.copy(alpha = 0.36f),
                    Blood.copy(alpha = 0.15f), Color.Transparent),
                center = q(0.5f, 0.44f), radius = rr(0.54f)),
                radius = rr(0.54f), center = q(0.5f, 0.44f))
            drawOval(Color.Black.copy(alpha = 0.45f),
                topLeft = q(0.16f, 0.85f),
                size = Size(rr(0.68f), rr(0.11f)))
            when (kind) {
                "identity" -> {
                    // fedora + shadowed face + coat and tie
                    drawPath(Path().apply {
                        moveTo(q(0.14f, 0.98f).x, q(0.14f, 0.98f).y)
                        cubicTo(q(0.18f, 0.72f).x, q(0.18f, 0.72f).y,
                            q(0.34f, 0.64f).x, q(0.34f, 0.64f).y,
                            q(0.50f, 0.64f).x, q(0.50f, 0.64f).y)
                        cubicTo(q(0.66f, 0.64f).x, q(0.66f, 0.64f).y,
                            q(0.82f, 0.72f).x, q(0.82f, 0.72f).y,
                            q(0.86f, 0.98f).x, q(0.86f, 0.98f).y)
                        close()
                    }, Brush.linearGradient(
                        listOf(Color(0xFF2A2A38), Color(0xFF0D0509)),
                        start = q(0.2f, 0.6f), end = q(0.8f, 1f)))
                    drawPath(Path().apply {
                        moveTo(q(0.42f, 0.65f).x, q(0.42f, 0.65f).y)
                        lineTo(q(0.58f, 0.65f).x, q(0.58f, 0.65f).y)
                        lineTo(q(0.50f, 0.84f).x, q(0.50f, 0.84f).y)
                        close() }, c193Ink)
                    drawPath(Path().apply {
                        moveTo(q(0.50f, 0.68f).x, q(0.50f, 0.68f).y)
                        lineTo(q(0.545f, 0.76f).x, q(0.545f, 0.76f).y)
                        lineTo(q(0.50f, 0.95f).x, q(0.50f, 0.95f).y)
                        lineTo(q(0.455f, 0.76f).x, q(0.455f, 0.76f).y)
                        close() }, c193Red)
                    drawCircle(Color(0xFF171722), rr(0.17f),
                        q(0.50f, 0.48f))
                    drawPath(Path().apply {
                        moveTo(q(0.30f, 0.38f).x, q(0.30f, 0.38f).y)
                        cubicTo(q(0.34f, 0.16f).x, q(0.34f, 0.16f).y,
                            q(0.44f, 0.10f).x, q(0.44f, 0.10f).y,
                            q(0.50f, 0.15f).x, q(0.50f, 0.15f).y)
                        cubicTo(q(0.56f, 0.10f).x, q(0.56f, 0.10f).y,
                            q(0.66f, 0.16f).x, q(0.66f, 0.16f).y,
                            q(0.70f, 0.38f).x, q(0.70f, 0.38f).y)
                        close() }, Color(0xFF101018))
                    drawOval(Color(0xFF101018), topLeft = q(0.13f, 0.32f),
                        size = Size(rr(0.74f), rr(0.15f)))
                    drawArc(c193Red, 15f, 150f, false,
                        topLeft = q(0.30f, 0.24f),
                        size = Size(rr(0.40f), rr(0.16f)),
                        style = Stroke(rr(0.035f),
                            cap = StrokeCap.Round))
                }
                "mind" -> {
                    // half brain, half chip with circuits
                    listOf(0.34f to 0.30f, 0.26f to 0.50f,
                        0.36f to 0.68f, 0.42f to 0.46f).forEach { (x, y) ->
                        drawCircle(Brush.radialGradient(
                            listOf(Color(0xFFF6C3D2),
                                Color(0xFFB03A5C)),
                            center = q(x - 0.05f, y - 0.05f),
                            radius = rr(0.24f)),
                            radius = rr(0.16f), center = q(x, y))
                    }
                    listOf(0.32f to 0.34f, 0.28f to 0.56f,
                        0.40f to 0.66f).forEach { (x, y) ->
                        drawArc(Color(0xFF7A2440), 200f, 220f, false,
                            topLeft = q(x - 0.07f, y - 0.055f),
                            size = Size(rr(0.14f), rr(0.11f)),
                            style = Stroke(rr(0.028f),
                                cap = StrokeCap.Round))
                    }
                    drawRoundRect(Color(0xFF171722),
                        topLeft = q(0.52f, 0.32f),
                        size = Size(rr(0.20f), rr(0.36f)),
                        cornerRadius = CornerRadius(rr(0.03f)))
                    drawRoundRect(c193Red, topLeft = q(0.52f, 0.32f),
                        size = Size(rr(0.20f), rr(0.36f)),
                        cornerRadius = CornerRadius(rr(0.03f)),
                        style = Stroke(rr(0.035f)))
                    drawRoundRect(c193Deep, topLeft = q(0.565f, 0.38f),
                        size = Size(rr(0.11f), rr(0.24f)),
                        cornerRadius = CornerRadius(rr(0.025f)))
                    c193Circuit(0.72f, 0.38f, 0.10f, -0.12f)
                    c193Circuit(0.72f, 0.50f, 0.14f, 0f)
                    c193Circuit(0.72f, 0.62f, 0.10f, 0.12f)
                    c193Circuit(0.58f, 0.32f, 0f, -0.14f)
                    c193Circuit(0.66f, 0.68f, 0f, 0.14f)
                }
                "vision" -> {
                    // light bulb with gears, eye at its heart
                    c193Gear(0.72f, 0.34f, 0.20f, c193Gold)
                    c193Gear(0.24f, 0.62f, 0.14f, c193Ink)
                    drawCircle(Brush.radialGradient(
                        listOf(Color(0xFFFFE9A8), c193Gold,
                            Color(0xFF8A5A10)),
                        center = q(0.42f, 0.36f), radius = rr(0.34f)),
                        radius = rr(0.24f), center = q(0.48f, 0.44f))
                    drawPath(Path().apply {
                        moveTo(q(0.36f, 0.44f).x, q(0.36f, 0.44f).y)
                        cubicTo(q(0.44f, 0.32f).x, q(0.44f, 0.32f).y,
                            q(0.54f, 0.32f).x, q(0.54f, 0.32f).y,
                            q(0.60f, 0.44f).x, q(0.60f, 0.44f).y)
                        cubicTo(q(0.54f, 0.55f).x, q(0.54f, 0.55f).y,
                            q(0.44f, 0.55f).x, q(0.44f, 0.55f).y,
                            q(0.36f, 0.44f).x, q(0.36f, 0.44f).y)
                        close() }, Color.White)
                    drawCircle(Color(0xFF4A2408), rr(0.065f),
                        q(0.48f, 0.44f))
                    drawCircle(Color.White, rr(0.022f), q(0.46f, 0.42f))
                    drawRoundRect(Color(0xFF2A2A38),
                        topLeft = q(0.41f, 0.66f),
                        size = Size(rr(0.14f), rr(0.16f)),
                        cornerRadius = CornerRadius(rr(0.03f)))
                    listOf(0.18f to 0.22f, 0.30f to 0.12f,
                        0.82f to 0.66f).forEach { (x, y) ->
                        drawLine(c193Gold, q(x, y),
                            q(x + (x - 0.48f) * 0.35f,
                                y + (y - 0.44f) * 0.35f),
                            strokeWidth = rr(0.04f),
                            cap = StrokeCap.Round)
                    }
                }
                "consent" -> {
                    // shield with check over a handshake
                    drawPath(Path().apply {
                        moveTo(q(0.50f, 0.06f).x, q(0.50f, 0.06f).y)
                        lineTo(q(0.76f, 0.16f).x, q(0.76f, 0.16f).y)
                        cubicTo(q(0.76f, 0.44f).x, q(0.76f, 0.44f).y,
                            q(0.66f, 0.60f).x, q(0.66f, 0.60f).y,
                            q(0.50f, 0.68f).x, q(0.50f, 0.68f).y)
                        cubicTo(q(0.34f, 0.60f).x, q(0.34f, 0.60f).y,
                            q(0.24f, 0.44f).x, q(0.24f, 0.44f).y,
                            q(0.24f, 0.16f).x, q(0.24f, 0.16f).y)
                        close()
                    }, Brush.linearGradient(
                        listOf(c193Red, c193Deep),
                        start = q(0.3f, 0.1f), end = q(0.7f, 0.65f)))
                    drawPath(Path().apply {
                        moveTo(q(0.38f, 0.36f).x, q(0.38f, 0.36f).y)
                        lineTo(q(0.47f, 0.46f).x, q(0.47f, 0.46f).y)
                        lineTo(q(0.64f, 0.24f).x, q(0.64f, 0.24f).y)
                    }, Color.White, style = Stroke(rr(0.06f),
                        cap = StrokeCap.Round))
                    drawPath(Path().apply {
                        moveTo(q(0.08f, 0.66f).x, q(0.08f, 0.66f).y)
                        lineTo(q(0.34f, 0.60f).x, q(0.34f, 0.60f).y)
                        cubicTo(q(0.46f, 0.72f).x, q(0.46f, 0.72f).y,
                            q(0.56f, 0.86f).x, q(0.56f, 0.86f).y,
                            q(0.44f, 0.94f).x, q(0.44f, 0.94f).y)
                        cubicTo(q(0.30f, 0.92f).x, q(0.30f, 0.92f).y,
                            q(0.16f, 0.80f).x, q(0.16f, 0.80f).y,
                            q(0.08f, 0.80f).x, q(0.08f, 0.80f).y)
                        close() }, Color(0xFFE0AC82))
                    drawPath(Path().apply {
                        moveTo(q(0.92f, 0.66f).x, q(0.92f, 0.66f).y)
                        lineTo(q(0.66f, 0.60f).x, q(0.66f, 0.60f).y)
                        cubicTo(q(0.54f, 0.70f).x, q(0.54f, 0.70f).y,
                            q(0.48f, 0.80f).x, q(0.48f, 0.80f).y,
                            q(0.58f, 0.88f).x, q(0.58f, 0.88f).y)
                        cubicTo(q(0.72f, 0.90f).x, q(0.72f, 0.90f).y,
                            q(0.84f, 0.80f).x, q(0.84f, 0.80f).y,
                            q(0.92f, 0.80f).x, q(0.92f, 0.80f).y)
                        close() }, Color(0xFFC98A5E))
                }
                "phone" -> {
                    drawPath(Path().apply {
                        moveTo(q(0.24f, 0.14f).x, q(0.24f, 0.14f).y)
                        cubicTo(q(0.14f, 0.30f).x, q(0.14f, 0.30f).y,
                            q(0.20f, 0.52f).x, q(0.20f, 0.52f).y,
                            q(0.36f, 0.68f).x, q(0.36f, 0.68f).y)
                        cubicTo(q(0.52f, 0.84f).x, q(0.52f, 0.84f).y,
                            q(0.74f, 0.88f).x, q(0.74f, 0.88f).y,
                            q(0.86f, 0.78f).x, q(0.86f, 0.78f).y)
                        lineTo(q(0.72f, 0.62f).x, q(0.72f, 0.62f).y)
                        cubicTo(q(0.60f, 0.68f).x, q(0.60f, 0.68f).y,
                            q(0.44f, 0.56f).x, q(0.44f, 0.56f).y,
                            q(0.38f, 0.44f).x, q(0.38f, 0.44f).y)
                        lineTo(q(0.42f, 0.28f).x, q(0.42f, 0.28f).y)
                        close()
                    }, Brush.linearGradient(
                        listOf(Color.White, Color(0xFFF3D9DE)),
                        start = q(0.2f, 0.15f), end = q(0.8f, 0.85f)))
                    for (i in 0..2) drawArc(c193Red,
                        -55f, 95f, false,
                        topLeft = q(0.52f + i * 0.10f,
                            0.10f - i * 0.02f),
                        size = Size(rr(0.30f + i * 0.16f),
                            rr(0.30f + i * 0.16f)),
                        style = Stroke(rr(0.045f),
                            cap = StrokeCap.Round))
                }
                "mail" -> {
                    drawRoundRect(Color(0xFF171722),
                        topLeft = q(0.14f, 0.30f),
                        size = Size(rr(0.72f), rr(0.52f)),
                        cornerRadius = CornerRadius(rr(0.06f)))
                    drawRoundRect(c193Ink, topLeft = q(0.14f, 0.30f),
                        size = Size(rr(0.72f), rr(0.52f)),
                        cornerRadius = CornerRadius(rr(0.06f)),
                        style = Stroke(rr(0.04f)))
                    drawPath(Path().apply {
                        moveTo(q(0.16f, 0.34f).x, q(0.16f, 0.34f).y)
                        lineTo(q(0.50f, 0.60f).x, q(0.50f, 0.60f).y)
                        lineTo(q(0.84f, 0.34f).x, q(0.84f, 0.34f).y)
                    }, c193Red, style = Stroke(rr(0.045f),
                        cap = StrokeCap.Round))
                    drawCircle(c193Gold, rr(0.13f), q(0.50f, 0.44f),
                        style = Stroke(rr(0.04f)))
                    drawCircle(c193Gold, rr(0.055f), q(0.50f, 0.44f),
                        style = Stroke(rr(0.035f)))
                    drawLine(c193Ink, q(0.24f, 0.92f), q(0.76f, 0.92f),
                        strokeWidth = rr(0.04f), cap = StrokeCap.Round)
                    c193Spark(0.84f, 0.18f, 0.09f, c193Gold)
                }
                "social" -> {
                    drawCircle(Color(0xFF171722), rr(0.34f),
                        q(0.50f, 0.50f))
                    drawCircle(c193Ink, rr(0.34f), q(0.50f, 0.50f),
                        style = Stroke(rr(0.04f)))
                    drawOval(c193Ink, topLeft = q(0.34f, 0.16f),
                        size = Size(rr(0.32f), rr(0.68f)),
                        style = Stroke(rr(0.03f)))
                    drawLine(c193Ink, q(0.16f, 0.50f), q(0.84f, 0.50f),
                        strokeWidth = rr(0.03f))
                    drawRoundRect(c193Red, topLeft = q(0.06f, 0.18f),
                        size = Size(rr(0.34f), rr(0.24f)),
                        cornerRadius = CornerRadius(rr(0.08f)))
                    drawPath(Path().apply {
                        moveTo(q(0.16f, 0.42f).x, q(0.16f, 0.42f).y)
                        lineTo(q(0.16f, 0.54f).x, q(0.16f, 0.54f).y)
                        lineTo(q(0.28f, 0.42f).x, q(0.28f, 0.42f).y)
                        close() }, c193Red)
                    drawRoundRect(Color.White, topLeft = q(0.60f, 0.58f),
                        size = Size(rr(0.34f), rr(0.24f)),
                        cornerRadius = CornerRadius(rr(0.08f)))
                    drawPath(Path().apply {
                        moveTo(q(0.70f, 0.82f).x, q(0.70f, 0.82f).y)
                        lineTo(q(0.70f, 0.94f).x, q(0.70f, 0.94f).y)
                        lineTo(q(0.82f, 0.82f).x, q(0.82f, 0.82f).y)
                        close() }, Color.White)
                }
                "files" -> {
                    drawPath(Path().apply {
                        moveTo(q(0.16f, 0.30f).x, q(0.16f, 0.30f).y)
                        lineTo(q(0.42f, 0.30f).x, q(0.42f, 0.30f).y)
                        lineTo(q(0.52f, 0.42f).x, q(0.52f, 0.42f).y)
                        lineTo(q(0.88f, 0.42f).x, q(0.88f, 0.42f).y)
                        lineTo(q(0.88f, 0.80f).x, q(0.88f, 0.80f).y)
                        lineTo(q(0.16f, 0.80f).x, q(0.16f, 0.80f).y)
                        close()
                    }, Brush.linearGradient(
                        listOf(Color.White, Color(0xFFF3D9DE)),
                        start = q(0.15f, 0.3f), end = q(0.85f, 0.8f)))
                    drawPath(Path().apply {
                        moveTo(q(0.10f, 0.42f).x, q(0.10f, 0.42f).y)
                        lineTo(q(0.90f, 0.42f).x, q(0.90f, 0.42f).y)
                        lineTo(q(0.84f, 0.86f).x, q(0.84f, 0.86f).y)
                        lineTo(q(0.16f, 0.86f).x, q(0.16f, 0.86f).y)
                        close()
                    }, Brush.linearGradient(
                        listOf(c193Red, c193Deep),
                        start = q(0.1f, 0.42f), end = q(0.9f, 0.86f)))
                    drawCircle(c193Gold, rr(0.05f), q(0.50f, 0.64f))
                }
                "api" -> {
                    c193Gear(0.50f, 0.72f, 0.30f, Color(0xFF2A2A38),
                        filled = true)
                    drawCircle(Brush.radialGradient(
                        listOf(Color(0xFF3A3A4A), Color(0xFF14141F)),
                        center = q(0.42f, 0.34f), radius = rr(0.42f)),
                        radius = rr(0.27f), center = q(0.42f, 0.42f))
                    drawCircle(Color(0xFF1C1C28), rr(0.20f),
                        q(0.68f, 0.48f))
                    drawRoundRect(Color(0xFF1C1C28),
                        topLeft = q(0.18f, 0.40f),
                        size = Size(rr(0.64f), rr(0.24f)),
                        cornerRadius = CornerRadius(rr(0.12f)))
                    drawArc(Color.White.copy(alpha = 0.75f),
                        150f, 90f, false, topLeft = q(0.22f, 0.22f),
                        size = Size(rr(0.36f), rr(0.36f)),
                        style = Stroke(rr(0.04f),
                            cap = StrokeCap.Round))
                }
                "media" -> {
                    drawRoundRect(Color.Transparent,
                        topLeft = q(0.12f, 0.30f),
                        size = Size(rr(0.62f), rr(0.62f)),
                        cornerRadius = CornerRadius(rr(0.14f)),
                        style = Stroke(rr(0.05f)))
                    drawRoundRect(c193Ink, topLeft = q(0.12f, 0.30f),
                        size = Size(rr(0.62f), rr(0.62f)),
                        cornerRadius = CornerRadius(rr(0.14f)),
                        style = Stroke(rr(0.05f)))
                    c193Spark(0.72f, 0.30f, 0.20f, c193Red)
                    c193Spark(0.50f, 0.16f, 0.10f, c193Gold)
                    c193Spark(0.88f, 0.12f, 0.12f, Color.White)
                }
                "skills" -> {
                    drawCircle(c193Ink.copy(alpha = 0.55f), rr(0.38f),
                        q(0.50f, 0.50f),
                        style = Stroke(rr(0.028f)))
                    drawRoundRect(Color(0xFF171722),
                        topLeft = q(0.34f, 0.28f),
                        size = Size(rr(0.32f), rr(0.46f)),
                        cornerRadius = CornerRadius(rr(0.04f)))
                    drawRoundRect(c193Ink, topLeft = q(0.34f, 0.28f),
                        size = Size(rr(0.32f), rr(0.46f)),
                        cornerRadius = CornerRadius(rr(0.04f)),
                        style = Stroke(rr(0.035f)))
                    for (i in 0..2) drawLine(
                        if (i == 0) c193Red else c193Ink,
                        q(0.41f, 0.42f + i * 0.11f),
                        q(0.59f, 0.42f + i * 0.11f),
                        strokeWidth = rr(0.035f),
                        cap = StrokeCap.Round)
                    drawLine(c193Gold, q(0.62f, 0.72f), q(0.80f, 0.42f),
                        strokeWidth = rr(0.055f), cap = StrokeCap.Round)
                    c193Spark(0.50f, 0.10f, 0.09f, c193Gold)
                    drawCircle(c193Red, rr(0.09f), q(0.12f, 0.42f))
                    drawPath(Path().apply {
                        moveTo(q(0.09f, 0.38f).x, q(0.09f, 0.38f).y)
                        lineTo(q(0.09f, 0.47f).x, q(0.09f, 0.47f).y)
                        lineTo(q(0.17f, 0.42f).x, q(0.17f, 0.42f).y)
                        close() }, Color.White)
                    drawCircle(Color.White, rr(0.075f), q(0.88f, 0.42f))
                    drawCircle(c193Red, rr(0.06f), q(0.88f, 0.72f))
                    drawRoundRect(Color.White, topLeft = q(0.08f, 0.70f),
                        size = Size(rr(0.18f), rr(0.14f)),
                        cornerRadius = CornerRadius(rr(0.04f)))
                }
                "settings" -> {
                    c193Gear(0.62f, 0.38f, 0.30f, c193Ink)
                    c193Gear(0.36f, 0.64f, 0.26f, c193Red)
                }
                "computer" -> {
                    drawPath(Path().apply {
                        moveTo(q(0.50f, 0.06f).x, q(0.50f, 0.06f).y)
                        cubicTo(q(0.72f, 0.06f).x, q(0.72f, 0.06f).y,
                            q(0.80f, 0.28f).x, q(0.80f, 0.28f).y,
                            q(0.78f, 0.46f).x, q(0.78f, 0.46f).y)
                        lineTo(q(0.88f, 0.66f).x, q(0.88f, 0.66f).y)
                        lineTo(q(0.12f, 0.66f).x, q(0.12f, 0.66f).y)
                        lineTo(q(0.22f, 0.46f).x, q(0.22f, 0.46f).y)
                        cubicTo(q(0.20f, 0.28f).x, q(0.20f, 0.28f).y,
                            q(0.28f, 0.06f).x, q(0.28f, 0.06f).y,
                            q(0.50f, 0.06f).x, q(0.50f, 0.06f).y)
                        close() }, Color(0xFF101018))
                    drawOval(Color(0xFFF2EDE2), topLeft = q(0.36f, 0.18f),
                        size = Size(rr(0.28f), rr(0.30f)))
                    drawArc(Color(0xFF101018), 180f, 180f, true,
                        topLeft = q(0.36f, 0.14f),
                        size = Size(rr(0.28f), rr(0.20f)))
                    drawRoundRect(Color(0xFF171722),
                        topLeft = q(0.24f, 0.52f),
                        size = Size(rr(0.52f), rr(0.34f)),
                        cornerRadius = CornerRadius(rr(0.05f)))
                    drawRoundRect(c193Ink, topLeft = q(0.24f, 0.52f),
                        size = Size(rr(0.52f), rr(0.34f)),
                        cornerRadius = CornerRadius(rr(0.05f)),
                        style = Stroke(rr(0.035f)))
                    drawCircle(c193Red, rr(0.045f), q(0.50f, 0.69f))
                    c193Circuit(0.24f, 0.60f, -0.12f, -0.08f)
                    c193Circuit(0.76f, 0.60f, 0.12f, -0.08f)
                    c193Circuit(0.36f, 0.86f, 0f, 0.08f)
                    c193Circuit(0.64f, 0.86f, 0f, 0.08f)
                }
                else -> c193Spark(0.50f, 0.50f, 0.30f, c193Red)
            }
        }
        if (kind == "api") Text("API", color = Color.White,
            fontSize = (sizeDp * 0.30f).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = (sizeDp * 0.22f).dp))
        if (kind == "media") Text("AI", color = c193Ink,
            fontSize = (sizeDp * 0.34f).sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(
                end = (sizeDp * 0.14f).dp,
                top = (sizeDp * 0.20f).dp))
    }
}

/** Blood-glass medallion carrying آرام's chosen icon. */
@Composable
fun Crow193IconMedallion(kind: String, medallionDp: Int,
                         artDp: Int, ringAlpha: Float) {
    Box(Modifier.size(medallionDp.dp)
        .shadow(10.dp, CircleShape,
            ambientColor = Blood.copy(alpha = 0.55f),
            spotColor = Blood.copy(alpha = 0.55f))
        .clip(CircleShape)
        .background(Brush.radialGradient(listOf(
            Color(0xFF3D0714), Color(0xFF1A1A26),
            Color(0xFF0D0509))))
        .border(1.5.dp, Blood.copy(alpha = ringAlpha), CircleShape),
        contentAlignment = Alignment.Center) {
        Crow193IconArt(kind, artDp)
    }
}

/* ---------------- generated-app luxury quality ---------------- */

/** Luxurious English brand per category — never Crow's name. */
val CROW193_BRAND_TOKENS: Set<String> = setOf(
    "velora","market","atlas","maps","chrono","lumen","notes",
    "nova","chat","pulsefit","saffron","aurelia","wallet",
    "lumina","learn","vitacare","echo","music","prism","gallery",
    "meridian","orbit","tasks","aurora","weather","noor","times",
    "safa","quran","axiom","lingua","scanora","vaultiq","chrona",
    "atelier","estateiq","talentora","voyageur","delivra","kidora",
    "playora","vireo","studio","visionara","cinema")

fun crow193BrandName(categorySlug: String): String = when (categorySlug) {
    "ecommerce-store" -> "Velora Market"
    "maps" -> "Atlas Maps"
    "smart-clock" -> "Chrono"
    "notes" -> "Lumen Notes"
    "chat" -> "Nova Chat"
    "fitness" -> "PulseFit"
    "recipes" -> "Saffron"
    "wallet" -> "Aurelia Wallet"
    "education" -> "Lumina Learn"
    "health" -> "VitaCare"
    "music" -> "Echo Music"
    "gallery" -> "Prism Gallery"
    "image-analysis" -> "Visionara"
    "news" -> "Meridian"
    "tasks" -> "Orbit Tasks"
    "weather" -> "Aurora Weather"
    "prayer-times" -> "Noor Times"
    "quran" -> "Safa Quran"
    "calculator" -> "Axiom"
    "translator" -> "Lingua"
    "scanner" -> "Scanora"
    "password-vault" -> "Vaultiq"
    "calendar" -> "Chrona"
    "drawing" -> "Atelier"
    "real-estate" -> "EstateIQ"
    "jobs" -> "Talentora"
    "travel" -> "Voyageur"
    "food-delivery" -> "Delivra"
    "kids" -> "Kidora"
    "game" -> "Playora"
    "video" -> "Vireo"
    "cinema" -> "Velora Cinema"
    "dreams" -> "Somnia"
    else -> "Velora"
}

private fun c193Has(src: String, vararg needles: String): Boolean =
    needles.any { src.contains(it, ignoreCase = true) }

/** Deterministic luxury-quality problems over ANY stack.
 *  Broad signal families, never one literal template. Pure. */
fun crow193QualityProblems(files: Map<String, String>,
                           feature: String = ""): List<String> {
    val src = files.filterKeys {
        it.endsWith(".kt") || it.endsWith(".dart") ||
            it.endsWith(".xml") || it.endsWith(".yaml") ||
            it.endsWith(".kts") }.values.joinToString("\n")
    val problems = mutableListOf<String>()
    val screens = listOf("Scaffold", "BottomNavigation",
        "NavigationBar", "TabBar", "NavHost", "Navigator",
        "showScreen", "screens", "BottomAppBar", "Drawer",
        "PageView", "IndexedStack", "bottomNavigationBar",
        "bottomBar", "Navigation", "TabLayout", "tabs")
        .count { src.contains(it) }
    if (screens < 2) problems += "تنقّل/شاشات غير كافية"
    val cards = listOf("Card", "GridView", "ListView",
        "LazyColumn", "LazyVerticalGrid", "RecyclerView",
        "GridLayout", "card()", "BoxDecoration", "chunked",
        "Grid", "hero()")
        .count { src.contains(it) }
    if (cards < 2) problems += "بطاقات/شبكة عرض غير كافية"
    if (!c193Has(src, "Icons.", "Icon(", "icon", "Image.",
            "ImageView", "drawable", "AssetImage", "NetworkImage"))
        problems += "أيقونات/صور احترافية غائبة"
    if (!c193Has(src, "fontFamily", "GoogleFonts", "Cairo",
            "Tajawal", "arabicFont", "Typeface", "TextStyle",
            "font_family"))
        problems += "خط عربي مميز غائب"
    if (!c193Has(src, "Animated", "Animation", "animate",
            "Hero(", "PageTransition", "transition", "Tween",
            "scaleX", "alpha =", "ObjectAnimator"))
        problems += "تنقلات/تأثيرات سينمائية غائبة"
    if (!c193Has(src, "search", "بحث", "filter", "فلتر",
            "category", "تصنيف", "chip", "Chip"))
        problems += "تصفح/بحث/تصنيفات غائبة"
    if (!c193Has(src, "empty", "فارغ", "لا توجد", "لا عناصر",
            "loading", "تحميل", "error", "خطأ", "CircularProgress"))
        problems += "حالات فارغة/تحميل/خطأ غائبة"
    if (c193Has(src, "TODO()", "NotImplementedError",
            "throw UnimplementedError", "onPressed: () {}",
            "onClick = {}"))
        problems += "أزرار/وظائف غير منفذة"
    if (c193Has(src, "متجر الغراب", "خرائط الغراب",
            "تطبيق الغراب", "CrowBuiltApp"))
        problems += "اسم التطبيق يحمل اسم الغراب"
    return problems
}

/** Design-enhancement layer injected into a ready base before
 *  the quality gate re-checks it. Flutter gets Cairo typography
 *  (google_fonts), luxury card/navigation theme and cinematic
 *  page transitions wired into MaterialApp/GetMaterialApp when
 *  it has no theme yet; Kotlin gets luxury design tokens and
 *  vector icons. Working functions are never rewritten. Pure. */
fun crow193Enhance(files: Map<String, String>,
                   appName: String): Map<String, String> {
    val out = LinkedHashMap(files)
    if (out.containsKey("pubspec.yaml")) {
        var pub = out["pubspec.yaml"] ?: ""
        if (!pub.contains("google_fonts")) {
            pub = if (pub.contains("\ndependencies:"))
                pub.replaceFirst("\ndependencies:",
                    "\ndependencies:\n  google_fonts: ^6.2.1")
            else pub + "\ndependencies:\n  google_fonts: ^6.2.1\n"
            out["pubspec.yaml"] = pub
        }
        out["lib/luxury_theme.dart"] = """
            import 'package:flutter/material.dart';
            import 'package:google_fonts/google_fonts.dart';

            /// Luxury design layer: distinctive Arabic typography
            /// (Cairo), professional cards, cinematic transitions.
            ThemeData luxuryTheme() {
              final base = ThemeData.dark(useMaterial3: true);
              return base.copyWith(
                scaffoldBackgroundColor: const Color(0xFF0B0507),
                colorScheme: base.colorScheme.copyWith(
                  primary: const Color(0xFFE01B3C),
                  secondary: const Color(0xFFD4AF37),
                  surface: const Color(0xFF1C1016)),
                textTheme: GoogleFonts.cairoTextTheme(
                  base.textTheme),
                cardTheme: CardTheme(
                  color: const Color(0xFF1C1016),
                  elevation: 6,
                  shape: RoundedRectangleBorder(
                    borderRadius: BorderRadius.circular(20),
                    side: const BorderSide(
                      color: Color(0xFF5E0A1C)))),
                chipTheme: base.chipTheme.copyWith(
                  backgroundColor: const Color(0xFF2A0E18),
                  selectedColor: const Color(0xFFE01B3C)),
                navigationBarTheme: NavigationBarThemeData(
                  backgroundColor: const Color(0xFF14060C),
                  indicatorColor: const Color(0xFF5E0A1C),
                  labelTextStyle: WidgetStateProperty.all(
                    GoogleFonts.cairo(
                      fontWeight: FontWeight.bold))),
                pageTransitionsTheme:
                  const PageTransitionsTheme(builders: {
                    TargetPlatform.android:
                      FadeUpwardsPageTransitionsBuilder(),
                    TargetPlatform.iOS:
                      CupertinoPageTransitionsBuilder(),
                  }),
              );
            }

            /// Luxury gradient artwork tile for cards without a
            /// photo: professional, never a blank box.
            class LuxuryArtTile extends StatelessWidget {
              final String label;
              final IconData icon;
              const LuxuryArtTile({super.key, required this.label,
                this.icon = Icons.auto_awesome});
              @override
              Widget build(BuildContext context) {
                return Container(
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(18),
                    gradient: const LinearGradient(
                      colors: [Color(0xFF5E0A1C),
                        Color(0xFFE01B3C), Color(0xFFD4AF37)],
                      begin: Alignment.topRight,
                      end: Alignment.bottomLeft)),
                  child: Center(child: Column(
                    mainAxisAlignment: MainAxisAlignment.center,
                    children: [
                      Icon(icon, color: Colors.white, size: 40),
                      const SizedBox(height: 8),
                      Text(label, style: GoogleFonts.cairo(
                        color: Colors.white,
                        fontWeight: FontWeight.bold)),
                    ])));
              }
            }
        """.trimIndent() + "\n"
        // Wire the theme into the app widget when it has none.
        val entryPath = out.keys.firstOrNull { path ->
            path.endsWith(".dart") &&
                (out[path]?.contains("MaterialApp(") == true ||
                    out[path]?.contains("GetMaterialApp(") == true)
        }
        if (entryPath != null) {
            var src = out[entryPath] ?: ""
            if (!src.contains("luxury_theme")) {
                val rel = if (entryPath.startsWith("lib/"))
                    entryPath.removePrefix("lib/")
                        .count { it == '/' }
                else 0
                val imp = "import '" + "../".repeat(rel) +
                    "luxury_theme.dart';\n"
                val lastImport = src.lastIndexOf("\nimport ")
                src = if (lastImport >= 0) {
                    val end = src.indexOf('\n', lastImport + 1)
                    src.substring(0, end + 1) + imp +
                        src.substring(end + 1)
                } else imp + src
            }
            if (!src.contains("theme:")) {
                src = src.replaceFirst(
                    Regex("(MaterialApp|GetMaterialApp)\\("),
                    "$1(theme: luxuryTheme(), ")
            }
            out[entryPath] = src
        }
    } else {
        // Kotlin/native: luxury tokens + professional vector icons
        // beside the working code, RTL Arabic typography declared.
        val resPrefix = out.keys.firstOrNull {
            it.endsWith("AndroidManifest.xml") }
            ?.substringBeforeLast("AndroidManifest.xml")
            ?.plus("res")
        if (resPrefix != null) {
            out["$resPrefix/values/luxury_theme.xml"] =
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<resources>\n" +
                "    <style name=\"LuxuryAppTheme\" " +
                "parent=\"@android:style/Theme.Material.NoActionBar\">\n" +
                "        <item name=\"android:fontFamily\">" +
                "sans-serif-medium</item>\n" +
                "        <item name=\"android:windowBackground\">" +
                "#0B0507</item>\n" +
                "        <item name=\"android:colorAccent\">" +
                "#E01B3C</item>\n" +
                "    </style>\n</resources>\n"
            out["$resPrefix/drawable/ic_luxury_spark.xml"] =
                "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "<vector xmlns:android=" +
                "\"http://schemas.android.com/apk/res/android\"\n" +
                "    android:width=\"24dp\" android:height=\"24dp\"\n" +
                "    android:viewportWidth=\"24\" " +
                "android:viewportHeight=\"24\">\n" +
                "    <path android:fillColor=\"#E01B3C\" " +
                "android:pathData=\"M12,2 L14,10 L22,12 L14,14 " +
                "L12,22 L10,14 L2,12 L10,10 Z\"/>\n</vector>\n"
        }
    }
    return out
}

fun crow193PromptNote(): String =
    "\nجودة التطبيقات 1.93 من آرام: أي تطبيق تصنعه لازم يكون " +
    "فخماً فعلياً — خطوط عربية مميزة، واجهات احترافية فخمة، " +
    "أيقونات احترافية فخمة، اسم إنجليزي فخم دون اسم الغراب، " +
    "تصفح احترافي فخم ببحث وتصنيفات، تنقلات وتأثيرات " +
    "سينمائية، بطاقات احترافية فخمة بصور/رسوم، وخالٍ من " +
    "المشاكل والعيوب التقنية. بوابة جودة حتمية تفحص كل " +
    "الأساسات (الجاهز وFlutter أيضاً) قبل الرفع، وطبقة تصميم " +
    "فخمة تُحقن في الأساس الجاهز، والقالب المثبت البديل صار " +
    "تطبيقاً غنياً بشاشات وبطاقات وتفاصيل ومفضلة/سلة وتنقل " +
    "سفلي. مستودع المهمة نفسه دائماً عند إعادة المحاولة.\n"
