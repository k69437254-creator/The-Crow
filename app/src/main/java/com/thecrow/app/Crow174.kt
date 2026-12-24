package com.thecrow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider

/**
 * 1.74: luxury settings appearance (آرام's direct order) —
 * blood-glass gradient cards, glowing borders, crow hero header,
 * consistent with the crow design. Appearance only: every section,
 * field and function stays exactly as it was.
 */

/** Card corner radius shared by every settings card. */
const val CROW174_CARD_RADIUS_DP = 24

/** Border glow: brighter while a card is open, calm while folded. */
fun crow174BorderAlpha(expanded: Boolean): Float =
    if (expanded) 0.85f else 0.38f

/** Icon-ring glow follows the same rule. */
fun crow174RingAlpha(expanded: Boolean): Float =
    if (expanded) 0.95f else 0.55f

/** Deep blood-glass gradient for a settings card body. */
fun crow174CardBrush(expanded: Boolean): Brush = Brush.linearGradient(
    colors = if (expanded) listOf(
        Color(0xFF2A0E18), Color(0xFF171722), Color(0xFF12060D))
    else listOf(
        Color(0xFF1C1C26), Color(0xFF111118), Color(0xFF0D0509)),
    start = Offset(0f, 0f), end = Offset(900f, 900f))

/** Icon medallion gradient (blood core fading to near-black). */
fun crow174MedallionBrush(): Brush = Brush.radialGradient(
    colors = listOf(Color(0xFF5E0A1C), Color(0xFF2A0E18),
        Color(0xFF12060D)))

/** Hero header: crow avatar, title and the encrypted-on-device line. */
@Composable
fun Crow174SettingsHero(back: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(26.dp),
                ambientColor = Blood.copy(alpha = 0.45f),
                spotColor = Blood.copy(alpha = 0.45f))
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(
                colors = listOf(Color(0xFF3D0714), Color(0xFF1A1A26),
                    Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(1000f, 700f)))
            .border(1.dp, Blood.copy(alpha = 0.65f),
                RoundedCornerShape(26.dp))
            // 1.80: double luxury frame on the hero too.
            .crow180LuxuryFrame(26)
            .padding(horizontal = 16.dp, vertical = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).clip(CircleShape)
                    .background(Color(0xFF12060D).copy(alpha = 0.75f))
                    .border(1.dp, Blood.copy(alpha = 0.55f), CircleShape)
                    .clickable { back() },
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "رجوع",
                        tint = Bone, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("إعدادات الغراب", color = Bone, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, null,
                            tint = Color(0xFFE8A0B0),
                            modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("اضغط أي قسم لفتحه وطيّه. كل شيء يُحفظ " +
                            "مشفراً على جهازك فقط.",
                            color = Dim, fontSize = 12.5.sp,
                            lineHeight = 17.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(Modifier.shadow(10.dp, CircleShape,
                    ambientColor = Blood.copy(alpha = 0.7f),
                    spotColor = Blood.copy(alpha = 0.7f))
                    .clip(CircleShape)
                    .border(1.5.dp, Blood.copy(alpha = 0.8f),
                        CircleShape)) {
                    CrowAvatar(58)
                }
            }
        }
    }
}

/** Luxury status banner for save/test notes inside settings. */
@Composable
fun Crow174NoteBanner(note: String) {
    if (note.isBlank()) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.horizontalGradient(
                listOf(Color(0xFF2A0E18), Color(0xFF171722))))
            .border(1.dp, Blood.copy(alpha = 0.6f),
                RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(note, color = Bone, fontSize = 13.sp,
                lineHeight = 18.sp)
        }
    }
}
