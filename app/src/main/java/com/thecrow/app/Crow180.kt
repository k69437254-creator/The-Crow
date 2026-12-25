package com.thecrow.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1.80 (آرام's batch of nine): settings even more luxurious with
 * the emoji replaced by real picture artwork 100% (no emoji glyph
 * anywhere on the settings screen, including the GitHub card);
 * the system icon becomes a brain symbol (drawn emblem, not an
 * emoji); the system list keeps only its title, in English
 * «Crow System», with the talk under it deleted; «من إعداداتك»
 * deleted; «شنو يقدر يسوي» becomes «قدرات الغراب»; Screenshot
 * Manager loses its search option and gets a professional
 * luxurious crow-style look; Terminal phrases become English in
 * a luxurious crow-style frame; every computer app gets the
 * professional luxurious crow-style surface; Phone gets the
 * same treatment, آرام's name deleted, its line rewritten
 * shorter with no unneeded explanation, in a luxurious card.
 * Appearance and wording only: every function, value and datum
 * stays exactly as it was, and screens stay static (1.79).
 */

/** System list title: «نظام الغراب» in English, nothing under it. */
const val CROW180_CAPS_TITLE = CROW19915_GUARDIAN_TITLE

/** Identity section title, «من إعداداتك» deleted. */
const val CROW180_IDENTITY_TITLE = "هوية الغراب"

/** Capabilities section title, replacing «شنو يقدر يسوي». */
const val CROW180_CAPS_SECTION = "قدرات الغراب"

/** Phone line: shorter, no name, no unneeded explanation. */
const val CROW180_PHONE_LINE =
    "رقمك الحقيقي مع رمز الدولة، جاهز لتعبئة نماذج الدخول."

/** Terminal hint in English (was the Arabic phrase). */
const val CROW180_TERMINAL_LINE =
    "Real Linux commands inside Crow's environment " +
        "(fake root inside it only)."

/** Screenshot Manager has no search option any more. */
const val CROW180_SCREENSHOT_SEARCH = false

/** The header system emblem is a drawn brain symbol, not emoji. */
fun crow180SystemEmblemKind(): String = "brain-symbol"

/** Settings artwork is picture artwork for every section. */
fun crow180SettingsArtIsPicture(emoji: String): Boolean =
    crow175ArtKind(emoji).isNotBlank()

/** Web-surface apps keep full-bleed content inside the frame. */
fun crow180AppFramePaddingDp(appId: String): Int = when {
    appId == "browser" || appId == "youtube" || appId == "tor" ||
        appId.startsWith("web:") || appId in SOCIAL_DESKTOP_URLS -> 0
    else -> 12
}

/** Deep blood-glass gradient shared by every app surface. */
fun crow180AppBrush(): Brush = Brush.linearGradient(
    listOf(Color(0xFF2A0E18), Color(0xFF14141F), Color(0xFF0D0509)),
    start = Offset(0f, 0f), end = Offset(800f, 1200f))

/**
 * Luxurious double frame: outer blood edge, inner hairline and a
 * top gloss, drawn over any card without moving its content.
 */
fun Modifier.crow180LuxuryFrame(radiusDp: Int): Modifier =
    drawWithContent {
        drawContent()
        val r = radiusDp.dp.toPx()
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFFFF5C74).copy(alpha = 0.75f),
                    Blood.copy(alpha = 0.35f),
                    Color(0xFF5E0A1C).copy(alpha = 0.8f)),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)),
            cornerRadius = CornerRadius(r),
            style = Stroke(1.4.dp.toPx()))
        val inset = 4.dp.toPx()
        drawRoundRect(
            color = Color.White.copy(alpha = 0.07f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2,
                size.height - inset * 2),
            cornerRadius = CornerRadius((r - inset).coerceAtLeast(0f)),
            style = Stroke(1.dp.toPx()))
        drawLine(Color.White.copy(alpha = 0.16f),
            Offset(r, 1.5.dp.toPx()),
            Offset(size.width - r, 1.5.dp.toPx()),
            strokeWidth = 1.dp.toPx(), cap = StrokeCap.Round)
    }

/**
 * Brain symbol emblem for the header system button: two drawn
 * hemispheres with grooves and circuit nodes inside a blood
 * medallion — a symbol, never an emoji glyph. Static (1.79).
 */
@Composable
fun Crow180BrainButton(onClick: () -> Unit) {
    Box(Modifier.size(42.dp)
        .shadow(10.dp, CircleShape,
            ambientColor = Blood.copy(alpha = 0.6f),
            spotColor = Blood.copy(alpha = 0.6f))
        .clip(CircleShape)
        .background(crow174MedallionBrush())
        .border(1.5.dp, Blood.copy(alpha = 0.85f), CircleShape)
        .clickable { onClick() },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(31.dp)) {
            val w = size.width; val h = size.height
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            fun ball(x: Float, y: Float, rad: Float) {
                drawCircle(Brush.radialGradient(
                    listOf(Color(0xFFF6C3D2), Color(0xFFE87E9C),
                        Color(0xFFB03A5C)),
                    center = p(x - rad * 0.35f, y - rad * 0.35f),
                    radius = w * rad * 1.7f),
                    radius = w * rad, center = p(x, y))
            }
            // two hemispheres built from lobes
            ball(0.36f, 0.34f, 0.19f); ball(0.64f, 0.34f, 0.19f)
            ball(0.28f, 0.52f, 0.16f); ball(0.72f, 0.52f, 0.16f)
            ball(0.38f, 0.66f, 0.17f); ball(0.62f, 0.66f, 0.17f)
            ball(0.50f, 0.48f, 0.20f)
            // centre fissure
            drawLine(Color(0xFF7A2440), p(0.50f, 0.18f),
                p(0.50f, 0.80f), strokeWidth = w * 0.035f,
                cap = StrokeCap.Round)
            // grooves
            val groove = Color(0xFF9E3A56)
            listOf(0.34f to 0.32f, 0.66f to 0.32f, 0.30f to 0.56f,
                0.70f to 0.56f, 0.40f to 0.68f,
                0.60f to 0.68f).forEach { (x, y) ->
                drawArc(groove, 200f, 230f, false,
                    topLeft = p(x - 0.075f, y - 0.06f),
                    size = Size(w * 0.15f, h * 0.12f),
                    style = Stroke(w * 0.032f, cap = StrokeCap.Round))
            }
            // brain stem
            drawRoundRect(Color(0xFFD97E96),
                topLeft = p(0.455f, 0.78f),
                size = Size(w * 0.09f, h * 0.16f),
                cornerRadius = CornerRadius(w * 0.04f))
            // circuit nodes: the system inside the brain
            val node = Color(0xFFFFD9E0)
            listOf(0.36f to 0.40f, 0.64f to 0.40f,
                0.50f to 0.60f).forEach { (x, y) ->
                drawCircle(Blood, w * 0.045f, p(x, y))
                drawCircle(node, w * 0.02f, p(x, y))
            }
            drawLine(node.copy(alpha = 0.8f), p(0.36f, 0.40f),
                p(0.50f, 0.60f), strokeWidth = w * 0.022f,
                cap = StrokeCap.Round)
            drawLine(node.copy(alpha = 0.8f), p(0.64f, 0.40f),
                p(0.50f, 0.60f), strokeWidth = w * 0.022f,
                cap = StrokeCap.Round)
            // gloss
            drawOval(Color.White.copy(alpha = 0.5f),
                topLeft = p(0.30f, 0.16f),
                size = Size(w * 0.16f, h * 0.09f))
        }
    }
}

/**
 * Professional luxurious crow-style surface for every computer
 * app: blood-glass gradient, double frame and a blood accent
 * rule; the app's real content sits inside untouched. Web
 * surfaces stay full-bleed so pages keep their full size.
 */
@Composable
fun Crow180AppFrame(appId: String, content: @Composable () -> Unit) {
    val pad = crow180AppFramePaddingDp(appId)
    Box(Modifier.fillMaxSize().background(crow180AppBrush())) {
        Column(Modifier.fillMaxSize()
            .padding(pad.dp)) {
            if (pad > 0) {
                Box(Modifier.fillMaxWidth().height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(
                        Color.Transparent, Color(0xFFFF5C74), Blood,
                        Color.Transparent))))
                Spacer(Modifier.height(10.dp))
            }
            Box(Modifier.fillMaxSize()
                .then(if (pad > 0) Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.linearGradient(listOf(
                        Color(0xFF1C0A12).copy(alpha = 0.85f),
                        Color(0xFF111118).copy(alpha = 0.85f)),
                        start = Offset(0f, 0f),
                        end = Offset(700f, 1100f)))
                    .crow180LuxuryFrame(18)
                    .padding(12.dp)
                else Modifier)) {
                content()
            }
        }
    }
}

/** Small blood medallion holding picture artwork (settings). */
@Composable
fun Crow180ArtMedallion(emoji: String, medallionDp: Int,
                        artDp: Int, ringAlpha: Float) {
    Box(Modifier.size(medallionDp.dp)
        .shadow(9.dp, CircleShape,
            ambientColor = Blood.copy(alpha = 0.6f),
            spotColor = Blood.copy(alpha = 0.6f))
        .clip(CircleShape)
        .background(Brush.radialGradient(listOf(
            Color(0xFF6E1024), Color(0xFF2A0E18),
            Color(0xFF12060D))))
        .border(1.5.dp, Blood.copy(alpha = ringAlpha), CircleShape),
        contentAlignment = Alignment.Center) {
        // inner hairline ring, like a framed picture
        Box(Modifier.size((medallionDp - 7).dp).clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f),
                CircleShape))
        Crow175ArtImage(emoji, artDp)
    }
}
