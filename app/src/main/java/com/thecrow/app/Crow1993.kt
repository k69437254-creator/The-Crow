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
        files: Map<String, String>): String {
    val ctx = crow1993ContextFiles(log, files)
    return buildString {
        append("أنت DeepSeek، مرجع تقني دقيق لوكيل اسمه الغراب. ")
        append("فشل إصلاح بناء تطبيق أندرويد مولّد ")
        append(failedRepairs).append(" مرات. أريد الإصلاح ")
        append("الدقيق فقط، دون أي نقاش أو شرح أو مقدمات.\n")
        append("التطبيق: ").append(appName)
        append(" — المستودع نفسه: ").append(repo).append("\n\n")
        append("سبب الفشل الحقيقي من سجل CI:\n")
        append(crow1993FailureReason(log)).append("\n\n")
        append("ملفات المشروع ذات الصلة (المحتوى الحالي):\n")
        if (ctx.isEmpty()) append("(لا ملفات سياق متاحة)\n")
        ctx.forEach { (path, body) ->
            append("\n--- ").append(path).append(" ---\n")
            append(body).append("\n")
        }
        append("\nأعد JSON فقط بهذا الشكل حصراً، بلا أي نص قبله ")
        append("أو بعده وبلا أسوار كود:\n")
        append("{\"files\":{\"relative/path\":\"المحتوى الكامل ")
        append("الجديد للملف\"}}\n")
        append("قواعد: الملفات اللازمة للإصلاح فقط وبمحتواها ")
        append("الكامل، مسارات نسبية داخل المشروع، لا أسرار ولا ")
        append("مفاتيح ولا توكنات، لا حذف ملفات، لا مساس ")
        append("بالرخص أو CROW_NOTICE.md أو ملفات workflow، ")
        append("وحافظ على هوية التطبيق ووظائفه.")
    }
}

/** Validate DeepSeek's exact-fix patch before it touches the
 *  repo: safe relative paths only, no workflow/licence/secret
 *  files, no secret-looking content, bounded, changed only. */
fun crow1993ParsePatch(answer: String,
        files: Map<String, String>): Map<String, String> {
    val start = answer.indexOf('{')
    val end = answer.lastIndexOf('}')
    if (start < 0 || end <= start) return emptyMap()
    val obj = try {
        JSONObject(answer.substring(start, end + 1))
            .optJSONObject("files") ?: return emptyMap()
    } catch (e: Throwable) { return emptyMap() }
    val out = LinkedHashMap<String, String>()
    var total = 0
    val keys = obj.keys()
    while (keys.hasNext() && out.size < 12) {
        val path = keys.next().trim().trimStart('/')
        val content = obj.optString(path)
        val lower = path.lowercase()
        val unsafe = path.isBlank() || content.isBlank() ||
            path.contains('\\') ||
            path.split('/').any { it == ".." || it == "." } ||
            lower.startsWith(".git/") ||
            lower.startsWith(".github/workflows/") ||
            lower == "crow_notice.md" ||
            lower.startsWith("licenses/") ||
            lower.endsWith("local.properties") ||
            lower.endsWith("google-services.json") ||
            lower.endsWith(".jks") || lower.endsWith(".keystore") ||
            content.startsWith("base64:") ||
            content.length > 120000 ||
            redactSecrets(content) != content
        if (unsafe || files[path] == content) continue
        total += content.length
        if (total > 300000) break
        out[path] = content
    }
    return out
}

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
        val prompt = crow1993ConsultPrompt(appName, repo,
            failedRepairs, log, files)
        val body = JSONObject()
            .put("model", store.azureModel)
            .put("messages", JSONArray()
                .put(JSONObject().put("role", "system")
                    .put("content",
                        "أجب بالإصلاح الدقيق فقط بصيغة JSON " +
                            "المطلوبة، بلا نقاش."))
                .put(JSONObject().put("role", "user")
                    .put("content", prompt)))
            .put("temperature", 0)
            .put("max_tokens", 8000)
        val (code, resp) = Http.request(chatUrlFor(endpoint),
            "POST", body.toString(),
            mapOf("api-key" to key,
                "Authorization" to "Bearer $key",
                "Content-Type" to "application/json"), 120000)
        if (code !in 200..299) {
            crow1996RecordConsult(store, repo, failedRepairs,
                "failed", "HTTP $code")
            crow19914ShowConsultReply(emptyList(), "HTTP $code")
            LiveWork.log("استشارة DeepSeek تعذّرت",
                "رفض العقل الطلب (HTTP $code)؛ أكمل " +
                    "الإصلاح المتصاعد بنفس المستودع", "step")
            return emptyMap()
        }
        val answer = parseAssistantText(resp).orEmpty()
        // 1.99.6: irrelevant/placeholder patches (build.rs/
        // proto for an Android app) are rejected whole.
        val patch = crow1996PatchRelevant(
            crow1993ParsePatch(answer, files), files, log)
        if (patch.isEmpty()) {
            crow1996RecordConsult(store, repo, failedRepairs,
                "rejected", "رد بلا رقعة صالحة ذات صلة بالمستودع وسبب الفشل")
            crow19914ShowConsultReply(emptyList())
            LiveWork.log("استشارة DeepSeek بلا رقعة صالحة",
                "الرد لم يحمل إصلاحاً قابلاً للتطبيق؛ أكمل " +
                    "الإصلاح المتصاعد بنفس المستودع", "step")
            return emptyMap()
        }
        store.recordLesson(
            "فشل بناء $repo بعد $failedRepairs إصلاحات",
            crow1993FailureReason(log).take(200),
            "استشر DeepSeek مرة واحدة بالسبب الحقيقي، خذ " +
                "الإصلاح الدقيق فقط وطبّقه بنفس المستودع")
        Crow1999Progress.emit(
            "راسلت DeepSeek بسبب الفشل الحقيقي وأخذت منه " +
                "الإصلاح الدقيق فقط — مسجل بسجل الاستشارة")
        crow1996RecordConsult(store, repo, failedRepairs,
            "replied", "رقعة ${patch.size} ملفاً: " +
                patch.keys.joinToString("، "))
        crow19914ShowConsultReply(patch.keys.toList())
        LiveWork.log("أخذ الإصلاح الدقيق من DeepSeek",
            "رقعة ${patch.size} ملفاً: " +
                patch.keys.joinToString("، ") +
                " — يذهب يصلحها بنفس المستودع الآن", "step")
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
