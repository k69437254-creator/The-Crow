package com.thecrow.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * 1.81 (آرام's batch of four): Phone loses its «نسخ» button and
 * «اتصال» reads clearly on one line, never broken letter by
 * letter; every «قدرات الغراب» tile is exactly the same size;
 * the header brain becomes an engraved symbol (incised lines in
 * a dark medallion), never an emoji or a filled picture; the
 * settings GitHub section shows the original GitHub mark
 * (white Octocat silhouette on a black disc) instead of the
 * octopus artwork. Appearance only: save/call, the system list
 * and GitHub linking keep working exactly as before, and
 * screens stay static (1.79).
 */

/** Phone: no copy button any more. */
const val CROW181_PHONE_COPY_BUTTON = false

/** Phone call button: one clear line, letters never broken. */
const val CROW181_PHONE_CALL_MAX_LINES = 1

/** Every capabilities tile: one fixed height, all equal. */
const val CROW181_CAP_TILE_HEIGHT_DP = 108

/** Tile label box: fixed height so one/two-line labels align. */
const val CROW181_CAP_TILE_LABEL_HEIGHT_DP = 30

/** Header emblem: engraved brain symbol, not an emoji. */
fun crow181SystemEmblemKind(): String = "engraved-brain-symbol"

/** Settings GitHub artwork: the original GitHub mark. */
fun crow181GithubArtKind(): String = "github-mark"

/**
 * The original GitHub mark drawn in-app: the white Octocat
 * silhouette (cat ears, round head, tapering body with its
 * curled tentacle) on a black disc — the Invertocat, replacing
 * the octopus artwork. Drawn, not a downloaded logo file.
 */
fun DrawScope.crow181GithubMark() {
    fun p(x: Float, y: Float) =
        Offset(size.width * x, size.height * y)
    fun r(v: Float) = size.minDimension * v
    // black disc of the original mark
    drawCircle(Brush.radialGradient(
        listOf(Color(0xFF2B2B33), Color(0xFF0D0D12)),
        center = p(0.38f, 0.32f), radius = r(0.62f)),
        radius = r(0.48f), center = p(0.50f, 0.50f))
    drawCircle(Color.White.copy(alpha = 0.16f), r(0.48f),
        p(0.50f, 0.50f), style = Stroke(r(0.018f)))
    val white = Color(0xFFF5F5F7)
    // cat ears
    drawPath(Path().apply {
        moveTo(p(0.30f, 0.34f).x, p(0.30f, 0.34f).y)
        lineTo(p(0.27f, 0.13f).x, p(0.27f, 0.13f).y)
        lineTo(p(0.45f, 0.24f).x, p(0.45f, 0.24f).y)
        close()
    }, white)
    drawPath(Path().apply {
        moveTo(p(0.70f, 0.34f).x, p(0.70f, 0.34f).y)
        lineTo(p(0.73f, 0.13f).x, p(0.73f, 0.13f).y)
        lineTo(p(0.55f, 0.24f).x, p(0.55f, 0.24f).y)
        close()
    }, white)
    // round head
    drawCircle(white, r(0.235f), p(0.50f, 0.42f))
    // tapering body
    drawPath(Path().apply {
        moveTo(p(0.315f, 0.52f).x, p(0.315f, 0.52f).y)
        cubicTo(p(0.32f, 0.72f).x, p(0.32f, 0.72f).y,
            p(0.40f, 0.84f).x, p(0.40f, 0.84f).y,
            p(0.50f, 0.86f).x, p(0.50f, 0.86f).y)
        cubicTo(p(0.60f, 0.84f).x, p(0.60f, 0.84f).y,
            p(0.68f, 0.72f).x, p(0.68f, 0.72f).y,
            p(0.685f, 0.52f).x, p(0.685f, 0.52f).y)
        close()
    }, white)
    // curled tentacle sweeping from the body's left
    drawPath(Path().apply {
        moveTo(p(0.36f, 0.74f).x, p(0.36f, 0.74f).y)
        cubicTo(p(0.22f, 0.78f).x, p(0.22f, 0.78f).y,
            p(0.17f, 0.66f).x, p(0.17f, 0.66f).y,
            p(0.24f, 0.60f).x, p(0.24f, 0.60f).y)
    }, white, style = Stroke(r(0.075f), cap = StrokeCap.Round))
}

/**
 * Engraved brain symbol for the header system button: the brain
 * is incised into a dark stone medallion — every line drawn as
 * a dark groove with a light edge beneath it, like carving —
 * never an emoji and never a filled pink picture. Static.
 */
@Composable
fun Crow181EngravedBrainButton(onClick: () -> Unit) {
    Box(Modifier.size(42.dp)
        .shadow(10.dp, CircleShape,
            ambientColor = Blood.copy(alpha = 0.6f),
            spotColor = Blood.copy(alpha = 0.6f))
        .clip(CircleShape)
        .background(Brush.radialGradient(listOf(
            Color(0xFF3A1420), Color(0xFF1C0A12),
            Color(0xFF0D0509))))
        .border(1.5.dp, Blood.copy(alpha = 0.85f), CircleShape)
        .clickable { onClick() },
        contentAlignment = Alignment.Center) {
        // inner hairline ring, like a struck coin
        Box(Modifier.size(36.dp).clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f),
                CircleShape))
        Canvas(Modifier.size(31.dp)) {
            val w = size.width; val h = size.height
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            // one engraved stroke: light edge, then dark groove
            fun engrave(path: Path, width: Float) {
                drawPath(path, Color(0xFFFFD9E0).copy(alpha = 0.55f),
                    style = Stroke(w * width, cap = StrokeCap.Round))
                drawPath(path, Color(0xFF12060D),
                    style = Stroke(w * width * 0.62f,
                        cap = StrokeCap.Round))
            }
            fun arcPath(x: Float, y: Float, rw: Float, rh: Float,
                        start: Float, sweep: Float): Path {
                // approximate the arc with a polyline path
                val path = Path()
                val steps = 24
                for (i in 0..steps) {
                    val a = Math.toRadians(
                        (start + sweep * i / steps).toDouble())
                    val px = x + rw * kotlin.math.cos(a).toFloat()
                    val py = y + rh * kotlin.math.sin(a).toFloat()
                    if (i == 0) path.moveTo(p(px, py).x, p(px, py).y)
                    else path.lineTo(p(px, py).x, p(px, py).y)
                }
                return path
            }
            // brain outline: two hemispheres, incised
            engrave(arcPath(0.37f, 0.46f, 0.21f, 0.30f,
                90f, 270f), 0.055f)
            engrave(arcPath(0.63f, 0.46f, 0.21f, 0.30f,
                90f, -270f), 0.055f)
            // centre fissure
            engrave(Path().apply {
                moveTo(p(0.50f, 0.17f).x, p(0.50f, 0.17f).y)
                cubicTo(p(0.47f, 0.38f).x, p(0.47f, 0.38f).y,
                    p(0.53f, 0.56f).x, p(0.53f, 0.56f).y,
                    p(0.50f, 0.76f).x, p(0.50f, 0.76f).y)
            }, 0.05f)
            // carved grooves inside each hemisphere
            listOf(
                Triple(0.36f, 0.34f, 200f), Triple(0.64f, 0.34f, -20f),
                Triple(0.31f, 0.55f, 160f), Triple(0.69f, 0.55f, -60f),
                Triple(0.40f, 0.66f, 190f), Triple(0.60f, 0.66f, -10f)
            ).forEach { (x, y, start) ->
                engrave(arcPath(x, y, 0.085f, 0.07f, start, 220f),
                    0.045f)
            }
            // brain stem, incised
            engrave(Path().apply {
                moveTo(p(0.50f, 0.76f).x, p(0.50f, 0.76f).y)
                lineTo(p(0.50f, 0.90f).x, p(0.50f, 0.90f).y)
            }, 0.06f)
            // a single blood-red node at the centre: the system
            drawCircle(Blood, w * 0.045f, p(0.50f, 0.47f))
            drawCircle(Color(0xFFFFD9E0), w * 0.018f, p(0.50f, 0.47f))
            // faint top light on the stone
            drawOval(Color.White.copy(alpha = 0.10f),
                topLeft = p(0.24f, 0.06f),
                size = Size(w * 0.52f, h * 0.20f))
        }
    }
}
