package com.thecrow.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

// 1.99.15 (آرام): «راعي الغراب» + «قوة الغراب». A backup
// brain (free Gemini or another OpenAI-compatible model) whose
// ONLY job is repairing a failed build. DeepSeek stays the
// crow's brain; 1.99.17 moved its fixed consult to the
// tenth failed repair. When the crow still cannot reach a successful
// build after that, it stops flailing, sends the real
// diagnosis to the guardian, takes the precise correction
// only (short reply, token-saving), and applies it exactly as
// a new commit in the same repo. Inside Crow Guardian the
// user cannot chat — only the crow talks, and every real
// message is visible there and inside Crow Power settings.
// The key is entered by آرام himself, stored encrypted, and
// the system auto-detects its provider/model by really
// connecting; success/failure is shown honestly, never claimed
// without the HTTP result.

const val CROW19915_BATCH = true
const val CROW19915_GUARDIAN_TITLE = "Crow Guardian"
const val CROW19915_POWER_TITLE = "Crow Power"
const val CROW19915_GUARDIAN_AFTER_FAILED_REPAIRS = 2

/** Guardian condition (آرام): «يراسل قوة الغراب بشرط يفشل
 *  من المحاولة رقم 2» — from the second failed repair, no
 *  long flailing, and again on EVERY later failure.
 *  DeepSeek joins at attempt 10 (1.99.17). Pure. */
fun crow19915ShouldConsultGuardian(failedRepairs: Int,
        conclusion: String, stopLatched: Boolean): Boolean =
    failedRepairs >= CROW19915_GUARDIAN_AFTER_FAILED_REPAIRS &&
        (conclusion == "failure" || conclusion == "timed_out") &&
        !stopLatched

data class Crow19915Provider(val id: String, val label: String,
    val base: String, val preferredModels: List<String>)

/** OpenAI-compatible providers the one key may belong to.
 *  Gemini first (آرام's free key from Google AI Studio). */
val CROW19915_PROVIDERS = listOf(
    Crow19915Provider("gemini", "Gemini",
        "https://generativelanguage.googleapis.com/v1beta/openai",
        listOf("gemini-2.5-flash", "gemini-2.0-flash",
            "gemini-1.5-flash")),
    Crow19915Provider("openai", "OpenAI",
        "https://api.openai.com/v1",
        listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o")),
    Crow19915Provider("deepseek", "DeepSeek",
        "https://api.deepseek.com/v1",
        listOf("deepseek-chat", "deepseek-reasoner")),
    Crow19915Provider("openrouter", "OpenRouter",
        "https://openrouter.ai/api/v1",
        listOf("google/gemini-2.0-flash-exp:free",
            "deepseek/deepseek-chat-v3-0324:free")),
    Crow19915Provider("groq", "Groq",
        "https://api.groq.com/openai/v1",
        listOf("llama-3.3-70b-versatile",
            "llama-3.1-8b-instant")),
    Crow19915Provider("xai", "xAI",
        "https://api.x.ai/v1",
        listOf("grok-4", "grok-3-mini")),
    Crow19915Provider("qwen", "Qwen",
        "https://dashscope-intl.aliyuncs.com/compatible-mode/v1",
        listOf("qwen-plus", "qwen-turbo")),
    Crow19915Provider("mistral", "Mistral",
        "https://api.mistral.ai/v1",
        listOf("mistral-small-latest", "open-mistral-nemo")))

/** Candidate order from the key's own shape — a hint only;
 *  the real connection decides, never the prefix. Pure. */
fun crow19915ProviderCandidates(key: String):
        List<Crow19915Provider> {
    val k = key.trim()
    val first = when {
        k.startsWith("AIza") -> "gemini"
        k.startsWith("sk-or-") -> "openrouter"
        k.startsWith("gsk_") -> "groq"
        k.startsWith("xai-") -> "xai"
        k.startsWith("sk-ant-") -> "openai"
        else -> ""
    }
    if (first.isBlank()) return CROW19915_PROVIDERS
    return CROW19915_PROVIDERS.sortedBy {
        if (it.id == first) 0 else 1 }
}

/** Pick the best real model from the provider's own list:
 *  preferred first, then any chat-capable-looking id. Pure. */
fun crow19915PickModel(provider: Crow19915Provider,
        models: List<String>): String {
    val clean = models.map { it.trim() }
        .filter { it.isNotBlank() }
        .map { it.removePrefix("models/") }
    provider.preferredModels.firstOrNull { it in clean }
        ?.let { return it }
    val usable = clean.filter { m ->
        val l = m.lowercase()
        listOf("embedding", "whisper", "tts", "dall-e",
            "image", "audio", "moderation", "rerank")
            .none { l.contains(it) } }
    return usable.firstOrNull()
        ?: provider.preferredModels.first()
}

/** Parse an OpenAI-compatible /models body. Pure. */
fun crow19915ParseModels(body: String): List<String> = try {
    val arr = JSONObject(body).optJSONArray("data")
        ?: JSONArray()
    (0 until arr.length()).map {
        arr.optJSONObject(it)?.optString("id").orEmpty() }
        .filter { it.isNotBlank() }
} catch (e: Throwable) { emptyList() }

data class Crow19915Verify(val ok: Boolean, val provider: String,
    val label: String, val base: String, val model: String,
    val message: String)

/** Smart auto-connect: آرام only drops the key; the system
 *  really connects to each candidate provider's /models,
 *  proves which provider the key belongs to, picks its best
 *  model, and reports honestly. Key rides only in the auth
 *  header, direct (never VPN/Tor — bypass hosts below). */
suspend fun crow19915VerifyKey(key: String): Crow19915Verify {
    val k = key.trim().replace(Regex("\\s+"), "")
    if (k.isBlank()) return Crow19915Verify(false, "", "", "",
        "", "إتصال فاشل (المفتاح فارغ)")
    var lastReason = "لم يقبل أي مزود هذا المفتاح"
    candidates@ for (p in crow19915ProviderCandidates(k)) {
        try {
            val (code, body) = Http.request(p.base + "/models",
                "GET", null,
                mapOf("Authorization" to "Bearer $k",
                    "x-goog-api-key" to k), 20000)
            if (code in 200..299) {
                val model = crow19915PickModel(p,
                    crow19915ParseModels(body))
                // 1.99.20 (آرام): his key verified yet the
                // chat died HTTP 404 — /models alone is not
                // proof. Prove a real chat reply (native
                // Gemini / model fallback inside) before
                // ever saying «إتصال ناجح».
                val ping = crow19920GuardianChat(k, p, model,
                    "أجب بكلمة واحدة فقط.", "ping", 1024)
                if (ping.ok) return Crow19915Verify(true,
                    p.id, p.label, p.base, ping.model,
                    "تم التحقق، إتصال ناجح ✓ ${p.label} — " +
                        ping.model)
                lastReason = "المفتاح مقبول عند ${p.label} " +
                    "لكن المحادثة فشلت (HTTP ${ping.code})"
                continue@candidates
            }
            if (code == 401 || code == 403)
                lastReason = "المفتاح مرفوض من ${p.label} (HTTP $code)"
            else if (code == 429)
                lastReason = "حد الاستعمال عند ${p.label} (HTTP 429)"
            else lastReason = "${p.label} رد HTTP $code"
        } catch (e: Throwable) {
            lastReason = "تعذّر الوصول إلى ${p.label} — تحقق من الشبكة"
        }
    }
    return Crow19915Verify(false, "", "", "", "",
        "إتصال فاشل ($lastReason)")
}

/** The guardian key: Crow Power slot first, then an existing
 *  Gemini/OpenAI model key آرام already saved. Never shown. */
fun crow19915GuardianKey(store: CrowStore): String =
    store.secrets.get("crow_power_key").ifBlank {
        store.secrets.get("model_api_key_gemini") }
        .ifBlank { store.secrets.get("model_api_key_openai") }

/* -------- real guardian conversation + ledger -------- */

fun crow19915ChatFile(store: CrowStore): File =
    File(store.computer, "memory/guardian-chat.jsonl")

fun crow19915LedgerFile(store: CrowStore): File =
    File(store.computer, "memory/guardian-consults.jsonl")

/** Append one REAL guardian message (crow/guardian/system).
 *  Full text, secret-redacted, durable across updates. */
fun crow19915RecordMessage(store: CrowStore, role: String,
        text: String, reaction: String = "") {
    try {
        val f = crow19915ChatFile(store)
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("ts", System.currentTimeMillis())
            .put("role", role)
            .put("text", redactSecrets(text).take(12000))
            .put("reaction", reaction)
            .toString() + "\n", Charsets.UTF_8)
        // 1.99.26: every guardian reply raises the unread
        // badge over the brain emblem until opened.
        if (role == "guardian")
            Crow19926GuardianState.onReply(store)
    } catch (e: Throwable) { /* never crashes repair */ }
}

data class Crow19915Message(val role: String, val text: String,
    val ts: Long, val reaction: String = "")

/** Every real guardian message, oldest first, bounded. */
fun crow19915LoadMessages(store: CrowStore,
        limit: Int = 60): List<Crow19915Message> = try {
    val f = crow19915ChatFile(store)
    if (!f.exists()) emptyList()
    else f.readLines(Charsets.UTF_8)
        .filter { it.isNotBlank() }.takeLast(limit)
        .mapNotNull { line ->
            try {
                val o = JSONObject(line)
                Crow19915Message(o.optString("role"),
                    o.optString("text"), o.optLong("ts"),
                    o.optString("reaction"))
            } catch (e: Throwable) { null }
        }
} catch (e: Throwable) { emptyList() }

fun crow19915RecordConsult(store: CrowStore, repo: String,
        failedRepairs: Int, phase: String, detail: String) {
    try {
        val f = crow19915LedgerFile(store)
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("ts", System.currentTimeMillis())
            .put("repo", repo)
            .put("failedRepairs", failedRepairs)
            .put("phase", phase)
            .put("detail", redactSecrets(detail).take(400))
            .toString() + "\n", Charsets.UTF_8)
    } catch (e: Throwable) { }
}

fun crow19915LedgerText(store: CrowStore): String = try {
    val f = crow19915LedgerFile(store)
    if (f.exists()) f.readLines(Charsets.UTF_8)
        .takeLast(40).joinToString("\n") else ""
} catch (e: Throwable) { "" }

fun crow19915ConsultSummary(store: CrowStore): String {
    val lines = crow19915LedgerText(store).lines()
        .filter { it.isNotBlank() }
    if (lines.isEmpty())
        return "راعي الغراب: لا سجل محادثة حقيقية بعد."
    val last = try { JSONObject(lines.last()) }
        catch (e: Throwable) { null }
        ?: return "راعي الغراب: سجل غير مقروء."
    return "آخر محادثة راعي الغراب المسجلة: " +
        "${last.optString("phase")} على ${last.optString("repo")} " +
        "بعد ${last.optInt("failedRepairs")} إصلاحات فاشلة — " +
        last.optString("detail").take(160)
}

/** Guardian consult claims need a real guardian ledger. Pure. */
fun crow19915ClaimIssue(text: String, ledger: String): String? {
    val t = text.lowercase()
    val mentions = listOf("راعي الغراب", "crow guardian",
        "العقل الاحتياطي", "عقل احتياطي", "gemini", "جيمناي",
        "جيميناي").any { t.contains(it) }
    if (!mentions) return null
    if (listOf("ما راسلت", "لم أراسل", "ما استشرت", "لم أستشر",
            "سأراسل", "سأستشر", "راح أراسل", "لا سجل")
            .any { t.contains(it) }) return null
    val claims = listOf("راسلت", "استشرت", "أرسلت له",
        "ارسلت له", "أخذت منه", "اخذت منه", "أخذت الإصلاح",
        "اخذت الاصلاح", "طبّقت", "طبقت", "كومّت", "كوميت",
        "consulted", "messaged").any { t.contains(it) }
    if (!claims) return null
    val proof = ledger.lowercase()
    val applied = listOf("طبّقت", "طبقت", "كومّت", "كوميت")
        .any { t.contains(it) }
    val replied = listOf("أخذت", "اخذت").any { t.contains(it) }
    val proven = when {
        applied -> proof.contains("\"phase\":\"applied\"")
        replied -> proof.contains("\"phase\":\"replied\"") ||
            proof.contains("\"phase\":\"applied\"")
        else -> proof.contains("\"phase\":\"attempted\"") ||
            proof.contains("\"phase\":\"replied\"") ||
            proof.contains("\"phase\":\"applied\"")
    }
    if (proven) return null
    return "ادعيتَ مراسلة راعي الغراب أو أخذ إصلاحه أو تطبيقه " +
        "دون سجل محادثة حقيقي مطابق — كذب ممنوع نهائياً. " +
        "راعي الغراب يدخل حتمياً داخل حلقة الإصلاح حين يعجز " +
        "البناء بعد استشارة DeepSeek، ومحادثته مسجلة وظاهرة؛ " +
        "قل بصدق حالة مهمتك الحقيقية فقط."
}

/** Short, precise, programming-only guardian prompt: exact
 *  correction as JSON patch only, bounded context so the free
 *  model's tokens are not drained. Pure. */
fun crow19915GuardianPrompt(appName: String, repo: String,
        failedRepairs: Int, log: String,
        files: Map<String, String>,
        remaining: List<Crow19928Error> = emptyList()):
        String =
    // 1.99.35: error lines only + tiny excerpts.
    crow19935ConsultPrompt("راعي الغراب Crow Guardian", appName, repo,
        failedRepairs, log, files, remaining) +
        "\nحافظ على هوية التطبيق ووظائفه."

/** The crow's visible message to the guardian (full, real). */
fun crow19915CrowMessage(repo: String, failedRepairs: Int,
        log: String): String =
    // 1.99.35: error lines only, never the giant log.
    "عجزت عن إصلاح ما لا أعرفه في بناء $repo بعد " +
        "$failedRepairs إصلاحات فاشلة. أسطر الخطأ فقط:\n" +
        crow19935ErrorLinesOnly(log) +
        "\nأريد التصحيح البرمجي الدقيق فقط بصيغة JSON، " +
        "edits الفارغة مرفوضة فوراً، لأتحقق قبل الرفع " +
        "أن الخطأ اختفى فعلاً."

/** One real guardian consult. Returns the validated patch;
 *  empty on any failure so the ladder continues honestly.
 *  Visible as it happens; recorded in chat + ledger. */
suspend fun crow19915ConsultGuardian(store: CrowStore,
        appName: String, repo: String, failedRepairs: Int,
        log: String, files: Map<String, String>):
        Map<String, String> {
    val key = crow19915GuardianKey(store)
    if (key.isBlank()) {
        crow19915RecordConsult(store, repo, failedRepairs,
            "failed", "لا مفتاح في قوة الغراب بعد")
        crow19915RecordMessage(store, "system",
            "راعي الغراب غير مربوط بعد: لا مفتاح في خانة " +
                "Crow Power بالإعدادات، فلم تحدث محادثة. " +
                "يكمل الغراب الإصلاح المتصاعد بنفس المستودع.")
        LiveWork.log("راعي الغراب غير مربوط بعد",
            "لا مفتاح في قوة الغراب؛ أكمل الإصلاح المتصاعد " +
                "بنفس المستودع دون ادعاء محادثة", "step")
        return emptyMap()
    }
    // Auto-detect provider/model if not already verified.
    var base = store.crowPowerBase
    var model = store.crowPowerModel
    var label = store.crowPowerProvider
    if (base.isBlank() || model.isBlank()) {
        val v = crow19915VerifyKey(key)
        if (!v.ok) {
            crow19915RecordConsult(store, repo, failedRepairs,
                "failed", v.message)
            crow19915RecordMessage(store, "system",
                "تعذّرت محادثة راعي الغراب: ${v.message}. " +
                    "يكمل الغراب الإصلاح المتصاعد بنفس المستودع.")
            LiveWork.log("راعي الغراب تعذّر الاتصال به",
                v.message + "؛ أكمل الإصلاح المتصاعد", "step")
            return emptyMap()
        }
        base = v.base; model = v.model; label = v.label
        store.crowPowerBase = base
        store.crowPowerModel = model
        store.crowPowerProvider = label
        store.crowPowerVerified = v.message
    }
    // 1.99.28: compact error only, never the giant log.
    val self19935 = crow19935SelfRepair(log, files)
    val crowMsg = crow19935CrowMessage(repo, failedRepairs,
        log, self19935.remaining)
    crow19915RecordConsult(store, repo, failedRepairs,
        "attempted", "رسالة واحدة بالتشخيص الحقيقي إلى $label")
    crow19915RecordMessage(store, "crow", crowMsg)
    // 1.99.21 (آرام): stop working while messaging the
    // guardian; header «يجري محادثة مع الراعي» until his
    // answer arrives, then resume applying it verbatim.
    Crow19921GuardianWait.begin()
    CrowPresence.liveSurface.value = "terminal"
    CrowPresence.liveLabel.value =
        "الغراب يستعمل الكمبيوتر (يجري محادثة مع راعي الغراب " +
            "بسبب فشل بناء $repo)"
    CrowPresence.show("terminal", byAgentUse = true)
    LiveWork.termActivity(
        "💬 الغراب يجري محادثة مع راعي الغراب الآن ($label)")
    LiveWork.termActivity("الغراب ← راعي الغراب:\n$crowMsg")
    LiveWork.log("يراسل راعي الغراب بالتشخيص",
        "عجز بعد $failedRepairs إصلاحات؛ رسالة واحدة " +
            "لأخذ التصحيح الدقيق فقط دون نقاش طويل", "step")
    return try {
        // 1.99.20 (آرام): native Gemini endpoint + real
        // model fallback — a working key must really answer,
        // never die on one 404 model name.
        val provider = CROW19915_PROVIDERS.firstOrNull {
            it.base == base } ?: Crow19915Provider(
            if (label == "Gemini") "gemini" else "custom",
            label, base, listOf(model))
        // 1.99.28 verify-before-push loop, same consult:
        // compact error + involved files, small correction
        // per error, verified that every missing reference
        // is defined; one remaining error = no push, back
        // to the guardian in the same round.
        var remaining19928 = self19935.remaining
        var chat = Crow19920Chat(false, "", model, 0, "")
        var patch19928: Map<String, String> = emptyMap()
        var answer19928 = ""
        // 1.99.30: attempt ledger it learns from — the same
        // correction is never accepted twice.
        val seen19930 = crow19930LoadAttempts(store, repo)
            .map { it.fingerprint }.toMutableSet()
        // 1.99.41: rejected corrections themselves go back
        // to the guardian; any repeat refused BEFORE apply.
        // 1.99.48: rejected corrections persist across
        // consults — never repeated in a later repair.
        val rejected19941 =
            crow19948LoadRejected(store, repo)
        for (round19928 in 1..crow19928MaxVerifyRounds()) {
            if (round19928 > 1) {
                val back = "لم يُتحقق من تصحيحك: ما يزال " +
                    "ناقصاً " + remaining19928.joinToString("، ") {
                        it.symbol.ifBlank { it.text } } +
                    ". لن أرفع ولن أكرر نفس التصحيح؛ " +
                    "عرّف كل مرجع ناقص فعلاً." +
                    crow19941RejectedNote(rejected19941)
                crow19915RecordMessage(store, "crow", back)
                LiveWork.termActivity(
                    "الغراب ← راعي الغراب: $back")
            }
            chat = crow19920GuardianChat(key, provider, model,
                "أنت Crow Guardian. وظيفتك الوحيدة إصلاح " +
                    "فشل البناء بدقة تامة. أجب بتصحيح صغير " +
                    "لكل خطأ بصيغة JSON المطلوبة، مختصراً " +
                    "بلا نقاش.",
                crow19915GuardianPrompt(appName, repo,
                    failedRepairs, log, files, remaining19928) +
                    crow19930LearningNote(store, repo) +
                    crow19941RejectedNote(rejected19941))
            if (!chat.ok) break
            answer19928 = chat.answer
            // 1.99.30 (آرام): the crow likes every guardian
            // answer, recorded as it really arrives.
            crow19915RecordMessage(store, "guardian",
                redactSecrets(answer19928).take(8000)
                    .ifBlank { "(رد فارغ)" },
                reaction = CROW19930_LIKE)
            // 1.99.35: empty edits refused IMMEDIATELY —
            // same-round retry with the exact unknown
            // remainder, never a silent break to rerun.
            if (crow19941IsRejectedRepeat(answer19928,
                    rejected19941)) {
                remaining19928 = listOf(Crow19928Error(
                    "", 0, "", crow19941RepeatRefusal()))
                patch19928 = emptyMap()
                LiveWork.log("رفض تكرار تصحيح الراعي قبل تطبيقه",
                    "نفس التصحيح المرفوض سابقاً؛ أطلب بديلاً " +
                        "مختلفاً فعلاً", "step")
                continue
            }
            if (crow19935AnswerKind(answer19928) !=
                    Crow19935AnswerKind.OK) {
                crow19948RecordRejected(store, repo,
                        answer19928, rejected19941)
                remaining19928 = self19935.remaining
                    .ifEmpty { listOf(Crow19928Error(
                        "", 0, "",
                        "edits فارغة مرفوضة فوراً")) }
                patch19928 = emptyMap()
                LiveWork.log("رفض edits الفارغة فوراً",
                    "رد الراعي بلا تصحيح؛ أرجع إليه بنفس " +
                        "الجولة بالمتبقي المجهول فقط",
                    "step")
                continue
            }
            val rawPatch19930 = crow1996PatchRelevant(
                crow1993ParsePatch(answer19928, files),
                files, log)
            if (rawPatch19930.isEmpty()) {
                crow19948RecordRejected(store, repo,
                        answer19928, rejected19941)
                remaining19928 = self19935.remaining
                    .ifEmpty { listOf(Crow19928Error(
                        "", 0, "",
                        "تصحيح غير صالح مرفوض")) }
                patch19928 = emptyMap()
                continue
            }
            // 1.99.30: the crow itself repairs every missing
            // reference deterministically before any push,
            // then re-checks until nothing is missing.
            val repair19930 = crow19934AutoRepair(
                log, files, rawPatch19930)
            patch19928 = repair19930.patch
            if (repair19930.fixed.isNotEmpty())
                LiveWork.log("عالج المراجع الناقصة بنفسه",
                    "عرّف/استبدل حتمياً قبل الرفع: " +
                        repair19930.fixed.joinToString("، "),
                    "step")
            crow19930RecordAttempt(store, repo, patch19928,
                "guardian-round-$round19928",
                crow19928CompactErrors(log)
                    .map { it.symbol }
                    .filter { it.isNotBlank() }
                    .joinToString("، "))
            if (crow19930IsRepeat(patch19928, seen19930)) {
                crow19948RecordRejected(store, repo,
                        answer19928, rejected19941)
                remaining19928 = listOf(Crow19928Error(
                    "", 0, "",
                    "نفس التصحيح السابق مكرراً — مرفوض"))
                patch19928 = emptyMap()
                continue
            }
            seen19930 += crow19930Fingerprint(patch19928)
            remaining19928 = repair19930.remaining
            val fullProblems19930 =
                crow19930FullBuildProblems(files + patch19928)
            if (remaining19928.isEmpty() &&
                    fullProblems19930.isEmpty()) break
            if (remaining19928.isEmpty())
                remaining19928 = fullProblems19930.map {
                    Crow19928Error("", 0, "", it) }
            crow19948RecordRejected(store, repo,
                        answer19928, rejected19941)
            patch19928 = emptyMap()
        }
        if (!chat.ok) {
            val code = chat.code
            crow19915RecordConsult(store, repo, failedRepairs,
                "failed", "HTTP $code من $label " +
                    chat.detail.take(160))
            crow19915RecordMessage(store, "system",
                "راعي الغراب ($label) رفض الطلب (HTTP $code)، " +
                    "فلا تصحيح منه. يكمل الغراب الإصلاح " +
                    "المتصاعد بنفس المستودع.")
            LiveWork.termActivity(
                "راعي الغراب ← الغراب: تعذّرت المحادثة " +
                    "(HTTP $code) — يكمل الإصلاح المتصاعد")
            LiveWork.log("راعي الغراب تعذّرت محادثته",
                "HTTP $code؛ أكمل الإصلاح المتصاعد بنفس المستودع",
                "step")
            return emptyMap()
        }
        if (chat.model.isNotBlank() && chat.model != model) {
            store.crowPowerModel = chat.model
            model = chat.model
        }
        // Unverified after every round: refused whole,
        // never pushed, honestly recorded. 1.99.30: full
        // build check + auto-repaired references decide.
        val patch = crow19934VerifiedPatch(
            log, files, patch19928)
        if (patch.isEmpty()) {
            crow19915RecordConsult(store, repo, failedRepairs,
                "rejected", "رد بلا تصحيح صالح ذي صلة")
            crow19915RecordMessage(store, "system",
                "لم يحمل رد الراعي تصحيحاً متحققاً منه " +
                    "قابلاً للتطبيق، فلا يُدّعى تطبيقه.")
            LiveWork.termActivity(
                "راعي الغراب ← الغراب: رد بلا تصحيح صالح " +
                    "ذي صلة — يكمل الإصلاح المتصاعد")
            LiveWork.log("راعي الغراب بلا تصحيح صالح",
                "الرد لم يحمل إصلاحاً قابلاً للتطبيق؛ أكمل " +
                    "الإصلاح المتصاعد بنفس المستودع", "step")
            return emptyMap()
        }
        crow19915RecordMessage(store, "system",
            "التصحيح الدقيق متحقق منه (${patch.size} ملفاً: " +
                patch.keys.joinToString("، ") +
                ") — يُطبّق ككوميت جديد الآن.")
        crow19915RecordConsult(store, repo, failedRepairs,
            "replied", "تصحيح ${patch.size} ملفاً من $label: " +
                patch.keys.joinToString("، "))
        Crow1999Progress.emit(
            "راسلت راعي الغراب بالتشخيص الحقيقي وأخذت منه " +
                "التصحيح الدقيق فقط — مسجل بمحادثته الحقيقية")
        LiveWork.termActivity(
            "راعي الغراب ← الغراب: أرسل التصحيح الدقيق " +
                "(${patch.size} ملفاً: " +
                patch.keys.joinToString("، ") +
                ") — يطبّقه الغراب بحذافيره ككوميت جديد الآن")
        LiveWork.log("أخذ التصحيح الدقيق من راعي الغراب",
            "تصحيح ${patch.size} ملفاً من $label — يطبّقه " +
                "بحذافيره بنفس المستودع الآن", "step")
        patch
    } catch (e: Throwable) {
        crow19915RecordConsult(store, repo, failedRepairs,
            "failed", "تعذّر الاتصال براعي الغراب")
        crow19915RecordMessage(store, "system",
            "تعذّر الاتصال براعي الغراب، فلا تصحيح منه. " +
                "يكمل الغراب الإصلاح المتصاعد بنفس المستودع.")
        LiveWork.log("راعي الغراب تعذّر الاتصال به",
            "أكمل الإصلاح المتصاعد بنفس المستودع دون توقف",
            "step")
        emptyMap()
    } finally {
        Crow19921GuardianWait.end()
    }
}

fun crow19915PromptNote(): String =
    "\nقاعدة 1.99.15 الملزمة من آرام: راعي الغراب عقل " +
    "احتياطي وظيفته الوحيدة إصلاح فشل البناء. شرط ثابت: " +
    "تراسل قوة الغراب عند فشل محاولة الإصلاح رقم 2 وكل " +
    "فشل بعدها، وتراسل DeepSeek عند المحاولة 10 وكل فشل " +
    "لاحق، شرط ثابت " +
    "أيضاً؛ تتوقف عن التخبط وترسل " +
    "التشخيص الحقيقي لراعي الغراب، تأخذ التصحيح الدقيق " +
    "فقط مختصراً، وتطبّقه بحذافيره ككوميت جديد بنفس " +
    "المستودع. هذا مدمج حتمياً في حلقة الإصلاح ومحادثته " +
    "مسجلة وظاهرة عند الضغط على Crow Guardian فقط؛ لا تدّعِ " +
    "مراسلته دون سجلها.\n"

/* -------- guardian art + read-only conversation UI -------- */

/** آرام's guardian picture, drawn in-app: faceless black
 *  figure with long hair, a crow on its shoulder, grey mist. */
@Composable
fun Crow19915GuardianArt(size: Int = 56) {
    Canvas(Modifier.size(size.dp).clip(CircleShape)) {
        val w = this.size.width; val h = this.size.height
        drawRect(Brush.verticalGradient(listOf(
            Color(0xFF8A8A8A), Color(0xFF4A4A4A),
            Color(0xFF1A1A1E))))
        // long hair silhouette
        val hair = Path().apply {
            moveTo(w * 0.30f, h * 0.98f)
            cubicTo(w * 0.24f, h * 0.70f, w * 0.26f, h * 0.45f,
                w * 0.30f, h * 0.28f)
            cubicTo(w * 0.33f, h * 0.14f, w * 0.42f, h * 0.06f,
                w * 0.50f, h * 0.06f)
            cubicTo(w * 0.60f, h * 0.06f, w * 0.68f, h * 0.16f,
                w * 0.70f, h * 0.32f)
            cubicTo(w * 0.72f, h * 0.55f, w * 0.74f, h * 0.80f,
                w * 0.76f, h * 0.98f)
            close()
        }
        drawPath(hair, Color(0xFF050505))
        // faceless pale oval
        drawOval(Color(0xFFB8B4AE),
            topLeft = Offset(w * 0.40f, h * 0.20f),
            size = androidx.compose.ui.geometry.Size(
                w * 0.22f, h * 0.34f))
        // shoulders
        val shoulders = Path().apply {
            moveTo(w * 0.08f, h)
            cubicTo(w * 0.16f, h * 0.78f, w * 0.34f, h * 0.70f,
                w * 0.52f, h * 0.70f)
            cubicTo(w * 0.72f, h * 0.70f, w * 0.90f, h * 0.80f,
                w * 0.96f, h)
            close()
        }
        drawPath(shoulders, Color(0xFF050505))
        // crow on the shoulder
        val crow = Path().apply {
            moveTo(w * 0.74f, h * 0.72f)
            cubicTo(w * 0.72f, h * 0.52f, w * 0.74f, h * 0.36f,
                w * 0.80f, h * 0.28f)
            cubicTo(w * 0.85f, h * 0.22f, w * 0.92f, h * 0.24f,
                w * 0.94f, h * 0.32f)
            cubicTo(w * 0.95f, h * 0.48f, w * 0.94f, h * 0.62f,
                w * 0.92f, h * 0.74f)
            close()
        }
        drawPath(crow, Color(0xFF0A0A0A))
        drawCircle(Color(0xFF8F0A24), radius = w * 0.016f,
            center = Offset(w * 0.875f, h * 0.33f))
    }
}

/** Read-only guardian conversation: only the crow talks
 *  here, the user watches. Stranger, more luxurious than the
 *  main chat — grey mist, faceless guardian, blood rim. */
@Composable
fun Crow19915GuardianConversation(store: CrowStore,
        maxHeightDp: Int = 340) {
    // Reload when the real chat file changes, so entering
    // Crow Power / Crow Guardian always shows the latest
    // real messages in full.
    val chatStamp = crow19915ChatFile(store).let {
        if (it.exists()) it.lastModified() to it.length()
        else 0L to 0L }
    val messages = remember(chatStamp) {
        crow19915LoadMessages(store) }
    Column(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(20.dp))
        .background(Brush.linearGradient(listOf(
            Color(0xFF232328), Color(0xFF141419),
            Color(0xFF0D0509)),
            start = Offset(0f, 0f), end = Offset(700f, 900f)))
        .border(1.dp, Brush.linearGradient(listOf(
            Color(0xFF9A9AA5).copy(alpha = 0.55f),
            Blood.copy(alpha = 0.55f),
            Color(0xFF3D0A18))), RoundedCornerShape(20.dp))
        .padding(horizontal = 13.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Crow19915GuardianArt(38)
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text("محادثة راعي الغراب", color = Bone,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold)
                Text("الغراب وحده يتكلم هنا — رسائل حقيقية " +
                    "مسجلة، للعرض فقط",
                    color = Dim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (messages.isEmpty()) {
            Text("لا محادثة حقيقية بعد. حين يعجز الغراب عن " +
                "إصلاح فشل البناء من محاولة الإصلاح رقم 2، " +
                "يرسل تشخيصه لراعي الغراب وتظهر رسائلهما " +
                "الحقيقية هنا كاملة.",
                color = Dim, fontSize = 12.sp,
                lineHeight = 18.sp)
        } else {
            Column(Modifier.fillMaxWidth()
                .heightIn(max = maxHeightDp.dp)
                .verticalScroll(rememberScrollState()),
                verticalArrangement =
                    Arrangement.spacedBy(8.dp)) {
                messages.forEach { m ->
                    val isCrow = m.role == "crow"
                    val isGuardian = m.role == "guardian"
                    Row(Modifier.fillMaxWidth(),
                        horizontalArrangement = when {
                            isCrow -> Arrangement.Start
                            isGuardian -> Arrangement.End
                            else -> Arrangement.Center
                        }) {
                        Column(Modifier.fillMaxWidth(
                            if (isCrow || isGuardian) 0.92f
                            else 0.96f)
                            .clip(RoundedCornerShape(
                                topStart = 16.dp, topEnd = 16.dp,
                                bottomStart = if (isCrow) 4.dp
                                    else 16.dp,
                                bottomEnd = if (isGuardian) 4.dp
                                    else 16.dp))
                            .background(when {
                                isCrow -> Brush.linearGradient(
                                    listOf(Color(0xFF2A0812),
                                        Color(0xFF160A10)))
                                isGuardian ->
                                    Brush.linearGradient(listOf(
                                        Color(0xFF2E2E36),
                                        Color(0xFF17171E)))
                                else -> Brush.linearGradient(
                                    listOf(Color(0xFF1C1C22),
                                        Color(0xFF101014)))
                            })
                            .border(1.dp, when {
                                isCrow -> Blood.copy(alpha = 0.6f)
                                isGuardian -> Color(0xFF9A9AA5)
                                    .copy(alpha = 0.5f)
                                else -> Color(0xFF3A3A44)
                            }, RoundedCornerShape(16.dp))
                            .padding(horizontal = 11.dp,
                                vertical = 9.dp)) {
                            Text(when {
                                isCrow -> "الغراب"
                                isGuardian -> "راعي الغراب"
                                else -> "حالة حقيقية"
                            }, color = if (isCrow)
                                Color(0xFFFF8FA3)
                                else Color(0xFFC9C9D4),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(3.dp))
                            Text(m.text, color = Bone,
                                fontSize = 12.sp,
                                lineHeight = 17.sp)
                        }
                    }
                }
            }
        }
    }
}
