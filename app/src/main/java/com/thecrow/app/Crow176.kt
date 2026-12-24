package com.thecrow.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 1.76 (آرام's mid-execution addition): the desktop interface
 * becomes professional and luxurious with crow-consistent visual
 * effects — drifting blood embers, slow fog bands and a breathing
 * red glow over the wallpaper, a travelling sheen on the taskbar
 * and start menu, a pulsing start ring. The «لا نوافذ مفتوحة»
 * empty-taskbar text is deleted. Appearance only: every window,
 * app, clock and control keeps its exact function.
 */

/** The empty-taskbar hint text is gone for good (آرام's order). */
fun crow176ShowEmptyHint(windowsEmpty: Boolean): Boolean = false

/** Ember drift speed class per particle (pure, testable). */
fun crow176EmberSpeed(index: Int): Float =
    0.02f + (index % 5) * 0.012f

/** Breathing glow strength stays in a calm luxurious band. */
fun crow176GlowAlpha(phase: Float): Float =
    0.16f + 0.10f * (0.5f + 0.5f * sin(phase * 2f * PI.toFloat()))

/**
 * Living crow ambience over the desktop wallpaper: rising blood
 * embers, two slow fog bands, a breathing crimson glow low in the
 * frame and a faint moon halo high in it. Drawn under the windows
 * so work stays perfectly legible.
 */
@Composable
fun Crow176DesktopAmbience() {
    // 1.79: static desktop — fog, glow and feather stay frozen.
    val phase = CROW179_STATIC_PHASE
    val breathe = 0.5f
    // 1.83 (آرام): only the red dots move — they emerge fading
    // from the taskbar line, rise, and fade at the top with
    // transparency graded from start to end.
    val dotTransition = rememberInfiniteTransition(
        label = "taskbarDots183")
    val dotPhase by dotTransition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW183_DOT_RISE_MS, easing = LinearEasing),
            RepeatMode.Restart),
        label = "dotPhase183")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // moon halo, high in the frame
        drawCircle(
            Brush.radialGradient(listOf(
                Color(0xFFFFD9E0).copy(alpha = 0.20f),
                Color.Transparent),
                center = Offset(w * 0.78f, h * 0.14f),
                radius = w * 0.42f),
            radius = w * 0.42f, center = Offset(w * 0.78f, h * 0.14f))
        // breathing crimson glow low in the frame
        drawCircle(
            Brush.radialGradient(listOf(
                Blood.copy(alpha = crow176GlowAlpha(breathe)),
                Color.Transparent),
                center = Offset(w * 0.5f, h * 1.02f),
                radius = w * 0.85f),
            radius = w * 0.85f, center = Offset(w * 0.5f, h * 1.02f))
        // slow fog bands drifting sideways
        for (band in 0..1) {
            val yBase = h * (0.62f + band * 0.20f)
            val drift = sin((phase + band * 0.37f) * 2f * PI.toFloat()) *
                w * 0.06f
            drawOval(
                Brush.horizontalGradient(listOf(
                    Color.Transparent,
                    Color(0xFFB9A8C9).copy(alpha = 0.10f),
                    Color.Transparent),
                    startX = -w * 0.2f + drift, endX = w * 1.2f + drift),
                topLeft = Offset(-w * 0.2f + drift, yBase),
                size = Size(w * 1.4f, h * 0.16f))
        }
        // 1.83: red dots born on the taskbar line itself,
        // rising and fading with graded transparency from
        // the start of the journey to its end at the top.
        for (i in 0 until CROW183_DOT_COUNT) {
            val progress = crow183DotProgress(dotPhase, i)
            val sway = sin((progress * (2f + i % 3) + i * 0.61f) *
                2f * PI.toFloat()) * w * 0.018f *
                crow183DotAlpha(progress)
            val x = w * crow183DotX(i) + sway
            val y = h * crow183DotY(progress)
            val rad = w * (0.0035f + (i % 4) * 0.0022f) *
                crow183DotRadiusScale(progress)
            val fade = crow183DotAlpha(progress)
            drawCircle(Blood.copy(alpha = 0.16f * fade),
                radius = rad * 3.2f, center = Offset(x, y))
            drawCircle(
                if (i % 4 == 0) Color(0xFFFF8A9A) else Color(0xFFE0344F),
                radius = rad, center = Offset(x, y),
                alpha = 0.75f * fade)
        }
        // one slow feather-like streak crossing the upper frame
        val fx = w * ((phase * 1.35f) % 1.3f - 0.15f)
        val fy = h * (0.16f + 0.05f *
            sin(phase * 4f * PI.toFloat()))
        val feather = Path().apply {
            moveTo(fx, fy)
            quadraticBezierTo(fx + w * 0.05f, fy - h * 0.035f,
                fx + w * 0.11f, fy - h * 0.01f)
            quadraticBezierTo(fx + w * 0.05f, fy + h * 0.02f, fx, fy)
            close()
        }
        drawPath(feather, Color(0xFF12060D).copy(alpha = 0.55f))
        drawLine(Blood.copy(alpha = 0.5f), Offset(fx, fy),
            Offset(fx + w * 0.11f, fy - h * 0.01f),
            strokeWidth = w * 0.0025f)
    }
}
