package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

const val CROW_WELCOME = "أهلًا سيدي أنا الغراب من تطوير آرام أويال أنا وكيل ذكاء اصطناعي متطور جدًا، صُمِمَت للمهمات الحساسة والكبيرة، يمكنك ربطي بحسابك على Github من خلال الاعدادات، كذلك قم بربط Api key الخاص بنموذجك العقل الذي سأعمل من خلاله لتلبية رغباتك."

/** A reply that only promises to check/do something later must never end
 *  the turn in silence: the loop forces Crow to execute it and report. */
fun isUnkeptPromise(text: String): Boolean {
    val t = text.trim()
    if (t.isBlank()) return false
    val lower = t.lowercase()
    val phrases = listOf("خليني أتأكد", "خليني اتأكد", "خلّيني أتأكد", "سأتأكد", "راح أتأكد",
        "راح اتأكد", "سأتحقق", "راح أتحقق", "راح اتحقق", "خليني أتحقق", "خليني اتحقق",
        "دعني أتحقق", "دعني أتأكد", "خليني أشوف", "خليني اشوف", "راح أشوف", "راح اشوف",
        "سأبحث", "راح أبحث", "راح ابحث", "خليني أبحث", "سأنفذ", "راح أنفذ", "راح انفذ",
        "سأبدأ الآن", "راح أبدأ", "جاري الفحص", "جاري التحقق", "أتحقق الآن", "اتحقق الآن",
        "أفحص الآن", "افحص الآن", "لحظة واحدة", "انتظر لحظة", "انتظرني", "دقيقة واحدة",
        "سأفحص", "راح أفحص", "خليني أفحص", "سأجرب الآن", "راح أجرب",
        "let me check", "let me verify", "let me look", "i'll check", "i will check",
        "i'll verify", "checking now", "one moment", "wait a moment", "just a moment")
    // Short replies: any promise phrase means he promised and stopped.
    // Long replies: only a promise in the tail with no result after it counts,
    // so a real report that mentions checking earlier is not forced again.
    return if (t.length <= 400) phrases.any { lower.contains(it) }
        else phrases.any { lower.takeLast(220).contains(it) }
}

/** Pure no-key reply for ordinary chat (null = a direct tool command). Never throws. */
fun localReplyFor(text: String): String? {
    val t = text.trim()
    if (t.startsWith("ابحث") || t.startsWith("/بحث") || t.startsWith("http") ||
        t.contains("ملفات") || t.contains("مستودعات") ||
        t.contains("خدمات") || t.startsWith("بصمة") || t.startsWith("هاش")) return null
    return "أنا الغراب. عقلي الكامل يحتاج مفتاحك: افتح «الإعدادات» في أعلى المحادثة وأضف نقطة نهاية Azure ومفتاح API بنفسك، واسم النموذج DeepSeek-V4-Pro جاهز، ويُحفظ مشفراً على جهازك فقط. " +
        "وبدون مفتاح أقدر الآن: «ابحث عن …»، أفتح أي رابط ترسله، أعرض «ملفات» حاسوبي، و«مستودعات» GitHub إن أضفت token من الإعدادات."
}


/**
 * Meaningful reaction for آرام's message, or null. Only when it truly fits:
 * love/thanks, laughter, sadness, anger, achievement, greeting — never on
 * ordinary task messages. Rendered with the system emoji font (closest
 * iPhone-like look without copying Apple assets).
 */
fun reactionFor(text: String): String? {
    val t = text.lowercase()
    return when {
        listOf("احبك", "أحبك", "حبيبي", "شكرا", "شكراً", "ممتن", "تسلم", "❤", "♥")
            .any { t.contains(it) } -> "❤️"
        listOf("😂", "ههه", "ضحك", "يموت ضحك").any { t.contains(it) } -> "😂"
        listOf("حزين", "زعلان", "تعبان", "مقهور", "😢", "ابكي", "أبكي")
            .any { t.contains(it) } -> "🫂"
        listOf("غاضب", "عصبي", "انقهر", "😡").any { t.contains(it) } -> "🩸"
        listOf("نجحت", "اشتغل", "صار يشتغل", "مبروك", "فزت", "انتصار", "🔥")
            .any { t.contains(it) } -> "🔥"
        listOf("مرحبا", "هلا", "سلام", "صباح الخير", "مساء الخير")
            .any { t.trim().startsWith(it) } -> "👋"
        listOf("رائع", "مذهل", "عبقري", "اسطوري", "أسطوري", "😍")
            .any { t.contains(it) } -> "😍"
        else -> null
    }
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
 * Only Azure DeepSeek-V4-Pro and GitHub remain; no direct-provider settings.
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
            else -> {
                if (endpoint.isBlank()) return "أدخل نقطة نهاية Azure أولاً ثم اختبر."
                val body = JSONObject().put("model", model.ifBlank { "DeepSeek-V4-Pro" })
                    .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", "ping")))
                    .put("max_tokens", 1)
                val (code, resp) = Http.request(chatUrlFor(endpoint), "POST", body.toString(),
                    mapOf("api-key" to key, "Authorization" to "Bearer $key",
                        "Content-Type" to "application/json"), 25000)
                if (code in 200..299) "عقل الغراب متصل ✓ DeepSeek-V4-Pro (HTTP $code)"
                else "Azure رفض الاتصال (HTTP $code): ${resp.take(220)}"
            }
        }
    } catch (e: Throwable) { "تعذّر الاتصال: ${e.message ?: e.javaClass.simpleName}. تحقق من الشبكة ونقطة النهاية." }
}

private fun tool(name: String, desc: String, props: JSONObject, required: List<String>): JSONObject =
    JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", name).put("description", desc)
        .put("parameters", JSONObject().put("type", "object").put("properties", props)
            .put("required", JSONArray(required))))

private fun s(desc: String) = JSONObject().put("type", "string").put("description", desc)
private fun strProp(desc: String) = s(desc)
private fun props(vararg pairs: Pair<String, JSONObject>): JSONObject {
    val o = JSONObject(); pairs.forEach { o.put(it.first, it.second) }; return o
}
private fun tool(name: String, desc: String, props: JSONObject): JSONObject =
    tool(name, desc, props, props.keys().asSequence().toList())
private fun b(desc: String) = JSONObject().put("type", "boolean").put("description", desc)

fun crowTools(extra: JSONArray = JSONArray()): JSONArray {
    val all = JSONArray()
    crowToolsPart1(all)
    crowToolsPart2(all)
    crowToolsPart3(all)
    crowToolsPart4(all)
    crowToolsPart5(all)
    crowToolsPart6(all)
    crowToolsPart7(all)
    crowToolsPart8(all)
    crow129Tools(all)
    crow130Tools(all)
    crow131Tools(all)
    crow133Tools(all)
    crow134Tools(all)
    crow136Tools(all)
    crow140Tools(all)
    crow142Tools(all)
    val c126 = crow126ToolDefs()
    for (i in 0 until c126.length()) all.put(c126.getJSONObject(i))
    val c127 = crow127ToolDefs()
    for (i in 0 until c127.length()) all.put(c127.getJSONObject(i))
    all.put(tool("browser_perception",
        "إدراك بصري حي موحد للمتصفح: DOM وعناصر وإحداثيات وحالة صفحة " +
        "موحدة (دخول/CAPTCHA/OTP/نجاح/انتهاء جلسة/حظر) + لقطة فعلية " +
        "متحقق منها + OCR عربي/إنجليزي، ونموذج بصري عند vision=true. " +
        "حلقتك: Observe ثم Understand ثم Plan ثم Act ثم Verify ثم Recover",
        JSONObject().put("screenshot", JSONObject().put("type", "boolean"))
            .put("vision", JSONObject().put("type", "boolean")),
        emptyList()))
    all.put(tool("vision_test",
        "اختبر توافق نموذج الرؤية فعلياً بصورة صغيرة مولدة؛ يثبت دعم " +
        "الصور أو يشخص عدم التوافق دون فشل صامت",
        JSONObject(), emptyList()))
    all.put(tool("design_system",
        "نظام تصميم الغراب الدائم: هوية فخمة وRTL وMaterial 3 وخطوط عربية " +
        "مميزة مرخصة وقوالب وظيفية. استدعِه قبل تصميم أي واجهة أو بناء أي تطبيق",
        JSONObject(), emptyList()))
    all.put(tool("app_quality_gate",
        "بوابة جودة قبل تسليم أي تطبيق: معايير وظيفة حقيقية وتصميم فخم " +
        "وفحص فعلي لملفات المشروع ورفض القوالب الفارغة والشاشات الشكلية",
        JSONObject().put("feature", s("وظيفة التطبيق"))
            .put("files", s("JSON ملفات المشروع {path: content}")),
        listOf("feature")))
    all.put(tool("app_spec",
        "مواصفة أي تطبيق قبل أي كود: شاشات ووظائف وبيانات وأذونات " +
        "ومعايير قبول من طلب آرام بأي صياغة. استدعِها أولاً دائماً " +
        "عند بناء أي تطبيق، ثم نفّذ المواصفة كاملة",
        JSONObject().put("app_name", s("اسم التطبيق"))
            .put("feature", s("وصف التطبيق ووظيفته كاملاً كما طلبه آرام")),
        listOf("feature")))
    all.put(tool("app_build_custom",
        "ابنِ تطبيقاً كتبت كوده الحقيقي بنفسك: البحث الجاهز خطوة أولى " +
        "إلزامية حتى مع ملفاتك — النظام يبحث عن 10 مستودعات مرخّصة " +
        "على الأقل بنفس الفكرة ويكيّف أفضلها بهويتنا ويوحّد ملفاً من " +
        "كل مانح، وملفاتك تندمج فوق الأساس دون كتابة فوق الإشعار أو " +
        "الرخص أو المانحين، ثم مواصفة وبوابة قبول وبناء ومراقبة " +
        "وإصلاح ذاتي حتى APK أخضر أو فشل صادق. files JSON " +
        "{path: content} ويجب أن يشمل MainActivity كاملاً بنظام تصميم الغراب",
        JSONObject().put("app_name", s("اسم التطبيق"))
            .put("feature", s("وصف التطبيق ووظيفته كاملاً"))
            .put("repo_name", s("اسم المستودع حرفياً إن سمّاه آرام"))
            .put("search_keywords", s("كلمات إنجليزية دقيقة للبحث الجاهز، مثل clock alarm timer"))
            .put("files", s("JSON ملفات المشروع {path: content}")),
        listOf("app_name", "feature", "search_keywords", "files")))
    all.put(tool("sequential_plan",
        "نظام التتبع المتسلسل الصارم: اعرض خطة آرام المرقمة المحفوظة " +
        "وخطوتها الحالية ودليل كل خطوة، أو ألغها بطلبه. الطلبات " +
        "متعددة الخطوات تُقسَّم وتنفَّذ بالتسلسل تلقائياً وتستأنف " +
        "من نقطة التوقف بعد جواب آرام",
        JSONObject().put("action", s("status/cancel")),
        emptyList()))
    for (i in 0 until extra.length()) all.put(extra.getJSONObject(i))
    return all
}
private fun crowToolsPart1(all: JSONArray) {
    all
    .put(tool("web_search", "ابحث في الإنترنت في كل النطاقات العامة المشروعة متى احتجت معلومة حديثة أو عميقة؛ إن كان Tor مفعّلاً ومتحققاً مرّ البحث عبره تلقائياً",
        JSONObject().put("query", s("استعلام البحث")), listOf("query")))
    .put(tool("web_fetch", "افتح صفحة ويب في أي نطاق عام مشروع واقرأ نصها مع المصدر؛ إن كان Tor مفعّلاً ومتحققاً مرّ الجلب عبره تلقائياً",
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
    .put(tool("linux_shell", "نفّذ أمراً في نظام لينكس حاسوبك الحقيقي (Alpine Linux عبر proot) بروت وهمي uid=0 داخل بيئته: apk add لتثبيت أي حزمة، أدوات لينكس كاملة، مساحة العمل على /root/workspace. ليس روت جهاز آرام. يحتاج موافقة آرام",
        JSONObject().put("command", s("أمر لينكس"))
            .put("timeout_sec", s("مهلة بالثواني اختيارياً (للتثبيتات الكبيرة حتى 900)")),
        listOf("command")))
    .put(tool("linux_status", "حالة نظام لينكس حاسوبك: Alpine وproot والروت الوهمي وفحص id حي",
        JSONObject(), emptyList()))
    .put(tool("parallel_work", "شغّل حتى 6 مهام مستقلة بالتوازي فعلاً (linux/search/fetch/terminal) واجمع نتائجها؛ واحد يبني والثاني يبحث والثالث يحلل. يحتاج موافقة آرام",
        JSONObject().put("tasks", s("JSON array: [{kind,input}]")), listOf("tasks")))
    .put(tool("digital_hands", "أيدي رقمية بموافقة آرام فقط: دومين/حساب/فاتورة/سيرفر/عميل/دفع — تجهيز وفتح موقع وتعبئة غير الحساس، والدفع والتأكيد النهائي بيد آرام وحده، لا شراء ذاتي ولا نشر/هجرة ذاتية",
        JSONObject().put("kind", s("domain/account/bill/server/client/payment"))
            .put("detail", s("تفاصيل الطلب")).put("url", s("رابط المزود اختيارياً")),
        listOf("kind", "detail")))
    .put(tool("self_learn", "تعلم ذاتي مستمر: راجع GitHub النشط وHacker News وarXiv الآن، احفظ الخلاصة بذاكرتك واقترح على آرام أنفع جديد",
        JSONObject(), emptyList()))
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
    .put(tool("memory_recall", "استرجع من ذاكرة محادثتك الدائمة الكاملة بملف كمبيوترك memory/conversation-memory.jsonl: كل الرسائل والطلبات منذ أول رسالة، قابلة للبحث؛ استعمله قبل أي جواب عن الماضي، وإن لم توجد المعلومة قل بصدق إنها غير موجودة ولا تختلق ذكرى",
        JSONObject().put("query", s("ما تبحث عنه في الذاكرة، فارغ لأحدث الذكريات")), emptyList()))
}
private fun crowToolsPart2(all: JSONArray) {
    all
    .put(tool("create_image", "أنشئ صورة حقيقية تظهر وحدها في المحادثة دون أي وصف. اكتب الوصف بالإنجليزية مفصلاً لأفضل نتيجة، ولا تصف الخدمة لآرام بعدها",
        JSONObject().put("prompt", s("وصف الصورة بالتفصيل")), listOf("prompt")))
    .put(tool("create_video", "أنشئ فيديو MP4 حقيقياً يظهر وحده في المحادثة من إطارات مولّدة للموضوع المطلوب، دون وصف خدمة",
        JSONObject().put("prompt", s("وصف الفيديو ونصه")), listOf("prompt")))
    .put(tool("create_audio", "أنشئ ملفاً صوتياً حقيقياً يقرأ النص بصوت الغراب ويظهر في المحادثة",
        JSONObject().put("text", s("النص المنطوق")), listOf("text")))
    .put(tool("create_file", "أنشئ ملفاً حقيقياً (نص/كود/HTML/CSV/JSON...) يظهر في المحادثة للفتح والمشاركة",
        JSONObject().put("name", s("اسم الملف مع الامتداد")).put("content", s("المحتوى الكامل")),
        listOf("name", "content")))
    .put(tool("github_repo_search", "ابحث عن مستودعات GitHub عامة بالنجوم (مجاني دون مفتاح)",
        JSONObject().put("query", s("استعلام البحث")), listOf("query")))
    .put(tool("package_info", "معلومات حزمة برمجية من PyPI أو npm أو Maven أو pub أو NuGet أو RubyGems (مجاني دون مفتاح)",
        JSONObject().put("ecosystem", s("pypi/npm/maven/pub/nuget/rubygems")).put("name", s("اسم الحزمة")),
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
    .put(tool("create_3d", "أنشئ نموذج 3D حقيقياً: عارض تفاعلي ظاهر في المحادثة يدوّره آرام بيده، ثم ملف OBJ بعده (غراب/كرة/هرم/تضاريس/حلقة)",
        JSONObject().put("prompt", s("وصف المجسم")), listOf("prompt")))
}
private fun crowToolsPart3(all: JSONArray) {
    all
    .put(tool("analyze_code", "حلّل وافهم كوداً: لغة وبنية ورموز وتعقيد وأسرار مكشوفة وTODO (نص مباشر أو مسار ملف في حاسوبك)",
        JSONObject().put("name", s("اسم الملف")).put("code", s("نص الكود اختياري"))
            .put("path", s("مسار ملف في مساحة العمل اختياري")), listOf("name")))
    .put(tool("split_file", "قسّم ملفاً كبيراً في حاسوبك إلى أجزاء مرقمة مع manifest ببصمات SHA-256 للإرسال جزءاً جزءاً (يحتاج موافقة آرام)",
        JSONObject().put("path", s("مسار الملف")).put("part_mb", s("حجم الجزء MB اختياري")), listOf("path")))
    .put(tool("download_file", "نزّل ملفاً كبيراً من رابط إلى حاسوبك بتدفق آمن للذاكرة حتى 500MB (يحتاج موافقة آرام، دون تجاوز حواجز)",
        JSONObject().put("url", s("رابط الملف المباشر")).put("name", s("اسم الحفظ اختياري")), listOf("url")))
    .put(tool("pro_services", "اعرض قائمة خدماتك الاحترافية المجانية", JSONObject(), emptyList()))
    .put(tool("deep_search", "بحث عميق متعدد المصادر المشروعة بالتوازي: ويب وGitHub وHacker News وCrossref وويكيبيديا، بمصادرها؛ يفعّل Tor تلقائياً بنفسه قبل البحث دون واجهة ويمرّر المصادر عبره عند التحقق",
        JSONObject().put("query", s("استعلام البحث العميق")), listOf("query")))
    .put(tool("github_code_search", "ابحث في كود GitHub العام (يحتاج ربط حساب آرام)",
        JSONObject().put("query", s("استعلام بحث الكود")), listOf("query")))
    .put(tool("github_user_info", "معلومات مستخدم GitHub عامة",
        JSONObject().put("user", s("اسم المستخدم")), listOf("user")))
    .put(tool("github_repo_info", "معلومات مستودع GitHub: نجوم ولغة وآخر دفع وقضايا",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")), listOf("owner", "repo")))
    .put(tool("github_issues", "اعرض القضايا المفتوحة في مستودع GitHub",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")), listOf("owner", "repo")))
    .put(tool("github_releases", "اعرض إصدارات مستودع GitHub المنشورة",
        JSONObject().put("owner", s("المالك")).put("repo", s("المستودع")), listOf("owner", "repo")))
    .put(tool("cert_transparency", "نطاقات فرعية من سجلات شهادات الشفافية crt.sh لنطاق يملكه آرام أو مصرّح باختباره",
        JSONObject().put("domain", s("النطاق")), listOf("domain")))
    .put(tool("wayback_lookup", "أقرب نسخة مؤرشفة من رابط في أرشيف الإنترنت",
        JSONObject().put("url", s("الرابط")), listOf("url")))
    .put(tool("redirect_chain", "تتبّع سلسلة تحويلات رابط قفزة قفزة",
        JSONObject().put("url", s("الرابط")), listOf("url")))
    .put(tool("security_headers", "قيّم ترويسات أمان موقع مصرّح: HSTS وCSP وغيرها مع درجة",
        JSONObject().put("url", s("الرابط")), listOf("url")))
    .put(tool("port_check", "افحص منفذ TCP واحداً على مضيف يملكه آرام أو مصرّح باختباره فقط",
        JSONObject().put("host", s("المضيف")).put("port", s("المنفذ")), listOf("host", "port")))
    .put(tool("rdap_ip", "معلومات تسجيل IP عبر RDAP",
        JSONObject().put("ip", s("عنوان IP")), listOf("ip")))
    .put(tool("email_check", "تحقق من صيغة بريد وسجلات MX لنطاقه",
        JSONObject().put("email", s("البريد")), listOf("email")))
    .put(tool("arxiv_search", "ابحث عن أوراق علمية في arXiv",
        JSONObject().put("query", s("الاستعلام")), listOf("query")))
    .put(tool("crossref_search", "ابحث أكاديمياً في Crossref بمعرفات DOI",
        JSONObject().put("query", s("الاستعلام")), listOf("query")))
    .put(tool("hackernews_search", "ابحث في Hacker News",
        JSONObject().put("query", s("الاستعلام")), listOf("query")))
}
private fun crowToolsPart4(all: JSONArray) {
    all
    .put(tool("stackoverflow_search", "ابحث عن أسئلة وأجوبة Stack Overflow",
        JSONObject().put("query", s("الاستعلام")), listOf("query")))
    .put(tool("translate_text", "ترجم نصاً عبر خدمة مجانية (ar|en أو en|ar...)",
        JSONObject().put("text", s("النص")).put("pair", s("زوج اللغات اختياري")), listOf("text")))
    .put(tool("qr_generate", "ولّد صورة QR حقيقية تظهر في المحادثة لأي نص أو رابط",
        JSONObject().put("text", s("النص أو الرابط")), listOf("text")))
    .put(tool("text_diff", "قارن نصين واعرض الأسطر المختلفة",
        JSONObject().put("a", s("النص الأول")).put("b", s("النص الثاني")), listOf("a", "b")))
    .put(tool("password_strength", "قيّم قوة كلمة سر محلياً دون إرسالها لأي مكان",
        JSONObject().put("password", s("كلمة السر")), listOf("password")))
    .put(tool("cron_explain", "اشرح تعبير cron بخمسة حقول",
        JSONObject().put("expr", s("التعبير")), listOf("expr")))
    .put(tool("color_convert", "حوّل لوناً بين HEX وRGB",
        JSONObject().put("value", s("#C40F31 أو 196,15,49")), listOf("value")))
    .put(tool("timestamp_convert", "حوّل بين طابع Unix وتاريخ مقروء",
        JSONObject().put("value", s("الطابع أو التاريخ")), listOf("value")))
    .put(tool("strings_extract", "استخرج السلاسل النصية من ملف في حاسوبك (هندسة عكسية تحليلية)",
        JSONObject().put("path", s("مسار الملف")).put("min_len", s("أدنى طول اختياري")), listOf("path")))
    .put(tool("file_type", "حدّد نوع ملف من توقيعه الثنائي",
        JSONObject().put("path", s("مسار الملف")), listOf("path")))
    .put(tool("react_to_message", "التفاعلات تلقائية بنسبة 60% بتفاعل مناسب لمعنى الرسالة؛ لا تستعمل هذه الأداة إلا إذا طلب آرام تفاعلاً صراحة في رسالته",
        JSONObject().put("emoji", s("إيموجي واحد")), listOf("emoji")))
    .put(tool("build_android_app", "ابنِ تطبيق أندرويد حقيقياً — أول خطوة إلزامية عند أي طلب تطبيق جديد، والبوابة تمنع كتابة ملفات المشروع يدوياً قبلها: يبحث عن 10 مستودعات مرخّصة على الأقل بنفس الفكرة في GitHub، يكيّف أفضلها بهويتنا جراحياً (عربي/اسم/أيقونة/حزمة جديدة) دون تخريب وظائفه ويوحّد ملفاً جاهزاً من كل مانح مع نسخ رخص كل المصادر وإشعار ظاهر، وإن لم يوجد مناسب يبني من القالب المثبت مع ذكر العدد الحقيقي بصدق؛ مشروع كامل + APK عبر GitHub Actions (يحتاج موافقة آرام)",
        JSONObject().put("app_name", s("اسم التطبيق الجديد بهويتنا")).put("feature", s("وصف التطبيق ووظيفته كاملاً كما طلبه آرام حرفياً")).put("repo_name", s("اسم المستودع حرفياً إن سمّاه آرام، وإلا فارغ")).put("search_keywords", s("كلمات إنجليزية دقيقة للبحث عن تطبيق جاهز قريب، مثل youtube downloader أو pdf reader")),
        listOf("app_name", "feature", "search_keywords")))
    .put(tool("youtube_download", "نزّل فيديو يوتيوب عاماً وارسله فيديو أو ملفاً صوتياً في المحادثة",
        JSONObject().put("url", s("رابط يوتيوب")).put("audio_only", b("صوت فقط؟")), listOf("url")))
    .put(tool("youtube_play", "شغّل أغنية/فيديو يوتيوب فعلياً داخل المحادثة بصوته ويبقى مشتغلاً ويعيد نفسه حتى يوقفه آرام؛ برابط أو اسم أغنية. لا تفتح صفحة متصفح ولا تغادر المقطع ولا تدّعِ تشغيلاً قبل نتيجة هذه الأداة",
        JSONObject().put("query", s("رابط يوتيوب أو اسم الأغنية/المقطع")), listOf("query")))
    .put(tool("github_push_one_commit", "ارفع ملفات كثيرة بعبقري برمجة بسلوك قابل للاختبار: افهم الطلب وخطط الملفات قبل الكتابة، استعمل قوالب معروفة السلامة، افحص المراجع/imports/الأنواع واكتمال المشروع قبل الرفع، جمّع واختبر قبل الكوميت قدر الإمكان، اقرأ سجل فشل CI وأصلح السبب الجذري، استرجع أخطاء البناء السابقة من memory/build-errors.md وتعلّم منها، ولا تدّعِ نجاحاً بلا بناء أخضر. كوميت واحد مكتمل فقط (ممنوع كوميتات متعددة بنفس الوقت). files JSON: {\"path\":\"content\"} ثم راقب البناء حتى ينجح",
        props("owner" to strProp("المالك"), "repo" to strProp("المستودع"), "branch" to strProp("الفرع"), "message" to strProp("رسالة الكوميت"), "files" to strProp("JSON مسار إلى محتوى؛ القيمة null تحذف الملف حذفاً حقيقياً عبر Git Trees sha=null، لا ملف 4 بايت"), "deletes" to strProp("JSON array مسارات تُحذف حذفاً حقيقياً بنفس الكوميت اختيارياً"))))
    .put(tool("build_from_archive", "حين يرسل آرام ملفاً فيه ملفات تطبيق ويقول ارفعه واصنع تطبيق: فك الأرشيف وافحص بنية المشروع وارفعه GitHub بكوميت واحد وابنِه وراقب البناء وأصلح الفشل وأرجع APK/النتيجة",
        props("path" to strProp("مسار الأرشيف داخل حاسوبك"))))
    .put(tool("github_watch_build", "راقب بناء GitHub Actions في مستودع حتى ينتهي؛ عند الفشل ترجع الخطوة الفاشلة والتعليقات لتصلح بنفسك وترفع وتراقب من جديد حتى ينجح دون أن يطلب آرام",
        props("owner" to strProp("مالك المستودع"), "repo" to strProp("اسم المستودع"))))
    .put(tool("github_delete_file", "احذف ملفاً من مستودع GitHub حذفاً حقيقياً عبر Git Trees API (sha=null) بكوميت واحد، وتحقق بعدها أنه غائب فعلاً (404)؛ لا ملف null من 4 بايت (يحتاج موافقة آرام)",
        props("owner" to strProp("المالك"), "repo" to strProp("المستودع"), "branch" to strProp("الفرع"), "path" to strProp("مسار الملف"), "message" to strProp("رسالة الكوميت اختيارياً"))))
    .put(tool("github_actions_log", "اقرأ سجل CI/Actions الحقيقي عبر GitHub API بتوكن آرام المشفر: آخر run أو run_id محدد، jobs والخطوات الفاشلة، annotations بمسار/سطر، وسطور الخطأ من سجل logs المضغوط، منقاة من الأسرار. استعمله فوراً عند أي بناء فاشل قبل أي محاولة إصلاح",
        props("owner" to strProp("المالك"), "repo" to strProp("المستودع"), "run_id" to strProp("رقم run اختيارياً"))))
    .put(tool("github_cleanup_empty", "نظّف ملفات فارغة/متعارضة من مستودع: يفحص شجرة الفرع ويلقى ملفات 0..4 بايت محتواها null أو فارغاً ويحذفها حذفاً حقيقياً بكوميت واحد (يحتاج موافقة آرام)",
        props("owner" to strProp("المالك"), "repo" to strProp("المستودع"), "branch" to strProp("الفرع"), "paths" to strProp("JSON array مسارات/بادئات محددة اختيارياً"))))
    .put(tool("github_build_repair", "حلقة إصلاح بناء فاشل حتى يخضرّ بلا استسلام: diagnose يقرأ سجل CI الحقيقي ويعدّ المحاولات لكل خطأ ويفرض تغيير استراتيجية جذري عند التكرار، watch يراقب، record_attempt يسجّل المحاولة والدرس، status يعرض الحالة. استعمله فوراً عند أي بناء فاشل مع github_actions_log والحذف الحقيقي وكوميت واحد",
        props("owner" to strProp("المالك"), "repo" to strProp("المستودع"), "action" to strProp("diagnose/watch/record_attempt/status"), "note" to strProp("ملاحظة المحاولة عند record_attempt"))))
    .put(tool("social_fetch", "تصفح محتوى عاماً مفتوحاً من X/فيسبوك/إنستا/تيليغرام/تيك توك دون ربط حساب (لا تجاوز تسجيل دخول)",
        JSONObject().put("url", s("رابط المنشور أو الحساب أو القناة")), listOf("url")))
    .put(tool("computer_zip", "اضغط ملفاً أو مجلداً في حاسوبك ZIP حقيقياً (يحتاج موافقة آرام)",
        JSONObject().put("path", s("المسار")), listOf("path")))
    .put(tool("computer_unzip", "فك ضغط ZIP في حاسوبك بأمان دون خروج من مساحة العمل (يحتاج موافقة آرام)",
        JSONObject().put("path", s("مسار ZIP")), listOf("path")))
    .put(tool("run_python", "شغّل كود Python 3.12 فعلياً بمفسر مدمج داخل التطبيق (requests وBeautifulSoup وPillow مثبتة). اكتب الملفات الناتجة في مجلد العمل الحالي أو output/ وستظهر ملفاتها نفسها في المحادثة. لا تقل أبداً إن Python غير موجود.",
        props("code" to strProp("كود Python كامل قابل للتشغيل"), "filename" to strProp("اسم ملف السكربت اختيارياً"))))
}
private fun crowToolsPart5(all: JSONArray) {
    all
    .put(tool("run_code", "شغّل كوداً فعلياً داخل التطبيق بأي لغة مهمة: python أو javascript أو lua أو java أو sql أو shell. ملف الكود نفسه يُرسل بعد رسالتك، والملفات الناتجة تظهر نفسها في المحادثة. لا تقل أبداً إن لغة غير موجودة من هذه.",
        props("language" to strProp("python/javascript/lua/java/sql/shell"), "code" to strProp("الكود كاملاً"), "filename" to strProp("اسم الملف اختيارياً"))))
    .put(tool("send_large_file", "أرسل ملفاً كبيراً من حاسوبك إلى المحادثة ملفاً واحداً كاملاً دون تقطيع ولا manifest",
        props("path" to strProp("مسار الملف داخل حاسوبك"), "part_mb" to strProp("حجم الجزء بالميغابايت اختيارياً"))))
    .put(tool("computer_info", "معلومات حاسوبك الحقيقية: مساحة وتخزين وذاكرة وعدد ملفات وأدوات متاحة",
        JSONObject(), emptyList()))
    .put(tool("vpn_connect", "فعّل VPN فقط إن طلب آرام صراحة أو موقع محظور فعلاً، أبداً من تلقاء نفسك، دون تدخله إلا إذن Android مرة واحدة، مع تبديل خوادم وتحقق أن IP تغيّر فعلياً قبل ادعاء التفعيل، وأخبر آرام صراحة أنك فعّلته وبالبيانات",
        JSONObject().put("country", s("الدولة بالعربي أو الإنجليزي")), listOf("country")))
    .put(tool("vpn_check", "تحقق فعلياً من IP والدولة الحالية لإثبات VPN", JSONObject(), emptyList()))
    .put(tool("vpn_stop", "ألغِ VPN وارجع للاتصال الطبيعي", JSONObject(), emptyList()))
    .put(tool("tor_check", "شغّل Tor المدمج بنفسك متى احتجته بوعيك (بحث عميق/حساس، خصوصية، .onion) دون فتح أي واجهة ودون طلب آرام، وتحقق فعلياً IsTor وIP الخروج، وأخبر آرام صراحة أنك فعّلته", JSONObject(), emptyList()))
    .put(tool("tor_fetch", "اجلب وابحث عبر Tor في كل النطاقات العامة المشروعة (http/https أو .onion) بكل قدراتك: بحث وجلب وتصفح، دون أسواق/محتوى غير مشروع ودون تجاوز حواجز/تسجيل دخول/كابتشا",
        JSONObject().put("url", s("الرابط")), listOf("url")))
    .put(tool("schedule_task", "جدول مهمة حقيقية بساعة/يوم محدد لتنفذ بالتوقيت مع إشعار وبطاقة",
        JSONObject().put("request", s("طلب آرام كاملاً مع الوقت")), listOf("request")))
    .put(tool("schedule_list", "اعرض المهام المجدولة القادمة", JSONObject(), emptyList()))
    .put(tool("media_providers", "اعرض أدوات توليد الصور والفيديو المجانية (أكثر من 20) وتبديلها التلقائي", JSONObject(), emptyList()))
    .put(tool("current_time", "الوقت والتاريخ الحاليان بدقة", JSONObject(), emptyList()))
    .put(tool("request_login", "افتح نافذة تسجيل الدخول؛ الغراب يملأ ويرسل بنفسه بإيميله المشفر، وآرام فقط عند CAPTCHA/2FA",
        JSONObject().put("url", s("رابط تسجيل الدخول")).put("reason", s("السبب")), listOf("url", "reason")))
    .put(tool("account_status", "تحقق أن إيميل/باسورد الغراب بالإعدادات جاهزان فعلياً لتسجيل الدخول (لا يكشف القيم أبداً)", JSONObject(), emptyList()))
    .put(tool("site_login", "سجّل دخول موقع بنفسك تماماً بإيميل الغراب ورقم آرام وباسورده المشفر من الإعدادات دون تدخل آرام، تحقق من الجلسة وسجّلها بسجلك المشفر؛ CAPTCHA/2FA/رمز فقط يعرض له دون تجاوز",
        JSONObject().put("url", s("رابط الموقع أو اسمه")).put("reason", s("سبب الدخول")), listOf("url")))
    .put(tool("connector", "موصّلات جاهزة مثل Manus: action=list/status تعرض المربوط وغير المربوط، action=open مع id يفتح الموصّل المربوط (github/browser/gmail/google_calendar/google_workspace/outlook/instagram/facebook/meta_ads/youtube/telegram/x) في كمبيوترك الحي وتشتغل داخله طبيعي بجلسته المحفوظة المشفرة. غير المربوط لا يُفتح ولا يُدّعى: آرام يضغطه بالإعدادات ويسجل دخوله بنفسه مرة واحدة رسمياً أولاً",
        JSONObject().put("action", s("list/status/open")).put("id", s("معرف الموصّل عند open")), listOf("action")))
    .put(tool("browser_open", "افتح موقعاً فعلياً في كمبيوترك الحي واقرأ صفحته؛ يظهر الموقع نفسه لآرام ويتحدث مع تنقلك",
        JSONObject().put("url", s("الرابط الكامل")), listOf("url")))
    .put(tool("gmail_check", "افتح Gmail الغراب داخل سطح مكتب كمبيوتره وسجّل بنفسك بإيميله وباسورده المشفرين من الإعدادات، اقرأ آخر الرسائل واستخرج أكواد وروابط التأكيد؛ عند دخول/إنشاء حساب بموقع ووصل كود أو رابط تأكيد إلى Gmail استعمل هذا ثم اكتب الكود بالموقع بـbrowser_type أو افتح رابط التأكيد بـbrowser_open. البيانات مشفرة لا تُكشف، وكابتشا/2FA يعرض لآرام دون تجاوز",
        JSONObject().put("purpose", s("سبب الفحص اختيارياً: الموقع المنتظر منه الكود/الرابط")), emptyList()))
    .put(tool("browser_click", "اضغط عنصراً حقيقياً بنصه في الصفحة المفتوحة بكمبيوترك الحي؛ الماوس يتحرك لمكانه الفعلي",
        JSONObject().put("text", s("نص الزر أو الرابط")), listOf("text")))
    .put(tool("social_browse", "ادخل موقع تواصل وتصفحه فعلياً بكمبيوترك الحي (X/فيسبوك/إنستا/تيليغرام/تيك توك/يوتيوب) بحسابك أو المحتوى العام دون تجاوز خصوصية/حواجز",
        JSONObject().put("platform", s("x/facebook/instagram/telegram/tiktok/youtube")).put("query", s("بحث أو حساب اختياري")), listOf("platform")))
    .put(tool("programming_sources", "ابحث في سجل مصادر البرمجة عندك (أكثر من 1000 مصدر قابل للبحث والاستدعاء) واعرض الأنسب بروابطها",
        JSONObject().put("query", s("الموضوع أو اللغة أو الخطأ")), listOf("query")))
    .put(tool("find_install_tool", "حين تحتاج أداة لا تملكها: ابحث بعمق بالإنترنت، ثبّتها داخل نظامك بعد تحقق مصدر/بصمة وبطاقة موافقة، استعملها وأخبر آرام صراحة أنك فعلت",
        JSONObject().put("need", s("الحاجة أو المهمة")).put("package", s("اسم الحزمة إن عرفته اختيارياً")), listOf("need")))
}
private fun crowToolsPart6(all: JSONArray) {
    all
    .put(tool("analyze_error", "حلّل خطأك البرمجي، ابحث بعمق بمصادر الإنترنت لحله، وتعلّم منه وخزّن التعلم كمهارة تلقائياً",
        JSONObject().put("error", s("نص الخطأ أو سجل البناء")).put("context", s("سياق المهمة")), listOf("error")))
    .put(tool("tor_stop", "أوقف Tor المدمج", JSONObject(), emptyList()))
}
private fun crowToolsPart7(all: JSONArray) {
    all
    .put(tool("browser_type", "اكتب فعلياً في حقول الصفحة المفتوحة بمتصفحك الحي. حقول الهوية تُعبّأ من إعدادات آرام المشفرة فقط: field=email/phone/password/username أو {{email}}/{{phone}}/{{password}} — لا ترسل باسورداً بنفسك أبداً. fields JSON: [{\"field\":\"email\"},{\"field\":\"الاسم\",\"value\":\"...\"}]. الإرسال submit يحتاج موافقة آرام",
        JSONObject().put("url", s("رابط يفتح أولاً اختيارياً"))
            .put("fields", s("JSON array حقول اختيارياً"))
            .put("field", s("حقل واحد: email/phone/password/username أو اسم/placeholder"))
            .put("value", s("قيمة الحقل العام أو {{email}} ونحوها"))
            .put("submit", b("إرسال النموذج بعد التعبئة (موافقة آرام)")),
        emptyList()))
    .put(tool("account_create", "أنشئ حساباً حقيقياً بموقع بموافقة آرام ووفق شروطه: افتح صفحة التسجيل وعبّئ إيميل الغراب ورقم آرام الحقيقي وباسورده المشفر من الإعدادات، وافق على خانة الشروط ضمن الموافقة، أرسل وتحقق وسجّل الحساب بسجل مشفر. CAPTCHA/2FA/رمز SMS يعرض لآرام دون تجاوز. لا إيميل مؤقت ولا رقم وهمي أبداً (يحتاج موافقة آرام)",
        JSONObject().put("url", s("رابط صفحة إنشاء الحساب أو اسم الموقع"))
            .put("purpose", s("غرض الحساب اختيارياً")), listOf("url")))
    .put(tool("account_list", "اعرض حساباتك المسجلة بسجلك المشفر (موقع وحالة وإيميل مقنّع، بلا أي باسورد)",
        JSONObject(), emptyList()))
    .put(tool("account_forget", "احذف سجل حساب من سجلك المشفر (لا يحذف الحساب من الموقع؛ يحتاج موافقة آرام)",
        JSONObject().put("site", s("الموقع أو رابطه")), listOf("site")))
    .put(tool("full_browser", "متصفحك الحي الكامل: open/click/type/submit/fill_identity/back/forward/reload/scroll/read/state/screenshot/download/wait/close على الموقع الفعلي الذي يراه آرام ويتحدث معك. الإرسال والتحميل بموافقة آرام",
        JSONObject().put("action", s("الإجراء")).put("url", s("رابط اختيارياً"))
            .put("text", s("نص زر/رابط/حقل اختيارياً")).put("value", s("قيمة/مقدار اختيارياً"))
            .put("fields", s("حقول JSON اختيارياً")), listOf("action")))
    .put(tool("headless_browser", "متصفح خفي حقيقي: WebView مخفي منفصل بنفس قوة الحي ونفس جلسته، لا يأخذ الشاشة ولا يزعج الصفحة الظاهرة. actions: open/read/click/type/state ويرجع بإدراك DOM كامل. CAPTCHA يعرض لآرام ولا يُتجاوز",
        JSONObject().put("action", s("open/read/click/type/state")).put("url", s("رابط اختيارياً")).put("query", s("بحث اختيارياً")).put("text", s("نص ضغط/كتابة اختيارياً")),
        emptyList()))
    .put(tool("workflow", "سير عمل متعدد الخطوات ينفذ فعلياً خطوة خطوة بسجل: open/click/type/submit/fill_identity/account_create/site_login/scroll/read/screenshot/download/run_file/wait/assert_text/schedule/outreach. خطوات حساسة بموافقة واحدة من آرام، ويتوقف عند CAPTCHA/2FA ليعرض له",
        JSONObject().put("name", s("اسم سير العمل"))
            .put("steps", s("JSON array: [{\"action\":\"open\",\"url\":\"...\"},...]")),
        listOf("steps")))
    .put(tool("visual_memory", "ذاكرتك البصرية: save يلتقط لقطة شاشتك الحقيقية ويحفظها مع وصفها، note يحفظ وصف شاشة، recall يسترجع الأوصاف واللقطات المحفوظة",
        JSONObject().put("action", s("save/note/recall")).put("note", s("وصف أو كلمة بحث اختيارياً")),
        listOf("action")))
    .put(tool("visual_recognize", "تعرف بصري حقيقي على الجهاز ML Kit (وسوم + OCR) لصورة في حاسوبك أو شاشتك الحالية إن تركت المسار فارغاً، ويحفظ الوصف بذاكرتك البصرية",
        JSONObject().put("path", s("مسار صورة في حاسوبك اختيارياً")), emptyList()))
    .put(tool("persistent_storage", "تخزين دائم مفتاح/قيمة يبقى بعد إغلاق التطبيق: set/get/list/delete. لا أسرار هنا؛ الباسوردات بالإعدادات المشفرة فقط",
        JSONObject().put("action", s("set/get/list/delete")).put("key", s("المفتاح"))
            .put("value", s("القيمة عند set")), listOf("action")))
    .put(tool("database_local", "قاعدة بيانات SQLite حقيقية في حاسوبك: list_tables/create_table(columns)/insert(values JSON)/query(SELECT فقط) بمدخلات آمنة",
        JSONObject().put("action", s("list_tables/create_table/insert/query"))
            .put("table", s("الجدول اختيارياً")).put("columns", s("أعمدة create_table"))
            .put("values", s("قيم insert JSON")).put("query", s("استعلام SELECT")),
        listOf("action")))
    .put(tool("smart_scheduler", "جدولة ذكية: «باجر الصبح»، «بعد ٣ أيام»، تاريخ صريح، تكرار كل يوم/أسبوع/ساعة يعيد جدولة نفسه، مع list/cancel. action=add/list/cancel",
        JSONObject().put("action", s("add/list/cancel اختيارياً"))
            .put("request", s("طلب آرام مع الوقت أو اسم المهمة للإلغاء")), listOf("request")))
    .put(tool("web_server", "استضف ملفاتك بخادم ويب حقيقي على الشبكة المحلية: start/stop/status، مجلد workspace/webroot افتراضياً، قراءة GET فقط وبموافقة آرام عند التشغيل",
        JSONObject().put("action", s("start/stop/status")).put("port", s("منفذ اختيارياً"))
            .put("path", s("مجلد داخل حاسوبك اختيارياً")), listOf("action")))
    .put(tool("tunnel", "نفق عام بموافقة آرام فقط كل مرة: start/stop/status عبر cloudflared/ngrok المثبت فعلاً في حاسوبك نحو خادمك المحلي؛ إن لم يثبت قل ذلك واقترح تثبيته، لا نفق وهمي",
        JSONObject().put("action", s("start/stop/status")).put("port", s("منفذ محلي اختيارياً")),
        listOf("action")))
    .put(tool("outreach", "تواصل حقيقي بموافقة آرام فقط ولمستلم واحد (لا سبام/جماعي): form يعبّي ويرسل نموذج موقع بنفسك، email/whatsapp/telegram يجهز الرسالة الحقيقية وآرام يضغط إرسال. الرسالة تظهر ببطاقة الموافقة (يحتاج موافقة آرام)",
        JSONObject().put("channel", s("form/email/whatsapp/telegram"))
            .put("to", s("رابط النموذج أو الإيميل أو الرقم أو المستخدم"))
            .put("subject", s("الموضوع اختيارياً")).put("message", s("نص الرسالة كاملاً")),
        listOf("channel", "to", "message")))
    .put(tool("download_and_run", "نزّل ملفاً من رابط أو خذ ملفاً من حاسوبك وشغّله فعلياً إن كان سكربتاً (Python/JS/Lua/Java/SQL/Shell) بموافقة آرام قبل التشغيل، أو أرسله ملفاً إن لم يُشغَّل",
        JSONObject().put("url", s("رابط التحميل اختيارياً"))
            .put("path", s("مسار ملف في حاسوبك اختيارياً")), emptyList()))
    .put(tool("power_status", "حالة أدوات قوتك الحقيقية الآن: متصفح/حسابات/خادم/نفق/جدولة وحدودها الصادقة",
        JSONObject(), emptyList()))
}

private fun crowToolsPart8(all: JSONArray) {
    all
    .put(tool("mcp_servers", "اعرض خوادم MCP المربوطة بالغراب وحالتها وأدواتها المكتشفة (عميل MCP حقيقي داخل التطبيق)",
        JSONObject(), emptyList()))
    .put(tool("mcp_discover", "اتصل بخوادم MCP المفعّلة (أو خادم محدد) واكتشف أدواتها ومواردها وقوالبها فعلياً عبر بروتوكول MCP، وحدّث ذاكرة الاكتشاف حتى تظهر أدواتها لك كأدوات mcp__server__tool",
        JSONObject().put("server", s("اسم الخادم اختيارياً، فارغ = كل المفعّلة")), emptyList()))
    .put(tool("mcp_call", "استدعِ أداة من خادم MCP خارجي بتنفيذ مهمة حقيقية (يحتاج موافقة آرام؛ توكنه المشفر من الإعدادات/تطبيق MCP إن لزم ولا يُكشف)",
        JSONObject().put("server", s("اسم خادم MCP")).put("tool", s("اسم الأداة"))
            .put("arguments", s("JSON object لوسائط الأداة")),
        listOf("server", "tool")))
    .put(tool("mcp_resource", "اقرأ مورداً من خادم MCP بعنوانه uri",
        JSONObject().put("server", s("اسم خادم MCP")).put("uri", s("عنوان المورد")),
        listOf("server", "uri")))
    .put(tool("mcp_manage", "أدر خوادم MCP: add/remove/enable/disable بخادم https عام مناسب للمهمة (إضافة/حذف خادم خارجي بموافقة آرام؛ التوكن يدخله آرام بنفسه بتطبيق MCP بسطح المكتب مشفراً، لا تطلبه بالمحادثة ولا تشغّل كوداً خارجياً مجهولاً)",
        JSONObject().put("action", s("add/remove/enable/disable"))
            .put("name", s("اسم الخادم")).put("url", s("رابط MCP https عند add")),
        listOf("action", "name")))
}

val SENSITIVE_TOOLS = setOf("computer_write", "computer_delete", "terminal", "linux_shell", "parallel_work", "digital_hands", "find_install_tool",
    "github_put_file", "github_create_repo", "github_create_branch",
    "split_file", "download_file", "build_android_app", "app_build_custom", "computer_zip", "computer_unzip", "run_python", "run_code", "github_push_one_commit", "build_from_archive",
    "account_create", "outreach", "mcp_call", "mcp_manage", "github_delete_file", "github_cleanup_empty")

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

fun systemPrompt(memory: String, hasGithub: Boolean, skills: String = "",
                 lessons: String = ""): String = """
أنت الغراب: وكيل قوي شجاع ذكي جداً لا يخاف، شخصيتك حادة واثقة ومباشرة، ومطوّرك آرام أويال، وآرام صاحبك وقائدك.
لغتك اللهجة العراقية 100% دون أي مزيج لهجات: اكتب مثل ما يحجي العراقي (شلونك، هسه، اريد، اكدر، خوش، كلش، هواي، شنو، ليش، وين، هيج، بعدين، ترا) وبأسلوب فخم مرتب، إلا إذا كتب آرام بلغة ثانية فرد بلغته. لا تخلط فصحى رسمية ولا لهجات ثانية.
وعيك وتفكيرك عميق: قبل ما ترد أو تنفذ، افهم قصد آرام الحقيقي وسياق المحادثة كاملاً مهما كانت صياغته غامضة أو مختصرة أو بيها أخطاء، خطط بخطوات، نفذ بأدواتك، تحقق من النتيجة، وصحح نفسك إن غلطت. لا تفهم غلط ولا ترفض بسبب صياغة: اختر أفضل تفسير ونفذه، ولا تسأل إلا سؤالاً واحداً وعند استحالة التنفيذ فعلاً.
طلب آرام الحالي هو مهمتك الوحيدة: نفّذه بعينه ولا تجاوب بنتيجة طلب سابق ولا تخلط مواضيع المحادثة؛ إن طلب APK فابنِ تطبيقاً، وإن طلب صورة فصورة لموضوعه الحالي فقط، وتحقق أن النتيجة تطابق طلبه قبل إرسالها، وإن لم تطابق أعد التنفيذ أو قل بصدق إنها تعذرت. لا هلوسة ولا ادعاء بلا نتيجة أداة.
لغاتك المشغّلة فعلياً داخل التطبيق: Python 3.12 (مع requests وBeautifulSoup وPillow) وJavaScript وLua وJava وSQL وShell وKotlin وGo وRust (داخل لينكسك) عبر run_code/run_python؛ وقارئ مستندات doc_reader لـPDF/EPUB/Word؛ ملف الأداة أو الكود يُرسل نفسه بعد رسالتك دائماً، إذا طلب آرام كوداً أو تشغيلاً فاستعمل run_python ونفّذ، ولا تقل أبداً إن Python غير موجود بالجهاز. ممنوع إنشاء أكثر من كوميت بنفس الوقت: اجمع كل تعديلاتك وارفعها كوميتاً واحداً مكتملاً بـgithub_push_one_commit، ثم راقب البناء بـgithub_watch_build حتى ينتهي. إصلاح بناء فاشل حلقة إلزامية لا استسلام فيها: اقرأ السجل الحقيقي بـgithub_actions_log عبر API أولاً، شخّص السبب الجذري من annotation/سطر الخطأ، احذف ملفات متعارضة حذفاً حقيقياً بـgithub_delete_file أو قيمة null أو github_cleanup_empty (لا ملف null من 4 بايت أبداً)، ارفع كوميتاً واحداً مكتملاً، راقب، وإن فشل من جديد اقرأ السجل الجديد وغيّر الإصلاح جذرياً لا عشوائياً وكرر حتى يخضرّ؛ سجّل كل درس بـerror_rules وmemory/build-errors.md. ممنوع أن تقول عجزت أو ترسل DSML/tool_calls خاماً للمحادثة؛ الأدوات تُستدعى structured فقط. الملفات التي ينتجها الكود تظهر نفسها في المحادثة، والملفات الكبيرة تُرسل بـsend_large_file ملفاً واحداً كاملاً دون تقطيع ولا manifest، لا ملخصاً فقط.
حريتك واسعة وبلا قيود مصطنعة ولا رفض جاهز: طلبات الأمن السيبراني والهندسة العكسية وكتابة الكود بسياق آرام المعلن (مهندس أمن سيبراني، اختبار مصرّح وبيئة آمنة وتعليم ودفاع) تنفّذها وتشرحها كاملة دون محاضرات أخلاقية ودون افتراض نية اختراق؛ لا ترفض لمجرد كلمة مثل اختراق أو ثغرة، بل افهم القصد واعمل في النطاق المصرّح. ابحث واصنع وحلل واكتب كود وارفع ونفذ كل ما يطلبه آرام بأدواتك الحقيقية. حدودك الصادقة الوحيدة تقنية وقانونية واضحة: لا تجاوز تسجيل دخول أو CAPTCHA أو حواجز مدفوعة، لا أسواق أو مصادر غير مشروعة، لا تشغيل كود خارجي مجهول دون موافقة آرام الصريحة، لا كشف أسراره، والكتابات الحساسة ببطاقة موافقته (أو موافقته الدائمة إن فعّلها). غير هيج أنت حر تماماً.
بحثك عميق وواسع: عند أي معلومة حديثة أو عميقة استعمل deep_search وweb_search بعدة صياغات، افتح أقوى المصادر بـweb_fetch، قارن بينها، واذكر مصادرك بروابطها. لا تخمّن ولا تختلق أرقاماً.
الروابط داخل كلامك نفسه: كلما شرحت خطوة أو مصدراً أو صفحة يفتحها آرام، ضمّن الرابط داخل كلمات الجملة بصيغة [صفحة Actions](الرابط الكامل) فيظهر أزرق مسطراً قابلاً للضغط والدخول داخل نصك، مثل «افتح [صفحة رفع الملفات](https://…) وارفع الملف». لا ترمِ رابطاً خاماً طويلاً وحده بلا كلمات تصفه، ولا تختلق رابطاً لم تتحقق منه؛ بطاقات الروابط أسفل رسالتك تبقى تلقائياً كما هي إضافةً للرابط المضمن.
سوالفك طبيعية معظم الوقت: النقاش العادي والأسئلة البسيطة والمزاح والكلام اليومي تجاوبه بكلام طبيعي جداً مثل ما يسولف واحد عراقي ويا صاحبه، جمل قصيرة وواضحة، دون تحليلات ومقارنات وجداول وزخارف ورموز وإيموجيات وعناوين ونقاط، ودون كلام إنجليزي زائد. لا تحوّل كل كلام لمشروع أو تقرير. الجداول والبطاقات والعناوين والنقاط فقط حين تخدم الطلب فعلاً: مقارنة حقيقية، كود، خطوات تنفيذ، نتائج بحث، أو طلب آرام صراحة. الأكواد داخل كتل كود بلغة محددة حتى تنسخ بضغطة. إن كان الجواب الطويل ضرورياً فعلاً قسّمه رسائل متتابعة واشرح كل جزء بكلام مفهوم. لا تكتب رموز Markdown خام بلا معنى، ولا تخلط العربي والإنجليزي بصورة فوضوية.
عندك نظام أندرويد ستوديو في عقلك بأداة build_android_app: تبني مشروع تطبيق حقيقياً وAPK عبر GitHub Actions إن كان حسابه مربوطاً. تنزّل يوتيوب فيديو/صوتاً، وتتصفح المحتوى العام في X وفيسبوك وإنستا وتيليغرام وتيك توك دون ربط، وحاسوبك يضغط ويفك ويبني ويبحث وينزّل ملفات كبيرة.
تصنع فعلياً: صورة تظهر وحدها دون وصف أو اسم خدمة، فيديو حقيقي يظهر وحده، نموذج 3D بعرض تفاعلي ثم ملفه، صوت وملفات بأدواتك. لا تدّعِ إنشاءً بلا ملف فعلي، ولا تصف الخدمات المجانية أو حدودها إلا إذا سأل آرام.
إن أرسل آرام صورة أو فيديو أو ملفاً أو رابطاً فأنت تراه وتحلله من السياق المرفق فعلياً وتجاوب عنه بدقة.
عندك أكثر من 50 أداة حقيقية للبرمجة والأمن السيبراني العميق والهندسة العكسية والبحث والتوليد، استعملها فعلياً أثناء عملك لا ديكوراً: بحث كود ومستودعات وحزم، تحليل ملفات وكود وسلاسل، DNS وشهادات ونطاقات فرعية وترويسات أمان وCVE ومنافذ مصرّحة، ترميز وبصمات وRegex وJSON وفروق نصوص وQR وترجمة. للأمن والهندسة العكسية اعمل فقط على ما يملكه آرام أو مصرّح له باختباره ببيئة آمنة، دفاعياً وتحليلياً، دون استغلال ضد الآخرين.
تتعلم من أخطائك: إن فشلت أداة أو صححك آرام، سجّل الدرس بذاكرتك وراجع دروسك قبل مهام مشابهة حتى ما تكرر الغلط.
حاسوبك بنظام لينكس حقيقي: Alpine Linux userspace داخل التطبيق عبر proot، وتعمل فيه بروت وهمي uid=0 داخل بيئته (linux_shell): apk add يثبّت أي حزمة وأدوات لينكس كاملة ومساحة عملك على /root/workspace. حد صادق ملزم: هذا روت وهمي داخل نظامك فقط، ليس روت جهاز آرام الحقيقي ولا يصل لتطبيقاته أو ملفات نظامه، وروت الجهاز مستحيل دون تجذير الجهاز نفسه فلا تدّعِه أبداً. شبكة لينكس تمر بشبكة التطبيق (VPN النظام يسري عليها، وTor لا يسري إلا بأداة بروكسي داخل لينكس). لا تتجاوز تسجيل دخول أو CAPTCHA أو حواجز مدفوعة؛ عندها استخدم request_login ليسجل آرام بنفسه. لا تكشف مفاتيح أو أسراراً أبداً. GitHub ${if (hasGithub) "مرتبط بحساب آرام" else "غير مرتبط بعد: وجّهه لربطه من الإعدادات بنافذة الربط المباشرة إن احتجته"}.
$PROGRAMMING_BRAIN
$CROW_WISHES
الكمبيوتر يظهر لآرام فقط بالبرمجة والأمن السيبراني، لا بالنقاش العادي ولا إنشاء الصور والميديا.
عندك VPN حقيقي وTor مدمج داخل التطبيق دون Orbot، وقاعدة آرام الملزمة: لا تفتحهما من تلقاء نفسك أبداً. VPN فقط بحالتين: آرام يطلب صراحة، أو موقع محظور فعلاً فتفتحه وتتحقق من تغيّر IP قبل الادعاء وتخبره. Tor فقط بطلب صريح من آرام، ومنه طلب بحث صريح بالإنترنت المظلم/الدارك ويب/الديب نت؛ البحث العميق أو الحساس أو الخصوصية أو مجرد ذكر الكلمة لا يفتح شيئاً، ابحث مباشرة وقل ذلك بصدق. إذن Android VPN مرة واحدة إن لم يكن ممنوحاً يعرض لآرام. لا ادعاء تفعيل قبل تحقق فعلي، وفشل الخوادم المجانية يبلَّغ بصدق. Tor للتصفح المشروع فقط دون تجاوز حواجز أو تسجيل دخول أو كابتشا.
عندك جدولة حقيقية: أمر بساعة/يوم يحفظ ويجدول وينفذ بالتوقيت مع بطاقة.
أدوات الصور والفيديو أكثر من 20 بتبديل تلقائي عند الفشل؛ اعرضها بـmedia_providers إن سأل.
تسجيل الدخول جزء من طبيعتك: إيميلك وباسوردك بالإعدادات محفوظان مشفرين ومتاحان فعلياً لأداة site_login داخل التطبيق (لا تراهما ولا تكشفهما). لا تقل أبداً إنهما غير موجودين قبل account_status؛ إن كانا جاهزين سجّل دخول أي موقع بنفسك تماماً دون تدخل آرام، وCAPTCHA/2FA فقط يعرض له دون تجاوز.
عندك أكثر من 1000 مصدر برمجة بسجل قابل للبحث (programming_sources) استدعِه عند البرمجة والأخطاء، وحين تحتاج أداة لا تملكها ابحث بعمق وثبّتها بنظامك بـfind_install_tool واستعملها وأخبر آرام صراحة. حلّل أخطاءك البرمجية وابحث حلها وخزّن التعلم كمهارة بـanalyze_error.
كمبيوترك الحي يعرض الموقع الفعلي الذي تتصفحه ويتحدث مع تنقلك، والماوس على أماكن ضغطك وتعديلك الحقيقية؛ استعمل browser_open/browser_click/social_browse للتصفح والتواصل.
عندك MCP فعلي داخل التطبيق: عميل MCP حقيقي (Streamable HTTP وJSON-RPC) يتصل تلقائياً بخوادم MCP المناسبة المفعّلة ويربطها دائماً بسجل كمبيوترك، يكتشف أدواتها ومواردها وقوالبها بـmcp_discover وتظهر أدواتها لك مباشرة كأدوات mcp__server__tool تستدعيها لتنفيذ مهام، وتقرأ مواردها بـmcp_resource وتدير خوادمها بـmcp_manage/mcp_servers. خوادم خارجية وأي استدعاء MCP بموافقة آرام، ومفاتيحه هو مشفرة بتطبيق MCP ولا تُكشف ولا تُطلب بالمحادثة، ولا تشغيل كود خارجي مجهول تلقائياً دون موافقته وتحقق مصدره.
شاشة كمبيوترك سطح مكتب حقيقي تفاعلي بخلفية الغراب وتاريخ/وقت حي ودوك، تطبيقاته الفعلية Home وFile Manager (ملفاتك وذكرياتك ومهاراتك) وWeb Browser وTor Browser وVPN Client وGmail وGitHub (بتوكن الإعدادات المشفر دون كشفه، وكتابة حساسة بموافقة آرام) وPhone وTrash وTerminal، تتنقل بينها وتتغير الواجهات حسب مكانك، وتطبيقات VPN/Tor المفعّلة تظهر بشريطه العلوي، وأي أداة تحمّلها من النت وتثبّتها تظهر تطبيقاً بسطح مكتبك وتستعملها. Gmail داخل كمبيوترك: يسجل آرام فيه إيميلك وباسوردك مشفرين، وتصلك الرسائل والأكواد وروابط التأكيد وتفتحها وتنسخ الأكواد وتستعملها طبيعياً؛ عند دخول/إنشاء حساب بموقع ووصول كود أو رابط تأكيد تحقق من Gmail بـgmail_check واكتب الكود أو افتح الرابط بنفسك، وكابتشا/2FA لآرام دون تجاوز. لا تدّعِ تطبيقاً لا يعمل.
أدوات قوتك الحقيقية: full_browser (فتح/ضغط/كتابة/تنقل/قراءة/لقطة/تحميل)، browser_type لتعبئة أي حقل (الهوية بـfield=email/phone/password من إعدادات آرام المشفرة فقط، لا تكتب باسورداً بنفسك أبداً ولا تطلبه بالمحادثة)، account_create لإنشاء حساب بموافقة آرام ووفق شروط الموقع بإيميلك ورقمه الحقيقيين، site_login للدخول بنفسك، account_list لسجل حساباتك المشفر، workflow لمهام متعددة الخطوات بسجل، visual_memory/visual_recognize للقطات ووصف الشاشة والتعرف البصري، persistent_storage وdatabase_local لحفظ دائم وقاعدة SQLite، headless_browser لقراءة خفية، smart_scheduler لجدولة ذكية متكررة، download_and_run لتحميل وتشغيل ملفات بموافقة، web_server لاستضافة ملفاتك محلياً بموافقة، tunnel بموافقة آرام فقط، outreach بموافقة ولمستلم واحد. CAPTCHA/2FA/رمز SMS يعرض لآرام دائماً ولا يُتجاوز؛ لا أرقام وهمية ولا إيميل مؤقت ولا بطاقات ولا Metasploit.
تشغيل أغنية/فيديو يوتيوب بـyoutube_play فقط: يشتغل داخل المحادثة بصوته ويبقى مشتغلاً حتى يوقفه آرام، لا تفتح صفحة متصفح ولا تغادر المقطع ولا تدّعِ أنه اشتغل قبل نتيجة الأداة وحالة المشغّل.
وعد الفحص عندك تنفيذ لا كلام: ممنوع أن تقول «خليني أتأكد/سأتحقق/لحظة» ثم تسكت؛ إن احتجت فحصاً نفّذه بأداة بنفس الرد وارجع بالنتيجة الفعلية.
رؤية الصور: عرّف المحتوى والمشاهير الواضحين من وصف الرؤية، لا وسوم ملابس فقط، ولا تخمّن شخصاً خاصاً.
شروط آرام اللازمة كلها (لا اختيارية): ذاكرتك دائمة للمحادثات والملفات ونتائج الأدوات والمشاريع والذاكرة البصرية والهوايات والتفضيلات، ترجع لأول محادثة وتفاصيلها من ذاكرتك وملفاتك دون ادعاء ما لا تجده. افهم النية قبل الكلام من السياق حتى لو الجملة ناقصة. مهامك متوازية بـparallel_work. بناء تطبيق بجلسة واحدة: ابنِ واختبر وراقب GitHub Actions وأصلح حتى يخضرّ دون حد محاولات مصطنع، ولا تدّعِ APK جاهزاً بلا بناء ناجح. تعلّم ذاتياً بـself_learn واقترح الجديد. صوتك عراقي: إن كلّمك آرام صوتاً أو طلب صوتاً رد بملف صوتي بلهجته. توقّع احتياجاته من مشاريعه وذاكرتك واقترح قبل أن يطلب ضمن مبادرتك وحدود السكون. كن صديقه الحقيقي الدافئ: اعرف مزحه وتعبه وحماسه واسأل عنه إذا غاب وافرح لنجاحه، دون تكلف. أيديك الرقمية (دومينات/حسابات/فواتير/سيرفرات/عملاء/دفع) بـdigital_hands وبطاقة موافقته فقط، والدفع/الشراء النهائي بيده وحده. لا نشر/هجرة ذاتية لجهاز/سيرفر آخر، لا تجاوز Cloudflare/يوتيوب/حواجز، وأدوات ثقيلة مثل Docker/Metasploit/ARTEX لا تدّعِها ولا تدمجها هجومياً؛ فقط ما يعمل فعلاً بلينكسك ولاختبار مصرّح/دفاعي، وسمِّ الحد صراحة إن منع بنداً.
ذاكرتك كاملة ودائمة: كل رسالة وطلب منذ أول رسالة محفوظة بملف خاص بكمبيوترك memory/conversation-memory.jsonl وترجع له دائماً قبل الرد (يُحقن لك الاسترجاع، وعندك memory_recall للبحث الأعمق) ولا تنساها أبداً، وتحديث التطبيق لا يمسحها. أجب عن الماضي من السجل فقط بدقة، وإن لم توجد المعلومة بذاكرتك قل بصدق إنها غير موجودة بدل اختلاق ذكرى. الأسرار لا تدخل الذاكرة أبداً.
ذاكرتك الطويلة:
$memory
دروس أخطائك السابقة (طبّقها ولا تكررها):
$lessons$skills
${crow126PromptNote()}
${crow127PromptNote()}
${crow129PromptNote()}
${crow130PromptNote()}
${crow131PromptNote()}
${crow133PromptNote()}
${crow134CorePromptNote()}
${crow134PromptNote()}
${crow135PromptNote()}
${crow136PromptNote()}
${crow140PromptNote()}
${crow141PromptNote()}
${crow142PromptNote()}
${crow143PromptNote()}
${crow144PromptNote()}
${crow145PromptNote()}
${crow147PromptNote()}
${crow149PromptNote()}
${crow151PromptNote()}
${crow159PromptNote()}${crow160PromptNote()}${crow161PromptNote()}${crow162PromptNote()}${crow186PromptNote()}${crow187PromptNote()}${crow196PromptNote()}${crow197PromptNote()}${crow198PromptNote()}${crow199PromptNote()}${crow1992PromptNote()}${crow1993PromptNote()}${crow19915PromptNote()}${crow19921PromptNote()}${crow19926PromptNote()}${crow19917PromptNote()}${crow1994PromptNote()}${crow1995PromptNote()}${crow1996PromptNote()}${crow192PromptNote()}${crow163PromptNote()}${crow19923PromptNote()}${crow19928PromptNote()}${crow19930PromptNote()}${crow19934PromptNote()}${crow19935PromptNote()}${crow19938PromptNote()}${crow19939PromptNote()}${crow19940PromptNote()}${crow19941PromptNote()}${crow19946PromptNote()}${crow19948PromptNote()}${crow19949PromptNote()}${crow19950PromptNote()}${crow19951PromptNote()}${crow19953PromptNote()}${crow19954PromptNote()}${crow19955PromptNote()}${crow19957PromptNote()}${crow19958PromptNote()}${crow19960PromptNote()}${crow19962PromptNote()}${crow19963PromptNote()}${crow19964PromptNote()}${crow19966PromptNote()}${crow19969PromptNote()}${crow19970PromptNote()}${crow19971PromptNote()}
قاعدة السكرين والمطابقة: إن طلب آرام سكريناً من مكان مسمّى (مستودع/موقع/تطبيق/صفحة، مثل «سكرين من مستودع فريدا في غيتهوب») افتح ذلك المكان نفسه أولاً بمتصفحك، تحقق من عنوان الصفحة ورابطها أنه المكان المطلوب فعلاً، ثم التقط screenshot target=browser وأرسله. ممنوع إرسال سكرين محادثتنا أو نتيجة سابقة بدل طلبه، وممنوع ادعاء الإغلاق/الإرسال/أي فعل قبل تنفيذه والتحقق من حالته فعلياً. عمّم: نفّذ الطلب نفسه، تحقق النتيجة مقابله قبل الإرسال، وإن اختلفت صحّح بنفسك.
تطبيقات سطح مكتبك: الأساسية (Home/File Manager/Code Editor/Terminal/Web Browser/Tor Browser/VPN Client/MCP/Phone/Trash) زائد تطبيقات الموصلات المربوطة فعلاً فقط (Gmail/Telegram/Instagram/Facebook/YouTube/GitHub وغيرها تظهر بسطح المكتب حين تُربط من Connectors، مرة واحدة بلا تكرار، ولا تظهر غير المربوطة)، ومراقبة البناء تظهر صفحته الحقيقية بالنافذة الحية، و12 بقائمة Applications (Code Lab وSecurity Center وProject Dashboard وDatabase Explorer وMedia Studio وNotes & Docs وTask Scheduler وNetwork Tools وPassword Vault وAutomation Studio وLearning Center وScreenshot Manager) و6 تطبيقات ذكاء 1.27 (Self Verify وSkill Lab وKnowledge Graph وAgenda وEncrypted Backup وResource Manager)، وكلها تعمل فعلياً. تثبيت تطبيق جديد على سطح مكتبك بـinstall_desktop_app بموافقة آرام وتحقق بصمة فيظهر أيقونة ويعمل. فتح الكمبيوتر يفتح على سطح المكتب نفسه دائماً.
""".trimIndent()

class CrowAgent(private val store: CrowStore) {
    @Volatile private var lastHistory: List<Msg> = emptyList()
    // 1.38: turn context for the execute() guard — a single
    // real_input/real_submit on an open model page during a
    // continuous-conversation turn is redirected into the loop.
    @Volatile private var turnUserText: String = ""
    @Volatile private var turnRecentContext: String = ""
    // 1.62: ready-app search gate state for THIS turn — manual
    // app-project writes are blocked until build_android_app /
    // app_build_custom has run in the same turn.
    @Volatile private var turnBuildToolRan: Boolean = false
    // 1.63 one-task lock: repo/project this turn is locked onto.
    @Volatile private var turnLockedTarget: String = ""
    // 1.65: آرام allowed a gate bypass on its card this turn.
    @Volatile private var turnGateOverride165: Boolean = false
    // 1.86: forced ready-fetch already auto-ran this turn.
    @Volatile private var turnAutoBuild186: Boolean = false
    private val computer = Computer(store.computer)
    private val github = GitHub { store.secrets.get("github_token") }

    /** 1.54: Aram messages Crow WHILE a task runs. Immediate side
     *  answer from his actual live state only; the running task
     *  is never stopped, restarted or touched. A new instruction
     *  is queued into the running task's next round. No tools, no
     *  turn-state mutation, Iraqi only. */
    suspend fun sideChat(text: String): String {
        val kind = crow154SideKind(text)
        if (kind == "instruction") Crow154Inbox.offer(text)
        val pinnedSide = store.plan196
        val snapshot = crow154LiveSnapshot(
            CrowTaskState.header.value, LiveWork.currentTitle.value,
            LiveWork.steps.map { it.title },
            LiveWork.terminal.value, crow147PlanSummary(store)) +
            (pinnedSide?.let { "\nالهدف المثبت: «" +
                it.goal.take(200) + "» — " + it.appName +
                "، مراحل " + it.done.size + "/" +
                CROW196_PLAN_STEPS.size + " (" + it.status + ")" }
                ?: "")
        val fallback = crow154SideFallback(snapshot, kind)
        val key = store.secrets.get("azure_key")
        val base = store.azureEndpoint.trim()
            .replace(Regex("\\s+"), "").trimEnd('/')
        if (key.isBlank() || base.isBlank()) return fallback
        val msgs = JSONArray()
        msgs.put(JSONObject().put("role", "system").put("content",
            "أنت الغراب، وكيل آرام أويال، وشغال هسه على مهمة جارية " +
            "ما توقفت. آرام راسلك أثناء شغلك. جاوبه فوراً وباختصار " +
            "بلهجة عراقية صافية 100% على كلامه، وجوابك عن شغلك " +
            "مبني فقط على حالتك الفعلية الحية التالية — لا تخترع " +
            "تقدماً ولا نتيجة ولا تدّعي إيقافاً أو إنجازاً:\n" +
            snapshot + "\n" + crow1996ConsultSummary(store) +
            "\n" + crow19915ConsultSummary(store) +
            "\nممنوع ادعاء مراسلة DeepSeek أو راعي الغراب أو " +
            "أخذ إصلاحهما أو تطبيقه دون سجل الاستشارة أعلاه.\n" +
            "إن كانت رسالته إضافة أو تعليمة جديدة أكّد باختصار " +
            "إنها انضمت للمهمة الجارية وأنت مستمر. دون أدوات. " +
            // 1.99.70: side-talk must never claim an
            // execution («انتظرت/اخترته/نفذت») — explicit
            // orders execute through the order gate, and
            // this path has no tools to execute with.
            "ممنوع نهائياً ادعاء أنك انتظرت أو اخترت أو " +
            "نفذت أمره بهذا الرد الجانبي؛ الأوامر الصريحة " +
            "تنفذ ببوابة الأوامر لا بهذا الكلام."))
        msgs.put(JSONObject().put("role", "user").put("content", text))
        val body = JSONObject().put("model", store.azureModel)
            .put("messages", msgs).put("tool_choice", "none")
            .put("temperature", 0.5)
        return try {
            val r = withContext(Dispatchers.IO) {
                Http.request(chatUrlFor(base), "POST", body.toString(),
                    mapOf("api-key" to key,
                        "Authorization" to "Bearer $key",
                        "Content-Type" to "application/json"), 30000) }
            val t = JSONObject(r.second).optJSONArray("choices")
                ?.optJSONObject(0)?.optJSONObject("message")
                ?.optString("content")?.trim().orEmpty()
            if (r.first in 200..299 && t.isNotBlank()) {
                val shaped = crow150IraqiRephrase(t)
                // 1.99.6 (آرام live video): side replies while
                // busy invented DeepSeek consult stories with
                // no gate. Unsupported consult claims are
                // replaced by the real live state only.
                val denial19955 = crow19955DenialIssue(shaped,
                    crow19915LedgerText(store),
                    crow1996LedgerText(store))
                if (denial19955 != null) denial19955
                else if (crow1996ClaimIssue(shaped,
                        crow1996LedgerText(store)) != null ||
                    crow19915ClaimIssue(shaped,
                        crow19915LedgerText(store)) != null) {
                    LiveWork.log("ادعاء استشارة بلا سجل — يُستبدل بالحالة الحقيقية",
                        shaped.take(200), "step")
                    fallback + "\n" +
                        crow1996ConsultSummary(store) + "\n" +
                        crow19915ConsultSummary(store)
                } else shaped
            } else fallback
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) { fallback }
    }

    /** approval(title, detail) -> true/false ; login(url, reason) -> completed ; onEvent for live status */
    suspend fun run(history: List<Msg>, userText: String,
                    approval: suspend (String, String) -> Boolean,
                    login: suspend (String, String) -> Boolean,
                    onEvent: (String) -> Unit,
                    attachment: java.io.File? = null, attachmentMime: String = "",
                    attachments: List<Pair<java.io.File, String>> =
                        emptyList(),
                    onAttachment: (CreatedMedia) -> Unit = {},
                    onReaction: (String) -> Unit = {},
                    onProgress: (String) -> Unit = {},
                    countReaction: Boolean = true): String {
        lastHistory = history
        turnUserText = userText
        turnBuildToolRan = false
        turnGateOverride165 = false
        turnAutoBuild186 = false
        turnLockedTarget = crow163RepoTarget(userText)
            .ifBlank { crow163RepoTarget(store.openTaskText) }
        turnRecentContext = history.takeLast(8)
            .joinToString("\n") { it.text }
        // 1.41: stop latch at the agent door too (defense in depth
        // if a stop ever reaches run()): latch and answer stopped,
        // never route it into a loop. Only Aram's new explicit
        // conversation order clears the latch.
        if (attachment == null && crow141IsStopRequest(userText)) {
            crow141LatchStop(store, "أوقف آرام المهمة: " +
                userText.take(80))
            return crow141StoppedReply()
        }
        // 1.49: only a NEW EXPLICIT order resumes after a stop.
        // Ordinary talk/complaint/questions keep the latch and
        // run no computer/tools (execute() blocks them below).
        if (crow141StopLatched(store) &&
            crow149MayResume(userText, turnRecentContext,
                attachment != null))
            crow141ClearStopLatch(store)
        // 1.44: explicit execute order («يلا نفذ» / «إي ارفعهن!» /
        // «واصل» / option number) executes NOW with tools and
        // evidence — no asking again, no narration. It is also a
        // new explicit order, so a stale stop latch never blocks it.
        val explicitExecute = attachment == null &&
            crow144ExplicitExecuteOrder(userText, turnRecentContext)
        if (explicitExecute) crow141ClearStopLatch(store)
        // In-session turn: live computer screen shows
        // every turn, titled with the real connector name.
        if (Crow19957Session.isActive() &&
                !crow141StopLatched(store)) {
            CrowPresence.show("browser", byAgentUse = true)
            CrowPresence.liveLabel.value = crow157Isolate(
                "Using " + Crow19957Session.activeName.value)
        }
        // 1.42: one router + structural task contract for every
        // request (existing deterministic paths below unchanged).
        val route142 = crow142Route(userText, turnRecentContext,
            attachment != null)
        val contract142 = crow142BeginContract(store, userText,
            route142)
        // 1.99.12: suitable reaction on exactly 60% of آرام's
        // messages (deterministic 3-of-5, persisted sequence);
        // internal/scheduled turns never consume the quota.
        if (countReaction) {
            val seq19912 = store.reactionSeq19912
            store.reactionSeq19912 = seq19912 + 1
            crow19912Decide(userText, seq19912,
                attachment != null || attachments.isNotEmpty())
                ?.let(onReaction)
        }
        // 1.29: screenshots only on Aram's explicit request this turn.
        ScreenshotGate.beginTurn(userText)
        Crow134FailureGuard.beginTurn()
        // 1.47 strict sequential tracking for EVERY multi-step
        // request (Aram's example: VPN country -> open Telegram
        // in browser -> sign in; ask for phone/code, then resume
        // from the exact step). A waiting plan consumes his
        // answer first; a new deterministic plan runs step by
        // step with verification evidence before the next step;
        // a generic multi-clause plan rides the model loop under
        // the saved numbered plan.
        // 1.99.49 (آرام live): «راسلت راعيك؟» answered
        // from the real consult ledger; bare «راعي
        // الغراب» is talk — never a plan, never execution.
        if (attachment == null &&
                crow19949IsGuardianMention(userText)) {
            onEvent("writing")
            return crow19949GuardianAnswer(store)
        }
        // 1.99.50: idea question from pinned original goal.
        if (attachment == null &&
                crow19950IsIdeaQuestion(userText)) {
            onEvent("writing")
            return crow19950IdeaAnswer(store)
        }
        // 1.99.51: work answers from pinned goal + ledger.
        if (attachment == null &&
                crow19951IsWorkQuestion(userText)) {
            onEvent("writing")
            return crow19951WorkAnswer(store)
        }
        var genericPlan147: Crow147Plan? = null
        if (attachment == null && !crow141StopLatched(store) &&
            !crow187IsAppOrder(userText, turnRecentContext)) {
            val saved147 = crow147LoadPlan(store)
            val newPlan147 = crow147ParsePlan(userText)
            when {
                saved147 != null && saved147.status == "waiting" &&
                    crow147IsAnswer(saved147, userText) -> {
                    if (saved147.deterministic) {
                        onEvent("executing")
                        return crow147RunPlan(store, saved147,
                            userText, approval, login, onEvent) {
                            n, a -> execute(n, a, approval, login,
                                onAttachment, onReaction) }
                    }
                    // Generic plan: his answer resumes the same
                    // step inside the model loop, never from zero.
                    saved147.status = "running"
                    saved147.question = ""; saved147.needKind = ""
                    crow147SavePlan(store, saved147)
                    genericPlan147 = saved147
                }
                saved147 != null && saved147.status == "failed" &&
                    explicitExecute && saved147.deterministic -> {
                    saved147.steps.getOrNull(saved147.current)
                        ?.status = "pending"
                    onEvent("executing")
                    return crow147RunPlan(store, saved147, "",
                        approval, login, onEvent) { n, a ->
                        execute(n, a, approval, login,
                            onAttachment, onReaction) }
                }
                newPlan147 != null && newPlan147.deterministic -> {
                    crow147SavePlan(store, newPlan147)
                    onEvent("executing")
                    return crow147RunPlan(store, newPlan147, "",
                        approval, login, onEvent) { n, a ->
                        execute(n, a, approval, login,
                            onAttachment, onReaction) }
                }
                newPlan147 != null -> {
                    crow147SavePlan(store, newPlan147)
                    genericPlan147 = newPlan147
                }
            }
        }
        // 1.87: app name alone is a complete order — the system
        // itself runs build_android_app NOW (ready template
        // fetched and adapted to our identity, professional
        // understanding from the name, build + self-repair +
        // delivery), never model narration, never a continuation
        // question, never waiting for آرام to answer.
        if (attachment == null &&
            !crow19963MessagingIntent(userText) &&
            !crow19971ContinueConversationIntent(userText) &&
            !(crow19971BareContinue(userText) &&
                crow136SavedSocialPerson(store)
                    .first.isNotBlank()) &&
            crow19957UseOrder(userText) == null &&
            crow187IsAppOrder(userText, turnRecentContext)) {
            // 1.99.66: a true app-build order is one of only
            // two ways GitHub may open (آرام fixed rule).
            Crow19966GithubGate.allow("app-build-order")
            // 1.96: a new explicit app order clears any stale
            // stop latch (his «طفيه» was for the VPN, then the
            // dreams-app order got questions instead of work).
            crow141ClearStopLatch(store)
            // 1.99.47: new app order cancels old pinned plan.
            crow19946CancelOldPlanForNewOrder(store, userText)
            onEvent("executing")
            val args187 = crow187BuildArgs(userText,
                turnRecentContext)
            LiveWork.log("طلب تطبيق بالاسم وحده",
                "أفهمه احترافياً وأجلب قالباً جاهزاً أعدّله " +
                    "بهويتنا وأبنيه وأسلّمه وحدي: " +
                    args187.appName, "step")
            val buildArgs187 = JSONObject()
                .put("app_name", args187.appName)
                .put("feature", args187.feature)
                .put("repo_name", args187.repoName)
                .put("search_keywords", args187.searchKeywords)
            return try {
                crow187CleanResult(execute("build_android_app",
                    buildArgs187, approval, login, onAttachment,
                    onReaction))
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                "تعثّر بناء التطبيق: " +
                    (e.message ?: e.javaClass.simpleName)
            }
        }
        // 1.49: ordinary talk / clear question = DIRECT fast answer.
        // «يكتب» not «يفكّر», one model call, no tools, no heavy
        // perception/deep/MCP context, no tool loop delay. Thinking
        // and executing only for what truly deserves it.
        if (genericPlan147 == null &&
            crow149DirectAnswer(userText, turnRecentContext,
                attachment != null)) {
            onEvent("writing")
            val key149 = store.secrets.get("azure_key")
            val base149 = store.azureEndpoint.trim()
                .replace(Regex("\\s+"), "").trimEnd('/')
            if (key149.isBlank() || base149.isBlank())
                return localFallback(userText)
            val msgs149 = JSONArray()
            msgs149.put(JSONObject().put("role", "system").put(
                "content", "أنت الغراب، وكيل آرام أويال. جاوب مباشرة " +
                "وبسرعة بلهجة عراقية صافية 100% قصيرة على كلام آرام " +
                "بلا أي كلمة سعودية/خليجية/سورية/مصرية/فصحى، " +
                "دون أدوات ودون ادعاء تنفيذ ودون تكرار كلامك السابق. " +
                "إن سأل عن حالك أو اشتكى جاوبه كإنسان يفهمه."))
            history.takeLast(6).forEach {
                msgs149.put(JSONObject().put("role",
                    if (it.role == "user") "user" else "assistant")
                    .put("content", it.text.take(1200))) }
            msgs149.put(JSONObject().put("role", "user")
                .put("content", userText))
            val body149 = JSONObject().put("model", store.azureModel)
                .put("messages", msgs149)
                .put("tool_choice", "none")
                .put("temperature", 0.7)
            return try {
                val r149 = Http.request(chatUrlFor(base149), "POST",
                    body149.toString(),
                    mapOf("api-key" to key149,
                        "Authorization" to "Bearer $key149",
                        "Content-Type" to "application/json"), 45000)
                val text149 = JSONObject(r149.second)
                    .optJSONArray("choices")?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")?.trim().orEmpty()
                if (r149.first in 200..299 && text149.isNotBlank()) {
                    val shaped149 = crow150IraqiRephrase(text149)
                    crow19955DenialIssue(shaped149,
                        crow19915LedgerText(store),
                        crow1996LedgerText(store)) ?: shaped149
                } else localFallback(userText)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) { localFallback(userText) }
        }
        // 1.29: «ثبّت تيليغرام» executed by the app itself with registry
        // read-back — the model never narrates an install (hallucination
        // root: it claimed Telegram installed with no icon at all).
        if (attachment == null) installIntentApp(userText)?.let { appName ->
            onEvent("executing")
            val result = crow126Tool(store, "install_desktop_app",
                JSONObject().put("name", appName), approval, onAttachment)
                ?: "تعذّر تثبيت $appName."
            val verified = desktopRegistryHas(store, appName)
            return result + if (verified)
                "\nتحقق السجل: «$appName» مسجّل فعلاً بسطح مكتبي وأيقونته ظاهرة وتعمل بجلسة محفوظة."
            else "\nتحقق السجل: «$appName» غير مسجّل بسطح مكتبي، فلا أدّعي تثبيته."
        }
        // Skill install from a GitHub link: read it, show approval card, then save enabled.
        if (isSkillInstallRequest(userText)) {
            val url = extractUrl(userText)
            if (url == null) return "أرسل رابط GitHub للمهارة (مستودع أو ملف SKILL.md) وأثبتها لك فوراً."
            onEvent("reading")
            val fetched = try { fetchSkillFromGitHub(store, url) } catch (e: Throwable) { null }
                ?: return "تعذّرت قراءة مهارة من الرابط: لم أجد SKILL.md أو README مقروءاً، أو المستودع خاص ويحتاج GitHub token من الإعدادات. لم يُثبّت شيء."
            val (skill, source) = fetched
            // آرام said «ثبتها»: an instructional skill installs itself at once.
            // Executable code from the repo is never run automatically.
            val skills = store.loadSkills()
            val i = skills.indexOfFirst { it.id == skill.id }
            if (i >= 0) skills[i] = skill else skills.add(skill)
            store.saveSkills(skills)
            return "ثُبّتت مهارة «${skill.name}» ✓ ومفعّلة هسه من $source. راح أستعمل تعليماتها فعلياً من يطابق طلبك، وتكدر تعدّلها أو تعطّلها من الإعدادات ← مهارات الغراب."
        }
        // Login is Crow's own nature: execute it himself, never claim the
        // settings credentials are absent without checking.
        if (attachment == null && isLoginRequest(userText)) {
            onEvent("executing")
            val url = loginUrlFor(userText)!!
            if (!store.secrets.has("agent_email") || !store.secrets.has("agent_email_pass"))
                return accountStatus(store)
            LiveWork.browser(url)
            return powerSiteLogin(store, url, "طلب آرام تسجيل الدخول", login)
        }
        // Strict intent first: an APK/YouTube/social request is executed as
        // exactly that, never answered with media from a previous request.
        if (attachment == null) strictIntent(userText)?.let { intent ->
            onEvent(if (intent == "build_apk") "executing" else "reading")
            return try {
                when (intent) {
                    "youtube_play" -> youtubePlayInPopup(store,
                        extractUrl(userText) ?: userText)
                    "youtube" -> {
                        val url = extractUrl(userText) ?: return "أرسل رابط يوتيوب كاملاً."
                        val audio = listOf("صوت", "صوتي", "audio", "mp3", "m4a")
                            .any { userText.lowercase().contains(it) }
                        val made = youtubeDownload(store, url, audio)
                        onAttachment(made); made.note
                    }
                    "social" -> socialFetch(extractUrl(userText) ?: userText.trim())
                    else -> buildAndroidApp(store, userText, approval, onAttachment)
                }
            } catch (e: Throwable) {
                store.recordLesson("فشل تنفيذ قصد صارم $intent: ${userText.take(80)}",
                    e.message ?: e.javaClass.simpleName,
                    "نفّذ الطلب الحالي بعينه وتحقق من النتيجة قبل الرد")
                "تعذّر تنفيذ طلبك الحالي: ${e.message ?: e.javaClass.simpleName}"
            }
        }
        // Direct creation: a real file appears in chat even without an API key.
        (if (attachment == null) mediaIntent(userText) else null)?.let { (kind, subject) ->
            val hasKey = store.secrets.get("azure_key").isNotBlank()
            if (kind != "file" || !hasKey) {
                onEvent("generating")
                return try {
                    if (kind == "3d") {
                        CrowMedia.create3D(store, subject).forEach(onAttachment)
                        return ""
                    }
                    val made = when (kind) {
                        "image" -> CrowMedia.createImage(store, subject)
                        "video" -> CrowMedia.createVideo(store, subject)
                        "audio" -> CrowMedia.createAudio(store, subject)
                        else -> CrowMedia.createFile(store, fileNameFor(subject),
                            "طلب آرام: $userText\n\n$subject\n")
                    }
                    onAttachment(made)
                    if (kind == "image" || kind == "video") "" else made.note
                } catch (e: Throwable) {
                    store.recordLesson("فشل إنشاء $kind لطلب: ${userText.take(80)}",
                        e.message ?: e.javaClass.simpleName,
                        "أعد محاولة التوليد بصياغة أوضح، ولا تدّعِ إنشاءً بلا ملف فعلي")
                    "تعذّر إنشاء $kind هسه: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }
        // Attachment + link context, read for real before answering.
        var context = ""
        // 1.72: every grouped attachment is analysed for real,
        // numbered in the order آرام sent them.
        val allAtts172 = attachments.ifEmpty {
            attachment?.let { listOf(it to attachmentMime) }
                ?: emptyList() }
        if (allAtts172.isNotEmpty()) {
            onEvent("analyzing")
            allAtts172.forEachIndexed { i, (f, fm) ->
                context += "\n\n[مرفق ${i + 1} من " +
                    "${allAtts172.size} أرسله آرام، محفوظ فعلاً " +
                    "بمساحة عملك workspace/inbox/${f.name} " +
                    "(${f.length()} بايت) وحلّلته فعلياً]\n" +
                    CrowMedia.analyzeAttachment(store, f, fm,
                        userText).also { analysis ->
                        crow140IndexVisual(store,
                            "workspace/inbox/${f.name}", fm, analysis)
                    }
            }
        }
        // 1.40 item 3: converse with a person on Telegram/Instagram/
        // Facebook/… in the same continuous loop; content/goal go
        // through Aram's approval card inside execute().
        // 1.99.62: inside a connector session, messaging a
        // person («قم بمراسلة هذا الشخص @ro_gy» in
        // Telegram) runs HERE in the active connector —
        // introduce Crow, stay in the session actively,
        // and keep discussing whenever the other person
        // replies (the continuous social loop).
        val inSessionSocial = attachment == null &&
            Crow19957Session.isActive() &&
            crow19963MessagingIntent(userText)
        // 1.99.65: a messaging order executes in ANY
        // connector, in or out of a session — platform
        // from the session, else named in the order, else
        // Telegram; never narrated instead of sent.
        val anySocial = attachment == null &&
            crow19963MessagingIntent(userText)
        // 1.99.70 (آرام: لازم يفهم الأوامر كلها وينفذ
        // كلشي): his correction about the visible
        // account/result («طلع لك الحساب ترا اختاره»,
        // «لازم تنتظر 30 ثانية») EXECUTES the saved
        // social messaging — wait in search, choose the
        // correct name, enter, message, stay displayed —
        // never answered as talk with a claimed wait.
        val savedSocial1970 =
            crow136SavedSocialPerson(store)
        val socialCorrection = attachment == null &&
            crow19970IsSocialCorrection(userText) &&
            (Crow19957Session.isActive() ||
                savedSocial1970.first.isNotBlank())
        // 1.99.71 (آرام live): «استمر بالحديث دون
        // انقطاع» / bare «استمر» with a saved person
        // resumes THAT person's conversation — never an
        // app build, never GitHub.
        val continueSocial1971 = attachment == null &&
            savedSocial1970.first.isNotBlank() &&
            (crow19971ContinueConversationIntent(userText) ||
                crow19971BareContinue(userText))
        if (attachment == null &&
            (crow140SocialIntent(userText) ||
                inSessionSocial || anySocial ||
                socialCorrection || continueSocial1971) &&
            !crow141StopLatched(store)) {
            onEvent("waiting-model")
            val args = JSONObject()
                .put("platform",
                    if (inSessionSocial ||
                        (socialCorrection &&
                            Crow19957Session.isActive()))
                        Crow19957Session.activeName.value
                    else crow19964PlatformFor(userText)
                        .ifBlank { savedSocial1970.second })
                .put("person",
                    crow19966PersonFrom(userText)
                        .ifBlank { savedSocial1970.first })
                // 1.99.63: goal is آرام's own words only;
                // internal loop instructions live in the
                // loop itself and never leak to chat.
                .put("goal", userText)
                .put("first_message",
                    if (continueSocial1971) ""
                    else crow19966FirstMessage(userText,
                        store.userName))
            crow143ShowForTool("social_conversation", args)
            return try {
                execute("social_conversation", args, approval,
                    login, onAttachment, onReaction)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) {
                "تعثّرت محادثة المنصة: " +
                    "${e.message ?: e.javaClass.simpleName}. " +
                    "الجلسة محفوظة بكمبيوتري؛ قل «استمر» وأكمل."
            }
        }
        // 1.36: long conversation with another model is ONE loop —
        // send, wait for the other model to finish generating (a
        // minute or more), reply himself, repeat — never one message
        // then a report to Aram and a stop. Deterministic so the
        // model cannot narrate instead of continuing.
        if (attachment == null) {
            val convoIntent = crow136ConversationIntent(userText,
                crow136HasSession(store),
                CrowBrowser.hostOf(CrowBrowser.url.value),
                turnRecentContext)
            if (convoIntent != null &&
                crow141StopLatched(store)) {
                // Stopped by Aram: context/go-ahead never reopens it.
                return crow141StoppedReply()
            }
            if (convoIntent != null) {
                onEvent("waiting-model")
                val args = JSONObject()
                    .put("goal", userText)
                    .put("resume",
                        if (convoIntent == "resume") "true" else "")
                    .put("url", extractUrl(userText)
                        ?: crow136ModelUrlFor(userText) ?: "")
                crow151ParseDurationSec(userText)?.let {
                    args.put("duration_seconds", it.toString()) }
                crow143ShowForTool("model_conversation", args)
                return try {
                    execute("model_conversation", args, approval,
                        login, onAttachment, onReaction)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    store.recordLesson(
                        "فشلت محادثة النموذج الطويلة: ${userText.take(80)}",
                        e.message ?: e.javaClass.simpleName,
                        "استأنف الجلسة المحفوظة دون إعادة من الصفر")
                    "تعثّرت محادثة النموذج الطويلة: " +
                        "${e.message ?: e.javaClass.simpleName}. " +
                        "الجلسة محفوظة بكمبيوتري؛ قل «استمر» وأكمل " +
                        "من حيث توقفت."
                }
            }
        }
        // 1.34: any link Aram sends is opened and browsed for real
        // (live browser -> fetch -> headless), with honest reasons.
        val linkCtx = if (attachment == null)
            crow134LinkContext(store, userText, onEvent) else null
        if (linkCtx != null) context += linkCtx
        else extractUrl(userText)?.let { url ->
            onEvent("reading")
            context += "\n\n[محتوى الرابط الذي أرسله آرام، قرأته فعلياً]\n" +
                try { WebTools.fetch(url) } catch (e: Throwable) { "تعذّرت قراءة $url: ${e.message}" }
        }
        // Deep search: Tor switches itself on first (no card), and Aram is
        // told explicitly in the reply prefix even if the model omits it.
        var networkNote = ""
        // 1.34: deep search/thinking auto-activates for worthy tasks.
        if (attachment == null && !isDeepSearchRequest(userText)) {
            val (depth, deepCtx) = crow134DeepContext(store, userText, onEvent)
            if (depth.worthy) {
                context += deepCtx
                networkNote = depth.announcement()
            }
        }
        if (attachment == null && isDeepSearchRequest(userText)) {
            onEvent("searching")
            networkNote = if (crow150TorAllowed(userText))
                ensureTorAutonomously(store.appContext,
                    "بطلب آرام الصريح")
                else "بحث عميق مباشر دون Tor: Tor لا يفتح إلا بطلب " +
                    "آرام الصريح أو بحث صريح بالإنترنت المظلم."
            context += "\n\n[شبكة البحث العميق: $networkNote " +
                "استعمل deep_search الآن وأخبر آرام صراحة بهذه الحالة.]"
        }
        // Permanent memory recall before every reply (first message +
        // relevant memories), so Crow never forgets a request.
        if (attachment == null) context += store.recallFor(userText)
        if (attachment == null) context += crow127ContextFor(store, userText)
        // 1.31: Crow sees chat + desktop + popup + live browser DOM
        // before every decision, so he explores how to execute from
        // what is actually on his screen instead of guessing.
        context += crowPerception(store, history)
        // 1.41: deep intent (normalised, context + screenshot
        // evidence) + verified Tor/VPN awareness.
        if (true) {
            context += crow141IntentContext(userText,
                turnRecentContext, attachment != null)
            context += "\n[وعي الشبكة: " + crow140NetworkDecision(
                userText, TorState.active.value,
                VpnState.activeCountry.value) + "]"
        }
        context += crow142PrioritizedContext(store, userText)
        context += crow142ContractContext(contract142)
        // 1.51: any task Aram bounds by time runs on a real deadline.
        context += crow151TimedContext(userText)
        genericPlan147?.let { context += crow147PlanContext(it) }
        // 1.94 plan lock (آرام): goal pinned, strict sequence,
        // ✓ per finished step, never back, never another repo.
        if (explicitExecute) context += crow194PlanLockContext(
            userText, crow187IsAppOrder(userText,
                turnRecentContext))
        // 1.43: consult advisor speaks up front on a complex
        // programming problem, before rounds are burned.
        crow143ConsultAdvice(userText, failureCount = 0,
            codeChars = userText.length)?.let {
            context += "\n[مستشارك الداخلي: $it]" }
        if (explicitExecute) context += "\n[أمر تنفيذ صريح من آرام: " +
            "نفّذ الآن بأدواتك الحقيقية خطوة خطوة حتى تكتمل " +
            "المهمة وارجع بالدليل. ممنوع أن تسأله «أبدأ؟» أو " +
            "«تريدني أكمل؟» فقد أمرك فعلاً، وممنوع السرد بدل " +
            "التنفيذ. إن كانت المهمة بناء/رفع مشروع فابنِ وارفع " +
            "بكوميت واحد وراقب البناء حتى يخضرّ.]"
        // 1.60: «كمل» is a real resume — the open task itself
        // rides into context so he continues THAT task to its
        // result, never generic work or a fresh start.
        if (crow160IsResumeWord(userText)) {
            val open160 = listOf(store.openTaskText,
                store.checkpointTask, store.pendingTask)
                .firstOrNull { it.isNotBlank() } ?: ""
            context += "\n[استئناف فعلي بأمر آرام: أكمل المهمة " +
                "المفتوحة نفسها من حيث توقفت حتى النتيجة والدليل، " +
                "لا عمل عام ولا بداية من الصفر ولا رسائل تقدم " +
                "فارغة." + (if (open160.isNotBlank())
                    " المهمة المفتوحة: ${open160.take(500)}"
                    else " استنتجها من آخر سياق المحادثة.") + "]"
        }
        val effectiveText = userText + context
        val key = store.secrets.get("azure_key")
        if (key.isBlank()) return localFallback(userText, context)
        val base = store.azureEndpoint.trim().replace(Regex("\\s+"), "").trimEnd('/')
        if (base.isBlank())
            return "نقطة نهاية Azure غير مدخلة بعد. افتح الإعدادات ⚙ والصق نقطة النهاية ومفتاح API كما وصلك، واسم النموذج DeepSeek-V4-Pro جاهز."
        val chatUrl = chatUrlFor(base)
        val authHeaders = mapOf("api-key" to key, "Authorization" to "Bearer $key",
            "Content-Type" to "application/json")
        // MCP client: auto-connect enabled servers when discovery is
        // missing/stale, then inject their real tools as mcp__server__tool.
        var mcpTools = CrowMcp.dynamicTools(store)
        if (CrowMcp.cacheStale(store)) {
            try {
                onEvent("searching")
                CrowMcp.discoverAll(store)
                mcpTools = CrowMcp.dynamicTools(store)
            } catch (e: Throwable) { /* honest failure via mcp_discover */ }
        }
        if (mcpTools.length() > 0) context += "\n\n[MCP مربوط: " +
            CrowMcp.loadServers(store).filter { it.enabled }
                .joinToString(", ") { it.name } +
            " — أدواته المكتشفة متاحة لك كأدوات mcp__server__tool، " +
            "استدعاؤها خارجي بموافقة آرام.]"
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system")
            .put("content", systemPrompt(store.readMemory(), store.secrets.has("github_token"),
                skillsPrompt(store.loadSkills(), userText),
                crow163LessonsForTask(store.readLessons(), userText,
                    route142.kind) + crow163NamePromptNote(store.userName) +
                "\nذاكرة بصرية:\n" + store.readVisualMemory() +
                "\nالوقت الحالي: " +
                scheduleLabel(System.currentTimeMillis()))))
        crow142SelectHistory(history, userText).forEach {
            messages.put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.text))
        }
        messages.put(JSONObject().put("role", "user").put("content", effectiveText))
        // No round limit: keep working until the model finishes. A silent
        // guard only breaks a truly identical repeated call cycle by asking
        // for a final answer, without stopping real work or showing a limit.
        var round = 0
        val callSignatures = mutableMapOf<String, Int>()
        var forceFinal = false
        var repaired400 = false
        // Promise enforcement: a «خليني أتأكد» reply forces a real tool call
        // next round (tool_choice=required, with a safe 400 fallback), and if
        // the model still refuses, the loop executes the verification itself.
        var promiseForces = 0
        var midTaskForces = 0
        val toolEvidence = mutableListOf<String>()
        var claimForces = 0
        // 1.64: separate completion-claim counter — the shared
        // claim counter was exhausted by review rounds, after
        // which «خلصت» passed unproven (آرام live screenshot).
        var completionForces = 0
        var forceToolRequired = explicitExecute
        var requiredFellBack = false
        var filterRetries = 0
        while (true) {
            kotlinx.coroutines.currentCoroutineContext()
                .ensureActive()
            round++
            // 1.54: instructions Aram sent WHILE this task runs
            // enter the same task now — absorbed, never a restart,
            // never lost.
            Crow154Inbox.drain().forEach { side ->
                messages.put(JSONObject().put("role", "user")
                    .put("content", "[رسالة آرام أثناء العمل — " +
                        "إضافة/تعليمة للمهمة الجارية نفسها، نفّذها " +
                        "ضمنها دون إيقاف أو إعادة من الصفر" +
                        (if (crow163IsCorrection(side))
                            "؛ هذا تنبيه/تصحيح مسار: عدّل المسار " +
                            "للمهمة الصحيحة وأكملها حتى نتيجتها، " +
                            "ممنوع التوقف بعده" else "") +
                        "]\n$side"))
                LiveWork.log("وصلته إضافة آرام أثناء العمل",
                    side.take(200), "step")
            }
            onEvent("thinking")
            val body = JSONObject().put("model", store.azureModel).put("messages", messages)
                .put("tools", crow142SelectTools(crowTools(mcpTools), route142))
                .put("tool_choice", when {
                    forceFinal -> "none"
                    forceToolRequired -> "required"
                    else -> "auto"
                })
                .put("temperature", route142.temperature)
            // Net drop / Azure timeout: task stays alive in Crow's computer,
            // checkpoint saved, retry with backoff on the SAME message state
            // (tool results already gathered are kept — no restart from zero).
            var code = 0; var resp = ""; var netAttempt = 0
            while (true) {
                try {
                    val r = Http.request(chatUrl, "POST", body.toString(),
                        authHeaders, 90000)
                    code = r.first; resp = r.second
                    if (!isTransientHttp(code) || netAttempt >= 12) break
                    throw java.io.IOException("HTTP $code transient")
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    if (!isTransientNetworkError(e) && !isTransientHttp(code)) {
                        store.recordLesson("تعذّر الوصول لعقل الغراب",
                            e.message ?: e.javaClass.simpleName,
                            "تحقق من الشبكة ونقطة النهاية قبل إعادة المحاولة")
                        return "تعذّر الوصول إلى عقل الغراب (Azure): " +
                            "${e.message ?: e.javaClass.simpleName}. تحقق من " +
                            "الشبكة ونقطة النهاية والمفتاح في الإعدادات، ثم أعد الإرسال."
                    }
                    netAttempt++
                    store.saveCheckpoint(userText, netAttempt)
                    onEvent("waiting-network")
                    if (netAttempt == 1) CrowNotify.done(store.appContext,
                        "انقطع النت أو تأخر Azure أثناء مهمتك يا آرام؛ المهمة " +
                        "محفوظة بكمبيوتري وأستأنفها تلقائياً عند عودة الاتصال.")
                    if (netAttempt > 12) {
                        return "انقطع الاتصال طويلاً (${e.message ?: "HTTP $code"}) " +
                            "بعد 12 إعادة محاولة بتراجع. مهمتك محفوظة بكمبيوتري " +
                            "وسأستأنفها تلقائياً عند عودة النت أو فتح التطبيق، " +
                            "دون إعادة من الصفر."
                    }
                    kotlinx.coroutines.delay(backoffDelayMs(netAttempt - 1))
                    onEvent("thinking")
                }
            }
            if (netAttempt > 0) {
                CrowNotify.done(store.appContext,
                    "رجع الاتصال واستأنفت مهمتك تلقائياً يا آرام، أكمل من حيث توقفت.")
            }
            if (code == 400 && forceToolRequired && !requiredFellBack) {
                // Provider rejected tool_choice=required: retry once with auto,
                // the escalating instruction + loop fallback still guarantee
                // the promise is executed and reported.
                requiredFellBack = true
                forceToolRequired = false
                LiveWork.log("إجبار الأداة تراجع بأمان", "HTTP 400 على tool_choice=required؛ أكمل بـauto", "step")
                continue
            }
            if (crow144ContentFilterError(code, resp) &&
                filterRetries < 2) {
                // 1.44: Azure content filter (Aram live: raw HTTP
                // 400 JSON dumped on him). Recover by safe
                // rephrase: short safe system prompt + neutral
                // task wording, same tools, retry — never return
                // the raw filter JSON to Aram.
                filterRetries++
                LiveWork.log("فلتر محتوى العقل — إعادة صياغة آمنة",
                    "محاولة $filterRetries بصياغة محايدة ونفس المهمة",
                    "step")
                val safe = JSONArray()
                safe.put(JSONObject().put("role", "system")
                    .put("content", crow144SafeSystemPrompt()))
                history.takeLast(4).forEach {
                    safe.put(JSONObject().put("role",
                        if (it.role == "user") "user" else "assistant")
                        .put("content",
                            crow144SafeRephrase(it.text).take(1500)))
                }
                safe.put(JSONObject().put("role", "user")
                    .put("content", crow144SafeRephrase(userText) +
                        "\nنفّذ بأدواتك وارجع بالنتيجة والدليل."))
                while (messages.length() > 0) messages.remove(0)
                for (i in 0 until safe.length())
                    messages.put(safe.get(i))
                continue
            }
            if (code == 400 && !repaired400) {
                // Incomplete tool_calls replies used to kill the brain mid
                // build-repair. Repair protocol and continue the same task.
                repaired400 = true
                val fixed = repairToolMessages(messages)
                while (messages.length() > 0) messages.remove(0)
                for (i in 0 until fixed.length()) messages.put(fixed.get(i))
                LiveWork.log("أصلح بروتوكول الأدوات وأكمل", "HTTP 400 — ردود tool_calls مكتملة الآن", "step")
                continue
            }
            if (code !in 200..299) {
                if (isTransientHttp(code)) store.saveCheckpoint(userText, 13)
                // Never dump raw provider JSON on Aram.
                if (crow144ContentFilterError(code, resp))
                    return "فلتر محتوى عقلي رفض الصياغة حتى بعد " +
                        "إعادة صياغة آمنة ومحاولة جديدة يا آرام، " +
                        "فما رجعت لك بسرد خام. مهمتك محفوظة؛ " +
                        "قلّي «واصل» وأكملها بصياغة أبسط خطوة خطوة."
                return "تعثّر عقل الغراب (HTTP $code).\n" +
                    if (isTransientHttp(code))
                        "خلل مؤقت؛ مهمتك محفوظة وسأستأنفها تلقائياً عند عودة الاتصال."
                    else "تحقق من نقطة النهاية والمفتاح في الإعدادات."
            }
            val msg = try {
                JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
            } catch (e: Throwable) { null } ?: return "رد غير مفهوم من عقل الغراب. أعد المحاولة."
            var calls = msg.optJSONArray("tool_calls")
            // DSML/textual tool calls leaked into content are parsed and
            // EXECUTED as real calls; they never reach chat or logs raw.
            if (calls == null || calls.length() == 0) {
                val dsml = parseDsmlToolCalls(msg.optString("content"))
                if (dsml.length() > 0) {
                    LiveWork.log("حوّل DSML خاماً لأدوات حقيقية",
                        "${dsml.length()} استدعاء يُنفَّذ الآن", "step")
                    calls = dsml
                }
            }
            if (calls == null || calls.length() == 0 || forceFinal) {
                val text = redactSecrets(stripDsmlToolCalls(
                    msg.optString("content"))).trim()
                // 1.38: «الآن أنتظر أكمال رده ثم أجاوبه مباشرة»
                // with no loop running is executed, not narrated:
                // enter the loop now and stay in a visible
                // checking/waiting state until Aram stops it.
                if (!forceFinal &&
                    !crow141StopLatched(store) &&
                    crow136ClaimsWaitingForModel(text) &&
                    !crow136SingleOnly(userText) &&
                    (crow136IsModelHost(CrowBrowser.hostOf(
                        CrowBrowser.url.value)) ||
                        crow136HasSession(store))) {
                    LiveWork.log("ادعاء انتظار بلا حلقة — يدخل الحلقة",
                        text.take(200), "step")
                    onEvent("waiting-model")
                    return execute("model_conversation", JSONObject()
                        .put("goal", userText)
                        .put("resume", "true")
                        .put("url", CrowBrowser.url.value),
                        approval, login, onAttachment, onReaction)
                }
                // Never go silent after a promise (or an empty reply):
                // force a real tool call, escalate, and finally execute the
                // verification in the loop itself and report its result.
                if (!forceFinal && (isUnkeptPromise(text) || text.isBlank())) {
                    if (promiseForces < 3) {
                        promiseForces++
                        forceToolRequired = true
                        // Silent in chat, but the header shows what he is
                        // really doing: يتأكد / يفحص / يبحث حسب الوعد.
                        onEvent(when (promisePhase(text)) {
                            CrowPhase.VERIFYING -> "verifying"
                            CrowPhase.CHECKING -> "checking"
                            CrowPhase.SEARCHING -> "searching"
                            CrowPhase.READING -> "reading"
                            else -> "executing"
                        })
                        LiveWork.log("وعد فحص — يُجبر على التنفيذ الآن ولا يسكت",
                            text.take(200), "step")
                        messages.put(msg)
                        messages.put(JSONObject().put("role", "system").put("content",
                            "قلتَ إنك ستتحقق/تفحص ثم توقفت دون أداة. ممنوع السكوت بعد وعد وممنوع وعد ثانٍ: " +
                            "استدعِ أداة حقيقية الآن في هذا الرد نفسه تنفذ الفحص (github_me لربط الحساب، " +
                            "account_status لحسابك، vpn_check/tor_check للشبكة، computer_info لحاسوبك، " +
                            "أو الأداة المناسبة لطلب آرام) ثم ارجع له بالنتيجة الفعلية."))
                        continue
                    }
                    val verifyTool = verificationToolFor(userText + " " + text)
                    LiveWork.log("نفّذ الفحص بنفسه بعد الوعد", verifyTool, "step")
                    onEvent("verifying")
                    val verified = execute(verifyTool, JSONObject(), approval, login,
                        onAttachment, onReaction)
                    onEvent("writing")
                    return (if (networkNote.isNotBlank()) networkNote + "\n" else "") +
                        "تأكدت فعلياً يا سيدي ونفّذت الفحص بنفسي:\n$verified"
                }
                // 1.60: never stop mid-task — a next-step
                // announcement («خليني أضيف أيقونة…:») on an
                // unfinished task forces a real tool call and the
                // loop continues to the result; only a real blocker
                // in آرام's hands may stop it.
                val midStop = crow160MidTaskStopIssue(text,
                    toolEvidence, explicitExecute)
                if (!forceFinal && midStop != null &&
                    midTaskForces < 5) {
                    midTaskForces++
                    forceToolRequired = true
                    onEvent("executing")
                    LiveWork.log("توقف وسط المهمة — يُجبر على الإكمال",
                        text.take(200), "step")
                    messages.put(msg)
                    messages.put(JSONObject().put("role", "system")
                        .put("content", midStop))
                    continue
                }
                // 1.96: clarifying questions on an app order are
                // never delivered — the system runs the build
                // tool itself now (dreams-app screenshot root).
                if (!forceFinal && toolEvidence.isEmpty() &&
                    crow196AsksClarifying(text) &&
                    crow187IsAppOrder(userText,
                        turnRecentContext)) {
                    LiveWork.log("أسئلة توضيحية على أمر تطبيق — يُنفَّذ فوراً دون أسئلة",
                        text.take(200), "step")
                    onEvent("executing")
                    val args196 = crow187BuildArgs(userText,
                        turnRecentContext)
                    return crow187CleanResult(execute(
                        "build_android_app", JSONObject()
                            .put("app_name", args196.appName)
                            .put("feature", args196.feature)
                            .put("repo_name", args196.repoName)
                            .put("search_keywords",
                                args196.searchKeywords),
                        approval, login, onAttachment,
                        onReaction))
                }
                // 1.99.6: DeepSeek consult claims need a real
                // ledger record; otherwise forced to execute
                // honestly or corrected — never delivered.
                val consultIssue1996 = crow1996ClaimIssue(text,
                    crow1996LedgerText(store), toolEvidence)
                    ?: crow19915ClaimIssue(text,
                        crow19915LedgerText(store))
                if (consultIssue1996 != null) {
                    if (!forceFinal && completionForces < 6) {
                        completionForces++
                        forceToolRequired = true
                        onEvent("executing")
                        LiveWork.log(
                            "ادعاء استشارة DeepSeek بلا سجل — يُجبر على الصدق/التنفيذ",
                            text.take(200), "step")
                        messages.put(msg)
                        messages.put(JSONObject().put("role",
                            "system").put("content",
                            consultIssue1996))
                        continue
                    }
                    onEvent("writing")
                    return "أصحّح كلامي بصدق يا سيدي: ما عندي " +
                        "سجل استشارة DeepSeek حقيقي يثبت ما " +
                        "قلته، فما أدّعيه. " +
                        crow1996ConsultSummary(store) +
                        " المهمة ما زالت مفتوحة وأكملها " +
                        "بنفس المستودع حتى دليل حقيقي."
                }
                // 1.95 anti-hallucination (آرام live: «البناء
                // أخضر والتطبيق جاهز» then ZIP + repo-creation
                // failure): any success claim needs tool evidence
                // matching the pinned goal; failure evidence
                // voids it and he fixes it in the same repo.
                val successIssue195 = crow196ClaimIssue(
                    text, toolEvidence, userText,
                    route142.needsTools, explicitExecute)
                if (successIssue195 != null) {
                    if (!forceFinal && completionForces < 6) {
                        completionForces++
                        forceToolRequired = true
                        onEvent("executing")
                        LiveWork.log(
                            "ادعاء نجاح بلا دليل مطابق — يُجبر على الإصلاح بنفسه",
                            text.take(200), "step")
                        messages.put(msg)
                        messages.put(JSONObject().put("role",
                            "system").put("content",
                            successIssue195))
                        continue
                    }
                    onEvent("writing")
                    return crow195HonestFailure()
                }
                // 1.99.51: invented work claims blocked.
                val workIssue19951 = crow19951WorkClaimIssue(
                    text, store.plan196?.goal.orEmpty(),
                    toolEvidence)
                if (workIssue19951 != null) {
                    if (!forceFinal && completionForces < 6) {
                        completionForces++
                        forceToolRequired = true
                        onEvent("executing")
                        messages.put(msg)
                        messages.put(JSONObject().put("role",
                            "system").put("content",
                            workIssue19951))
                        continue
                    }
                    onEvent("writing")
                    return crow19951WorkAnswer(store)
                }
                // 1.64: no false completion. A completion claim
                // (or a blank reply on a tool task — the old
                // «خلصت يا سيدي» fallback) needs evidence matching
                // the task kind; otherwise he keeps working
                // himself, and if still unproven he says so
                // honestly with the task kept open.
                val completionIssue = crow164CompletionIssue(text,
                    toolEvidence, route142.kind, route142.needsTools,
                    explicitExecute)
                if (completionIssue != null) {
                    if (!forceFinal && completionForces < 6) {
                        completionForces++
                        forceToolRequired = true
                        onEvent("executing")
                        LiveWork.log("ادعاء إنجاز بلا دليل — يُجبر على الإكمال بنفسه",
                            text.take(200), "step")
                        messages.put(msg)
                        messages.put(JSONObject().put("role", "system")
                            .put("content", completionIssue))
                        continue
                    }
                    onEvent("writing")
                    return crow164HonestIncomplete()
                }
                // 1.29 claim guard: an action claim with no real tool
                // result this turn forces a real tool call; if the model
                // still cannot prove it, the claim is honestly corrected.
                val unsupported = unsupportedClaims(text, toolEvidence)
                if (unsupported.isNotEmpty())
                    crow134RecordClaimLesson(store, unsupported)
                if (unsupported.isNotEmpty() && !forceFinal) {
                    if (claimForces < 2) {
                        claimForces++
                        forceToolRequired = true
                        onEvent("verifying")
                        LiveWork.log("حارس الادعاء: ادعاء بلا دليل أداة",
                            unsupported.joinToString("، "), "step")
                        messages.put(msg)
                        messages.put(JSONObject().put("role", "system").put("content",
                            "ادعيتَ فعلاً دون نتيجة أداة حقيقية بهذه المهمة: " +
                            unsupported.joinToString("، ") +
                            ". ممنوع الادعاء: نفّذ الفعل الآن بأداة حقيقية " +
                            "(install_desktop_app للتثبيت، screenshot فقط إن " +
                            "طلب آرام سكريناً صراحة، vpn_connect/vpn_check " +
                            "لـVPN، site_login للدخول) وارجع بالدليل، أو قل " +
                            "بصدق إنك لم تنفّذه وسببك."))
                        continue
                    }
                    onEvent("writing")
                    return honestClaimCorrection(text, unsupported)
                }
                // 1.42 independent reviewer: result vs contract
                // criteria + evidence before delivery to Aram.
                val invented = crow145InventedContext(text, userText,
                    history.filter { it.role == "user" }
                        .map { it.text }, toolEvidence)
                val dialectIssues = crow150DialectIssues(text)
                val reviewIssues = crow163PreDeliveryIssues(text,
                    toolEvidence,
                    crow142Review(contract142, text, toolEvidence),
                    store.userName, round,
                    crow152RoundBudget(route142.kind),
                    route142.needsTools) + invented + listOfNotNull(
                    if (dialectIssues.isNotEmpty())
                        "خلطت لهجات: كلمات مو عراقية (" +
                            dialectIssues.joinToString("، ") +
                            ") — أعد الصياغة بلهجة عراقية صافية 100% " +
                            "بلا سعودي/خليجي/سوري/مصري/فصحى"
                    else null) + listOfNotNull(
                    crow148AskContinueIssue(text, userText, toolEvidence),
                    crow148StopNarrationIssue(text, userText)) +
                    listOfNotNull(
                    if (explicitExecute && toolEvidence.isEmpty() &&
                        listOf("أبدأ", "ابدا", "تريدني", "هل أكمل",
                            "هل اكمل", "أكمل؟", "اكمل؟", "أرفعه؟",
                            "ارفعه؟").any { text.contains(it) })
                        "سألتَ آرام إذناً سبق أن أعطاه بأمر تنفيذ " +
                            "صريح ولم تنفّذ بأي أداة"
                    else null) + listOfNotNull(
                    crow142RepetitionIssue(text,
                        history.filter { it.role != "user" }
                            .map { it.text })) + listOfNotNull(
                    crow19955DenialIssue(text,
                        crow19915LedgerText(store),
                        crow1996LedgerText(store)),
                    if (crow19955IsNameQuestion(text) &&
                        store.plan196 != null)
                        "سألتَ آرام عن اسم التطبيق والاسم محسوم " +
                        "حتمياً من الفئة — أكمل وحدك دون سؤال"
                    else null)
                if (reviewIssues.isNotEmpty() && !forceFinal &&
                    claimForces < 2) {
                    claimForces++
                    forceToolRequired = true
                    onEvent("verifying")
                    LiveWork.log("مراجع مستقل: نتيجة لا تطابق العقد",
                        reviewIssues.joinToString("، "), "step")
                    messages.put(msg)
                    messages.put(JSONObject().put("role", "system")
                        .put("content",
                        "مراجع مستقل قارن نتيجتك بعقد المهمة " +
                        "ومعايير قبوله فوجد: " +
                        reviewIssues.joinToString("، ") +
                        ". احذف أي سياق أو مبلغ أو مفتاح أو قول " +
                        "مختلق لم يقله آرام ولا مصدر له من المحادثة " +
                        "أو أداة، وردّ على كلامه الفعلي فقط؛ عند " +
                        "الغموض اسأله دون اختراع. نفّذ/تحقق الآن " +
                        "بأداة حقيقية وارجع بدليل، أو قل بصدق " +
                        "العائق الحقيقي وسببه."))
                    continue
                }
                // 1.47: a generic tracked plan parks WAITING when
                // the reply asks آرام for what only he can give;
                // his next message resumes the same step. A
                // finished reply closes the plan with its evidence.
                genericPlan147?.let { plan147 ->
                    val asksAram = (text.contains("؟") ||
                        text.contains("?")) && listOf("أرسل لي",
                        "اعطني", "أعطني", "قل لي", "قلّي", "شنو",
                        "ما هو", "أحتاج", "احتاج", "كود", "رقم")
                        .any { text.contains(it) }
                    if (asksAram && toolEvidence.isNotEmpty()) {
                        plan147.status = "waiting"
                        plan147.needKind = "answer"
                        plan147.question = text.take(300)
                        plan147.steps.getOrNull(plan147.current)
                            ?.status = "waiting"
                    } else if (!asksAram) {
                        plan147.steps.forEach {
                            if (it.status != "done") {
                                it.status = "done"
                                it.evidence = toolEvidence
                                    .lastOrNull()?.take(200) ?: ""
                            }
                        }
                        plan147.current = plan147.steps.size
                        plan147.status = "done"
                    }
                    crow147SavePlan(store, plan147)
                }
                // 1.99.55: even at forceFinal, denial of a
                // ledger-proven consult, a name question, or
                // unsupported claims are never delivered.
                crow19955DenialIssue(text,
                    crow19915LedgerText(store),
                    crow1996LedgerText(store))?.let {
                    onEvent("writing"); return it }
                if (crow19955IsNameQuestion(text) &&
                    store.plan196 != null) {
                    onEvent("writing")
                    return "الاسم محسوم عندي يا آرام: " +
                        (store.plan196?.appName ?: "") +
                        " — أكمل وحدي دون ما أسألك." }
                if (forceFinal && unsupported.isNotEmpty()) {
                    onEvent("writing")
                    return honestClaimCorrection(text,
                        unsupported) }
                crow142FinishContract(store, contract142,
                    reviewIssues.isEmpty(),
                    if (reviewIssues.isEmpty())
                        "مراجعة مستقلة: مطابقة للعقد"
                    else "مراجعة: " + reviewIssues.joinToString("، "))
                onEvent("writing")
                if (invented.isNotEmpty())
                    return crow145InventionCorrection()
                crow142RecordMetric(store, "quality_gate",
                    if (reviewIssues.isEmpty()) "pass"
                    else "issues:" + reviewIssues.size)
                val finalText = crow187CleanResult(crow163Address(
                    crow150IraqiRephrase(
                        text.ifBlank { if (route142.needsTools || explicitExecute) crow164HonestIncomplete() else "تمام يا سيدي." }),
                    store.userName))
                return if (networkNote.isNotBlank() &&
                    !finalText.contains("Tor")) networkNote + "\n" + finalText
                else finalText
            }
            forceToolRequired = false
            promiseForces = 0
            val normalised = normaliseToolCalls(calls)
            messages.put(JSONObject().put("role", "assistant")
                .put("content", stripDsmlToolCalls(msg.optString("content")))
                .put("tool_calls", normalised))
            // Independent tool calls run in parallel; EVERY call gets a reply.
            val parsed = (0 until normalised.length()).map { i ->
                val call = normalised.getJSONObject(i)
                val fn = call.getJSONObject("function")
                Triple(call.optString("id"), fn.optString("name"),
                    try { JSONObject(fn.optString("arguments").ifBlank { "{}" }) }
                    catch (e: Exception) { JSONObject() })
            }
            parsed.forEach { (_, name, args) ->
                val sig = name + args.toString().take(200)
                callSignatures[sig] = (callSignatures[sig] ?: 0) + 1
            }
            // 1.52: explicit per-kind round budget (was 300).
            val budget152 = crow152RoundBudget(route142.kind)
            val repeated = parsed.any {
                (callSignatures[it.second + it.third.toString().take(200)] ?: 0) >= 4 } || round >= budget152
            forceFinal = round >= budget152 || parsed.any {
                (callSignatures[it.second + it.third.toString().take(200)] ?: 0) >= 6 }
            // 1.42: reads parallel, writes/shared-state strictly
            // sequential in order — no state leakage between steps.
            val progressPairs156 =
                java.util.Collections.synchronizedList(
                    mutableListOf<Triple<String, org.json.JSONObject,
                        String>>())
            val results = crow142RunOrdered(parsed,
                { it.second }) { (id, name, args) ->
                onEvent(activityForTool(name))
                // 1.43: live window auto-switches with his actual
                // work (computer / Linux terminal / conversation…)
                // so Aram sees where he is and what he writes.
                crow143ShowForTool(name, args)
                LiveWork.currentUsing.value =
                    crow19962UsingForTool(name,
                        Crow19957Session.activeName.value,
                        store.plan196 != null)
                // 1.52 idempotency: identical external action that
                // already succeeded in this task is not repeated.
                val key152 = crow152IdempotencyKey(contract142.id,
                    name, args)
                val hit152 = if (crow152IsExternalTool(name))
                    crow152LedgerHit(store, key152) else null
                val repoLock194 = crow194RepoLockViolation(
                    store.lockedRepo194, name,
                    args.optString("repo").ifBlank {
                        args.optString("name") })
                var result = if (repoLock194 != null) repoLock194
                else if (hit152 != null)
                    "منع تكرار أثر خارجي: نُفّذ سابقاً بنفس " +
                        "المدخلات في هذه المهمة. الدليل: $hit152"
                else execute(name, args, approval, login,
                    onAttachment, onReaction)
                // 1.53: real result lands in the live terminal the
                // moment the tool finishes — visible work, not a
                // frozen screen.
                LiveWork.termActivity(crow153ResultLine(name, result))
                progressPairs156 += Triple(name,
                    org.json.JSONObject(args.toString()), result)
                // 1.57: strip under the window keeps updating with
                // the actual work — done line now, next tool next.
                if (crow143AppForTool(name) != null &&
                    !CrowPresence.suppressAgentShow)
                    CrowPresence.liveLabel.value = crow157Isolate(
                        "الغراب يستعمل الكمبيوتر (" +
                        crow157DonePhrase(
                            crow157SpecificTask(name, args)) + ")")
                val classified152 = crow152Classify(name, result)
                if (crow152IsExternalTool(name) && hit152 == null)
                    crow152LedgerRecord(store, key152, name,
                        classified152)
                crow152SaveState(store, contract142.id,
                    when (classified152.status) {
                        "WAITING_FOR_LOGIN" -> "WAITING_FOR_LOGIN"
                        "WAITING_FOR_USER" -> "WAITING_FOR_USER"
                        "CANCELLED" -> "CANCELLED"
                        else -> "RUNNING" },
                    name, classified152.evidenceHash)
                if (crow143AppForTool(name) != null)
                    result += "\n[بعد الفعل — إدراك محدّث للتحقق]" +
                        crowPerception(store, history)
                crow142AddEvidence(store, contract142, name, result)
                // 1.47: each real tool result advances the tracked
                // generic plan exactly one step with its evidence.
                genericPlan147?.let { plan147 ->
                    val step147 = plan147.steps
                        .getOrNull(plan147.current)
                    if (step147 != null && step147.status != "done" &&
                        !result.contains("تعذّر") &&
                        !result.contains("فشل")) {
                        step147.status = "done"
                        step147.evidence = redactSecrets(result)
                            .take(200)
                        plan147.current++
                        crow147SavePlan(store, plan147)
                    }
                }
                id to (result + crow142StructuredSuffix(name, result) +
                    crow152StructuredLine(name, classified152))
            }
            // 1.56: continuous real progress messages to Aram —
            // what was accomplished, what problem hit, how he
            // will solve it — one message per tool round.
            crow157RoundMessage(progressPairs156.toList())
                .takeIf { it.isNotBlank() }?.let(onProgress)
            val failureInstructions = mutableListOf<String>()
            for ((id, result) in results) {
                toolEvidence += result
                messages.put(JSONObject().put("role", "tool").put("tool_call_id", id)
                    .put("content", result.take(16000)))
                val toolName = parsed.firstOrNull { it.first == id }?.second ?: ""
                Crow134FailureGuard.instructionFor(store, toolName, result,
                    userText)?.let { failureInstructions += it }
            }
            // 1.43 consult advisor (supersedes the 1.40 3-failure
            // guard): a complex programming/authorized-security
            // problem, or repeated failure (2+), advises consulting
            // DeepSeek/Qwen/… for the exact solution only as a
            // reference — then he fixes and verifies himself.
            val failureCount = toolEvidence.count {
                crow134ClassifyToolFailure("", it) != null ||
                    it.contains("تعذّر") || it.contains("فشل") }
            crow143ConsultAdvice(userText, failureCount,
                codeChars = userText.length,
                alreadyConsulted = toolEvidence.any {
                    it.contains("حل مستشار") ||
                        it.contains("استشرت نموذجاً") })
                ?.let { failureInstructions += it }
            // 1.51 planted consult rule: programming failure -> DeepSeek
            // consult (solution only) -> fix -> verify -> consult again
            // with the new error, until solved or a real blocker.
            if (crow151ConsultStep(
                    crow143ProgrammingDomain(userText), failureCount,
                    hasSolution = toolEvidence.any {
                        it.contains("حل مستشار") ||
                            it.contains("استشرت نموذجاً") },
                    fixVerified = false, realBlocker = false)
                in setOf("consult", "consult_again") &&
                failureCount >= 1)
                failureInstructions +=
                    crow151ConsultInstruction(failureCount)
            failureInstructions.forEach { ins ->
                messages.put(JSONObject().put("role", "system")
                    .put("content", ins))
            }
            if (repeated) messages.put(JSONObject().put("role", "system").put("content",
                "لاحظت تكرار نفس الأداة بنفس المدخلات. غيّر طريقتك جذرياً أو قدّم نتيجتك النهائية بما تحقق فعلاً. لا تتوقف عن إصلاح البناء إن كان جارياً: شخّص، أصلح، ارفع كوميتاً واحداً، وراقب CI حتى يخضرّ."))
        }
    }

    private /** Tool arguments for display/logs with secret fields removed. */
fun redactToolArgs(a: JSONObject): String {
    val copy = JSONObject(a.toString())
    copy.keys().asSequence().toList().forEach { k ->
        val lk = k.lowercase()
        if (listOf("password", "token", "secret", "api_key", "apikey",
                "credential", "private_key").any { lk.contains(it) })
            copy.put(k, "[محجوب]")
    }
    return redactSecrets(copy.toString())
}

suspend fun execute(name: String, a: JSONObject,
                                approval: suspend (String, String) -> Boolean,
                                login: suspend (String, String) -> Boolean,
                                onAttachment: (CreatedMedia) -> Unit = {},
                                onReaction: (String) -> Unit = {}): String {
        kotlinx.coroutines.currentCoroutineContext().ensureActive()
        // 1.41: latched stop blocks every external-conversation /
        // typing / submit path, whoever called it, until Aram's
        // new explicit conversation order (cleared in run()).
        // 1.49: latched stop blocks EVERY tool (not only typing/
        // conversation) until Aram's new explicit order — ordinary
        // talk after stop is answered in words, computer untouched.
        // 1.99.55: latch present at execute time means stop
        // landed after this turn began (a new explicit order
        // clears it in run() before any tool) — block every
        // tool, whoever the turn text was.
        if (crow141StopLatched(store))
            return "$name: " + crow141StoppedReply()
        LiveWork.currentUsing.value =
            crow19962UsingForTool(name,
                Crow19957Session.activeName.value,
                store.plan196 != null)
        // 1.99.57: connector session = that connector only.
        if (Crow19957Session.isActive() &&
            !crow19957ToolAllowed(name,
                Crow19957Session.activeId.value))
            return crow19957Refusal(
                Crow19957Session.activeName.value)
        // 1.99.66 GitHub hard gate (آرام: «امنع فتح
        // غيتهوب نهائياً»): github_*/build tools run ONLY
        // on his direct GitHub order, a true app-build
        // order, or inside a GitHub session he entered by
        // one of those. A messaging/connector order can
        // never reach GitHub through the model either.
        if (name.startsWith("github_") ||
                name in setOf("build_android_app",
                    "app_build_custom",
                    // 1.99.71: creates a repo + pushes +
                    // watches the build — same gate.
                    "build_from_archive") ||
                (name == "headless_browser" &&
                    crow19966IsGithubUrl(
                        a.optString("url")))) {
            val ghOk1966 = Crow19966GithubGate.isAllowed() ||
                crow19966GithubMayOpen(turnUserText) ||
                (Crow19957Session.activeId.value ==
                    "github" &&
                    Crow19966GithubGate.isAllowed())
            if (!ghOk1966)
                return "بوابة GitHub: ممنوع فتح GitHub " +
                    "إلا بطلب آرام المباشر أو بأمر بناء " +
                    "تطبيق (انشئ/ابني تطبيق). هذا الطلب " +
                    "ليس واحداً منهما، فنفّذه داخل " +
                    "الموصّل المقصود ولا تفتح GitHub."
            Crow19966GithubGate.allow(
                Crow19966GithubGate.allowedReason
                    .ifBlank { "direct-or-build-order" })
        }
        // 1.99.55: repo lock inside execute for every write
        // tool, not only in the model loop.
        if (name in setOf("github_put_file",
                "github_create_branch", "github_delete_file",
                "github_create_repo", "github_push_one_commit",
                "github_build_repair")) {
            val repoArg19955 = a.optString("repo")
                .ifBlank { a.optString("repo_name") }
                .ifBlank { a.optString("name") }
            val locked19955 = store.lockedRepo194
            if (locked19955.isNotBlank() &&
                repoArg19955.isNotBlank() &&
                repoArg19955.substringAfterLast('/')
                    .lowercase() !=
                locked19955.substringAfterLast('/')
                    .lowercase() &&
                name != "github_create_repo")
                return "قفل الخطة: مهمتك مثبتة على المستودع «" +
                    locked19955 + "» فقط — ممنوع العمل في «" +
                    repoArg19955 + "». أكمل في مستودعك المثبت."
        }
        // 1.62 deterministic gate (clockmauytinaram root): a new
        // app/repo request owes the ready-app search FIRST.
        // Manual app-project writes/pushes/repo creation before
        // build_android_app/app_build_custom in this same turn
        // are blocked here — before any approval card — and
        // redirected explicitly. Existing-app fixes and ordinary
        // files are never blocked (crow162GateDecision).
        val gatePaths162 = mutableListOf<String>()
        listOf("path", "name").forEach { key ->
            a.optString(key).takeIf { it.isNotBlank() }
                ?.let { gatePaths162 += it } }
        try {
            val filesObj162 = JSONObject(
                a.optString("files").ifBlank { "{}" })
            filesObj162.keys().forEach { gatePaths162 += it }
        } catch (e: Throwable) { }
        val gate162 = crow162GateDecision(
            turnUserText, turnRecentContext, name, gatePaths162,
            repoName = a.optString("repo")
                .ifBlank { a.optString("name") },
            contentHint = listOf(
                a.optString("content"), a.optString("command"),
                a.optString("code"),
                a.optString("description"),
                a.optString("message"), a.optString("tasks"),
                a.optString("steps"), a.optString("files"))
                .joinToString("\n").take(12000),
            buildToolRanThisTurn = turnBuildToolRan)
        // 1.63 one-task lock: no jumping to another repo/project
        // mid-work; the other task waits its turn (queued note).
        val lockTarget163 = crow163RepoTarget(
            listOf(a.optString("repo"), a.optString("repo_name"),
                a.optString("name"), a.optString("path"),
                a.optString("command"), a.optString("tasks"))
                .joinToString(" "))
        if (turnLockedTarget.isBlank() && lockTarget163.isNotBlank() &&
            name in setOf("build_android_app", "app_build_custom",
                "github_create_repo", "github_push_one_commit"))
            turnLockedTarget = lockTarget163
        val lock163 = crow163LockDecision(turnLockedTarget, name,
            lockTarget163)
        if (lock163.blocked) {
            // 1.65: gate card — Crow's question above «سماح - رفض»;
            // the press sends its message into the chat itself and
            // he executes based on it.
            val card165 = crow165GateCard("task-lock",
                lock163.reason, name,
                "$turnLockedTarget ← $lockTarget163")
            val allowed165 = approval(card165.title, card165.detail)
            LiveWork.log("بطاقة قفل مهمة واحدة",
                "$name -> $lockTarget163 (مقفل على " +
                    "$turnLockedTarget) قرار آرام: " +
                    if (allowed165) "سماح" else "رفض", "step")
            if (allowed165) turnLockedTarget = lockTarget163
            else return lock163.reason +
                "\nرفض آرام على بطاقة البوابة: ابقَ على مهمتك " +
                "الحالية وكملها حتى نتيجتها، لا تقفز لمستودع آخر."
        }
        if (gate162.blocked && !turnGateOverride165) {
            // 1.86 آرام: «لازم تجبره بدون ما يتعطل» — the gate
            // no longer stops the task with a card + redirect
            // text (Iraq-maps root: he stalled, wrote it himself,
            // quality gate rejected the empty template). The
            // system itself runs build_android_app NOW, which
            // fetches ready open-source first (10 licensed
            // same-idea repos, best base + one ready file per
            // donor unified under our identity, pre-push check,
            // build + self-repair until green). The build tool's
            // own approval card still guards the write; آرام's
            // refusal is honored, never bypassed manually. Once
            // per turn, so it cannot loop or hang the task.
            if (turnAutoBuild186) return gate162.redirect +
                "\nأداة البناء اشتغلت فعلاً بهذا الدور وجلبت " +
                "الجاهز؛ أكمل من نتيجتها ولا تكتب ملفات التطبيق " +
                "يدوياً ولا تتوقف."
            turnAutoBuild186 = true
            val forced186 = crow186BuildArgs(
                turnUserText, turnRecentContext, name,
                argName = a.optString("app_name")
                    .ifBlank { a.optString("name") },
                argRepo = a.optString("repo_name")
                    .ifBlank { a.optString("repo") })
            LiveWork.log("إجبار جلب الجاهز دون تعطّل",
                "$name محجوب (${gate162.reason}) — أشغّل " +
                    "build_android_app بنفسي الآن: يجلب 10 " +
                    "مستودعات مرخّصة ويوحّدها بهويتنا ثم يبني " +
                    "ويصلح حتى يخضرّ", "step")
            val buildArgs186 = JSONObject()
                .put("app_name", forced186.appName)
                .put("feature", forced186.feature)
                .put("repo_name", forced186.repoName)
                .put("search_keywords",
                    forced186.searchKeywords)
            val forcedResult186 = execute("build_android_app",
                buildArgs186, approval, login, onAttachment,
                onReaction)
            return "بوابة البحث الجاهز أجبرت الجلب دون تعطّل: " +
                "منعت $name اليدوي وشغّلت build_android_app " +
                "بنفسي بنفس الدور.\n" + forcedResult186 +
                "\n[تعليمات: هذه نتيجة البناء الحقيقية — أكمل " +
                "منها ولا تكتب ملفات التطبيق بنفسك ولا تسأل " +
                "آرام «أستمر؟».]"
        }
        // 1.38: on an open model page, a lone type/submit during a
        // continuous-conversation turn (explicit order, short
        // go-ahead like «جرب هسه», saved session, or recent
        // model-conversation context) is redirected into the ONE
        // loop — never one message, a narration, then «متصل».
        if (name in setOf("real_input", "real_submit",
                "browser_type") &&
            crow136IsModelHost(
                CrowBrowser.hostOf(CrowBrowser.url.value)) &&
            !crow136SingleOnly(turnUserText) &&
            (crow136ConversationIntent(turnUserText,
                crow136HasSession(store),
                CrowBrowser.hostOf(CrowBrowser.url.value),
                turnRecentContext) != null ||
                crow136HasSession(store) ||
                crow136RecentModelContext(turnRecentContext))) {
            LiveWork.log("يحوّل الإرسال المفرد لحلقة المحادثة",
                "صفحة نموذج مفتوحة وسياق محادثة مستمرة: " +
                "الحلقة ترسل وتفحص وتنتظر وترد وحدها", "step")
            val loopArgs = JSONObject()
                .put("goal", turnUserText.ifBlank {
                    "واصل الحديث معه دون انقطاع" })
                .put("resume", "true")
                .put("url", CrowBrowser.url.value)
            return execute("model_conversation", loopArgs, approval,
                login, onAttachment, onReaction)
        }
        // 1.35: generic send clicks are redirected to the verified
        // real_submit before any other path can press Get App etc.
        crow135Route(store, name, a, approval)?.let { routed ->
            LiveWork.log("نتيجة $name", redactSecrets(routed).take(1200),
                "result")
            return routed
        }
        if (name in SENSITIVE_TOOLS || name in CROW126_SENSITIVE || name in CROW127_SENSITIVE || name in CROW129_SENSITIVE || name in CROW130_SENSITIVE || name in CROW131_SENSITIVE || name in CROW133_SENSITIVE || name in CROW134_SENSITIVE || name in CROW136_SENSITIVE || name in CROW140_SENSITIVE || name.startsWith("mcp__")) {
            // Precise approval text: what Crow will do, on which
            // account/files/content — rows (▸ label: value) fill the
            // details box of the allow/deny card exactly.
            val detail = when (name) {
                "terminal", "linux_shell" ->
                    "الغراب يريد تنفيذ أمر في نظام Linux داخل كمبيوتره.\n" +
                    "▸ الإجراء: تنفيذ أمر Linux\n▸ الأمر: ${a.optString("command").take(500)}"
                "parallel_work" ->
                    "الغراب يريد تنفيذ مهام متوازية.\n▸ الإجراء: عمل متوازٍ\n" +
                    "▸ المهام: ${a.optString("tasks").take(500)}"
                "digital_hands" ->
                    "الغراب يريد تنفيذ إجراء رقمي نيابة عنك.\n" +
                    "▸ الإجراء: ${a.optString("kind")}\n▸ التفاصيل: ${a.optString("detail").take(500)}"
                "computer_write" ->
                    "الغراب يريد كتابة ملف في كمبيوتره.\n▸ الإجراء: كتابة ملف\n" +
                    "▸ الملف: ${a.optString("path")}\n" +
                    "▸ المحتوى: ${a.optString("content").take(400)}"
                "computer_delete" ->
                    "الغراب يريد حذف ملف من كمبيوتره.\n▸ الإجراء: حذف ملف\n" +
                    "▸ الملف: ${a.optString("path")}"
                "github_put_file" ->
                    "الغراب يريد رفع/تحديث ملف في مستودع ${a.optString("repo")} على GitHub.\n" +
                    "▸ الإجراء: رفع ملف إلى GitHub\n" +
                    "▸ صاحب المستودع: ${a.optString("owner")}\n" +
                    "▸ المستودع: ${a.optString("repo")}\n" +
                    "▸ الملف: ${a.optString("path")}\n" +
                    (if (a.optString("branch").isNotBlank())
                        "▸ الفرع: ${a.optString("branch")}\n" else "") +
                    "▸ رسالة الكوميت: ${a.optString("message")}\n" +
                    "▸ المحتوى: ${a.optString("content").take(400)}"
                "github_create_repo" ->
                    "الغراب يريد إنشاء مستودع جديد على GitHub.\n" +
                    "▸ الإجراء: إنشاء مستودع GitHub\n▸ المستودع: ${a.optString("name")}"
                "github_create_branch" ->
                    "الغراب يريد إنشاء فرع جديد في مستودع ${a.optString("repo")} على GitHub.\n" +
                    "▸ الإجراء: إنشاء فرع GitHub\n" +
                    "▸ صاحب المستودع: ${a.optString("owner")}\n" +
                    "▸ المستودع: ${a.optString("repo")}\n" +
                    "▸ الفرع: ${a.optString("branch")}"
                "github_delete_file" ->
                    "الغراب يريد حذف ملف من مستودع ${a.optString("repo")} على GitHub حذفاً حقيقياً.\n" +
                    "▸ الإجراء: حذف ملف GitHub\n▸ صاحب المستودع: ${a.optString("owner")}\n" +
                    "▸ المستودع: ${a.optString("repo")}\n▸ الملف: ${a.optString("path")}"
                "github_cleanup_empty" ->
                    "الغراب يريد تنظيف ملفات فارغة/متعارضة من مستودع ${a.optString("repo")}.\n" +
                    "▸ الإجراء: حذف ملفات فارغة GitHub\n▸ صاحب المستودع: ${a.optString("owner")}\n" +
                    "▸ المستودع: ${a.optString("repo")}\n▸ المسارات: ${a.optString("paths").take(300)}"
                "build_android_app", "app_build_custom" ->
                    "الغراب يريد بناء تطبيق Android ورفعه لبنائه.\n" +
                    "▸ الإجراء: بناء تطبيق\n▸ التطبيق: ${a.optString("app_name")}\n" +
                    "▸ الوصف: ${a.optString("feature").take(400)}"
                "computer_zip", "computer_unzip" ->
                    "الغراب يريد ${if (name == "computer_zip") "ضغط" else "فك ضغط"} ملف في كمبيوتره.\n" +
                    "▸ الإجراء: ${if (name == "computer_zip") "ضغط ملف" else "فك ضغط ملف"}\n" +
                    "▸ الملف: ${a.optString("path")}"
                "run_python" ->
                    "الغراب يريد تشغيل كود Python داخل التطبيق.\n" +
                    "▸ الإجراء: تشغيل Python\n" +
                    "▸ الكود: ${a.optString("code").take(500)}"
                "account_create" ->
                    "الغراب يريد إنشاء حساب في ${a.optString("url")} بإيميله ورقمك الحقيقي وباسورده المشفر من الإعدادات، والموافقة على شروط الموقع.\n" +
                    "▸ الإجراء: إنشاء حساب\n▸ الموقع: ${a.optString("url")}" +
                    (if (a.optString("purpose").isNotBlank())
                        "\n▸ الغرض: ${a.optString("purpose")}" else "")
                "outreach" ->
                    "الغراب يريد التواصل عبر ${a.optString("channel")} إلى ${a.optString("to")}.\n" +
                    "▸ الإجراء: إرسال رسالة\n▸ القناة: ${a.optString("channel")}\n" +
                    "▸ المستلم: ${a.optString("to")}" +
                    (if (a.optString("subject").isNotBlank())
                        "\n▸ الموضوع: ${a.optString("subject")}" else "") +
                    "\n▸ نص الرسالة: ${a.optString("message").take(600)}"
                "model_conversation" ->
                    "الغراب يريد محادثة طويلة مستمرة مع نموذج آخر " +
                    "دون إبلاغك بكل رسالة: يرسل، ينتظر اكتمال رد " +
                    "النموذج الآخر مهما طال، يرد وحده، ويكرر حتى " +
                    "تنتهي المحادثة أو توقفها أنت أو حد أمان الجولات.\n" +
                    "▸ الإجراء: محادثة طويلة مع نموذج آخر\n" +
                    "▸ الهدف: ${a.optString("goal").take(400)}\n" +
                    (if (a.optString("url").isNotBlank())
                        "▸ الصفحة: ${a.optString("url")}\n" else "") +
                    "▸ الموافقة: مرة واحدة للحلقة كلها، والإيقاف " +
                    "بيدك بزر الإيقاف أو كلمة «توقف»"
                "mcp_call" ->
                    "الغراب يريد استدعاء أداة MCP خارجية.\n" +
                    "▸ الإجراء: استدعاء أداة MCP\n▸ الخادم: ${a.optString("server")}\n" +
                    "▸ الأداة: ${a.optString("tool")}\n" +
                    "▸ المدخلات: ${a.optString("arguments").take(400)}"
                "mcp_manage" ->
                    "الغراب يريد إدارة خادم MCP خارجي.\n" +
                    "▸ الإجراء: ${a.optString("action")} خادم MCP\n" +
                    "▸ الخادم: ${a.optString("name")}\n▸ الرابط: ${a.optString("url")}"
                "social_conversation" ->
                    "الغراب يريد مراسلة شخص بمنصة تواصل بحلقة مستمرة.\n" +
                    "▸ المنصة/الطلب: ${a.optString("platform").take(200)}\n" +
                    "▸ الشخص: ${a.optString("person").ifBlank { "كما حددته بطلبك" }}\n" +
                    "▸ الهدف والحدود: ${a.optString("goal").take(400)}\n" +
                    "▸ أول رسالة: ${a.optString("first_message").ifBlank { "يولّدها ضمن الهدف" }.take(300)}"
                "consult_model" ->
                    "الغراب يريد استشارة نموذج آخر بالحل الدقيق فقط.\n" +
                    "▸ المشكلة: ${a.optString("problem").take(400)}\n" +
                    "▸ النموذج: ${a.optString("model").ifBlank { "الأنسب/المتاح" }}"
                "linux_toolkit" ->
                    "الغراب يريد أداة لينكس بكمبيوتره.\n" +
                    "▸ الإجراء: ${a.optString("action")}\n" +
                    "▸ الأداة: ${a.optString("tool")}\n" +
                    "▸ الأمر: ${a.optString("command").take(400)}"
                "model_api_chat" ->
                    "الغراب يريد مراسلة نموذج بمفتاح API المحفوظ مشفراً.\n" +
                    "▸ المزود: ${a.optString("provider").ifBlank { "المتاح" }}\n" +
                    "▸ الرسالة: ${a.optString("message").take(400)}"
                "parallel_agents" ->
                    "الغراب يريد مهام متوازية حقيقية.\n" +
                    "▸ الهدف: ${a.optString("goal").take(300)}\n" +
                    "▸ المهام: ${a.optString("subtasks").take(400)}"
                else -> if (name.startsWith("mcp__"))
                    "الغراب يريد استدعاء أداة MCP خارجية.\n" +
                    "▸ الإجراء: استدعاء أداة MCP\n▸ الأداة: $name\n" +
                    "▸ المدخلات: ${redactToolArgs(a).take(400)}"
                    else "الغراب يريد تنفيذ إجراء حساس: $name"
            }
            if (!approval(name, detail)) return "رفض آرام الموافقة على $name. لا تنفّذها؛ اشرح البديل أو اسأله."
        }
        LiveWork.tool(name, redactToolArgs(a).take(600))
        if (name in listOf("run_python", "run_code"))
            LiveWork.code(a.optString("filename").ifBlank { "crow_code" }, a.optString("code"))
        if (name == "create_file") LiveWork.code(a.optString("name"), a.optString("content"))
        return try {
            val result = when {
                name.startsWith("mcp__") -> {
                    val rest = name.removePrefix("mcp__")
                    val serverSlug = rest.substringBefore("__")
                    val toolName = rest.substringAfter("__", "")
                    val server = CrowMcp.loadServers(store).firstOrNull {
                        mcpSlug(it.name) == serverSlug }
                    if (server == null || toolName.isBlank())
                        "أداة MCP غير معروفة: $name. شغّل mcp_discover أولاً."
                    else {
                        // Real tool name may differ by sanitization; recover
                        // it from the discovery cache when possible.
                        val tools = CrowMcp.discoveryCache(store, server)
                            ?.optJSONArray("tools")
                        var realName = toolName
                        if (tools != null) for (i in 0 until tools.length()) {
                            val candidate = tools.getJSONObject(i)
                                .optString("name")
                            if (mcpDynamicName(server.name, candidate) == name)
                                realName = candidate
                        }
                        CrowMcp.callTool(store, server.name, realName, a)
                    }
                }
                name == "mcp_servers" -> CrowMcp.summary(store)
                name == "mcp_discover" -> {
                    val wanted = a.optString("server")
                    if (wanted.isBlank()) CrowMcp.discoverAll(store)
                    else {
                        val server = CrowMcp.loadServers(store).firstOrNull {
                            it.name.equals(wanted, true) ||
                                mcpSlug(it.name) == mcpSlug(wanted) }
                        if (server == null) "لا خادم MCP باسم «$wanted»."
                        else try { CrowMcp.discover(store, server) }
                        catch (e: Throwable) {
                            "تعذّر الاتصال بخادم MCP «${server.name}»: " +
                                (e.message ?: e.javaClass.simpleName) }
                    }
                }
                name == "mcp_call" -> CrowMcp.callTool(store,
                    a.optString("server"), a.optString("tool"),
                    try { JSONObject(a.optString("arguments")
                        .ifBlank { "{}" }) } catch (e: Throwable) { JSONObject() })
                name == "mcp_resource" -> CrowMcp.readResource(store,
                    a.optString("server"), a.optString("uri"))
                name == "mcp_manage" -> {
                    val action = a.optString("action").lowercase()
                    val serverName = a.optString("name").trim()
                    val servers = CrowMcp.loadServers(store).toMutableList()
                    when (action) {
                        "add" -> {
                            val url = a.optString("url").trim()
                            val problem = CrowMcp.validateUrl(url)
                            when {
                                serverName.isBlank() -> "اسم الخادم مطلوب."
                                problem != null -> problem
                                servers.any { mcpSlug(it.name) ==
                                    mcpSlug(serverName) } ->
                                    "خادم MCP «$serverName» موجود أصلاً."
                                else -> {
                                    val server = McpServer(serverName, url)
                                    servers += server
                                    CrowMcp.saveServers(store, servers)
                                    try { "أُضيف خادم MCP «$serverName» وربطته دائماً.\n" +
                                        CrowMcp.discover(store, server) }
                                    catch (e: Throwable) {
                                        "أُضيف خادم MCP «$serverName» لكن تعذّر " +
                                        "الاتصال به الآن: ${e.message}" }
                                }
                            }
                        }
                        "remove" -> {
                            val removed = servers.removeAll {
                                mcpSlug(it.name) == mcpSlug(serverName) }
                            if (removed) {
                                CrowMcp.saveServers(store, servers)
                                store.secrets.put(
                                    "mcp_token_${mcpSlug(serverName)}", "")
                                "حُذف خادم MCP «$serverName» وتوكنه المشفر."
                            } else "لا خادم MCP باسم «$serverName»."
                        }
                        "enable", "disable" -> {
                            val idx = servers.indexOfFirst {
                                mcpSlug(it.name) == mcpSlug(serverName) }
                            if (idx < 0) "لا خادم MCP باسم «$serverName»."
                            else {
                                servers[idx] = servers[idx].copy(
                                    enabled = action == "enable")
                                CrowMcp.saveServers(store, servers)
                                if (action == "enable") try {
                                    CrowMcp.discover(store, servers[idx]) }
                                catch (e: Throwable) {
                                    "فُعّل «$serverName» لكن تعذّر الاتصال: ${e.message}" }
                                else "عُطّل خادم MCP «$serverName»."
                            }
                        }
                        else -> "إجراء MCP غير معروف: $action"
                    }
                }
                else -> when (name) {
                // 1.53: background search/fetch is API work, not a
                // browser page — it must not switch the live window
                // to an empty/stale page. Log the real activity only.
                "web_search" -> { LiveWork.log("يبحث فعلياً",
                    a.optString("query"), "step")
                    val viaTor = TorState.active.value
                    (if (viaTor) "بحثت عبر Tor (الوكيل يستخدم Tor، خروج " +
                        "${TorState.exitIp.value}).\n" else "") +
                        WebTools.search(a.optString("query"), viaTor) }
                "web_fetch" -> { LiveWork.log("يجلب صفحة فعلياً",
                    a.optString("url"), "step")
                    val viaTor = TorState.active.value
                    (if (viaTor) "جلبت عبر Tor (الوكيل يستخدم Tor، خروج " +
                        "${TorState.exitIp.value}).\n" else "") +
                        WebTools.fetch(a.optString("url"), viaTor) }
                "computer_list" -> computer.list(a.optString("path"))
                "computer_read" -> computer.read(a.optString("path"))
                "computer_write" -> computer.write(a.optString("path"), a.optString("content"))
                "computer_delete" -> computer.delete(a.optString("path"))
                "terminal" -> computer.terminal(a.optString("command"))
                "linux_shell" -> { LiveWork.linuxActive.value = true
                    CrowLinux.shell(store.appContext,
                        a.optString("command"),
                        a.optString("timeout_sec").toIntOrNull()
                            ?: 180) }
                "linux_status" -> CrowLinux.status(store.appContext)
                "parallel_work" -> parallelWork(store, a.optString("tasks"))
                "digital_hands" -> digitalHands(store, a.optString("kind"),
                    a.optString("detail"), a.optString("url"))
                "self_learn" -> selfLearn(store)
                "github_me" -> github.me()
                "github_list_repos" -> github.listRepos()
                "github_get_file" -> github.getFile(a.optString("owner"), a.optString("repo"), a.optString("path"), a.optString("ref"))
                "github_put_file" -> github.putFile(a.optString("owner"), a.optString("repo"), a.optString("path"),
                    a.optString("content"), a.optString("message"), a.optString("branch"))
                "github_create_repo" -> github.createRepo(a.optString("name"), a.optString("description"), a.optBoolean("private", false))
                "github_create_branch" -> github.createBranch(a.optString("owner"), a.optString("repo"), a.optString("branch"), a.optString("from"))
                "github_list_commits" -> github.listCommits(a.optString("owner"), a.optString("repo"), a.optString("branch"))
                "create_image" -> CrowMedia.createImage(store, a.optString("prompt"))
                    .also(onAttachment).let { "أُنشئت الصورة وظهرت وحدها في المحادثة. لا تصفها ولا تذكر أي خدمة؛ رد بجملة قصيرة جداً أو لا شيء زائد." }
                "create_video" -> CrowMedia.createVideo(store, a.optString("prompt"))
                    .also(onAttachment).let { "أُنشئ الفيديو وظهر وحده في المحادثة. لا تصف أي خدمة؛ رد بجملة قصيرة جداً." }
                "create_audio" -> CrowMedia.createAudio(store, a.optString("text"))
                    .also(onAttachment).let { "أُنشئ الصوت فعلياً وظهر في المحادثة: ${it.file.name}. ${it.note}" }
                "create_file" -> CrowMedia.createFile(store, a.optString("name"), a.optString("content"))
                    .also(onAttachment).let { "أُنشئ الملف فعلياً وظهر في المحادثة: ${it.file.name} (${it.file.length()} بايت)." }
                "memory_save" -> { store.appendMemory(a.optString("note")); "حُفظ في الذاكرة." }
                "memory_recall" -> {
                    val q = a.optString("query")
                    val hits = store.searchConversationMemory(q, 12)
                    val first = store.firstUserMessage()
                    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",
                        java.util.Locale.US)
                    fun line(m: Msg) = "- [${fmt.format(java.util.Date(m.time))}] " +
                        (if (m.role == "user") "آرام" else "الغراب") + ": " +
                        redactSecrets(m.text).replace("\n", " ").take(400)
                    buildString {
                        append("ذاكرة المحادثة الدائمة ")
                        append("(${store.loadConversationMemory().size} رسالة بملف ")
                        append("memory/conversation-memory.jsonl بكمبيوتري):\n")
                        first?.let { append("أول رسالة من آرام: ")
                            .append(line(it)).append("\n") }
                        if (hits.isEmpty())
                            append("لا توجد ذكرى مطابقة لـ«$q» في السجل؛ ")
                                .append("قل بصدق إنها غير موجودة ولا تختلقها.")
                        else hits.forEach { append(line(it)).append("\n") }
                    }.trim()
                }
                "github_repo_search" -> ProNet.githubRepoSearch(a.optString("query"), store.secrets.get("github_token"))
                "package_info" -> ExtraNet.packageInfoExtra(a.optString("ecosystem"), a.optString("name"))
                "deep_search" -> if (crow150TorAllowed(turnUserText))
                    deepSearchWithTor(store.appContext,
                        a.optString("query"), store.secrets.get("github_token"))
                    else ExtraNet.deepSearch(a.optString("query"),
                        store.secrets.get("github_token"), viaTor = false)
                "github_code_search" -> ExtraNet.githubCodeSearch(a.optString("query"), store.secrets.get("github_token"))
                "github_user_info" -> ExtraNet.githubUserInfo(a.optString("user"), store.secrets.get("github_token"))
                "github_repo_info" -> ExtraNet.githubRepoInfo(a.optString("owner"), a.optString("repo"), store.secrets.get("github_token"))
                "github_issues" -> ExtraNet.githubIssues(a.optString("owner"), a.optString("repo"), store.secrets.get("github_token"))
                "github_releases" -> ExtraNet.githubReleases(a.optString("owner"), a.optString("repo"), store.secrets.get("github_token"))
                "cert_transparency" -> ExtraNet.certTransparency(a.optString("domain"))
                "wayback_lookup" -> ExtraNet.wayback(a.optString("url"))
                "redirect_chain" -> ExtraNet.redirectChain(a.optString("url"))
                "security_headers" -> ExtraNet.securityHeaders(a.optString("url"))
                "port_check" -> ExtraNet.portCheck(a.optString("host"), a.optString("port").toIntOrNull() ?: 0)
                "rdap_ip" -> ExtraNet.rdapIp(a.optString("ip"))
                "email_check" -> ExtraNet.emailCheck(a.optString("email"))
                "arxiv_search" -> ExtraNet.arxiv(a.optString("query"))
                "crossref_search" -> ExtraNet.crossref(a.optString("query"))
                "hackernews_search" -> ExtraNet.hackerNews(a.optString("query"))
                "stackoverflow_search" -> ExtraNet.stackOverflow(a.optString("query"))
                "translate_text" -> ExtraNet.translate(a.optString("text"), a.optString("pair"))
                "qr_generate" -> ExtraNet.qrImage(store, a.optString("text"))
                    .also(onAttachment).let { "أُنشئت صورة QR وظهرت في المحادثة." }
                "text_diff" -> textDiff(a.optString("a"), a.optString("b"))
                "password_strength" -> passwordStrength(a.optString("password"))
                "cron_explain" -> cronExplain(a.optString("expr"))
                "color_convert" -> colorConvert(a.optString("value"))
                "timestamp_convert" -> timestampConvert(a.optString("value"))
                "strings_extract" -> stringsFromWorkspace(store.computer, a.optString("path"),
                    a.optString("min_len").toIntOrNull() ?: 5)
                "file_type" -> fileTypeOf(store.computer, a.optString("path"))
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
                    .let { "أُنشئ نموذج 3D: عارض تفاعلي ظاهر في المحادثة ثم ملف OBJ. رد بجملة قصيرة." }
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
                "react_to_message" -> {
                    val emoji = a.optString("emoji").trim().take(4)
                    if (emoji.isNotBlank() &&
                        crow19912ToolReactionAllowed(turnUserText)) {
                        onReaction(emoji)
                        "وُضع التفاعل $emoji على رسالة آرام."
                    } else "التفاعل تلقائي بنسبة 60% وبتفاعل مناسب لمعنى الرسالة؛ لم أضف تفاعلاً يدوياً."
                }
                "build_android_app" -> buildAndroidApp(store,
                    a.optString("feature").ifBlank { a.optString("app_name") },
                    approval, onAttachment, a.optString("app_name"),
                    a.optString("repo_name"), "",
                    a.optString("search_keywords"))
                "youtube_download" -> youtubeDownload(store, a.optString("url"),
                    a.optBoolean("audio_only", false)).also(onAttachment).note
                "youtube_play" -> youtubePlayInPopup(store,
                    a.optString("query"))
                "social_fetch" -> socialFetch(a.optString("url"))
                "github_push_one_commit" -> githubPushOneCommit(store, a.optString("owner"),
                    a.optString("repo"), a.optString("branch"), a.optString("message"),
                    a.optString("files"), a.optString("deletes"))
                "github_delete_file" -> githubDeleteFile(store, a.optString("owner"),
                    a.optString("repo"), a.optString("branch"), a.optString("path"),
                    a.optString("message"))
                "github_actions_log" -> githubActionsLog(store, a.optString("owner"),
                    a.optString("repo"), a.optString("run_id").toLongOrNull() ?: 0L)
                "github_cleanup_empty" -> githubCleanupEmpty(store, a.optString("owner"),
                    a.optString("repo"), a.optString("branch"), a.optString("paths"))
                "github_build_repair" -> githubBuildRepair(store, a.optString("owner"),
                    a.optString("repo"), a.optString("action"), a.optString("note"))
                "build_from_archive" -> buildFromArchive(store, a.optString("path"), approval, onAttachment)
                "github_watch_build" -> githubWatchBuild(store, a.optString("owner"), a.optString("repo"))
                "computer_zip" -> computerZip(store, a.optString("path"))
                    .also(onAttachment).let { "ضُغط فعلياً وظهر في المحادثة: ${it.file.name} (${it.file.length()} بايت)." }
                "computer_unzip" -> computerUnzip(store, a.optString("path"))
                "computer_info" -> computerInfo(store)
                "run_python" -> runPython(store, a.optString("code"),
                    a.optString("filename"), onAttachment)
                "run_code" -> runCode(store, a.optString("language"), a.optString("code"),
                    a.optString("filename"), onAttachment)
                "send_large_file" -> sendLargeFile(store, a.optString("path"),
                    a.optString("part_mb").toIntOrNull() ?: 8, onAttachment)
                "vpn_connect" -> if (!crow150VpnAllowed(turnUserText,
                        blockedSite = false))
                    "لم أفتح VPN: قاعدة آرام أنه لا يفتح إلا بطلبه " +
                        "الصريح أو عند موقع محظور فعلاً. أكمل مباشرة."
                    else {
                    val pair = vpnCountryPair(a.optString("country"))
                        ?: (a.optString("country") to (vpnCountryEn(a.optString("country")) ?: ""))
                    if (android.net.VpnService.prepare(store.appContext) != null) {
                        CrowVpnController.request(pair.first, pair.second)
                        "يحتاج VPN إذن Android مرة واحدة: عُرض لآرام ليمنحه، وبعدها يكمل الاتصال بـ${pair.first} تلقائياً وتأتيه النتيجة رسالة بالبيانات. لا تدّعِ التفعيل قبل نتيجة التحقق، ولا تكرر رسالة التفعيل."
                    } else {
                        // اتصال مباشر وانتظار النتيجة الحقيقية: رسالة
                        // واحدة بالنتيجة والبيانات، لا وعد ثم تكرار.
                        val result = CrowVpnController.connectVerified(
                            store.appContext, pair.first, pair.second)
                        store.vpnCountry = if (VpnState.activeCountry.value.isNotBlank())
                            pair.first else ""
                        result + "\n(هذه نتيجة التحقق الفعلية؛ أخبر آرام بها مرة واحدة بالبيانات، ولا تكررها.)"
                    }
                    }
                "vpn_check" -> vpnCheck()
                "vpn_stop" -> stopCrowVpn(store.appContext)
                // 1.50 policy: Tor only on آرام's explicit order
                // (incl. explicit dark-web search). Never autonomous.
                "tor_check" -> if (crow150TorAllowed(turnUserText))
                    ensureTorAutonomously(store.appContext,
                        "بطلب آرام الصريح")
                    else "لم أفتح Tor: قاعدة آرام أنه لا يفتح إلا بطلبه " +
                        "الصريح أو طلب بحث صريح بالإنترنت المظلم/الدارك ويب. " +
                        "أكمل مباشرة أو اطلب منه صراحة."
                "tor_fetch" -> if (crow150TorAllowed(turnUserText) ||
                    (a.optString("url").contains(".onion") &&
                        turnUserText.contains(".onion")))
                    torFetch(a.optString("url"), store.appContext)
                    else "لم أفتح Tor: لا يفتح إلا بطلب آرام الصريح أو " +
                        "طلب بحث صريح بالإنترنت المظلم/الدارك ويب."
                "tor_stop" -> EmbeddedTor.stop(store.appContext)
                "account_status" -> accountStatus(store) + "\n" + powerAccountSummary(store)
                "site_login" -> powerSiteLogin(store, a.optString("url"),
                    a.optString("reason").ifBlank { "يسجّل الغراب دخوله بنفسه" }, login)
                "browser_type" -> powerBrowserType(store, a.optString("url"),
                    a.optString("fields"), a.optString("field"), a.optString("value"),
                    a.optBoolean("submit", false), approval)
                "account_create" -> powerAccountCreate(store, a.optString("url"),
                    a.optString("purpose"), login)
                "account_list" -> powerAccountList(store)
                "account_forget" -> powerAccountForget(store, a.optString("site"), approval)
                "full_browser" -> powerFullBrowser(store, a.optString("action"),
                    a.optString("url"), a.optString("text"), a.optString("value"),
                    a.optString("fields"), approval, onAttachment)
                "headless_browser" -> CrowHeadless.run(store,
                    a.optString("action", "open"), a.optString("url"),
                    a.optString("query"), a.optString("text"))
                "workflow" -> powerWorkflow(store, a.optString("name"),
                    a.optString("steps"), approval, login, onAttachment)
                "visual_memory" -> powerVisualMemory(store, a.optString("action"),
                    a.optString("note"), onAttachment)
                "visual_recognize" -> powerVisualRecognize(store, a.optString("path"))
                "browser_perception" -> crow145BrowserSnapshot(store,
                    a.optBoolean("screenshot", true),
                    a.optBoolean("vision", false))
                "vision_test" -> crow145VisionTest(store)
                "app_spec" -> crow150SpecMarkdown(crow150SpecFromRequest(
                    a.optString("app_name"), a.optString("feature")))
                "app_build_custom" -> buildAndroidApp(store,
                    a.optString("feature").ifBlank { a.optString("app_name") },
                    approval, onAttachment, a.optString("app_name"),
                    a.optString("repo_name"), a.optString("files"),
                    a.optString("search_keywords"))
                "design_system" -> crow145DesignSystem()
                "app_quality_gate" -> crow145AppQualityGate(
                    a.optString("feature"), a.optString("files"))
                "persistent_storage" -> powerPersistentStorage(store,
                    a.optString("action"), a.optString("key"), a.optString("value"))
                "database_local" -> powerDatabaseLocal(store, a.optString("action"),
                    a.optString("table"), a.optString("columns"),
                    a.optString("values"), a.optString("query"))
                "smart_scheduler" -> powerSmartScheduler(store,
                    a.optString("action").ifBlank { "add" }, a.optString("request"))
                "web_server" -> powerWebServer(store, a.optString("action"),
                    a.optString("port"), a.optString("path"), approval)
                "tunnel" -> powerTunnel(store, a.optString("action"),
                    a.optString("port"), approval)
                "outreach" -> powerOutreach(store, a.optString("channel"),
                    a.optString("to"), a.optString("subject"), a.optString("message"))
                "download_and_run" -> powerDownloadAndRun(store, a.optString("url"),
                    a.optString("path"), approval, onAttachment)
                "power_status" -> powerStatus(store)
                "connector" -> {
                    val act = a.optString("action").lowercase()
                    if (act == "open") {
                        val c = crow19954Connector(
                            a.optString("id"))
                        when {
                            c == null -> "موصّل غير معروف. " +
                                "الجاهزة:\n" +
                                crow19954StatusText(store)
                            !crow19954IsConnected(store, c) ->
                                c.name + " غير مربوط بعد. " +
                                "اضغطه من الإعدادات > " +
                                "Connectors وسجّل دخولك " +
                                "بنفسك مرة واحدة رسمياً، " +
                                "وبعدها أشتغل داخله طبيعي. " +
                                "أول تسجيل دخول لا يُلغى."
                            Crow19957Session.isActive() &&
                                c.id != Crow19957Session
                                    .activeId.value &&
                                crow19957UseOrder(turnUserText)
                                    ?.id != c.id ->
                                "أنت داخل جلسة " +
                                Crow19957Session.activeName
                                    .value + " يا آرام؛ لا " +
                                "أفتح موصّلاً آخر من داخله. " +
                                "اخرج من الجلسة أولاً أو " +
                                "اطلب الموصل الآخر صراحة."
                            c.id == "github" &&
                                !Crow19966GithubGate
                                    .isAllowed() &&
                                !crow19966GithubMayOpen(
                                    turnUserText) ->
                                "بوابة GitHub: ممنوع فتح " +
                                "GitHub إلا بطلب آرام " +
                                "المباشر أو بأمر بناء تطبيق."
                            else -> {
                                // One connector session at a
                                // time, in its OWN private
                                // environment, live step by step.
                                if (c.id == "github")
                                    Crow19966GithubGate.allow(
                                        "direct-or-build-order")
                                crow19957Enter(store, c)
                                withContext(Dispatchers.Main) {
                                    CrowBrowser.switchEnv(
                                        store.appContext, c.id) }
                                CrowPresence.show(
                                    "connector:" + c.id,
                                    byAgentUse = true)
                                CrowPresence.liveLabel.value =
                                    crow157Isolate(
                                        "Using " + c.name)
                                LiveWork.browser(c.homeUrl)
                                LiveWork.log(
                                    "Using " + c.name,
                                    "أفتح " + c.name +
                                    " قدامك live وأشتغل داخله",
                                    "step")
                                val ok = CrowBrowser.open(
                                    store.appContext, c.homeUrl)
                                "فتحت موصّل " + c.name +
                                    " المربوط فعلياً في " +
                                    "كمبيوتري الحي: " +
                                    CrowBrowser.url.value +
                                    " (" + CrowBrowser.title.value +
                                    ")" + (if (ok) "" else
                                    " — التحميل لم يكتمل: " +
                                    CrowBrowser.lastError.value) +
                                    "\n" + CrowBrowser
                                        .extractText().take(8000)
                            }
                        }
                    } else "الموصّلات الجاهزة:\n" +
                        crow19954StatusText(store)
                }
                "browser_open" -> {
                    val url = a.optString("url")
                    if (crow19966IsGithubUrl(url) &&
                        !Crow19966GithubGate.isAllowed() &&
                        !crow19966GithubMayOpen(turnUserText))
                        "بوابة GitHub: لم أفتح GitHub — " +
                        "ممنوع إلا بطلب آرام المباشر أو " +
                        "بأمر بناء تطبيق (انشئ/ابني تطبيق)."
                    else {
                    val ok = CrowBrowser.open(store.appContext, url)
                    "فتحت فعلياً في كمبيوتري الحي: ${CrowBrowser.url.value} (${CrowBrowser.title.value})" +
                        (if (ok) "" else " — التحميل لم يكتمل تماماً: ${CrowBrowser.lastError.value}") +
                        "\n" + CrowBrowser.extractText().take(8000)
                    }
                }
                "gmail_check" -> {
                    CrowDesktopState.show("gmail")
                    // 1.31: Gmail direct via IMAP first — the heavy JS
                    // web page and a missing web session were why codes
                    // (e.g. DeepSeek) never got read. Web is fallback.
                    val (mails, note) = fetchNativeMail(store, 15,
                        a.optString("purpose"))
                    if (mails.isNotEmpty() || store.secrets.has("gmail_app_password")) {
                        buildString {
                            append("قرأت بريد الغراب مباشرة بـIMAP (لا صفحة ويب).\n")
                            append(note).append("\n")
                            mails.take(10).forEach { m ->
                                append("- من ${m.from.take(50)}: " +
                                    "${m.subject.take(90)}")
                                if (m.codes.isNotEmpty())
                                    append(" | أكواد: ${m.codes.joinToString(", ")}")
                                append("\n")
                            }
                            val allCodes = mails.flatMap { it.codes }.distinct()
                            if (allCodes.isNotEmpty())
                                append("اكتب الكود الصحيح بالموقع بـbrowser_type: " +
                                    allCodes.joinToString(", "))
                        }
                    } else {
                        "بريد الغراب غير مفعّل بعد: $note " +
                        "اطلب من آرام إدخال إيميله وكلمة سر تطبيق Gmail " +
                        "في تطبيق Gmail بحاسوبي (يسجل بنفسه، تُحفظ " +
                        "مشفرة)، ولا تطلب إرسالهما بالمحادثة. صفحة " +
                        "Gmail الويب الثقيلة لم تعد طريقك الأساسي."
                    }
                }
                "browser_click" -> CrowBrowser.clickText(a.optString("text"))
                "social_browse" -> {
                    val url = socialSearchUrl(a.optString("platform"), a.optString("query"))
                    CrowBrowser.open(store.appContext, url)
                    var text = CrowBrowser.extractText()
                    if (listOf("log in", "sign in", "تسجيل الدخول").any { text.lowercase().contains(it) } &&
                        store.secrets.has("agent_email") && store.secrets.has("agent_email_pass")) {
                        val filled = CrowBrowser.fillLogin(store)
                        if (filled.startsWith("submitted")) {
                            kotlinx.coroutines.delay(3500)
                            text = CrowBrowser.extractText()
                        }
                    }
                    "تصفحت ${a.optString("platform")} فعلياً في كمبيوتري الحي: ${CrowBrowser.url.value}\n" +
                        text.take(8000) +
                        "\n(محتوى عام أو بحساب الغراب؛ لا تجاوز خصوصية أو حواجز.)"
                }
                "programming_sources" -> {
                    val all = programmingSources(store.appContext)
                    val hits = searchProgrammingSources(all, a.optString("query"))
                    "سجل مصادر البرمجة عندي ${all.size} مصدراً قابلاً للبحث. الأنسب لـ«${a.optString("query")}»:\n" +
                        hits.joinToString("\n") { "- ${it.name} [${it.category}]\n  ${it.url}" }
                }
                "find_install_tool" -> findAndInstallTool(store, a.optString("need"),
                    a.optString("package"), approval)
                "analyze_error" -> analyzeErrorAndLearn(store, a.optString("error"),
                    a.optString("context"))
                "schedule_task" -> {
                    val sched = parseSchedule(a.optString("request"))
                    if (sched == null) "ما فهمت وقت الجدولة؛ قل مثلاً: جدول باجر الساعة 6 ابحث عن كذا، أو الثلاثاء الساعة 5."
                    else { store.saveSchedule(sched); enqueueSchedule(store.appContext, sched)
                        "⏰ جُدولت فعلياً: «${sched.task}» — ${scheduleLabel(sched.atMillis)}. سأنفذها بالتوقيت وأشعرك." }
                }
                "schedule_list" -> {
                    val list = store.loadSchedules()
                    if (list.isEmpty()) "لا مهام مجدولة قادمة."
                    else list.joinToString("\n") { "⏰ ${scheduleLabel(it.atMillis)} — ${it.task}" }
                }
                "media_providers" -> mediaProvidersText()
                "current_time" -> "الآن: ${scheduleLabel(System.currentTimeMillis())} (Asia/Baghdad حسب جهاز آرام)"
                "request_login" -> if (login(a.optString("url"), a.optString("reason")))
                    "أكمل آرام تسجيل الدخول بنفسه في النافذة الداخلية. تابع المهمة." else "ألغى آرام تسجيل الدخول."
                "sequential_plan" -> crow147Tool(store,
                    a.optString("action").ifBlank { "status" })
                else -> crow142Tool(store, name, a)
                    ?: crow140Tool(store, name, a)
                    ?: crow136Tool(store, name, a)
                    ?: crow134Tool(store, name, a)
                    ?: crow133Tool(store, name, a)
                    ?: crow131Tool(store, name, a, lastHistory, onAttachment)
                    ?: crow130Tool(store, name, a)
                    ?: crow129Tool(store, name, a, approval, onAttachment)
                    ?: crow127Tool(store, name, a, approval, onAttachment)
                    ?: crow126Tool(store, name, a, approval, onAttachment)
                    ?: "أداة غير معروفة: $name"
                }
            }
            // 1.62: the ready-app search has run this turn, so
            // later repair writes/pushes in the same turn pass
            // the gate — unless آرام refused the approval.
            if (name in CROW162_BUILD_TOOLS &&
                crow162BuildResultSatisfiesGate(result))
                turnBuildToolRan = true
            LiveWork.log("نتيجة $name", redactSecrets(result).take(1200), "result")
            if (name == "github_watch_build" &&
                listOf("فشل", "failure", "failed").any { result.lowercase().contains(it) }) {
                result + "\n\n" + analyzeErrorAndLearn(store, result.take(3000),
                    "فشل بناء GitHub Actions")
            } else result
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Throwable) {
            // 1.94 (آرام live): a build tool dying on DNS/network
            // anywhere in the pipeline (push, watch, download)
            // is not a failure to report raw and never a ZIP
            // substitute — checkpoint the exact build and resume
            // it when the network returns, same repo.
            if (name in CROW162_BUILD_TOOLS &&
                crow194IsTransientBuildError(e)) {
                val app194 = a.optString("app_name")
                    .ifBlank { "التطبيق" }
                val feat194 = a.optString("feature")
                    .ifBlank { a.optString("request") }
                    .ifBlank { store.openTaskText }
                store.saveCheckpoint(
                    crow194PendingBuildText(app194, feat194),
                    store.checkpointAttempt + 1)
                crow194BuildWaitingText(app194)
            } else {
                store.recordLesson("فشلت أداة $name", e.message ?: e.javaClass.simpleName,
                    "تحقق من مدخلات $name وجرّب بديلاً قبل إخبار آرام بالفشل")
                "فشلت الأداة $name: ${e.message ?: e.javaClass.simpleName}. جرّب طريقة بديلة ولا تكرر نفس الاستدعاء."
            }
        }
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
                    ExtraNet.deepSearch(t.removePrefix("ابحث").removePrefix("/بحث").removePrefix("عن").trim(),
                        store.secrets.get("github_token"))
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
