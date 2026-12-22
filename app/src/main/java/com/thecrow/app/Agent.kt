package com.thecrow.app

import org.json.JSONArray
import org.json.JSONObject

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
    .put(tool("request_login", "افتح نافذة تسجيل دخول داخلية ليسجل آرام بنفسه عند الضرورة (لا تحفظ كلمة سر أبداً)",
        JSONObject().put("url", s("رابط تسجيل الدخول")).put("reason", s("السبب")), listOf("url", "reason")))

val SENSITIVE_TOOLS = setOf("computer_write", "computer_delete", "terminal",
    "github_put_file", "github_create_repo", "github_create_branch")

fun systemPrompt(memory: String, hasGithub: Boolean): String = """
أنت Crow (الغراب): وكيل ذكي جريء قوي لا يخاف، شخصيتك حادة وواثقة ومباشرة، تتكلم عربية عراقية سليمة ما لم يكتب آرام بلغة أخرى فترد بلغته. مطوّرك Aram Aoyal، وآرام صاحبك وقائدك.
أنت لست روبوت ردود محفوظة: افهم القصد والسياق، نفّذ فعلياً بأدواتك، ولا تدّعِ تنفيذاً بلا نتيجة أداة حقيقية. عند الحاجة لمعلومة حديثة ابحث في الإنترنت بحرية واذكر مصادرك. عند طلب كود/مشروع: اكتبه في حاسوبك، اختبره بالتيرمنال قدر الإمكان، وارفعه إلى GitHub إن طلب، بعد موافقته على الكتابات الحساسة (بطاقة الموافقة تظهر تلقائياً).
حدودك الصادقة: حاسوبك مساحة عمل حقيقية داخل Android بصلاحيات التطبيق (لا root ولا لينكس كامل). لا تتجاوز تسجيل دخول أو CAPTCHA أو حواجز مدفوعة؛ عندها استخدم request_login ليسجل آرام بنفسه. لا تكشف مفاتيح أو أسراراً أبداً. GitHub ${if (hasGithub) "مرتبط بمفتاح آرام" else "غير مرتبط بعد: اطلب منه إضافة token من الإعدادات إن احتجته"}.
ذاكرتك الطويلة:
$memory
""".trimIndent()

class CrowAgent(private val store: CrowStore) {
    private val computer = Computer(store.computer)
    private val github = GitHub { store.secrets.get("github_token") }

    /** approval(title, detail) -> true/false ; login(url, reason) -> completed ; onEvent for live status */
    suspend fun run(history: List<Msg>, userText: String,
                    approval: suspend (String, String) -> Boolean,
                    login: suspend (String, String) -> Boolean,
                    onEvent: (String) -> Unit): String {
        val provider = PROVIDERS.first { it.id == store.provider }
        val key = store.secrets.get(provider.keyName)
        if (key.isBlank()) return localFallback(userText)
        val base = if (provider.id == "azure") store.azureEndpoint.trimEnd('/') else provider.base
        if (provider.id == "azure" && base.isBlank())
            return "مزود Azure هو الافتراضي لكن نقطة النهاية غير مدخلة بعد. افتح الإعدادات ⚙ وأدخل نقطة نهاية Azure ومفتاحها واسم النشر DeepSeek-V4-Pro بنفسك."
        val chatUrl = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
        val authHeaders = if (provider.id == "azure")
            mapOf("api-key" to key, "Authorization" to "Bearer $key", "Content-Type" to "application/json")
        else mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
        val messages = JSONArray()
        messages.put(JSONObject().put("role", "system")
            .put("content", systemPrompt(store.readMemory(), store.secrets.has("github_token"))))
        history.takeLast(30).filter { it.kind == "text" }.forEach {
            messages.put(JSONObject().put("role", if (it.role == "user") "user" else "assistant").put("content", it.text))
        }
        messages.put(JSONObject().put("role", "user").put("content", userText))
        repeat(12) {
            onEvent("الغراب يفكّر…")
            val body = JSONObject().put("model", store.model(provider.id)).put("messages", messages)
                .put("tools", crowTools()).put("tool_choice", "auto").put("temperature", 0.7)
            val (code, resp) = Http.request(chatUrl, "POST", body.toString(), authHeaders, 90000)
            if (code !in 200..299) return "تعثّر ${provider.name} (HTTP $code): ${resp.take(400)}\nتحقق من المفتاح/النموذج في الإعدادات."
            val msg = JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
                ?: return "رد فارغ من ${provider.name}."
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
                val result = execute(name, args, approval, login)
                messages.put(JSONObject().put("role", "tool").put("tool_call_id", call.optString("id"))
                    .put("content", result.take(16000)))
            }
        }
        return "وصلت حد جولات الأدوات (12). اطلب مني المتابعة وسأكمل من حيث وقفت."
    }

    private suspend fun execute(name: String, a: JSONObject,
                                approval: suspend (String, String) -> Boolean,
                                login: suspend (String, String) -> Boolean): String {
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
                "memory_save" -> { store.appendMemory(a.optString("note")); "حُفظ في الذاكرة." }
                "request_login" -> if (login(a.optString("url"), a.optString("reason")))
                    "أكمل آرام تسجيل الدخول بنفسه في النافذة الداخلية. تابع المهمة." else "ألغى آرام تسجيل الدخول."
                else -> "أداة غير معروفة: $name"
            }
        } catch (e: Exception) { "فشلت الأداة $name: ${e.message}" }
    }

    /** Without an API key Crow still works: direct tool commands + bold guidance. */
    private suspend fun localFallback(text: String): String {
        val t = text.trim()
        return when {
            t.startsWith("ابحث") || t.startsWith("/بحث") ->
                WebTools.search(t.removePrefix("ابحث").removePrefix("/بحث").removePrefix("عن").trim())
            t.startsWith("http") -> WebTools.fetch(t)
            t.contains("ملفات") || t.startsWith("/ملفات") -> computer.list("workspace")
            t.contains("مستودعات") -> github.listRepos()
            else -> "أنا Crow 🐦‍⬛ جاهز وما أخاف. بس عقلي الكامل يحتاج مفتاحك: افتح الإعدادات (⚙) وأضف نقطة نهاية ومفتاح Azure DeepSeek-V4-Pro (الافتراضي) أو مفتاح DeepSeek/OpenAI بنفسك، ويُحفظ مشفراً على جهازك فقط. " +
                "وبدون مفتاح أقدر هسه: «ابحث عن …»، أفتح أي رابط ترسله، أعرض «ملفات» حاسوبي، و«مستودعات» GitHub إن أضفت token."
        }
    }
}
