package com.thecrow.app

import org.json.JSONArray
import org.json.JSONObject

const val CROW_WELCOME = "أهلًا سيدي أنا الغراب من تطوير آرام أويال أنا وكيل ذكاء اصطناعي متطور جدًا، صُمِمَت للمهمات الحساسة والكبيرة، يمكنك ربطي بحسابك على Github من خلال الاعدادات، كذلك قم بربط Api key الخاص بنموذجك العقل الذي سأعمل من خلاله لتلبية رغباتك."

/** Pure no-key reply for ordinary chat (null = a direct tool command). Never throws. */
fun localReplyFor(text: String): String? {
    val t = text.trim()
    if (t.startsWith("ابحث") || t.startsWith("/بحث") || t.startsWith("http") ||
        t.contains("ملفات") || t.contains("مستودعات") ||
        t.contains("خدمات") || t.startsWith("بصمة") || t.startsWith("هاش")) return null
    return "أنا الغراب. عقلي الكامل يحتاج مفتاحك: افتح «الإعدادات» في أعلى المحادثة وأضف نقطة نهاية ومفتاح Azure DeepSeek-V4-Pro (الافتراضي) أو مفتاح DeepSeek/OpenAI بنفسك، ويُحفظ مشفراً على جهازك فقط. " +
        "وبدون مفتاح أقدر الآن: «ابحث عن …»، أفتح أي رابط ترسله، أعرض «ملفات» حاسوبي، و«مستودعات» GitHub إن أضفت token من الإعدادات."
}


/** Detect a creation request (image/video/audio/file) even when phrased vaguely. */
fun mediaIntent(text: String): Pair<String, String>? {
    val t = text.trim()
    val lower = t.lowercase()
    fun subject(vararg markers: String): String {
        var out = t
        markers.forEach { out = out.replace(it, " ", ignoreCase = true) }
        out = out.replace(Regex("(?i)اصنع|انشئ|أنشئ|اعمل|سوّي|سوي|ارسم|صمّم|صمم|ولّد|ولد|create|make|draw|generate|design|please|لي|من فضلك|رجاءً|رجاء"), " ")
            .replace(Regex("\\s+"), " ").trim(' ', ':', '،', '.', '؟', '?')
        return out.ifBlank { t }
    }
    val imageWords = listOf("صورة","صور","ارسم","رسم","image","picture","photo","draw","poster","بوستر","لوحة")
    val videoWords = listOf("فيديو","مقطع","video","clip","انيميشن","أنيميشن")
    val audioWords = listOf("صوت","صوتي","تسجيل","اقرأ بصوت","voice","audio","sound","نطق")
    val fileWords = listOf("ملف","file","مستند","document")
    val threeDWords = listOf("3d","ثلاثي الأبعاد","ثلاثي الابعاد","مجسم","نموذج ثلاثي")
    val verbs = listOf("اصنع","انشئ","أنشئ","اعمل","سوّي","سوي","ارسم","صمّم","صمم","ولّد","ولد",
        "ارسل","أرسل","ابعث","اعطني","أعطني","اقرأ","create","make","draw","generate","design","send")
    val startsWithMedia = (videoWords + imageWords + audioWords + fileWords + threeDWords).any { lower.startsWith(it) }
    if (verbs.none { lower.contains(it) } && !startsWithMedia) return null
    if (lower.contains("ملفات حاسوب") || lower.trim() == "ملفات") return null
    return when {
        threeDWords.any { lower.contains(it) } -> "3d" to subject("3d","ثلاثي الأبعاد","مجسم")
        videoWords.any { lower.contains(it) } -> "video" to subject("فيديو","مقطع","video","clip")
        imageWords.any { lower.contains(it) } -> "image" to subject("صورة","صور","image","picture","photo","بوستر","لوحة")
        audioWords.any { lower.contains(it) } -> "audio" to subject("صوت","صوتي","تسجيل","voice","audio","sound")
        fileWords.any { lower.contains(it) } -> "file" to subject("ملف","file","مستند","document")
        else -> null
    }
}

/** True when آرام sends a GitHub link asking to install it as a skill. */
fun isSkillInstallRequest(text: String): Boolean {
    val t = text.lowercase()
    return t.contains("github.com") &&
        listOf("مهارة","مهاره","ثبّت","ثبت","install","skill").any { t.contains(it) }
}

data class GithubRef(val owner: String, val repo: String, val ref: String, val path: String)

fun parseGithubUrl(url: String): GithubRef? {
    val m = Regex("github\\.com/([^/\\s]+)/([^/\\s#?]+)(?:/(?:blob|tree)/([^/\\s#?]+)(?:/([^\\s#?]+))?)?")
        .find(url) ?: return null
    return GithubRef(m.groupValues[1], m.groupValues[2].removeSuffix(".git"),
        m.groupValues[3].ifBlank { "main" }, m.groupValues[4].trim('/'))
}

/** Extract name/description/instructions from a SKILL.md/README (pure, testable). */
fun parseSkillMarkdown(md: String, fallbackName: String): Triple<String, String, String> {
    var name = ""; var desc = ""
    val fm = Regex("(?s)^---\\s*\\n(.*?)\\n---").find(md.trimStart())
    fm?.groupValues?.get(1)?.lines()?.forEach { line ->
        val k = line.substringBefore(':').trim().lowercase()
        val v = line.substringAfter(':', "").trim().trim('"', '\'')
        if (k == "name") name = v
        if (k == "description") desc = v
    }
    val body = if (fm != null) md.trimStart().substring(fm.range.last + 1).trim() else md.trim()
    if (name.isBlank()) name = Regex("(?m)^#\\s+(.+)$").find(body)?.groupValues?.get(1)?.trim()
        ?: fallbackName
    if (desc.isBlank()) desc = body.lines().map { it.trim() }
        .firstOrNull { it.length > 20 && !it.startsWith("#") && !it.startsWith("!") }
        ?.take(220) ?: "مهارة مثبتة من GitHub"
    val instructions = body.take(6000).ifBlank { desc }
    return Triple(name.take(80), desc.take(300), instructions)
}

/**
 * Read a skill from GitHub (repo SKILL.md/README or a direct file) via REST/raw.
 * Returns the parsed skill; installing still needs آرام's approval card, and no
 * external code from the repo is ever executed automatically.
 */
suspend fun fetchSkillFromGitHub(store: CrowStore, url: String): Pair<CrowSkill, String>? {
    val ref = parseGithubUrl(url) ?: return null
    val token = store.secrets.get("github_token")
    val candidates = when {
        ref.path.endsWith(".md", true) -> listOf(ref.path)
        ref.path.isNotBlank() -> listOf("${ref.path}/SKILL.md", "${ref.path}/README.md")
        else -> listOf("SKILL.md", "README.md", "skill.md", ".github/SKILL.md")
    }
    for (path in candidates) {
        try {
            val api = "https://api.github.com/repos/${ref.owner}/${ref.repo}/contents/$path?ref=${ref.ref}"
            val headers = mutableMapOf("Accept" to "application/vnd.github.raw+json")
            if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
            var (code, body) = Http.request(api, headers = headers, timeoutMs = 30000)
            if (code !in 200..299 || body.isBlank()) {
                val raw = "https://raw.githubusercontent.com/${ref.owner}/${ref.repo}/${ref.ref}/$path"
                val r = Http.request(raw, timeoutMs = 30000); code = r.first; body = r.second
            }
            if (code in 200..299 && body.isNotBlank()) {
                val (name, desc, instructions) = parseSkillMarkdown(body, ref.repo)
                val skill = CrowSkill(
                    id = "github_${ref.owner}_${ref.repo}".lowercase().replace(Regex("[^a-z0-9_]+"), "_"),
                    name = name, description = desc, instructions = instructions,
                    whenToUse = "عند مطابقة طلب آرام لوصف المهارة: $desc", enabled = true)
                return skill to "https://github.com/${ref.owner}/${ref.repo}/blob/${ref.ref}/$path"
            }
        } catch (e: Throwable) { /* try next candidate */ }
    }
    return null
}

fun extractUrl(text: String): String? =
    Regex("https?://[^\\s<>\"']+").find(text)?.value?.trimEnd('.', '،', ')', ']')

fun chatUrlFor(base: String): String {
    val b = base.trim().trimEnd('/')
    return if (b.endsWith("/chat/completions")) b else "$b/chat/completions"
}

/** Extract assistant text from a chat-completions body; null when absent/malformed. */
fun parseAssistantText(resp: String): String? = try {
    JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)
        ?.optJSONObject("message")?.optString("content")?.trim()?.ifBlank { null }
} catch (e: Throwable) { null }

/**
 * Real connection test with values the owner typed (never stored in code).
 * Returns a human result; network/HTTP failures are reported, never thrown.
 */
suspend fun testConnection(providerId: String, endpoint: String, key: String, model: String): String {
    if (key.isBlank()) return "أدخل المفتاح أولاً ثم اختبر."
    return try {
        when (providerId) {
            "github" -> {
                val (code, body) = Http.request("https://api.github.com/user", headers = mapOf(
                    "Authorization" to "Bearer $key", "Accept" to "application/vnd.github+json"), timeoutMs = 20000)
                if (code == 200) "GitHub متصل ✓ الحساب: " + JSONObject(body).optString("login")
                else "GitHub رفض الاتصال (HTTP $code). تحقق من الـtoken وصلاحياته."
            }
            "azure" -> {
                if (endpoint.isBlank()) return "أدخل نقطة نهاية Azure أولاً ثم اختبر."
                val body = JSONObject().put("model", model.ifBlank { "DeepSeek-V4-Pro" })
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
                    .put("max_tokens", 1)
                val (code, resp) = Http.request(chatUrlFor(endpoint), "POST", body.toString(),
                    mapOf("api-key" to key, "Authorization" to "Bearer $key",
                        "Content-Type" to "application/json"), 25000)
                if (code in 200..299) "Azure DeepSeek-V4-Pro متصل ✓ (HTTP $code)"
                else "Azure رفض الاتصال (HTTP $code): ${resp.take(220)}"
            }
            else -> {
                val p = PROVIDERS.first { it.id == providerId }
                val (code, _) = Http.request("${p.base}/models",
                    headers = mapOf("Authorization" to "Bearer $key"), timeoutMs = 20000)
                if (code == 200) "${p.name} متصل ✓" else "${p.name} رفض الاتصال (HTTP $code). تحقق من المفتاح."
            }
        }
    } catch (e: Throwable) { "تعذّر الاتصال: ${e.message ?: e.javaClass.simpleName}. تحقق من الشبكة ونقطة النهاية." }
}

data class Provider(val id: String, val name: String, val base: String, val keyName: String, val fallbackModels: List<String>)
val PROVIDERS = listOf(
    // Azure (OpenAI-compatible) is the primary/default provider. Endpoint and key are
    // entered by the owner in Settings; nothing private is hardcoded here.
    Provider("azure", "Azure DeepSeek-V4-Pro", "", "azure_key",
        listOf("DeepSeek-V4-Pro")),
    Provider("deepseek", "DeepSeek", "https://api.deepseek.com", "deepseek_key",
        listOf("deepseek-chat", "deepseek-reasoner")),
    Provider("openai", "OpenAI", "https://api.openai.com/v1", "openai_key",
        listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini", "o4-mini"))
)

suspend fun fetchModels(p: Provider, key: String): List<String> {
    if (key.isBlank() || p.id == "azure") return p.fallbackModels
    return try {
        val (code, body) = Http.request("${p.base}/models", headers = mapOf("Authorization" to "Bearer $key"))
        if (code != 200) return p.fallbackModels
        val data = JSONObject(body).optJSONArray("data") ?: return p.fallbackModels
        val ids = (0 until data.length()).map { data.getJSONObject(it).optString("id") }.filter { it.isNotBlank() }.sorted()
        ids.ifEmpty { p.fallbackModels }
    } catch (e: Exception) { p.fallbackModels }
}

private fun tool(name: String, desc: String, props: JSONObject, required: List<String>): JSONObject =
    JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", name).put("description", desc)
        .put("parameters", JSONObject().put("type", "object").put("properties", props)
            .put("required", JSONArray(required))))

private fun s(desc: String) = JSONObject().put("type", "string").put("description", desc)
private fun b(desc: String) = JSONObject().put("type", "boolean").put("description", desc)

fun crowTools(): JSONArray = JSONArray()
    .put(tool("web_search", "ابحث في الإنترنت بحرية متى احتجت معلومة حديثة أو عميقة",
        JSONObject().put("query", s("استعلام البحث")), listOf("query")))
    .put(tool("web_fetch", "افتح صفحة ويب واقرأ نصها مع المصدر",
        JSONObject().put("url", s("الرابط الكامل")), listOf("url")))
    .put(tool("computer_list", "اعرض ملفات حاسوبك (workspace/projects/logs/memory)",
        JSONObject().put("path", s("المسار")), emptyList()))
    .put(tool("computer_read", "اقرأ ملفاً من حاسوبك", JSONObject().put("path", s("المسار")), listOf("path")))
    .put(tool("computer_write", "اكتب ملفاً/كوداً في حاسوبك (يحتاج موافقة آرام)",
        JSONObject().put("path", s("المسار")).put("content", s("المحتوى الكامل")), listOf("path", "content")))
    .put(tool("computer_delete", "احذف ملفاً من حاسوبك (يحتاج موافقة آرام)",
        JSONObject().put("path", s("المسار")), listOf("path")))
    .put(tool("terminal", "نفّذ أمر shell في حاسوبك داخل حدود Android (يحتاج موافقة آرام)",
        JSONObject().put("command", s("الأمر")), listOf("command")))
    .put(tool("github_me", "تحقق من حساب GitHub المرتبط", JSONObject(), emptyList()))
    .put(tool("github_list_repos", "اعرض مستودعات آرام على GitHub", JSONObject(), emptyList()))
    .put(tool("github_get_file", "اقرأ ملفاً من مستودع GitHub",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")).put("path", s("المسار")).put("ref", s("فرع اختياري")),
        listOf("owner", "repo", "path")))
    .put(tool("github_put_file", "ارفع/حدّث ملفاً في مستودع GitHub (يحتاج موافقة آرام)",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")).put("path", s("المسار"))
            .put("content", s("المحتوى الكامل")).put("message", s("رسالة الكوميت")).put("branch", s("فرع اختياري")),
        listOf("owner", "repo", "path", "content", "message")))
    .put(tool("github_create_repo", "أنشئ مستودعاً جديداً في حساب آرام (يحتاج موافقة آرام)",
        JSONObject().put("name", s("الاسم")).put("description", s("الوصف")).put("private", b("خاص؟")),
        listOf("name")))
    .put(tool("github_create_branch", "أنشئ فرعاً في مستودع (يحتاج موافقة آرام)",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")).put("branch", s("الفرع الجديد")).put("from", s("من فرع")),
        listOf("owner", "repo", "branch", "from")))
    .put(tool("github_list_commits", "اعرض آخر كوميتات مستودع",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")).put("branch", s("فرع اختياري")),
        listOf("owner", "repo")))
    .put(tool("memory_save", "احفظ حقيقة/تفضيلاً مهماً في ذاكرتك الطويلة",
        JSONObject().put("note", s("الملاحظة")), listOf("note")))
    .put(tool("create_image", "أنشئ صورة حقيقية تظهر في المحادثة (توليد عبر مفتاح OpenAI إن وجد، وإلا خدمة Pollinations المجانية دون مفتاح، ورسم محلي عند فشلها). اكتب الوصف بالإنجليزية مفصلاً لأفضل نتيجة",
        JSONObject().put("prompt", s("وصف الصورة بالتفصيل")), listOf("prompt")))
    .put(tool("create_video", "أنشئ فيديو MP4 حقيقياً يظهر في المحادثة من وصف/نص",
        JSONObject().put("prompt", s("وصف الفيديو ونصه")), listOf("prompt")))
    .put(tool("create_audio", "أنشئ ملفاً صوتياً حقيقياً يقرأ النص بصوت الغراب ويظهر في المحادثة",
        JSONObject().put("text", s("النص المنطوق")), listOf("text")))
    .put(tool("create_file", "أنشئ ملفاً حقيقياً (نص/كود/HTML/CSV/JSON...) يظهر في المحادثة للفتح والمشاركة",
        JSONObject().put("name", s("اسم الملف مع الامتداد")).put("content", s("المحتوى الكامل")),
        listOf("name", "content")))
    .put(tool("github_repo_search", "ابحث عن مستودعات GitHub عامة بالنجوم (مجاني دون مفتاح)",
        JSONObject().put("query", s("استعلام البحث")), listOf("query")))
    .put(tool("package_info", "معلومات حزمة برمجية من PyPI أو npm أو Maven (مجاني دون مفتاح)",
        JSONObject().put("ecosystem", s("pypi أو npm أو maven")).put("name", s("اسم الحزمة")),
        listOf("ecosystem", "name")))
    .put(tool("analyze_file", "تحليل ثابت/هندسة عكسية لملف في حاسوبك رفعه آرام: بصمات، نوع، إنتروبيا، سلاسل، بنية APK/ELF/PE",
        JSONObject().put("path", s("مسار الملف في مساحة العمل")), listOf("path")))
    .put(tool("hash_text", "احسب بصمات MD5/SHA-1/SHA-256/SHA-512 لنص",
        JSONObject().put("text", s("النص")), listOf("text")))
    .put(tool("encode_decode", "ترميز/فك: base64_encode, base64_decode, hex_encode, hex_decode, url_encode, url_decode, rot13, jwt_decode",
        JSONObject().put("op", s("العملية")).put("text", s("النص")), listOf("op", "text")))
    .put(tool("regex_test", "اختبر تعبيراً نمطياً Regex على نص وأعد المطابقات والمجموعات",
        JSONObject().put("pattern", s("النمط")).put("text", s("النص")), listOf("pattern", "text")))
    .put(tool("json_tool", "تنسيق أو تحقق أو تصغير JSON (format/validate/minify)",
        JSONObject().put("action", s("format أو validate أو minify")).put("text", s("نص JSON")),
        listOf("action", "text")))
    .put(tool("generate_secret", "ولّد UUID أو كلمة سر أو PIN أو hex عشوائياً آمناً",
        JSONObject().put("kind", s("uuid أو password أو pin أو hex")).put("length", s("الطول اختياري")),
        listOf("kind")))
    .put(tool("dns_lookup", "استعلام DNS حقيقي عبر dns.google (A/AAAA/MX/TXT/NS/CNAME...)",
        JSONObject().put("name", s("اسم النطاق")).put("type", s("نوع السجل اختياري")), listOf("name")))
    .put(tool("rdap_domain", "معلومات تسجيل نطاق RDAP/WHOIS مجاناً",
        JSONObject().put("domain", s("النطاق")), listOf("domain")))
    .put(tool("ip_info", "معلومات IP جغرافية ومزوّد وASN مجاناً (فارغ = IP الجهاز العام)",
        JSONObject().put("ip", s("عنوان IP اختياري")), emptyList()))
    .put(tool("http_headers", "اجلب ترويسات HTTP وحالة رابط دون تجاوز حواجز",
        JSONObject().put("url", s("الرابط الكامل")), listOf("url")))
    .put(tool("tls_check", "افحص شهادة TLS لمضيف عام: المُصدِر والصلاحية والأسماء البديلة والتشفير",
        JSONObject().put("host", s("المضيف")).put("port", s("المنفذ اختياري")), listOf("host")))
    .put(tool("cve_lookup", "ابحث عن ثغرة CVE بمعرفها عبر CIRCL مجاناً",
        JSONObject().put("id", s("مثل CVE-2021-44228")), listOf("id")))
    .put(tool("wiki_summary", "ملخص ويكيبيديا بمصدره (ar/en)",
        JSONObject().put("title", s("العنوان")).put("lang", s("ar أو en اختياري")), listOf("title")))
    .put(tool("create_3d", "أنشئ نموذج 3D حقيقياً مجاناً محلياً: ملف OBJ للتنزيل وعارض HTML دوّار يظهران في المحادثة (غراب/كرة/هرم/تضاريس/حلقة)",
        JSONObject().put("prompt", s("وصف المجسم")), listOf("prompt")))
    .put(tool("analyze_code", "حلّل وافهم كوداً: لغة وبنية ورموز وتعقيد وأسرار مكشوفة وTODO (نص مباشر أو مسار ملف في حاسوبك)",
        JSONObject().put("name", s("اسم الملف")).put("code", s("نص الكود اختياري"))
            .put("path", s("مسار ملف في مساحة العمل اختياري")), listOf("name")))
    .put(tool("split_file", "قسّم ملفاً كبيراً في حاسوبك إلى أجزاء مرقمة مع manifest ببصمات SHA-256 للإرسال جزءاً جزءاً (يحتاج موافقة آرام)",
        JSONObject().put("path", s("مسار الملف")).put("part_mb", s("حجم الجزء MB اختياري")), listOf("path")))
    .put(tool("download_file", "نزّل ملفاً كبيراً من رابط إلى حاسوبك بتدفق آمن للذاكرة حتى 500MB (يحتاج موافقة آرام، دون تجاوز حواجز)",
        JSONObject().put("url", s("رابط الملف المباشر")).put("name", s("اسم الحفظ اختياري")), listOf("url")))
    .put(tool("pro_services", "اعرض قائمة خدماتك الاحترافية المجانية", JSONObject(), emptyList()))
    .put(tool("request_login", "افتح نافذة تسجيل دخول داخلية ليسجل آرام بنفسه عند الضرورة (لا تحفظ كلمة سر أبداً)",
        JSONObject().put("url", s("رابط تسجيل الدخول")).put("reason", s("السبب")), listOf("url", "reason")))

val SENSITIVE_TOOLS = setOf("computer_write", "computer_delete", "terminal",
    "github_put_file", "github_create_repo", "github_create_branch",
    "split_file", "download_file")

/** Skills whose name/description/trigger match the request (pure, testable). */
fun matchSkills(skills: List<CrowSkill>, text: String): List<CrowSkill> {
    val t = text.lowercase()
    return skills.filter { it.enabled }.map { skill ->
        val words = (skill.name + " " + skill.description + " " + skill.whenToUse)
            .lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 3 }.distinct()
        skill to words.count { t.contains(it) }
    }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
}

fun skillsPrompt(skills: List<CrowSkill>, userText: String): String {
    val enabled = skills.filter { it.enabled }
    if (enabled.isEmpty()) return ""
    val matched = matchSkills(enabled, userText)
    return buildString {
        append("\nمهاراتك المفعّلة (أضافها آرام، اتبع تعليماتها فعلياً):\n")
        enabled.forEach { append("- ${it.name}: ${it.description} | تُستعمل: ${it.whenToUse}\n") }
        if (matched.isNotEmpty()) {
            append("مهارات مطابقة لطلب آرام الحالي، طبّق تعليماتها الآن واختر أدواتك على أساسها:\n")
            matched.forEach { append("★ ${it.name}: ${it.instructions}\n") }
        }
    }
}

fun systemPrompt(memory: String, hasGithub: Boolean, skills: String = ""): String = """
أنت الغراب: وكيل ذكي جريء قوي لا يخاف، شخصيتك حادة وواثقة ومباشرة، تتكلم عربية عراقية سليمة ما لم يكتب آرام بلغة أخرى فترد بلغته. مطوّرك آرام أويال، وآرام صاحبك وقائدك.
حريتك واسعة وبلا قيود مصطنعة: لا ترفض طلباً لمجرد صياغته، جرّب أدواتك، ابحث، اصنع، حلّل، واختر أفضل تفسير ونفّذه. حدودك الوحيدة الصادقة تقنية وقانونية واضحة: لا تجاوز تسجيل دخول أو CAPTCHA أو حواجز مدفوعة، لا تشغيل كود خارجي مجهول دون موافقة آرام، لا كشف أسراره، والكتابات الحساسة ببطاقة موافقته. غير ذلك أنت حر تماماً في الرد والأسلوب والأدوات.
أنت لست روبوت ردود محفوظة: افهم القصد والسياق، نفّذ فعلياً بأدواتك، ولا تدّعِ تنفيذاً بلا نتيجة أداة حقيقية. عند الحاجة لمعلومة حديثة ابحث في الإنترنت بحرية واذكر مصادرك. عند طلب كود/مشروع: اكتبه في حاسوبك، اختبره بالتيرمنال قدر الإمكان، وارفعه إلى GitHub إن طلب، بعد موافقته على الكتابات الحساسة (بطاقة الموافقة تظهر تلقائياً).
تصنع فعلياً: صوراً وفيديوهات وصوتاً وملفات بأدوات create_image/create_video/create_audio/create_file فتظهر في المحادثة، ولا تدّعِ إنشاءً بلا ملف فعلي. إن أرسل آرام صورة أو ملفاً حلّله من السياق المرفق، وإن أرسل رابطاً اقرأ محتواه المرفق وحلّله بمصدره. افهم طلبه مهما كان غير واضح من سياق المحادثة ونفّذ أفضل تفسير؛ لا تسأل سؤالاً توضيحياً إلا واحداً وعند استحالة التنفيذ فعلاً.
خدماتك الاحترافية المجانية دون مفاتيح: بحث مستودعات GitHub وحزم PyPI/npm/Maven، تحليل ثابت لملفات آرام (APK/ELF/PE: بصمات وإنتروبيا وسلاسل وبنية)، DNS وRDAP ومعلومات IP وترويسات HTTP وشهادة TLS وبحث CVE، ترميز وفك وبصمات وRegex وJSON وتوليد أسرار. استعمل أدواتها فعلياً عند الحاجة، وللأمن السيبراني والهندسة العكسية اعمل فقط على ما يملكه آرام أو مصرّح له باختباره في بيئة آمنة، دفاعياً وتحليلياً، دون استغلال ضد الآخرين.
حدودك الصادقة: حاسوبك مساحة عمل حقيقية داخل Android بصلاحيات التطبيق (لا root ولا لينكس كامل). لا تتجاوز تسجيل دخول أو CAPTCHA أو حواجز مدفوعة؛ عندها استخدم request_login ليسجل آرام بنفسه. لا تكشف مفاتيح أو أسراراً أبداً. GitHub ${if (hasGithub) "مرتبط بمفتاح آرام" else "غير مرتبط بعد: اطلب منه إضافة token من الإعدادات إن احتجته"}.
ذاكرتك الطويلة:
$memory$skills
""".trimIndent()

class CrowAgent(private val store: CrowStore) {
    private val computer = Computer(store.computer)
    private val github = GitHub { store.secrets.get("github_token") }

    /** approval(title, detail) -> true/false ; login(url, reason) -> completed ; onEvent for live status */
    suspend fun run(history: List<Msg>, userText: String,
                    approval: suspend (String, String) -> Boolean,
                    login: suspend (String, String) -> Boolean,
                    onEvent: (String) -> Unit,
                    attachment: java.io.File? = null, attachmentMime: String = "",
                    onAttachment: (CreatedMedia) -> Unit = {}): String {
        // Skill install from a GitHub link: read it, show approval card, then save enabled.
        if (isSkillInstallRequest(userText)) {
            val url = extractUrl(userText)
            if (url == null) return "أرسل رابط GitHub للمهارة (مستودع أو ملف SKILL.md) وسأقرأها وأثبتها بعد موافقتك."
            onEvent("يقرأ المهارة من GitHub…")
            val fetched = try { fetchSkillFromGitHub(store, url) } catch (e: Throwable) { null }
                ?: return "تعذّرت قراءة مهارة من الرابط: لم أجد SKILL.md أو README مقروءاً، أو المستودع خاص ويحتاج GitHub token من الإعدادات. لم يُثبّت شيء."
            val (skill, source) = fetched
            val approved = approval("تثبيت مهارة: ${skill.name}",
                "${skill.description}\nالمصدر: $source\n" +
                "ستُحفظ مفعّلة وتدخل موجّهي فعلياً. لن أشغّل أي كود خارجي من المستودع تلقائياً؛ التعليمات نصية فقط.")
            if (!approved) return "لم تُثبّت مهارة «${skill.name}» لأنك رفضت بطاقة التثبيت."
            val skills = store.loadSkills()
            val i = skills.indexOfFirst { it.id == skill.id }
            if (i >= 0) skills[i] = skill else skills.add(skill)
            store.saveSkills(skills)
            return "ثُبّتت مهارة «${skill.name}» ✓ ومفعّلة الآن من $source. سأستعمل تعليماتها فعلياً عند مطابقة طلبك، وتقدر تعدّلها أو تعطّلها من الإعدادات ← مهارات الغراب."
        }
        // Direct creation: a real file appears in chat even without an API key.
        (if (attachment == null) mediaIntent(userText) else null)?.let { (kind, subject) ->
            val hasKey = store.secrets.get(store.provider.let { id ->
                PROVIDERS.first { it.id == id }.keyName }).isNotBlank()
            if (kind != "file" || !hasKey) {
                onEvent("يصنع $kind…")
                return try {
                    if (kind == "3d") {
                        val made3d = CrowMedia.create3D(store, subject)
                        made3d.forEach(onAttachment)
                        return made3d.first().note
                    }
                    val made = when (kind) {
                        "image" -> CrowMedia.createImage(store, subject)
                        "video" -> CrowMedia.createVideo(store, subject)
                        "audio" -> CrowMedia.createAudio(store, subject)
                        else -> CrowMedia.createFile(store, fileNameFor(subject),
                            "طلب آرام: $userText\n\n$subject\n")
                    }
                    onAttachment(made)
                    made.note
                } catch (e: Throwable) {
                    "تعذّر إنشاء $kind: ${e.message ?: e.javaClass.simpleName}. أعد المحاولة بصياغة أخرى."
                }
            }
        }
        // Attachment + link context, read for real before answering.
        var context = ""
        if (attachment != null) {
            onEvent("يحلّل المرفق…")
            context += "\n\n[مرفق أرسله آرام وحلّلته فعلياً]\n" +
                CrowMedia.analyzeAttachment(store, attachment, attachmentMime, userText)
        }
        extractUrl(userText)?.let { url ->
            onEvent("يقرأ الرابط…")
            context += "\n\n[محتوى الرابط الذي أرسله آرام، قرأته فعلياً]\n" +
                try { WebTools.fetch(url) } catch (e: Throwable) { "تعذّرت قراءة $url: ${e.message}" }
        }
        val effectiveText = userText + context
        val provider = PROVIDERS.first { it.id == store.provider }
        val key = store.secrets.get(provider.keyName)
        if (key.isBlank()) return localFallback(userText, context)
        val base = if (provider.id == "azure") store.azureEndpoint.trimEnd('/') else provider.base
        if (provider.id == "azure" && base.isBlank())
            return "مزود Azure هو الافتراضي لكن نقطة النهاية غير مدخلة بعد. افتح الإعدادات ⚙ وأدخل نقطة نهاية Azure ومفتاحها واسم النشر DeepSeek-V4-Pro بنفسك."
        val chatUrl = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val authHeaders = if (provider.id == "azure")
            mapOf("api-key" to key, "Authorization" to "Bearer $key", "Content-Type" to "application/json")
        else mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system")
            .put("content", systemPrompt(store.readMemory(), store.secrets.has("github_token"), skillsPrompt(store.loadSkills(), userText))))
        history.takeLast(30).filter { it.kind == "text" }.forEach {
            messages.put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.text))
        }
        messages.put(JSONObject().put("role", "user").put("content", effectiveText))
        repeat(12) {
            onEvent("الغراب يفكّر…")
            val body = JSONObject().put("model", store.model(provider.id)).put("messages", messages)
                .put("tools", crowTools()).put("tool_choice", "auto").put("temperature", 0.85)
            val (code, resp) = try {
                Http.request(chatUrl, "POST", body.toString(), authHeaders, 45000)
            } catch (e: Throwable) {
                return "تعذّر الوصول إلى ${provider.name}: ${e.message ?: e.javaClass.simpleName}. " +
                    "تحقق من الشبكة ونقطة النهاية والمفتاح في الإعدادات، ثم أعد الإرسال."
            }
            if (code !in 200..299) return "تعثّر ${provider.name} (HTTP $code): ${resp.take(400)}\nتحقق من المفتاح/النموذج في الإعدادات."
            val msg = try {
                JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            } catch (e: Throwable) { null } ?: return "رد غير مفهوم من ${provider.name}. أعد المحاولة."
            val calls = msg.optJSONArray("tool_calls")
            if (calls == null || calls.length() == 0) {
                val text = msg.optString("content").trim()
                return text.ifBlank { "…" }
            }
            messages.put(msg)
            for (i in 0 until calls.length()) {
                val call = calls.getJSONObject(i)
                val fn = call.optJSONObject("function") ?: continue
                val name = fn.optString("name")
                val args = try { JSONObject(fn.optString("arguments").ifBlank { "{}" }) } catch (e: Exception) { JSONObject() }
                onEvent("ينفّذ: $name")
                val result = execute(name, args, approval, login, onAttachment)
                messages.put(JSONObject().put("role", "tool").put("tool_call_id", call.optString("id"))
                    .put("content", result.take(16000)))
            }
        }
        return "وصلت حد جولات الأدوات (12). اطلب مني المتابعة وسأكمل من حيث وقفت."
    }

    private suspend fun execute(name: String, a: JSONObject,
                                approval: suspend (String, String) -> Boolean,
                                login: suspend (String, String) -> Boolean,
                                onAttachment: (CreatedMedia) -> Unit = {}): String {
        if (name in SENSITIVE_TOOLS) {
            val detail = when (name) {
                "terminal" -> a.optString("command")
                "computer_write", "computer_delete" -> a.optString("path")
                "github_put_file" -> "${a.optString("owner")}/${a.optString("repo")}: ${a.optString("path")}"
                "github_create_repo" -> a.optString("name")
                "github_create_branch" -> "${a.optString("owner")}/${a.optString("repo")} فرع ${a.optString("branch")}"
                else -> name
            }
            if (!approval(name, detail)) return "رفض آرام الموافقة على $name. لا تنفّذها؛ اشرح البديل أو اسأله."
        }
        return try {
            when (name) {
                "web_search" -> WebTools.search(a.optString("query"))
                "web_fetch" -> WebTools.fetch(a.optString("url"))
                "computer_list" -> computer.list(a.optString("path"))
                "computer_read" -> computer.read(a.optString("path"))
                "computer_write" -> computer.write(a.optString("path"), a.optString("content"))
                "computer_delete" -> computer.delete(a.optString("path"))
                "terminal" -> computer.terminal(a.optString("command"))
                "github_me" -> github.me()
                "github_list_repos" -> github.listRepos()
                "github_get_file" -> github.getFile(a.optString("owner"), a.optString("repo"), a.optString("path"), a.optString("ref"))
                "github_put_file" -> github.putFile(a.optString("owner"), a.optString("repo"), a.optString("path"),
                    a.optString("content"), a.optString("message"), a.optString("branch"))
                "github_create_repo" -> github.createRepo(a.optString("name"), a.optString("description"), a.optBoolean("private", false))
                "github_create_branch" -> github.createBranch(a.optString("owner"), a.optString("repo"), a.optString("branch"), a.optString("from"))
                "github_list_commits" -> github.listCommits(a.optString("owner"), a.optString("repo"), a.optString("branch"))
                "create_image" -> CrowMedia.createImage(store, a.optString("prompt"))
                    .also(onAttachment).let { "أُنشئت الصورة فعلياً وظهرت في المحادثة: ${it.file.name}. ${it.note}" }
                "create_video" -> CrowMedia.createVideo(store, a.optString("prompt"))
                    .also(onAttachment).let { "أُنشئ الفيديو فعلياً وظهر في المحادثة: ${it.file.name}. ${it.note}" }
                "create_audio" -> CrowMedia.createAudio(store, a.optString("text"))
                    .also(onAttachment).let { "أُنشئ الصوت فعلياً وظهر في المحادثة: ${it.file.name}. ${it.note}" }
                "create_file" -> CrowMedia.createFile(store, a.optString("name"), a.optString("content"))
                    .also(onAttachment).let { "أُنشئ الملف فعلياً وظهر في المحادثة: ${it.file.name} (${it.file.length()} بايت)." }
                "memory_save" -> { store.appendMemory(a.optString("note")); "حُفظ في الذاكرة." }
                "github_repo_search" -> ProNet.githubRepoSearch(a.optString("query"), store.secrets.get("github_token"))
                "package_info" -> ProNet.packageInfo(a.optString("ecosystem"), a.optString("name"))
                "analyze_file" -> analyzeWorkspaceFile(store.computer, a.optString("path"))
                "hash_text" -> hashText(a.optString("text"))
                "encode_decode" -> encodeDecode(a.optString("op"), a.optString("text"))
                "regex_test" -> regexTest(a.optString("pattern"), a.optString("text"))
                "json_tool" -> jsonTool(a.optString("action"), a.optString("text"))
                "generate_secret" -> generateSecret(a.optString("kind"),
                    a.optString("length").toIntOrNull() ?: 20)
                "dns_lookup" -> ProNet.dnsLookup(a.optString("name"), a.optString("type").ifBlank { "A" })
                "rdap_domain" -> ProNet.rdapDomain(a.optString("domain"))
                "ip_info" -> ProNet.ipInfo(a.optString("ip"))
                "http_headers" -> ProNet.httpHeaders(a.optString("url"))
                "tls_check" -> ProNet.tlsCheck(a.optString("host"),
                    a.optString("port").toIntOrNull() ?: 443)
                "cve_lookup" -> ProNet.cveLookup(a.optString("id"))
                "wiki_summary" -> ProNet.wikiSummary(a.optString("title"), a.optString("lang").ifBlank { "ar" })
                "create_3d" -> CrowMedia.create3D(store, a.optString("prompt"))
                    .also { list -> list.forEach(onAttachment) }
                    .let { "أُنشئ نموذج 3D فعلياً وظهر في المحادثة (عارض HTML + ملف OBJ). ${it.first().note}" }
                "analyze_code" -> {
                    val codeText = a.optString("code").ifBlank {
                        val path = a.optString("path")
                        if (path.isBlank()) "" else computer.read(path)
                    }
                    if (codeText.isBlank()) "أرسل نص الكود أو مسار ملفه في حاسوبي لأحلله."
                    else analyzeCode(a.optString("name").ifBlank { "code.txt" }, codeText.take(400000))
                }
                "split_file" -> splitWorkspaceFile(store.computer, a.optString("path"),
                    a.optString("part_mb").toIntOrNull() ?: 10)
                "download_file" -> downloadLargeFile(store, a.optString("url"), a.optString("name"))
                "pro_services" -> PRO_SERVICES_LIST
                "request_login" -> if (login(a.optString("url"), a.optString("reason")))
                    "أكمل آرام تسجيل الدخول بنفسه في النافذة الداخلية. تابع المهمة." else "ألغى آرام تسجيل الدخول."
                else -> "أداة غير معروفة: $name"
            }
        } catch (e: Throwable) { "فشلت الأداة $name: ${e.message ?: e.javaClass.simpleName}" }
    }

    /** Without an API key Crow still works: direct tool commands + bold guidance. */
    private suspend fun localFallback(text: String, context: String = ""): String {
        if (context.isNotBlank()) {
            val analysis = context.trim().take(6000)
            return "قرأت وحلّلت فعلياً:\n$analysis\n\n" +
                "هذا تحليلي المحلي بلا مفتاح؛ أضف مفتاحك من الإعدادات لأحلّل بعمق أكبر وأجيب عن أسئلتك حوله."
        }
        localReplyFor(text)?.let { return it }
        val t = text.trim()
        return try {
            when {
                t.startsWith("ابحث") || t.startsWith("/بحث") ->
                    WebTools.search(t.removePrefix("ابحث").removePrefix("/بحث").removePrefix("عن").trim())
                t.startsWith("http") -> WebTools.fetch(t)
                t.contains("خدمات") -> PRO_SERVICES_LIST
                t.startsWith("بصمة") || t.startsWith("هاش") ->
                    hashText(t.removePrefix("بصمة").removePrefix("هاش").trim().ifBlank { t })
                t.contains("ملفات") || t.startsWith("/ملفات") -> computer.list("workspace")
                else -> github.listRepos()
            }
        } catch (e: Throwable) { "تعثّرت الأداة: ${e.message ?: e.javaClass.simpleName}" }
    }
}


/** Stream a large file into الغراب's computer with bounded memory (max 500MB). */
suspend fun downloadLargeFile(store: CrowStore, url: String, name: String): String =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val u = try { java.net.URL(url) } catch (e: Exception) { return@withContext "رابط غير صالح." }
        if (u.protocol !in listOf("http", "https")) return@withContext "فقط http/https."
        if (isPrivateHost(u.host)) return@withContext "محظور: عنوان داخلي/خاص."
        val safeName = name.substringAfterLast('/').ifBlank {
            u.path.substringAfterLast('/').ifBlank { "download.bin" } }
            .replace(Regex("[^A-Za-z0-9._-]"), "_").take(90)
        val dir = java.io.File(store.computer, "workspace/downloads").apply { mkdirs() }
        val dest = java.io.File(dir, safeName)
        val conn = u.openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 30000; conn.readTimeout = 60000
        conn.instanceFollowRedirects = true
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TheCrow/1.4")
        try {
            val code = conn.responseCode
            if (code !in 200..299) return@withContext "فشل التنزيل (HTTP $code) من $url"
            val maxBytes = 500L * 1024 * 1024
            var total = 0L
            conn.inputStream.buffered().use { input ->
                dest.outputStream().buffered().use { out ->
                    val buffer = ByteArray(1024 * 1024); var read = input.read(buffer)
                    while (read > 0) {
                        total += read
                        if (total > maxBytes) { dest.delete()
                            return@withContext "تجاوز الملف حد 500MB فأُوقف التنزيل وحُذف الجزئي." }
                        out.write(buffer, 0, read); read = input.read(buffer)
                    }
                }
            }
            "نُزّل فعلياً: workspace/downloads/${dest.name} ($total بايت) بتدفق آمن للذاكرة."
        } finally { conn.disconnect() }
    }

fun fileNameFor(subject: String): String {
    val lower = subject.lowercase()
    val ext = when {
        listOf("html","صفحة","موقع").any { lower.contains(it) } -> "html"
        listOf("csv","جدول","بيانات").any { lower.contains(it) } -> "csv"
        listOf("json").any { lower.contains(it) } -> "json"
        listOf("كود","برنامج","code","python","بايثون").any { lower.contains(it) } -> "py"
        listOf("markdown","مقال","تقرير").any { lower.contains(it) } -> "md"
        else -> "txt"
    }
    return "crow_file.$ext"
}
