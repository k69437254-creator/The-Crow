package com.thecrow.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 1.78 (آرام's mid-execution additions): the «حاسوبي» and
 * «الإعدادات» bars become luxurious crow-consistent bars with
 * rich press effects (spring scale, glow burst, travelling
 * sheen, icon tilt), and every computer app gets the same
 * ordered luxurious shell — blood-glass gradient surface,
 * medallion header with sheen — while keeping its real
 * functions exactly as they were. No app is decorative: the
 * catalog is the same real apps (files, terminal, browser,
 * Gmail, code/security/project/database/media/notes/scheduler/
 * network/vault/automation/learning/screenshots, self-verify/
 * skill-lab/knowledge/agenda/backup/resources, social web
 * sessions, installed web/tool apps).
 */

/** Press scale for the luxury bars (pure, testable). */
fun crow178PressScale(pressed: Boolean): Float =
    if (pressed) 0.955f else 1f

/** Press glow strength for the luxury bars (pure, testable). */
fun crow178PressGlow(pressed: Boolean): Float =
    if (pressed) 1f else 0.45f

/** Shared app-shell corner radius. */
const val CROW178_SHELL_RADIUS_DP = 18

/**
 * One luxurious header bar («الإعدادات» primary blood, «حاسوبي»
 * dark glass) with crow press effects.
 */
@Composable
fun Crow178LuxuryBar(label: String, icon: ImageVector,
                     primary: Boolean, modifier: Modifier = Modifier,
                     onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(crow178PressScale(pressed),
        spring(dampingRatio = 0.55f, stiffness = 520f),
        label = "barScale")
    val glow by animateFloatAsState(crow178PressGlow(pressed),
        tween(180), label = "barGlow")
    val fx = rememberInfiniteTransition(label = "barFx")
    val sheen by fx.animateFloat(0f, 1f, infiniteRepeatable(
        tween(if (primary) 3400 else 4600, easing = LinearEasing),
        RepeatMode.Restart), label = "sheen")
    val shape = RoundedCornerShape(16.dp)
    Box(modifier
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .shadow((10 + glow * 14).dp, shape,
            ambientColor = Blood.copy(alpha = 0.35f + glow * 0.45f),
            spotColor = Blood.copy(alpha = 0.35f + glow * 0.45f))
        .clip(shape)
        .background(if (primary) Brush.linearGradient(listOf(
            Color(0xFFE01B3C), Blood, Color(0xFF5E0A1C)),
            start = Offset(0f, 0f), end = Offset(700f, 220f))
        else Brush.linearGradient(listOf(
            Color(0xFF2A0E18), Color(0xFF171722), Color(0xFF0D0509)),
            start = Offset(0f, 0f), end = Offset(700f, 220f)))
        .border(1.dp, Blood.copy(alpha = 0.45f + glow * 0.5f), shape)
        .crow175Sheen(16, sheen, pressed || primary)
        .clickable(interactionSource = interaction,
            indication = null) { onClick() }
        .padding(horizontal = 10.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(26.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.28f))
                .border(1.dp, Color.White.copy(alpha = 0.35f),
                    CircleShape)
                .graphicsLayer {
                    rotationZ = if (pressed) -14f else 0f
                    scaleX = if (pressed) 1.18f else 1f
                    scaleY = if (pressed) 1.18f else 1f
                },
                contentAlignment = Alignment.Center) {
                Icon(icon, label, tint = Color.White,
                    modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(label, color = Color.White, fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/**
 * Ordered luxurious shell shared by every computer app: deep
 * blood-glass surface, medallion header with the app's own tint,
 * travelling sheen and a blood accent rule. Content (the app's
 * real functions) is untouched inside.
 */
@Composable
fun Crow178AppShell(app: DesktopApp,
                    content: @Composable () -> Unit) {
    val fx = rememberInfiniteTransition(label = "appShellFx")
    val sheen by fx.animateFloat(0f, 1f, infiniteRepeatable(
        tween(5400, easing = LinearEasing), RepeatMode.Restart),
        label = "sheen")
    Column(Modifier.fillMaxSize()
        .background(Brush.linearGradient(listOf(
            Color(0xFF1C0A12), Color(0xFF111118), Color(0xFF0D0509)),
            start = Offset(0f, 0f), end = Offset(700f, 1100f)))) {
        Row(Modifier.fillMaxWidth()
            .background(Brush.horizontalGradient(listOf(
                Color(0xFF2A0E18).copy(alpha = 0.92f),
                Color(0xFF171722).copy(alpha = 0.92f),
                Color(0xFF0D0509).copy(alpha = 0.92f))))
            .crow175Sheen(0, sheen, true)
            .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(38.dp)
                .shadow(8.dp, CircleShape,
                    ambientColor = Blood.copy(alpha = 0.55f),
                    spotColor = Blood.copy(alpha = 0.55f))
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    app.tint.copy(alpha = 0.95f),
                    Color(0xFF2A0E18), Color(0xFF12060D))))
                .border(1.5.dp, Blood.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(app.icon, app.label, tint = Color.White,
                    modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, color = Bone, fontSize = 17.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.height(3.dp))
                Box(Modifier.width(42.dp).height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(
                        Color(0xFFFF5C74), Blood, Color.Transparent))))
            }
            Box(Modifier.size(9.dp).clip(CircleShape)
                .background(Color(0xFF2ECC71))
                .border(1.dp, Color.White.copy(alpha = 0.35f),
                    CircleShape))
        }
        Box(Modifier.fillMaxWidth().height(1.dp)
            .background(Brush.horizontalGradient(listOf(
                Color.Transparent, Blood.copy(alpha = 0.7f),
                Color.Transparent))))
        Box(Modifier.fillMaxSize()) { content() }
    }
}
