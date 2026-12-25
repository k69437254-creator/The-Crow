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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Crow Agent 1.88.0 — آرام 2026-12-25، إضافة أثناء التنفيذ:
// أيقونة الدماغ بالترويسة «تأثير بصري مثل الخلية العصبية فخم».
// The engraved brain (1.81) stays, and a living neuron network
// glows inside it: a bright soma at the centre, dendrite
// branches reaching synaptic nodes in both hemispheres, an axon
// running down the brain stem with myelin segments, and blood-
// red pulses travelling the branches with a breathing halo —
// luxurious, never an emoji. Same button, same Crow System list.

const val CROW188_NEURON_BRAIN = true
const val CROW188_NEURON_NODES = 8

/** Pulse position along a branch for a phase in [0,1). Pure. */
fun crow188PulseT(phase: Float, offset: Float): Float {
    val t = (phase + offset) % 1f
    return if (t < 0f) t + 1f else t
}

/** Pulse brightness: fades in at the soma, out at the synapse. */
fun crow188PulseAlpha(t: Float): Float =
    (sin(PI * t.coerceIn(0f, 1f)).toFloat()).coerceIn(0f, 1f)

/** Synaptic node glow breathing with the phase. Pure. */
fun crow188NodeGlow(phase: Float, index: Int): Float =
    0.55f + 0.45f * sin(
        2.0 * PI * (phase + index * 0.125f)).toFloat()

@Composable
fun Crow188NeuronBrainButton(onClick: () -> Unit,
        guardianActive: Boolean = false,
        guardianUnread: Int = 0) {
    // 1.99.26 (آرام): green neural pulse while the guardian
    // conversation runs; small luxurious unread badge for
    // guardian replies, gone once opened.
    val accent = if (guardianActive) Color(0xFF2ECC71)
        else Blood
    val accentLight = if (guardianActive)
        Color(0xFFB9F5D2) else Color(0xFFFFD9E0)
    val accentMid = if (guardianActive)
        Color(0xFF5CE88F) else Color(0xFFFF5C73)
    val transition = rememberInfiniteTransition(
        label = "crow188neuron")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (guardianActive) 1300 else 2600, easing = LinearEasing),
            RepeatMode.Restart), label = "crow188phase")
    // 1.99.28: badge lives OUTSIDE the clipped circle so
    // the number is always clearly visible, never cut.
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
    Box(Modifier.size(42.dp)
        .shadow(12.dp, CircleShape,
            ambientColor = accent.copy(alpha = 0.75f),
            spotColor = accent.copy(alpha = 0.75f))
        .clip(CircleShape)
        .background(Brush.radialGradient(listOf(
            Color(0xFF451626), Color(0xFF200A14),
            Color(0xFF0D0509))))
        .border(1.5.dp, accent.copy(alpha = 0.9f), CircleShape)
        .clickable { onClick() },
        contentAlignment = Alignment.Center) {
        Box(Modifier.size(36.dp).clip(CircleShape)
            .border(1.dp, Color.White.copy(alpha = 0.14f),
                CircleShape))
        Canvas(Modifier.size(33.dp)) {
            val w = size.width; val h = size.height
            fun p(x: Float, y: Float) = Offset(w * x, h * y)
            fun engrave(path: Path, width: Float) {
                drawPath(path,
                    Color(0xFFFFD9E0).copy(alpha = 0.5f),
                    style = Stroke(w * width,
                        cap = StrokeCap.Round))
                drawPath(path, Color(0xFF12060D),
                    style = Stroke(w * width * 0.62f,
                        cap = StrokeCap.Round))
            }
            fun arcPath(x: Float, y: Float, rw: Float,
                        rh: Float, start: Float,
                        sweep: Float): Path {
                val path = Path(); val steps = 24
                for (i in 0..steps) {
                    val a = Math.toRadians(
                        (start + sweep * i / steps).toDouble())
                    val px = x + rw * cos(a).toFloat()
                    val py = y + rh * sin(a).toFloat()
                    if (i == 0) path.moveTo(p(px, py).x, p(px, py).y)
                    else path.lineTo(p(px, py).x, p(px, py).y)
                }
                return path
            }
            // engraved brain outline: two hemispheres + fissure
            engrave(arcPath(0.37f, 0.46f, 0.21f, 0.30f,
                90f, 270f), 0.055f)
            engrave(arcPath(0.63f, 0.46f, 0.21f, 0.30f,
                90f, -270f), 0.055f)
            engrave(Path().apply {
                moveTo(p(0.50f, 0.17f).x, p(0.50f, 0.17f).y)
                cubicTo(p(0.47f, 0.38f).x, p(0.47f, 0.38f).y,
                    p(0.53f, 0.56f).x, p(0.53f, 0.56f).y,
                    p(0.50f, 0.76f).x, p(0.50f, 0.76f).y)
            }, 0.045f)
            // neuron: soma centre, dendrites to synaptic nodes
            val soma = p(0.50f, 0.47f)
            val nodes = listOf(
                0.30f to 0.28f, 0.70f to 0.28f,
                0.24f to 0.50f, 0.76f to 0.50f,
                0.33f to 0.68f, 0.67f to 0.68f,
                0.40f to 0.20f, 0.60f to 0.20f)
            // breathing halo behind the soma
            val halo = 0.16f + 0.03f *
                sin(2.0 * PI * phase).toFloat()
            drawCircle(
                Brush.radialGradient(listOf(
                    accent.copy(alpha = 0.55f),
                    accent.copy(alpha = 0f))),
                w * halo, soma)
            if (guardianActive) {
                // truly neural-visual: expanding green rings
                // + firing synapse flashes around the soma
                repeat(3) { r ->
                    val rt = crow188PulseT(phase, r / 3f)
                    drawCircle(accent.copy(
                        alpha = 0.5f * (1f - rt)),
                        w * (0.14f + 0.34f * rt), soma,
                        style = Stroke(w * 0.02f))
                }
                repeat(12) { i ->
                    val a = 2.0 * PI * i / 12.0
                    val ft = crow188PulseT(phase, i / 12f)
                    val rr = 0.30f + 0.10f * ft
                    drawCircle(accentLight.copy(
                        alpha = crow188PulseAlpha(ft)),
                        w * 0.02f,
                        p(0.50f + rr * cos(a).toFloat(),
                            0.47f + rr * sin(a).toFloat()))
                }
            }
            nodes.forEachIndexed { i, (nx, ny) ->
                val node = p(nx, ny)
                // dendrite branch with a mid joint (organic bend)
                val mid = Offset(
                    (soma.x + node.x) / 2f +
                        (if (i % 2 == 0) w * 0.02f else -w * 0.02f),
                    (soma.y + node.y) / 2f)
                val branch = Path().apply {
                    moveTo(soma.x, soma.y)
                    quadraticBezierTo(mid.x, mid.y, node.x, node.y)
                }
                drawPath(branch, accent.copy(alpha = 0.35f),
                    style = Stroke(w * 0.035f,
                        cap = StrokeCap.Round))
                drawPath(branch,
                    accentMid.copy(alpha = 0.8f),
                    style = Stroke(w * 0.016f,
                        cap = StrokeCap.Round))
                // travelling pulse soma -> synapse
                val t = crow188PulseT(phase, i * 0.125f)
                val qx = (1 - t) * (1 - t) * soma.x +
                    2 * (1 - t) * t * mid.x + t * t * node.x
                val qy = (1 - t) * (1 - t) * soma.y +
                    2 * (1 - t) * t * mid.y + t * t * node.y
                val alpha = crow188PulseAlpha(t)
                drawCircle(accent.copy(alpha = 0.45f * alpha),
                    w * 0.055f, Offset(qx, qy))
                drawCircle(
                    accentLight.copy(alpha = alpha),
                    w * 0.022f, Offset(qx, qy))
                // synaptic node, glowing in turn
                val glow = crow188NodeGlow(phase, i)
                drawCircle(accent.copy(alpha = 0.4f * glow),
                    w * 0.05f, node)
                drawCircle(accentMid
                    .copy(alpha = 0.65f + 0.35f * glow),
                    w * 0.024f, node)
            }
            // axon down the brain stem with myelin segments
            drawLine(accent.copy(alpha = 0.85f),
                p(0.50f, 0.52f), p(0.50f, 0.90f),
                strokeWidth = w * 0.03f, cap = StrokeCap.Round)
            listOf(0.60f, 0.70f, 0.80f).forEach { y ->
                drawLine(accentLight.copy(alpha = 0.75f),
                    p(0.465f, y), p(0.535f, y),
                    strokeWidth = w * 0.028f,
                    cap = StrokeCap.Round)
            }
            val axonT = crow188PulseT(phase, 0.5f)
            drawCircle(accentLight
                .copy(alpha = crow188PulseAlpha(axonT)),
                w * 0.026f, p(0.50f, 0.52f + 0.38f * axonT))
            // soma: bright nucleus
            drawCircle(accent, w * 0.075f, soma)
            drawCircle(accentMid, w * 0.05f, soma)
            drawCircle(accentLight, w * 0.026f, soma)
            // faint top light on the medallion
            drawOval(Color.White.copy(alpha = 0.10f),
                topLeft = p(0.24f, 0.06f),
                size = Size(w * 0.52f, h * 0.20f))
        }
    }
        if (guardianUnread > 0) {
            Box(Modifier.align(Alignment.TopEnd)
                .offset(x = 8.dp, y = (-8).dp)
                .shadow(8.dp, CircleShape,
                    ambientColor = Blood, spotColor = Blood)
                .clip(CircleShape)
                // 1.99.30 (آرام): white number inside a
                // black-glass circle, blood-red frame,
                // light glow, hugging the brain's corner.
                .background(Brush.radialGradient(listOf(
                    Color(0xFF3A3A44), Color(0xFF141419),
                    Color(0xFF050507))))
                .border(1.5.dp,
                    Color(0xFFE01B3C).copy(alpha = 0.95f),
                    CircleShape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center) {
                androidx.compose.material3.Text(
                    crow19926BadgeText(guardianUnread),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight =
                        androidx.compose.ui.text.font
                            .FontWeight.Bold)
            }
        }
    }
}
