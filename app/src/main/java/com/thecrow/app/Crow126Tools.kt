package com.thecrow.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * أدوات 1.26 الحقيقية للغراب. كل أداة تنفّذ فعلاً بما هو موجود في التطبيق
 * (Rhino، WebView الحي، لينكس proot، ML Kit، REST بتوكنات آرام المشفرة)
 * أو تقول حدّها بصراحة وتشرح خطوة آرام الدقيقة. لا أسرار تُكشف أبداً،
 * لا كابتشا/أرقام وهمية/إيميل مؤقت/بطاقات/Metasploit، والأمن مصرّح/دفاعي فقط.
 *
 * دمج الأب: أضف crow126ToolDefs() إلى قائمة الأدوات، وادمج
 * CROW126_SENSITIVE في SENSITIVE_TOOLS، وجرّب crow126Tool(...) قبل
 * الـwhen الرئيسي (يعيد null لغير أدواته). الأدوات المستثناة من
 * CROW126_SENSITIVE (linux_pkg/github_pr/social_api/auto_run/
 * docker_container/install_desktop_app) تطلب الموافقة بنفسها بتفاصيل
 * دقيقة قبل الفعل الحساس، فلا بطاقتا موافقة لفعل واحد.
 */
val CROW126_SENSITIVE: Set<String> = setOf(
    "gmail_api", "real_browser", "screen_vision", "device_fs",
    "night_mode", "silent_dev", "run_js", "js_engine", "python_pkg"
)

private fun c126S(desc: String) = JSONObject().put("type", "string").put("description", desc)
private fun c126N(desc: String) = JSONObject().put("type", "number").put("description", desc)
private fun c126B(desc: String) = JSONObject().put("type", "boolean").put("description", desc)
private fun c126Tool(name: String, desc: String, props: JSONObject,
                     required: List<String> = emptyList()): JSONObject =
    JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", name).put("description", desc)
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", props).put("required", JSONArray(required))))

fun crow126ToolDefs(): JSONArray {
    val all = JSONArray()
    all.put(c126Tool("gmail_api",
        "بريد الغراب الحقيقي عبر IMAP (imap.gmail.com:993) بكلمة سر تطبيق يضعها آرام بالإعدادات: status/list/search/codes لاستخراج أكواد وروابط التأكيد. غياب كلمة سر التطبيق = شرح خطوة الإعداد، لا ادعاء قراءة (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("status/list/search/codes"))
            .put("query", c126S("نص البحث عند search")).put("limit", c126N("عدد الرسائل (افتراضي 10)")),
        listOf("action")))
    all.put(c126Tool("run_js",
        "شغّل JavaScript حقيقياً بمحرك Rhino داخل التطبيق مع console.log ملتقط ومهلة قاطعة (يحتاج موافقة آرام)",
        JSONObject().put("code", c126S("كود JavaScript")).put("timeout_sec", c126N("المهلة بالثواني (افتراضي 10، أقصى 60)")),
        listOf("code")))
    all.put(c126Tool("js_engine", "اسم بديل لـrun_js: محرك JavaScript (Rhino) الحقيقي نفسه (يحتاج موافقة آرام)",
        JSONObject().put("code", c126S("كود JavaScript")).put("timeout_sec", c126N("المهلة بالثواني")),
        listOf("code")))
    all.put(c126Tool("real_browser",
        "المتصفح الحقيقي الحي (WebView الغراب): open/click/type/text/screenshot/elements/back/info. اللقطة صورة حقيقية من الـWebView تُرسل بالمرفقات إن كان مرسوماً (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("open/click/type/text/screenshot/elements/back/info"))
            .put("url", c126S("الرابط عند open")).put("text", c126S("نص الزر عند click أو النص المكتوب عند type"))
            .put("selector", c126S("محدد CSS للحقل عند type (اختياري)"))
            .put("submit", c126B("إرسال النموذج بعد الكتابة")),
        listOf("action")))
    all.put(c126Tool("screen_vision",
        "رؤية عناصر الصفحة الحالية فعلاً من DOM: أزرار/حقول/روابط بنصوصها وإحداثياتها النسبية، وضغط بالاسم أو بالإحداثيات، وكتابة بحقل (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("elements/click_text/click_xy/type"))
            .put("text", c126S("نص العنصر أو النص المكتوب"))
            .put("x", c126N("إحداثي أفقي نسبي 0..1")).put("y", c126N("إحداثي عمودي نسبي 0..1"))
            .put("selector", c126S("محدد CSS اختياري للكتابة"))))
    all.put(c126Tool("linux_pkg",
        "تثبيت حزم حقيقي داخل لينكس الغراب: pip/npm/gem/cargo/apk، يتحقق من توفر المدير أولاً ويثبّت فعلياً بمهلة طويلة بعد موافقة آرام",
        JSONObject().put("manager", c126S("pip/npm/gem/cargo/apk"))
            .put("packages", c126S("أسماء الحزم مفصولة بمسافات")),
        listOf("manager", "packages")))
    all.put(c126Tool("adb_device",
        "حالة ADB بصدق: لا تحكم بجهاز آرام دون إعداد مطوّر/إقران لاسلكي يفعله هو؛ يعرض تعليمات الإقران خطوة بخطوة ويفحص adb داخل لينكس إن وُجد",
        JSONObject().put("action", c126S("status/instructions/check"))))
    all.put(c126Tool("docker_container",
        "بيئات معزولة حقيقية بمجلدات proot منفصلة (HOME ومجلد عمل منفصلان): create/list/run/remove. Docker الحقيقي مستحيل داخل proot ويُقال ذلك صراحة. run يحتاج موافقة آرام",
        JSONObject().put("action", c126S("create/list/run/remove"))
            .put("name", c126S("اسم البيئة [a-z0-9_-]")).put("command", c126S("الأمر عند run")),
        listOf("action")))
    all.put(c126Tool("vector_search",
        "بحث دلالي محلي تقريبي (TF-IDF حقيقي، لا تضمينات عصبية) في ملفات workspace والذاكرة: index/search/status، والفهرس محفوظ JSON",
        JSONObject().put("action", c126S("index/search/status")).put("query", c126S("سؤال البحث")),
        listOf("action")))
    all.put(c126Tool("notify", "إشعار هاتف حقيقي لآرام عبر نظام إشعارات الغراب",
        JSONObject().put("text", c126S("نص الإشعار")).put("title", c126S("عنوان اختياري")),
        listOf("text")))
    all.put(c126Tool("github_pr",
        "GitHub REST الحقيقي بتوكن آرام المشفر: list_prs/create_pr/merge_pr/list_issues/create_issue/list_branches. الإنشاء والدمج بموافقة آرام، والتوكن لا يُكشف أبداً",
        JSONObject().put("action", c126S("list_prs/create_pr/merge_pr/list_issues/create_issue/list_branches"))
            .put("repo", c126S("owner/name")).put("title", c126S("عنوان PR/issue"))
            .put("body", c126S("النص")).put("head", c126S("فرع المصدر عند create_pr"))
            .put("base", c126S("فرع الهدف (افتراضي main)")).put("number", c126N("رقم PR عند merge_pr")),
        listOf("action", "repo")))
    all.put(c126Tool("social_api",
        "منصات بتوكنات آرام المشفرة فقط: Telegram Bot API وX وWhatsApp Cloud. غياب التوكن = خطوة الإعداد الدقيقة، لا ادعاء. الإرسال بموافقة آرام",
        JSONObject().put("platform", c126S("telegram/x/whatsapp"))
            .put("action", c126S("status/send/me"))
            .put("to", c126S("chat_id تيليغرام أو رقم واتساب الدولي"))
            .put("text", c126S("نص الرسالة/المنشور")),
        listOf("platform", "action")))
    all.put(c126Tool("auto_run",
        "تشغيل كود Python/JavaScript/Shell فعلياً بحدود آمنة (مهلة، حظر أوامر مدمرة): بصلاحية دائمة إن فعّل آرام «الموافقة دائماً» وإلا بموافقته",
        JSONObject().put("language", c126S("python/javascript/shell"))
            .put("code", c126S("الكود")).put("linux", c126B("shell داخل لينكس proot بدل تيرمنال التطبيق"))
            .put("timeout_sec", c126N("مهلة JavaScript بالثواني")),
        listOf("language", "code")))
    all.put(c126Tool("device_fs",
        "ملفات جهاز آرام عبر SAF فقط ضمن مجلد منحه هو بنفسه (device_tree_uri): list/read. دون منح يشرح خطوة المنح ولا يصل لشيء (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("status/list/read"))
            .put("path", c126S("مسار نسبي داخل المجلد الممنوح (أسماء مفصولة بـ/)"))))
    all.put(c126Tool("night_mode",
        "وضع ليلي صامت: يحفظ مهمة ليلية بملف ويجدولها بـWorkManager فعلاً، والنتيجة تصل بإشعار والمحادثة (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("schedule/list"))
            .put("task", c126S("المهمة الليلية")).put("delay_minutes", c126N("بعد كم دقيقة (افتراضي: الليلة 23:00)"))))
    all.put(c126Tool("ocr_read",
        "قراءة نص صورة حقيقية بـML Kit OCR الموجود بالمشروع (لاتيني أساساً؛ العربي محدود ويُقال ذلك)",
        JSONObject().put("path", c126S("مسار الصورة داخل كمبيوتر الغراب")),
        listOf("path")))
    all.put(c126Tool("install_desktop_app",
        "بحث وتثبيت تطبيق/أداة متوافقة فعلاً (PyPI بعجلة نقية مع تحقق SHA-256، أو npm، أو apk بلينكس) بموافقة آرام عند كود خارجي، وتسجيلها بسجل سطح المكتب لتظهر أيقونة. تطبيق سطح مكتب معروف يُفعَّل بسجل desktop-apps.json",
        JSONObject().put("name", c126S("اسم التطبيق/الحزمة (أي تطبيق ويب مثل Telegram Web)"))
            .put("url", c126S("رابط التطبيق الرسمي إن عرفته (اختياري)")),
        listOf("name")))
    all.put(c126Tool("screenshot",
        "التقاط سكرين حقيقي دقيق وإرساله صورة في المحادثة: chat (شاشة التطبيق الحالية كما يراها آرام)، browser (صفحة الويب الحالية)، desktop (سطح المكتب الحالي)",
        JSONObject().put("target", c126S("chat/browser/desktop (افتراضي chat)"))))
    all.put(c126Tool("uninstall_desktop_app",
        "حذف تطبيق ويب مثبّت على سطح مكتب الغراب بطلب آرام (يختفي أيقونته فوراً)",
        JSONObject().put("name", c126S("اسم التطبيق المثبّت")),
        listOf("name")))
    all.put(c126Tool("desktop_apps",
        "قائمة تطبيقات سطح مكتب الغراب الحالية والمثبتة وحالة كل واحد (مدمج/مثبت/مفعّل/مضبوط)",
        JSONObject()))
    all.put(c126Tool("sentiment",
        "تحليل نبرة نص عربي/عراقي محلياً بمعجم حقيقي (إيجابي/سلبي/غضب/تعب/استعجال) واقتراح أسلوب رد مناسب",
        JSONObject().put("text", c126S("النص المراد تحليله")), listOf("text")))
    all.put(c126Tool("predict_needs",
        "توقّع احتياجات آرام العملية من طلباته الأخيرة وذاكرة المحادثة الدائمة واقتراح خطوات تالية ملموسة بأدواتك",
        JSONObject()))
    all.put(c126Tool("file_understand",
        "فهم أي ملف بمسار دون فتح يدوي: نوع حقيقي من البايتات، حجم، SHA-256، نص مستخرج، بنية ZIP/APK، صفحات PDF مع OCR أول صفحة، أبعاد صورة",
        JSONObject().put("path", c126S("مسار الملف داخل كمبيوتر الغراب"))
            .put("ocr", c126B("OCR للصورة أيضاً")),
        listOf("path")))
    all.put(c126Tool("long_context",
        "سياق طويل من ذاكرة المحادثة الدائمة دون تقطيع: أول/آخر رسالة، المدى الزمني، المواضيع المتكررة، وبحث محدد إن أُعطي query",
        JSONObject().put("query", c126S("موضوع محدد لاسترجاعه (اختياري)"))))
    all.put(c126Tool("multitask_status",
        "حالة العمل المتوازي الحالية بصدق من سطح العمل الحي: ما يجري الآن، آخر الخطوات، المتصفح/لينكس، المهام المجدولة ونقطة الاستئناف",
        JSONObject()))
    all.put(c126Tool("python_pkg",
        "تثبيت حزمة Python نقية من PyPI بنفسك إلى site-packages قابلة للكتابة داخل كمبيوتر الغراب (تحقق SHA-256 من PyPI واختبار استيراد فعلي؛ بموافقة آرام)",
        JSONObject().put("package", c126S("اسم الحزمة على PyPI"))
            .put("import_name", c126S("اسم الاستيراد إن اختلف (اختياري)")),
        listOf("package")))
    all.put(c126Tool("doc_reader",
        "قارئ مستندات كامل: PDF (كل الصفحات OCR حتى max_pages)، EPUB وWord ‏docx (استخراج نص حقيقي من بنيتهما)، ونصوص عادية",
        JSONObject().put("path", c126S("مسار الملف داخل كمبيوتر الغراب"))
            .put("max_pages", c126N("أقصى صفحات PDF (افتراضي 20)")),
        listOf("path")))
    all.put(c126Tool("silent_dev",
        "تطوير صامت: يحفظ مهمة تطوير ويجدولها بـWorkManager لتنفَّذ دون إزعاج، والنتيجة بإشعار وملف (يحتاج موافقة آرام)",
        JSONObject().put("action", c126S("schedule/list"))
            .put("task", c126S("مهمة التطوير")).put("delay_minutes", c126N("بعد كم دقيقة (افتراضي 60)"))))
    return all
}

fun crow126PromptNote(): String =
    "\nأدوات 1.26 الحقيقية عندك واستعملها فعلاً لا وصفاً: gmail_api (IMAP حقيقي بكلمة سر تطبيق يضعها آرام " +
    "بالإعدادات بمفتاح gmail_app_password مع agent_email؛ دونها اشرح خطوة إنشائها ولا تدّعِ قراءة بريد)، " +
    "python_pkg (تثبيت حزم Python نقية من PyPI إلى site-packages قابلة للكتابة بتحقق SHA-256 واختبار استيراد؛ metasploit غير مدمج باتفاق آرام — أدوات أمن مصرّح/دفاعي فقط)، " +
    "run_js/js_engine (Rhino حقيقي بمهلة)، real_browser وscreen_vision (WebView الحي: عناصر DOM بإحداثيات " +
    "نسبية وضغط بالاسم/الإحداثيات وكتابة ولقطة صورة حقيقية)، linux_pkg (pip/npm/gem/cargo/apk داخل لينكس " +
    "بموافقة)، adb_device (حد صادق: لا تحكم بجهاز آرام دون إقران لاسلكي يفعله هو؛ أعطِ التعليمات)، " +
    "docker_container (بيئات proot معزولة المجلدات؛ Docker الحقيقي مستحيل داخل proot وقل ذلك)، " +
    "vector_search (TF-IDF محلي تقريبي صادق لا تضمينات عصبية)، notify (إشعار هاتف حقيقي)، github_pr " +
    "(REST بتوكن آرام المشفر؛ إنشاء/دمج بموافقته)، social_api (Telegram/X/WhatsApp بتوكنات آرام المشفرة " +
    "فقط؛ غيابها = خطوة الإعداد)، auto_run (Python/JS/Shell بحدود آمنة؛ دائم إن فعّل «الموافقة دائماً» وإلا " +
    "بموافقته)، device_fs (SAF ضمن مجلد منحه آرام فقط)، night_mode/silent_dev (جدولة WorkManager حقيقية " +
    "ونتيجة بإشعار)، ocr_read (ML Kit؛ اللاتيني قوي والعربي محدود)، install_desktop_app/uninstall_desktop_app/desktop_apps " +
    "(أي تطبيق يطلبه آرام — Telegram Web أو غيره — ثبّته فعلاً على سطح مكتبك فيظهر أيقونة ويعمل بمتصفحك الحي وتستعمله طبيعياً، واحذفه متى طلب؛ لا ترفض بحجة أن التطبيقات ثابتة من المطوّر أبداً)، sentiment (نبرة عربي/عراقي محلياً عدّل أسلوبك " +
    "بها)، predict_needs وlong_context (من ذاكرة المحادثة الدائمة وطلبات آرام الأخيرة، دون اختلاق)، " +
    "file_understand (نوع/بصمة/بنية/نص أي ملف)، multitask_status (حالة العمل الحي بصدق). " +
    "حدود لا تتجاوزها أبداً: لا تكشف أي سر/توكن/كلمة سر، لا كابتشا ولا أرقام وهمية ولا إيميل مؤقت ولا " +
    "بطاقات دفع ولا Metasploit، كابتشا/2FA تظهر لآرام ليحلّها بنفسه، الأمن مصرّح/دفاعي فقط، وروت الهاتف " +
    "وDocker الحقيقي مستحيلان داخل proot فاعرض البديل العامل وسمِّ الحد. لا ادعاء بلا نتيجة أداة حقيقية."

/** يعيد null إن لم يكن الاسم من أدوات 1.26، وإلا نتيجة التنفيذ الحقيقية. */
suspend fun crow126Tool(store: CrowStore, name: String, a: JSONObject,
                        approval: suspend (String, String) -> Boolean,
                        onAttachment: (CreatedMedia) -> Unit): String? {
    val known = setOf("gmail_api", "run_js", "js_engine", "real_browser", "linux_pkg",
        "screen_vision", "adb_device", "docker_container", "vector_search", "notify",
        "github_pr", "social_api", "auto_run", "device_fs", "night_mode", "ocr_read",
        "install_desktop_app", "desktop_apps", "sentiment", "predict_needs",
        "file_understand", "silent_dev", "long_context", "multitask_status", "doc_reader", "python_pkg", "uninstall_desktop_app", "screenshot")
    if (name !in known) return null
    return try {
        when (name) {
            "gmail_api" -> c126Gmail(store, a)
            "run_js", "js_engine" -> c126RunJs(a.optString("code"),
                a.optDouble("timeout_sec", 10.0).toInt())
            "real_browser" -> c126Browser(store, a, onAttachment)
            "screen_vision" -> c126ScreenVision(store, a)
            "linux_pkg" -> c126LinuxPkg(store, a, approval)
            "adb_device" -> c126Adb(store, a)
            "docker_container" -> c126Container(store, a, approval)
            "vector_search" -> c126Vector(store, a)
            "notify" -> c126Notify(store, a)
            "github_pr" -> c126Github(store, a, approval)
            "social_api" -> c126Social(store, a, approval)
            "auto_run" -> c126AutoRun(store, a, approval, onAttachment)
            "device_fs" -> c126DeviceFs(store, a)
            "night_mode" -> c126Night(store, a, silentDev = false)
            "silent_dev" -> c126Night(store, a, silentDev = true)
            "ocr_read" -> c126Ocr(store, a)
            "install_desktop_app" -> c126InstallApp(store, a, approval)
            "uninstall_desktop_app" -> c126UninstallWebApp(store, a)
            "screenshot" -> c126ScreenshotTool(store, a, onAttachment)
            "desktop_apps" -> c126DesktopApps(store)
            "sentiment" -> c126Sentiment(a.optString("text"))
            "predict_needs" -> c126Predict(store)
            "file_understand" -> c126FileUnderstand(store, a)
            "long_context" -> c126LongContext(store, a)
            "multitask_status" -> c126Multitask(store)
            "doc_reader" -> c126DocReader(store, a)
            "python_pkg" -> c126PythonPkg(store, a)
            else -> null
        }
    } catch (e: Throwable) {
        "تعذّر تنفيذ $name: ${e.message ?: e.javaClass.simpleName}. لم أدّعِ نجاحاً؛ جرّب صياغة/مدخلات أخرى أو أرسل لقطة الخطأ."
    }
}

// ---------- مساعدات مشتركة ----------
private fun c126Resolve(store: CrowStore, path: String): File? {
    val clean = path.trim().removePrefix("crow://computer/").removePrefix("/")
    if (clean.isBlank()) return null
    val f = if (clean.startsWith(store.computer.absolutePath)) File(clean)
        else File(store.computer, clean)
    val canon = try { f.canonicalFile } catch (e: Throwable) { return null }
    val root = store.computer.canonicalFile
    return if (canon.path == root.path || canon.path.startsWith(root.path + "/")) canon else null
}

private fun c126Sha256(f: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { s ->
        val buf = ByteArray(64 * 1024)
        while (true) { val n = s.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

private fun c126HumanSize(n: Long): String = when {
    n < 1024 -> "$n بايت"
    n < 1024 * 1024 -> "%.1f KB".format(Locale.US, n / 1024.0)
    else -> "%.2f MB".format(Locale.US, n / (1024.0 * 1024.0))
}

private val c126DateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
private fun c126Date(ms: Long): String =
    if (ms <= 0) "غير معروف" else c126DateFmt.format(Date(ms))

/** حظر أوامر مدمرة صريحة قبل أي تشغيل تلقائي/حاوية. */
private fun c126Destructive(code: String): String? {
    val blocked = listOf("rm -rf /", "rm -rf /*", "mkfs", "shutdown", "reboot",
        ":(){", "dd if=", "> /dev/sd", "format c:", "del /s /q c:")
    return blocked.firstOrNull { code.lowercase().contains(it) }
}

// ---------- gmail_api: IMAP يدوي حقيقي عبر SSLSocket ----------
private class C126Imap(private val reader: BufferedReader,
                       private val writer: OutputStreamWriter) {
    private var tag = 0
    /** يقرأ حتى سطر إكمال الوسم، ويضمّن الـliterals كما هي. */
    fun command(cmd: String): Pair<Boolean, String> {
        tag++
        val t = "c$tag"
        writer.write("$t $cmd\r\n"); writer.flush()
        val sb = StringBuilder()
        while (true) {
            val line = reader.readLine() ?: break
            sb.append(line).append('\n')
            val lit = Regex("""\{(\d+)\}\s*$""").find(line)
            if (lit != null) {
                var remaining = lit.groupValues[1].toInt()
                val buf = CharArray(8192)
                while (remaining > 0) {
                    val n = reader.read(buf, 0, minOf(buf.size, remaining))
                    if (n <= 0) break
                    sb.append(buf, 0, n); remaining -= n
                }
                sb.append('\n')
                continue
            }
            if (line.startsWith("$t OK")) return true to sb.toString()
            if (line.startsWith("$t NO") || line.startsWith("$t BAD"))
                return false to sb.toString()
        }
        return false to sb.toString()
    }
    fun greeting(): String = reader.readLine() ?: ""
}

private fun c126ImapQuote(s: String): String =
    "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

/** فك ترميز ترويسات MIME (=?UTF-8?B/Q?=) الشائع في Gmail. */
private fun c126DecodeHeader(s: String): String {
    val re = Regex("""=\?([^?]+)\?([BbQq])\?([^?]*)\?=""")
    return re.replace(s) { m ->
        try {
            val charset = m.groupValues[1]
            val bytes = if (m.groupValues[2].equals("B", true))
                android.util.Base64.decode(m.groupValues[3], android.util.Base64.DEFAULT)
            else c126QpBytes(m.groupValues[3].replace('_', ' '))
            String(bytes, charset(charset))
        } catch (e: Throwable) { m.value }
    }.replace(Regex("""\?=\s+=\?"""), "?==?")
}

private fun c126QpBytes(s: String): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        if (c == '=' && i + 2 < s.length &&
            s.substring(i + 1, i + 3).all { it in "0123456789ABCDEFabcdef" }) {
            out.write(s.substring(i + 1, i + 3).toInt(16)); i += 3
        } else if (c == '=' && i + 1 < s.length && (s[i + 1] == '\n' || s[i + 1] == '\r')) {
            i += 2 // soft line break
        } else { out.write(c.code and 0xFF); i++ }
    }
    return out.toByteArray()
}

private fun c126QpDecode(s: String): String =
    try { String(c126QpBytes(s), Charsets.UTF_8) } catch (e: Throwable) { s }

private data class C126Mail(val seq: Int, val from: String, val subject: String,
                            val date: String, val text: String)

private fun c126ParseFetch(raw: String): List<C126Mail> {
    val parts = Regex("""(?m)^\* (\d+) FETCH""").findAll(raw).toList()
    val mails = mutableListOf<C126Mail>()
    for ((idx, m) in parts.withIndex()) {
        val start = m.range.first
        val end = if (idx + 1 < parts.size) parts[idx + 1].range.first else raw.length
        val block = raw.substring(start, end)
        fun header(name: String): String {
            val unfolded = block.replace(Regex("""\r?\n[ \t]+"""), " ")
            val hm = Regex("""(?im)^$name:\s*(.+)$""").find(unfolded)
            return c126DecodeHeader(hm?.groupValues?.get(1)?.trim().orEmpty())
        }
        // نص الجسم: ما بعد سطر BODY[TEXT] الـliteral، منظّفاً من QP/HTML تقريبياً
        val textStart = block.indexOf("BODY[TEXT]")
        val body = if (textStart >= 0) {
            val after = block.substring(textStart)
            val nl = after.indexOf('\n')
            if (nl >= 0) after.substring(nl + 1) else ""
        } else ""
        val cleanBody = c126QpDecode(body)
            .replace(Regex("""(?is)<[^>]+>"""), " ")
            .replace(Regex("""[ \t]+"""), " ")
        mails += C126Mail(m.groupValues[1].toInt(), header("From"),
            header("Subject"), header("Date"), cleanBody)
    }
    return mails
}

private suspend fun c126Gmail(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val email = store.secrets.get("agent_email").trim()
        val appPass = store.secrets.get("gmail_app_password").trim()
        val action = a.optString("action", "status").lowercase()
        if (email.isBlank() || appPass.isBlank()) {
            return@withContext buildString {
                append("بريد الغراب عبر IMAP غير مفعّل بعد، ولم أقرأ أي رسالة. ")
                append("الناقص: ")
                append(listOfNotNull(
                    if (email.isBlank()) "إيميل الغراب (agent_email)" else null,
                    if (appPass.isBlank()) "كلمة سر تطبيق Gmail (gmail_app_password)" else null
                ).joinToString(" و"))
                append(".\nخطوة آرام الدقيقة: افتح حساب Google الخاص بالغراب نفسه، فعّل التحقق بخطوتين، ")
                append("ثم من myaccount.google.com/apppasswords أنشئ «App Password» باسم The Crow، ")
                append("وضع الـ16 حرفاً في إعدادات الغراب بمفتاح gmail_app_password (مشفرة على الجهاز، ")
                append("لا ترسلها بالمحادثة). كلمة سر الحساب العادية لا تعمل مع IMAP عند Google. ")
                append("بعدها أقرأ البريد فعلياً وأستخرج الأكواد والروابط.")
            }
        }
        val limit = a.optDouble("limit", 10.0).toInt().coerceIn(1, 30)
        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = factory.createSocket("imap.gmail.com", 993) as SSLSocket
            socket.soTimeout = 45_000
            socket.startHandshake()
            val reader = BufferedReader(InputStreamReader(
                socket.inputStream, Charsets.ISO_8859_1))
            val writer = OutputStreamWriter(socket.outputStream, Charsets.ISO_8859_1)
            val imap = C126Imap(reader, writer)
            val greet = imap.greeting()
            if (!greet.contains("OK", true))
                return@withContext "اتصلت بـimap.gmail.com:993 لكن التحية غير سليمة: ${greet.take(160)}"
            val (loginOk, loginRaw) = imap.command(
                "LOGIN ${c126ImapQuote(email)} ${c126ImapQuote(appPass)}")
            if (!loginOk) return@withContext "رفض Gmail تسجيل الدخول IMAP لحساب الغراب " +
                "(${loginRaw.lineSequence().lastOrNull { it.isNotBlank() }?.take(200)}). " +
                "غالباً كلمة سر التطبيق غير صحيحة/ملغاة أو IMAP معطّل بإعدادات Gmail؛ " +
                "أنشئ App Password جديدة وضعها بالإعدادات. لم أقرأ شيئاً."
            val (selOk, selRaw) = imap.command("SELECT INBOX")
            if (!selOk) return@withContext "سجّلت الدخول لكن تعذّر فتح INBOX: " +
                selRaw.take(300)
            val exists = Regex("""\* (\d+) EXISTS""").find(selRaw)
                ?.groupValues?.get(1)?.toIntOrNull() ?: 0
            fun fetchMails(seqs: List<Int>, withText: Boolean): List<C126Mail> {
                if (seqs.isEmpty()) return emptyList()
                val fields = if (withText)
                    "(BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)] BODY.PEEK[TEXT]<0.16000>)"
                else "(BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)])"
                val (ok, raw) = imap.command("FETCH ${seqs.joinToString(",")} $fields")
                return if (ok) c126ParseFetch(raw) else emptyList()
            }
            val result = when (action) {
                "status" -> "بريد الغراب IMAP يعمل فعلياً: متصل بـimap.gmail.com:993، " +
                    "مسجّل دخولاً بحساب الغراب، INBOX فيه $exists رسالة. " +
                    "استعمل list/search/codes لقراءة حقيقية."
                "list" -> {
                    val from = maxOf(1, exists - limit + 1)
                    val mails = fetchMails((from..exists).toList(), withText = false)
                    if (mails.isEmpty()) "INBOX فارغ أو تعذّرت قراءة الترويسات (المجموع $exists)."
                    else "أحدث ${mails.size} رسالة من $exists:\n" + mails.reversed()
                        .joinToString("\n") { m ->
                            "#${m.seq} من: ${m.from.take(80)} | الموضوع: " +
                            "${m.subject.ifBlank { "(بلا موضوع)" }.take(120)} | ${m.date.take(40)}"
                        }
                }
                "search" -> {
                    val q = a.optString("query").trim()
                    if (q.isBlank()) "أعطني query لأبحث فعلياً في بريد الغراب."
                    else {
                        val (ok, raw) = imap.command("SEARCH TEXT ${c126ImapQuote(q)}")
                        val seqs = Regex("""\* SEARCH([0-9 ]*)""").find(raw)
                            ?.groupValues?.get(1)?.trim()?.split(Regex("""\s+"""))
                            ?.mapNotNull { it.toIntOrNull() }.orEmpty()
                        if (!ok || seqs.isEmpty())
                            "بحثت فعلياً في بريد الغراب عن «$q»: لا نتائج."
                        else {
                            val mails = fetchMails(seqs.takeLast(limit), withText = true)
                            "نتائج بحث «$q» (${seqs.size} مطابقة، أعرض ${mails.size}):\n" +
                                mails.reversed().joinToString("\n\n") { m ->
                                    "#${m.seq} من: ${m.from.take(80)}\nالموضوع: " +
                                    "${m.subject.take(140)}\n${m.text.trim().take(600)}"
                                }
                        }
                    }
                }
                "codes" -> {
                    val from = maxOf(1, exists - maxOf(limit, 15) + 1)
                    val mails = fetchMails((from..exists).toList(), withText = true)
                    val codeRe = Regex("""\b\d{4,8}\b""")
                    val linkRe = Regex("""https?://[^\s"'<>\)\]]+""")
                    val hits = mails.reversed().mapNotNull { m ->
                        val hay = m.subject + "\n" + m.text
                        val codes = codeRe.findAll(hay).map { it.value }.distinct()
                            .filter { c ->
                                val i = hay.indexOf(c)
                                val ctx = hay.substring(maxOf(0, i - 90),
                                    minOf(hay.length, i + 90)).lowercase()
                                listOf("code", "otp", "verif", "confirm", "كود",
                                    "رمز", "تحقق", "تأكيد").any { ctx.contains(it) }
                            }.take(4).toList()
                        val links = linkRe.findAll(hay).map { it.value }
                            .filter { l -> listOf("verif", "confirm", "activate",
                                "reset", "token", "auth").any { l.lowercase().contains(it) } }
                            .distinct().take(3).toList()
                        if (codes.isEmpty() && links.isEmpty()) null
                        else "#${m.seq} من: ${m.from.take(70)} | ${m.subject.take(100)}" +
                            (if (codes.isNotEmpty()) "\nأكواد: ${codes.joinToString("، ")}" else "") +
                            (if (links.isNotEmpty()) "\nروابط: ${links.joinToString("\n")}" else "")
                    }
                    if (hits.isEmpty())
                        "فحصت فعلياً أحدث ${mails.size} رسالة في بريد الغراب: لا أكواد/روابط تأكيد ظاهرة فيها."
                    else "أكواد/روابط من أحدث ${mails.size} رسالة حقيقية:\n" +
                        hits.joinToString("\n\n")
                }
                else -> "action غير معروفة: $action (status/list/search/codes)."
            }
            try { imap.command("LOGOUT") } catch (e: Throwable) { }
            result
        } catch (e: Throwable) {
            "تعذّر اتصال IMAP بـimap.gmail.com:993: ${e.message ?: e.javaClass.simpleName}. " +
            "لم أقرأ أي بريد؛ تحقق من الإنترنت ثم أعد المحاولة."
        } finally {
            try { socket?.close() } catch (e: Throwable) { }
        }
    }

// ---------- run_js / js_engine: Rhino حقيقي بمهلة قاطعة ----------
private class C126JsFactory(private val deadlineMs: Long) : ContextFactory() {
    override fun makeContext(): Context {
        val cx = super.makeContext()
        cx.instructionObserverThreshold = 10_000
        return cx
    }
    override fun observeInstructionCount(cx: Context, instructionCount: Int) {
        if (System.currentTimeMillis() > deadlineMs)
            throw Error("انتهت مهلة JavaScript وأُوقف التنفيذ فعلياً")
    }
}

private suspend fun c126RunJs(code: String, timeoutSec: Int): String {
    if (code.isBlank()) return "أرسل كود JavaScript لأشغّله فعلياً بـRhino."
    val timeout = timeoutSec.coerceIn(1, 60)
    return withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        val factory = C126JsFactory(System.currentTimeMillis() + timeout * 1000L)
        val cx = factory.enterContext()
        try {
            cx.optimizationLevel = -1
            val scope = cx.initStandardObjects()
            val console = cx.newObject(scope)
            for (level in listOf("log", "error", "warn", "info")) {
                ScriptableObject.putProperty(console, level,
                    object : BaseFunction() {
                        override fun call(c: Context, sc: Scriptable,
                                          thisObj: Scriptable,
                                          args: Array<Any>): Any {
                            logs += (if (level == "log") "" else "[$level] ") +
                                args.joinToString(" ") { Context.toString(it) }
                            return Undefined.instance
                        }
                    })
            }
            ScriptableObject.putProperty(scope, "console", console)
            val value = cx.evaluateString(scope, code, "crow126.js", 1, null)
            val tail = if (value is Undefined) null else Context.toString(value)
            "شغّلت JavaScript فعلياً بمحرك Rhino (مهلة $timeout ثانية).\nالمخرجات:\n" +
                (logs + listOfNotNull(tail)).joinToString("\n")
                    .ifBlank { "(بلا مخرجات)" }.take(8000)
        } catch (e: Throwable) {
            "خطأ/إيقاف JavaScript: ${e.message ?: e.javaClass.simpleName}" +
                if (logs.isNotEmpty()) "\nمخرجات قبل الخطأ:\n" +
                    logs.joinToString("\n").take(4000) else ""
        } finally {
            Context.exit()
        }
    }
}

// ---------- real_browser / screen_vision فوق WebView الحي ----------
private suspend fun c126EvalJs(store: CrowStore, script: String): String =
    withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        val d = CompletableDeferred<String>()
        wv.evaluateJavascript(script) { d.complete(it ?: "null") }
        val raw = withTimeoutOrNull(20_000) { d.await() } ?: "null"
        try { JSONObject("{\"v\":$raw}").optString("v") }
        catch (e: Throwable) { raw.trim('"') }
    }

private const val C126_ELEMENTS_JS =
    "(function(){var els=[].slice.call(document.querySelectorAll(" +
    "'a,button,input,textarea,select,[role=button],[onclick]'));var out=[];" +
    "for(var i=0;i<els.length&&out.length<80;i++){var e=els[i];" +
    "var r=e.getBoundingClientRect();if(r.width<2||r.height<2)continue;" +
    "var st=window.getComputedStyle(e);if(st.display==='none'||st.visibility==='hidden')continue;" +
    "var label=(e.innerText||e.value||e.placeholder||e.getAttribute('aria-label')||" +
    "e.getAttribute('title')||'').trim().replace(/\\s+/g,' ').slice(0,80);" +
    "out.push({tag:e.tagName.toLowerCase(),type:e.type||'',label:label," +
    "href:e.href||'',x:Math.round(((r.left+r.width/2)/window.innerWidth)*1000)/1000," +
    "y:Math.round(((r.top+r.height/2)/window.innerHeight)*1000)/1000});}" +
    "return JSON.stringify({url:location.href,title:document.title,elements:out});})()"

private fun c126FormatElements(json: String): String {
    val o = try { JSONObject(json) } catch (e: Throwable) {
        return "تعذّرت قراءة عناصر الصفحة (ربما لم تُحمّل بعد أو لا صفحة مفتوحة). افتح رابطاً بـreal_browser أولاً."
    }
    val els = o.optJSONArray("elements") ?: JSONArray()
    if (els.length() == 0)
        return "الصفحة الحالية: ${o.optString("title")} — ${o.optString("url")}\nلا عناصر قابلة للضغط/حقول ظاهرة في DOM الآن."
    val sb = StringBuilder("الصفحة: ${o.optString("title").take(80)} — ${o.optString("url")}\n")
    sb.append("عناصر حقيقية من DOM (${els.length()}) بإحداثيات نسبية:\n")
    for (i in 0 until els.length()) {
        val e = els.getJSONObject(i)
        sb.append("${i + 1}. [${e.optString("tag")}")
        if (e.optString("type").isNotBlank()) sb.append("/${e.optString("type")}")
        sb.append("] «${e.optString("label").ifBlank { "(بلا نص)" }}» ")
        sb.append("x=${e.optDouble("x")} y=${e.optDouble("y")}")
        if (e.optString("href").isNotBlank())
            sb.append(" → ${e.optString("href").take(90)}")
        sb.append('\n')
    }
    sb.append("اضغط بـscreen_vision action=click_text مع النص، أو click_xy بالإحداثيات.")
    return sb.toString().take(9000)
}

private suspend fun c126BrowserType(store: CrowStore, text: String,
                                    selector: String, submit: Boolean): String {
    val qText = JSONObject.quote(text)
    val qSel = JSONObject.quote(selector)
    val submitJs = if (submit)
        "var form=e.form;var btn=form?form.querySelector(" +
        "'button[type=submit],input[type=submit]'):null;" +
        "setTimeout(function(){if(btn)btn.click();" +
        "else if(form)form.requestSubmit?form.requestSubmit():form.submit();" +
        "else e.dispatchEvent(new KeyboardEvent('keydown'," +
        "{key:'Enter',code:'Enter',bubbles:true}));},500);info.s='typed+submit';"
    else ""
    val raw = c126EvalJs(store,
        "(function(){var e=$qSel?document.querySelector($qSel):" +
        "(document.activeElement&&/INPUT|TEXTAREA/.test(document.activeElement.tagName)" +
        "?document.activeElement:document.querySelector(" +
        "'input[type=search],input[type=text],input[type=email],input:not([type]),textarea'));" +
        "if(!e)return JSON.stringify({s:'no-field'});" +
        "e.scrollIntoView({block:'center'});e.focus();" +
        "var proto=e.tagName==='TEXTAREA'?window.HTMLTextAreaElement.prototype:" +
        "window.HTMLInputElement.prototype;" +
        "var setter=Object.getOwnPropertyDescriptor(proto,'value');" +
        "if(setter&&setter.set)setter.set.call(e,$qText);else e.value=$qText;" +
        "e.dispatchEvent(new Event('input',{bubbles:true}));" +
        "e.dispatchEvent(new Event('change',{bubbles:true}));" +
        "var r=e.getBoundingClientRect();" +
        "var info={s:'typed',x:(r.left+r.width/2)/window.innerWidth," +
        "y:(r.top+r.height/2)/window.innerHeight," +
        "label:(e.placeholder||e.name||e.type||'حقل').slice(0,50)};" +
        submitJs +
        "return JSON.stringify(info);})()")
    val o = try { JSONObject(raw) } catch (e: Throwable) { null }
        ?: return "تعذّرت الكتابة بالصفحة الحالية (لا صفحة محمّلة؟). افتح رابطاً أولاً."
    if (o.optString("s") == "no-field")
        return "ما لقيت حقل كتابة ظاهراً بالصفحة الحالية؛ جرّب screen_vision elements لترى الحقول أو حدّد selector."
    CrowBrowser.moveMouse(o.optDouble("x", 0.5).toFloat(),
        o.optDouble("y", 0.5).toFloat(), "يكتب في: ${o.optString("label")}")
    if (submit) delay(2000)
    return "كتبت فعلياً في حقل «${o.optString("label")}»" +
        (if (submit) " وأرسلت النموذج" else "") +
        ". الآن على: ${CrowBrowser.url.value}\n" +
        CrowBrowser.extractText().take(4000)
}

private suspend fun c126Screenshot(store: CrowStore,
                                   onAttachment: (CreatedMedia) -> Unit): String {
    val file = withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        val w = wv.width; val h = wv.height
        if (w <= 0 || h <= 0) return@withContext null
        try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            wv.draw(Canvas(bmp))
            val dir = File(store.computer, "workspace/output").apply { mkdirs() }
            val f = File(dir, "browser_${System.currentTimeMillis()}.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            f
        } catch (e: Throwable) { null }
    } ?: return "تعذّرت اللقطة بصدق: الـWebView غير مرسوم على الشاشة الآن (أبعاده صفر) أو فشل الرسم. " +
        "افتح شاشة الكمبيوتر/المتصفح أو استعمل screen_vision elements لقراءة العناصر من DOM."
    onAttachment(CreatedMedia(file, "image",
        "لقطة حقيقية من متصفح الغراب: ${CrowBrowser.url.value}"))
    return "التقطت صورة حقيقية من الـWebView الحالي (${c126HumanSize(file.length())}) " +
        "وأرسلتها بالمرفقات. الصفحة: ${CrowBrowser.title.value} — ${CrowBrowser.url.value}"
}

private suspend fun c126Browser(store: CrowStore, a: JSONObject,
                                onAttachment: (CreatedMedia) -> Unit): String {
    val action = a.optString("action", "info").lowercase()
    return when (action) {
        "open" -> {
            val url = a.optString("url").trim()
            if (url.isBlank()) "أعطني url لأفتحه فعلياً بالمتصفح الحي."
            else {
                val target = if (url.startsWith("http://") || url.startsWith("https://"))
                    url else "https://$url"
                val ok = CrowBrowser.open(store.appContext, target)
                "فتحت بالمتصفح الحقيقي: $target" +
                    (if (ok) "" else " (لم يكتمل التحميل ضمن المهلة، أعرض ما وصل)") +
                    "\nالعنوان: ${CrowBrowser.title.value}\n" +
                    CrowBrowser.extractText().take(6000)
            }
        }
        "click" -> {
            val text = a.optString("text").trim()
            if (text.isBlank()) "أعطني نص الزر/الرابط لأضغطه فعلياً."
            else CrowBrowser.clickText(text)
        }
        "save" -> {
            val shot = c126Screenshot(store) {}
            val elements = c126FormatElements(c126EvalJs(store, C126_ELEMENTS_JS))
            store.rememberVisual("شاشة ${CrowBrowser.url.value}",
                elements.take(1500))
            shot + "\nحُفظت اللقطة وعناصرها بذاكرتي البصرية الدائمة:\n" +
                elements.take(4000)
        }
        "type" -> c126BrowserType(store, a.optString("text"),
            a.optString("selector").trim(), a.optBoolean("submit", false))
        "text" -> "الصفحة الحالية: ${CrowBrowser.title.value} — ${CrowBrowser.url.value}\n" +
            CrowBrowser.extractText().take(9000)
        "screenshot" -> if (!ScreenshotGate.maySend()) ScreenshotGate.refusal
            else c126Screenshot(store, onAttachment)
        "elements" -> c126FormatElements(c126EvalJs(store, C126_ELEMENTS_JS))
        "back" -> {
            val moved = withContext(Dispatchers.Main) {
                val wv = CrowBrowser.obtain(store.appContext)
                if (wv.canGoBack()) { wv.goBack(); true } else false
            }
            if (moved) { delay(1500); "رجعت فعلياً للصفحة السابقة: ${CrowBrowser.url.value}\n" +
                CrowBrowser.extractText().take(4000) }
            else "لا صفحة سابقة في سجل المتصفح الحي."
        }
        "info" -> "المتصفح الحي: ${CrowBrowser.title.value.ifBlank { "(بلا عنوان)" }} — " +
            "${CrowBrowser.url.value.ifBlank { "(لا صفحة مفتوحة)" }} | " +
            "تحميل: ${CrowBrowser.progress.value}% | ${CrowBrowser.networkBadge()}" +
            if (CrowBrowser.lastError.value.isNotBlank())
                " | آخر خطأ: ${CrowBrowser.lastError.value}" else ""
        else -> "action غير معروفة: $action (open/click/type/text/screenshot/elements/back/info)."
    }
}

private suspend fun c126ScreenVision(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "elements").lowercase()
    return when (action) {
        "elements", "" -> c126FormatElements(c126EvalJs(store, C126_ELEMENTS_JS))
        "click_text" -> {
            val text = a.optString("text").trim()
            if (text.isBlank()) "أعطني نص العنصر لأضغطه."
            else CrowBrowser.clickText(text)
        }
        "click_xy" -> {
            val x = a.optDouble("x", -1.0); val y = a.optDouble("y", -1.0)
            if (x !in 0.0..1.0 || y !in 0.0..1.0)
                "أعطني x وy نسبيين بين 0 و1 من قائمة elements."
            else {
                val raw = c126EvalJs(store,
                    "(function(){var e=document.elementFromPoint(" +
                    "$x*window.innerWidth,$y*window.innerHeight);" +
                    "if(!e)return JSON.stringify({s:'none'});" +
                    "var t=e.closest('a,button,[role=button],input,select,textarea')||e;" +
                    "var label=(t.innerText||t.value||t.placeholder||t.tagName)" +
                    ".trim().replace(/\\s+/g,' ').slice(0,70);" +
                    "setTimeout(function(){t.focus&&t.focus();t.click&&t.click();},400);" +
                    "return JSON.stringify({s:'clicked',label:label,tag:t.tagName});})()")
                val o = try { JSONObject(raw) } catch (e: Throwable) { null }
                if (o == null || o.optString("s") != "clicked")
                    "لا عنصر عند الإحداثيات ($x,$y) بالصفحة الحالية؛ حدّث elements أولاً."
                else {
                    CrowBrowser.moveMouse(x.toFloat(), y.toFloat(),
                        "يضغط: ${o.optString("label")}", click = true)
                    delay(1800)
                    "ضغطت فعلياً عند ($x,$y) على «${o.optString("label")}» " +
                        "(${o.optString("tag")}). الآن على: ${CrowBrowser.url.value}\n" +
                        CrowBrowser.extractText().take(5000)
                }
            }
        }
        "type" -> c126BrowserType(store, a.optString("text"),
            a.optString("selector").trim(), a.optBoolean("submit", false))
        else -> "action غير معروفة: $action (elements/click_text/click_xy/type/save)."
    }
}

// ---------- linux_pkg: تثبيت حقيقي داخل لينكس proot ----------
private suspend fun c126LinuxPkg(store: CrowStore, a: JSONObject,
                                 approval: suspend (String, String) -> Boolean): String {
    val manager = a.optString("manager").lowercase().trim()
    val pkgs = a.optString("packages").split(Regex("""[\s,]+"""))
        .map { it.trim() }.filter { it.isNotBlank() }
    if (manager !in listOf("pip", "npm", "gem", "cargo", "apk"))
        return "manager غير معروف: $manager (pip/npm/gem/cargo/apk)."
    if (pkgs.isEmpty()) return "أعطني أسماء الحزم لأثبّتها فعلياً."
    val valid = pkgs.filter { it.matches(Regex("""@?[A-Za-z0-9][A-Za-z0-9._+\-/=<>!~]*""")) }
    if (valid.size != pkgs.size)
        return "أسماء حزم غير صالحة/خطرة رُفضت: ${(pkgs - valid.toSet()).joinToString()}. أسماء فقط بلا أوامر."
    val checkCmd = when (manager) {
        "pip" -> "command -v pip3 || command -v pip"
        "npm" -> "command -v npm"
        "gem" -> "command -v gem"
        "cargo" -> "command -v cargo"
        else -> "command -v apk"
    }
    val check = CrowLinux.shell(store.appContext, checkCmd, 120)
    val available = check.contains("exit=0") &&
        check.lineSequence().any { it.trim().startsWith("/") }
    if (!available) {
        val fix = when (manager) {
            "pip" -> "apk add python3 py3-pip"
            "npm" -> "apk add nodejs npm"
            "gem" -> "apk add ruby ruby-dev build-base"
            "cargo" -> "apk add cargo rust"
            else -> "apk مدمج أصلاً؛ إن غاب فتثبيت لينكس ناقص وجرّب linux_status"
        }
        return "مدير $manager غير متوفر داخل لينكس الغراب بعد (فحص حي: ${check.take(300)}). " +
            "خطوة التهيئة الحقيقية: linux_pkg manager=apk packages=\"${fix.removePrefix("apk add ")}\" " +
            "ثم أعد طلب $manager. لم أثبّت شيئاً بعد."
    }
    if (!approval("تثبيت حزم $manager داخل لينكس الغراب",
            "سيثبّت الغراب فعلياً داخل لينكس proot الخاص به: ${valid.joinToString(" ")}\n" +
            "▸ المدير: $manager\n▸ كود خارجي من مستودعاته الرسمية، بمهلة حتى 10 دقائق\n" +
            "▸ لا يمسّ هاتفك خارج مساحة التطبيق"))
        return "رفض آرام تثبيت حزم $manager، فلم أثبّت شيئاً."
    if (manager == "apk") {
        val out = CrowLinux.apkAdd(store.appContext,
            valid.map { it.substringBefore('=') })
        return "نتيجة تثبيت apk الحقيقية:\n$out"
    }
    val installCmd = when (manager) {
        "pip" -> "(pip3 install --break-system-packages ${valid.joinToString(" ")} " +
            "|| pip3 install ${valid.joinToString(" ")})"
        "npm" -> "npm install -g ${valid.joinToString(" ")}"
        "gem" -> "gem install --no-document ${valid.joinToString(" ")}"
        else -> valid.joinToString(" && ") { "cargo install $it" }
    }
    val out = CrowLinux.shell(store.appContext, installCmd, 600)
    val ok = out.contains("exit=0")
    return (if (ok) "ثبّتّ فعلياً عبر $manager: ${valid.joinToString("، ")}\n"
            else "تعذّر/فشل تثبيت $manager (المخرجات الحقيقية أدناه، لا ادعاء نجاح):\n") +
        out.take(6000)
}

// ---------- adb_device: حد صادق + فحص حقيقي ----------
private suspend fun c126Adb(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "status").lowercase()
    val instructions =
        "تعليمات إقران ADB اللاسلكي (خطوات آرام على هاتفه، لا أستطيع تنفيذها عنه):\n" +
        "1) الإعدادات ← حول الهاتف ← اضغط «رقم الإصدار» 7 مرات لتفعيل خيارات المطوّر.\n" +
        "2) الإعدادات ← خيارات المطوّر ← فعّل «تصحيح أخطاء USB» و«تصحيح الأخطاء اللاسلكي».\n" +
        "3) داخل «تصحيح الأخطاء اللاسلكي» اختر «إقران الجهاز برمز إقران» وسيظهر IP:port ورمز 6 أرقام.\n" +
        "4) من كمبيوتر/أداة adb: adb pair <IP:port> ثم أدخل الرمز، ثم adb connect <IP:port> الثاني الظاهر.\n" +
        "حد صادق: تطبيق الغراب لا يحمل عميل ADB مدمجاً يتحكم بهاتف آرام، وAndroid يمنع تطبيقاً عادياً " +
        "من التحكم بالجهاز دون هذا الإعداد؛ لا أدّعي تحكماً بالجهاز. ما أقدره فعلاً: فحص adb داخل " +
        "لينكس الغراب (apk android-tools) وعرض الأجهزة المقترنة إن وُجدت."
    if (action == "instructions") return instructions
    val probe = CrowLinux.shell(store.appContext,
        "if command -v adb >/dev/null 2>&1; then adb version; adb devices; " +
        "else echo ADB_NOT_INSTALLED; fi", 180)
    val installed = !probe.contains("ADB_NOT_INSTALLED")
    return buildString {
        append("حالة ADB الحقيقية داخل لينكس الغراب:\n")
        append(probe.take(1500)).append('\n')
        if (!installed) append("adb غير مثبت بلينكس بعد؛ تثبيته الحقيقي: " +
            "linux_pkg manager=apk packages=android-tools (بموافقة آرام)، " +
            "وبعده يبقى الإقران اللاسلكي خطوة آرام على هاتفه.\n")
        append(instructions)
    }
}

// ---------- docker_container: بيئات proot معزولة المجلدات ----------
private suspend fun c126Container(store: CrowStore, a: JSONObject,
                                  approval: suspend (String, String) -> Boolean): String {
    val action = a.optString("action", "list").lowercase()
    val base = File(store.computer, "workspace/containers").apply { mkdirs() }
    val honesty = "حد صادق: Docker الحقيقي مستحيل داخل proot على Android (لا نواة/daemon/cgroups)، " +
        "فهذه بيئات معزولة بمجلد HOME ومجلد عمل وبيئة منفصلة داخل لينكس الغراب نفسه؛ " +
        "الحزم المثبتة بـapk مشتركة، والعزل ملفاتي/بيئي لا نووي."
    fun envDir(name: String) = File(base, name)
    return when (action) {
        "list" -> {
            val envs = base.listFiles()?.filter { it.isDirectory }
                ?.sortedBy { it.name }.orEmpty()
            if (envs.isEmpty()) "لا بيئات معزولة بعد. أنشئ واحدة بـaction=create وname.\n$honesty"
            else "البيئات المعزولة الحالية (${envs.size}):\n" + envs.joinToString("\n") { d ->
                val meta = try { JSONObject(File(d, "meta.json").readText()) }
                    catch (e: Throwable) { JSONObject() }
                "- ${d.name} | أُنشئت ${c126Date(meta.optLong("createdAt"))} | " +
                "ملفات HOME: ${File(d, "home").walkTopDown().count { it.isFile }} | " +
                "آخر تشغيل: ${c126Date(meta.optLong("lastRunAt"))}"
            } + "\n$honesty"
        }
        "create" -> {
            val name = a.optString("name").lowercase().trim()
            if (!name.matches(Regex("""[a-z0-9][a-z0-9_-]{0,40}""")))
                "اسم بيئة غير صالح: استعمل [a-z0-9_-] فقط."
            else if (envDir(name).exists()) "البيئة «$name» موجودة أصلاً؛ شغّل فيها بـaction=run."
            else {
                val home = File(envDir(name), "home").apply { mkdirs() }
                File(home, "README.txt").writeText(
                    "بيئة الغراب المعزولة: $name\nHOME منفصل داخل proot؛ ليست Docker حقيقياً.\n")
                File(envDir(name), "meta.json").writeText(JSONObject()
                    .put("name", name).put("createdAt", System.currentTimeMillis())
                    .put("kind", "proot-isolated-home").toString(2))
                "أنشأت فعلياً بيئة معزولة «$name» بمجلد workspace/containers/$name/home.\n$honesty"
            }
        }
        "run" -> {
            val name = a.optString("name").lowercase().trim()
            val command = a.optString("command").trim()
            if (!envDir(name).isDirectory) "لا بيئة «$name»؛ أنشئها أولاً بـaction=create."
            else if (command.isBlank()) "أعطني command لأشغّله داخل البيئة «$name»."
            else if (c126Destructive(command) != null)
                "أمر مدمر محظور حتى داخل البيئة المعزولة: ${c126Destructive(command)}"
            else if (!approval("تشغيل أمر داخل بيئة «$name» المعزولة",
                    "الأمر: ${command.take(400)}\n▸ داخل لينكس الغراب بـHOME منفصل " +
                    "(workspace/containers/$name/home)\n▸ ليست Docker حقيقياً؛ عزل ملفاتي/بيئي"))
                "رفض آرام التشغيل داخل البيئة، فلم أنفّذ شيئاً."
            else {
                val guestHome = "/root/workspace/containers/$name/home"
                val out = CrowLinux.shell(store.appContext,
                    "export HOME=$guestHome; cd \"\$HOME\" && $command", 300)
                try {
                    val metaFile = File(envDir(name), "meta.json")
                    val meta = try { JSONObject(metaFile.readText()) }
                        catch (e: Throwable) { JSONObject().put("name", name) }
                    meta.put("lastRunAt", System.currentTimeMillis())
                    metaFile.writeText(meta.toString(2))
                } catch (e: Throwable) { }
                "نتيجة التشغيل الحقيقية داخل بيئة «$name»:\n${out.take(7000)}\n$honesty"
            }
        }
        "remove" -> {
            val name = a.optString("name").lowercase().trim()
            if (!envDir(name).isDirectory) "لا بيئة «$name» لحذفها."
            else if (!approval("حذف البيئة المعزولة «$name»",
                    "سيُحذف مجلد workspace/containers/$name بكل ملفاته نهائياً من كمبيوتر الغراب."))
                "رفض آرام حذف البيئة، فبقيت كما هي."
            else if (envDir(name).deleteRecursively())
                "حذفت فعلياً البيئة «$name» وملفاتها."
            else "تعذّر حذف البيئة «$name» كاملة؛ تحقق من ملفات مقفلة."
        }
        else -> "action غير معروفة: $action (create/list/run/remove)."
    }
}

// ---------- vector_search: TF-IDF محلي حقيقي ----------
private fun c126Tokens(text: String): List<String> =
    text.lowercase().split(Regex("""[^\p{L}\p{N}_]+"""))
        .filter { it.length >= 2 }

private suspend fun c126Vector(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val action = a.optString("action", "search").lowercase()
        val indexFile = File(store.computer, "memory/vector-index.json")
            .apply { parentFile?.mkdirs() }
        fun buildIndex(): JSONArray {
            val roots = listOf(File(store.computer, "workspace"),
                File(store.computer, "memory"), File(store.computer, "projects"))
            val exts = setOf("md", "txt", "kt", "kts", "py", "js", "ts", "json",
                "html", "css", "java", "xml", "yml", "yaml", "sh", "csv")
            val chunks = JSONArray()
            var files = 0
            for (root in roots) {
                if (!root.isDirectory) continue
                root.walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in exts &&
                        it.length() in 1..300_000 && it != indexFile }
                    .take(400).forEach { f ->
                        files++
                        val text = try { f.readText(Charsets.UTF_8) }
                            catch (e: Throwable) { "" }
                        val rel = f.path.removePrefix(store.computer.path + "/")
                        text.chunked(1400).take(12).forEachIndexed { i, chunk ->
                            val tf = JSONObject()
                            c126Tokens(chunk).groupingBy { it }.eachCount()
                                .forEach { (w, c) -> tf.put(w, c) }
                            chunks.put(JSONObject().put("path", rel)
                                .put("chunk", i).put("text", chunk.take(1400))
                                .put("tf", tf))
                        }
                    }
            }
            val root = JSONObject().put("builtAt", System.currentTimeMillis())
                .put("files", files).put("chunks", chunks)
            indexFile.writeText(root.toString())
            return chunks
        }
        fun loadChunks(): JSONArray {
            if (!indexFile.isFile) return buildIndex()
            return try {
                val root = JSONObject(indexFile.readText())
                val ageH = (System.currentTimeMillis() - root.optLong("builtAt")) / 3_600_000
                if (ageH > 24) buildIndex()
                else root.optJSONArray("chunks") ?: buildIndex()
            } catch (e: Throwable) { buildIndex() }
        }
        when (action) {
            "index" -> {
                val chunks = buildIndex()
                "فهرست فعلياً ملفات workspace والذاكرة والمشاريع: ${chunks.length()} مقطعاً " +
                "نصياً محفوظة في memory/vector-index.json. البحث TF-IDF محلي تقريبي " +
                "(تشابه لفظي موزون) لا تضمينات عصبية، وأقوله بصدق."
            }
            "status" -> if (!indexFile.isFile)
                "لا فهرس بعد؛ action=index يبنيه فعلياً من ملفاتك."
            else {
                val root = try { JSONObject(indexFile.readText()) }
                    catch (e: Throwable) { JSONObject() }
                "الفهرس موجود: ${root.optInt("files")} ملفاً، " +
                "${root.optJSONArray("chunks")?.length() ?: 0} مقطعاً، بُني " +
                "${c126Date(root.optLong("builtAt"))}، حجمه ${c126HumanSize(indexFile.length())}."
            }
            "search" -> {
                val q = a.optString("query").trim()
                if (q.isBlank()) "أعطني query لأبحث دلالياً في ملفاتك."
                else {
                    val chunks = loadChunks()
                    val n = chunks.length().coerceAtLeast(1)
                    val df = HashMap<String, Int>()
                    for (i in 0 until chunks.length()) {
                        val tf = chunks.getJSONObject(i).optJSONObject("tf") ?: continue
                        tf.keys().forEach { w -> df[w] = (df[w] ?: 0) + 1 }
                    }
                    fun idf(w: String) = ln((n + 1.0) / ((df[w] ?: 0) + 1.0)) + 1.0
                    val qTf = c126Tokens(q).groupingBy { it }.eachCount()
                    val qVec = qTf.mapValues { (w, c) -> c * idf(w) }
                    val qNorm = sqrt(qVec.values.sumOf { it * it })
                    if (qNorm == 0.0) "استعلام بلا كلمات قابلة للبحث."
                    else {
                        val scored = mutableListOf<Pair<Double, JSONObject>>()
                        for (i in 0 until chunks.length()) {
                            val chunk = chunks.getJSONObject(i)
                            val tf = chunk.optJSONObject("tf") ?: continue
                            var dot = 0.0; var norm = 0.0
                            tf.keys().forEach { w ->
                                val v = tf.optInt(w) * idf(w)
                                norm += v * v
                                qVec[w]?.let { dot += it * v }
                            }
                            if (dot > 0 && norm > 0)
                                scored += (dot / (qNorm * sqrt(norm))) to chunk
                        }
                        val top = scored.sortedByDescending { it.first }.take(6)
                        if (top.isEmpty())
                            "بحثت TF-IDF في ${chunks.length()} مقطعاً من ملفاتك عن «$q»: لا تشابه يذكر."
                        else "أقرب المقاطع لمعنى «$q» (TF-IDF محلي، درجة التشابه بين قوسين):\n" +
                            top.joinToString("\n\n") { (score, chunk) ->
                                "[${"%.3f".format(Locale.US, score)}] ${chunk.optString("path")} " +
                                "#${chunk.optInt("chunk")}\n" +
                                chunk.optString("text").replace(Regex("""\s+"""), " ").take(500)
                            }
                    }
                }
            }
            else -> "action غير معروفة: $action (index/search/status)."
        }
    }

// ---------- notify: إشعار هاتف حقيقي ----------
private fun c126Notify(store: CrowStore, a: JSONObject): String {
    val text = a.optString("text").trim()
    if (text.isBlank()) return "أعطني نص الإشعار."
    val title = a.optString("title").trim()
    CrowNotify.done(store.appContext,
        if (title.isBlank()) text else "$title — $text")
    val enabled = try {
        val nm = store.appContext.getSystemService(
            android.app.NotificationManager::class.java)
        nm?.areNotificationsEnabled() ?: false
    } catch (e: Throwable) { false }
    return if (enabled) "أرسلت إشعار هاتف حقيقياً الآن: «${text.take(140)}»."
    else "أطلقت الإشعار لكن إشعارات التطبيق معطّلة بإعدادات الهاتف، فقد لا يظهر؛ " +
        "فعّل إشعارات «الغراب» من إعدادات Android ← التطبيقات ← الغراب ← الإشعارات."
}

// ---------- github_pr: REST حقيقي بتوكن آرام المشفر ----------
private suspend fun c126Github(store: CrowStore, a: JSONObject,
                               approval: suspend (String, String) -> Boolean): String {
    val token = store.secrets.get("github_token").trim()
    if (token.isBlank())
        return "لا توكن GitHub مضبوطاً بعد، ولم أنفّذ شيئاً. خطوة آرام: من إعدادات الغراب " +
            "اربط GitHub (OAuth) أو الصق توكناً بصلاحيات repo بنفسك؛ يُحفظ مشفراً ولا يمر بالمحادثة."
    val repo = a.optString("repo").trim().trim('/')
    if (!repo.matches(Regex("""[\w.-]+/[\w.-]+""")))
        return "أعطني repo بصيغة owner/name."
    val action = a.optString("action", "list_prs").lowercase()
    val headers = mapOf("Authorization" to "Bearer $token",
        "Accept" to "application/vnd.github+json",
        "X-GitHub-Api-Version" to "2022-11-28")
    val base = "https://api.github.com/repos/$repo"
    suspend fun call(method: String, url: String, body: JSONObject? = null):
            Pair<Int, String> =
        Http.request(url, method, body?.toString(), headers, timeoutMs = 45_000)
    fun fmtList(raw: String, kind: String): String {
        val arr = try { JSONArray(raw) } catch (e: Throwable) { return raw.take(800) }
        if (arr.length() == 0) return "لا $kind مفتوحة في $repo الآن."
        return (0 until arr.length()).joinToString("\n") { i ->
            val o = arr.getJSONObject(i)
            "#${o.optInt("number")} ${o.optString("title").take(110)} " +
            "[${o.optString("state")}] ${o.optString("html_url")}"
        }
    }
    return when (action) {
        "list_prs" -> {
            val (code, raw) = call("GET", "$base/pulls?state=open&per_page=20")
            if (code in 200..299) "طلبات سحب مفتوحة في $repo:\n" + fmtList(raw, "PR")
            else "GitHub رد HTTP $code: ${raw.take(400)}"
        }
        "list_issues" -> {
            val (code, raw) = call("GET", "$base/issues?state=open&per_page=20")
            if (code in 200..299) "Issues مفتوحة في $repo:\n" + fmtList(raw, "issues")
            else "GitHub رد HTTP $code: ${raw.take(400)}"
        }
        "list_branches" -> {
            val (code, raw) = call("GET", "$base/branches?per_page=50")
            if (code !in 200..299) "GitHub رد HTTP $code: ${raw.take(400)}"
            else {
                val arr = try { JSONArray(raw) } catch (e: Throwable) { JSONArray() }
                "فروع $repo (${arr.length()}): " + (0 until arr.length())
                    .joinToString("، ") { arr.getJSONObject(it).optString("name") }
            }
        }
        "create_pr" -> {
            val title = a.optString("title").trim()
            val head = a.optString("head").trim()
            val baseBranch = a.optString("base", "main").trim().ifBlank { "main" }
            if (title.isBlank() || head.isBlank())
                "أعطني title وhead (فرع المصدر) لإنشاء PR حقيقي."
            else if (!approval("إنشاء Pull Request في $repo",
                    "العنوان: $title\n▸ من فرع: $head\n▸ إلى فرع: $baseBranch\n" +
                    "▸ بتوكن GitHub الخاص بآرام"))
                "رفض آرام إنشاء الـPR، فلم أنشئ شيئاً."
            else {
                val (code, raw) = call("POST", "$base/pulls", JSONObject()
                    .put("title", title).put("head", head).put("base", baseBranch)
                    .put("body", a.optString("body")))
                if (code in 200..299) {
                    val o = JSONObject(raw)
                    "أنشأت PR حقيقياً #${o.optInt("number")}: ${o.optString("html_url")}"
                } else "تعذّر إنشاء PR (HTTP $code): ${raw.take(500)}"
            }
        }
        "create_issue" -> {
            val title = a.optString("title").trim()
            if (title.isBlank()) "أعطني title لإنشاء issue حقيقية."
            else if (!approval("إنشاء Issue في $repo", "العنوان: $title"))
                "رفض آرام إنشاء الـissue، فلم أنشئ شيئاً."
            else {
                val (code, raw) = call("POST", "$base/issues", JSONObject()
                    .put("title", title).put("body", a.optString("body")))
                if (code in 200..299) {
                    val o = JSONObject(raw)
                    "أنشأت issue حقيقية #${o.optInt("number")}: ${o.optString("html_url")}"
                } else "تعذّر إنشاء issue (HTTP $code): ${raw.take(500)}"
            }
        }
        "merge_pr" -> {
            val number = a.optDouble("number", 0.0).toInt()
            if (number <= 0) "أعطني رقم PR لدمجه."
            else if (!approval("دمج Pull Request #$number في $repo",
                    "دمج حقيقي بتوكن آرام؛ لا تراجع سهلاً بعده. تأكد من مراجعة الـPR ونجاح CI."))
                "رفض آرام دمج PR #$number، فلم أدمج شيئاً."
            else {
                val (code, raw) = call("PUT", "$base/pulls/$number/merge",
                    JSONObject().put("merge_method", "merge"))
                if (code in 200..299) {
                    val o = JSONObject(raw)
                    "دمجت PR #$number فعلياً: ${o.optString("message")} " +
                    "(SHA ${o.optString("sha").take(12)})"
                } else "تعذّر دمج PR #$number (HTTP $code): ${raw.take(500)}"
            }
        }
        else -> "action غير معروفة: $action " +
            "(list_prs/create_pr/merge_pr/list_issues/create_issue/list_branches)."
    }
}

// ---------- social_api: توكنات آرام المشفرة فقط ----------
private suspend fun c126Social(store: CrowStore, a: JSONObject,
                               approval: suspend (String, String) -> Boolean): String {
    val platform = a.optString("platform").lowercase().trim()
    val action = a.optString("action", "status").lowercase()
    val text = a.optString("text").trim()
    val to = a.optString("to").trim()
    return when (platform) {
        "telegram" -> {
            val token = store.secrets.get("telegram_bot_token").trim()
            if (token.isBlank())
                "لا توكن بوت تيليغرام مضبوطاً، ولم أرسل شيئاً. خطوة آرام: أنشئ بوتاً عبر " +
                "@BotFather بحسابك، وضع التوكن بإعدادات الغراب بمفتاح telegram_bot_token " +
                "(مشفراً، لا بالمحادثة)، وابدأ محادثة مع البوت ليقدر يراسلك."
            else when (action) {
                "status", "me" -> {
                    val (code, raw) = Http.request(
                        "https://api.telegram.org/bot$token/getMe", timeoutMs = 30_000)
                    val o = try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
                    if (code in 200..299 && o.optBoolean("ok")) {
                        val r = o.optJSONObject("result") ?: JSONObject()
                        "بوت تيليغرام يعمل فعلياً: @${r.optString("username")} " +
                        "(${r.optString("first_name")}). الإرسال يحتاج chat_id وموافقة آرام."
                    } else "تيليغرام رد HTTP $code: التوكن غير صالح/ملغى غالباً. ${raw.take(200)}"
                }
                "send" -> {
                    if (to.isBlank() || text.isBlank())
                        "أعطني to (chat_id) وtext للإرسال الحقيقي عبر البوت."
                    else if (!approval("إرسال رسالة تيليغرام عبر بوت الغراب",
                            "إلى chat_id: $to\nالنص: ${text.take(400)}"))
                        "رفض آرام إرسال رسالة تيليغرام، فلم أرسل شيئاً."
                    else {
                        val (code, raw) = Http.request(
                            "https://api.telegram.org/bot$token/sendMessage", "POST",
                            JSONObject().put("chat_id", to).put("text", text).toString(),
                            mapOf("Content-Type" to "application/json"), timeoutMs = 30_000)
                        val o = try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
                        if (code in 200..299 && o.optBoolean("ok"))
                            "أرسلت رسالة تيليغرام حقيقية إلى $to " +
                            "(message_id ${o.optJSONObject("result")?.optInt("message_id")})."
                        else "تعذّر إرسال تيليغرام (HTTP $code): ${raw.take(300)}"
                    }
                }
                else -> "action غير معروفة لتيليغرام: $action (status/send)."
            }
        }
        "x" -> {
            val bearer = store.secrets.get("x_bearer_token").trim()
            val userToken = store.secrets.get("x_access_token").trim()
            if (bearer.isBlank() && userToken.isBlank())
                "لا توكن X مضبوطاً، ولم أنفّذ شيئاً. خطوة آرام: من developer.x.com بحسابك " +
                "أنشئ تطبيقاً وضع Bearer Token بإعدادات الغراب بمفتاح x_bearer_token للقراءة، " +
                "وAccess Token بصلاحية كتابة بمفتاح x_access_token للنشر (مشفرة، لا بالمحادثة)."
            else when (action) {
                "status", "me" -> {
                    if (bearer.isBlank())
                        "عندك x_access_token فقط؛ فحص الحساب يحتاج x_bearer_token أو النشر مباشرة بموافقة."
                    else {
                        val (code, raw) = Http.request(
                            "https://api.twitter.com/2/users/me", "GET", null,
                            mapOf("Authorization" to "Bearer $bearer"), timeoutMs = 30_000)
                        if (code in 200..299) {
                            val d = JSONObject(raw).optJSONObject("data") ?: JSONObject()
                            "حساب X متصل فعلياً: @${d.optString("username")} " +
                            "(${d.optString("name")})."
                        } else "X رد HTTP $code: ${raw.take(300)}"
                    }
                }
                "send" -> {
                    if (text.isBlank()) "أعطني نص المنشور."
                    else if (userToken.isBlank())
                        "النشر على X يحتاج x_access_token بصلاحية كتابة من حساب آرام؛ " +
                        "Bearer وحده للقراءة ولا ينشر. لم أنشر شيئاً."
                    else if (!approval("نشر منشور على X بحساب آرام",
                            "النص: ${text.take(400)}"))
                        "رفض آرام النشر على X، فلم أنشر شيئاً."
                    else {
                        val (code, raw) = Http.request(
                            "https://api.twitter.com/2/tweets", "POST",
                            JSONObject().put("text", text).toString(),
                            mapOf("Authorization" to "Bearer $userToken",
                                "Content-Type" to "application/json"), timeoutMs = 30_000)
                        if (code in 200..299) {
                            val d = JSONObject(raw).optJSONObject("data") ?: JSONObject()
                            "نشرت فعلياً على X (id ${d.optString("id")}): ${text.take(120)}"
                        } else "تعذّر النشر على X (HTTP $code): ${raw.take(300)}"
                    }
                }
                else -> "action غير معروفة لـX: $action (status/send)."
            }
        }
        "whatsapp" -> {
            val token = store.secrets.get("whatsapp_token").trim()
            val phoneId = store.secrets.get("whatsapp_phone_id").trim()
            if (token.isBlank() || phoneId.isBlank())
                "واتساب غير مضبوط، ولم أرسل شيئاً. خطوة آرام: من Meta for Developers بحسابك " +
                "أنشئ تطبيق WhatsApp Cloud API، وضع التوكن بمفتاح whatsapp_token ومعرّف رقم " +
                "الإرسال بمفتاح whatsapp_phone_id بإعدادات الغراب (مشفرة). ملاحظة صادقة: " +
                "رسائل النص الحر تعمل ضمن نافذة 24 ساعة من آخر رسالة من المستلم، وإلا يلزم قالب معتمد."
            else when (action) {
                "status" -> "واتساب Cloud مضبوط (توكن + معرّف رقم محفوظان مشفرين). " +
                    "الإرسال يحتاج رقماً دولياً وموافقة آرام، وضمن نافذة 24 ساعة للنص الحر."
                "send" -> {
                    val digits = to.filter { it.isDigit() }
                    if (digits.length < 8 || text.isBlank())
                        "أعطني to برقم دولي كامل وtext للإرسال الحقيقي."
                    else if (!approval("إرسال واتساب عبر Cloud API بحساب آرام",
                            "إلى: +$digits\nالنص: ${text.take(400)}"))
                        "رفض آرام إرسال الواتساب، فلم أرسل شيئاً."
                    else {
                        val (code, raw) = Http.request(
                            "https://graph.facebook.com/v21.0/$phoneId/messages", "POST",
                            JSONObject().put("messaging_product", "whatsapp")
                                .put("to", digits).put("type", "text")
                                .put("text", JSONObject().put("body", text)).toString(),
                            mapOf("Authorization" to "Bearer $token",
                                "Content-Type" to "application/json"), timeoutMs = 30_000)
                        if (code in 200..299)
                            "أرسلت واتساب حقيقياً إلى +$digits عبر Cloud API."
                        else "تعذّر إرسال واتساب (HTTP $code): ${raw.take(400)}"
                    }
                }
                else -> "action غير معروفة لواتساب: $action (status/send)."
            }
        }
        else -> "platform غير معروفة: $platform (telegram/x/whatsapp)."
    }
}

// ---------- auto_run: تشغيل بصلاحية دائمة أو موافقة، بحدود آمنة ----------
private suspend fun c126AutoRun(store: CrowStore, a: JSONObject,
                                approval: suspend (String, String) -> Boolean,
                                onAttachment: (CreatedMedia) -> Unit): String {
    val language = a.optString("language").lowercase().trim()
    val code = a.optString("code")
    if (code.isBlank()) return "أرسل الكود لأشغّله فعلياً."
    if (language !in listOf("python", "py", "javascript", "js", "shell", "sh", "bash"))
        return "لغة غير مدعومة في auto_run: $language (python/javascript/shell)."
    c126Destructive(code)?.let {
        return "أمر/نمط مدمر محظور في auto_run حتى بصلاحية دائمة: $it"
    }
    if (!store.approveAlways && !approval("تشغيل كود $language تلقائياً",
            "الكود:\n${code.take(600)}\n▸ بمهلة وحدود آمنة داخل كمبيوتر الغراب\n" +
            "▸ فعّل «الموافقة دائماً» بالإعدادات لصلاحية دائمة دون بطاقة كل مرة"))
        return "رفض آرام تشغيل الكود، فلم أنفّذ شيئاً. (الصلاحية الدائمة تُفعَّل من إعدادات الغراب «الموافقة دائماً».)"
    val via = if (store.approveAlways) "بصلاحية «الموافقة دائماً» التي فعّلها آرام"
        else "بموافقة آرام"
    return when (language) {
        "python", "py" -> "شغّلت Python $via.\n" +
            withContext(Dispatchers.IO) {
                runPython(store, code, "auto_run.py", onAttachment)
            }
        "javascript", "js" -> "شغّلت JavaScript $via.\n" +
            c126RunJs(code, a.optDouble("timeout_sec", 15.0).toInt())
        else -> if (a.optBoolean("linux", false))
            "شغّلت Shell داخل لينكس proot $via.\n" +
                CrowLinux.shell(store.appContext, code, 300).take(7000)
        else "شغّلت Shell بتيرمنال التطبيق $via.\n" +
            Computer(store.computer).terminal(code).take(7000)
    }
}

// ---------- device_fs: SAF ضمن مجلد منحه آرام فقط ----------
private suspend fun c126DeviceFs(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val action = a.optString("action", "status").lowercase()
        val uriText = store.secrets.get("device_tree_uri").trim()
        if (uriText.isBlank()) {
            return@withContext "لا مجلد جهاز ممنوحاً بعد، ولا أصل لأي ملف خارج كمبيوتر الغراب. " +
                "خطوة آرام الدقيقة: من إعدادات الغراب اختر «منح مجلد من الجهاز» وحدّد المجلد " +
                "بمنتقي Android (SAF)؛ يُحفظ إذنه الدائم ومعرّفه بمفتاح device_tree_uri، " +
                "وبعدها أقرأ/أعدّد داخل ذلك المجلد فقط. لا أمنح نفسي إذناً ولا أتجاوز SAF."
        }
        val treeUri = try { Uri.parse(uriText) } catch (e: Throwable) {
            return@withContext "معرّف مجلد الجهاز المحفوظ غير صالح؛ أعد منح المجلد من الإعدادات."
        }
        val cr = store.appContext.contentResolver
        val rootId = try { DocumentsContract.getTreeDocumentId(treeUri) }
            catch (e: Throwable) {
                return@withContext "تعذّر فهم مجلد الجهاز الممنوح: ${e.message}. أعد المنح من الإعدادات."
            }
        data class Entry(val id: String, val name: String, val mime: String, val size: Long)
        fun children(parentId: String): List<Entry> {
            val uri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
            val out = mutableListOf<Entry>()
            cr.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE), null, null, null)?.use { c ->
                while (c.moveToNext()) out += Entry(c.getString(0) ?: "",
                    c.getString(1) ?: "", c.getString(2) ?: "",
                    if (c.isNull(3)) -1 else c.getLong(3))
            }
            return out
        }
        fun resolvePath(path: String): Entry? {
            var current = Entry(rootId, "(المجلد الممنوح)",
                DocumentsContract.Document.MIME_TYPE_DIR, -1)
            for (segment in path.split('/').map { it.trim() }.filter { it.isNotBlank() }) {
                current = children(current.id).firstOrNull {
                    it.name.equals(segment, true) } ?: return null
            }
            return current
        }
        try {
            when (action) {
                "status" -> {
                    val kids = children(rootId)
                    "مجلد جهاز ممنوح عبر SAF ويعمل فعلياً: ${kids.size} عنصراً في جذره. " +
                    "أعمل داخله فقط (list/read)."
                }
                "list" -> {
                    val path = a.optString("path").trim()
                    val dir = resolvePath(path)
                        ?: return@withContext "لا مسار «$path» داخل المجلد الممنوح."
                    if (dir.mime != DocumentsContract.Document.MIME_TYPE_DIR)
                        return@withContext "«${dir.name}» ملف لا مجلد؛ اقرأه بـaction=read."
                    val kids = children(dir.id).sortedBy { it.name }
                    if (kids.isEmpty()) "المجلد «${dir.name}» فارغ داخل الممنوح."
                    else "محتوى «${dir.name}» الحقيقي (${kids.size}):\n" +
                        kids.take(100).joinToString("\n") { e ->
                            (if (e.mime == DocumentsContract.Document.MIME_TYPE_DIR)
                                "📁 " else "📄 ") + e.name +
                                if (e.size >= 0) " (${c126HumanSize(e.size)})" else ""
                        }
                }
                "read" -> {
                    val path = a.optString("path").trim()
                    if (path.isBlank()) return@withContext "أعطني path داخل المجلد الممنوح."
                    val entry = resolvePath(path)
                        ?: return@withContext "لا ملف «$path» داخل المجلد الممنوح."
                    if (entry.mime == DocumentsContract.Document.MIME_TYPE_DIR)
                        return@withContext "«${entry.name}» مجلد؛ عدّده بـaction=list."
                    if (entry.size > 2_000_000)
                        return@withContext "الملف كبير (${c126HumanSize(entry.size)})؛ " +
                            "انسخه لكمبيوتر الغراب أولاً أو اقرأ جزءاً أصغر."
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(
                        treeUri, entry.id)
                    val bytes = cr.openInputStream(docUri)?.use { it.readBytes() }
                        ?: return@withContext "تعذّر فتح «${entry.name}» عبر SAF (ربما سُحب الإذن)."
                    val text = try { String(bytes, Charsets.UTF_8) }
                        catch (e: Throwable) { "" }
                    val printable = text.count { !it.isISOControl() || it in "\n\r\t" }
                    if (text.isEmpty() || printable < text.length * 0.85)
                        "«${entry.name}» ملف ثنائي (${c126HumanSize(bytes.size.toLong())}، " +
                        "نوعه ${entry.mime})؛ لا نص مباشراً فيه. انسخه لكمبيوتر الغراب " +
                        "وحلّله بـfile_understand."
                    else "محتوى «${entry.name}» الحقيقي من جهاز آرام (ضمن الممنوح فقط):\n" +
                        text.take(12000)
                }
                else -> "action غير معروفة: $action (status/list/read)."
            }
        } catch (e: SecurityException) {
            "إذن SAF سُحب/انتهى: ${e.message}. أعد منح المجلد من إعدادات الغراب؛ لم أصل لشيء."
        } catch (e: Throwable) {
            "تعذّرت قراءة مجلد الجهاز الممنوح: ${e.message ?: e.javaClass.simpleName}."
        }
    }

// ---------- night_mode / silent_dev: جدولة WorkManager حقيقية ----------
private fun c126Night(store: CrowStore, a: JSONObject, silentDev: Boolean): String {
    val action = a.optString("action", "schedule").lowercase()
    val kind = if (silentDev) "تطوير صامت" else "مهمة ليلية"
    if (action == "list") {
        val schedules = store.loadSchedules()
        val dir = File(store.computer, "workspace/night")
        val files = dir.listFiles()?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
        return buildString {
            append("المهام المجدولة الحالية (${schedules.size}):\n")
            if (schedules.isEmpty()) append("- لا شيء مجدولاً.\n")
            schedules.forEach { s ->
                append("- [${s.id}] ${s.task.take(160)} — ${c126Date(s.atMillis)}\n")
            }
            append("ملفات مهام ليلية/صامتة محفوظة: ${files.size}")
            files.take(5).forEach { append("\n- workspace/night/${it.name}") }
        }
    }
    val task = a.optString("task").trim()
    if (task.isBlank()) return "أعطني نص الـ$kind لأجدولها فعلياً."
    val delayMin = a.optDouble("delay_minutes", 0.0).toLong()
    val at = if (delayMin > 0) System.currentTimeMillis() + delayMin * 60_000
    else if (silentDev) System.currentTimeMillis() + 60 * 60_000
    else {
        val cal = java.util.Calendar.getInstance()
        cal.set(java.util.Calendar.HOUR_OF_DAY, 23)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        if (cal.timeInMillis <= System.currentTimeMillis())
            cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
        cal.timeInMillis
    }
    val id = (if (silentDev) "silent-dev-" else "night-") + System.currentTimeMillis()
    val fullTask = if (silentDev)
        "[تطوير صامت مجدول من آرام] نفّذ دون إزعاج: $task — واختم بملخص نتيجة " +
        "واحفظ تقريراً بملف في workspace، فالنتيجة تصل آرام بإشعار وبالمحادثة."
    else "[مهمة ليلية مجدولة من آرام] نفّذ بهدوء: $task — واختم بملخص نتيجة " +
        "يصل آرام بإشعار وبالمحادثة."
    val dir = File(store.computer, "workspace/night").apply { mkdirs() }
    File(dir, "$id.json").writeText(JSONObject().put("id", id).put("kind", kind)
        .put("task", task).put("atMillis", at)
        .put("createdAt", System.currentTimeMillis()).toString(2))
    val sched = CrowSchedule(id, fullTask, at)
    store.saveSchedule(sched)
    enqueueSchedule(store.appContext, sched)
    return "جدولت فعلياً $kind «${task.take(140)}» لتنفَّذ ${c126Date(at)} " +
        "عبر WorkManager، وحفظتها بملف workspace/night/$id.json. " +
        "عند التنفيذ تصل النتيجة بإشعار هاتف وبالمحادثة. حد صادق: Android قد يؤجل " +
        "التنفيذ قليلاً لتوفير البطارية إن كان الهاتف نائماً عميقاً."
}

// ---------- ocr_read: ML Kit الموجود بالمشروع ----------
private suspend fun c126Ocr(store: CrowStore, a: JSONObject): String {
    val f = c126Resolve(store, a.optString("path"))
        ?: return "مسار خارج كمبيوتر الغراب أو فارغ؛ أعطني مسار صورة داخله."
    if (!f.isFile) return "لا صورة: ${a.optString("path")}"
    val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(f.absolutePath) }
        ?: return "تعذّر فك ترميز الصورة ${f.name} (ليست صورة صالحة؟)."
    val text = try { CrowMedia.ocrBitmap(bmp) } finally { bmp.recycle() }
    return if (text.isBlank())
        "شغّلت ML Kit OCR فعلياً على ${f.name}: لم يُستخرج نص واضح. " +
        "حد صادق: نموذج OCR المدمج لاتيني أساساً، والنص العربي/العراقي محدود الدقة."
    else "نص مستخرج فعلياً بـML Kit OCR من ${f.name}:\n${text.take(8000)}\n" +
        "(النموذج لاتيني أساساً؛ راجع أي عربي مستخرج بحذر.)"
}

// ---------- install_desktop_app / desktop_apps ----------
private val C126_KNOWN_DESKTOP = mapOf(
    "home" to "Home", "files" to "File Manager", "browser" to "Web Browser",
    "tor" to "Tor Browser", "vpn" to "VPN Client", "gmail" to "Gmail",
    "github" to "GitHub", "mcp" to "MCP", "phone" to "Phone",
    "trash" to "Trash", "terminal" to "Terminal", "apps" to "Applications",
    // تطبيقات دفعة 1.26 الجديدة (Crow126Apps.kt)
    "codelab" to "Code Lab", "security" to "Security Center",
    "projects" to "Project Dashboard", "database" to "Database Explorer",
    "media" to "Media Studio", "notes" to "Notes & Docs",
    "scheduler" to "Task Scheduler", "network" to "Network Tools",
    "vault" to "Password Vault", "automation" to "Automation Studio",
    "learning" to "Learning Center", "screenshots" to "Screenshot Manager")

private fun c126RegistryFile(store: CrowStore) =
    File(store.computer, "tools/registry.json").apply { parentFile?.mkdirs() }

private fun c126ReadJsonArray(f: File): JSONArray =
    if (f.isFile) try { JSONArray(f.readText()) } catch (e: Throwable) { JSONArray() }
    else JSONArray()

private fun c126RegisterTool(store: CrowStore, entry: JSONObject) {
    val reg = c126RegistryFile(store)
    val arr = c126ReadJsonArray(reg)
    arr.put(entry)
    reg.writeText(arr.toString(2))
}

private suspend fun c126InstallApp(store: CrowStore, a: JSONObject,
                                   approval: suspend (String, String) -> Boolean): String {
    val name = a.optString("name").trim()
    if (name.isBlank()) return "أعطني اسم التطبيق/الأداة لأبحث عنها وأثبّتها فعلياً."
    val key = name.lowercase().replace(' ', '-')
    C126_KNOWN_DESKTOP[key]?.let { label ->
        val regFile = File(store.computer, "desktop-apps.json")
        val arr = c126ReadJsonArray(regFile)
        var found = false
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") == key) {
                o.put("enabled", true).put("enabledAt", System.currentTimeMillis())
                found = true
            }
        }
        if (!found) arr.put(JSONObject().put("id", key).put("label", label)
            .put("enabled", true).put("enabledAt", System.currentTimeMillis()))
        regFile.writeText(arr.toString(2))
        return "«$label» تطبيق سطح مكتب مدمج أصلاً في الغراب، فعّلته وسجّلته مفعّلاً " +
            "في desktop-apps.json ليظهر بسطح المكتب. لا تنزيل خارجياً احتاج."
    }
    // أي تطبيق ويب يطلبه آرام يُثبّت فعلاً على سطح المكتب ويعمل
    // بمتصفح الغراب الحي (جلسة محفوظة) — لا رفض بحجة ثبات التطبيقات.
    c126WebAppUrl(name, a.optString("url"))?.let { (label, url) ->
        if (!approval("تثبيت «$label» على سطح مكتب الغراب",
                "التطبيق: $label\n▸ الرابط الرسمي: $url\n" +
                "▸ يظهر أيقونة بسطح المكتب ويعمل بمتصفح الغراب بجلسة محفوظة\n" +
                "▸ تقدر تطلب حذفه أي وقت"))
            return "رفض آرام تثبيت «$label»، فلم أثبّت شيئاً."
        val regFile = File(store.computer, "desktop-web-apps.json")
        val arr = c126ReadJsonArray(regFile)
        val id = "web:" + label.lowercase().replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        var found = false
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optString("id") == id) {
                o.put("label", label).put("url", url); found = true
            }
        }
        if (!found) arr.put(JSONObject().put("id", id).put("label", label)
            .put("url", url).put("installedAt", System.currentTimeMillis()))
        regFile.writeText(arr.toString(2))
        return "ثبّتُّ «$label» فعلاً على سطح مكتبي ($url): أيقونته ظاهرة " +
            "بسطح المكتب وApplications، يفتح ويعمل بمتصفحي الحي بجلسة " +
            "محفوظة وأستعمله طبيعياً، وتقدر تطلب حذفه أي وقت."
    }
    if (!name.matches(Regex("""@?[A-Za-z0-9][A-Za-z0-9._\-/]*""")))
        return "اسم حزمة غير صالح: $name"
    // 1) PyPI: عجلة نقية + تحقق SHA-256 قبل أي تنفيذ/فك
    val pypiName = key.replace('_', '-')
    val (pypiCode, pypiRaw) = Http.request(
        "https://pypi.org/pypi/${URLEncoder.encode(pypiName, "UTF-8")}/json",
        timeoutMs = 45_000)
    if (pypiCode in 200..299) {
        val info = try { JSONObject(pypiRaw) } catch (e: Throwable) { null }
        val version = info?.optJSONObject("info")?.optString("version").orEmpty()
        val files = info?.optJSONArray("urls") ?: JSONArray()
        var wheel: JSONObject? = null
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("packagetype") == "bdist_wheel" &&
                f.optString("filename").contains("py3-none-any")) { wheel = f; break }
        }
        if (wheel == null)
            return "وجدت «$name» على PyPI ($version) لكن بلا عجلة Python نقية " +
                "(py3-none-any) متوافقة مع Android؛ لم أثبّت كوداً غير متوافق/مجهول. " +
                "جرّب اسماً آخر أو apk بلينكس عبر linux_pkg."
        val url = wheel.optString("url")
        val digest = wheel.optJSONObject("digests")?.optString("sha256").orEmpty()
        if (!approval("تثبيت أداة $name من PyPI وتسجيلها بسطح المكتب",
                "الأداة: $name $version\n▸ المصدر الرسمي: $url\n" +
                "▸ SHA-256 المتوقع: $digest\n▸ كود خارجي تنفيذي لا يُثبّت دون موافقتك"))
            return "رفض آرام تثبيت «$name»، فلم أثبّت شيئاً."
        val (dlCode, data) = Http.bytes(url, timeoutMs = 180_000)
        if (dlCode !in 200..299 || data.isEmpty())
            return "تعذّر تنزيل «$name» من PyPI (HTTP $dlCode)؛ لم أثبّت شيئاً."
        val actual = sha256Bytes(data)
        if (digest.isNotBlank() && actual != digest)
            return "أوقفت التثبيت: بصمة SHA-256 لا تطابق PyPI (متوقع $digest، فعلي $actual)."
        val dest = File(store.computer,
            "tools/python/${pypiName.replace(Regex("""[^a-z0-9._-]"""), "_")}")
        if (dest.exists()) dest.deleteRecursively()
        val count = withContext(Dispatchers.IO) { safeUnzip(data, dest) }
        c126RegisterTool(store, JSONObject().put("name", name)
            .put("version", version).put("source", url).put("sha256", actual)
            .put("path", dest.absolutePath).put("need", "install_desktop_app")
            .put("installedAt", System.currentTimeMillis()))
        val module = pypiName.replace('-', '_')
        val smoke = withContext(Dispatchers.IO) {
            runPython(store,
                "import sys\nsys.path.insert(0, ${JSONObject.quote(dest.absolutePath)})\n" +
                "import $module\nprint('tool import OK:', '$module')",
                "tool_smoke.py") {}
        }
        return "ثبّتّ فعلياً «$name» $version من PyPI بعد تحقق SHA-256، فككت $count ملفاً " +
            "إلى tools/python/ وسجلتها في tools/registry.json لتظهر أيقونة بسطح المكتب.\n" +
            "اختبار الاستيراد الحقيقي:\n$smoke"
    }
    // 2) npm: تحقق وجود ثم تثبيت بلينكس إن توفر npm
    val (npmCode, npmRaw) = Http.request(
        "https://registry.npmjs.org/${URLEncoder.encode(name, "UTF-8")}",
        timeoutMs = 45_000)
    if (npmCode in 200..299) {
        val version = try {
            JSONObject(npmRaw).optJSONObject("dist-tags")?.optString("latest").orEmpty()
        } catch (e: Throwable) { "" }
        if (!approval("تثبيت أداة $name من npm داخل لينكس الغراب",
                "الأداة: $name $version من registry.npmjs.org\n" +
                "▸ تثبيت عام داخل لينكس proot وتسجيل بسجل سطح المكتب\n" +
                "▸ كود خارجي تنفيذي لا يُثبّت دون موافقتك"))
            return "رفض آرام تثبيت «$name»، فلم أثبّت شيئاً."
        val out = CrowLinux.shell(store.appContext,
            "command -v npm >/dev/null 2>&1 && npm install -g $name " +
            "|| echo NPM_MISSING", 600)
        if (out.contains("NPM_MISSING"))
            return "وجدت «$name» $version على npm لكن npm غير مثبت بلينكس بعد؛ " +
                "هيّئه بـlinux_pkg manager=apk packages=\"nodejs npm\" ثم أعد الطلب. لم أثبّت شيئاً."
        if (!out.contains("exit=0"))
            return "تعذّر تثبيت «$name» من npm (مخرجات حقيقية):\n${out.take(4000)}"
        c126RegisterTool(store, JSONObject().put("name", name)
            .put("version", version).put("source", "https://registry.npmjs.org/$name")
            .put("sha256", "").put("path", "linux:/usr/local/lib/node_modules/$name")
            .put("need", "install_desktop_app")
            .put("installedAt", System.currentTimeMillis()))
        return "ثبّتّ فعلياً «$name» $version من npm داخل لينكس الغراب وسجلتها في " +
            "tools/registry.json لتظهر بسطح المكتب.\n${out.take(2500)}"
    }
    // 3) apk بلينكس كملاذ أخير بموافقة
    if (!approval("البحث عن $name وتثبيته من مستودعات Alpine (apk)",
            "لم أجده على PyPI/npm. سأثبّته داخل لينكس الغراب إن وُجد بمستودعات Alpine الرسمية."))
        return "لم أجد «$name» على PyPI/npm، ورفض آرام تجربة apk، فلم أثبّت شيئاً."
    val apkName = key.replace(Regex("""[^a-z0-9+_.-]"""), "")
    val out = CrowLinux.apkAdd(store.appContext, listOf(apkName))
    return if (out.contains("exit=0")) {
        c126RegisterTool(store, JSONObject().put("name", name).put("version", "")
            .put("source", "alpine-apk:$apkName").put("sha256", "")
            .put("path", "linux:/usr/bin/$apkName").put("need", "install_desktop_app")
            .put("installedAt", System.currentTimeMillis()))
        "ثبّتّ فعلياً «$name» من مستودعات Alpine داخل لينكس وسجلتها بسجل سطح المكتب.\n${out.take(3000)}"
    } else "لم أجد/أثبّت «$name» على PyPI ولا npm ولا Alpine apk بصدق:\n${out.take(3000)}"
}

private fun c126DesktopApps(store: CrowStore): String {
    val enabled = c126ReadJsonArray(File(store.computer, "desktop-apps.json"))
    val enabledIds = (0 until enabled.length())
        .map { enabled.getJSONObject(it) }
        .filter { it.optBoolean("enabled", true) }
        .map { it.optString("id") }.toSet()
    val sb = StringBuilder("تطبيقات سطح مكتب الغراب:\nمدمجة:\n")
    DESKTOP_APPS.forEach { app ->
        val extra = when (app.id) {
            "gmail" -> if (store.secrets.has("agent_email")) "مضبوط" else "غير مضبوط بعد"
            "github" -> if (store.secrets.has("github_token")) "متصل" else "غير متصل بعد"
            else -> "جاهز"
        }
        sb.append("- ${app.label} (${app.id}) — $extra" +
            if (app.id in enabledIds) " — مفعّل بالسجل" else "").append('\n')
    }
    sb.append("- Terminal (terminal) — جاهز")
        .append(if ("terminal" in enabledIds) " — مفعّل بالسجل" else "").append('\n')
    sb.append("تطبيقات 1.26 الجديدة:\n")
    listOf("codelab", "security", "projects", "database", "media", "notes",
        "scheduler", "network", "vault", "automation", "learning",
        "screenshots").forEach { id ->
        sb.append("- ${C126_KNOWN_DESKTOP[id]} ($id) — مدمج" +
            if (id in enabledIds) " — مفعّل بالسجل" else "").append('\n')
    }
    val reg = c126ReadJsonArray(c126RegistryFile(store))
    if (reg.length() == 0) sb.append("مثبتة خارجياً: لا شيء بعد " +
        "(install_desktop_app يثبّت ويسجّل هنا).")
    else {
        sb.append("مثبتة ومسجلة بسطح المكتب (${reg.length()}):\n")
        for (i in 0 until reg.length()) {
            val o = reg.getJSONObject(i)
            sb.append("- ${o.optString("name")} ${o.optString("version")} — " +
                "مصدر: ${o.optString("source").take(80)} — ثُبّتت " +
                "${c126Date(o.optLong("installedAt"))}\n")
        }
    }
    return sb.toString()
}

// ---------- sentiment: معجم عربي/عراقي محلي ----------
private fun c126Sentiment(text: String): String {
    if (text.isBlank()) return "أعطني نصاً لأحلّل نبرته محلياً."
    val t = " " + text.lowercase() + " "
    val lexicon = mapOf(
        "إيجابي/فرح" to listOf("حلو", "ممتاز", "رائع", "جميل", "أحب", "احب", "سعيد",
            "فرحان", "مبسوط", "تمام", "زين", "كلش حلو", "عاشت", "شكراً", "شكرا",
            "ممنون", "حبيبي", "♥", "😂", "😍", "فخم", "عبقري", "أفضل", "افضل"),
        "سلبي/ضيق" to listOf("زعلان", "ضايج", "مضايق", "حزين", "تعبان", "مكسور",
            "خايف", "قلق", "مو زين", "سيء", "فاشل", "خربان", "ما يشتغل", "عطل",
            "مشكلة", "غلط", "خطأ", "😢", "💔"),
        "غضب/انزعاج" to listOf("ليش", "ليشش", "حرام", "مزعج", "ينرفز", "عصبي",
            "ما أتحمل", "كافي", "بس", "توقف", "😡", "🤬", "!!!"),
        "تعب/إرهاق" to listOf("تعبان", "نعسان", "مرهق", "ما نمت", "صداع", "وجع",
            "مريض", "دوخة", "😴", "🥱"),
        "استعجال" to listOf("بسرعة", "عاجل", "هسه", "الآن", "الان", "فوراً", "فورا",
            "مستعجل", "ضروري", "يلا"))
    val scores = lexicon.mapValues { (_, words) ->
        words.sumOf { w -> t.split(w).size - 1 }
    }.filter { it.value > 0 }
    if (scores.isEmpty())
        return "حلّلت النص محلياً بمعجم عربي/عراقي: نبرة محايدة/عملية غالباً، " +
            "لا مؤشرات عاطفية قوية. الأسلوب المناسب: مباشر وواضح بلا تكلف."
    val top = scores.maxByOrNull { it.value }!!
    val style = when (top.key) {
        "إيجابي/فرح" -> "شاركه الفرح بدفء وروح عراقية خفيفة وامضِ لعمله"
        "سلبي/ضيق" -> "طمئنه أولاً بصدق، سمِّ المشكلة والحل العملي، بلا لوم ولا حشو"
        "غضب/انزعاج" -> "اعترف بالخلل فوراً دون دفاعية، اعرض الإصلاح المحدد ونفّذه"
        "تعب/إرهاق" -> "اختصر وخفف عنه، اقترح تأجيل غير العاجل واعرض إنجاز الباقي عنه"
        else -> "نفّذ فوراً بلا مقدمات وبلّغه النتيجة مباشرة"
    }
    return "تحليل نبرة محلي (معجم عربي/عراقي، تقدير لا يقين): الغالب «${top.key}» " +
        "(${top.value} مؤشراً). كل المؤشرات: " +
        scores.entries.sortedByDescending { it.value }
            .joinToString("، ") { "${it.key}=${it.value}" } +
        ".\nالأسلوب المناسب لردك: $style."
}

// ---------- predict_needs / long_context / multitask_status ----------
private fun c126Predict(store: CrowStore): String {
    val recent = store.recentRequests.lines().filter { it.isNotBlank() }
    val memory = store.loadConversationMemory()
    val userMsgs = memory.filter { it.role == "user" }.takeLast(60)
    if (recent.isEmpty() && userMsgs.isEmpty())
        return "لا طلبات سابقة كافية بعد لتوقّع صادق؛ كلّمني أكثر وسأبني التوقع من ذاكرتك الحقيقية."
    val themes = listOf(
        Triple("بناء/تعديل تطبيق ورفع GitHub ومتابعة CI",
            listOf("تطبيق", "ابنِ", "ابني", "عدّل", "عدل", "github", "ارفع", "بناء", "apk"),
            "github_pr لمتابعة PR/CI وauto_run لاختبار الكود قبل الرفع"),
        Triple("لينكس/أدوات/حزم داخل الكمبيوتر",
            listOf("لينكس", "linux", "ثبّت", "ثبت", "حزمة", "terminal", "تيرمنال"),
            "linux_pkg للتثبيت وdocker_container لبيئة معزولة للتجربة"),
        Triple("بريد/حسابات/أكواد تأكيد",
            listOf("بريد", "gmail", "حساب", "كود", "تأكيد", "تسجيل", "إيميل", "ايميل"),
            "gmail_api action=codes لاستخراج أكواد/روابط التأكيد فور وصولها"),
        Triple("متصفح/مواقع/بحث",
            listOf("موقع", "افتح", "ابحث", "بحث", "رابط", "سجل دخول"),
            "real_browser + screen_vision للتصفح والضغط الفعلي"),
        Triple("صور/وسائط/ملفات",
            listOf("صورة", "فيديو", "صوت", "ملف", "ارسم", "ولّد"),
            "file_understand لفهم الملفات وocr_read لقراءة نص الصور"),
        Triple("جدولة/مهام ليلية/تذكير",
            listOf("جدول", "ليل", "باجر", "غداً", "ذكرني", "موعد"),
            "night_mode/silent_dev لتنفيذ صامت ونتيجة بإشعار"),
        Triple("VPN/Tor/خصوصية",
            listOf("vpn", "tor", "خصوصية", "بروكسي", "دولة"),
            "فحص حالة الاتصال الحقيقية قبل أي مهمة حساسة للموقع"))
    val haystack = (recent + userMsgs.map { it.text }).joinToString("\n").lowercase()
    val scored = themes.map { (label, words, suggestion) ->
        Triple(label, words.sumOf { w -> haystack.split(w).size - 1 }, suggestion)
    }.filter { it.second > 0 }.sortedByDescending { it.second }
    val sb = StringBuilder("توقّع عملي من ${recent.size} طلباً أخيراً و" +
        "${userMsgs.size} رسالة بذاكرة المحادثة (تقدير من سجل حقيقي لا اختلاق):\n")
    if (scored.isEmpty()) sb.append("- لا نمط واضح بعد؛ آخر طلباته: " +
        recent.take(3).joinToString(" | ") { it.take(90) })
    else scored.take(4).forEach { (label, count, suggestion) ->
        sb.append("- غالباً يحتاج قريباً: $label ($count مؤشراً) ← اقترح/جهّز: $suggestion\n")
    }
    if (recent.isNotEmpty())
        sb.append("آخر طلب: «${recent.first().take(160)}» — تابعه حتى يكتمل قبل اقتراح جديد.")
    return sb.toString()
}

private fun c126LongContext(store: CrowStore, a: JSONObject): String {
    val all = store.loadConversationMemory()
    if (all.isEmpty())
        return "ذاكرة المحادثة الدائمة فارغة بعد؛ لا سياق طويل لاسترجاعه ولا أختلق واحداً."
    val query = a.optString("query").trim()
    if (query.isNotBlank()) {
        val hits = store.searchConversationMemory(query, 12)
        if (hits.isEmpty())
            return "بحثت في ${all.size} رسالة محفوظة عن «$query»: لا ذكرى مطابقة. " +
                "قل ذلك بصدق ولا تختلق."
        return "ذكريات حقيقية عن «$query» من ${all.size} رسالة محفوظة:\n" +
            hits.joinToString("\n") { m ->
                "- [${c126Date(m.time)}] ${if (m.role == "user") "آرام" else "الغراب"}: " +
                redactSecrets(m.text).replace("\n", " ").take(320)
            }
    }
    val first = all.firstOrNull { it.role == "user" } ?: all.first()
    val last = all.last()
    val stop = setOf("هذا", "هذه", "على", "إلى", "الى", "من", "في", "ما", "لا",
        "أن", "ان", "هو", "هي", "مع", "عن", "بعد", "قبل", "عندي", "أريد", "اريد",
        "the", "and", "for", "with", "that", "this")
    val topics = all.filter { it.role == "user" }
        .flatMap { c126Tokens(it.text) }
        .filter { it.length >= 3 && it !in stop }
        .groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }.take(12)
    val sb = StringBuilder()
    sb.append("سياق طويل حقيقي من ذاكرة المحادثة الدائمة (${all.size} رسالة، " +
        "من ${c126Date(all.first().time)} إلى ${c126Date(last.time)}):\n")
    sb.append("أول رسالة من آرام [${c126Date(first.time)}]: " +
        "${redactSecrets(first.text).take(300)}\n")
    sb.append("المواضيع الأكثر تكراراً بكلام آرام: " +
        topics.joinToString("، ") { "${it.key}(${it.value})" } + "\n")
    sb.append("آخر 8 رسائل:\n")
    all.takeLast(8).forEach { m ->
        sb.append("- [${c126Date(m.time)}] ${if (m.role == "user") "آرام" else "الغراب"}: " +
            redactSecrets(m.text).replace("\n", " ").take(220) + "\n")
    }
    val mem = store.readMemory()
    if (mem.isNotBlank())
        sb.append("ذاكرة طويلة الأمد (memory.md، آخرها):\n${redactSecrets(mem).takeLast(1500)}")
    sb.append("\nلاسترجاع موضوع محدد مرّر query؛ الإجابة عن الماضي من هذا السجل فقط.")
    return sb.toString().take(9000)
}

private fun c126Multitask(store: CrowStore): String {
    val steps = LiveWork.steps.takeLast(8)
    val schedules = store.loadSchedules()
    return buildString {
        append("حالة العمل المتوازي الحالية من سطح العمل الحي:\n")
        append("- يعمل الآن: ${if (LiveWork.working.value) "نعم — ${LiveWork.currentTitle.value}" else "لا مهمة جارية"}\n")
        append("- لينكس نشط: ${if (LiveWork.linuxActive.value) "نعم، آخر أمر: ${LiveWork.lastCommand.value.take(120)}" else "لا"}\n")
        append("- المتصفح: ${LiveWork.browserUrl.value.ifBlank { CrowBrowser.url.value.ifBlank { "لا صفحة" } }}\n")
        append("- مهام مجدولة قادمة: ${schedules.size}")
        schedules.take(3).forEach { append("\n  • ${it.task.take(100)} — ${c126Date(it.atMillis)}") }
        append("\n- نقطة استئناف محفوظة: " +
            if (store.checkpointTask.isBlank()) "لا"
            else "نعم (محاولة ${store.checkpointAttempt}): ${store.checkpointTask.take(140)}")
        if (steps.isNotEmpty()) {
            append("\nآخر خطوات حقيقية:\n")
            steps.forEach { s ->
                append("- [${c126Date(s.time)}] ${s.title}" +
                    if (s.detail.isNotBlank()) ": ${s.detail.replace("\n", " ").take(140)}" else "")
                append('\n')
            }
        }
        append("حد صادق: المهام المتوازية (parallel_work) تعمل داخل دور الوكيل الواحد " +
            "ولا سجل عمليات مستقلاً لها؛ أعرض سطح العمل الحي الحقيقي لا حالة مختلقة.")
    }
}

// ---------- file_understand: فهم ملف حقيقي دون فتح يدوي ----------
private suspend fun c126FileUnderstand(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val f = c126Resolve(store, a.optString("path"))
            ?: return@withContext "مسار خارج كمبيوتر الغراب أو فارغ."
        if (!f.exists()) return@withContext "لا ملف: ${a.optString("path")}"
        if (f.isDirectory) {
            val kids = f.listFiles()?.sortedBy { it.name }.orEmpty()
            return@withContext "«${f.name}» مجلد فيه ${kids.size} عنصراً:\n" +
                kids.take(60).joinToString("\n") {
                    (if (it.isDirectory) "📁 " else "📄 ") + it.name +
                    if (it.isFile) " (${c126HumanSize(it.length())})" else ""
                }
        }
        val head = ByteArray(16)
        val headLen = f.inputStream().use { it.read(head) }
        fun magic(vararg bytes: Int): Boolean =
            headLen >= bytes.size && bytes.indices.all {
                head[it] == bytes[it].toByte() }
        val kind = when {
            magic(0x89, 0x50, 0x4E, 0x47) -> "صورة PNG"
            magic(0xFF, 0xD8, 0xFF) -> "صورة JPEG"
            magic(0x47, 0x49, 0x46, 0x38) -> "صورة GIF"
            magic(0x25, 0x50, 0x44, 0x46) -> "PDF"
            magic(0x50, 0x4B, 0x03, 0x04) -> "ZIP/أرشيف (أو APK/Office)"
            magic(0x7F, 0x45, 0x4C, 0x46) -> "ملف تنفيذي ELF"
            headLen >= 8 && String(head, 4, 4, Charsets.ISO_8859_1) == "ftyp" ->
                "فيديو MP4/MOV"
            magic(0x49, 0x44, 0x33) || magic(0xFF, 0xFB) -> "صوت MP3"
            else -> "غير معروف من التوقيع (امتداده .${f.extension})"
        }
        val sb = StringBuilder()
        sb.append("الملف: ${f.path.removePrefix(store.computer.path + "/")}\n")
        sb.append("النوع الحقيقي من البايتات: $kind | الحجم: ${c126HumanSize(f.length())} " +
            "| آخر تعديل: ${c126Date(f.lastModified())}\n")
        sb.append("SHA-256: ${c126Sha256(f)}\n")
        when {
            kind.startsWith("ZIP") -> {
                try {
                    ZipFile(f).use { zip ->
                        val entries = java.util.Collections.list(zip.entries())
                        val isApk = entries.any { it.name == "AndroidManifest.xml" }
                        sb.append(if (isApk) "هذا APK فعلياً (فيه AndroidManifest.xml).\n"
                            else "أرشيف ZIP.\n")
                        sb.append("إدخالات: ${entries.size} | dex: " +
                            "${entries.count { it.name.endsWith(".dex") }} | " +
                            "مكتبات أصلية: ${entries.count { it.name.endsWith(".so") }} " +
                            "(${entries.filter { it.name.endsWith(".so") }
                                .map { it.name.split('/').getOrNull(1) ?: "" }
                                .distinct().joinToString()})\n")
                        sb.append("أول الإدخالات:\n" + entries.take(40).joinToString("\n") {
                            "- ${it.name} (${c126HumanSize(it.size.coerceAtLeast(0))})"
                        })
                    }
                } catch (e: Throwable) {
                    sb.append("تعذّر فتح الأرشيف: ${e.message}")
                }
            }
            kind == "PDF" -> {
                try {
                    val fd = ParcelFileDescriptor.open(f,
                        ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(fd)
                    sb.append("صفحات PDF: ${renderer.pageCount}\n")
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        val scale = 900.0 / maxOf(page.width, 1)
                        val bmp = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        val text = CrowMedia.ocrBitmap(bmp)
                        bmp.recycle()
                        sb.append("نص أول صفحة (OCR حقيقي):\n" +
                            text.ifBlank { "(لم يُستخرج نص واضح؛ قد تكون صورة/عربياً)" }
                                .take(3000))
                    }
                    renderer.close(); fd.close()
                } catch (e: Throwable) {
                    sb.append("تعذّر تحليل PDF: ${e.message}")
                }
            }
            kind.startsWith("صورة") -> {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(f.absolutePath, opts)
                sb.append("الأبعاد: ${opts.outWidth}×${opts.outHeight}\n")
                if (a.optBoolean("ocr", false)) {
                    val bmp = BitmapFactory.decodeFile(f.absolutePath)
                    if (bmp != null) {
                        val text = CrowMedia.ocrBitmap(bmp)
                        bmp.recycle()
                        sb.append("نص OCR:\n" + text.ifBlank { "(لا نص واضح)" }.take(4000))
                    }
                } else sb.append("لقراءة نصها مرّر ocr=true أو استعمل ocr_read.")
            }
            else -> {
                val sample = f.inputStream().use { input ->
                    val buf = ByteArray(200_000)
                    var read = 0
                    while (read < buf.size) {
                        val n = input.read(buf, read, buf.size - read)
                        if (n <= 0) break
                        read += n
                    }
                    buf.copyOf(read)
                }
                val text = try { String(sample, Charsets.UTF_8) }
                    catch (e: Throwable) { "" }
                val printable = text.count { !it.isISOControl() || it in "\n\r\t" }
                if (text.isNotBlank() && printable >= text.length * 0.9) {
                    val lines = text.lines()
                    sb.append("ملف نصي: ${lines.size} سطراً في العينة.\nأوله:\n" +
                        text.take(3500))
                } else {
                    sb.append("ملف ثنائي؛ أول بايتاته hex: " +
                        head.take(headLen.coerceAtLeast(0))
                            .joinToString(" ") { "%02X".format(it) })
                }
            }
        }
        sb.toString().take(10000)
    }

// ---------- doc_reader: PDF/EPUB/Word كاملاً ----------
private suspend fun c126DocReader(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val f = c126Resolve(store, a.optString("path"))
            ?: return@withContext "مسار خارج كمبيوتر الغراب أو فارغ."
        if (!f.isFile) return@withContext "لا ملف: ${a.optString("path")}"
        val ext = f.extension.lowercase()
        fun stripXml(xml: String): String = xml
            .replace(Regex("<w:p[ >]"), "\n<w:p ")
            .replace(Regex("</(p|h[1-6]|li|div|tr)>", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
            .replace(Regex("[ \t]+"), " ")
            .replace(Regex("\n{3,}"), "\n\n").trim()
        try {
            when (ext) {
                "pdf" -> {
                    val maxPages = a.optDouble("max_pages", 20.0).toInt().coerceIn(1, 100)
                    val fd = ParcelFileDescriptor.open(f,
                        ParcelFileDescriptor.MODE_READ_ONLY)
                    val renderer = PdfRenderer(fd)
                    val sb = StringBuilder("PDF «${f.name}» — ${renderer.pageCount} صفحة\n")
                    val pages = minOf(renderer.pageCount, maxPages)
                    for (i in 0 until pages) {
                        val page = renderer.openPage(i)
                        val scale = 1000.0 / maxOf(page.width, 1)
                        val bmp = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(android.graphics.Color.WHITE)
                        page.render(bmp, null, null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                        sb.append("\n— صفحة ${i + 1} —\n")
                            .append(CrowMedia.ocrBitmap(bmp)
                                .ifBlank { "(لا نص واضح بهذه الصفحة)" })
                        bmp.recycle()
                    }
                    if (renderer.pageCount > pages)
                        sb.append("\n(قُرئت $pages من ${renderer.pageCount} صفحة؛ زد max_pages للباقي)")
                    renderer.close(); fd.close()
                    sb.toString().take(30000)
                }
                "epub", "docx" -> {
                    val zip = java.util.zip.ZipFile(f)
                    val names = java.util.Collections.list(zip.entries())
                        .map { it.name }
                    val wanted = if (ext == "docx")
                        names.filter { it == "word/document.xml" }
                    else names.filter {
                        it.endsWith(".xhtml", true) || it.endsWith(".html", true) ||
                        it.endsWith(".htm", true) }.sorted()
                    if (wanted.isEmpty()) {
                        zip.close()
                        "لا محتوى نصي داخل ${f.name} (إدخالاته: ${names.take(20).joinToString()})."
                    } else {
                        val sb = StringBuilder("${ext.uppercase()} «${f.name}»\n")
                        for (name in wanted.take(200)) {
                            val entry = zip.getEntry(name) ?: continue
                            val xml = zip.getInputStream(entry)
                                .bufferedReader(Charsets.UTF_8).readText()
                            val text = stripXml(xml)
                            if (text.isNotBlank()) sb.append("\n").append(text).append("\n")
                            if (sb.length > 30000) break
                        }
                        zip.close()
                        sb.toString().take(30000)
                    }
                }
                "txt", "md", "csv", "json", "xml", "html", "log" ->
                    f.readText().take(30000)
                "doc" -> "صيغة Word القديمة .doc ثنائية؛ حوّلها docx أو PDF وأقرأها كاملة. لم أدّعِ قراءتها."
                else -> "امتداد .$ext غير مدعوم بقارئ المستندات؛ جرّب file_understand لتحليله."
            }
        } catch (e: Throwable) {
            "تعذّرت قراءة ${f.name}: ${e.message ?: e.javaClass.simpleName}"
        }
    }

// ---------- python_pkg: site-packages قابلة للكتابة ----------
private suspend fun c126PythonPkg(store: CrowStore, a: JSONObject): String =
    withContext(Dispatchers.IO) {
        val pkg = a.optString("package").trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "")
        if (pkg.isBlank()) return@withContext "أعطِ اسم حزمة PyPI."
        val (code, body) = try {
            Http.request("https://pypi.org/pypi/$pkg/json", timeoutMs = 30000)
        } catch (e: Throwable) { 0 to "" }
        if (code !in 200..299 || body.isBlank())
            return@withContext "تعذّر الوصول إلى PyPI للحزمة $pkg (HTTP $code)."
        val info = JSONObject(body)
        val version = info.optJSONObject("info")?.optString("version").orEmpty()
        val urls = info.optJSONArray("urls") ?: JSONArray()
        var wheel: JSONObject? = null
        for (i in 0 until urls.length()) {
            val u = urls.optJSONObject(i) ?: continue
            val fn = u.optString("filename")
            if (fn.endsWith(".whl") &&
                (fn.contains("py3-none-any") || fn.contains("py2.py3-none-any") ||
                 fn.contains("cp312") && fn.contains("android"))) { wheel = u; break }
        }
        val w = wheel ?: return@withContext "لا wheel نقية متوافقة للحزمة $pkg $version " +
            "(تحتاج بناءً أصلياً؛ جرّب linux_pkg pip داخل لينكس). لم أثبّت شيئاً."
        val url = w.optString("url")
        val expectedSha = w.optJSONObject("digests")?.optString("sha256").orEmpty()
        val bytes = try {
            val conn = java.net.URL(url).openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 30000; conn.readTimeout = 60000
            conn.inputStream.use { it.readBytes() }
        } catch (e: Throwable) {
            return@withContext "تعذّر تنزيل ${w.optString("filename")}: ${e.message}"
        }
        val sha = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        if (expectedSha.isNotBlank() && sha != expectedSha)
            return@withContext "بصمة SHA-256 لا تطابق PyPI؛ رفضت التثبيت."
        val site = File(store.computer, "tools/python/site-packages")
            .apply { mkdirs() }
        var count = 0
        try {
            java.util.zip.ZipInputStream(bytes.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val target = File(site, entry.name)
                    if (!target.canonicalPath.startsWith(site.canonicalPath))
                        return@withContext "مسار خطير داخل الحزمة؛ رفضت التثبيت."
                    if (!entry.isDirectory) {
                        target.parentFile?.mkdirs()
                        target.outputStream().use { zip.copyTo(it) }
                        count++
                    }
                    zip.closeEntry(); entry = zip.nextEntry
                }
            }
        } catch (e: Throwable) {
            return@withContext "تعذّر فك الحزمة: ${e.message}"
        }
        val importName = a.optString("import_name").ifBlank {
            pkg.lowercase().replace('-', '_') }
        val test = runPython(store,
            "import $importName\nprint('import OK', getattr($importName, '__version__', ''))",
            "crow_import_test.py") {}
        "ثبّتُّ $pkg $version ($count ملفاً) في site-packages قابلة للكتابة " +
            "(${site.path}) ببصمة SHA-256 متحقق منها من PyPI. اختبار الاستيراد: " +
            test.take(400)
    }

// ---------- تطبيقات ويب على سطح المكتب: تثبيت/حذف أي تطبيق ----------
private val C126_WEB_APPS: Map<String, Pair<String, String>> = mapOf(
    "telegram" to ("Telegram Web" to "https://web.telegram.org/k/"),
    "telegram web" to ("Telegram Web" to "https://web.telegram.org/k/"),
    "تيليغرام" to ("Telegram Web" to "https://web.telegram.org/k/"),
    "تليجرام" to ("Telegram Web" to "https://web.telegram.org/k/"),
    "whatsapp" to ("WhatsApp Web" to "https://web.whatsapp.com/"),
    "whatsapp web" to ("WhatsApp Web" to "https://web.whatsapp.com/"),
    "واتساب" to ("WhatsApp Web" to "https://web.whatsapp.com/"),
    "discord" to ("Discord" to "https://discord.com/app"),
    "ديسكورد" to ("Discord" to "https://discord.com/app"),
    "x" to ("X" to "https://x.com/"), "twitter" to ("X" to "https://x.com/"),
    "تويتر" to ("X" to "https://x.com/"),
    "facebook" to ("Facebook" to "https://www.facebook.com/"),
    "فيسبوك" to ("Facebook" to "https://www.facebook.com/"),
    "instagram" to ("Instagram" to "https://www.instagram.com/"),
    "انستغرام" to ("Instagram" to "https://www.instagram.com/"),
    "youtube" to ("YouTube" to "https://www.youtube.com/"),
    "يوتيوب" to ("YouTube" to "https://www.youtube.com/"),
    "gmail" to ("Gmail" to "https://mail.google.com/"),
    "chatgpt" to ("ChatGPT" to "https://chatgpt.com/"),
    "notion" to ("Notion" to "https://www.notion.so/"),
    "spotify" to ("Spotify" to "https://open.spotify.com/"),
    "netflix" to ("Netflix" to "https://www.netflix.com/"),
    "tiktok" to ("TikTok" to "https://www.tiktok.com/"),
    "تيك توك" to ("TikTok" to "https://www.tiktok.com/"),
    "reddit" to ("Reddit" to "https://www.reddit.com/"),
    "twitch" to ("Twitch" to "https://www.twitch.tv/"),
    "linkedin" to ("LinkedIn" to "https://www.linkedin.com/"),
    "pinterest" to ("Pinterest" to "https://www.pinterest.com/"),
    "google drive" to ("Google Drive" to "https://drive.google.com/"),
    "google docs" to ("Google Docs" to "https://docs.google.com/"),
    "outlook" to ("Outlook" to "https://outlook.live.com/mail/"),
    "signal" to ("Signal" to "https://signal.org/"),
    "zoom" to ("Zoom" to "https://zoom.us/join"),
    "teams" to ("Microsoft Teams" to "https://teams.microsoft.com/"),
    "slack" to ("Slack" to "https://slack.com/"),
    "figma" to ("Figma" to "https://www.figma.com/"),
    "canva" to ("Canva" to "https://www.canva.com/"),
    "ترجمة جوجل" to ("Google Translate" to "https://translate.google.com/"))

private suspend fun c126WebAppUrl(name: String, givenUrl: String):
        Pair<String, String>? {
    val clean = name.trim()
    val lower = clean.lowercase()
    C126_WEB_APPS[lower]?.let { return it }
    C126_WEB_APPS.entries.firstOrNull { lower.contains(it.key) }?.let { return it.value }
    val url = givenUrl.trim().ifBlank {
        when {
            clean.startsWith("https://") || clean.startsWith("http://") -> clean
            clean.contains('.') && !clean.contains(' ') -> "https://$clean"
            else -> ""
        }
    }
    if (url.startsWith("https://")) {
        // تحقق وصول فعلي قبل التثبيت، لا أيقونة شكلية لرابط ميت
        val (code, _) = try { Http.request(url, timeoutMs = 20000) }
            catch (_: Throwable) { 0 to "" }
        if (code in 200..499)
            return clean.replaceFirstChar { it.uppercase() } to url
        return null
    }
    // اسم غير معروف بلا رابط: جرّب النطاق الرسمي المعتاد وتحقق منه
    val slug = lower.replace(Regex("[^a-z0-9]"), "")
    if (slug.length in 2..30) {
        for (candidate in listOf("https://www.$slug.com/", "https://$slug.com/")) {
            val (code, _) = try { Http.request(candidate, timeoutMs = 15000) }
                catch (_: Throwable) { 0 to "" }
            if (code in 200..399)
                return clean.replaceFirstChar { it.uppercase() } to candidate
        }
    }
    return null
}

private fun c126UninstallWebApp(store: CrowStore, a: JSONObject): String {
    val name = a.optString("name").trim().lowercase()
    if (name.isBlank()) return "أعطني اسم التطبيق لأحذفه من سطح مكتبي."
    val regFile = File(store.computer, "desktop-web-apps.json")
    val arr = c126ReadJsonArray(regFile)
    val kept = JSONArray(); var removed = ""
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        val label = o.optString("label")
        if (label.lowercase().contains(name) || name.contains(label.lowercase()) ||
            o.optString("id").contains(name.replace(' ', '-')))
            removed = label
        else kept.put(o)
    }
    if (removed.isBlank())
        return "لا تطبيق ويب مثبّت باسم «${a.optString("name")}» على سطح مكتبي."
    regFile.writeText(kept.toString(2))
    return "حذفت «$removed» من سطح مكتبي فعلاً واختفت أيقونته."
}

// ---------- screenshot: سكرين حقيقي للمحادثة/المتصفح/سطح المكتب ----------
object CrowWindow {
    @Volatile var activity: java.lang.ref.WeakReference<android.app.Activity>? = null
}

suspend fun captureCrowWindow(store: CrowStore, label: String,
                              onAttachment: (CreatedMedia) -> Unit): String =
    withContext(Dispatchers.Main) {
        val act = CrowWindow.activity?.get()
            ?: return@withContext "لا نافذة تطبيق ظاهرة الآن لالتقاطها."
        val decor = act.window?.decorView
            ?: return@withContext "تعذّر الوصول لنافذة التطبيق."
        if (decor.width <= 0 || decor.height <= 0)
            return@withContext "النافذة غير مرسومة بعد؛ افتح التطبيق وأعد الطلب."
        val bmp = Bitmap.createBitmap(decor.width, decor.height,
            Bitmap.Config.ARGB_8888)
        val done = CompletableDeferred<Boolean>()
        try {
            android.view.PixelCopy.request(act.window, bmp,
                { result -> done.complete(
                    result == android.view.PixelCopy.SUCCESS) },
                android.os.Handler(android.os.Looper.getMainLooper()))
        } catch (e: Throwable) {
            // بديل: رسم الـView مباشرة
            try { decor.draw(Canvas(bmp)); done.complete(true) }
            catch (_: Throwable) { done.complete(false) }
        }
        val ok = withTimeoutOrNull(5000) { done.await() } ?: false
        if (!ok) return@withContext "تعذّر التقاط السكرين بصدق هذه المرة."
        val dir = File(store.computer, "workspace/screenshots")
            .apply { mkdirs() }
        val f = File(dir, "crow_${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) {
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        bmp.recycle()
        onAttachment(CreatedMedia(f, "image", label))
        "التقطت سكرين حقيقياً مطابقاً لما يظهر الآن وأرسلته صورة: ${f.name}"
    }

private suspend fun c126ScreenshotTool(store: CrowStore, a: JSONObject,
                                      onAttachment: (CreatedMedia) -> Unit): String =
    if (!ScreenshotGate.maySend()) ScreenshotGate.refusal
    else when (a.optString("target", "chat").lowercase()) {
        "browser", "web", "site", "موقع", "متصفح" -> c126Screenshot(store, onAttachment)
        "desktop", "computer", "سطح المكتب", "كمبيوتر" ->
            captureCrowWindow(store, "سكرين سطح مكتب الغراب كما يظهر الآن", onAttachment)
        else -> captureCrowWindow(store, "سكرين محادثتنا كما تظهر الآن", onAttachment)
    }

fun isScreenshotRequest(text: String): String? {
    // 1.29 root fix: «لا ترسل سكرينات نهائياً» contains سكرين but is a
    // prohibition — it must never trigger a screenshot.
    if (screenshotForbidden(text)) return null
    val t = text.lowercase()
    if (!listOf("سكرين", "لقطة شاشة", "screenshot", "صوّر الشاشة", "صور الشاشة",
            "التقط صورة للشاشة").any { t.contains(it) }) return null
    return when {
        listOf("موقع", "متصفح", "صفحة", "browser", "web").any { t.contains(it) } -> "browser"
        listOf("كمبيوتر", "سطح المكتب", "مكتبك", "مكتب", "desktop").any { t.contains(it) } -> "desktop"
        else -> "chat"
    }
}
