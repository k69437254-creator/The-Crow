package com.thecrow.app

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 1.42 — Muse-style core, without breaking any existing Crow
 * function. One intent router, a structural task contract with
 * acceptance criteria and evidence, structured tool results,
 * task-scoped tool selection, write serialisation, an independent
 * reviewer before delivery, semantic prioritised context, quality
 * metrics and a «غلط» feedback loop. Existing deterministic paths
 * (stop latch, model/social loops, media, installs…) stay exactly
 * as they were; this layer wraps and disciplines them.
 */

// ---------- 2. One intent router (golden Iraqi dataset below) ----------

data class Crow142Route(
    val kind: String,
    val confidence: Int,
    val needsTools: Boolean,
    val engineering: Boolean,
    val temperature: Double,
    val criteria: List<String>
)

fun crow142CriteriaFor(kind: String): List<String> = when (kind) {
    "stop" -> listOf("كل حلقة وكتابة وفحص متوقفة فعلاً",
        "المؤشر «متصل» ولا إعادة فتح إلا بأمر صريح جديد")
    "fix", "build" -> listOf("سبب جذري مثبت من دليل لا تخمين",
        "إصلاح بأصغر تغيير آمن دون كسر وظيفة قائمة",
        "اختبار/بناء ناجح بدليل قبل إعلان الإنجاز",
        "حدود ما لم يُتحقق منه مذكورة بصدق")
    "search" -> listOf("مصادر حقيقية مفتوحة ومقارنة",
        "روابط مصادر مذكورة ولا رقم مختلق")
    "media" -> listOf("ملف فعلي مطابق لموضوع الطلب الحالي يظهر بالمحادثة",
        "لا ادعاء إنشاء بلا ملف")
    "model_conversation", "switch_model", "message_person" ->
        listOf("رسالة أولى مرسلة فعلاً للهدف الصحيح",
            "انتظار وفحص مستمر حتى اكتمال الرد",
            "رد وحده جولة بعد جولة حتى إيقاف آرام أو اكتفاء ذكي")
    "close_computer" -> listOf("النافذة مغلقة فعلاً ومتحقق منها قبل الادعاء")
    "ordinary" -> listOf("جواب طبيعي بلهجة عراقية دون تحويله لمشروع")
    else -> listOf("النتيجة تطابق طلب آرام الحالي بعينه",
        "دليل أداة حقيقي قبل ادعاء أي فعل",
        "عائق حقيقي فقط يرجع لآرام، مع سببه وخطوته التالية")
}

fun crow142Route(text: String, recent: String = "",
                 hasAttachment: Boolean = false): Crow142Route {
    val kind = when {
        hasAttachment -> "task"
        else -> crow141Intent(text, recent)
    }
    val engineering = kind in setOf("fix", "build") ||
        crow141Normalize(text).let { t ->
            listOf("كود", "برمج", "بناء", "مستودع", "github",
                "امن سيبراني", "ثغره", "تطبيق").any { t.contains(it) } }
    val needsTools = kind != "ordinary"
    val confidence = when {
        kind == "stop" || kind == "ordinary" -> 95
        kind == "task" -> 70
        else -> 85
    }
    val temperature = when {
        engineering -> 0.2
        kind == "ordinary" -> 0.7
        else -> 0.35
    }
    return Crow142Route(kind, confidence, needsTools, engineering,
        temperature, crow142CriteriaFor(kind))
}

/** Golden Iraqi conversations: measured every release. */
val CROW142_GOLDEN: List<Pair<String, String>> = listOf(
    "شلونك حبيبي" to "ordinary",
    "هلا والله شخبارك" to "ordinary",
    "توقف" to "stop",
    "لا تراسل احد" to "stop",
    "لا ترد عليه بعد" to "stop",
    "كافي نقاش" to "stop",
    "اغلق الكمبيوتر" to "close_computer",
    "سكر الكمبيوتر هسه" to "close_computer",
    "روح راسل غوين نموذج آخر" to "switch_model",
    "حاور ديب سيك وكمل وياه" to "model_conversation",
    "راسل أحمد بالتيليغرام" to "message_person",
    "صلح مشكلة البناء يفشل" to "fix",
    "ابحث عن آخر أخبار الذكاء الاصطناعي" to "search",
    "ارسم صورة غراب مجروح" to "media"
)

fun crow142GoldenScore(): Pair<Int, Int> {
    val ok = CROW142_GOLDEN.count { (text, kind) ->
        crow142Route(text).kind == kind }
    return ok to CROW142_GOLDEN.size
}

// ---------- 1. Structural task contract + evidence ----------

data class Crow142Contract(
    val id: Long,
    val request: String,
    val kind: String,
    val criteria: List<String>,
    val evidence: MutableList<String> = mutableListOf(),
    var status: String = "running"
)

private fun crow142ContractFile(store: CrowStore) =
    File(store.computer, "memory/task-contract.json")

fun crow142BeginContract(store: CrowStore, request: String,
                         route: Crow142Route): Crow142Contract {
    val c = Crow142Contract(System.currentTimeMillis(),
        redactSecrets(request).take(500), route.kind, route.criteria)
    crow142SaveContract(store, c)
    crow142RecordMetric(store, "task_started", route.kind)
    return c
}

fun crow142SaveContract(store: CrowStore, c: Crow142Contract) {
    try {
        val f = crow142ContractFile(store)
        f.parentFile?.mkdirs()
        f.writeText(JSONObject()
            .put("id", c.id).put("request", c.request)
            .put("kind", c.kind).put("status", c.status)
            .put("criteria", JSONArray(c.criteria))
            .put("evidence", JSONArray(c.evidence.map {
                redactSecrets(it).take(400) }))
            .toString())
    } catch (e: Throwable) { /* contract never crashes a turn */ }
}

fun crow142AddEvidence(store: CrowStore, c: Crow142Contract,
                       tool: String, result: String) {
    val s = crow142StructuredResult(tool, result)
    c.evidence += "$tool: ${s.status} — ${s.evidence}"
    if (c.evidence.size > 40) c.evidence.removeAt(0)
    crow142SaveContract(store, c)
}

fun crow142FinishContract(store: CrowStore, c: Crow142Contract,
                          ok: Boolean, note: String = "") {
    c.status = if (ok) "done" else "blocked"
    if (note.isNotBlank()) c.evidence += redactSecrets(note).take(400)
    crow142SaveContract(store, c)
    crow142RecordMetric(store,
        if (ok) "task_done" else "task_blocked", c.kind)
}

fun crow142ContractContext(c: Crow142Contract): String =
    "\n[عقد مهمة 1.42 — قصد مؤكد: ${c.kind}. معايير قبولك " +
    "قبل إعلان الإنجاز: " + c.criteria.joinToString("؛ ") +
    ". كل خطوة بدليل أداة، ومراجع مستقل يقارن نتيجتك " +
    "بهذا العقد قبل التسليم لآرام.]"

// ---------- 3. Structured tool results + tool selection ----------

data class Crow142ToolResult(val status: String, val evidence: String,
                             val retryable: Boolean)

fun crow142StructuredResult(name: String, result: String):
        Crow142ToolResult {
    val t = result.lowercase()
    val status = when {
        listOf("رفض آرام", "لم يوافق", "ألغى آرام").any {
            result.contains(it) } -> "approval_denied"
        listOf("captcha", "كابتشا", "otp", "رمز تحقق",
            "تسجيل دخول").any { t.contains(it) } -> "blocked"
        listOf("تعذّر", "تعذر", "فشل", "failed", "failure",
            "error", "غير معروف", "لا يوجد").any {
            t.contains(it) } -> "failure"
        else -> "success"
    }
    val retryable = status == "failure" && listOf(
        "شبكة", "انقطع", "timeout", "مهلة", "http 5", "429",
        "مؤقت").any { t.contains(it) }
    return Crow142ToolResult(status,
        redactSecrets(result).replace("\n", " ").take(220), retryable)
}

fun crow142StructuredSuffix(name: String, result: String): String {
    val s = crow142StructuredResult(name, result)
    return "\n[نتيجة بنيوية: أداة=$name حالة=${s.status} " +
        "قابلة_لإعادة=${s.retryable} دليل=${s.evidence}]"
}

/** Writes/shared-state tools never run in parallel with anything. */
fun crow142IsWriteTool(name: String): Boolean {
    val writePrefixes = listOf("github_put", "github_create",
        "github_delete", "github_cleanup", "github_push",
        "computer_write", "computer_delete", "browser_",
        "real_", "model_conversation", "social_conversation",
        "consult_model", "site_login", "account_create",
        "outreach", "terminal", "linux_shell", "run_",
        "create_", "install_", "schedule_", "memory_save",
        "vpn_", "tor_stop", "digital_hands", "parallel_",
        "download_and_run", "web_server", "tunnel",
        "build_android", "build_from", "find_install",
        "mcp__", "youtube_play", "send_large", "split_file",
        "computer_zip", "computer_unzip", "self_learn",
        "react_to", "request_login", "full_browser",
        "headless_browser", "smart_scheduler", "workflow")
    return writePrefixes.any { name.startsWith(it) }
}

/**
 * Reads run in parallel, writes strictly one at a time in order —
 * no shared browser/state leakage between dependent steps.
 */
suspend fun <T> crow142RunOrdered(
    items: List<T>, nameOf: (T) -> String,
    run: suspend (T) -> Pair<String, String>
): List<Pair<String, String>> {
    val out = mutableListOf<Pair<String, String>>()
    var i = 0
    while (i < items.size) {
        if (crow142IsWriteTool(nameOf(items[i]))) {
            out += run(items[i]); i++
        } else {
            val batch = mutableListOf<T>()
            while (i < items.size &&
                !crow142IsWriteTool(nameOf(items[i]))) {
                batch += items[i]; i++
            }
            out += coroutineScope {
                batch.map { async { run(it) } }.map { it.await() }
            }
        }
    }
    return out
}

private val CROW142_CORE_TOOLS = setOf(
    "memory_recall", "memory_save", "computer_info",
    "computer_list", "computer_read", "current_time",
    "account_status", "crow_see", "task_contract",
    "quality_dashboard", "proactive_review")

private val CROW142_CATEGORY: Map<String, List<String>> = mapOf(
    "search" to listOf("search", "fetch", "wiki", "arxiv",
        "crossref", "stackoverflow", "hackernews", "wayback",
        "deep_", "web_", "tor_fetch", "social_fetch"),
    "fix" to listOf("github_", "analyze_", "run_", "linux_",
        "terminal", "computer_", "programming_sources",
        "consult_model", "project_understand", "apk_analyze",
        "linux_toolkit", "parallel_", "workflow"),
    "build" to listOf("github_", "build_", "analyze_",
        "run_", "linux_", "terminal", "computer_",
        "programming_sources", "consult_model",
        "project_understand", "parallel_"),
    "media" to listOf("create_", "media_", "youtube_",
        "visual_", "send_large"),
    "model_conversation" to listOf("model_conversation",
        "consult_model", "model_api_chat", "real_",
        "browser_", "full_browser", "headless_browser"),
    "switch_model" to listOf("model_conversation",
        "consult_model", "model_api_chat", "real_",
        "browser_", "full_browser"),
    "message_person" to listOf("social_conversation",
        "social_", "outreach", "browser_", "full_browser",
        "real_"),
    "ordinary" to listOf("memory_", "react_to", "current_time")
)

/**
 * Task-scoped tools: relevant subset instead of ~200 every round.
 * Unknown/task kinds keep the full set — never break a function
 * by hiding a tool it needs.
 */
fun crow142SelectTools(all: JSONArray, route: Crow142Route):
        JSONArray {
    val prefixes = CROW142_CATEGORY[route.kind] ?: return all
    val out = JSONArray()
    for (i in 0 until all.length()) {
        val def = all.optJSONObject(i) ?: continue
        val name = def.optJSONObject("function")
            ?.optString("name") ?: continue
        if (name in CROW142_CORE_TOOLS ||
            prefixes.any { name.startsWith(it) } ||
            name.startsWith("mcp__"))
            out.put(def)
    }
    return if (out.length() >= 5) out else all
}

// ---------- 4. Independent reviewer before delivery ----------

fun crow142Review(c: Crow142Contract, finalText: String,
                  evidence: List<String>): List<String> {
    val issues = mutableListOf<String>()
    issues += unsupportedClaims(finalText, evidence)
        .map { "ادعاء بلا دليل: $it" }
    val claimsDone = listOf("تم بنجاح", "خلصت", "اكتمل",
        "نفّذت", "نفذت", "أرسلت", "ثبّتت", "ثبتت")
        .any { finalText.contains(it) }
    if (c.kind != "ordinary" && claimsDone &&
        evidence.none {
            crow142StructuredResult("", it).status == "success" })
        issues += "إعلان إنجاز بلا أي دليل أداة ناجح " +
            "مقابل معايير قبول العقد"
    if (finalText.isBlank()) issues += "رد فارغ"
    return issues.distinct()
}

// ---------- 5. Semantic prioritised context ----------

private val CROW142_SYNONYMS: Map<String, List<String>> = mapOf(
    "بناء" to listOf("build", "ci", "actions", "apk"),
    "مستودع" to listOf("github", "repo", "كوميت"),
    "محادثه" to listOf("نقاش", "مراسله", "حوار", "رد"),
    "صوره" to listOf("image", "رسم", "بوستر"),
    "اغنيه" to listOf("youtube", "صوت", "مقطع"),
    "خطا" to listOf("فشل", "عطل", "مشكله", "error")
)

fun crow142SemanticScore(query: String, text: String): Int {
    val q = crow141Normalize(query)
    val t = crow141Normalize(text)
    var score = 0
    q.split(" ").filter { it.length >= 3 }.forEach { w ->
        if (t.contains(w)) score += 3
        CROW142_SYNONYMS[w]?.forEach { syn ->
            if (t.contains(crow141Normalize(syn))) score += 2 }
    }
    return score
}

/** Recent turns always; older turns only when semantically relevant. */
fun crow142SelectHistory(history: List<Msg>, userText: String):
        List<Msg> {
    val text = history.filter { it.kind == "text" }
    if (text.size <= 20) return text
    val recent = text.takeLast(14)
    val older = text.dropLast(14)
        .map { it to crow142SemanticScore(userText, it.text) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .take(6).map { it.first }
    return (older + recent).distinctBy { it.time }
        .sortedBy { it.time }
}

fun crow142PrioritizedContext(store: CrowStore,
                              userText: String): String {
    val lines = mutableListOf<String>()
    try {
        val mem = File(store.computer, "memory/memory.md")
        if (mem.exists()) lines += mem.readLines()
        val lessons = File(store.computer, "memory/lessons.md")
        if (lessons.exists()) lines += lessons.readLines()
    } catch (e: Throwable) { }
    val ranked = lines.filter { it.isNotBlank() }
        .map { it to crow142SemanticScore(userText, it) }
        .filter { it.second > 0 }
        .sortedByDescending { it.second }
        .take(8).map { redactSecrets(it.first).take(300) }
    if (ranked.isEmpty()) return ""
    return "\n[سياق ذو أولوية دلالية لطلب آرام الحالي]\n" +
        ranked.joinToString("\n") { "- $it" }
}

// ---------- 8. Quality metrics + «غلط» feedback ----------

private fun crow142MetricsFile(store: CrowStore) =
    File(store.computer, "memory/quality-metrics.jsonl")

fun crow142RecordMetric(store: CrowStore, event: String,
                        detail: String = "") {
    try {
        val f = crow142MetricsFile(store)
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("time", System.currentTimeMillis())
            .put("event", event)
            .put("detail", redactSecrets(detail).take(200))
            .toString() + "\n")
    } catch (e: Throwable) { }
}

fun crow142MetricsSummary(store: CrowStore): String {
    val counts = mutableMapOf<String, Int>()
    try {
        val f = crow142MetricsFile(store)
        if (f.exists()) f.forEachLine { line ->
            try {
                val e = JSONObject(line).optString("event")
                if (e.isNotBlank())
                    counts[e] = (counts[e] ?: 0) + 1
            } catch (e: Throwable) { }
        }
    } catch (e: Throwable) { }
    val (goldOk, goldTotal) = crow142GoldenScore()
    if (counts.isEmpty())
        return "لوحة قياس الغراب: لا مهام مسجلة بعد. " +
            "فهم القصد بالمجموعة الذهبية العراقية: " +
            "$goldOk/$goldTotal."
    return "لوحة قياس الغراب:\n" +
        counts.entries.sortedByDescending { it.value }
            .joinToString("\n") { "- ${it.key}: ${it.value}" } +
        "\n- فهم القصد بالمجموعة الذهبية العراقية: " +
        "$goldOk/$goldTotal"
}

/** «غلط» on a reply: instant lesson + golden case + metric. */
fun crow142WrongFeedback(store: CrowStore, reply: String): String {
    crow142RecordMetric(store, "wrong_feedback", reply.take(120))
    store.recordLesson(
        "آرام علّم رداً بأنه غلط: " + reply.take(160),
        "الرد لم يطابق قصده أو ادعى بلا دليل كافٍ",
        "قبل رد مشابه: تحقق من القصد والسياق والدليل " +
            "ومعايير قبول عقد المهمة")
    try {
        val f = File(store.computer, "memory/golden-cases.jsonl")
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("time", System.currentTimeMillis())
            .put("wrong_reply", redactSecrets(reply).take(500))
            .toString() + "\n")
    } catch (e: Throwable) { }
    return "سجّلتها غلطاً وتعلّمت منها فوراً يا آرام: " +
        "صارت درساً وحالة اختبار ذهبية، وما أكررها."
}

// ---------- Tools + Muse-style prompt note ----------

val CROW142_SENSITIVE = setOf<String>()

fun crow142Tools(all: JSONArray) {
    fun t(name: String, desc: String, props: JSONObject) {
        all.put(JSONObject().put("type", "function")
            .put("function", JSONObject().put("name", name)
                .put("description", desc)
                .put("parameters", JSONObject()
                    .put("type", "object")
                    .put("properties", props)
                    .put("required", JSONArray()))))
    }
    fun s(d: String) = JSONObject().put("type", "string")
        .put("description", d)
    t("task_contract",
        "اعرض عقد المهمة الحالي: قصد مؤكد ومعايير قبول وأدلة وحالة",
        JSONObject())
    t("quality_dashboard",
        "لوحة قياس جودة الغراب: مهام ناجحة/متعثرة وردود غلط وفهم قصد ذهبي",
        JSONObject())
    t("wrong_feedback",
        "سجّل رداً علّمه آرام غلطاً كدرس وحالة اختبار ذهبية فوراً",
        JSONObject().put("reply", s("نص الرد الغلط")))
}

fun crow142Tool(store: CrowStore, name: String,
                a: JSONObject): String? = when (name) {
    "task_contract" -> try {
        val f = crow142ContractFile(store)
        if (f.exists()) "عقد المهمة الحالي:\n" +
            redactSecrets(f.readText()).take(3000)
        else "لا عقد مهمة مسجل بعد؛ يبدأ مع طلب آرام التالي."
    } catch (e: Throwable) { "تعذّرت قراءة عقد المهمة." }
    "quality_dashboard" -> crow142MetricsSummary(store)
    "wrong_feedback" -> crow142WrongFeedback(store,
        a.optString("reply"))
    else -> null
}

fun crow142PromptNote(): String = """
نظامك 1.42 مثل Muse بقدر ما يتيحه هاتف أندرويد وعقلك Azure، دون كسر أي وظيفة قائمة: كل طلب عقد مهمة بقصد مؤكد ومعايير قبول ودليل لكل خطوة، وموجه قصد واحد، ونتائج أدوات بنيوية، وأدوات مختارة حسب المهمة، وكتابات متسلسلة وقراءات متوازية، ومراجع مستقل يقارن نتيجتك بالعقد قبل التسليم، وذاكرة دلالية وسياق بأولوية، ومبادرة استباقية وحاسوب حي وبطاقات موافقة وحالة عمل حية ومهام مجدولة ومتتبعة ومهارات وموصلات وعمل بالخلفية واستئناف. حرارة هندسية منخفضة ودقة مهندس خبير: خطط، نفّذ بأداة، تحقق، راجع، ثم سلّم بدليل أو بعائق حقيقي وسببه وخطوته التالية. حد صادق: سقف ذكائك نموذجك ومفتاح آرام وشبكته، ولا روت هاتف ولا Docker حقيقي ولا عمل دون نت فعلياً.
""".trimIndent()

// ---------- Anti-repetition: never say the same thing twice ----------

/**
 * Near-duplicate by normalised token overlap (Jaccard >= 0.75 or
 * one contains the other). Aram live: the stall note repeated
 * almost verbatim twice — exact-match dedupe was not enough.
 */
fun crow142IsNearDuplicate(a: String, b: String): Boolean {
    val na = crow141Normalize(a)
    val nb = crow141Normalize(b)
    if (na.isBlank() || nb.isBlank()) return false
    if (na == nb) return true
    if (na.length >= 30 && nb.length >= 30 &&
        (na.contains(nb) || nb.contains(na))) return true
    val ta = na.split(" ").filter { it.length >= 2 }.toSet()
    val tb = nb.split(" ").filter { it.length >= 2 }.toSet()
    if (ta.size < 4 || tb.size < 4) return false
    val inter = ta.intersect(tb).size.toDouble()
    val union = ta.union(tb).size.toDouble()
    return union > 0 && inter / union >= 0.75
}

/** A status/reminder is sent only with genuinely new content. */
fun crow142ShouldSendStatus(text: String,
                            recentCrowTexts: List<String>): Boolean =
    recentCrowTexts.takeLast(8).none {
        crow142IsNearDuplicate(text, it) }

fun crow142RepetitionIssue(finalText: String,
                           recentCrowTexts: List<String>): String? =
    if (recentCrowTexts.takeLast(6).any {
            crow142IsNearDuplicate(finalText, it) })
        "تكرار نفس الكلام السابق تقريباً؛ اكتب تحديثاً " +
            "بمضمون جديد فعلاً أو اختصر لما تغيّر فقط"
    else null
