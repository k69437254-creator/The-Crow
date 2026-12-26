package com.thecrow.app

import org.json.JSONArray
import org.json.JSONObject

// 1.99.3 (آرام): «اجعل عند الاصلاح الخامس الفاشل يقوم
// بمراسلة ديب سيك ويرسل له سبب الفشل ويأخذ منه الاصلاح
// الدقيق، دون الاستمرار بنقاش طويل فقط اخذ الحل، ويذهب
// يصلحه». Deterministic in the repair loop itself, not prompt
// wording: when the fifth pushed repair has failed, ONE message
// goes to his brain (Azure DeepSeek-V4-Pro) carrying the real
// failure reason from the CI log (secret-redacted), the exact
// fix comes back as a JSON file patch only — no long discussion
// — is validated, applied in the same repo, and the ladder
// keeps going until literal success. A failed consult never
// stops repair; the escalating ladder continues.

const val CROW1993_BATCH = true
// 1.99.17 (آرام): superseded — DeepSeek now at attempt 10,
// Crow Power from attempt 2 on every failure (Crow19917).
const val CROW1993_CONSULT_AFTER_FAILED_REPAIRS = 10

/** Consult DeepSeek once the tenth repair has failed (and on
 *  each later real failure, with the new reason — one short
 *  consult each, never a discussion). Pure. */
fun crow1993ShouldConsultDeepSeek(failedRepairs: Int,
        conclusion: String, stopLatched: Boolean): Boolean =
    failedRepairs >= CROW1993_CONSULT_AFTER_FAILED_REPAIRS &&
        (conclusion == "failure" || conclusion == "timed_out") &&
        !stopLatched

/** The real failure reason from the CI log: error-bearing lines
 *  only, secret-redacted, bounded. Pure. */
fun crow1993FailureReason(log: String): String {
    val markers = listOf("error", "failed", "failure", "exception",
        "what went wrong", "could not", "unresolved", "e: ",
        "خطوة فاشلة", "exit code", "build failed")
    val lines = redactSecrets(log).lines()
        .map { it.trim() }.filter { it.isNotBlank() }
    val hits = lines.filter { line ->
        markers.any { line.lowercase().contains(it) } }
    val chosen = (hits.ifEmpty { lines }).takeLast(45)
    return chosen.joinToString("\n").take(6000)
        .ifBlank { "البناء انتهى بفشل دون سطر خطأ ظاهر في السجل." }
}

/** Files worth showing DeepSeek: ones named in the log, build
 *  system files, and entry sources — bounded, redacted, never
 *  binary/base64, never licences (attribution stays untouched). */
fun crow1993ContextFiles(log: String,
        files: Map<String, String>): Map<String, String> {
    val low = log.lowercase()
    val buildNames = setOf("build.gradle", "build.gradle.kts",
        "settings.gradle", "settings.gradle.kts", "pubspec.yaml",
        "gradle.properties", "androidmanifest.xml",
        "mainactivity.kt", "main.dart")
    val picked = LinkedHashMap<String, String>()
    var budget = 30000
    for ((path, content) in files) {
        if (budget <= 0) break
        if (content.startsWith("base64:") ||
            path == "CROW_NOTICE.md" ||
            path.startsWith("licenses/")) continue
        val name = path.substringAfterLast('/').lowercase()
        if (low.contains(path.lowercase()) || low.contains(name) ||
            name in buildNames) {
            val body = redactSecrets(content).take(minOf(9000, budget))
            picked[path] = body
            budget -= body.length
        }
    }
    return picked
}

/** One-shot consult prompt: exact fix only, JSON patch only. */
fun crow1993ConsultPrompt(appName: String, repo: String,
        failedRepairs: Int, log: String,
        files: Map<String, String>,
        remaining: List<Crow19928Error> = emptyList()):
        String =
    // 1.99.35: error lines only + tiny excerpts — never
    // the giant log, never whole context files.
    crow19935ConsultPrompt("DeepSeek", appName, repo,
        failedRepairs, log, files, remaining) +
        "\nدون أي نقاش. حافظ على هوية التطبيق ووظائفه."

/** Validate an exact-fix answer before it touches the
 *  repo. 1.99.34: ONLY line edits are accepted — a
 *  full-file {"files":...} rewrite from DeepSeek or the
 *  guardian is refused whole (the live 15-repair loop). */
fun crow1993ParsePatch(answer: String,
        files: Map<String, String>): Map<String, String> =
    crow19934ParseLineEdits(answer, files)

/** The one real message to DeepSeek (his Azure brain). Returns
 *  the validated patch; empty on any failure so the ladder
 *  continues — never a claim without the HTTP result. The key
 *  rides only in the auth headers, never in the message. */
suspend fun crow1993ConsultDeepSeek(store: CrowStore,
        appName: String, repo: String, failedRepairs: Int,
        log: String, files: Map<String, String>):
        Map<String, String> {
    val key = store.secrets.get("azure_key")
    val endpoint = store.azureEndpoint.trim()
        .replace(Regex("\\s+"), "")
    if (key.isBlank() || endpoint.isBlank()) {
        crow1996RecordConsult(store, repo, failedRepairs,
            "failed", "عقل الغراب غير مربوط بعد")
        LiveWork.log("استشارة DeepSeek تعذّرت",
            "عقل الغراب غير مربوط بعد؛ أكمل الإصلاح " +
                "المتصاعد بنفس المستودع دون توقف", "step")
        return emptyMap()
    }
    crow1996RecordConsult(store, repo, failedRepairs,
        "attempted", "رسالة واحدة بسبب الفشل الحقيقي من سجل CI")
    // 1.99.14 (آرام): the consult is VISIBLE as it happens —
    // «يجري محادثة» in the header and the actual conversation
    // on the computer screen. No claim without this.
    crow19914ShowConsult(repo, failedRepairs,
        crow1993FailureReason(log))
    LiveWork.log("يراسل DeepSeek بسبب الفشل",
        "فشل الإصلاح العاشر؛ رسالة واحدة بالسبب الحقيقي " +
            "لأخذ الإصلاح الدقيق فقط دون نقاش طويل", "step")
    return try {
        // 1.99.34: line edits only, strict verify before any
        // push; one remaining error = no push, back to
        // DeepSeek with the exact remaining in the same round.
        var remaining19934 = emptyList<Crow19928Error>()
        val rejected19941 =
            crow19948LoadRejected(store, repo)
        var patch: Map<String, String> = emptyMap()
        var httpCode19934 = 0
        for (round19934 in 1..crow19928MaxVerifyRounds()) {
            var prompt = crow1993ConsultPrompt(appName, repo,
                failedRepairs, log, files, remaining19934) +
                crow19941RejectedNote(rejected19941)
            if (remaining19934.isNotEmpty())
                prompt += "\nتصحيحك السابق لم يُتحقق منه: " +
                    "ما يزال ناقصاً " +
                    remaining19934.joinToString("، ") {
                        it.symbol.ifBlank { it.text } } +
                    ". لن أرفع؛ عرّف كل مرجع ناقص فعلاً " +
                    "بتصحيح سطر بسطر فقط." +
                    crow19941RejectedNote(rejected19941)
            val body = JSONObject()
                .put("model", store.azureModel)
                .put("messages", JSONArray()
                    .put(JSONObject().put("role", "system")
                        .put("content",
                            "أجب بتصحيح سطر بسطر فقط بصيغة " +
                                "edits المطلوبة، ممنوع إعادة " +
                                "كتابة ملف كاملاً، بلا نقاش."))
                    .put(JSONObject().put("role", "user")
                        .put("content", prompt)))
                .put("temperature", 0)
                .put("max_tokens", 3000)
            val (code, resp) = Http.request(
                chatUrlFor(endpoint), "POST", body.toString(),
                mapOf("api-key" to key,
                    "Authorization" to "Bearer $key",
                    "Content-Type" to "application/json"),
                120000)
            if (code !in 200..299) {
                httpCode19934 = code
                break
            }
            val answer = parseAssistantText(resp).orEmpty()
            // 1.99.41: repeat of a rejected correction is
            // refused BEFORE parsing or applying it.
            if (crow19941IsRejectedRepeat(answer,
                    rejected19941)) {
                remaining19934 = listOf(Crow19928Error(
                    "", 0, "", crow19941RepeatRefusal()))
                continue
            }
            // 1.99.6/34: irrelevant, placeholder or full-file
            // rewrites are rejected whole.
            val raw = crow1996PatchRelevant(
                crow1993ParsePatch(answer, files), files, log)
            if (raw.isEmpty()) {
                crow19948RecordRejected(store, repo,
                    answer, rejected19941)
                remaining19934 = listOf(Crow19928Error(
                    "", 0, "",
                    "edits فارغة أو رد بلا تصحيح سطر بسطر صالح — مرفوض فوراً"))
                continue
            }
            val repair = crow19934AutoRepair(log, files, raw)
            remaining19934 = repair.remaining
            val full = crow19930FullBuildProblems(
                files + repair.patch)
            if (remaining19934.isEmpty() && full.isEmpty()) {
                patch = repair.patch
                break
            }
            if (remaining19934.isEmpty())
                remaining19934 = full.map {
                    Crow19928Error("", 0, "", it) }
            crow19948RecordRejected(store, repo,
                    answer, rejected19941)
        }
        if (httpCode19934 != 0) {
            crow1996RecordConsult(store, repo, failedRepairs,
                "failed", "HTTP $httpCode19934")
            crow19914ShowConsultReply(emptyList(),
                "HTTP $httpCode19934")
            LiveWork.log("استشارة DeepSeek تعذّرت",
                "رفض العقل الطلب (HTTP $httpCode19934)؛ " +
                    "أكمل الإصلاح المتصاعد بنفس المستودع",
                "step")
            return emptyMap()
        }
        if (patch.isEmpty()) {
            crow1996RecordConsult(store, repo, failedRepairs,
                "rejected",
                "رد بلا تصحيح سطر بسطر متحقق منه")
            crow19914ShowConsultReply(emptyList())
            LiveWork.log("استشارة DeepSeek بلا تصحيح متحقق",
                "لم يختفِ الخطأ فعلاً فلا رفع؛ أكمل " +
                    "الإصلاح المتصاعد بنفس المستودع", "step")
            return emptyMap()
        }
        store.recordLesson(
            "فشل بناء $repo بعد $failedRepairs إصلاحات",
            crow1993FailureReason(log).take(200),
            "استشر DeepSeek بالسبب الحقيقي، خذ تصحيح " +
                "سطر بسطر فقط، تحقق أن الخطأ اختفى، " +
                "ثم طبّقه بنفس المستودع")
        Crow1999Progress.emit(
            "راسلت DeepSeek بسبب الفشل الحقيقي وأخذت منه " +
                "تصحيحاً سطراً بسطر متحققاً منه — مسجل " +
                "بسجل الاستشارة")
        crow1996RecordConsult(store, repo, failedRepairs,
            "replied", "تصحيح ${patch.size} ملفاً: " +
                patch.keys.joinToString("، "))
        crow19914ShowConsultReply(patch.keys.toList())
        LiveWork.log("أخذ التصحيح الدقيق من DeepSeek",
            "تصحيح سطر بسطر متحقق منه (${patch.size} " +
                "ملفاً: " + patch.keys.joinToString("، ") +
                ") — يذهب يصلحها بنفس المستودع الآن", "step")
        patch
    } catch (e: Throwable) {
        crow1996RecordConsult(store, repo, failedRepairs,
            "failed", "تعذّر الاتصال بالعقل")
        crow19914ShowConsultReply(emptyList(),
            "تعذّر الاتصال بالعقل")
        LiveWork.log("استشارة DeepSeek تعذّرت",
            "تعذّر الاتصال بالعقل؛ أكمل الإصلاح المتصاعد " +
                "بنفس المستودع دون توقف", "step")
        emptyMap()
    }
}

fun crow1993PromptNote(): String =
    "\nقاعدة آرام الملزمة (1.99.17): عند فشل الإصلاح العاشر " +
    "لبناء التطبيق المولّد تراسل DeepSeek (عقلك) مرة واحدة " +
    "بسبب الفشل الحقيقي من سجل CI منقّى من الأسرار، وتأخذ " +
    "الإصلاح الدقيق فقط دون نقاش طويل، ثم تذهب تصلحه بنفس " +
    "المستودع وتستمر حتى ينجح البناء حرفياً. هذا مدمج " +
    "حتمياً في حلقة الإصلاح نفسها.\n"
