package com.thecrow.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Crow Agent 1.95.0 — آرام's batch of six (2026-12-25):
// 1-4 Crow Mail / Agent Phone / Consent / GitHub Link cards
//     rearranged luxuriously (GitHub's manual alternative
//     impressive, professional token entry with paste).
// 5   Reaction badge moves WITH its message while swiping
//     (it sat outside the bubble's swipe offset).
// 6   Anti-hallucination gate: a success claim («البناء أخضر
//     والتطبيق جاهز») needs tool evidence matching the pinned
//     goal; a failure anywhere after voids it, and he fixes it
//     in the same repo instead of claiming. General, every task.

const val CROW195_BATCH = true

/* ---------------- luxury settings panels (items 1-4) ---------------- */

/** Blood-glass inner panel: gradient, travelling sheen line on
 *  top, double frame, soft blood shadow. Appearance only. */
@Composable
fun Crow195LuxuryPanel(title: String, chip: String = "",
                       chipOn: Boolean = true,
                       content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val sheen = rememberInfiniteTransition(label = "panel195")
    val phase by sheen.animateFloat(0f, 1f,
        infiniteRepeatable(tween(2600, easing = LinearEasing),
            RepeatMode.Restart), label = "sheen195")
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp)
        .shadow(10.dp, shape, ambientColor = Blood.copy(alpha = 0.35f),
            spotColor = Blood.copy(alpha = 0.35f))
        .clip(shape)
        .background(Brush.linearGradient(listOf(
            Color(0xFF2A0812), Color(0xFF16161F),
            Color(0xFF0C0509)),
            start = Offset(0f, 0f), end = Offset(650f, 420f)))
        .border(1.dp, Brush.linearGradient(listOf(
            Color(0xFFFF5C74).copy(alpha = 0.75f),
            Blood.copy(alpha = 0.45f),
            Color(0xFF3D0A18))), shape)
        .padding(horizontal = 14.dp, vertical = 13.dp)) {
        Row(Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFFF8FA3), Blood,
                    Color(0xFF5E0A1C)))))
            Spacer(Modifier.width(8.dp))
            Text(title, color = Bone, fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f))
            if (chip.isNotBlank()) {
                val chipColor by animateColorAsState(
                    if (chipOn) Color(0xFF2ECC71)
                    else Color(0xFF8A8496), tween(350),
                    label = "chip195")
                Row(Modifier.clip(RoundedCornerShape(50))
                    .background(chipColor.copy(alpha = 0.14f))
                    .border(1.dp, chipColor.copy(alpha = 0.55f),
                        RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, null, tint = chipColor,
                        modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(chip, color = chipColor, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // 1.99.71 heaviness root: phase was read in
        // composition, so every luxury panel (23
        // connectors) recomposed ~60x/sec. Same sheen,
        // read in the draw phase only — zero recompose.
        Box(Modifier.fillMaxWidth().height(2.dp)
            .clip(RoundedCornerShape(2.dp))
            .drawWithContent {
                drawRect(Brush.horizontalGradient(listOf(
                    Color.Transparent,
                    Color(0xFFFF5C74).copy(
                        alpha = 0.25f + 0.65f * phase),
                    Blood.copy(
                        alpha = 0.9f - 0.55f * phase),
                    Color.Transparent)))
                drawContent()
            })
        Spacer(Modifier.height(11.dp))
        content()
    }
}

/** Primary luxury action: blood gradient pill with glow. */
@Composable
fun Crow195LuxuryButton(text: String, modifier: Modifier = Modifier,
                        enabled: Boolean = true,
                        onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled,
        modifier = modifier.height(52.dp)
            .shadow(if (enabled) 10.dp else 0.dp,
                RoundedCornerShape(26.dp),
                ambientColor = Blood.copy(alpha = 0.55f),
                spotColor = Blood.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(26.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = Color.White,
            disabledContainerColor = Color(0xFF2A2A32),
            disabledContentColor = Dim),
        contentPadding = androidx.compose.foundation.layout
            .PaddingValues(0.dp)) {
        Box(Modifier.fillMaxWidth().height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) Brush.horizontalGradient(
                listOf(Color(0xFFE01B3C), Blood,
                    Color(0xFF7A0C22)))
                else Brush.horizontalGradient(listOf(
                    Color(0xFF2A2A32), Color(0xFF2A2A32)))),
            contentAlignment = Alignment.Center) {
            Text(text, color = Color.White, fontSize = 15.sp,
                fontWeight = FontWeight.Bold)
        }
    }
}

/** Secondary luxury action: dark glass, blood rim. */
@Composable
fun Crow195GhostButton(text: String, modifier: Modifier = Modifier,
                       enabled: Boolean = true,
                       onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = RoundedCornerShape(26.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp,
            Blood.copy(alpha = 0.65f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF160A10).copy(alpha = 0.85f),
            contentColor = Color(0xFFFF8FA3))) {
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}

/** Consent switch row (item 3): animated blood track, glowing
 *  thumb, state chip — same stored values, appearance only. */
@Composable
fun Crow195ConsentRow(title: String, desc: String, checked: Boolean,
                      onChange: (Boolean) -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    val rim by animateColorAsState(
        if (checked) Blood.copy(alpha = 0.85f)
        else Color(0xFF33333F), tween(400), label = "rim195")
    val thumbX by animateDpAsState(if (checked) 30.dp else 4.dp,
        tween(320), label = "thumb195")
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp)
        .shadow(if (checked) 9.dp else 3.dp, shape,
            ambientColor = Blood.copy(alpha = 0.4f),
            spotColor = Blood.copy(alpha = 0.4f))
        .clip(shape)
        .background(Brush.linearGradient(listOf(
            if (checked) Color(0xFF2E0813) else Color(0xFF14141D),
            Color(0xFF0C0509)),
            start = Offset(0f, 0f), end = Offset(600f, 300f)))
        .border(1.dp, rim, shape)
        .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Bone, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                val stateColor = if (checked) Color(0xFF2ECC71)
                    else Color(0xFF8A8496)
                Row(Modifier.clip(RoundedCornerShape(50))
                    .background(stateColor.copy(alpha = 0.14f))
                    .border(1.dp, stateColor.copy(alpha = 0.5f),
                        RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (checked) {
                        Icon(Icons.Filled.CheckCircle, null,
                            tint = stateColor,
                            modifier = Modifier.size(11.dp))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(if (checked) "مفعّلة" else "معطّلة",
                        color = stateColor, fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(5.dp))
            Text(desc, color = Dim, fontSize = 12.sp,
                lineHeight = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.width(62.dp).height(36.dp)
            .clip(RoundedCornerShape(50))
            .background(if (checked) Brush.horizontalGradient(
                listOf(Color(0xFFE01B3C), Blood,
                    Color(0xFF7A0C22)))
                else Brush.horizontalGradient(listOf(
                    Color(0xFF2A2A32), Color(0xFF1C1C24))))
            .border(1.dp, rim, RoundedCornerShape(50))
            .clickable { onChange(!checked) }) {
            Box(Modifier.offset(x = thumbX, y = 4.dp).size(28.dp)
                .shadow(6.dp, CircleShape,
                    ambientColor = Blood.copy(alpha = 0.6f),
                    spotColor = Blood.copy(alpha = 0.6f))
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color.White, Color(0xFFF2D8DE),
                    Color(0xFFC9A7B0))))
                .border(1.dp, Color.White.copy(alpha = 0.5f),
                    CircleShape))
        }
    }
}

/** Manual GitHub token entry (item 4): impressive panel, three
 *  numbered steps, paste-from-clipboard professional entry. */
@Composable
fun Crow195ManualTokenSteps() {
    val steps = listOf(
        "يُنشأ رمز وصول من إعدادات GitHub بصلاحية المستودعات",
        "يُلصق الرمز في الحقل أدناه بضغطة واحدة",
        "يُحفظ مشفراً ويُختبر الاتصال فوراً")
    Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        steps.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().padding(bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(26.dp).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(
                        Color(0xFFFF5C74), Blood,
                        Color(0xFF5E0A1C))))
                    .border(1.dp,
                        Color.White.copy(alpha = 0.35f),
                        CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(9.dp))
                Text(s, color = Bone, fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Paste affordance for the token field. */
@Composable
fun Crow195PasteButton(onPaste: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50))
        .background(Blood.copy(alpha = 0.18f))
        .border(1.dp, Blood.copy(alpha = 0.6f),
            RoundedCornerShape(50))
        .clickable { onPaste() }
        .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.ContentPaste, null,
            tint = Color(0xFFFF8FA3),
            modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text("لصق من الحافظة", color = Color(0xFFFF8FA3),
            fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/* ---------------- reaction moves with message (item 5) ---------------- */

/** Badge x-offset while swiping: the bubble's own swipe offset
 *  plus its resting -8dp overlap, so badge and message travel
 *  together (آرام's video: badge stayed fixed). Pure. */
fun crow195ReactionOffsetDp(swipeDp: Float): Float = swipeDp - 8f

/* ---------------- anti-hallucination gate (item 6) ---------------- */

/** Success-claim wording, the whole class — آرام's live case
 *  «البناء أخضر والتطبيق جاهز» matched none of the old
 *  completion words, so the lie sailed through. Pure. */
fun crow195ClaimsSuccess(text: String): Boolean {
    val t = text.lowercase()
    if (listOf("ما نجح", "لم ينجح", "مو جاهز", "ليس جاهز",
            "ما خلصت", "بعد ما خلصت", "لم أنته", "ما كملت",
            "بعدني", "ما زلت", "لسا", "فشل", "failed",
            "not done", "not ready", "not finished")
            .any { t.contains(it) }) return false
    return listOf("البناء أخضر", "البناء اخضر", "بناء أخضر",
        "بناء اخضر", "أخضر", "اخضر", "جاهز", "تم بنجاح",
        "نجح البناء", "نجح", "ناجح", "اكتمل", "خلصت",
        "أنجزت", "انجزت", "انتهيت", "خلصنا", "رفعته",
        "أنشأت المستودع", "انشأت المستودع", "صنعت التطبيق",
        "بنيت التطبيق", "رابط التطبيق", "success",
        "succeeded", "completed", "finished", "ready",
        "build passed", "green").any { t.contains(it) }
}

/** Failure markers anywhere in the evidence void a success
 *  claim unless a later success supersedes them. Pure. */
fun crow195EvidenceFailed(evidence: List<String>): Boolean {
    val joined = evidence.joinToString("\n").lowercase()
    val failAt = listOf("حالة=failed", "حالة=blocked",
        "حالة=cancelled", "repository creation failed",
        "إنشاء مستودع فشل", "انشاء مستودع فشل",
        "فشل إنشاء", "فشل انشاء", "http 422", "http 403",
        "http 404", "http 500", "build failed",
        "فشل البناء", "البناء فشل")
        .map { joined.lastIndexOf(it) }.maxOrNull() ?: -1
    if (failAt < 0) return false
    val okAt = listOf("حالة=succeeded", "conclusion: success",
        "conclusion\":\"success", "status success",
        "نجح البناء", "البناء نجح", "build succeeded")
        .map { joined.lastIndexOf(it) }.maxOrNull() ?: -1
    return failAt > okAt
}

/** Literal build-success proof: a success conclusion, not the
 *  mere co-occurrence of «build» and «success» anywhere. Pure. */
fun crow195HasBuildProof(evidence: List<String>): Boolean {
    val e = evidence.joinToString("\n").lowercase()
    return listOf("conclusion: success",
        "conclusion\":\"success", "conclusion: \"success\"",
        "status success", "حالة=succeeded",
        "نجح البناء", "البناء نجح", "build succeeded",
        "completed/success").any { e.contains(it) } &&
        !crow195EvidenceFailed(evidence)
}

/** Repo/app delivery proof: a real repo URL or creation result
 *  in evidence, never a ZIP fallback dressed as delivery. Pure. */
fun crow195HasDeliveryProof(evidence: List<String>): Boolean {
    val e = evidence.joinToString("\n").lowercase()
    val repoProof = Regex(
        "github\\.com/[a-z0-9_.-]+/[a-z0-9_.-]+")
        .containsMatchIn(e) ||
        e.contains("html_url") ||
        e.contains("أُنشئ المستودع") ||
        e.contains("انشئ المستودع")
    return repoProof && !crow195EvidenceFailed(evidence)
}

/**
 * Why this success claim may not be delivered, or null when it
 * may. General for every task: claim + pinned goal need tool
 * evidence matching that goal; failure evidence voids it and
 * he must fix it in the same repo, never claim. Pure.
 */
fun crow195SuccessClaimIssue(text: String,
                             evidence: List<String>,
                             goal: String,
                             needsTools: Boolean,
                             explicitExecute: Boolean): String? {
    if (!needsTools && !explicitExecute) return null
    if (!crow195ClaimsSuccess(text)) return null
    if (crow160AsksRealBlocker(text)) return null
    val goalApp = crow187IsAppOrder(goal, "") ||
        listOf("تطبيق", "مستودع", "بناء", "app", "repo",
            "build").any { goal.lowercase().contains(it) }
    if (evidence.isEmpty())
        return "ادعيتَ النجاح/الجاهزية بلا أي نتيجة أداة بهذه " +
            "المهمة — هذا هلوسة ممنوعة. نفّذ هدف آرام الأصلي " +
            "«${goal.take(160)}» بأدوات حقيقية خطوة خطوة حسب " +
            "خطتك المقفلة، ولا ترجع قبل دليل مطابق للهدف."
    if (crow195EvidenceFailed(evidence))
        return "عندك نتيجة أداة فاشلة (فشل إنشاء/بناء أو HTTP " +
            "خطأ) ومع ذلك ادعيتَ النجاح — كذب ممنوع. أخبر آرام " +
            "بالفشل وسببه، وأصلحه بنفسك الآن في المستودع نفسه " +
            "المثبت بخطتك، وأعد المحاولة حتى دليل نجاح حقيقي، " +
            "ولا تسلّم ZIP أو بديلاً بدل الهدف."
    if (goalApp && !crow195HasBuildProof(evidence) &&
        !crow195HasDeliveryProof(evidence))
        return "ادعيتَ بناءً أخضر/تطبيقاً جاهزاً بلا دليل بناء " +
            "ناجح حرفي ولا رابط مستودع حقيقي من أداة — ممنوع. " +
            "أكمل خطتك المقفلة بنفس المستودع: ارفع، راقب " +
            "البناء حتى نجاحه الحرفي، أصلح فشله بنفسك، وارجع " +
            "بالدليل فقط."
    if (goalApp && text.lowercase().let {
            it.contains("أخضر") || it.contains("اخضر") ||
            it.contains("green") || it.contains("نجح البناء") } &&
        !crow195HasBuildProof(evidence))
        return "قلتَ البناء أخضر بلا دليل نجاح بناء حرفي من " +
            "أداة — ممنوع. افحص البناء فعلياً في المستودع " +
            "نفسه، أصلح فشله إن وجد، ولا تقل أخضر قبل الدليل."
    return null
}

/** Honest replacement after forcing: failure named, task open. */
fun crow195HonestFailure(): String =
    "أصحّح كلامي بصدق يا سيدي: ما عندي دليل أداة يثبت نجاح " +
        "هذه المهمة، فما أدّعيه. المهمة ما زالت مفتوحة عندي " +
        "بخطتها المقفلة وسأصلح سبب الفشل بنفسي في المستودع " +
        "نفسه وأرجع لك بالدليل الحقيقي."
