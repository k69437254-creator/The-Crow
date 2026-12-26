package com.thecrow.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PushPin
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

// Crow Agent 1.96.0 — آرام 2026-12-25 (voice + screenshots):
// 1) «قم بصنع تطبيق أحلام فخم» got clarifying questions, then
//    the build failed after ONE self-repair attempt. Root:
//    «قم/بصنع» matched no creation verb and no resume verb, so
//    a stale stop latch (his «طفيه» for the VPN) swallowed the
//    new order into the model loop; and the repair loop broke
//    when the log patch came back empty. Fixed as a class:
//    every creation-verb form executes at once, an app order
//    is a new explicit order that clears the latch, questions
//    on an app order are replaced by running the build tool,
//    and build repair escalates strategies until green.
// 2) Proactive initiative: 8 times a day (was 2), quiet night
//    23:00-08:00 kept.
// 3) Hallucination forbidden outright: wider claim class,
//    evidence must match the pinned goal, clarifying-question
//    stalls on explicit orders forced into real execution.
// 4) Templates from luxurious repos: ranking rewards stars,
//    forks, design/UI topics and polished descriptions.
// 5) The eight remaining settings cards rearranged luxuriously
//    (Skills/Media Key/Model Keys/Device Files/Social Tokens/
//    Vision/Identity/Crow Mind) like the 1.95 four.
// 6) Pinned work plan (his voice spec): on an app order Crow
//    posts a numbered professional luxury plan, PINNED in the
//    chat like Telegram; steps 1 one repo, 2 build the app
//    files from ready repo templates, 3 verify it is
//    professional and luxurious, 4 push to GitHub, 5 send the
//    result and build completion. Each finished step replies
//    to that pinned plan message itself with ✓, what was done
//    and what remains — strict sequence, no deviation, and a
//    step is only checked on real tool evidence.

const val CROW196_BATCH = true

/** آرام: «خليها 8 مرات باليوم» — one shared daily cap. */
const val CROW196_PROACTIVE_DAILY = 8

/* ---------------- pinned work plan (item 6) ---------------- */

// 1.97: visible stages are professional and nominal only —
// no شرح/instruction markers (آرام). The true intent behind
// each stage is internal (crow197PlanInternalIntent).
val CROW196_PLAN_STEPS = CROW197_PLAN_STAGES

data class Crow196Plan(
    val id: String, val goal: String, val appName: String,
    val done: MutableList<Int> = mutableListOf(),
    val evidence: MutableMap<Int, String> = mutableMapOf(),
    // Evidence that arrived before its turn: held, never shown
    // out of sequence (strict order آرام demanded).
    val held: MutableMap<Int, String> = mutableMapOf(),
    var finished: Boolean = false,
    var failed: Boolean = false,
    // 1.99.55: generation identity — a stale build from a
    // cancelled plan can never mark the new plan's stages.
    var generation: Long = 0L,
    var repo: String = "",
    var status: String = "running") {

    /** Mark a step done on real evidence. Returns the steps
     *  newly checked IN SEQUENCE (held evidence flushes when
     *  its predecessors land); empty when held or duplicate. */
    fun complete(step: Int, proof: String): List<Int> {
        if (failed || status == "cancelled") return emptyList()
        if (step !in 1..CROW196_PLAN_STEPS.size) return emptyList()
        if (step in done) return emptyList()
        if (proof.isNotBlank()) held[step] = proof
        val newly = mutableListOf<Int>()
        while (true) {
            val next = (1..CROW196_PLAN_STEPS.size)
                .firstOrNull { it !in done } ?: break
            val p = held.remove(next) ?: break
            done += next
            evidence[next] = p
            newly += next
        }
        if (done.size == CROW196_PLAN_STEPS.size) {
            finished = true; status = "finished" }
        return newly
    }

    fun remaining(): List<Int> =
        (1..CROW196_PLAN_STEPS.size).filter { it !in done }

    fun toJson(): String = JSONObject()
        .put("id", id).put("goal", goal).put("appName", appName)
        .put("done", JSONArray(done))
        .put("evidence", JSONObject(evidence.mapKeys {
            it.key.toString() }))
        .put("held", JSONObject(held.mapKeys { it.key.toString() }))
        .put("finished", finished).put("failed", failed)
        .put("generation", generation).put("repo", repo)
        .put("status", status)
        .toString()

    companion object {
        fun fromJson(raw: String): Crow196Plan? = try {
            val o = JSONObject(raw)
            val plan = Crow196Plan(o.optString("id"),
                o.optString("goal"), o.optString("appName"))
            o.optJSONArray("done")?.let { a ->
                for (i in 0 until a.length()) plan.done += a.optInt(i) }
            o.optJSONObject("evidence")?.let { e ->
                e.keys().forEach { k ->
                    k.toIntOrNull()?.let { plan.evidence[it] =
                        e.optString(k) } } }
            o.optJSONObject("held")?.let { e ->
                e.keys().forEach { k ->
                    k.toIntOrNull()?.let { plan.held[it] =
                        e.optString(k) } } }
            plan.finished = o.optBoolean("finished")
            plan.failed = o.optBoolean("failed")
            plan.generation = o.optLong("generation")
            plan.repo = o.optString("repo")
            plan.status = o.optString("status", "running")
            if (plan.id.isBlank()) null else plan
        } catch (e: Throwable) { null }
    }
}

/** The pinned plan message: professional luxury template,
 *  numbered stages, ✓ per finished stage. No شرح markers —
 *  the intent behind it is understood internally (1.97). */
fun crow196PlanText(plan: Crow196Plan): String = buildString {
    append("📌 خطة العمل — ")
    append(plan.appName.ifBlank { "التطبيق" })
    append("\n")
    CROW196_PLAN_STEPS.forEachIndexed { i, step ->
        val n = i + 1
        append("\n")
        append(if (n in plan.done) "✓" else "○")
        append(" ").append(n).append(". ").append(step)
        plan.evidence[n]?.takeIf { it.isNotBlank() }?.let {
            append("\n   — ").append(it.take(220)) }
    }
    val left = plan.remaining()
    append("\n\n")
    append(if (plan.finished) "✓ اكتملت جميع المراحل."
        else crow199RemainingText(left) + ".")
}

/** Reply to the pinned plan for one newly checked stage. */
fun crow196StepReply(plan: Crow196Plan, step: Int): String {
    val left = plan.remaining()
    return "✓ اكتملت المرحلة $step: " +
        CROW196_PLAN_STEPS[step - 1] + "." +
        (plan.evidence[step]?.takeIf { it.isNotBlank() }
            ?.let { "\n— " + it.take(300) } ?: "") +
        "\n" + crow199RemainingText(left) + "."
}

/**
 * Live plan bridge: the build tool reports real milestones,
 * the chat turns each into a reply on the pinned plan message.
 * Listener is registered by the chat screen; state persists in
 * the store so the pinned bar survives reopening.
 */
object Crow196PlanBridge {
    @Volatile var listener: ((Crow196Plan, List<Int>) -> Unit)? =
        null
    @Volatile var failListener: ((Crow196Plan, String) -> Unit)? =
        null
    @Volatile var activeGeneration: Long = 0L

    // Per-build token: beginBuild mints a token unique to
    // THIS build run; every report must present it. An old
    // build still running after a new plan is pinned holds
    // a superseded/cancelled token, so it can never mark,
    // fail, wait or bind the new plan — and isCancelled()
    // tells its repair loop to stop pushing. Token 0 is the
    // legacy tokenless call, accepted only when no build
    // has begun (never as a way around a live token).
    @Volatile private var activeToken: Long = 0L
    private val tokenSeq =
        java.util.concurrent.atomic.AtomicLong(
            System.nanoTime() and Long.MAX_VALUE)
    private val cancelledTokens = mutableSetOf<Long>()
    private val cancelledGenerations = mutableSetOf<Long>()

    fun beginBuild(store: CrowStore): Long {
        val plan = store.plan196
        var generation = plan?.generation ?: 0L
        // A plan with no generation, or one whose generation
        // was cancelled with an older build, gets a fresh
        // identity for this build; the old build's token
        // stays cancelled either way.
        if (plan != null && (generation == 0L ||
                synchronized(cancelledGenerations) {
                    generation in cancelledGenerations })) {
            generation = System.currentTimeMillis()
            if (generation == activeGeneration) generation++
            plan.generation = generation
            store.plan196 = plan
        }
        activeGeneration = generation
        val token = tokenSeq.incrementAndGet()
        activeToken = token
        return token
    }

    /** Latch a cancelled plan/build: its token is dead, so
     *  the old repair loop stops and its reports are
     *  refused. generation 0 latches the active build. */
    fun cancelGeneration(generation: Long) {
        synchronized(cancelledGenerations) {
            if (generation != 0L)
                cancelledGenerations += generation
            else if (activeGeneration != 0L)
                cancelledGenerations += activeGeneration
        }
        if ((generation == 0L ||
                generation == activeGeneration) &&
                activeToken != 0L)
            synchronized(cancelledTokens) {
                cancelledTokens += activeToken }
    }

    /** True when this build was cancelled or superseded by
     *  a newer build — its loop must stop pushing. */
    fun isCancelled(token: Long): Boolean =
        token != 0L && (token != activeToken ||
            synchronized(cancelledTokens) {
                token in cancelledTokens })

    private fun current(store: CrowStore,
                        token: Long): Crow196Plan? {
        val plan = store.plan196 ?: return null
        if (plan.status == "cancelled") return null
        if (token == 0L) {
            // Legacy tokenless report: only with no live
            // build token to check against.
            if (activeToken != 0L) return null
            return plan
        }
        if (isCancelled(token)) return null
        // The plan pinned now must be the plan this build
        // began for — a newer plan (different generation,
        // or any plan when this build began planless) is
        // never this build's to mark.
        if (plan.generation != activeGeneration) return null
        if (synchronized(cancelledGenerations) {
                plan.generation != 0L &&
                    plan.generation in cancelledGenerations })
            return null
        return plan
    }

    fun stepDone(store: CrowStore, step: Int, proof: String,
                 token: Long = 0L) {
        val plan = current(store, token) ?: return
        if (plan.finished || plan.failed) return
        val newly = plan.complete(step, proof)
        store.plan196 = plan
        if (newly.isNotEmpty()) listener?.invoke(plan, newly)
    }

    fun failed(store: CrowStore, reason: String,
               token: Long = 0L) {
        val plan = current(store, token) ?: return
        if (plan.finished || plan.failed) return
        plan.failed = true; plan.status = "failed"
        store.plan196 = plan
        failListener?.invoke(plan, reason)
    }

    fun waiting(store: CrowStore, reason: String,
                token: Long = 0L) {
        val plan = current(store, token) ?: return
        if (plan.finished || plan.failed) return
        plan.status = "waiting"
        store.plan196 = plan
        failListener?.invoke(plan, reason)
    }

    fun bindRepo(store: CrowStore, repo: String,
                 token: Long = 0L) {
        val plan = current(store, token) ?: return
        plan.repo = repo; store.plan196 = plan
    }
}

/** Luxury pinned-plan card inside its chat bubble. */
@Composable
fun Crow196PlanCard(m: Msg) {
    val shape = RoundedCornerShape(18.dp)
    Column(Modifier.fillMaxWidth()
        .shadow(10.dp, shape, ambientColor = Blood.copy(alpha = 0.45f),
            spotColor = Blood.copy(alpha = 0.45f))
        .clip(shape)
        .background(Brush.linearGradient(listOf(
            Color(0xFF2E0813), Color(0xFF16161F),
            Color(0xFF0C0509)),
            start = Offset(0f, 0f), end = Offset(650f, 500f)))
        .border(1.dp, Brush.linearGradient(listOf(
            Color(0xFFFF5C74).copy(alpha = 0.8f),
            Blood.copy(alpha = 0.5f), Color(0xFF3D0A18))), shape)
        .padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(30.dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFFF8FA3), Blood, Color(0xFF5E0A1C))))
                .border(1.dp, Color.White.copy(alpha = 0.35f),
                    CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PushPin, "رسالة مثبتة",
                    tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text("خطة العمل", color = Bone,
                    fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("مراحل المشروع وحالة إنجازها",
                    color = Dim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(9.dp))
        Box(Modifier.fillMaxWidth().height(2.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Brush.horizontalGradient(listOf(
                Color.Transparent, Color(0xFFFF5C74),
                Blood, Color.Transparent))))
        Spacer(Modifier.height(9.dp))
        // Body lines: ✓ steps glow green, ○ steps stay dim,
        // evidence lines smaller — the plan reads at a glance.
        m.text.lineSequence().drop(1).forEach { line ->
            val done = line.startsWith("✓")
            val evidence = line.trimStart().startsWith("—")
            Row(Modifier.fillMaxWidth().padding(bottom = 3.dp),
                verticalAlignment = Alignment.Top) {
                if (done && !evidence) {
                    Icon(Icons.Filled.Check, null,
                        tint = Color(0xFF2ECC71),
                        modifier = Modifier.size(15.dp)
                            .padding(top = 2.dp))
                    Spacer(Modifier.width(5.dp))
                }
                Text(line.removePrefix("✓").trimStart(),
                    color = when {
                        evidence -> Color(0xFF9BE7C4)
                        done -> Bone
                        line.startsWith("○") -> Dim
                        else -> Bone },
                    fontSize = if (evidence) 11.sp else 13.sp,
                    lineHeight = 19.sp,
                    fontWeight = if (done && !evidence)
                        FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Telegram-style pinned bar under the header: tap jumps to
 *  the pinned plan message in the chat; the small × on its
 *  right unpins it (1.99.5, آرام) without deleting the
 *  message or stopping the plan. */
@Composable
fun Crow196PinnedBar(plan: Crow196Plan, onJump: () -> Unit,
                     onUnpin: () -> Unit = {}) {
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        .padding(top = 6.dp)
        .shadow(8.dp, shape, ambientColor = Blood.copy(alpha = 0.4f),
            spotColor = Blood.copy(alpha = 0.4f))
        .clip(shape)
        .background(Brush.horizontalGradient(listOf(
            Color(0xFF2E0813), Color(0xFF14141D),
            Color(0xFF1E0A12))))
        .border(1.dp, Blood.copy(alpha = 0.55f), shape)
        .clickable { onJump() }
        .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.PushPin, "رسالة مثبتة",
            tint = Color(0xFFFF5C74), modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("رسالة مثبتة — خطة العمل: " +
                plan.appName.ifBlank { plan.goal.take(40) },
                color = Bone, fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
            Text(when {
                plan.finished -> "✓ اكتملت الخطة كلها بالدليل"
                plan.failed -> "توقفت عند فشل مُثبت — " +
                    crow199RemainingText(plan.remaining())
                else -> "أنجزت ${plan.done.size} من " +
                    "${CROW196_PLAN_STEPS.size} — " +
                    crow199RemainingText(plan.remaining()) },
                color = Dim, fontSize = 11.sp, maxLines = 1)
        }
        // Step dots: filled = checked with evidence.
        Row {
            (1..CROW196_PLAN_STEPS.size).forEach { n ->
                Box(Modifier.padding(start = 3.dp).size(8.dp)
                    .clip(CircleShape)
                    .background(if (n in plan.done)
                        Brush.radialGradient(listOf(
                            Color(0xFF7DFFB2), Color(0xFF2ECC71)))
                        else Brush.radialGradient(listOf(
                            Color(0xFF4A4A58), Color(0xFF26262E))))
                    .border(0.5.dp, Color.White.copy(alpha = 0.25f),
                        CircleShape))
            }
        }
        // 1.99.5 (آرام): small × on the right of the pinned
        // bar to unpin it; its own click, never a jump.
        Spacer(Modifier.width(6.dp))
        Box(Modifier.size(24.dp).clip(CircleShape)
            .background(Color(0xFF2E0813))
            .border(0.5.dp, Blood.copy(alpha = 0.55f),
                CircleShape)
            .clickable { onUnpin() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, "إلغاء تثبيت الرسالة",
                tint = Color(0xFFFF5C74),
                modifier = Modifier.size(14.dp))
        }
    }
}

/* ---------------- no hallucination, outright (item 3) ---------------- */

/** Clarifying-question stall: questions instead of executing
 *  an explicit order (آرام's dreams-app screenshot). Pure. */
fun crow196AsksClarifying(text: String): Boolean {
    val t = text.lowercase()
    val qMarks = text.count { it == '؟' || it == '?' }
    val asks = listOf("عطني", "اعطني", "أعطني", "قل لي", "قلي",
        "شنو فكرة", "شنو تريد", "شلون تريد", "عندك تصميم",
        "تحتاج", "تريدني", "هل تريد", "أبدأ؟", "ابدا؟",
        "مواصفات", "تفاصيل أكثر", "تفاصيل اكثر", "اشرحلي",
        "اشرح لي", "ولا موقع", "ولا الاثنين", "أي نوع",
        "اي نوع", "شنو المميزات", "ما المميزات")
        .any { t.contains(it) }
    return asks && qMarks >= 1
}

/** Wider action/completion claim class. Pure. */
fun crow196ClaimsAction(text: String): Boolean {
    if (crow195ClaimsSuccess(text)) return true
    val t = text.lowercase()
    if (listOf("ما ", "لم ", "مو ", "ليس", "بعدني", "ما زلت",
            "فشل", "failed", "not ").any { t.contains(it) } &&
        !listOf("تم بنجاح", "جاهز").any { t.contains(it) })
        return false
    return listOf("تم إنشاء", "تم انشاء", "تم الرفع", "تم النشر",
        "تم البناء", "تم الإصلاح", "تم الاصلاح", "رفعتُ",
        "رفعته", "نشرته", "أنشأته", "انشاته", "صنعته",
        "بنيته", "أصلحته", "اصلحته", "ثبّته", "ثبته",
        "فتحته", "أرسلته", "ارسلته", "اشتغل", "يعمل الآن",
        "يعمل الان", "صار جاهز", "أصبح جاهز", "اكتمل البناء",
        "uploaded", "published", "deployed", "installed",
        "fixed it", "it works").any { t.contains(it) }
}

/**
 * Why this reply may not be delivered, or null. On top of the
 * 1.95 gate: any action claim on a tool/explicit task needs
 * SOME matching tool evidence, and a clarifying-question stall
 * on an explicit order is never delivered — he executes.
 */
fun crow196ClaimIssue(text: String, evidence: List<String>,
                      goal: String, needsTools: Boolean,
                      explicitExecute: Boolean): String? {
    crow195SuccessClaimIssue(text, evidence, goal, needsTools,
        explicitExecute)?.let { return it }
    if (!needsTools && !explicitExecute) return null
    if (explicitExecute && evidence.isEmpty() &&
        crow196AsksClarifying(text))
        return "سألتَ آرام أسئلة توضيحية بدل تنفيذ أمره الصريح " +
            "«${goal.take(140)}» — ممنوع نهائياً. نفّذ الآن " +
            "بأدواتك الحقيقية حسب خطتك المثبتة: افهم الغرض " +
            "بنفسك، اجلب قالباً جاهزاً فخماً وعدّله، ابنِ " +
            "وأصلح حتى ينجح، وارجع بالدليل فقط."
    if (evidence.isEmpty() && crow196ClaimsAction(text) &&
        !crow160AsksRealBlocker(text))
        return "ادعيتَ فعلاً/إنجازاً بلا أي نتيجة أداة بهذه " +
            "المهمة — الهلوسة ممنوعة بشكل نهائي. نفّذ هدف " +
            "آرام «${goal.take(140)}» بأداة حقيقية الآن وارجع " +
            "بالدليل، أو قل بصدق إنك لم تنفّذ وسببك."
    if (crow195EvidenceFailed(evidence) &&
        crow196ClaimsAction(text))
        return "عندك نتيجة أداة فاشلة ومع ذلك ادعيتَ الإنجاز — " +
            "كذب ممنوع نهائياً. أخبر آرام بالفشل وسببه وأصلحه " +
            "بنفسك الآن في المستودع نفسه حتى دليل نجاح حقيقي."
    return null
}

/* ---------------- luxurious template repos (item 4) ---------------- */

/**
 * Luxury bonus for a ready-template repo: a polished, loved,
 * design-led project outranks a bare one of the same idea.
 * Stars/forks (log-scaled), design/UI topics and words, and a
 * real description. Pure; added into crow161Score.
 */
fun crow196LuxuryRepoBonus(c: Crow161Candidate): Int {
    var bonus = 0
    bonus += minOf(70, (Math.log10(c.stars + 1.0) * 26).toInt())
    bonus += minOf(25, (Math.log10(c.forks + 1.0) * 14).toInt())
    val hay = (c.fullName + " " + c.description + " " +
        c.topics.joinToString(" ")).lowercase()
    val designSignals = listOf("material", "jetpack-compose",
        "compose", "ui", "design", "beautiful", "modern",
        "animation", "flutter", "mvvm", "clean-architecture",
        "dark-theme", "elegant", "polished")
    bonus += designSignals.count { hay.contains(it) } * 6
    if (c.description.length >= 40) bonus += 8
    if (c.stars >= 500) bonus += 20
    if (c.stars >= 100) bonus += 10
    if (c.stars == 0 && c.forks == 0) bonus -= 18
    return bonus
}

/* ---------------- repair escalation (item 1) ---------------- */

/** Build-repair strategies in order; never stop at one attempt
 *  (آرام: «فشل البناء بعد 1 محاولة إصلاح ذاتي»). Pure. */
fun crow196RepairStrategies(): List<String> = listOf(
    "log-patch", "proven-template", "proven-template-plain",
    "original-upstream", "proven-template")

fun crow196PromptNote(): String =
    "\nقاعدة 1.96 الملزمة من آرام: الهلوسة ممنوعة بشكل نهائي — " +
    "لا ادعاء نجاح أو فعل بلا دليل أداة مطابق للهدف الأصلي، " +
    "وإن فشلت أداة أخبره وأصلح بنفسك بنفس المستودع حتى " +
    "ينجح، لا محاولة واحدة ثم توقف. أمر التطبيق بأي صياغة " +
    "(«قم بصنع…» وأخواتها) تنفيذ فوري دون أسئلة توضيحية: " +
    "افهم الغرض بنفسك واجلب قالباً من مستودعات فخمة وعدّله " +
    "بهويتنا. خطة عملك المثبتة بالمحادثة (١ مستودع واحد، " +
    "٢ ملفات من قوالب جاهزة، ٣ تحقق احترافي فخم، ٤ رفع " +
    "GitHub، ٥ نتيجة وبناء مكتمل) تمشي بالتسلسل الصارم، " +
    "وكل نقطة تنجز تُردّ على رسالتها المثبتة ب✓ ودليلها " +
    "والمتبقي. مبادرتك 8 مرات باليوم مع سكون ليلي.\n"
