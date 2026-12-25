package com.thecrow.app

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

// Crow Agent 1.94.0 — آرام's batch of five (2026-12-25):
// luxurious settings descriptions with no instructions, no black
// band around the composer (chat backdrop flows to the bottom,
// composer's own dark belly kept, bar a little smaller), slimmer
// Settings/My Computer bars, app builds survive a DNS/network
// failure by retrying and resuming when the network returns
// instead of delivering a ZIP substitute, and chat bubble frames
// stay still (settings cards keep their travelling line).

const val CROW194_BATCH = true

/* -------- 1: luxurious descriptions, no instructions -------- */

/** One evocative line per settings slot — what it IS, never how
 *  to use it. No imperatives, no steps, no warnings. */
val CROW194_SETTINGS_DESCRIPTIONS = mapOf(
    "Identity" to "حضورك الثابت في ذاكرة الغراب وندائه",
    "Crow Mind" to "قلب الغراب النابض بالتفكير والتنفيذ",
    "Vision" to "عين الغراب التي تقرأ الصور وتفهمها",
    "GitHub Link" to "جسر الغراب إلى مستودعاتك وبنائها",
    "Consent" to "حدود ثقتك ومساحة مبادرة الغراب",
    "Agent Phone" to "رقمك المحفوظ بهدوء لعبور بوابات الدخول",
    "Crow Mail" to "بريد الغراب الخاص، مختوم ومشفر",
    "Social Tokens" to "مفاتيح منصاتك في خزنة مشفرة صامتة",
    "Device Files" to "ركن واحد من جهازك يراه الغراب وحده",
    "Model Keys" to "أصوات النماذج الأخرى في متناول الغراب",
    "Media Key" to "لمسة أسرع وأثبت لصناعة الصور والفيديو",
    "Local Log" to "أثر آخر عثرة، محفوظ على جهازك فقط",
    "Crow Skills" to "حرفة الغراب المتراكمة وخبرته الحية")

fun crow194SettingsDescription(title: String): String =
    CROW194_SETTINGS_DESCRIPTIONS[title] ?: ""

/** Instruction words that must never appear in a description. */
val CROW194_INSTRUCTION_WORDS = listOf(
    "اضغط", "اربط", "اختر", "اترك", "ضع ", "الصق", "فعّل",
    "أدخل", "اكتب", "ثبّت", "افتح", "جرّب", "تأكد", "يجب",
    "لازم", "حتى ", "بنفسك", "يدك", "أبداً", "فقط")

fun crow194DescriptionIsLuxury(text: String): Boolean =
    text.isNotBlank() && text.length in 12..64 &&
        CROW194_INSTRUCTION_WORDS.none { text.contains(it) }

/* -------- 2+3: slimmer chrome, chat flows to the bottom -------- */

/** Composer outer padding (was 8 all round): a little smaller. */
const val CROW194_COMPOSER_OUTER_H_DP = 8
const val CROW194_COMPOSER_OUTER_V_DP = 4
const val CROW194_COMPOSER_INNER_DP = 4
const val CROW194_COMPOSER_FIELD_MIN_DP = 48
const val CROW194_SEND_BUTTON_DP = 46

/** Settings/My Computer bars: slim luxurious strip (was 11dp
 *  vertical padding, 34dp medallion, 14.5sp label). */
const val CROW194_HEADER_BAR_V_DP = 7
const val CROW194_HEADER_BAR_MEDALLION_DP = 28
const val CROW194_HEADER_BAR_ART_DP = 25
const val CROW194_HEADER_BAR_LABEL_SP = 13.5f

/** The chat backdrop flows behind the composer: no black band. */
const val CROW194_BACKDROP_BEHIND_COMPOSER = true
/** The composer's own dark belly stays exactly as آرام asked. */
const val CROW194_COMPOSER_BELLY_DARK = true

/* -------- 5: bubble frames stay still -------- */

/** Chat bubble frame: the same blood gradient, fixed — آرام:
 *  «لا تجعل قالب الرسائل يدور». Settings cards keep the
 *  travelling line of 1.93 untouched. */
const val CROW194_BUBBLE_BORDER_STATIC = true
const val CROW194_SETTINGS_BORDER_TRAVELLING = true

fun crow194StaticBubbleBorder(radiusDp: Int): Modifier =
    Modifier.drawWithContent {
        drawContent()
        drawRoundRect(
            brush = Brush.linearGradient(listOf(
                Blood.copy(alpha = 0.55f),
                Color(0xFFFF1F3D).copy(alpha = 0.80f),
                Color(0xFF8F0A24).copy(alpha = 0.55f))),
            cornerRadius = CornerRadius(
                radiusDp.dp.toPx(), radiusDp.dp.toPx()),
            style = Stroke(width = 1.2.dp.toPx()))
    }

/* -------- 4: builds survive DNS/network failure -------- */

/** آرام's live case: build_android_app died on «Unable to
 *  resolve host api.github.com» and a ZIP was delivered instead
 *  of a built app. A transient network failure is never a
 *  delivery: retry in the same build, then checkpoint and
 *  resume when the network returns. General for every app
 *  request and every transient cause, not only DNS. */
fun crow194IsTransientBuildError(e: Throwable): Boolean =
    isTransientNetworkError(e)

/** In-build retry waits before checkpointing (ms). */
val CROW194_BUILD_RETRY_DELAYS_MS =
    listOf(5_000L, 15_000L, 30_000L, 60_000L)

/** Durable pending-build checkpoint text: the exact request,
 *  resumed as the same task in the same repo, no substitute. */
fun crow194PendingBuildText(appName: String, feature: String): String =
    "بناء تطبيق «$appName»: $feature — انقطع الاتصال أثناء " +
        "البناء، استأنف build_android_app بنفس الطلب وبنفس " +
        "مستودع المهمة حتى ينجح البناء ويسلّم APK فعلياً؛ " +
        "ممنوع تسليم ZIP أو أي بديل عن التطبيق المبني."

/** Honest result while waiting for the network. Carries the
 *  auto-resume marker the task registry already honours, and
 *  never claims a substitute was delivered. */
fun crow194BuildWaitingText(appName: String): String =
    "انقطع الاتصال أثناء بناء تطبيق «$appName» يا آرام " +
        "(تعذّر الوصول إلى GitHub)، فحفظت البناء نقطةَ " +
        "استئناف وسأستأنفها تلقائياً عند رجوع الشبكة بنفس " +
        "المستودع حتى ينجح ويسلّم APK فعلياً. لم أسلّم ZIP " +
        "ولا أي بديل عن التطبيق."

/** Resume gate: network back, a pending build exists, agent
 *  idle, no stop latch, and this checkpoint not already tried. */
fun crow194ShouldResumeBuild(online: Boolean, pending: String,
                             busy: Boolean, stopLatched: Boolean,
                             checkpointAt: Long,
                             lastTriedAt: Long): Boolean =
    online && pending.isNotBlank() && !busy && !stopLatched &&
        checkpointAt > 0 && checkpointAt != lastTriedAt

/** A ZIP is a delivery only when GitHub was never linked —
 *  never as a substitute for a network failure. */
fun crow194ZipIsDelivery(githubLinked: Boolean,
                         transientFailure: Boolean): Boolean =
    !githubLinked && !transientFailure
