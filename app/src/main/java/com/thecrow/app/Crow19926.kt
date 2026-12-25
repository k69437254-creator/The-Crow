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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay

// 1.99.26 (آرام): the guardian conversation is its OWN
// section — tapping Crow Guardian opens it full-screen like
// a real chat section, phone back returns to the main
// section. It carries the same down button as the main chat
// in a grey gradient, visual effects in the crow's style,
// the brain emblem pulses green with a neural effect while
// the guardian conversation runs, and every guardian reply
// raises a small luxurious unread badge over the emblem
// that vanishes when opened. Gemini HTTP 503 (overloaded)
// is retried with backoff across models/endpoints instead
// of dying on the first refusal — and every other guardian
// problem found with it is fixed in the same batch.

const val CROW19926_BATCH = true
const val CROW19926_GUARDIAN_SCREEN = "guardian"

/* -------- transient failure retry (the 503 root) -------- */

/** Codes that mean "try again", never "give up": overload,
 *  rate limit, gateway and timeout class. Pure. */
fun crow19926IsTransient(code: Int): Boolean =
    code in listOf(408, 425, 429, 500, 502, 503, 504)

/** Auth refusals mean the key itself is wrong — retrying the
 *  same key is pointless, re-detect instead. Pure. */
fun crow19926IsAuthRefusal(code: Int): Boolean =
    code == 401 || code == 403

/** Backoff before retry round [round] (1-based): grows,
 *  longer for 429, capped so the repair loop never stalls
 *  forever. Pure. */
fun crow19926RetryDelayMs(round: Int, code: Int): Long {
    val base = when (round) {
        1 -> 2_000L
        2 -> 6_000L
        3 -> 15_000L
        else -> 30_000L
    }
    return if (code == 429) base * 2 else base
}

/** Rounds of the whole model/endpoint walk before honestly
 *  reporting failure. Pure. */
fun crow19926MaxRounds(): Int = 4

/* -------- unread guardian replies -------- */

/** Guardian replies newer than what آرام last saw. Pure. */
fun crow19926UnreadCount(messages: List<Crow19915Message>,
        lastSeenTs: Long): Int =
    messages.count { it.role == "guardian" &&
        it.ts > lastSeenTs }

/** Luxurious small badge text. Pure. */
fun crow19926BadgeText(unread: Int): String = when {
    unread <= 0 -> ""
    unread > 9 -> "9+"
    else -> "$unread"
}

/** Live guardian state the header emblem reads: waiting
 *  (green neural pulse) + unread replies (badge). */
object Crow19926GuardianState {
    val waiting = mutableStateOf(false)
    val unread = mutableStateOf(0)
    @Volatile var screenOpen: Boolean = false

    /** Recompute unread from the real chat file. First run
     *  after the update baselines to the latest reply so old
     *  already-seen replies never flood the badge. */
    fun refresh(store: CrowStore) {
        val messages = crow19915LoadMessages(store, 200)
        if (!store.guardianSeenInit) {
            store.guardianLastSeenTs =
                messages.filter { it.role == "guardian" }
                    .maxOfOrNull { it.ts } ?: 0L
            store.guardianSeenInit = true
        }
        unread.value = if (screenOpen) 0 else
            crow19926UnreadCount(messages,
                store.guardianLastSeenTs)
    }

    /** A real guardian reply just landed. */
    fun onReply(store: CrowStore) {
        if (screenOpen) markSeen(store) else refresh(store)
    }

    /** آرام opened the guardian section: badge vanishes. */
    fun markSeen(store: CrowStore) {
        val latest = crow19915LoadMessages(store, 200)
            .filter { it.role == "guardian" }
            .maxOfOrNull { it.ts } ?: 0L
        if (latest > store.guardianLastSeenTs)
            store.guardianLastSeenTs = latest
        store.guardianSeenInit = true
        unread.value = 0
    }
}

fun crow19926PromptNote(): String =
    "\nقاعدة 1.99.26 الملزمة من آرام: محادثة راعي الغراب " +
    "قسم خاص لوحدها تُفتح بالضغط على Crow Guardian ويرجع " +
    "منها بزر رجوع الهاتف، وفيها زر النزول الرمادي " +
    "ومؤثرات بصرية بستايل الغراب؛ أثناء المحادثة ينبض " +
    "رمز الدماغ أخضر بتأثير عصبي، وكل رد من الراعي يظهر " +
    "رقم إشعار صغير فوقه لغير المفتوح ويختفي عند الفتح. " +
    "رفض Gemini العابر مثل HTTP 503 يُعاد بمحاولات " +
    "متصاعدة عبر النماذج والنقاط حتى يرد فعلاً، ولا " +
    "يُعلن فشل الراعي من أول رفض عابر. مدمج حتمياً.\n"

/* -------- grey down button, same as the main chat -------- */

/** The main chat's down button in a grey gradient — same
 *  size, ring, badge and glide, guardian colours. */
@Composable
fun Crow19926GreyDownButton(visible: Boolean, unseen: Int,
        modifier: Modifier = Modifier, onClick: () -> Unit) {
    if (!visible) return
    Box(modifier, contentAlignment = Alignment.TopEnd) {
        Box(Modifier.size(52.dp)
            .shadow(14.dp, CircleShape,
                ambientColor = Color(0xFF9A9AA5),
                spotColor = Color(0xFF9A9AA5))
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(
                Color(0xFFC9C9D4), Color(0xFF7A7A86),
                Color(0xFF2E2E36))))
            .border(1.5.dp,
                Color(0xFFD8D8E2).copy(alpha = 0.8f),
                CircleShape),
            contentAlignment = Alignment.Center) {
            IconButton(onClick = onClick,
                modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.KeyboardArrowDown,
                    if (unseen > 0)
                        "رسائل حديثة — انزل للأسفل"
                    else "انزل لآخر المحادثة",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp))
            }
        }
        if (unseen > 0) Box(
            Modifier.offset(x = 7.dp, y = (-7).dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF101014))
                .border(1.dp, Color(0xFFC9C9D4), CircleShape)
                .padding(horizontal = 6.dp, vertical = 1.dp)) {
            Text(crow19926BadgeText(unseen),
                color = Color(0xFFE8E8F0), fontSize = 10.sp,
                fontWeight = FontWeight.Bold)
        }
    }
}

/* -------- visual effects in the crow's style -------- */

/** Drifting grey mist, rising blood sparks and a breathing
 *  crimson vignette over the guardian background — the
 *  crow's horror identity, guardian-grey. */
@Composable
fun Crow19926GuardianEffects() {
    val transition = rememberInfiniteTransition(
        label = "crow19926fx")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(9000, easing = LinearEasing),
            RepeatMode.Restart), label = "crow19926phase")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        // drifting mist banks
        repeat(5) { i ->
            val drift = ((phase + i * 0.21f) % 1f)
            val cx = w * (drift * 1.3f - 0.15f)
            val cy = h * (0.14f + i * 0.19f)
            drawCircle(
                Brush.radialGradient(listOf(
                    Color(0xFF9A9AA5).copy(alpha = 0.10f),
                    Color.Transparent)),
                w * 0.42f, Offset(cx, cy))
        }
        // rising blood sparks, fading as they climb
        repeat(26) { i ->
            val seed = (i * 37 % 100) / 100f
            val rise = (phase * (0.6f + seed * 0.7f) +
                seed) % 1f
            val x = w * ((seed * 1.7f) % 1f) +
                w * 0.02f * sin(2.0 * PI *
                    (phase + seed)).toFloat()
            val y = h * (1f - rise)
            val alpha = (1f - rise) * 0.55f
            drawCircle(
                Color(0xFFFF2A4D).copy(alpha = alpha),
                1.6f + seed * 2.6f, Offset(x, y))
        }
        // breathing crimson vignette at the edges
        val breathe = 0.10f + 0.05f *
            sin(2.0 * PI * phase).toFloat()
        drawRect(Brush.verticalGradient(listOf(
            Color(0xFF5E0A1C).copy(alpha = breathe),
            Color.Transparent, Color.Transparent,
            Color(0xFF5E0A1C).copy(alpha = breathe + 0.06f))))
    }
}

/* -------- the guardian's own section -------- */

/** Full-screen guardian section: his picture, the luxurious
 *  description, the real conversation over his background
 *  with effects and the grey down button. Phone back (and
 *  the header back arrow) returns to the main section.
 *  Read-only — only the crow talks here. */
@Composable
fun Crow19926GuardianScreen(store: CrowStore,
        onBack: () -> Unit) {
    LaunchedEffect(Unit) {
        Crow19926GuardianState.screenOpen = true
        Crow19926GuardianState.markSeen(store)
    }
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            Crow19926GuardianState.screenOpen = false
            Crow19926GuardianState.markSeen(store)
        }
    }
    // While open, new replies are seen at once — no badge.
    LaunchedEffect(Unit) {
        while (true) {
            delay(2000)
            Crow19926GuardianState.markSeen(store)
        }
    }
    val waiting = Crow19926GuardianState.waiting.value
    Column(Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(
            Color(0xFF141419), Color(0xFF0D0509),
            Color(0xFF0A0A0E))))) {
        Row(Modifier.fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFF2E2E36), Color(0xFF141419))))
                .border(1.dp,
                    Color(0xFF9A9AA5).copy(alpha = 0.6f),
                    CircleShape)
                .clickable { onBack() },
                contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack,
                    "رجوع", tint = Color(0xFFD8D8E2),
                    modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(10.dp))
            Crow19920GuardianPicture(46)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(CROW19915_GUARDIAN_TITLE,
                    color = Bone, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold)
                if (waiting)
                    Crow19930GuardianStatusWord(
                        crow19921GuardianHeader(), 12)
                else Text(
                    if (crow19930ConversationClosed(store))
                        "محادثة مغلقة — اكتمل البناء بنجاح"
                    else CROW19920_GUARDIAN_DESCRIPTION,
                    color = Color(0xFFB8B2A8),
                    fontSize = 12.sp, maxLines = 1)
            }
            if (waiting) Box(Modifier.size(10.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFB9F5D2), Color(0xFF2ECC71),
                    Color(0xFF0E5C33))))
                .border(1.dp,
                    Color(0xFF2ECC71).copy(alpha = 0.8f),
                    CircleShape))
        }
        Box(Modifier.fillMaxWidth().height(1.dp)
            .background(Brush.horizontalGradient(listOf(
                Color.Transparent,
                Color(0xFF9A9AA5).copy(alpha = 0.55f),
                Blood.copy(alpha = 0.55f),
                Color.Transparent))))
        // 1.99.28: fully open, edge to edge.
        Box(Modifier.fillMaxSize()) {
            Crow19920GuardianConversation(store,
                fullScreen = true)
        }
    }
}
