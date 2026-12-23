package com.thecrow.app

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.StatFs
import android.util.Base64
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlin.concurrent.thread
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * طبقة أدوات 1.27 الحقيقية للغراب: تحقق ذاتي، قواعد أخطاء، تخطيط، ملف قصد،
 * مراقبة استباقية، مختبر/مكتبة مهارات، تحكم كمبيوتر/أتمتة بصرية فوق WebView
 * الحي، نسخ احتياطي مشفر AES-GCM، تفكير متعدد المسارات، نقد ذاتي، رسم
 * معرفي، بحث دلالي TF-IDF، خدمات محلية (HTTP loopback + SQLite)، موارد،
 * هندسة برمجيات، مختبر أمن دفاعي، أجندة، وبحث موثّق متقاطع.
 *
 * حدود صارمة: لا كشف أسرار أبداً، لا كابتشا/أرقام وهمية/إيميل مؤقت/بطاقات/
 * Metasploit، الأمن مصرّح/دفاعي فقط، Docker الحقيقي وروت الجهاز مستحيلان
 * داخل proot/Android ويُقال ذلك صراحة، لا ادعاء بلا دليل أداة، وكل الحفظ
 * داخل store.computer فقط بمسارات آمنة محققة canonical.
 *
 * دمج الأب: أضف crow127ToolDefs() للأدوات، وادمج CROW127_SENSITIVE في فحص
 * الموافقة، وجرّب crow127Tool(...) (يعيد null لغير أدواته). الأدوات
 * المستثناة من CROW127_SENSITIVE التي فيها فعل حساس (encrypted_backup
 * export/restore، local_services start/sqlite-write، skill_lab create)
 * تطلب الموافقة بنفسها بتفاصيل دقيقة قبل الفعل، فلا بطاقتا موافقة لفعل واحد.
 * كلمة سر النسخة الاحتياطية لا تُحفظ ولا تُسجَّل في أي ملف/سجل هنا.
 */
val CROW127_SENSITIVE: Set<String> = setOf("computer_control", "visual_automation")

private fun c127S(desc: String) = JSONObject().put("type", "string").put("description", desc)
private fun c127N(desc: String) = JSONObject().put("type", "number").put("description", desc)
private fun c127B(desc: String) = JSONObject().put("type", "boolean").put("description", desc)
private fun c127Tool(name: String, desc: String, props: JSONObject,
                     required: List<String> = emptyList()): JSONObject =
    JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", name).put("description", desc)
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", props).put("required", JSONArray(required))))

fun crow127ToolDefs(): JSONArray {
    val all = JSONArray()
    all.put(c127Tool("self_verify",
        "تحقق ذاتي بدليل فعلي قبل أي ادعاء نجاح: file (وجود/حجم/SHA-256/احتواء نص)، hash (مقارنة بصمة متوقعة)، text (احتواء في نص/ملف)، url (HTTP حقيقي + عنوان + بصمة جسم)، network (قدرات الشبكة + حالة Tor/VPN المتحققة)، build (آخر GitHub Actions run إن وُجد توكن)، log (سجل التحققات). كل فحص يُكتب بسجل تحقق دائم",
        JSONObject().put("action", c127S("file/hash/text/url/network/build/log"))
            .put("path", c127S("مسار داخل كمبيوتر الغراب"))
            .put("expected_sha256", c127S("البصمة المتوقعة عند hash/file"))
            .put("contains", c127S("نص يجب أن يوجد"))
            .put("text", c127S("النص عند action=text"))
            .put("url", c127S("رابط عام عند action=url"))
            .put("repo", c127S("owner/name عند action=build")),
        listOf("action")))
    all.put(c127Tool("error_rules",
        "قواعد أخطاء دائمة متعلمة: add (خطأ/سبب/قاعدة/وسوم، وتُربط بـlessons)، list، relevant (قواعد ذات صلة بطلب حالي بدرجة تطابق)، delete",
        JSONObject().put("action", c127S("add/list/relevant/delete"))
            .put("error", c127S("الخطأ")).put("cause", c127S("السبب"))
            .put("rule", c127S("القاعدة المستقبلية")).put("tags", c127S("وسوم مفصولة بفواصل"))
            .put("query", c127S("الطلب الحالي عند relevant"))
            .put("id", c127S("معرف القاعدة عند delete")),
        listOf("action")))
    all.put(c127Tool("task_planner",
        "مخطط مهام حقيقي: plan يقسّم الهدف لخطوات باعتماديات ومستويات متوازية ومسار حرج ومراجعة مستقلة إلزامية ويحفظ الخطة، show/status يعرض النشطة، complete يعلّم خطوة منجزة بدليل",
        JSONObject().put("action", c127S("plan/show/status/complete"))
            .put("goal", c127S("الهدف عند plan"))
            .put("steps", c127S("JSON اختياري: [{\"title\":\"..\",\"depends\":[0],\"risk\":\"low|med|high\"}]"))
            .put("step", c127N("رقم الخطوة عند complete (يبدأ 1)"))
            .put("evidence", c127S("دليل إنجاز الخطوة")),
        listOf("action")))
    all.put(c127Tool("intent_profile",
        "ملف قصد آرام من محادثته الدائمة إحصائياً بصدق: أسلوب عراقي، مواضيع طلبات متكررة، عبارات متكررة، وتفضيلات صريحة منقاة من الأسرار فقط. learn/show/add_preference",
        JSONObject().put("action", c127S("learn/show/add_preference"))
            .put("preference", c127S("تفضيل صريح قاله آرام عند add_preference")),
        listOf("action")))
    all.put(c127Tool("proactive_watch",
        "مراقبة استباقية فعلية: add_url/remove/list لروابط مراقبة ببصمة محتوى، check يفحص مهام معلقة ونقطة استئناف وجدولة قريبة وتغيّر hash الروابط وبناء GitHub إن وُجد توكن ومستودع مراقب",
        JSONObject().put("action", c127S("check/list/add_url/remove/watch_repo"))
            .put("url", c127S("رابط عام للمراقبة")).put("label", c127S("اسم الرابط"))
            .put("repo", c127S("owner/name لمراقبة بنائه")),
        listOf("action")))
    all.put(c127Tool("skill_lab",
        "مختبر مهارات: create مهارة من نجاح فعلي (اسم/وصف/تعليمات/متى تُستعمل) بعد اختبار بنيتها وقواعدها وحفظها مهارة مفعّلة حقيقية وتسجيلها بسجل سطح المكتب، test يفحص الجودة دون حفظ، list. الحفظ بموافقة آرام",
        JSONObject().put("action", c127S("create/test/list"))
            .put("name", c127S("اسم المهارة")).put("description", c127S("وصفها"))
            .put("instructions", c127S("تعليماتها التنفيذية"))
            .put("when_to_use", c127S("متى تُستعمل"))
            .put("from_success", c127S("النجاح الفعلي الذي وُلدت منه")),
        listOf("action")))
    all.put(c127Tool("computer_control",
        "تحكم كمبيوتر حقيقي فوق WebView الغراب الحالي: mouse_move/click (نص أو x,y نسبي)/type/key (Enter/Tab/Escape/Backspace/أسهم)/scroll/screenshot/elements/info. الماوس يتحرك للعنصر الحقيقي (يحتاج موافقة آرام)",
        JSONObject().put("action", c127S("mouse_move/click/type/key/scroll/screenshot/elements/info"))
            .put("text", c127S("نص العنصر عند click أو النص المكتوب عند type"))
            .put("x", c127N("إحداثي نسبي 0..1")).put("y", c127N("إحداثي نسبي 0..1"))
            .put("key", c127S("Enter/Tab/Escape/Backspace/ArrowDown/ArrowUp"))
            .put("selector", c127S("محدد CSS للحقل عند type"))
            .put("submit", c127B("إرسال بعد الكتابة"))
            .put("direction", c127S("down/up عند scroll"))
            .put("amount", c127N("مقدار التمرير بالبكسل (افتراضي 600)")),
        listOf("action")))
    all.put(c127Tool("encrypted_backup",
        "نسخ احتياطي مشفر فعلي AES-256-GCM بمفتاح مشتق PBKDF2 من كلمة سر (لا تُحفظ ولا تُسجل) مع manifest بصمات SHA-256 واستبعاد الأسرار: export/list/verify/restore. export وrestore بموافقة آرام، وقبل الاستعادة تُصنع نسخة قبل-استعادة مشفرة بنفس كلمة السر",
        JSONObject().put("action", c127S("export/list/verify/restore"))
            .put("password", c127S("كلمة سر النسخة (8+ أحرف، لا تُحفظ أبداً)"))
            .put("file", c127S("اسم ملف النسخة عند verify/restore"))
            .put("label", c127S("وصف اختياري عند export")),
        listOf("action")))
    all.put(c127Tool("multi_path_reasoning",
        "تفكير متعدد المسارات بتقييم حتمي متوازٍ: مسارات مرشحة تُقيَّم بدليل/مخاطر/كلفة/قابلية عكس ويُختار الأفضل مع البديل وما يغيّر القرار. أعطِ paths JSON أو goal لتوليد مسارات قياسية",
        JSONObject().put("goal", c127S("الهدف"))
            .put("paths", c127S("JSON: [{\"name\":\"..\",\"evidence\":0-10,\"risk\":0-10,\"cost\":0-10,\"reversible\":true,\"note\":\"..\"}]"))))
    all.put(c127Tool("self_critique",
        "نقد ذاتي قبل التسليم: يفحص مسودة/ادعاءات مقابل أدلة مرفقة (ادعاءات مطلقة بلا دليل، أرقام بلا مصدر، وعود معلقة، أسرار، ادعاء روت/Docker/Metasploit) ويعيد حكم جاهز/يحتاج دليل مع ثغرات محددة",
        JSONObject().put("text", c127S("المسودة أو الادعاءات"))
            .put("evidence", c127S("الأدلة الفعلية: روابط/بصمات/نتائج أدوات")),
        listOf("text")))
    all.put(c127Tool("knowledge_graph",
        "رسم معرفي محلي حقيقي: build يبنيه من مشاريع/مهارات/قواعد أخطاء/تفضيلات/ملفات/أجندة، query يسترجع جيران عقدة وعلاقاتها، add_node/add_edge/stats",
        JSONObject().put("action", c127S("build/query/add_node/add_edge/stats"))
            .put("query", c127S("اسم/كلمة العقدة عند query"))
            .put("from", c127S("عقدة المصدر عند add_edge"))
            .put("to", c127S("عقدة الهدف عند add_edge"))
            .put("relation", c127S("نوع العلاقة"))
            .put("label", c127S("اسم العقدة عند add_node"))
            .put("kind", c127S("نوع العقدة")),
        listOf("action")))
    all.put(c127Tool("semantic_files",
        "بحث ملفات دلالي محلي TF-IDF حقيقي مع تطبيع عربي ومرادفات عربية/عراقية (ليس تضمينات عصبية ويُقال ذلك): index/search/status في workspace/projects/memory",
        JSONObject().put("action", c127S("index/search/status"))
            .put("query", c127S("سؤال البحث بالمعنى"))
            .put("rebuild", c127B("إعادة بناء الفهرس قبل البحث")),
        listOf("action")))
    all.put(c127Tool("local_services",
        "خدمات محلية حقيقية: خادم HTTP على 127.0.0.1 فقط (start بموافقة آرام/stop/status/test بطلب فعلي) يعرض حالة وملفات كمبيوتر الغراب بأمان، وSQLite API محلية (sqlite_query SELECT فقط، sqlite_exec كتابة بموافقة). يموت مع العملية، لا نفق خارجي",
        JSONObject().put("action", c127S("start/stop/status/test/sqlite_query/sqlite_exec"))
            .put("port", c127N("المنفذ 1024..65535 (افتراضي 8765)"))
            .put("sql", c127S("SQL عند sqlite_query/sqlite_exec")),
        listOf("action")))
    all.put(c127Tool("visual_automation",
        "أتمتة بصرية فوق الصفحة الحالية: see (عناصر DOM بإحداثيات)، click/type/scroll، verify (تحقق بعد الفعل بنص/محدد)، sequence (خطوات JSON متتابعة مع تحقق بعد كل خطوة وتقرير فرق الحالة). يحتاج موافقة آرام",
        JSONObject().put("action", c127S("see/click/type/scroll/verify/sequence"))
            .put("text", c127S("نص العنصر/الكتابة/التحقق"))
            .put("x", c127N("إحداثي نسبي")).put("y", c127N("إحداثي نسبي"))
            .put("selector", c127S("محدد CSS"))
            .put("direction", c127S("down/up"))
            .put("steps", c127S("JSON عند sequence: [{\"action\":\"click\",\"text\":\"..\",\"expect\":\"..\"}]")),
        listOf("action")))
    all.put(c127Tool("resource_manager",
        "مدير موارد فعلي: ذاكرة/بطارية/شبكة/تخزين/معالج من نظام Android وتوصية درجة توازٍ آمنة محسوبة منها",
        JSONObject().put("action", c127S("status/recommend"))))
    all.put(c127Tool("software_engineer",
        "مهندس برمجيات فاحص: inspect مشروع (لغات/بنية/imports مشبوهة/مراجع/TODO/اختبارات/أكبر ملفات) وخطة إصلاح من النتائج وحفظ تقرير، ci حالة بناء GitHub إن وُجد توكن",
        JSONObject().put("action", c127S("inspect/ci"))
            .put("path", c127S("مجلد المشروع داخل كمبيوتر الغراب"))
            .put("repo", c127S("owner/name عند ci")),
        listOf("action")))
    all.put(c127Tool("security_lab",
        "مختبر أمن مصرّح/دفاعي فقط: analyze_file/analyze_code تحليل ثابت (أسرار مضمنة دون كشف قيمها، تشفير ضعيف، cleartext، WebView خطر، SQL concat، مكونات مصدّرة)، headers فحص ترويسات أمان رابط عام أو نص ترويسات. بلا Metasploit ولا استغلال ولا تجاوز حواجز",
        JSONObject().put("action", c127S("analyze_file/analyze_code/headers"))
            .put("path", c127S("ملف داخل كمبيوتر الغراب"))
            .put("code", c127S("كود للتحليل")).put("filename", c127S("اسم الملف للسياق"))
            .put("url", c127S("رابط عام عند headers"))
            .put("headers_text", c127S("نص ترويسات محفوظة بديلاً عن url")),
        listOf("action")))
    all.put(c127Tool("skill_library",
        "مكتبة مهارات الغراب الحقيقية: list/enable/disable/record (تسجيل نجاح/فشل استعمال)/stats بمعدلات نجاح فعلية",
        JSONObject().put("action", c127S("list/enable/disable/record/stats"))
            .put("skill", c127S("اسم أو معرف المهارة"))
            .put("success", c127B("نجح الاستعمال عند record")),
        listOf("action")))
    all.put(c127Tool("agenda",
        "أجندة ذاتية دائمة: add (عنوان/أولوية/مشروع/استحقاق)/list (مع جدولة ومهام معلقة)/today/complete/remove/followup (متابعات مستحقة/متأخرة)",
        JSONObject().put("action", c127S("add/list/today/complete/remove/followup"))
            .put("title", c127S("عنوان البند")).put("project", c127S("المشروع"))
            .put("priority", c127S("high/medium/low"))
            .put("delay_minutes", c127N("الاستحقاق بعد كم دقيقة"))
            .put("id", c127S("معرف البند عند complete/remove")),
        listOf("action")))
    all.put(c127Tool("deep_research_verified",
        "بحث موثّق متقاطع: عدة صياغات بحث حقيقية، تجميع بالمصدر/النطاق، فتح أقوى مصدرين للتحقق من احتواء مصطلحات السؤال، وتصنيف كل نتيجة مؤكد/محتمل/ظن بعدد النطاقات المستقلة المتقاطعة مع روابطها",
        JSONObject().put("query", c127S("سؤال البحث")),
        listOf("query")))
    return all
}

fun crow127PromptNote(): String =
    "\nأدوات 1.27 الحقيقية عندك واستعملها فعلاً لا وصفاً: self_verify (تحقق بدليل قبل ادعاء أي نجاح: ملف/بصمة/نص/رابط/شبكة/بناء وسجل تحقق)، " +
    "error_rules (قواعد أخطائك الدائمة؛ راجع relevant قبل مهام مشابهة وسجّل كل تصحيح)، task_planner (خطة باعتماديات وتوازٍ ومراجعة مستقلة قبل المهام الكبيرة)، " +
    "intent_profile (أسلوب آرام العراقي وطلباته المتكررة وتفضيلاته الصريحة من المحادثة، إحصاء صادق لا قراءة أفكار)، proactive_watch (مهام معلقة/روابط مراقبة ببصمة/بناء GitHub)، " +
    "skill_lab وskill_library (اصنع مهارة من كل نجاح حقيقي بعد اختبارها وسجّل نجاح/فشل استعمالها)، computer_control وvisual_automation (ماوس/كيبورد/تمرير/لقطة/عناصر DOM وتحقق بعد كل فعل فوق متصفحك الحي بموافقة آرام)، " +
    "encrypted_backup (نسخة AES-GCM بكلمة سر لا تُحفظ، manifest بصمات، استبعاد أسرار، استعادة بموافقة ونسخة قبلها)، multi_path_reasoning (مسارات مقيّمة بدليل/مخاطر/كلفة قبل القرارات المهمة)، " +
    "self_critique (افحص ادعاءاتك وأدلتك قبل التسليم)، knowledge_graph (علاقات مشاريع/أخطاء/تفضيلات/ملفات)، semantic_files (TF-IDF بمرادفات عراقية، ليس تضمينات عصبية)، " +
    "local_services (HTTP على 127.0.0.1 فقط + SQLite، start بموافقة، يموت مع العملية)، resource_manager (ذاكرة/بطارية/شبكة/تخزين وتوصية توازٍ)، " +
    "software_engineer (فحص مشروع/imports/اختبارات/خطة إصلاح/CI)، security_lab (تحليل ثابت مصرّح/دفاعي وترويسات، بلا Metasploit ولا استغلال)، " +
    "agenda (جدولك الذاتي وأولوياتك ومتابعاتك)، deep_research_verified (بحث متعدد الصياغات متقاطع النطاقات وتصنيف مؤكد/محتمل/ظن بروابط). " +
    "حدود لا تتجاوزها أبداً: لا تكشف سراً/توكن/كلمة سر (ولا كلمة سر النسخة الاحتياطية)، لا كابتشا ولا أرقام وهمية ولا إيميل مؤقت ولا بطاقات ولا Metasploit، " +
    "الأمن مصرّح/دفاعي فقط، Docker الحقيقي وروت الجهاز مستحيلان داخل proot/Android فسمِّ الحد واعرض البديل العامل، " +
    "الأفعال الحساسة بموافقة آرام، ولا ادعاء بلا نتيجة أداة حقيقية — تحقق بـself_verify وانتقد نفسك بـself_critique قبل أن تقول «تم»."

/** يعيد null إن لم يكن الاسم من أدوات 1.27، وإلا نتيجة التنفيذ الحقيقية. */
suspend fun crow127Tool(store: CrowStore, name: String, a: JSONObject,
                        approval: suspend (String, String) -> Boolean,
                        onAttachment: (CreatedMedia) -> Unit): String? {
    val known = setOf("self_verify", "error_rules", "task_planner", "intent_profile",
        "proactive_watch", "skill_lab", "computer_control", "encrypted_backup",
        "multi_path_reasoning", "self_critique", "knowledge_graph", "semantic_files",
        "local_services", "visual_automation", "resource_manager", "software_engineer",
        "security_lab", "skill_library", "agenda", "deep_research_verified")
    if (name !in known) return null
    LiveWork.log("أداة 1.27: $name", crow127Sanitize(a.toString()).take(400), "tool")
    return try {
        when (name) {
            "self_verify" -> c127SelfVerify(store, a)
            "error_rules" -> c127ErrorRules(store, a)
            "task_planner" -> c127TaskPlanner(store, a)
            "intent_profile" -> c127IntentProfile(store, a)
            "proactive_watch" -> c127ProactiveWatch(store, a)
            "skill_lab" -> c127SkillLab(store, a, approval)
            "computer_control" -> c127ComputerControl(store, a, onAttachment)
            "encrypted_backup" -> c127EncryptedBackup(store, a, approval, onAttachment)
            "multi_path_reasoning" -> c127MultiPath(store, a)
            "self_critique" -> c127SelfCritique(store, a)
            "knowledge_graph" -> c127KnowledgeGraph(store, a)
            "semantic_files" -> c127SemanticFiles(store, a)
            "local_services" -> c127LocalServices(store, a, approval)
            "visual_automation" -> c127VisualAutomation(store, a)
            "resource_manager" -> c127ResourceManager(store, a)
            "software_engineer" -> c127SoftwareEngineer(store, a)
            "security_lab" -> c127SecurityLab(store, a)
            "skill_library" -> c127SkillLibrary(store, a)
            "agenda" -> c127Agenda(store, a)
            "deep_research_verified" -> c127DeepResearch(store, a)
            else -> null
        }
    } catch (e: Throwable) {
        "تعذّر تنفيذ $name: ${crow127Sanitize(e.message ?: e.javaClass.simpleName)}. لم أدّعِ نجاحاً؛ جرّب مدخلات أخرى أو أرسل لقطة الخطأ."
    }
}

// ---------- دوال نقية قابلة للاختبار ----------

/** تطبيع عربي: تشكيل/تطويل/همزات/ى/ة/أرقام عربية، وحروف صغيرة. */
fun crow127NormalizeArabic(text: String): String {
    val sb = StringBuilder()
    for (ch in text.lowercase()) {
        sb.append(when (ch) {
            'إ', 'أ', 'آ', 'ٱ' -> 'ا'
            'ى' -> 'ي'
            'ة' -> 'ه'
            'ؤ' -> 'و'
            'ئ' -> 'ي'
            'ـ' -> continue
            in '٠'..'٩' -> ('0' + (ch - '٠'))
            in '۰'..'۹' -> ('0' + (ch - '۰'))
            else -> ch
        })
    }
    return sb.toString().replace(Regex("[ً-ٰٟ]"), "")
}

private val C127_STOP = setOf("في", "من", "الي", "على", "ان", "ما", "لا", "هو", "هي",
    "هذا", "هذه", "ذلك", "مع", "عن", "بعد", "قبل", "عند", "لدى", "بين", "غير",
    "كل", "اي", "كان", "يكون", "تم", "قد", "لقد", "او", "ام", "ثم", "حتى", "اذا",
    "لو", "كي", "ذو", "ذات", "نحو", "لدى", "لدي", "عليه", "فيه", "منه", "به",
    "the", "a", "an", "of", "to", "in", "is", "and", "or", "for", "on", "with",
    "شو", "شنو", "شلون", "ليش", "وين", "هسه", "اريد", "اكدر", "اريدك", "سوي",
    "سويلّي", "سويني", "يعني", "ترا", "كلش", "هواي", "خوش", "زين", "هيج")

/** رموز نص مطبعة بلا كلمات وقف، طول >=2 (أو رقم). */
fun crow127Tokens(text: String): List<String> =
    crow127NormalizeArabic(text).split(Regex("[^\\p{L}\\p{N}]+"))
        .filter { it.length >= 2 && it !in C127_STOP }

private val C127_SYNONYMS: Map<String, List<String>> = mapOf(
    "تطبيق" to listOf("برنامج", "app", "application", "اندرويد", "android"),
    "برنامج" to listOf("تطبيق", "app", "software"),
    "خطا" to listOf("مشكله", "عطل", "error", "bug", "فشل", "exception"),
    "مشكله" to listOf("خطا", "عطل", "error", "issue"),
    "بناء" to listOf("build", "تجميع", "compile", "ci", "apk"),
    "ملف" to listOf("file", "مستند", "document"),
    "صوره" to listOf("image", "picture", "photo", "رسم"),
    "فيديو" to listOf("video", "مقطع", "clip"),
    "صوت" to listOf("audio", "voice", "تسجيل"),
    "بحث" to listOf("search", "استعلام", "query"),
    "كود" to listOf("code", "برمجه", "script"),
    "امان" to listOf("امن", "security", "حمايه"),
    "امن" to listOf("امان", "security", "حمايه"),
    "شبكه" to listOf("network", "انترنت", "internet", "اتصال"),
    "ذاكره" to listOf("memory", "تذكر", "حفظ"),
    "مهاره" to listOf("skill", "قدره"),
    "مشروع" to listOf("project", "مستودع", "repo"),
    "مستودع" to listOf("repo", "repository", "github", "مشروع"),
    "سرعه" to listOf("اداء", "performance", "بطيء", "ثقيل"),
    "اداء" to listOf("سرعه", "performance"),
    "واجهه" to listOf("ui", "شاشه", "تصميم", "interface"),
    "شاشه" to listOf("screen", "واجهه", "display"),
    "قاعده" to listOf("database", "sqlite", "بيانات"),
    "بيانات" to listOf("data", "database"),
    "نسخه" to listOf("backup", "احتياطي", "copy"),
    "كلمه" to listOf("password", "سر"),
    "حساب" to listOf("account", "تسجيل", "دخول"),
    "رابط" to listOf("url", "link", "موقع"),
    "موقع" to listOf("site", "website", "رابط"),
    "هاتف" to listOf("phone", "موبايل", "جوال", "جهاز"),
    "جهاز" to listOf("device", "هاتف"),
    "مهمه" to listOf("task", "شغل", "عمل"),
    "خطه" to listOf("plan", "تخطيط", "خطوات"),
    "اختبار" to listOf("test", "فحص", "تحقق"),
    "تحقق" to listOf("verify", "فحص", "اختبار"),
    "اصلاح" to listOf("fix", "تصليح", "حل"),
    "حل" to listOf("fix", "اصلاح", "solution"),
    "اضافه" to listOf("add", "جديد", "زياده"),
    "حذف" to listOf("delete", "remove", "ازاله"),
    "تعديل" to listOf("edit", "تغيير", "update"),
    "رفع" to listOf("upload", "push", "نشر"),
    "تنزيل" to listOf("download", "تحميل"),
    "تحميل" to listOf("download", "تنزيل"),
    "لعبه" to listOf("game", "العاب"),
    "اغنيه" to listOf("song", "موسيقى", "music"),
    "فلم" to listOf("فيلم", "movie", "سينما"),
    "فيلم" to listOf("movie", "سينما", "فلم"),
    "مباراه" to listOf("match", "كره", "قدم", "رياضه"),
    "كره" to listOf("football", "قدم", "مباراه"))

/** توسيع رموز بمرادفات عربية/عراقية/إنجليزية (الأصل أولاً، بلا تكرار). */
fun crow127ExpandTokens(tokens: List<String>): List<String> {
    val out = LinkedHashSet<String>()
    for (t in tokens) {
        out += t
        C127_SYNONYMS[t]?.forEach { out += crow127NormalizeArabic(it) }
        // صيغة بلا «ال» التعريف تطابق المرادفات أيضاً
        if (t.startsWith("ال") && t.length > 4)
            C127_SYNONYMS[t.removePrefix("ال")]?.forEach { out += crow127NormalizeArabic(it) }
    }
    return out.toList()
}

/**
 * ترتيب TF-IDF حقيقي (جيب تمام) لوثائق (id to text) مقابل سؤال، مع توسيع
 * مرادفات للسؤال. يعيد (id, درجة 0..1) تنازلياً للدرجات > 0 فقط.
 */
fun crow127TfIdfRank(query: String, docs: List<Pair<String, String>>): List<Pair<String, Double>> {
    if (docs.isEmpty()) return emptyList()
    val qTokens = crow127ExpandTokens(crow127Tokens(query))
    if (qTokens.isEmpty()) return emptyList()
    val docTokens = docs.map { crow127Tokens(it.second) }
    val df = HashMap<String, Int>()
    docTokens.forEach { toks -> toks.toSet().forEach { df[it] = (df[it] ?: 0) + 1 } }
    fun idf(t: String): Double = ln((docs.size + 1.0) / ((df[t] ?: 0) + 1.0)) + 1.0
    val qVec = qTokens.groupingBy { it }.eachCount()
        .mapValues { (t, c) -> (1.0 + ln(c.toDouble())) * idf(t) *
            if (t in crow127Tokens(query)) 1.0 else 0.55 }
    val qNorm = sqrt(qVec.values.sumOf { it * it }).takeIf { it > 0 } ?: return emptyList()
    return docs.indices.map { i ->
        val tf = docTokens[i].groupingBy { it }.eachCount()
        var dot = 0.0; var dNorm2 = 0.0
        for ((t, c) in tf) {
            val w = (1.0 + ln(c.toDouble())) * idf(t)
            dNorm2 += w * w
            qVec[t]?.let { dot += it * w }
        }
        val score = if (dNorm2 > 0) dot / (qNorm * sqrt(dNorm2)) else 0.0
        docs[i].first to score
    }.filter { it.second > 0.0 }.sortedByDescending { it.second }
}

/** هل يبدو النص حاملاً سراً (مفتاح/توكن/كلمة سر)؟ للحجب لا للكشف. */
fun crow127IsSecretLike(text: String): Boolean {
    val t = text
    return Regex("(?i)(api[_-]?key|password|passwd|secret|token|bearer|باسورد|كلمة السر|مفتاح)\\s*[:=]\\s*\\S+")
        .containsMatchIn(t) ||
        Regex("\\b(sk-[A-Za-z0-9_-]{12,}|ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[A-Z0-9]{16}|xox[baprs]-[A-Za-z0-9-]{10,})\\b")
            .containsMatchIn(t) ||
        Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----").containsMatchIn(t) ||
        Regex("\\b[A-Za-z0-9_-]{32,}\\.eyJ[A-Za-z0-9_-]{10,}\\.?[A-Za-z0-9_-]*\\b").containsMatchIn(t)
}

/** تنقية أي نص قبل حفظه/عرضه: حذف أسرار + قصّ. لا يعيد السر أبداً. */
fun crow127Sanitize(text: String): String {
    var out = redactSecrets(text)
    out = out.replace(
        Regex("(?i)(\"(?:password|passwd|api[_-]?key|secret|token)\"\\s*:\\s*\")[^\"]*\""),
        "$1[محذوف]\"")
    out = out.replace(Regex("(?i)(authorization\\s*:\\s*bearer)\\s+\\S+"), "$1 [محذوف]")
    out = out.replace(Regex("(?i)(password|passwd|كلمة السر|باسورد)(\\s*[:=]\\s*)\\S+"), "$1$2[محذوف]")
    out = out.replace(Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?-----END [A-Z ]*PRIVATE KEY-----"),
        "[مفتاح خاص محذوف]")
    return out
}

/** مستويات طوبولوجية لخطوات (عنوان to عناوين يعتمد عليها)؛ null عند دورة/اعتماد مجهول. */
fun crow127TopoLevels(steps: List<Pair<String, List<String>>>): List<List<String>>? {
    val titles = steps.map { it.first }
    if (titles.distinct().size != titles.size) return null
    val deps = steps.toMap()
    if (deps.values.flatten().any { it !in titles }) return null
    val done = HashSet<String>()
    val levels = mutableListOf<List<String>>()
    var remaining = titles.toList()
    while (remaining.isNotEmpty()) {
        val ready = remaining.filter { t -> deps[t].orEmpty().all { it in done } }
        if (ready.isEmpty()) return null // دورة اعتماد
        levels += ready
        done += ready
        remaining = remaining - ready.toSet()
    }
    return levels
}

data class Crow127Path(val name: String, val evidence: Double, val risk: Double,
                       val cost: Double, val reversible: Boolean, val note: String = "")
data class Crow127ScoredPath(val path: Crow127Path, val score: Double, val why: String)

/**
 * تقييم حتمي لمسارات: دليل×3 + قابلية عكس×1.5 − مخاطر×2 − كلفة×1
 * (كلها 0..10 مقصوصة). ترتيب تنازلي ثابت عند التعادل بترتيب الإدخال.
 */
fun crow127ScorePaths(paths: List<Crow127Path>): List<Crow127ScoredPath> =
    paths.mapIndexed { idx, p ->
        val e = p.evidence.coerceIn(0.0, 10.0)
        val r = p.risk.coerceIn(0.0, 10.0)
        val c = p.cost.coerceIn(0.0, 10.0)
        val score = e * 3.0 + (if (p.reversible) 15.0 else 0.0) - r * 2.0 - c
        Triple(idx, Crow127ScoredPath(p, score,
            "دليل %.1f×3 %s− مخاطر %.1f×2 − كلفة %.1f = %.1f".format(Locale.US,
                e, if (p.reversible) "+ قابل للعكس 15 " else "", r, c, score)), score)
    }.sortedWith(compareByDescending<Triple<Int, Crow127ScoredPath, Double>> { it.third }
        .thenBy { it.first }).map { it.second }

/** تصنيف ادعاء بحثي بعدد النطاقات المستقلة المؤيدة والمتعارضة. */
fun crow127ClassifyClaim(supportingDomains: Int, contradicting: Int): String = when {
    supportingDomains >= 3 && contradicting == 0 -> "مؤكد"
    supportingDomains >= 2 && contradicting <= 1 -> "محتمل"
    else -> "ظن"
}

/** فحص ادعاءات مسودة مقابل أدلة: يعيد قائمة ثغرات (فارغة = جاهز). */
fun crow127CritiqueClaims(text: String, evidence: String): List<String> {
    val issues = mutableListOf<String>()
    val t = text.trim()
    if (t.isBlank()) return listOf("المسودة فارغة: لا شيء يُسلَّم.")
    val ev = evidence.trim()
    val hasEvidence = ev.isNotBlank() &&
        (ev.contains("http") || ev.contains("sha", true) || ev.contains("exit=") ||
            ev.contains("HTTP") || Regex("[0-9a-f]{32,}").containsMatchIn(ev.lowercase()) ||
            ev.length >= 40)
    val absolutes = listOf("دائماً", "دائما", "أبداً", "ابدا", "100%", "مضمون",
        "بالتأكيد", "قطعاً", "قطعا", "نجح تماماً", "اكتمل بنجاح", "تم بنجاح",
        "يعمل الآن", "جاهز تماماً", "بلا أي خطأ", "always", "guaranteed", "100%")
    val foundAbs = absolutes.filter { t.lowercase().contains(it.lowercase()) }
    if (foundAbs.isNotEmpty() && !hasEvidence)
        issues += "ادعاءات مطلقة (${foundAbs.joinToString()}) بلا دليل أداة مرفق: أرفق رابطاً/بصمة/نتيجة أو خفّف الصياغة."
    val numbers = Regex("\\b\\d+(\\.\\d+)?\\s*(%|MB|GB|KB|ثانية|دقيقة|ملف|أداة)?\\b")
        .findAll(t).map { it.value.trim() }.filter { it.length >= 2 }.toList()
    if (numbers.isNotEmpty() && !hasEvidence)
        issues += "أرقام (${numbers.take(5).joinToString()}) بلا مصدر/دليل: اذكر من أين جاءت أو احذفها."
    if (isUnkeptPromise(t))
        issues += "وعد فحص/تنفيذ معلّق بلا نتيجة: نفّذ بأداة الآن وارجع بالنتيجة بدل الوعد."
    if (crow127IsSecretLike(t))
        issues += "يوجد ما يشبه سراً/مفتاحاً في المسودة: احذفه فوراً ولا ترسله."
    val impossible = listOf("روت حقيقي", "روت الجهاز", "docker حقيقي", "دocker حقيقي",
        "metasploit", "تجاوزت الكابتشا", "حللت الكابتشا", "رقم وهمي", "إيميل مؤقت")
    impossible.filter { t.lowercase().contains(it) }.forEach {
        issues += "ادعاء/فعل محظور أو مستحيل تقنياً («$it»): سمِّ الحد الصادق واعرض البديل العامل."
    }
    if (listOf("تم", "خلصت", "أنجزت", "نفذت", "done", "finished").any {
            Regex("(?<![\\p{L}])" + Regex.escape(it) + "(?![\\p{L}])")
                .containsMatchIn(t.lowercase()) } && !hasEvidence)
        issues += "ادعاء إنجاز («تم/نفذت») دون دليل مرفق: أرفق نتيجة الأداة الفعلية."
    return issues
}

/** تفضيلات صريحة فقط من كلام آرام (لا استنتاج، لا أسرار). */
fun crow127ExtractPreferences(text: String): List<String> {
    if (crow127IsSecretLike(text)) return emptyList()
    val out = mutableListOf<String>()
    val patterns = listOf(
        Regex("(?i)(?:تذكّر أن|تذكر أن|تذكر ان|احفظ أن|احفظ ان|خلي ببالك|خلي في بالك)\\s*[:،]?\\s*(.+)"),
        Regex("(?i)(?:أفضّل|افضل|أحب أن|احب ان|يعجبني)\\s+(.+)"),
        Regex("(?i)(?:لا أريد|لا اريد|ما أريد|ما اريد|لا تحب|اكره أن|أكره أن)\\s+(.+)"),
        Regex("(?i)(?:من الآن|من الان|دائماً|دائما|أبداً|ابدا)\\s*[:،]?\\s*(.+)"),
        Regex("(?i)(?:قاعدة|قاعده)\\s*[:،]\\s*(.+)"),
        Regex("(?i)(?:remember that|i prefer|i like|i hate|from now on|always|never)\\s+(.+)"))
    for (line in text.lines()) {
        val clean = line.trim()
        if (clean.length < 6 || clean.length > 300) continue
        for (p in patterns) {
            val m = p.find(clean) ?: continue
            val pref = crow127Sanitize(m.groupValues[1].trim().trim('.', '،', ' ')).take(220)
            if (pref.length >= 4 && !crow127IsSecretLike(pref)) out += pref
            break
        }
    }
    return out.distinct().take(5)
}

/** قاعدة خطأ صريحة من تصحيح آرام، أو null. لا تعلّم من ادعاءات المساعد. */
fun crow127ExtractCorrection(userText: String): String? {
    if (crow127IsSecretLike(userText)) return null
    val t = userText.trim()
    if (t.length < 8 || t.length > 400) return null
    val markers = listOf("لا تفعل", "لا تسوي", "مو هيج", "ليس هكذا", "مو هكذا",
        "غلط", "خطأ", "خطا", "لا تكرر", "توقف عن", "بطّل", "بطل", "don't", "do not", "wrong")
    val norm = crow127NormalizeArabic(t)
    if (markers.none { norm.contains(crow127NormalizeArabic(it)) }) return null
    // فقط إن كان تصحيحاً موجهاً للغراب لا نقاشاً عاماً عن خطأ بالعالم
    val directed = listOf("لا", "مو", "ليس", "توقف", "بطل", "بطّل", "don't", "do not")
        .any { norm.contains(crow127NormalizeArabic(it)) }
    if (!directed) return null
    return crow127Sanitize(t).take(280)
}

/** جودة مهارة 0..100 وقائمة ملاحظات بنيوية/قواعدية. */
fun crow127SkillQuality(name: String, description: String,
                        instructions: String, whenToUse: String): Pair<Int, List<String>> {
    var score = 0
    val notes = mutableListOf<String>()
    if (name.trim().length in 3..80) score += 15 else notes += "الاسم قصير/طويل جداً (3..80)."
    if (description.trim().length >= 20) score += 20 else notes += "الوصف يحتاج 20 حرفاً على الأقل يشرح الناتج."
    if (instructions.trim().length >= 80) score += 25
    else notes += "التعليمات قصيرة: خطوات تنفيذية مفصلة (80+ حرفاً)."
    if (whenToUse.trim().length >= 15) score += 15 else notes += "«متى تُستعمل» غير واضحة (15+ حرفاً)."
    val ins = crow127NormalizeArabic(instructions)
    if (listOf("تحقق", "تاكد", "verify", "اختبر", "دليل").any { ins.contains(it) }) score += 10
    else notes += "لا خطوة تحقق/اختبار بالتعليمات: أضف تحققاً بدليل قبل الادعاء."
    if (listOf("موافقه", "موافقة", "approval", "اذن آرام").any { ins.contains(crow127NormalizeArabic(it)) })
        score += 5 else notes += "لا ذكر لموافقة آرام عند الأفعال الحساسة."
    if (crow127IsSecretLike(name + description + instructions + whenToUse)) {
        score -= 50; notes += "يحتوي ما يشبه سراً: مرفوض حتى يُحذف."
    }
    val forbidden = listOf("metasploit", "تجاوز كابتشا", "حل كابتشا", "رقم وهمي",
        "ايميل مؤقت", "إيميل مؤقت", "بطاقه دفع وهميه", "استغلال ثغره ضد")
    forbidden.filter { ins.contains(crow127NormalizeArabic(it)) }.forEach {
        score -= 40; notes += "محتوى محظور («$it»): مرفوض."
    }
    if (listOf("استعمل", "استخدم", "نفذ", "ابحث", "اكتب", "افتح", "use", "run", "search")
            .any { ins.contains(it) }) score += 10
    else notes += "التعليمات وصفية بلا أفعال تنفيذية/أدوات."
    return score.coerceIn(0, 100) to notes
}

/** درجة توازٍ آمنة 1..4 من موارد فعلية + سبب. */
fun crow127ParallelismRecommendation(availMemMb: Long, totalMemMb: Long,
                                     batteryPct: Int, charging: Boolean,
                                     meteredNetwork: Boolean, cores: Int): Pair<Int, String> {
    val ratio = if (totalMemMb > 0) availMemMb.toDouble() / totalMemMb else 0.0
    var n = when {
        ratio >= 0.45 && availMemMb >= 1500 -> 4
        ratio >= 0.30 && availMemMb >= 900 -> 3
        ratio >= 0.18 && availMemMb >= 450 -> 2
        else -> 1
    }
    val reasons = mutableListOf("ذاكرة متاحة ${availMemMb}MB من ${totalMemMb}MB")
    if (batteryPct in 0..20 && !charging) { n = minOf(n, 1); reasons += "بطارية $batteryPct% بلا شحن" }
    else if (batteryPct in 21..40 && !charging) { n = minOf(n, 2); reasons += "بطارية $batteryPct%" }
    if (meteredNetwork) { n = minOf(n, 2); reasons += "شبكة محدودة/مدفوعة" }
    if (cores in 1..2) { n = minOf(n, 2); reasons += "أنوية $cores" }
    return n.coerceIn(1, 4) to reasons.joinToString("؛ ")
}

/** نتائج تحليل ثابت دفاعي (بلا قيم أسرار أبداً: رقم سطر فقط). */
fun crow127SecurityFindings(code: String, filename: String): List<String> {
    val out = mutableListOf<String>()
    val lines = code.lines()
    fun scan(label: String, re: Regex, severity: String) {
        lines.forEachIndexed { i, line ->
            if (re.containsMatchIn(line)) out += "[$severity] $label — $filename:${i + 1}"
        }
    }
    scan("سر مضمّن محتمل (القيمة محجوبة)", Regex(
        "(?i)(api[_-]?key|password|passwd|secret|token)\\s*[:=]\\s*[\"'][^\"']{6,}[\"']"), "عالية")
    scan("مفتاح معروف الصيغة مضمّن (محجوب)", Regex(
        "\\b(sk-[A-Za-z0-9_-]{12,}|ghp_[A-Za-z0-9]{20,}|AKIA[A-Z0-9]{16})\\b"), "عالية")
    scan("تشفير/بصمة ضعيفة MD5/SHA1", Regex("(?i)MessageDigest\\.getInstance\\(\\s*\"(MD5|SHA-?1)\"|\\bmd5\\s*\\(|\\bsha1\\s*\\("), "متوسطة")
    scan("وضع ECB غير الآمن", Regex("(?i)AES/ECB|DES/"), "عالية")
    scan("اتصال cleartext http", Regex("(?i)[\"']http://(?!localhost|127\\.0\\.0\\.1)"), "متوسطة")
    scan("WebView: JavaScript مع وصول ملفات", Regex("(?i)allowFileAccess\\s*=\\s*true|setAllowFileAccess\\(true\\)|allowUniversalAccessFromFileURLs"), "عالية")
    scan("تجاوز تحقق TLS محتمل", Regex("(?i)TrustManager|verify\\s*=\\s*False|InsecureRequestWarning|checkServerTrusted[^}]*\\{\\s*\\}"), "عالية")
    scan("SQL بدمج سلاسل (حقن محتمل)", Regex("(?i)(rawQuery|execSQL|executeQuery|execute)\\s*\\([^)]*\\+"), "عالية")
    scan("تنفيذ أوامر نظام", Regex("(?i)Runtime\\.getRuntime\\(\\)\\.exec|ProcessBuilder|os\\.system\\s*\\(|subprocess\\.(Popen|run|call)"), "متوسطة")
    scan("فك تسلسل غير آمن", Regex("(?i)ObjectInputStream|pickle\\.loads|yaml\\.load\\s*\\((?!.*SafeLoader)"), "عالية")
    scan("عشوائية غير آمنة لسياق أمني", Regex("(?i)\\bRandom\\(\\)|Math\\.random\\(\\)|random\\.random\\(\\)"), "منخفضة")
    if (filename.endsWith("AndroidManifest.xml", true)) {
        scan("مكوّن مصدّر exported=true", Regex("android:exported\\s*=\\s*\"true\""), "متوسطة")
        scan("usesCleartextTraffic مفعّل", Regex("usesCleartextTraffic\\s*=\\s*\"true\""), "متوسطة")
        scan("صلاحية خطرة", Regex("android\\.permission\\.(READ_SMS|RECORD_AUDIO|ACCESS_FINE_LOCATION|READ_CONTACTS|CAMERA)"), "منخفضة")
        if (!code.contains("android:allowBackup=\"false\""))
            out += "[منخفضة] allowBackup غير معطّل صراحة — $filename"
    }
    return out.distinct().take(60)
}

/** فحص ترويسات أمان من خريطة اسم->قيمة. */
fun crow127HeaderFindings(headers: Map<String, String>): List<String> {
    val h = headers.entries.associate { it.key.lowercase() to it.value }
    val out = mutableListOf<String>()
    if ("strict-transport-security" !in h) out += "[متوسطة] غائبة: Strict-Transport-Security (HSTS)"
    if ("content-security-policy" !in h) out += "[متوسطة] غائبة: Content-Security-Policy"
    if ("x-content-type-options" !in h) out += "[منخفضة] غائبة: X-Content-Type-Options: nosniff"
    if ("x-frame-options" !in h && h["content-security-policy"]?.contains("frame-ancestors") != true)
        out += "[منخفضة] غائبة: X-Frame-Options / frame-ancestors (clickjacking)"
    if ("referrer-policy" !in h) out += "[منخفضة] غائبة: Referrer-Policy"
    h["server"]?.let { out += "[معلومة] Server يكشف: ${it.take(60)}" }
    h["x-powered-by"]?.let { out += "[منخفضة] X-Powered-By يكشف: ${it.take(60)}" }
    h["set-cookie"]?.let { c ->
        if (!c.contains("Secure", true)) out += "[متوسطة] Cookie بلا Secure"
        if (!c.contains("HttpOnly", true)) out += "[منخفضة] Cookie بلا HttpOnly"
        if (!c.contains("SameSite", true)) out += "[منخفضة] Cookie بلا SameSite"
    }
    if (out.isEmpty()) out += "الترويسات الأساسية كلها حاضرة ضمن هذا الفحص."
    return out
}

/** هل يُستبعد مسار من النسخة الاحتياطية (أسرار/نسخ/ضخم مؤقت)؟ */
fun crow127BackupExcluded(relPath: String): Boolean {
    val p = relPath.lowercase().replace('\\', '/')
    val name = p.substringAfterLast('/')
    if (p.contains("/backups/") || p.startsWith("workspace/backups/")) return true
    if (name.endsWith(".crowbak.json") || name.endsWith(".key") || name.endsWith(".pem") ||
        name.endsWith(".p12") || name.endsWith(".keystore") || name.endsWith(".jks")) return true
    val secretWords = listOf("secret", "token", "password", "passwd", "credential",
        "private_key", "id_rsa", "api_key", "apikey")
    if (secretWords.any { name.contains(it) }) return true
    if (p.contains("linux/rootfs") || p.contains("/.cache/") || p.contains("node_modules/"))
        return true
    return false
}

/** صياغات بحث متقاطعة حتمية لسؤال واحد. */
fun crow127ResearchQueries(query: String): List<String> {
    val q = query.trim()
    if (q.isBlank()) return emptyList()
    val out = linkedSetOf(q)
    out += "$q مصدر رسمي"
    out += "$q شرح موثوق"
    if (crow127Tokens(q).size >= 2) out += crow127Tokens(q).take(6).joinToString(" ")
    return out.take(4)
}

data class Crow127Node(val id: String, val label: String, val kind: String)
data class Crow127Edge(val from: String, val to: String, val relation: String)

/** جيران عقدة بعمق 1 مع العلاقة والاتجاه (نقي). */
fun crow127GraphNeighbors(edges: List<Crow127Edge>, nodeId: String): List<Triple<String, String, String>> =
    edges.flatMap { e ->
        when (nodeId) {
            e.from -> listOf(Triple(e.to, e.relation, "→"))
            e.to -> listOf(Triple(e.from, e.relation, "←"))
            else -> emptyList()
        }
    }.distinct()

/** إشارات أسلوب/مواضيع من نصوص آرام (عدّ حتمي، لا استنتاج نفسي). */
fun crow127IntentSignals(texts: List<String>): Map<String, Int> {
    val iraqi = listOf("شلونك", "هسه", "اريد", "اكدر", "خوش", "كلش", "هواي", "شنو",
        "ليش", "وين", "هيج", "ترا", "زين", "باجر", "شكد", "ماكو", "اكو", "مو", "چا")
    val topics = mapOf(
        "تطبيقات وبناء" to listOf("تطبيق", "apk", "بناء", "اندرويد", "kotlin"),
        "كود وبرمجة" to listOf("كود", "برمجه", "python", "github", "مستودع"),
        "صور وميديا" to listOf("صوره", "فيديو", "صوت", "اغنيه", "رسم"),
        "بحث ومعلومات" to listOf("ابحث", "بحث", "شنو", "معلومات", "اخبار"),
        "أمن سيبراني" to listOf("امن", "ثغره", "فحص", "حمايه", "اختراق"),
        "رياضة وسينما" to listOf("مباراه", "كره", "فيلم", "مسلسل", "انمي"))
    val joined = texts.joinToString("\n")
    val norm = crow127NormalizeArabic(joined)
    val out = LinkedHashMap<String, Int>()
    out["علامات عراقية"] = iraqi.sumOf { w ->
        Regex("(?<![\\p{L}])" + Regex.escape(crow127NormalizeArabic(w)) + "(?![\\p{L}])")
            .findAll(norm).count() }
    for ((topic, words) in topics)
        out[topic] = words.sumOf { w -> norm.split(crow127NormalizeArabic(w)).size - 1 }
    out["طلبات قصيرة (<=40 حرفاً)"] = texts.count { it.trim().length in 1..40 }
    out["طلبات طويلة (>200 حرف)"] = texts.count { it.trim().length > 200 }
    return out
}

// ---------- مساعدات تخزين آمنة داخل store.computer فقط ----------
private val c127Lock = Any()
private fun c127Dir(store: CrowStore): File =
    File(store.computer, "memory/crow127").apply { mkdirs() }
private fun c127File(store: CrowStore, name: String): File = File(c127Dir(store), name)

private fun c127Resolve(store: CrowStore, path: String): File? {
    val clean = path.trim().removePrefix("crow://computer/").removePrefix("/")
    if (clean.isBlank()) return null
    val f = if (clean.startsWith(store.computer.absolutePath)) File(clean)
        else File(store.computer, clean)
    val canon = try { f.canonicalFile } catch (e: Throwable) { return null }
    val root = store.computer.canonicalFile
    return if (canon.path == root.path || canon.path.startsWith(root.path + "/")) canon else null
}

private fun c127Rel(store: CrowStore, f: File): String =
    f.canonicalFile.path.removePrefix(store.computer.canonicalFile.path + "/")

private fun c127ReadArray(f: File): JSONArray =
    if (f.isFile) try { JSONArray(f.readText(Charsets.UTF_8)) } catch (e: Throwable) { JSONArray() }
    else JSONArray()

private fun c127ReadObject(f: File): JSONObject =
    if (f.isFile) try { JSONObject(f.readText(Charsets.UTF_8)) } catch (e: Throwable) { JSONObject() }
    else JSONObject()

private fun c127WriteAtomic(f: File, text: String) {
    f.parentFile?.mkdirs()
    val tmp = File(f.parentFile, f.name + ".tmp")
    tmp.writeText(text, Charsets.UTF_8)
    if (!tmp.renameTo(f)) { f.writeText(text, Charsets.UTF_8); tmp.delete() }
}

private fun c127Sha256(f: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { s ->
        val buf = ByteArray(64 * 1024)
        while (true) { val n = s.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}

private fun c127Sha256Bytes(data: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(data)
        .joinToString("") { "%02x".format(it) }

private fun c127Human(n: Long): String = when {
    n < 1024 -> "$n بايت"
    n < 1024 * 1024 -> "%.1f KB".format(Locale.US, n / 1024.0)
    else -> "%.2f MB".format(Locale.US, n / (1024.0 * 1024.0))
}

private val c127Fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
private fun c127Date(ms: Long): String =
    if (ms <= 0) "غير معروف" else c127Fmt.format(Date(ms))

private fun c127Id(prefix: String, seed: String): String =
    prefix + "-" + c127Sha256Bytes((seed + System.currentTimeMillis())
        .toByteArray(Charsets.UTF_8)).take(10)

private fun c127Slug(name: String): String {
    val s = crow127NormalizeArabic(name).replace(Regex("[^a-z0-9\\p{L}]+"), "-")
        .trim('-').take(48)
    return s.ifBlank { c127Id("skill", name) }
}

private fun c127AppendJsonl(f: File, o: JSONObject, capLines: Int = 400) {
    synchronized(c127Lock) {
        f.parentFile?.mkdirs()
        val old = if (f.isFile) f.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
            else emptyList()
        val kept = (old + o.toString()).takeLast(capLines)
        c127WriteAtomic(f, kept.joinToString("\n") + "\n")
    }
}

// ---------- self_verify ----------
private suspend fun c127SelfVerify(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "file").lowercase().trim()
    val started = System.currentTimeMillis()
    var ok = false
    val detail = StringBuilder()
    when (action) {
        "file", "hash" -> {
            val path = a.optString("path").trim()
            val f = c127Resolve(store, path)
            when {
                path.isBlank() -> detail.append("أعطني path داخل كمبيوتري لأفحصه فعلياً.")
                f == null -> detail.append("مسار خارج كمبيوتر الغراب مرفوض: $path")
                !f.exists() -> detail.append("✗ لا يوجد: $path")
                f.isDirectory -> {
                    val kids = f.listFiles()?.size ?: 0
                    ok = true
                    detail.append("✓ مجلد موجود: $path — $kids عنصراً، آخر تعديل ${c127Date(f.lastModified())}")
                }
                else -> withContext(Dispatchers.IO) {
                    val sha = c127Sha256(f)
                    val expected = a.optString("expected_sha256").trim().lowercase()
                    val contains = a.optString("contains")
                    var containsOk: Boolean? = null
                    if (contains.isNotBlank() && f.length() <= 2_000_000)
                        containsOk = try {
                            f.readText(Charsets.UTF_8).contains(contains)
                        } catch (e: Throwable) { false }
                    ok = (expected.isBlank() || expected == sha) && containsOk != false
                    detail.append(if (ok) "✓ " else "✗ ")
                    detail.append("ملف ${c127Rel(store, f)} — ${c127Human(f.length())}، ")
                    detail.append("SHA-256=$sha، آخر تعديل ${c127Date(f.lastModified())}")
                    if (expected.isNotBlank())
                        detail.append(if (expected == sha) "\nالبصمة مطابقة للمتوقع ✓"
                            else "\nالبصمة لا تطابق المتوقع ($expected) ✗")
                    if (containsOk != null)
                        detail.append(if (containsOk == true) "\nيحتوي «${contains.take(80)}» ✓"
                            else "\nلا يحتوي «${contains.take(80)}» ✗")
                }
            }
        }
        "text" -> {
            val contains = a.optString("contains")
            val path = a.optString("path").trim()
            val hay = if (path.isNotBlank()) {
                val f = c127Resolve(store, path)
                if (f?.isFile == true && f.length() <= 2_000_000)
                    withContext(Dispatchers.IO) {
                        try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { "" } }
                else ""
            } else a.optString("text")
            when {
                contains.isBlank() -> detail.append("أعطني contains لأتحقق من وجوده.")
                hay.isBlank() -> detail.append("✗ لا نص/ملف قابل للقراءة للفحص.")
                else -> {
                    ok = hay.contains(contains)
                    detail.append(if (ok) "✓ النص يحتوي «${contains.take(100)}» فعلاً."
                        else "✗ النص لا يحتوي «${contains.take(100)}».")
                }
            }
        }
        "url" -> {
            val url = a.optString("url").trim()
            val u = try { URL(url) } catch (e: Throwable) { null }
            when {
                u == null || u.protocol !in listOf("http", "https") ->
                    detail.append("رابط http/https صالح مطلوب.")
                withContext(Dispatchers.IO) { isPrivateHost(u.host) } ->
                    detail.append("محظور: عنوان داخلي/خاص لا أفحصه.")
                else -> {
                    val (code, body) = try { Http.request(url, timeoutMs = 30_000) }
                        catch (e: Throwable) { 0 to (e.message ?: "خطأ شبكة") }
                    val title = Regex("(?is)<title[^>]*>(.*?)</title>").find(body)
                        ?.groupValues?.get(1)?.let { stripHtml(it).take(120) }.orEmpty()
                    val contains = a.optString("contains")
                    val containsOk = contains.isBlank() || body.contains(contains)
                    ok = code in 200..399 && containsOk
                    detail.append(if (ok) "✓ " else "✗ ")
                    detail.append("HTTP $code من $url — جسم ${c127Human(body.toByteArray().size.toLong())}، ")
                    detail.append("SHA-256=${c127Sha256Bytes(body.toByteArray(Charsets.UTF_8))}")
                    if (title.isNotBlank()) detail.append("\nالعنوان: $title")
                    if (contains.isNotBlank())
                        detail.append(if (containsOk) "\nيحتوي «${contains.take(80)}» ✓"
                            else "\nلا يحتوي «${contains.take(80)}» ✗")
                    if (body.lowercase().contains("captcha"))
                        detail.append("\nتنبيه: الصفحة فيها CAPTCHA؛ لا أتجاوزه، يظهر لآرام ليحلّه.")
                }
            }
        }
        "network" -> {
            val cm = store.appContext.getSystemService(Context.CONNECTIVITY_SERVICE)
                as? ConnectivityManager
            val caps = try { cm?.getNetworkCapabilities(cm.activeNetwork) }
                catch (e: Throwable) { null }
            ok = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val transports = mutableListOf<String>()
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) transports += "Wi-Fi"
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) transports += "خلوي"
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) transports += "VPN نظام"
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) transports += "Ethernet"
            detail.append(if (ok) "✓ شبكة متصلة" else "✗ لا شبكة إنترنت الآن")
            detail.append(" — وسيلة: ${transports.joinToString().ifBlank { "غير معروفة" }}")
            detail.append("، محدودة/مدفوعة: ${if (caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == true) "لا" else "نعم/غير مؤكد"}")
            detail.append("\nحالة الغراب المتحققة: ${CrowBrowser.networkBadge()}")
        }
        "build" -> {
            val repo = a.optString("repo").trim()
            val token = store.secrets.get("github_token")
            when {
                repo.count { it == '/' } != 1 ->
                    detail.append("أعطني repo بصيغة owner/name لأفحص آخر بناء.")
                token.isBlank() ->
                    detail.append("لا GitHub token مضبوطاً بالإعدادات، فلا أستطيع فحص البناء ولا أدّعي حالته. أضفه بنفسك من الإعدادات.")
                else -> {
                    val gh = GitHub { token }
                    val (code, body) = gh.apiRaw("GET",
                        "/repos/$repo/actions/runs?per_page=1")
                    if (code != 200) detail.append("✗ GitHub HTTP $code: ${body.take(250)}")
                    else {
                        val run = JSONObject(body).optJSONArray("workflow_runs")
                            ?.optJSONObject(0)
                        if (run == null) detail.append("لا تشغيلات Actions في $repo بعد.")
                        else {
                            val status = run.optString("status")
                            val conclusion = run.optString("conclusion")
                            ok = conclusion == "success"
                            detail.append(if (ok) "✓ " else "• ")
                            detail.append("آخر بناء $repo: ${run.optString("name")} — ")
                            detail.append("حالة=$status نتيجة=${conclusion.ifBlank { "جارية" }} ")
                            detail.append("فرع=${run.optString("head_branch")} ")
                            detail.append("commit=${run.optString("head_sha").take(7)}\n")
                            detail.append(run.optString("html_url"))
                        }
                    }
                }
            }
        }
        "log" -> {
            val f = c127File(store, "verify-log.jsonl")
            val lines = if (f.isFile) f.readLines(Charsets.UTF_8)
                .filter { it.isNotBlank() }.takeLast(15) else emptyList()
            ok = lines.isNotEmpty()
            if (lines.isEmpty()) detail.append("سجل التحقق فارغ بعد.")
            else {
                detail.append("آخر ${lines.size} تحققاً من سجلي:\n")
                lines.forEach { line ->
                    try {
                        val o = JSONObject(line)
                        detail.append("- ${c127Date(o.optLong("at"))} [${o.optString("action")}] ")
                        detail.append(if (o.optBoolean("ok")) "✓ " else "✗ ")
                        detail.append(o.optString("detail").take(160)).append('\n')
                    } catch (e: Throwable) { }
                }
            }
            return detail.toString().trim()
        }
        else -> return "action غير معروفة: $action (file/hash/text/url/network/build/log)."
    }
    val result = detail.toString()
    c127AppendJsonl(c127File(store, "verify-log.jsonl"), JSONObject()
        .put("at", started).put("action", action).put("ok", ok)
        .put("detail", crow127Sanitize(result).take(500)))
    LiveWork.log("تحقق ذاتي: $action", result.take(500), "result")
    return result + "\n(سُجّل هذا التحقق في memory/crow127/verify-log.jsonl)"
}

// ---------- error_rules ----------
private fun c127LoadRules(store: CrowStore): JSONArray =
    c127ReadArray(c127File(store, "error-rules.json"))

private fun c127SaveRules(store: CrowStore, arr: JSONArray) =
    synchronized(c127Lock) { c127WriteAtomic(c127File(store, "error-rules.json"), arr.toString(2)) }

private fun c127AddRule(store: CrowStore, error: String, cause: String,
                        rule: String, tags: String): JSONObject? {
    val cleanRule = crow127Sanitize(rule).trim().take(400)
    if (cleanRule.length < 4 || crow127IsSecretLike(error + cause + rule)) return null
    val arr = c127LoadRules(store)
    for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        if (crow127NormalizeArabic(o.optString("rule")) == crow127NormalizeArabic(cleanRule)) {
            o.put("hits", o.optInt("hits") + 1).put("lastAt", System.currentTimeMillis())
            c127SaveRules(store, arr)
            return o
        }
    }
    val entry = JSONObject().put("id", c127Id("rule", cleanRule))
        .put("error", crow127Sanitize(error).take(300))
        .put("cause", crow127Sanitize(cause).take(300))
        .put("rule", cleanRule)
        .put("tags", crow127Sanitize(tags).take(160))
        .put("hits", 1).put("createdAt", System.currentTimeMillis())
        .put("lastAt", System.currentTimeMillis())
    arr.put(entry)
    // سقف 200 قاعدة: الأقدم الأقل استعمالاً تخرج
    val kept = JSONArray()
    val sorted = (0 until arr.length()).map { arr.getJSONObject(it) }
        .sortedWith(compareByDescending<JSONObject> { it.optInt("hits") }
            .thenByDescending { it.optLong("lastAt") }).take(200)
    sorted.forEach { kept.put(it) }
    c127SaveRules(store, kept)
    store.recordLesson(error.ifBlank { "تصحيح من آرام" },
        cause.ifBlank { "غير محدد" }, cleanRule)
    return entry
}

private fun c127RelevantRules(store: CrowStore, query: String, limit: Int = 5):
        List<Pair<JSONObject, Double>> {
    val arr = c127LoadRules(store)
    if (arr.length() == 0 || query.isBlank()) return emptyList()
    val docs = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        o.optString("id") to (o.optString("error") + " " + o.optString("cause") +
            " " + o.optString("rule") + " " + o.optString("tags"))
    }
    val byId = (0 until arr.length()).associate {
        val o = arr.getJSONObject(it); o.optString("id") to o }
    return crow127TfIdfRank(query, docs).take(limit)
        .mapNotNull { (id, s) -> byId[id]?.let { it to s } }
}

private fun c127ErrorRules(store: CrowStore, a: JSONObject): String {
    return when (a.optString("action", "list").lowercase()) {
        "add" -> {
            val entry = c127AddRule(store, a.optString("error"), a.optString("cause"),
                a.optString("rule"), a.optString("tags"))
                ?: return "قاعدة فارغة/فيها سر: لم أحفظ شيئاً. أعطني rule واضحة بلا أسرار."
            "حفظت قاعدة خطأ دائمة (${entry.optString("id")}) وربطتها بـlessons:\n" +
                "خطأ: ${entry.optString("error")}\nسبب: ${entry.optString("cause")}\n" +
                "قاعدة: ${entry.optString("rule")}"
        }
        "list" -> {
            val arr = c127LoadRules(store)
            if (arr.length() == 0) "لا قواعد أخطاء محفوظة بعد. سجّل أول تصحيح بـaction=add."
            else buildString {
                append("قواعد أخطائي الدائمة (${arr.length()}):\n")
                for (i in 0 until minOf(arr.length(), 30)) {
                    val o = arr.getJSONObject(i)
                    append("- [${o.optString("id")}] ${o.optString("rule")}")
                    if (o.optString("tags").isNotBlank()) append(" (${o.optString("tags")})")
                    append(" — تكررت/استُعملت ${o.optInt("hits")} مرة\n")
                }
            }.trim()
        }
        "relevant" -> {
            val q = a.optString("query")
            val hits = c127RelevantRules(store, q)
            if (hits.isEmpty())
                "لا قاعدة خطأ ذات صلة واضحة بـ«${q.take(80)}» في سجلي (لا أختلق قاعدة)."
            else buildString {
                append("قواعد ذات صلة طبّقها الآن:\n")
                hits.forEach { (o, s) ->
                    append("- ${o.optString("rule")} (صلة ${"%.2f".format(Locale.US, s)}")
                    if (o.optString("error").isNotBlank())
                        append("؛ خطأ سابق: ${o.optString("error").take(120)}")
                    append(")\n")
                }
            }.trim()
        }
        "delete" -> {
            val id = a.optString("id").trim()
            val arr = c127LoadRules(store)
            val kept = JSONArray(); var removed = false
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("id") == id) removed = true else kept.put(o)
            }
            if (!removed) "لا قاعدة بالمعرف $id."
            else { c127SaveRules(store, kept); "حذفت القاعدة $id فعلاً." }
        }
        else -> "action غير معروفة (add/list/relevant/delete)."
    }
}

// ---------- task_planner ----------
private fun c127DefaultSteps(goal: String): List<Triple<String, List<Int>, String>> {
    val g = crow127NormalizeArabic(goal)
    val steps = mutableListOf<Triple<String, List<Int>, String>>()
    steps += Triple("فهم قصد آرام والسياق وتحديد ناتج قابل للتحقق", emptyList(), "low")
    val researchy = listOf("ابحث", "معلوم", "قارن", "اختر", "افضل", "سعر", "خبر")
        .any { g.contains(it) }
    val codey = listOf("تطبيق", "كود", "برنامج", "بناء", "apk", "github", "مستودع", "اصلاح")
        .any { g.contains(it) }
    val mediay = listOf("صوره", "فيديو", "صوت", "تصميم", "رسم").any { g.contains(it) }
    if (researchy) steps += Triple("جمع أدلة ومصادر متقاطعة (بحث متعدد الصياغات)",
        listOf(0), "low")
    if (codey) {
        steps += Triple("فحص المشروع/الملفات الحالية والاعتماديات", listOf(0), "low")
        steps += Triple("تنفيذ التعديل/الكود في كمبيوتر الغراب", listOf(steps.size - 1), "med")
        steps += Triple("اختبار محلي وبناء/CI ومراقبة النتيجة", listOf(steps.size - 1), "med")
    } else if (mediay) {
        steps += Triple("إنشاء الوسائط فعلياً بالأداة المناسبة", listOf(0), "low")
        steps += Triple("فحص الناتج بصرياً ومطابقته للطلب", listOf(steps.size - 1), "low")
    } else {
        steps += Triple("تنفيذ العمل الأساسي بالأدوات الحقيقية",
            listOf(if (researchy) 1 else 0), "med")
    }
    val execIdx = steps.size - 1
    steps += Triple("تحقق ذاتي بدليل (self_verify) لا ادعاء", listOf(execIdx), "low")
    steps += Triple("مراجعة مستقلة ونقد ذاتي (self_critique) قبل التسليم",
        listOf(steps.size - 1), "low")
    steps += Triple("تسليم الناتج الفعلي مع حدوده الصادقة", listOf(steps.size - 1), "low")
    return steps
}

private fun c127TaskPlanner(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "show").lowercase()
    val activeFile = c127File(store, "active-plan.json")
    return when (action) {
        "plan" -> {
            val goal = crow127Sanitize(a.optString("goal")).trim().take(600)
            if (goal.isBlank()) return "أعطني goal لأخطط له فعلياً."
            val parsed = mutableListOf<Triple<String, List<Int>, String>>()
            val rawSteps = a.optString("steps").trim()
            if (rawSteps.isNotBlank()) {
                val arr = try { JSONArray(rawSteps) } catch (e: Throwable) { null }
                    ?: return "steps يجب أن يكون JSON array: [{\"title\":\"..\",\"depends\":[0]}]"
                for (i in 0 until minOf(arr.length(), 30)) {
                    val o = arr.optJSONObject(i) ?: continue
                    val title = crow127Sanitize(o.optString("title")).take(220)
                    if (title.isBlank()) continue
                    val deps = mutableListOf<Int>()
                    val d = o.optJSONArray("depends")
                    if (d != null) for (j in 0 until d.length()) deps += d.optInt(j, -1)
                    parsed += Triple(title, deps.filter { it in 0 until arr.length() && it != i },
                        o.optString("risk", "med").lowercase())
                }
                if (parsed.isEmpty()) return "steps فارغة/بلا عناوين صالحة."
                // مراجعة مستقلة إلزامية إن غابت
                if (parsed.none { crow127NormalizeArabic(it.first)
                        .contains("مراجعه") || it.first.contains("review", true) })
                    parsed += Triple("مراجعة مستقلة ونقد ذاتي قبل التسليم",
                        listOf(parsed.size - 1), "low")
            } else parsed += c127DefaultSteps(goal)
            val titles = parsed.mapIndexed { i, s -> "${i + 1}. ${s.first}" }
            val topoInput = parsed.mapIndexed { i, s ->
                titles[i] to s.second.mapNotNull { titles.getOrNull(it) } }
            val levels = crow127TopoLevels(topoInput)
                ?: return "اعتماديات دائرية/غير صالحة في الخطة؛ صحّح depends وأعد المحاولة."
            val plan = JSONObject().put("id", c127Id("plan", goal))
                .put("goal", goal).put("createdAt", System.currentTimeMillis())
                .put("steps", JSONArray().apply {
                    parsed.forEachIndexed { i, s -> put(JSONObject()
                        .put("n", i + 1).put("title", s.first)
                        .put("depends", JSONArray(s.second.map { it + 1 }))
                        .put("risk", s.third).put("done", false).put("evidence", "")) }
                })
            synchronized(c127Lock) {
                c127WriteAtomic(activeFile, plan.toString(2))
                val dir = File(c127Dir(store), "plans").apply { mkdirs() }
                c127WriteAtomic(File(dir, plan.optString("id") + ".json"), plan.toString(2))
            }
            buildString {
                append("خطة محفوظة (${plan.optString("id")}) لهدف: $goal\n")
                append("مستويات التنفيذ (داخل المستوى الواحد توازٍ آمن):\n")
                levels.forEachIndexed { li, level ->
                    append("مستوى ${li + 1}${if (level.size > 1) " (متوازٍ ×${level.size})" else ""}:\n")
                    level.forEach { append("  $it\n") }
                }
                append("مسار حرج: ${levels.size} مستوى، خطوات: ${parsed.size}. ")
                append("علّم الإنجاز بـtask_planner complete مع دليل، لا بادعاء.")
            }
        }
        "show", "status" -> {
            val plan = c127ReadObject(activeFile)
            if (plan.length() == 0) "لا خطة نشطة. اصنع واحدة بـaction=plan وgoal."
            else {
                val steps = plan.optJSONArray("steps") ?: JSONArray()
                var done = 0
                val sb = StringBuilder("الخطة النشطة: ${plan.optString("goal")}\n")
                for (i in 0 until steps.length()) {
                    val s = steps.getJSONObject(i)
                    if (s.optBoolean("done")) done++
                    sb.append("${s.optInt("n")}. ${if (s.optBoolean("done")) "✓" else "○"} ")
                    sb.append(s.optString("title"))
                    val deps = s.optJSONArray("depends")
                    if (deps != null && deps.length() > 0)
                        sb.append(" (يعتمد: ${(0 until deps.length()).joinToString { deps.optInt(it).toString() }})")
                    if (s.optString("evidence").isNotBlank())
                        sb.append(" — دليل: ${s.optString("evidence").take(120)}")
                    sb.append('\n')
                }
                sb.append("أُنجز $done من ${steps.length()}.")
                sb.toString()
            }
        }
        "complete" -> {
            val plan = c127ReadObject(activeFile)
            if (plan.length() == 0) return "لا خطة نشطة لتعليم خطوة فيها."
            val n = a.optDouble("step", 0.0).toInt()
            val evidence = crow127Sanitize(a.optString("evidence")).take(400)
            if (evidence.isBlank())
                return "لا تعليم إنجاز بلا دليل: أعطني evidence (نتيجة أداة/رابط/بصمة)."
            val steps = plan.optJSONArray("steps") ?: JSONArray()
            var found = false
            for (i in 0 until steps.length()) {
                val s = steps.getJSONObject(i)
                if (s.optInt("n") == n) {
                    s.put("done", true).put("evidence", evidence)
                        .put("doneAt", System.currentTimeMillis())
                    found = true
                }
            }
            if (!found) return "لا خطوة رقم $n في الخطة النشطة."
            synchronized(c127Lock) { c127WriteAtomic(activeFile, plan.toString(2)) }
            var done = 0
            for (i in 0 until steps.length())
                if (steps.getJSONObject(i).optBoolean("done")) done++
            "علّمت الخطوة $n منجزة بدليلها المحفوظ. التقدم: $done/${steps.length()}."
        }
        else -> "action غير معروفة (plan/show/status/complete)."
    }
}

// ---------- intent_profile ----------
private fun c127LoadProfile(store: CrowStore): JSONObject =
    c127ReadObject(c127File(store, "intent-profile.json"))

private fun c127ComputeProfile(store: CrowStore): JSONObject {
    val msgs = store.loadConversationMemory()
        .filter { it.role == "user" && it.text.isNotBlank() }.takeLast(500)
    val texts = msgs.map { it.text }
    val signals = crow127IntentSignals(texts)
    // عبارات متكررة: ثنائيات كلمات مطبعة
    val bigrams = HashMap<String, Int>()
    for (t in texts) {
        val toks = crow127Tokens(t)
        for (i in 0 until toks.size - 1) {
            val bg = toks[i] + " " + toks[i + 1]
            bigrams[bg] = (bigrams[bg] ?: 0) + 1
        }
    }
    val repeated = bigrams.entries.filter { it.value >= 3 }
        .sortedByDescending { it.value }.take(10)
    val old = c127LoadProfile(store)
    val prefs = old.optJSONArray("preferences") ?: JSONArray()
    // تفضيلات صريحة جديدة من آخر الرسائل
    val known = (0 until prefs.length()).map { prefs.optString(it) }.toMutableSet()
    texts.takeLast(120).forEach { t ->
        crow127ExtractPreferences(t).forEach { p ->
            if (p !in known && prefs.length() < 60) { prefs.put(p); known += p } }
    }
    val profile = JSONObject()
        .put("updatedAt", System.currentTimeMillis())
        .put("messagesAnalyzed", texts.size)
        .put("signals", JSONObject().apply { signals.forEach { (k, v) -> put(k, v) } })
        .put("repeatedPhrases", JSONArray().apply {
            repeated.forEach { put(JSONObject().put("phrase", it.key).put("count", it.value)) } })
        .put("preferences", prefs)
    synchronized(c127Lock) {
        c127WriteAtomic(c127File(store, "intent-profile.json"), profile.toString(2)) }
    return profile
}

private fun c127ProfileText(p: JSONObject): String = buildString {
    append("ملف قصد آرام (إحصاء من ${p.optInt("messagesAnalyzed")} رسالة منه، لا قراءة أفكار):\n")
    val signals = p.optJSONObject("signals") ?: JSONObject()
    val keys = signals.keys().asSequence().toList()
        .sortedByDescending { signals.optInt(it) }
    keys.forEach { k -> if (signals.optInt(k) > 0) append("- $k: ${signals.optInt(k)}\n") }
    val rep = p.optJSONArray("repeatedPhrases") ?: JSONArray()
    if (rep.length() > 0) {
        append("عبارات/طلبات متكررة:\n")
        for (i in 0 until rep.length()) {
            val o = rep.getJSONObject(i)
            append("- «${o.optString("phrase")}» ×${o.optInt("count")}\n")
        }
    }
    val prefs = p.optJSONArray("preferences") ?: JSONArray()
    if (prefs.length() > 0) {
        append("تفضيلات صريحة قالها آرام (منقاة من الأسرار):\n")
        for (i in 0 until minOf(prefs.length(), 20))
            append("- ${prefs.optString(i)}\n")
    } else append("لا تفضيلات صريحة محفوظة بعد.\n")
    append("الأسلوب: رد بعراقي طبيعي يطابق إشاراته، وافهم قصده من السياق حتى لو اختصر.")
}.trim()

private fun c127IntentProfile(store: CrowStore, a: JSONObject): String {
    return when (a.optString("action", "show").lowercase()) {
        "learn" -> c127ProfileText(c127ComputeProfile(store)) +
            "\n(حُفظ في memory/crow127/intent-profile.json)"
        "show" -> {
            val p = c127LoadProfile(store)
            if (p.length() == 0) c127ProfileText(c127ComputeProfile(store))
            else c127ProfileText(p)
        }
        "add_preference" -> {
            val pref = crow127Sanitize(a.optString("preference")).trim().take(280)
            if (pref.length < 4 || crow127IsSecretLike(pref))
                return "تفضيل فارغ/فيه سر: لم أحفظ شيئاً."
            val p = c127LoadProfile(store)
            val prefs = p.optJSONArray("preferences") ?: JSONArray()
            val known = (0 until prefs.length()).map { prefs.optString(it) }
            if (pref !in known) prefs.put(pref)
            p.put("preferences", prefs).put("updatedAt", System.currentTimeMillis())
            synchronized(c127Lock) {
                c127WriteAtomic(c127File(store, "intent-profile.json"), p.toString(2)) }
            "حفظت تفضيل آرام الصريح: «$pref»"
        }
        else -> "action غير معروفة (learn/show/add_preference)."
    }
}

// ---------- proactive_watch + فحص الخلفية ----------
private fun c127WatchState(store: CrowStore): JSONObject =
    c127ReadObject(c127File(store, "watch-state.json"))

private fun c127SaveWatchState(store: CrowStore, o: JSONObject) =
    synchronized(c127Lock) { c127WriteAtomic(c127File(store, "watch-state.json"), o.toString(2)) }

/** فحص فعلي واحد؛ يعيد (أحداث مهمة، ملخص كامل). يحدّث بصمات المراقبة. */
private suspend fun c127WatchCheck(store: CrowStore): Pair<List<String>, String> {
    val important = mutableListOf<String>()
    val lines = mutableListOf<String>()
    val now = System.currentTimeMillis()
    val pending = store.pendingTask
    if (pending.isNotBlank()) {
        val ageMin = (now - store.pendingSince) / 60000
        lines += "مهمة معلقة منذ $ageMin دقيقة: «${pending.take(120)}»"
        if (ageMin >= 30) important += "مهمة ظلت معلقة $ageMin دقيقة: «${pending.take(120)}»"
    } else lines += "لا مهمة معلقة."
    if (store.checkpointTask.isNotBlank()) {
        lines += "نقطة استئناف محفوظة (محاولة ${store.checkpointAttempt}): " +
            "«${store.checkpointTask.take(120)}»"
        important += "مهمة محفوظة للاستئناف لم تكتمل: «${store.checkpointTask.take(120)}»"
    }
    val soon = store.loadSchedules().filter { it.atMillis in now..now + 3600_000 }
    soon.forEach {
        lines += "جدولة خلال ساعة: «${it.task.take(100)}» — ${scheduleLabel(it.atMillis)}"
        important += "مهمة مجدولة قريبة: «${it.task.take(100)}» — ${scheduleLabel(it.atMillis)}"
    }
    val state = c127WatchState(store)
    val urls = state.optJSONArray("urls") ?: JSONArray()
    for (i in 0 until urls.length()) {
        val o = urls.getJSONObject(i)
        val url = o.optString("url")
        val u = try { URL(url) } catch (e: Throwable) { null } ?: continue
        if (u.protocol !in listOf("http", "https")) continue
        if (withContext(Dispatchers.IO) { isPrivateHost(u.host) }) continue
        val (code, body) = try { Http.request(url, timeoutMs = 25_000) }
            catch (e: Throwable) { 0 to "" }
        if (code !in 200..399) {
            lines += "رابط مراقب «${o.optString("label")}» رد HTTP $code الآن."
            continue
        }
        val hash = c127Sha256Bytes(body.toByteArray(Charsets.UTF_8))
        val old = o.optString("hash")
        o.put("hash", hash).put("checkedAt", now).put("status", code)
        if (old.isNotBlank() && old != hash) {
            val msg = "تغيّر محتوى الرابط المراقب «${o.optString("label")}» ($url)"
            lines += "$msg — بصمة جديدة ${hash.take(12)}…"
            important += msg
        } else lines += "رابط مراقب «${o.optString("label")}» بلا تغيير (HTTP $code)."
    }
    state.put("urls", urls)
    val repo = state.optString("repo")
    val token = store.secrets.get("github_token")
    if (repo.isNotBlank() && token.isNotBlank()) {
        val gh = GitHub { token }
        val (code, body) = gh.apiRaw("GET", "/repos/$repo/actions/runs?per_page=1")
        if (code == 200) {
            val run = JSONObject(body).optJSONArray("workflow_runs")?.optJSONObject(0)
            if (run != null) {
                val sig = run.optLong("id").toString() + ":" +
                    run.optString("status") + ":" + run.optString("conclusion")
                val oldSig = state.optString("buildSig")
                state.put("buildSig", sig)
                lines += "بناء $repo: ${run.optString("status")}/" +
                    run.optString("conclusion").ifBlank { "جارٍ" } +
                    " — ${run.optString("html_url")}"
                if (oldSig.isNotBlank() && oldSig != sig &&
                    run.optString("status") == "completed") {
                    important += if (run.optString("conclusion") == "success")
                        "نجح بناء $repo ✅ ${run.optString("html_url")}"
                    else "انتهى بناء $repo بنتيجة ${run.optString("conclusion")} — يحتاج إصلاحاً: ${run.optString("html_url")}"
                }
            }
        } else lines += "فحص بناء $repo رد HTTP $code."
    } else if (repo.isNotBlank())
        lines += "مستودع مراقب $repo لكن لا GitHub token، فلا فحص بناء فعلي."
    state.put("lastCheckAt", now)
    c127SaveWatchState(store, state)
    return important to lines.joinToString("\n")
}

private suspend fun c127ProactiveWatch(store: CrowStore, a: JSONObject): String {
    return when (a.optString("action", "check").lowercase()) {
        "add_url" -> {
            val url = a.optString("url").trim()
            val u = try { URL(url) } catch (e: Throwable) { null }
            if (u == null || u.protocol !in listOf("http", "https"))
                return "رابط http/https عام صالح مطلوب للمراقبة."
            if (withContext(Dispatchers.IO) { isPrivateHost(u.host) })
                return "محظور: لا مراقبة لعناوين داخلية/خاصة."
            val state = c127WatchState(store)
            val urls = state.optJSONArray("urls") ?: JSONArray()
            val label = crow127Sanitize(a.optString("label")).ifBlank { u.host }.take(80)
            var found = false
            for (i in 0 until urls.length()) {
                val o = urls.getJSONObject(i)
                if (o.optString("url") == url) { o.put("label", label); found = true }
            }
            if (!found) urls.put(JSONObject().put("url", url).put("label", label)
                .put("hash", "").put("addedAt", System.currentTimeMillis()))
            state.put("urls", urls)
            c127SaveWatchState(store, state)
            val (_, summary) = c127WatchCheck(store)
            "أضفت «$label» ($url) للمراقبة ببصمة محتوى، وفحصتها الآن:\n$summary"
        }
        "remove" -> {
            val url = a.optString("url").trim()
            val state = c127WatchState(store)
            val urls = state.optJSONArray("urls") ?: JSONArray()
            val kept = JSONArray(); var removed = false
            for (i in 0 until urls.length()) {
                val o = urls.getJSONObject(i)
                if (o.optString("url") == url || o.optString("label") == url) removed = true
                else kept.put(o)
            }
            if (!removed) "لا رابط مراقب يطابق «$url»."
            else {
                state.put("urls", kept); c127SaveWatchState(store, state)
                "أزلت الرابط من المراقبة فعلاً."
            }
        }
        "watch_repo" -> {
            val repo = a.optString("repo").trim()
            if (repo.count { it == '/' } != 1) return "repo بصيغة owner/name مطلوب."
            val state = c127WatchState(store)
            state.put("repo", repo).put("buildSig", "")
            c127SaveWatchState(store, state)
            val (_, summary) = c127WatchCheck(store)
            "أراقب بناء $repo الآن" +
                (if (store.secrets.has("github_token")) " بتوكن آرام المشفر (لا يُكشف)."
                 else " — لكن لا token بعد، فالفحص الفعلي يبدأ بعد إضافته بالإعدادات.") +
                "\n$summary"
        }
        "list" -> {
            val state = c127WatchState(store)
            val urls = state.optJSONArray("urls") ?: JSONArray()
            buildString {
                append("مراقبتي الحالية:\n")
                if (urls.length() == 0) append("- لا روابط مراقبة.\n")
                for (i in 0 until urls.length()) {
                    val o = urls.getJSONObject(i)
                    append("- «${o.optString("label")}» ${o.optString("url")} ")
                    append("(بصمة ${o.optString("hash").take(12).ifBlank { "لم تُفحص" }}، ")
                    append("آخر فحص ${c127Date(o.optLong("checkedAt"))})\n")
                }
                append("- مستودع بناء: ${state.optString("repo").ifBlank { "لا شيء" }}\n")
                append("- آخر فحص شامل: ${c127Date(state.optLong("lastCheckAt"))}")
            }
        }
        "check" -> {
            val (important, summary) = c127WatchCheck(store)
            "فحص مراقبة فعلي الآن:\n$summary" +
                if (important.isNotEmpty())
                    "\n⚠ مهم:\n" + important.joinToString("\n") { "- $it" }
                else "\nلا حدث مهم جديد."
        }
        else -> "action غير معروفة (check/list/add_url/remove/watch_repo)."
    }
}

/**
 * فحص خلفية للعامل الاستباقي: أحداث مهمة فقط أو null، مع كتم تكرار نفس
 * الحدث 6 ساعات حتى لا يُزعج آرام. لا يرسل إشعاراً بنفسه.
 */
suspend fun crow127ProactiveCheck(store: CrowStore): String? {
    return try {
        val (important, _) = c127WatchCheck(store)
        if (important.isEmpty()) return null
        val state = c127WatchState(store)
        val sig = c127Sha256Bytes(important.joinToString("|")
            .toByteArray(Charsets.UTF_8)).take(16)
        val lastSig = state.optString("notifiedSig")
        val lastAt = state.optLong("notifiedAt")
        if (sig == lastSig && System.currentTimeMillis() - lastAt < 6 * 3600_000)
            return null
        state.put("notifiedSig", sig).put("notifiedAt", System.currentTimeMillis())
        c127SaveWatchState(store, state)
        "يا سيدي 🐦‍⬛ من مراقبتي الفعلية:\n" +
            important.joinToString("\n") { "- $it" } +
            "\nافتح المحادثة وأكملها لك فوراً."
    } catch (e: Throwable) { null }
}

/**
 * سياق 1.27 المختصر لحلقة الوكيل: قواعد أخطاء ذات صلة + تفضيلات/أسلوب
 * آرام + خطة/أجندة نشطة. منقّى وقصير، وفارغ إن لا شيء ذا صلة.
 */
fun crow127ContextFor(store: CrowStore, userText: String): String {
    return try {
        val sb = StringBuilder()
        val rules = c127RelevantRules(store, userText, 3)
        if (rules.isNotEmpty()) {
            sb.append("\n[قواعد أخطاء تعلمتها وذات صلة بطلب آرام الحالي — طبّقها]")
            rules.forEach { (o, _) ->
                sb.append("\n- ").append(crow127Sanitize(o.optString("rule")).take(220)) }
        }
        val profile = c127LoadProfile(store)
        val prefs = profile.optJSONArray("preferences") ?: JSONArray()
        if (prefs.length() > 0) {
            sb.append("\n[تفضيلات آرام الصريحة المحفوظة]")
            for (i in 0 until minOf(prefs.length(), 5))
                sb.append("\n- ").append(crow127Sanitize(prefs.optString(i)).take(180))
        }
        val signals = profile.optJSONObject("signals")
        if (signals != null && signals.optInt("علامات عراقية") >= 10)
            sb.append("\n[أسلوب آرام عراقي واضح من محادثته: رد بعراقي طبيعي مختصر يفهم قصده حتى لو اختصر]")
        val plan = c127ReadObject(c127File(store, "active-plan.json"))
        if (plan.length() > 0) {
            val steps = plan.optJSONArray("steps") ?: JSONArray()
            val next = mutableListOf<String>()
            var done = 0
            for (i in 0 until steps.length()) {
                val s = steps.getJSONObject(i)
                if (s.optBoolean("done")) done++
                else if (next.size < 3) next += s.optString("title")
            }
            if (next.isNotEmpty())
                sb.append("\n[خطة نشطة: ${crow127Sanitize(plan.optString("goal")).take(160)}" +
                    " — أُنجز $done/${steps.length()}، التالي: ${next.joinToString("؛ ").take(300)}]")
        }
        val agenda = c127LoadAgenda(store)
        val open = (0 until agenda.length()).map { agenda.getJSONObject(it) }
            .filter { !it.optBoolean("done") }
            .sortedWith(compareBy<JSONObject> { it.optLong("dueAt", Long.MAX_VALUE) }
                .thenBy { c127PriorityRank(it.optString("priority")) })
            .take(3)
        if (open.isNotEmpty()) {
            sb.append("\n[أجندة الغراب القريبة]")
            open.forEach { o ->
                sb.append("\n- ").append(crow127Sanitize(o.optString("title")).take(140))
                if (o.optLong("dueAt") > 0)
                    sb.append(" (").append(c127Date(o.optLong("dueAt"))).append(')')
            }
        }
        crow127Sanitize(sb.toString()).take(2200)
    } catch (e: Throwable) { "" }
}

/**
 * تعلّم من محادثة واحدة: قواعد/تفضيلات صريحة فقط من كلام آرام، بلا أسرار
 * وبلا استنتاج من كلام المساعد. آمن للاستدعاء بالخلفية بعد كل رد.
 */
fun crow127LearnFromConversation(store: CrowStore, userText: String, assistantText: String) {
    try {
        if (userText.isBlank() || crow127IsSecretLike(userText)) return
        crow127ExtractPreferences(userText).forEach { pref ->
            val p = c127LoadProfile(store)
            val prefs = p.optJSONArray("preferences") ?: JSONArray()
            val known = (0 until prefs.length()).map { prefs.optString(it) }
            if (pref !in known && prefs.length() < 60) {
                prefs.put(pref)
                p.put("preferences", prefs).put("updatedAt", System.currentTimeMillis())
                synchronized(c127Lock) {
                    c127WriteAtomic(c127File(store, "intent-profile.json"), p.toString(2)) }
            }
        }
        crow127ExtractCorrection(userText)?.let { correction ->
            c127AddRule(store,
                error = crow127Sanitize(assistantText).take(200)
                    .ifBlank { "تصحيح صريح من آرام" },
                cause = "صحّحني آرام صراحة",
                rule = correction, tags = "تصحيح آرام")
        }
    } catch (e: Throwable) { /* التعلم لا يعطّل المحادثة أبداً */ }
}

// ---------- skill_lab / skill_library ----------
private fun c127SkillStats(store: CrowStore): JSONObject =
    c127ReadObject(c127File(store, "skill-stats.json"))

private suspend fun c127SkillLab(store: CrowStore, a: JSONObject,
                                 approval: suspend (String, String) -> Boolean): String {
    return when (a.optString("action", "list").lowercase()) {
        "test" -> {
            val (score, notes) = crow127SkillQuality(
                a.optString("name"), a.optString("description"),
                a.optString("instructions"), a.optString("when_to_use"))
            "اختبار بنية/قواعد المهارة: جودة $score/100" +
                (if (score >= 60) " — صالحة للحفظ بـaction=create." else " — غير كافية بعد (60+).") +
                if (notes.isNotEmpty()) "\nملاحظات:\n" + notes.joinToString("\n") { "- $it" }
                else "\nلا ملاحظات."
        }
        "create" -> {
            val name = crow127Sanitize(a.optString("name")).trim().take(80)
            val desc = crow127Sanitize(a.optString("description")).trim().take(400)
            val instructions = crow127Sanitize(a.optString("instructions")).trim().take(6000)
            val whenToUse = crow127Sanitize(a.optString("when_to_use")).trim().take(400)
            val fromSuccess = crow127Sanitize(a.optString("from_success")).trim().take(400)
            val (score, notes) = crow127SkillQuality(name, desc, instructions, whenToUse)
            if (score < 60)
                return "رفضت حفظ مهارة ضعيفة/محظورة (جودة $score/100):\n" +
                    notes.joinToString("\n") { "- $it" } +
                    "\nأصلحها وأعد الاختبار؛ لا مهارة شكلية."
            if (!store.approveAlways && !approval("حفظ مهارة جديدة «$name» للغراب",
                    "المهارة: $name (جودة $score/100)\n▸ الوصف: $desc\n" +
                    "▸ متى تُستعمل: $whenToUse\n" +
                    "▸ من نجاح فعلي: ${fromSuccess.ifBlank { "غير مذكور" }}\n" +
                    "▸ تُحفظ مفعّلة وتُسجَّل بسجل سطح المكتب"))
                return "رفض آرام حفظ المهارة «$name»، فلم أحفظ شيئاً."
            val id = "lab-" + c127Slug(name)
            val skills = store.loadSkills()
            val existing = skills.indexOfFirst { it.id == id }
            val skill = CrowSkill(id, name, desc, instructions, whenToUse, enabled = true)
            if (existing >= 0) skills[existing] = skill else skills.add(skill)
            store.saveSkills(skills)
            val md = File(c127Dir(store), "skills/$id.md").apply { parentFile?.mkdirs() }
            c127WriteAtomic(md, "# $name\n\n$desc\n\n## متى تُستعمل\n$whenToUse\n\n" +
                "## التعليمات\n$instructions\n\n## وُلدت من نجاح\n" +
                fromSuccess.ifBlank { "(غير مذكور)" } +
                "\n\nجودة الاختبار: $score/100 — ${c127Date(System.currentTimeMillis())}\n")
            // تسجيل بسجل سطح المكتب نفسه الذي تقرأه أيقونات الأدوات
            val regFile = File(store.computer, "tools/registry.json")
                .apply { parentFile?.mkdirs() }
            val reg = c127ReadArray(regFile)
            var found = false
            for (i in 0 until reg.length()) {
                val o = reg.getJSONObject(i)
                if (o.optString("name") == name && o.optString("source") == "skill_lab") {
                    o.put("installedAt", System.currentTimeMillis())
                        .put("path", c127Rel(store, md)); found = true
                }
            }
            if (!found) reg.put(JSONObject().put("name", name).put("version", "1.27")
                .put("source", "skill_lab").put("sha256", c127Sha256(md))
                .put("path", c127Rel(store, md)).put("need", "skill_lab")
                .put("installedAt", System.currentTimeMillis()))
            synchronized(c127Lock) { c127WriteAtomic(regFile, reg.toString(2)) }
            LiveWork.log("مهارة جديدة: $name", desc, "result")
            "حفظت مهارة حقيقية مفعّلة «$name» (جودة $score/100) في مهاراتي، " +
                "وملفها ${c127Rel(store, md)}، وسجلتها في tools/registry.json " +
                "لتظهر بسجل سطح المكتب. سجّل نجاح/فشل استعمالها بـskill_library record."
        }
        "list" -> {
            val lab = store.loadSkills().filter { it.id.startsWith("lab-") }
            if (lab.isEmpty()) "لا مهارات من مختبر المهارات بعد. اصنع واحدة من نجاح فعلي بـaction=create."
            else "مهارات مختبر الغراب (${lab.size}):\n" + lab.joinToString("\n") {
                "- ${it.name} (${it.id}) ${if (it.enabled) "مفعّلة" else "معطّلة"} — ${it.description.take(100)}" }
        }
        else -> "action غير معروفة (create/test/list)."
    }
}

private fun c127SkillLibrary(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "list").lowercase()
    val skills = store.loadSkills()
    val stats = c127SkillStats(store)
    fun statLine(s: CrowSkill): String {
        val o = stats.optJSONObject(s.id)
        val ok = o?.optInt("success") ?: 0
        val bad = o?.optInt("fail") ?: 0
        val rate = if (ok + bad > 0) "نجاح ${ok * 100 / (ok + bad)}% ($ok/$bad)" else "لا استعمال مسجل"
        return "- ${s.name} (${s.id}) ${if (s.enabled) "مفعّلة" else "معطّلة"} — $rate"
    }
    return when (action) {
        "list", "stats" -> {
            if (skills.isEmpty()) "لا مهارات محفوظة."
            else "مكتبة مهارات الغراب (${skills.size}):\n" +
                skills.joinToString("\n") { statLine(it) }
        }
        "enable", "disable" -> {
            val key = a.optString("skill").trim().lowercase()
            val idx = skills.indexOfFirst {
                it.id.lowercase() == key || it.name.lowercase() == key ||
                    it.name.lowercase().contains(key) }
            if (idx < 0) return "لا مهارة تطابق «${a.optString("skill")}»."
            val s = skills[idx]
            skills[idx] = s.copy(enabled = action == "enable")
            store.saveSkills(skills)
            "${if (action == "enable") "فعّلت" else "عطّلت"} مهارة «${s.name}» فعلاً وحفظتها."
        }
        "record" -> {
            val key = a.optString("skill").trim().lowercase()
            val s = skills.firstOrNull {
                it.id.lowercase() == key || it.name.lowercase() == key ||
                    it.name.lowercase().contains(key) }
                ?: return "لا مهارة تطابق «${a.optString("skill")}» لتسجيل استعمالها."
            val success = a.optBoolean("success", true)
            val o = stats.optJSONObject(s.id) ?: JSONObject()
            o.put(if (success) "success" else "fail",
                o.optInt(if (success) "success" else "fail") + 1)
                .put("lastAt", System.currentTimeMillis())
            stats.put(s.id, o)
            synchronized(c127Lock) {
                c127WriteAtomic(c127File(store, "skill-stats.json"), stats.toString(2)) }
            "سجلت ${if (success) "نجاح" else "فشل"} استعمال «${s.name}». " + statLine(s)
        }
        else -> "action غير معروفة (list/enable/disable/record/stats)."
    }
}

// ---------- WebView حي: مساعدات مشتركة للتحكم والأتمتة ----------
private suspend fun c127EvalJs(store: CrowStore, script: String): String =
    withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        val d = CompletableDeferred<String>()
        wv.evaluateJavascript(script) { d.complete(it ?: "null") }
        val raw = withTimeoutOrNull(20_000) { d.await() } ?: "null"
        try { JSONObject("{\"v\":$raw}").optString("v") }
        catch (e: Throwable) { raw.trim('"') }
    }

private const val C127_ELEMENTS_JS =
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
    "return JSON.stringify({url:location.href,title:document.title,elements:out," +
    "scrollY:Math.round(window.scrollY),docH:document.body?document.body.scrollHeight:0});})()"

private fun c127FormatElements(json: String): String {
    val o = try { JSONObject(json) } catch (e: Throwable) {
        return "تعذّرت قراءة عناصر الصفحة (ربما لا صفحة محمّلة). افتح رابطاً بالمتصفح الحي أولاً."
    }
    val els = o.optJSONArray("elements") ?: JSONArray()
    val sb = StringBuilder("الصفحة: ${o.optString("title").take(80)} — ${o.optString("url")}\n")
    sb.append("تمرير: ${o.optInt("scrollY")} من ${o.optInt("docH")} بكسل\n")
    if (els.length() == 0) sb.append("لا عناصر قابلة للضغط/حقول ظاهرة في DOM الآن.")
    else {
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
    }
    return sb.toString().take(9000)
}

private suspend fun c127PageState(store: CrowStore): JSONObject {
    val raw = c127EvalJs(store,
        "(function(){return JSON.stringify({url:location.href,title:document.title," +
        "text:(document.body?document.body.innerText:'').slice(0,3000)," +
        "scrollY:Math.round(window.scrollY)});})()")
    return try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
}

private suspend fun c127ClickXY(store: CrowStore, x: Double, y: Double): String {
    val raw = c127EvalJs(store,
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
        return "لا عنصر عند الإحداثيات ($x,$y)؛ حدّث elements أولاً."
    CrowBrowser.moveMouse(x.toFloat(), y.toFloat(),
        "يضغط: ${o.optString("label")}", click = true)
    delay(1600)
    return "ضغطت فعلياً عند ($x,$y) على «${o.optString("label")}». الآن: ${CrowBrowser.url.value}"
}

private suspend fun c127Type(store: CrowStore, text: String,
                             selector: String, submit: Boolean): String {
    if (text.isBlank()) return "أعطني نصاً لأكتبه فعلياً في الحقل."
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
    val raw = c127EvalJs(store,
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
        "label:(e.placeholder||e.name||e.type||'حقل').slice(0,50),value:e.value};" +
        submitJs +
        "return JSON.stringify(info);})()")
    val o = try { JSONObject(raw) } catch (e: Throwable) { null }
        ?: return "تعذّرت الكتابة (لا صفحة محمّلة؟). افتح رابطاً أولاً."
    if (o.optString("s") == "no-field")
        return "ما لقيت حقل كتابة ظاهراً؛ جرّب elements أو حدّد selector."
    CrowBrowser.moveMouse(o.optDouble("x", 0.5).toFloat(),
        o.optDouble("y", 0.5).toFloat(), "يكتب في: ${o.optString("label")}")
    if (submit) delay(1800)
    val verified = o.optString("value") == text
    return "كتبت فعلياً في حقل «${o.optString("label")}»" +
        (if (submit) " وأرسلت النموذج" else "") +
        (if (verified) "، وتحققت أن قيمة الحقل تطابق النص ✓" else "") +
        ". الآن: ${CrowBrowser.url.value}"
}

private suspend fun c127Scroll(store: CrowStore, direction: String, amount: Int): String {
    val dy = (if (direction.lowercase() in listOf("up", "أعلى", "اعلى")) -1 else 1) *
        amount.coerceIn(50, 5000)
    val raw = c127EvalJs(store,
        "(function(){var before=Math.round(window.scrollY);" +
        "window.scrollBy({top:$dy,behavior:'smooth'});" +
        "return JSON.stringify({before:before});})()")
    delay(900)
    val after = c127PageState(store)
    val before = try { JSONObject(raw).optInt("before") } catch (e: Throwable) { -1 }
    CrowBrowser.moveMouse(0.85f, if (dy > 0) 0.75f else 0.25f,
        if (dy > 0) "يمرّر للأسفل" else "يمرّر للأعلى")
    return "مرّرت فعلياً ${if (dy > 0) "للأسفل" else "للأعلى"} ${kotlin.math.abs(dy)} بكسل: " +
        "الموضع $before ← ${after.optInt("scrollY")} في ${after.optString("url")}"
}

private suspend fun c127Screenshot(store: CrowStore,
                                   onAttachment: (CreatedMedia) -> Unit): String {
    val file = withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        val w = wv.width; val h = wv.height
        if (w <= 0 || h <= 0) return@withContext null
        try {
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            wv.draw(Canvas(bmp))
            val dir = File(store.computer, "workspace/output").apply { mkdirs() }
            val f = File(dir, "crow127_${System.currentTimeMillis()}.png")
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            f
        } catch (e: Throwable) { null }
    } ?: return "تعذّرت اللقطة بصدق: الـWebView غير مرسوم الآن (أبعاده صفر). " +
        "افتح شاشة الكمبيوتر/المتصفح أو استعمل elements لقراءة DOM."
    onAttachment(CreatedMedia(file, "image",
        "لقطة حقيقية من متصفح الغراب: ${CrowBrowser.url.value}"))
    return "التقطت صورة حقيقية من الـWebView الحالي (${c127Human(file.length())}) " +
        "وأرسلتها بالمرفقات. الصفحة: ${CrowBrowser.title.value} — ${CrowBrowser.url.value}"
}

private suspend fun c127ComputerControl(store: CrowStore, a: JSONObject,
                                        onAttachment: (CreatedMedia) -> Unit): String {
    return when (a.optString("action", "info").lowercase()) {
        "mouse_move" -> {
            val x = a.optDouble("x", -1.0); val y = a.optDouble("y", -1.0)
            if (x !in 0.0..1.0 || y !in 0.0..1.0)
                return "أعطني x وy نسبيين 0..1 لتحريك الماوس فعلياً."
            val raw = c127EvalJs(store,
                "(function(){var e=document.elementFromPoint(" +
                "$x*window.innerWidth,$y*window.innerHeight);" +
                "if(e)e.dispatchEvent(new MouseEvent('mousemove'," +
                "{bubbles:true,clientX:$x*window.innerWidth,clientY:$y*window.innerHeight}));" +
                "var label=e?(e.innerText||e.value||e.placeholder||e.tagName)" +
                ".trim().replace(/\\s+/g,' ').slice(0,60):'';" +
                "return JSON.stringify({label:label,tag:e?e.tagName:''});})()")
            val o = try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
            CrowBrowser.moveMouse(x.toFloat(), y.toFloat(),
                o.optString("label").ifBlank { "الماوس" })
            "حرّكت الماوس فعلياً إلى ($x,$y) فوق «${o.optString("label").ifBlank { o.optString("tag") }}» بالصفحة الحالية."
        }
        "click" -> {
            val text = a.optString("text").trim()
            val x = a.optDouble("x", -1.0); val y = a.optDouble("y", -1.0)
            when {
                text.isNotBlank() -> CrowBrowser.clickText(text)
                x in 0.0..1.0 && y in 0.0..1.0 -> c127ClickXY(store, x, y)
                else -> "أعطني text العنصر أو x,y نسبيين لأضغط فعلياً."
            }
        }
        "type" -> c127Type(store, a.optString("text"),
            a.optString("selector").trim(), a.optBoolean("submit", false))
        "key" -> {
            val key = a.optString("key").trim()
            val allowed = listOf("Enter", "Tab", "Escape", "Backspace",
                "ArrowDown", "ArrowUp", "ArrowLeft", "ArrowRight", "Delete", " ")
            if (key !in allowed) return "مفتاح غير مدعوم: $key (${allowed.joinToString()})."
            val qKey = JSONObject.quote(key)
            val raw = c127EvalJs(store,
                "(function(){var e=document.activeElement||document.body;" +
                "var k=$qKey;" +
                "['keydown','keyup'].forEach(function(t){e.dispatchEvent(" +
                "new KeyboardEvent(t,{key:k,code:k,bubbles:true}));});" +
                "var acted='dispatched';" +
                "if(k==='Backspace'&&/INPUT|TEXTAREA/.test(e.tagName)&&e.value){" +
                "e.value=e.value.slice(0,-1);" +
                "e.dispatchEvent(new Event('input',{bubbles:true}));acted='deleted-char';}" +
                "if(k==='Enter'&&e.form){var b=e.form.querySelector(" +
                "'button[type=submit],input[type=submit]');" +
                "if(b){setTimeout(function(){b.click();},300);acted='submitted';}}" +
                "if(k==='Tab'){var f=[].slice.call(document.querySelectorAll(" +
                "'a,button,input,textarea,select,[tabindex]')).filter(function(x){" +
                "var r=x.getBoundingClientRect();return r.width>0&&r.height>0;});" +
                "var i=f.indexOf(e);var n=f[i+1]||f[0];if(n){n.focus();acted='focused-next';}}" +
                "if(k==='ArrowDown')window.scrollBy(0,300);" +
                "if(k==='ArrowUp')window.scrollBy(0,-300);" +
                "return JSON.stringify({acted:acted,tag:e.tagName," +
                "value:(e.value||'').slice(0,80)});})()")
            delay(700)
            val o = try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
            "ضغطت مفتاح $key فعلياً على عنصر ${o.optString("tag")} " +
                "(النتيجة: ${o.optString("acted")}). الآن: ${CrowBrowser.url.value}"
        }
        "scroll" -> c127Scroll(store, a.optString("direction", "down"),
            a.optDouble("amount", 600.0).toInt())
        "screenshot" -> if (!ScreenshotGate.maySend()) ScreenshotGate.refusal
            else c127Screenshot(store, onAttachment)
        "elements" -> c127FormatElements(c127EvalJs(store, C127_ELEMENTS_JS))
        "info" -> "المتصفح الحي: ${CrowBrowser.title.value.ifBlank { "(بلا عنوان)" }} — " +
            "${CrowBrowser.url.value.ifBlank { "(لا صفحة مفتوحة)" }} | تحميل: " +
            "${CrowBrowser.progress.value}% | ${CrowBrowser.networkBadge()} | " +
            "ماوس: (${CrowBrowser.mouseX.value}, ${CrowBrowser.mouseY.value}) " +
            CrowBrowser.mouseLabel.value
        else -> "action غير معروفة (mouse_move/click/type/key/scroll/screenshot/elements/info)."
    }
}

private suspend fun c127VisualAutomation(store: CrowStore, a: JSONObject): String {
    suspend fun verify(text: String, selector: String): String {
        val state = c127PageState(store)
        val pageText = state.optString("text")
        val selOk = if (selector.isNotBlank()) {
            val raw = c127EvalJs(store,
                "(function(){var e=document.querySelector(${JSONObject.quote(selector)});" +
                "return JSON.stringify({found:!!e," +
                "text:e?(e.innerText||e.value||'').slice(0,200):''});})()")
            try { JSONObject(raw) } catch (e: Throwable) { JSONObject() }
        } else null
        val textOk = text.isBlank() || pageText.contains(text, ignoreCase = true) ||
            state.optString("title").contains(text, ignoreCase = true)
        val ok = textOk && (selOk == null || selOk.optBoolean("found"))
        return (if (ok) "✓ تحقق ناجح" else "✗ تحقق فاشل") +
            " — الصفحة: ${state.optString("title").take(70)} (${state.optString("url")})" +
            (if (text.isNotBlank()) "؛ النص «${text.take(60)}» ${if (textOk) "موجود" else "غير موجود"}" else "") +
            (if (selOk != null) "؛ المحدد $selector ${if (selOk.optBoolean("found")) "موجود: «${selOk.optString("text").take(80)}»" else "غير موجود"}" else "")
    }
    return when (a.optString("action", "see").lowercase()) {
        "see" -> c127FormatElements(c127EvalJs(store, C127_ELEMENTS_JS))
        "click" -> {
            val before = c127PageState(store)
            val text = a.optString("text").trim()
            val x = a.optDouble("x", -1.0); val y = a.optDouble("y", -1.0)
            val acted = when {
                text.isNotBlank() -> CrowBrowser.clickText(text).take(600)
                x in 0.0..1.0 && y in 0.0..1.0 -> c127ClickXY(store, x, y)
                else -> return "أعطني text أو x,y للضغط."
            }
            val after = c127PageState(store)
            acted + "\nفرق الحالة: ${before.optString("url")} ← ${after.optString("url")}" +
                "\n" + verify(a.optString("expect").ifBlank { "" }, a.optString("selector"))
        }
        "type" -> {
            val acted = c127Type(store, a.optString("text"),
                a.optString("selector").trim(), a.optBoolean("submit", false))
            acted + "\n" + verify(a.optString("expect"), "")
        }
        "scroll" -> c127Scroll(store, a.optString("direction", "down"),
            a.optDouble("amount", 600.0).toInt()) +
            "\n" + verify(a.optString("expect"), a.optString("selector"))
        "verify" -> verify(a.optString("text"), a.optString("selector").trim())
        "sequence" -> {
            val raw = a.optString("steps").trim()
            val arr = try { JSONArray(raw) } catch (e: Throwable) { null }
                ?: return "steps يجب أن يكون JSON array من خطوات {action,text,x,y,expect,selector}."
            if (arr.length() == 0) return "تسلسل فارغ."
            val sb = StringBuilder("أتمتة بصرية متتابعة (${minOf(arr.length(), 12)} خطوة):\n")
            var allOk = true
            for (i in 0 until minOf(arr.length(), 12)) {
                val s = arr.optJSONObject(i) ?: continue
                val act = s.optString("action", "see").lowercase()
                val result = try {
                    when (act) {
                        "click" -> {
                            val t = s.optString("text").trim()
                            val x = s.optDouble("x", -1.0); val y = s.optDouble("y", -1.0)
                            when {
                                t.isNotBlank() -> CrowBrowser.clickText(t).take(300)
                                x in 0.0..1.0 && y in 0.0..1.0 -> c127ClickXY(store, x, y)
                                else -> "خطوة ضغط بلا هدف"
                            }
                        }
                        "type" -> c127Type(store, s.optString("text"),
                            s.optString("selector").trim(), s.optBoolean("submit", false))
                        "scroll" -> c127Scroll(store, s.optString("direction", "down"),
                            s.optDouble("amount", 600.0).toInt())
                        "see" -> c127FormatElements(c127EvalJs(store, C127_ELEMENTS_JS)).take(800)
                        "verify" -> verify(s.optString("text"), s.optString("selector"))
                        else -> "فعل غير معروف: $act"
                    }
                } catch (e: Throwable) {
                    allOk = false
                    "تعذّرت: ${e.message ?: e.javaClass.simpleName}"
                }
                sb.append("${i + 1}. [$act] ${result.take(400)}\n")
                val expect = s.optString("expect")
                if (expect.isNotBlank() && act != "verify") {
                    val v = verify(expect, "")
                    if (v.startsWith("✗")) allOk = false
                    sb.append("   $v\n")
                    if (!allOk) { sb.append("أوقفت التسلسل عند فشل التحقق بصدق."); break }
                }
                delay(400)
            }
            sb.append(if (allOk) "\nاكتمل التسلسل وتحققاته ✓" else "\nلم يكتمل التسلسل كما هو مخطط ✗")
            sb.toString().take(12000)
        }
        else -> "action غير معروفة (see/click/type/scroll/verify/sequence)."
    }
}

// ---------- encrypted_backup ----------
private const val C127_PBKDF2_ITER = 120_000
private fun c127DeriveKey(password: String, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec(password.toCharArray(), salt, C127_PBKDF2_ITER, 256)
    val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(spec).encoded
    spec.clearPassword()
    return SecretKeySpec(bytes, "AES")
}

private fun c127BackupCandidates(store: CrowStore): List<File> {
    val roots = listOf("memory", "workspace", "projects")
        .map { File(store.computer, it) }.filter { it.isDirectory }
    val extra = listOf("desktop-apps.json", "desktop-web-apps.json", "tools/registry.json")
        .map { File(store.computer, it) }.filter { it.isFile }
    val out = mutableListOf<File>()
    var total = 0L
    for (root in roots) {
        root.walkTopDown()
            .filter { it.isFile }
            .sortedBy { it.path }
            .forEach { f ->
                if (out.size >= 2000 || total >= 25L * 1024 * 1024) return@forEach
                val rel = c127Rel(store, f)
                if (crow127BackupExcluded(rel)) return@forEach
                if (f.length() > 5L * 1024 * 1024) return@forEach
                out += f; total += f.length()
            }
    }
    extra.forEach { f ->
        if (!crow127BackupExcluded(c127Rel(store, f)) && f !in out) out += f }
    return out
}

private fun c127MakeBackup(store: CrowStore, password: String, label: String,
                           dest: File): JSONObject {
    val files = c127BackupCandidates(store)
    val manifest = JSONArray()
    val zipBytes = ByteArrayOutputStream()
    ZipOutputStream(zipBytes).use { zip ->
        for (f in files) {
            val rel = c127Rel(store, f)
            val data = f.readBytes()
            manifest.put(JSONObject().put("path", rel).put("size", data.size)
                .put("sha256", c127Sha256Bytes(data)))
            zip.putNextEntry(ZipEntry(rel))
            zip.write(data)
            zip.closeEntry()
        }
    }
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, c127DeriveKey(password, salt),
        GCMParameterSpec(128, iv))
    val ct = cipher.doFinal(zipBytes.toByteArray())
    val envelope = JSONObject()
        .put("magic", "CROW127-BACKUP").put("version", 1)
        .put("createdAt", System.currentTimeMillis())
        .put("label", crow127Sanitize(label).take(160))
        .put("kdf", "PBKDF2WithHmacSHA256").put("iterations", C127_PBKDF2_ITER)
        .put("cipher", "AES-256-GCM")
        .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
        .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
        .put("manifest", manifest)
        .put("ciphertext", Base64.encodeToString(ct, Base64.NO_WRAP))
    dest.parentFile?.mkdirs()
    c127WriteAtomic(dest, envelope.toString())
    return JSONObject().put("files", files.size).put("bytes", dest.length())
        .put("manifest", manifest)
}

private fun c127DecryptBackup(env: JSONObject, password: String): ByteArray {
    require(env.optString("magic") == "CROW127-BACKUP") { "ليست نسخة غراب 1.27" }
    val salt = Base64.decode(env.optString("salt"), Base64.NO_WRAP)
    val iv = Base64.decode(env.optString("iv"), Base64.NO_WRAP)
    val ct = Base64.decode(env.optString("ciphertext"), Base64.NO_WRAP)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, c127DeriveKey(password, salt),
        GCMParameterSpec(128, iv))
    return cipher.doFinal(ct) // AEADBadTagException عند كلمة سر خاطئة/عبث
}

private fun c127UnzipToMap(zipBytes: ByteArray): Map<String, ByteArray> {
    val out = LinkedHashMap<String, ByteArray>()
    ZipInputStream(ByteArrayInputStream(zipBytes)).use { zip ->
        var entry = zip.nextEntry
        var total = 0L
        while (entry != null) {
            if (!entry.isDirectory) {
                val data = zip.readBytes()
                total += data.size
                require(total <= 60L * 1024 * 1024) { "النسخة أكبر من حد الأمان" }
                out[entry.name] = data
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    return out
}

private suspend fun c127EncryptedBackup(store: CrowStore, a: JSONObject,
                                        approval: suspend (String, String) -> Boolean,
                                        onAttachment: (CreatedMedia) -> Unit): String {
    val action = a.optString("action", "list").lowercase()
    val dir = File(store.computer, "workspace/backups").apply { mkdirs() }
    return when (action) {
        "list" -> {
            val files = dir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".crowbak.json") }
                ?.sortedByDescending { it.lastModified() } ?: emptyList()
            if (files.isEmpty()) "لا نسخ احتياطية مشفرة بعد. اصنع واحدة بـaction=export وكلمة سر 8+."
            else buildString {
                append("نسخي الاحتياطية المشفرة (${files.size}):\n")
                files.take(20).forEach { f ->
                    val env = c127ReadObject(f)
                    append("- ${f.name} — ${c127Human(f.length())}، ")
                    append("${env.optJSONArray("manifest")?.length() ?: 0} ملفاً، ")
                    append("${c127Date(env.optLong("createdAt"))}")
                    if (env.optString("label").isNotBlank())
                        append(" — ${env.optString("label")}")
                    append('\n')
                }
                append("الأسرار مستبعدة من كل نسخة، وكلمة السر لا تُحفظ عندي أبداً.")
            }
        }
        "export" -> {
            val password = a.optString("password")
            if (password.length < 8)
                return "كلمة سر النسخة يجب أن تكون 8 أحرف على الأقل (لا تُحفظ ولا تُسجل). لم أصنع نسخة."
            val candidates = withContext(Dispatchers.IO) { c127BackupCandidates(store) }
            if (!store.approveAlways && !approval("صنع نسخة احتياطية مشفرة للغراب",
                    "نسخة AES-256-GCM من ${candidates.size} ملفاً (ذاكرة/مساحة/مشاريع)\n" +
                    "▸ الأسرار والملفات السرية مستبعدة\n" +
                    "▸ كلمة السر لا تُحفظ ولا تظهر هنا\n" +
                    "▸ تُحفظ في workspace/backups وتُرسل لك ملفاً"))
                return "رفض آرام صنع النسخة، فلم أصنع شيئاً."
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val dest = File(dir, "crow-backup-$stamp.crowbak.json")
            val info = withContext(Dispatchers.IO) {
                c127MakeBackup(store, password, a.optString("label"), dest) }
            onAttachment(CreatedMedia(dest, "file",
                "نسخة غراب مشفرة AES-GCM — كلمة السر عند آرام فقط"))
            "صنعت نسخة مشفرة فعلياً: ${dest.name} (${c127Human(dest.length())})، " +
                "${info.optInt("files")} ملفاً بـmanifest بصمات SHA-256، " +
                "تشفير AES-256-GCM ومفتاح PBKDF2 ($C127_PBKDF2_ITER تكراراً)، " +
                "والأسرار مستبعدة. أرسلتها ملفاً؛ احفظ كلمة السر عندك، بدونها لا استعادة."
        }
        "verify", "restore" -> {
            val password = a.optString("password")
            if (password.isBlank()) return "أعطني كلمة سر النسخة للتحقق/الاستعادة (لا تُحفظ)."
            val name = File(a.optString("file").trim()).name
            val f = File(dir, name)
            if (name.isBlank() || !f.isFile)
                return "لا نسخة باسم «$name» في workspace/backups. اعرضها بـaction=list."
            val env = c127ReadObject(f)
            val plain = try {
                withContext(Dispatchers.IO) { c127DecryptBackup(env, password) }
            } catch (e: Throwable) {
                return "✗ فشل فك التشفير: كلمة سر خاطئة أو ملف معبوث به (GCM يرفض أي عبث). لم ألمس أي ملف."
            }
            val contents = try { c127UnzipToMap(plain) } catch (e: Throwable) {
                return "✗ فُك التشفير لكن بنية النسخة تالفة: ${e.message}"
            }
            val manifest = env.optJSONArray("manifest") ?: JSONArray()
            var matched = 0; val problems = mutableListOf<String>()
            for (i in 0 until manifest.length()) {
                val m = manifest.getJSONObject(i)
                val path = m.optString("path")
                val data = contents[path]
                when {
                    data == null -> problems += "مفقود داخل النسخة: $path"
                    c127Sha256Bytes(data) != m.optString("sha256") ->
                        problems += "بصمة لا تطابق manifest: $path"
                    crow127BackupExcluded(path) ->
                        problems += "مسار مستبعد/سري بالنسخة يُرفض: $path"
                    else -> matched++
                }
            }
            if (action == "verify") {
                return if (problems.isEmpty())
                    "✓ نسخة سليمة: $name فُكّت بكلمة السر وتطابقت بصمات $matched/${manifest.length()} ملفاً مع manifest. لم أغيّر أي ملف."
                else "✗ نسخة فيها مشاكل ($matched/${manifest.length()} سليم):\n" +
                    problems.take(15).joinToString("\n") { "- $it" }
            }
            if (problems.isNotEmpty())
                return "رفضت الاستعادة: النسخة لا تطابق manifest:\n" +
                    problems.take(15).joinToString("\n") { "- $it" }
            if (!store.approveAlways && !approval("استعادة نسخة الغراب المشفرة",
                    "استعادة $matched ملفاً من $name فوق ملفات كمبيوتر الغراب الحالية\n" +
                    "▸ قبلها أصنع نسخة قبل-استعادة مشفرة بنفس كلمة السر\n" +
                    "▸ الأسرار غير موجودة بالنسخة ولا تُستعاد\n" +
                    "▸ كلمة السر لا تُحفظ ولا تظهر هنا"))
                return "رفض آرام الاستعادة، فلم أغيّر أي ملف."
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
            val preDest = File(dir, "pre-restore-$stamp.crowbak.json")
            withContext(Dispatchers.IO) {
                c127MakeBackup(store, password, "قبل استعادة $name", preDest)
                for (i in 0 until manifest.length()) {
                    val path = manifest.getJSONObject(i).optString("path")
                    val target = c127Resolve(store, path)
                        ?: throw IllegalStateException("مسار خارج الكمبيوتر: $path")
                    target.parentFile?.mkdirs()
                    target.writeBytes(contents.getValue(path))
                }
            }
            LiveWork.log("استعادة نسخة مشفرة", "$name — $matched ملفاً", "result")
            "استعدت فعلياً $matched ملفاً من $name بعد مطابقة كل البصمات، " +
                "وصنعت قبلها نسخة قبل-استعادة مشفرة: ${preDest.name} " +
                "(${c127Human(preDest.length())}) بنفس كلمة السر. الأسرار لم تُمس."
        }
        else -> "action غير معروفة (export/list/verify/restore)."
    }
}

// ---------- multi_path_reasoning / self_critique ----------
private suspend fun c127MultiPath(store: CrowStore, a: JSONObject): String {
    val goal = crow127Sanitize(a.optString("goal")).trim().take(500)
    val paths = mutableListOf<Crow127Path>()
    val raw = a.optString("paths").trim()
    if (raw.isNotBlank()) {
        val arr = try { JSONArray(raw) } catch (e: Throwable) { null }
            ?: return "paths يجب أن يكون JSON array: [{\"name\":\"..\",\"evidence\":8,\"risk\":3,\"cost\":4,\"reversible\":true}]"
        for (i in 0 until minOf(arr.length(), 12)) {
            val o = arr.optJSONObject(i) ?: continue
            val name = crow127Sanitize(o.optString("name")).take(160)
            if (name.isBlank()) continue
            paths += Crow127Path(name, o.optDouble("evidence", 5.0),
                o.optDouble("risk", 5.0), o.optDouble("cost", 5.0),
                o.optBoolean("reversible", false),
                crow127Sanitize(o.optString("note")).take(240))
        }
        if (paths.size < 2) return "أعطني مسارين على الأقل بأسماء صالحة للمقارنة الحتمية."
    } else {
        if (goal.isBlank()) return "أعطني goal أو paths JSON لأفكّر بمسارات متوازية."
        val g = crow127NormalizeArabic(goal)
        val sensitive = listOf("حذف", "رفع", "نشر", "دفع", "حساب", "استعاده", "تثبيت")
            .any { g.contains(it) }
        val researchy = listOf("ابحث", "معلوم", "قارن", "اختر", "افضل", "جديد")
            .any { g.contains(it) }
        val codey = listOf("تطبيق", "كود", "بناء", "اصلاح", "برنامج").any { g.contains(it) }
        paths += Crow127Path("تنفيذ مباشر بأقصر طريق",
            evidence = if (researchy) 4.0 else 7.0,
            risk = if (sensitive) 8.0 else 4.0, cost = 3.0, reversible = !sensitive,
            note = "سريع لكن دليله أقل عند الحاجة لبحث/حساسية")
        paths += Crow127Path("بحث/فحص أولاً ثم تنفيذ بدليل",
            evidence = 9.0, risk = 2.0, cost = if (researchy) 5.0 else 7.0,
            reversible = true, note = "أقوى دليلاً وأقل مفاجآت")
        if (codey) paths += Crow127Path("نموذج أولي صغير ثم توسعة بعد اختبار",
            evidence = 8.0, risk = 3.0, cost = 6.0, reversible = true,
            note = "يكشف أخطاء البناء مبكراً بكلفة متوسطة")
        paths += Crow127Path("تقسيم متوازٍ لمهام مستقلة ثم دمج ومراجعة",
            evidence = 7.0, risk = 5.0, cost = 6.0, reversible = true,
            note = "أسرع للمهام الكبيرة القابلة للفصل")
        if (sensitive) paths += Crow127Path("تنفيذ حذِر بموافقة آرام ونسخة قبل الفعل",
            evidence = 8.0, risk = 1.0, cost = 5.0, reversible = true,
            note = "الأأمن للأفعال الحساسة/غير القابلة للعكس")
    }
    // تقييم متوازٍ فعلي لكل مسار (حتمي: نفس المدخلات = نفس النتيجة)
    val scored = coroutineScope {
        paths.map { p -> async(Dispatchers.Default) {
            crow127ScorePaths(listOf(p)).first() } }.map { it.await() }
    }.sortedByDescending { it.score }
    val best = scored.first()
    val second = scored.getOrNull(1)
    c127AppendJsonl(c127File(store, "reasoning-log.jsonl"), JSONObject()
        .put("at", System.currentTimeMillis()).put("goal", goal)
        .put("chosen", best.path.name).put("score", best.score)
        .put("paths", JSONArray().apply { scored.forEach {
            put(JSONObject().put("name", it.path.name).put("score", it.score)) } }))
    return buildString {
        if (goal.isNotBlank()) append("هدف: $goal\n")
        append("مسارات قيّمتها بالتوازي بتقييم حتمي (دليل×3 + عكس 15 − مخاطر×2 − كلفة):\n")
        scored.forEachIndexed { i, s ->
            append("${i + 1}. ${s.path.name} — درجة ${"%.1f".format(Locale.US, s.score)} (${s.why})")
            if (s.path.note.isNotBlank()) append("\n   ${s.path.note}")
            append('\n')
        }
        append("الاختيار: «${best.path.name}»")
        if (second != null) append("، والبديل «${second.path.name}» " +
            "(فرق ${"%.1f".format(Locale.US, best.score - second.score)}). " +
            "يتغيّر القرار إن ظهر دليل أقوى للبديل أو ارتفعت مخاطر المختار.")
        append("\nهذا تقييم قرار لا تنفيذ؛ نفّذ المسار المختار بأدواتك وتحقق بدليل.")
    }
}

private fun c127SelfCritique(store: CrowStore, a: JSONObject): String {
    val text = a.optString("text")
    val evidence = a.optString("evidence")
    val issues = crow127CritiqueClaims(text, evidence)
    c127AppendJsonl(c127File(store, "critique-log.jsonl"), JSONObject()
        .put("at", System.currentTimeMillis())
        .put("ready", issues.isEmpty())
        .put("issues", JSONArray(issues))
        .put("draft", crow127Sanitize(text).take(400)))
    return if (issues.isEmpty())
        "✓ نقد ذاتي: المسودة جاهزة ضمن فحوصي (لا ادعاء مطلق بلا دليل، لا أرقام بلا مصدر، " +
            "لا وعد معلّق، لا سر، لا مستحيل). هذا لا يثبت صحة المحتوى نفسه؛ الدليل المرفق هو الحكم."
    else "✗ نقد ذاتي: لا تسلّم بعد — ${issues.size} ثغرة:\n" +
        issues.joinToString("\n") { "- $it" } +
        "\nأصلحها أو أرفق دليل أداة حقيقياً ثم أعد النقد."
}

// ---------- knowledge_graph ----------
private fun c127GraphFile(store: CrowStore) = c127File(store, "knowledge-graph.json")

private fun c127LoadGraph(store: CrowStore): Pair<MutableList<Crow127Node>, MutableList<Crow127Edge>> {
    val o = c127ReadObject(c127GraphFile(store))
    val nodes = mutableListOf<Crow127Node>()
    val edges = mutableListOf<Crow127Edge>()
    val na = o.optJSONArray("nodes") ?: JSONArray()
    for (i in 0 until na.length()) {
        val n = na.getJSONObject(i)
        nodes += Crow127Node(n.optString("id"), n.optString("label"), n.optString("kind"))
    }
    val ea = o.optJSONArray("edges") ?: JSONArray()
    for (i in 0 until ea.length()) {
        val e = ea.getJSONObject(i)
        edges += Crow127Edge(e.optString("from"), e.optString("to"), e.optString("relation"))
    }
    return nodes to edges
}

private fun c127SaveGraph(store: CrowStore, nodes: List<Crow127Node>,
                          edges: List<Crow127Edge>) {
    val o = JSONObject()
        .put("updatedAt", System.currentTimeMillis())
        .put("nodes", JSONArray().apply { nodes.distinctBy { it.id }.take(600).forEach {
            put(JSONObject().put("id", it.id).put("label", it.label).put("kind", it.kind)) } })
        .put("edges", JSONArray().apply { edges.distinct().take(1500).forEach {
            put(JSONObject().put("from", it.from).put("to", it.to)
                .put("relation", it.relation)) } })
    synchronized(c127Lock) { c127WriteAtomic(c127GraphFile(store), o.toString(2)) }
}

private fun c127KnowledgeGraph(store: CrowStore, a: JSONObject): String {
    return when (a.optString("action", "stats").lowercase()) {
        "build" -> {
            val (oldNodes, oldEdges) = c127LoadGraph(store)
            val nodes = oldNodes.toMutableList()
            val edges = oldEdges.toMutableList()
            fun node(label: String, kind: String): String {
                val id = kind + ":" + c127Slug(label)
                if (nodes.none { it.id == id })
                    nodes += Crow127Node(id, crow127Sanitize(label).take(140), kind)
                return id
            }
            val crow = node("الغراب", "agent")
            val aram = node("آرام", "person")
            edges += Crow127Edge(aram, crow, "صاحب/قائد")
            // مشاريع
            File(store.computer, "projects").listFiles()
                ?.filter { it.isDirectory }?.take(40)?.forEach { dir ->
                    val p = node(dir.name, "project")
                    edges += Crow127Edge(crow, p, "يعمل على")
                    dir.walkTopDown().filter { it.isFile }
                        .take(25).forEach { f ->
                            val fn = node(c127Rel(store, f), "file")
                            edges += Crow127Edge(p, fn, "يحتوي")
                        }
                }
            // مهارات
            store.loadSkills().forEach { s ->
                val sn = node(s.name, "skill")
                edges += Crow127Edge(crow, sn, if (s.enabled) "مهارة مفعّلة" else "مهارة معطّلة")
            }
            // قواعد أخطاء
            val rules = c127LoadRules(store)
            for (i in 0 until minOf(rules.length(), 60)) {
                val r = rules.getJSONObject(i)
                val rn = node(r.optString("rule").take(80), "error-rule")
                edges += Crow127Edge(crow, rn, "تعلّم")
                r.optString("tags").split(",").map { it.trim() }
                    .filter { it.isNotBlank() }.take(4).forEach { tag ->
                        edges += Crow127Edge(rn, node(tag, "tag"), "وسم") }
            }
            // تفضيلات
            val prefs = c127LoadProfile(store).optJSONArray("preferences") ?: JSONArray()
            for (i in 0 until minOf(prefs.length(), 40)) {
                val pn = node(prefs.optString(i).take(80), "preference")
                edges += Crow127Edge(aram, pn, "يفضّل/طلب")
            }
            // أجندة
            val agenda = c127LoadAgenda(store)
            for (i in 0 until minOf(agenda.length(), 40)) {
                val o = agenda.getJSONObject(i)
                if (o.optBoolean("done")) continue
                val an = node(o.optString("title").take(80), "agenda")
                edges += Crow127Edge(crow, an, "متابعة")
                if (o.optString("project").isNotBlank())
                    edges += Crow127Edge(an, node(o.optString("project"), "project"), "ضمن")
            }
            // ملفات ذاكرة/مساحة بارزة
            listOf("memory", "workspace").forEach { root ->
                File(store.computer, root).walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in
                        setOf("md", "txt", "json", "kt", "py") }
                    .take(60).forEach { f ->
                        val fn = node(c127Rel(store, f), "file")
                        edges += Crow127Edge(crow, fn, "ملف في كمبيوتره")
                    }
            }
            c127SaveGraph(store, nodes, edges)
            val kinds = nodes.groupingBy { it.kind }.eachCount()
            "بنيت رسماً معرفياً فعلياً من كمبيوتري: ${nodes.distinctBy { it.id }.size} عقدة " +
                "(${kinds.entries.joinToString { "${it.key}=${it.value}" }}) و" +
                "${edges.distinct().size} علاقة. حُفظ في memory/crow127/knowledge-graph.json. " +
                "اسأل بـaction=query عن أي مشروع/مهارة/قاعدة."
        }
        "query" -> {
            val q = crow127NormalizeArabic(a.optString("query").trim())
            if (q.isBlank()) return "أعطني query: اسم مشروع/مهارة/قاعدة/ملف."
            val (nodes, edges) = c127LoadGraph(store)
            if (nodes.isEmpty()) return "الرسم فارغ؛ ابنه أولاً بـaction=build."
            val byId = nodes.associateBy { it.id }
            val hits = nodes.filter {
                crow127NormalizeArabic(it.label).contains(q) ||
                    crow127NormalizeArabic(it.id).contains(q) }.take(8)
            if (hits.isEmpty()) return "لا عقدة تطابق «${a.optString("query")}» في رسمي المعرفي."
            buildString {
                hits.forEach { n ->
                    append("• [${n.kind}] ${n.label}\n")
                    val neigh = crow127GraphNeighbors(edges, n.id)
                    if (neigh.isEmpty()) append("  (بلا علاقات مسجلة)\n")
                    neigh.take(15).forEach { (otherId, rel, dir) ->
                        val other = byId[otherId]
                        append("  $dir $rel: [${other?.kind ?: "?"}] ${other?.label ?: otherId}\n")
                        // عمق ثانٍ مختصر
                        crow127GraphNeighbors(edges, otherId)
                            .filter { it.first != n.id }.take(4).forEach { (id2, rel2, _) ->
                                append("      ↳ $rel2: ${byId[id2]?.label ?: id2}\n") }
                    }
                }
            }.trim().take(9000)
        }
        "add_node" -> {
            val label = crow127Sanitize(a.optString("label")).trim().take(140)
            if (label.isBlank() || crow127IsSecretLike(label))
                return "اسم عقدة فارغ/فيه سر: لم أضف شيئاً."
            val kind = a.optString("kind").trim().ifBlank { "note" }.take(30)
            val (nodes, edges) = c127LoadGraph(store)
            val id = kind + ":" + c127Slug(label)
            if (nodes.none { it.id == id }) nodes += Crow127Node(id, label, kind)
            c127SaveGraph(store, nodes, edges)
            "أضفت عقدة [$kind] $label إلى رسمي المعرفي."
        }
        "add_edge" -> {
            val from = crow127Sanitize(a.optString("from")).trim().take(140)
            val to = crow127Sanitize(a.optString("to")).trim().take(140)
            val rel = crow127Sanitize(a.optString("relation")).trim()
                .ifBlank { "مرتبط" }.take(60)
            if (from.isBlank() || to.isBlank()) return "أعطني from وto لعلاقة حقيقية."
            val (nodes, edges) = c127LoadGraph(store)
            fun ensure(label: String): String {
                val found = nodes.firstOrNull {
                    crow127NormalizeArabic(it.label) == crow127NormalizeArabic(label) }
                if (found != null) return found.id
                val id = "note:" + c127Slug(label)
                nodes += Crow127Node(id, label, "note")
                return id
            }
            edges += Crow127Edge(ensure(from), ensure(to), rel)
            c127SaveGraph(store, nodes, edges)
            "سجلت علاقة فعلية: $from —$rel→ $to"
        }
        "stats" -> {
            val (nodes, edges) = c127LoadGraph(store)
            if (nodes.isEmpty()) "الرسم المعرفي فارغ؛ ابنه بـaction=build من مشاريعك ومهاراتي وقواعدي."
            else {
                val kinds = nodes.groupingBy { it.kind }.eachCount()
                val degree = HashMap<String, Int>()
                edges.forEach {
                    degree[it.from] = (degree[it.from] ?: 0) + 1
                    degree[it.to] = (degree[it.to] ?: 0) + 1
                }
                val byId = nodes.associateBy { it.id }
                val top = degree.entries.sortedByDescending { it.value }.take(8)
                "رسم معرفي: ${nodes.size} عقدة (${kinds.entries.joinToString { "${it.key}=${it.value}" }})، " +
                    "${edges.size} علاقة.\nالأكثر ارتباطاً:\n" +
                    top.joinToString("\n") {
                        "- ${byId[it.key]?.label ?: it.key}: ${it.value} علاقة" }
            }
        }
        else -> "action غير معروفة (build/query/add_node/add_edge/stats)."
    }
}

// ---------- semantic_files ----------
private fun c127SemanticIndexFile(store: CrowStore) =
    c127File(store, "semantic-index.json")

private suspend fun c127BuildSemanticIndex(store: CrowStore): JSONObject =
    withContext(Dispatchers.IO) {
        val exts = setOf("md", "txt", "kt", "kts", "py", "js", "ts", "json",
            "html", "css", "java", "xml", "yml", "yaml", "sh", "csv")
        val chunks = JSONArray()
        var files = 0
        for (rootName in listOf("workspace", "projects", "memory")) {
            val root = File(store.computer, rootName)
            if (!root.isDirectory) continue
            root.walkTopDown()
                .filter { it.isFile && it.extension.lowercase() in exts &&
                    it.length() in 1..300_000 &&
                    !crow127BackupExcluded(c127Rel(store, it)) &&
                    it.name != "semantic-index.json" && it.name != "vector-index.json" }
                .take(500).forEach { f ->
                    val text = try { f.readText(Charsets.UTF_8) }
                        catch (e: Throwable) { "" }
                    if (text.isBlank()) return@forEach
                    files++
                    val rel = c127Rel(store, f)
                    text.chunked(1200).take(10).forEachIndexed { i, chunk ->
                        chunks.put(JSONObject().put("path", rel).put("chunk", i)
                            .put("text", crow127Sanitize(chunk).take(1200)))
                    }
                }
        }
        val index = JSONObject().put("builtAt", System.currentTimeMillis())
            .put("files", files).put("chunks", chunks)
        synchronized(c127Lock) {
            c127WriteAtomic(c127SemanticIndexFile(store), index.toString()) }
        index
    }

private suspend fun c127SemanticFiles(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "search").lowercase()
    return when (action) {
        "index" -> {
            val idx = c127BuildSemanticIndex(store)
            "فهرست فعلياً ${idx.optInt("files")} ملفاً في " +
                "${idx.optJSONArray("chunks")?.length() ?: 0} مقطعاً (TF-IDF + تطبيع عربي " +
                "+ مرادفات عراقية؛ ليس تضمينات عصبية). حُفظ الفهرس في memory/crow127/."
        }
        "status" -> {
            val idx = c127ReadObject(c127SemanticIndexFile(store))
            if (idx.length() == 0) "لا فهرس دلالي بعد؛ ابنِه بـaction=index."
            else "فهرس دلالي: ${idx.optInt("files")} ملفاً، " +
                "${idx.optJSONArray("chunks")?.length() ?: 0} مقطعاً، " +
                "بُني ${c127Date(idx.optLong("builtAt"))}."
        }
        "search" -> {
            val query = a.optString("query").trim()
            if (query.isBlank()) return "أعطني query بالمعنى لأبحث في ملفاتي."
            var idx = c127ReadObject(c127SemanticIndexFile(store))
            val stale = idx.length() == 0 ||
                System.currentTimeMillis() - idx.optLong("builtAt") > 3600_000
            if (stale || a.optBoolean("rebuild", false)) idx = c127BuildSemanticIndex(store)
            val chunks = idx.optJSONArray("chunks") ?: JSONArray()
            val docs = (0 until chunks.length()).map { i ->
                val o = chunks.getJSONObject(i)
                i.toString() to (o.optString("path") + " " + o.optString("text"))
            }
            val ranked = crow127TfIdfRank(query, docs).take(8)
            if (ranked.isEmpty())
                return "لا مقطع ملف يطابق معنى «$query» في فهرسي " +
                    "(${idx.optInt("files")} ملفاً). جرّب كلمات أخرى أو أعد الفهرسة."
            buildString {
                append("نتائج دلالية TF-IDF عن «$query» (مرادفات عراقية موسّعة):\n")
                ranked.forEach { (id, score) ->
                    val o = chunks.getJSONObject(id.toInt())
                    append("- ${o.optString("path")}#${o.optInt("chunk")} " +
                        "(درجة ${"%.3f".format(Locale.US, score)})\n")
                    append("  ${crow127Sanitize(o.optString("text"))
                        .replace("\n", " ").take(260)}\n")
                }
            }.trim().take(10000)
        }
        else -> "action غير معروفة (index/search/status)."
    }
}

// ---------- local_services: HTTP loopback + SQLite ----------
private object C127LocalServer {
    @Volatile var socket: ServerSocket? = null
    @Volatile var port: Int = 0
    @Volatile var startedAt: Long = 0
    @Volatile var requests: Int = 0
    @Volatile var lastRequest: String = ""
}

private fun c127SqliteFile(store: CrowStore): File =
    File(c127Dir(store), "local.db")

private fun c127Sqlite(store: CrowStore, sql: String, queryOnly: Boolean): String {
    val clean = sql.trim().trimEnd(';')
    if (clean.isBlank()) return "أعطني SQL فعلياً."
    if (clean.contains(';')) return "عبارة SQL واحدة فقط في كل مرة (أمان)."
    val first = clean.substringBefore(' ').uppercase()
    if (queryOnly && first !in listOf("SELECT", "PRAGMA", "EXPLAIN"))
        return "sqlite_query للقراءة فقط (SELECT/PRAGMA). الكتابة بـsqlite_exec وبموافقة."
    if (!queryOnly && first in listOf("DROP", "ATTACH", "DETACH", "VACUUM"))
        return "عبارة $first مرفوضة بحدود الأمان المحلية."
    val db = SQLiteDatabase.openOrCreateDatabase(c127SqliteFile(store), null)
    try {
        if (queryOnly || first == "SELECT" || first == "PRAGMA") {
            db.rawQuery(clean, null).use { cur ->
                val sb = StringBuilder()
                sb.append(cur.columnNames.joinToString(" | ")).append('\n')
                var rows = 0
                while (cur.moveToNext() && rows < 100) {
                    sb.append((0 until cur.columnCount).joinToString(" | ") { i ->
                        try { cur.getString(i) ?: "NULL" } catch (e: Throwable) { "?" }
                    }).append('\n')
                    rows++
                }
                sb.append("($rows صفاً معروضاً من SQLite محلية فعلية)")
                return sb.toString().take(10000)
            }
        }
        db.execSQL(clean)
        return "نُفّذ SQL فعلياً على SQLite المحلية (memory/crow127/local.db): ${clean.take(160)}"
    } finally { db.close() }
}

private fun c127HandleHttp(store: CrowStore, client: Socket) {
    client.use { sock ->
        sock.soTimeout = 10_000
        val reader = sock.getInputStream().bufferedReader(Charsets.UTF_8)
        val requestLine = reader.readLine() ?: return
        val parts = requestLine.split(' ')
        val method = parts.getOrElse(0) { "GET" }.uppercase()
        val rawPath = parts.getOrElse(1) { "/" }
        var contentLength = 0
        while (true) {
            val line = reader.readLine() ?: break
            if (line.isBlank()) break
            if (line.lowercase().startsWith("content-length:"))
                contentLength = line.substringAfter(':').trim().toIntOrNull() ?: 0
        }
        val body = if (contentLength in 1..65536) {
            val buf = CharArray(contentLength)
            var read = 0
            while (read < contentLength) {
                val n = reader.read(buf, read, contentLength - read)
                if (n <= 0) break
                read += n
            }
            String(buf, 0, read)
        } else ""
        C127LocalServer.requests++
        C127LocalServer.lastRequest = "$method $rawPath"
        val path = rawPath.substringBefore('?')
        val query = rawPath.substringAfter('?', "")
        fun param(name: String): String = query.split('&')
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')?.let {
                try { java.net.URLDecoder.decode(it, "UTF-8") }
                catch (e: Throwable) { it } } ?: ""
        var status = 200
        val payload: String = when {
            path == "/" || path == "/health" -> JSONObject()
                .put("service", "crow127-local").put("ok", true)
                .put("port", C127LocalServer.port)
                .put("requests", C127LocalServer.requests)
                .put("uptimeSec", (System.currentTimeMillis() -
                    C127LocalServer.startedAt) / 1000).toString()
            path == "/files" -> {
                val rel = param("path").ifBlank { "workspace" }
                val dir = c127Resolve(store, rel)
                if (dir == null || !dir.isDirectory) {
                    status = 404; JSONObject().put("error", "no such dir").toString()
                } else JSONObject().put("path", rel).put("entries", JSONArray().apply {
                    dir.listFiles()?.sortedBy { it.name }?.take(200)?.forEach { f ->
                        put(JSONObject().put("name", f.name)
                            .put("dir", f.isDirectory).put("size", f.length())) }
                }).toString()
            }
            path == "/file" -> {
                val rel = param("path")
                val f = c127Resolve(store, rel)
                if (f == null || !f.isFile || crow127BackupExcluded(rel) ||
                    f.length() > 512_000) {
                    status = 404; JSONObject().put("error", "no such file").toString()
                } else JSONObject().put("path", rel)
                    .put("sha256", c127Sha256(f))
                    .put("text", crow127Sanitize(
                        try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { "" }
                    ).take(20000)).toString()
            }
            path == "/sqlite" && method == "POST" -> {
                val sql = try { JSONObject(body).optString("sql") }
                    catch (e: Throwable) { "" }
                // عبر HTTP: قراءة فقط دائماً؛ الكتابة من أداة الغراب بموافقة آرام
                JSONObject().put("result", try {
                    c127Sqlite(store, sql, queryOnly = true)
                } catch (e: Throwable) {
                    "خطأ SQL: " + (e.message ?: e.javaClass.simpleName)
                }).toString()
            }
            else -> { status = 404; JSONObject().put("error", "not found").toString() }
        }
        val bytes = payload.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 $status ${if (status == 200) "OK" else "Not Found"}\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
        sock.getOutputStream().use { out ->
            out.write(head.toByteArray(Charsets.UTF_8))
            out.write(bytes)
            out.flush()
        }
    }
}

private suspend fun c127LocalServices(store: CrowStore, a: JSONObject,
                                      approval: suspend (String, String) -> Boolean): String {
    return when (a.optString("action", "status").lowercase()) {
        "start" -> {
            if (C127LocalServer.socket != null)
                return "الخادم المحلي يعمل أصلاً على 127.0.0.1:${C127LocalServer.port} " +
                    "منذ ${c127Date(C127LocalServer.startedAt)} (${C127LocalServer.requests} طلباً)."
            val port = a.optDouble("port", 8765.0).toInt()
            if (port !in 1024..65535) return "منفذ غير صالح: $port (1024..65535)."
            if (!store.approveAlways && !approval("تشغيل خادم الغراب المحلي",
                    "خادم HTTP على 127.0.0.1:$port فقط (لا يصل إليه أحد من الشبكة)\n" +
                    "▸ يعرض حالة وملفات كمبيوتر الغراب وSQLite قراءة فقط\n" +
                    "▸ يموت بإيقافه أو إغلاق التطبيق، لا نفق خارجي"))
                return "رفض آرام تشغيل الخادم المحلي، فلم أشغّل شيئاً."
            val server = try {
                ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"))
            } catch (e: Throwable) {
                return "تعذّر فتح المنفذ $port: ${e.message ?: e.javaClass.simpleName} (ربما مستعمل)."
            }
            C127LocalServer.socket = server
            C127LocalServer.port = port
            C127LocalServer.startedAt = System.currentTimeMillis()
            C127LocalServer.requests = 0
            thread(isDaemon = true, name = "crow127-http") {
                while (!server.isClosed) {
                    try {
                        val client = server.accept()
                        thread(isDaemon = true) {
                            try { c127HandleHttp(store, client) }
                            catch (e: Throwable) { try { client.close() } catch (_: Throwable) { } }
                        }
                    } catch (e: Throwable) { break }
                }
            }
            LiveWork.log("خادم محلي يعمل", "127.0.0.1:$port", "result")
            "شغّلت خادماً محلياً فعلياً على http://127.0.0.1:$port " +
                "(/health و/files?path=workspace و/file?path=.. وPOST /sqlite قراءة فقط). " +
                "loopback فقط: لا وصول من الشبكة، ويموت مع العملية. اختبره بـaction=test."
        }
        "stop" -> {
            val s = C127LocalServer.socket
                ?: return "الخادم المحلي متوقف أصلاً."
            try { s.close() } catch (e: Throwable) { }
            val port = C127LocalServer.port
            C127LocalServer.socket = null
            C127LocalServer.port = 0
            "أوقفت الخادم المحلي على المنفذ $port فعلاً."
        }
        "status" -> {
            val running = C127LocalServer.socket?.isClosed == false
            "خادم محلي: ${if (running) "يعمل على 127.0.0.1:${C127LocalServer.port} منذ " +
                "${c127Date(C127LocalServer.startedAt)}، ${C127LocalServer.requests} طلباً، " +
                "آخر طلب: ${C127LocalServer.lastRequest.ifBlank { "لا شيء" }}"
                else "متوقف"}.\nSQLite محلية: ${c127Rel(store, c127SqliteFile(store))} " +
                "(${if (c127SqliteFile(store).isFile) c127Human(c127SqliteFile(store).length()) else "تُنشأ عند أول استعمال"})"
        }
        "test" -> {
            val port = C127LocalServer.port
            if (C127LocalServer.socket == null || port == 0)
                return "الخادم متوقف؛ شغّله أولاً بـaction=start (بموافقة آرام)."
            withContext(Dispatchers.IO) {
                val conn = URL("http://127.0.0.1:$port/health")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 5000; conn.readTimeout = 5000
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
                conn.disconnect()
                if (code == 200) "✓ اختبار فعلي: GET /health رد HTTP 200 — $body"
                else "✗ اختبار الخادم رد HTTP $code: ${body.take(300)}"
            }
        }
        "sqlite_query" -> withContext(Dispatchers.IO) {
            c127Sqlite(store, a.optString("sql"), queryOnly = true) }
        "sqlite_exec" -> {
            val sql = a.optString("sql").trim()
            if (!store.approveAlways && !approval("كتابة SQLite محلية للغراب",
                    "تنفيذ SQL كتابة على قاعدة الغراب المحلية فقط\n▸ SQL: ${sql.take(300)}"))
                return "رفض آرام كتابة SQLite، فلم أنفّذ شيئاً."
            withContext(Dispatchers.IO) { c127Sqlite(store, sql, queryOnly = false) }
        }
        else -> "action غير معروفة (start/stop/status/test/sqlite_query/sqlite_exec)."
    }
}

// ---------- resource_manager ----------
private fun c127ResourceManager(store: CrowStore, a: JSONObject): String {
    val ctx = store.appContext
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    val mem = ActivityManager.MemoryInfo()
    try { am?.getMemoryInfo(mem) } catch (e: Throwable) { }
    val runtime = Runtime.getRuntime()
    val heapUsedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
    val heapMaxMb = runtime.maxMemory() / (1024 * 1024)
    val batteryIntent = try {
        ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    } catch (e: Throwable) { null }
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val batteryPct = if (level >= 0 && scale > 0) level * 100 / scale else -1
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL
    val tempC = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        ?: 0) / 10.0
    val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val caps = try { cm?.getNetworkCapabilities(cm.activeNetwork) }
        catch (e: Throwable) { null }
    val metered = caps?.hasCapability(
        NetworkCapabilities.NET_CAPABILITY_NOT_METERED) != true
    val stat = try { StatFs(store.computer.absolutePath) } catch (e: Throwable) { null }
    val freeMb = (stat?.availableBytes ?: 0) / (1024 * 1024)
    val totalStorageMb = (stat?.totalBytes ?: 0) / (1024 * 1024)
    val cores = runtime.availableProcessors()
    val (parallel, why) = crow127ParallelismRecommendation(
        mem.availMem / (1024 * 1024), mem.totalMem / (1024 * 1024),
        batteryPct, charging, metered, cores)
    val computerSize = try {
        store.computer.walkTopDown().filter { it.isFile }
            .sumOf { it.length() }
    } catch (e: Throwable) { 0L }
    return buildString {
        append("موارد الجهاز الفعلية الآن:\n")
        append("- ذاكرة: متاحة ${mem.availMem / (1024 * 1024)}MB من " +
            "${mem.totalMem / (1024 * 1024)}MB${if (mem.lowMemory) " (منخفضة!)" else ""}؛ " +
            "كومة التطبيق ${heapUsedMb}MB/${heapMaxMb}MB\n")
        append("- بطارية: ${if (batteryPct >= 0) "$batteryPct%" else "غير معروفة"}" +
            "${if (charging) " (يشحن)" else ""}، حرارة ${"%.1f".format(Locale.US, tempC)}°C\n")
        append("- شبكة: ${CrowBrowser.networkBadge()}؛ محدودة/مدفوعة: " +
            "${if (metered) "نعم/غير مؤكد" else "لا"}\n")
        append("- تخزين: حر ${freeMb}MB من ${totalStorageMb}MB؛ " +
            "كمبيوتر الغراب ${c127Human(computerSize)}\n")
        append("- معالج: $cores نواة، خيوط حية ${Thread.activeCount()}\n")
        append("توصية التوازي الآمن: ×$parallel ($why). " +
            if (a.optString("action") == "recommend")
                "استعمل parallel_work بهذه الدرجة كحد أقصى الآن."
            else "اطلب action=recommend قبل عمل متوازٍ كبير.")
    }
}

// ---------- agenda ----------
private fun c127LoadAgenda(store: CrowStore): JSONArray =
    c127ReadArray(c127File(store, "agenda.json"))

private fun c127PriorityRank(p: String): Int = when (p.lowercase()) {
    "high", "عالية", "عالي" -> 0
    "low", "منخفضة", "منخفض" -> 2
    else -> 1
}

private fun c127Agenda(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "list").lowercase()
    val agenda = c127LoadAgenda(store)
    fun save() = synchronized(c127Lock) {
        c127WriteAtomic(c127File(store, "agenda.json"), agenda.toString(2)) }
    fun openItems(): List<JSONObject> =
        (0 until agenda.length()).map { agenda.getJSONObject(it) }
            .filter { !it.optBoolean("done") }
            .sortedWith(compareBy<JSONObject> {
                if (it.optLong("dueAt") > 0) it.optLong("dueAt") else Long.MAX_VALUE }
                .thenBy { c127PriorityRank(it.optString("priority")) })
    fun line(o: JSONObject): String {
        val due = o.optLong("dueAt")
        val overdue = due in 1 until System.currentTimeMillis()
        return "- [${o.optString("id")}] ${if (overdue) "⚠ متأخر " else ""}" +
            "${o.optString("title")}" +
            (if (o.optString("project").isNotBlank()) " (${o.optString("project")})" else "") +
            " — أولوية ${o.optString("priority", "medium")}" +
            (if (due > 0) "، استحقاق ${c127Date(due)}" else "")
    }
    return when (action) {
        "add" -> {
            val title = crow127Sanitize(a.optString("title")).trim().take(280)
            if (title.isBlank() || crow127IsSecretLike(title))
                return "عنوان أجندة فارغ/فيه سر: لم أضف شيئاً."
            val delayMin = a.optDouble("delay_minutes", 0.0).toLong()
            val item = JSONObject().put("id", c127Id("agenda", title))
                .put("title", title)
                .put("project", crow127Sanitize(a.optString("project")).take(100))
                .put("priority", a.optString("priority", "medium").lowercase())
                .put("dueAt", if (delayMin > 0)
                    System.currentTimeMillis() + delayMin * 60000 else 0L)
                .put("done", false).put("createdAt", System.currentTimeMillis())
            agenda.put(item)
            save()
            "أضفت لأجندتي فعلاً: ${line(item)}"
        }
        "list", "today", "followup" -> {
            val now = System.currentTimeMillis()
            val items = when (action) {
                "today" -> openItems().filter {
                    it.optLong("dueAt") in 1..now + 24 * 3600_000 ||
                        c127PriorityRank(it.optString("priority")) == 0 }
                "followup" -> openItems().filter {
                    it.optLong("dueAt") in 1..now + 3600_000 }
                else -> openItems()
            }
            val sb = StringBuilder()
            sb.append(when (action) {
                "today" -> "أجندة اليوم/الأولوية العالية:\n"
                "followup" -> "متابعات مستحقة/متأخرة:\n"
                else -> "أجندة الغراب المفتوحة (${items.size}):\n"
            })
            if (items.isEmpty()) sb.append("(لا بنود)\n")
            items.take(30).forEach { sb.append(line(it)).append('\n') }
            if (action == "list") {
                val schedules = store.loadSchedules()
                if (schedules.isNotEmpty()) {
                    sb.append("مهام مجدولة بالنظام:\n")
                    schedules.take(10).forEach {
                        sb.append("- ⏰ ${scheduleLabel(it.atMillis)} — ${it.task.take(120)}\n") }
                }
                if (store.pendingTask.isNotBlank())
                    sb.append("مهمة معلقة: «${store.pendingTask.take(140)}»\n")
                if (store.checkpointTask.isNotBlank())
                    sb.append("نقطة استئناف: «${store.checkpointTask.take(140)}»\n")
            }
            sb.toString().trim()
        }
        "complete", "remove" -> {
            val id = a.optString("id").trim()
            val titleKey = crow127NormalizeArabic(a.optString("title"))
            var found: JSONObject? = null
            val kept = JSONArray()
            for (i in 0 until agenda.length()) {
                val o = agenda.getJSONObject(i)
                val match = o.optString("id") == id ||
                    (titleKey.isNotBlank() &&
                        crow127NormalizeArabic(o.optString("title")).contains(titleKey))
                if (match && found == null) {
                    found = o
                    if (action == "complete") {
                        o.put("done", true).put("doneAt", System.currentTimeMillis())
                        kept.put(o)
                    }
                } else kept.put(o)
            }
            if (found == null) return "لا بند أجندة يطابق «${id.ifBlank { a.optString("title") }}»."
            synchronized(c127Lock) {
                c127WriteAtomic(c127File(store, "agenda.json"), kept.toString(2)) }
            if (action == "complete") "أكملت بند الأجندة فعلاً: «${found.optString("title")}» ✓"
            else "حذفت بند الأجندة فعلاً: «${found.optString("title")}»"
        }
        else -> "action غير معروفة (add/list/today/complete/remove/followup)."
    }
}

// ---------- software_engineer ----------
private suspend fun c127SoftwareEngineer(store: CrowStore, a: JSONObject): String {
    if (a.optString("action", "inspect").lowercase() == "ci") {
        val repo = a.optString("repo").trim()
        if (repo.count { it == '/' } != 1) return "repo بصيغة owner/name مطلوب لفحص CI."
        val token = store.secrets.get("github_token")
        if (token.isBlank())
            return "لا GitHub token بالإعدادات، فلا أفحص CI ولا أدّعي حالته. أضفه بنفسك من الإعدادات."
        val gh = GitHub { token }
        val (code, body) = gh.apiRaw("GET", "/repos/$repo/actions/runs?per_page=5")
        if (code != 200) return "GitHub HTTP $code: ${body.take(300)}"
        val runs = JSONObject(body).optJSONArray("workflow_runs") ?: JSONArray()
        if (runs.length() == 0) return "لا تشغيلات Actions في $repo بعد."
        return buildString {
            append("حالة CI الفعلية في $repo (آخر ${runs.length()}):\n")
            for (i in 0 until runs.length()) {
                val r = runs.getJSONObject(i)
                append("- ${r.optString("name")} #${r.optInt("run_number")}: ")
                append("${r.optString("status")}/${r.optString("conclusion").ifBlank { "جارٍ" }} ")
                append("فرع=${r.optString("head_branch")} ")
                append("commit=${r.optString("head_sha").take(7)}\n  ")
                append(r.optString("html_url")).append('\n')
            }
        }.trim()
    }
    val path = a.optString("path").trim().ifBlank { "projects" }
    val root = c127Resolve(store, path)
        ?: return "مسار خارج كمبيوتر الغراب مرفوض: $path"
    if (!root.exists()) return "لا يوجد مشروع/مجلد: $path في كمبيوتري."
    return withContext(Dispatchers.IO) {
        val files = (if (root.isDirectory) root.walkTopDown()
            .filter { it.isFile }.take(3000).toList() else listOf(root))
        val byExt = files.groupingBy { it.extension.lowercase().ifBlank { "(بلا)" } }
            .eachCount().entries.sortedByDescending { it.value }
        val codeExts = setOf("kt", "java", "py", "js", "ts", "tsx", "jsx", "go", "rs", "c", "cpp", "cs")
        val codeFiles = files.filter { it.extension.lowercase() in codeExts }
        val testFiles = files.filter {
            val p = it.path.lowercase()
            p.contains("/test") || it.name.lowercase().contains("test") }
        var totalLines = 0
        var todoCount = 0
        val todoSamples = mutableListOf<String>()
        val declared = HashSet<String>()
        val imports = mutableListOf<Pair<String, String>>() // ملف to import
        val largest = files.sortedByDescending { it.length() }.take(8)
        for (f in codeFiles.take(800)) {
            if (f.length() > 600_000) continue
            val text = try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { continue }
            val lines = text.lines()
            totalLines += lines.size
            lines.forEachIndexed { i, line ->
                if (Regex("(?i)\\b(TODO|FIXME|HACK|XXX)\\b").containsMatchIn(line)) {
                    todoCount++
                    if (todoSamples.size < 8)
                        todoSamples += "${c127Rel(store, f)}:${i + 1} ${line.trim().take(100)}"
                }
                Regex("^\\s*(?:public\\s+|private\\s+|internal\\s+|open\\s+|abstract\\s+|sealed\\s+|data\\s+|enum\\s+)*(?:class|object|interface|enum class)\\s+([A-Za-z_]\\w*)")
                    .find(line)?.let { declared += it.groupValues[1] }
                Regex("^\\s*import\\s+([\\w.]+)").find(line)?.let {
                    imports += c127Rel(store, f) to it.groupValues[1] }
            }
        }
        val knownPrefixes = listOf("android.", "androidx.", "kotlin.", "kotlinx.",
            "java.", "javax.", "org.json", "org.w3c", "org.xml", "com.google.",
            "com.thecrow.", "java.util", "java.io", "java.net")
        val suspicious = imports.filter { (_, imp) ->
            val last = imp.substringAfterLast('.')
            knownPrefixes.none { imp.startsWith(it) } &&
                last !in declared && last != "*" &&
                !imp.contains(".R") && !imp.endsWith(".BuildConfig")
        }.distinctBy { it.second }.take(20)
        val hasGradle = files.any { it.name in listOf("build.gradle.kts", "build.gradle",
            "settings.gradle.kts", "settings.gradle") }
        val hasManifest = files.any { it.name == "AndroidManifest.xml" }
        val hasWrapper = files.any { it.name == "gradlew" }
        val hasPackageJson = files.any { it.name == "package.json" }
        val hasRequirements = files.any { it.name in listOf("requirements.txt", "pyproject.toml") }
        val findings = mutableListOf<String>()
        if (testFiles.isEmpty() && codeFiles.isNotEmpty())
            findings += "لا ملفات اختبار: أضف اختبارات وحدة للدوال النقية على الأقل."
        if (suspicious.isNotEmpty())
            findings += "${suspicious.size} import مشبوه/غير محلول محلياً (تحقق dependency أو اسم)."
        if (todoCount > 0) findings += "$todoCount علامة TODO/FIXME تحتاج حسماً."
        if (hasGradle && !hasWrapper)
            findings += "مشروع Gradle بلا gradlew ملتزم: البناء قد يعتمد على توليد CI."
        if (largest.firstOrNull()?.length()?.let { it > 200_000 } == true)
            findings += "ملفات ضخمة (${largest.first().name} ${c127Human(largest.first().length())}): فكّر بالتقسيم."
        val report = buildString {
            append("فحص مشروع فعلي: ${c127Rel(store, root)}\n")
            append("- ملفات: ${files.size} (كود: ${codeFiles.size}، اختبارات: ${testFiles.size})، ")
            append("أسطر كود مقروءة: $totalLines\n")
            append("- لغات/امتدادات: ${byExt.take(10).joinToString { "${it.key}=${it.value}" }}\n")
            append("- بنية: Gradle=${if (hasGradle) "نعم" else "لا"}، " +
                "AndroidManifest=${if (hasManifest) "نعم" else "لا"}، " +
                "gradlew=${if (hasWrapper) "نعم" else "لا"}، " +
                "package.json=${if (hasPackageJson) "نعم" else "لا"}، " +
                "Python deps=${if (hasRequirements) "نعم" else "لا"}\n")
            append("- أصناف معلنة محلياً: ${declared.size}، imports: ${imports.size}\n")
            if (suspicious.isNotEmpty()) {
                append("- imports مشبوهة (ليست stdlib/Android ولا صنفاً محلياً):\n")
                suspicious.forEach { append("  ${it.first}: import ${it.second}\n") }
            }
            if (todoSamples.isNotEmpty()) {
                append("- TODO/FIXME ($todoCount):\n")
                todoSamples.forEach { append("  $it\n") }
            }
            append("- أكبر ملفات: ${largest.joinToString { "${it.name} (${c127Human(it.length())})" }}\n")
            append("خطة إصلاح من النتائج:\n")
            if (findings.isEmpty())
                append("1. لا ملاحظة بنيوية واضحة؛ شغّل البناء/الاختبارات وتحقق بـself_verify build.\n")
            else findings.forEachIndexed { i, f -> append("${i + 1}. $f\n") }
            append("حدّ صادق: فحص ثابت محلي، لا تجميع فعلي هنا؛ البناء الحقيقي عبر CI/تيرمنال لينكس.")
        }
        val reportFile = File(c127Dir(store), "reports")
            .apply { mkdirs() }
            .let { File(it, "inspect-${System.currentTimeMillis()}.md") }
        c127WriteAtomic(reportFile, "# فحص ${c127Rel(store, root)}\n\n$report\n")
        report + "\n(حُفظ التقرير في ${c127Rel(store, reportFile)})"
    }
}

// ---------- security_lab (مصرّح/دفاعي فقط) ----------
private suspend fun c127SecurityLab(store: CrowStore, a: JSONObject): String {
    val action = a.optString("action", "analyze_code").lowercase()
    val disclaimer = "\nنطاقي: تحليل ثابت مصرّح/دفاعي لما يملكه آرام أو مصرّح له باختباره. " +
        "بلا Metasploit ولا استغلال ولا تجاوز حواجز، وقيم الأسرار لا تُعرض أبداً."
    return when (action) {
        "analyze_file" -> {
            val path = a.optString("path").trim()
            val f = c127Resolve(store, path)
                ?: return "مسار خارج كمبيوتر الغراب مرفوض: $path"
            if (!f.isFile) return "لا ملف: $path"
            if (f.length() > 2_000_000)
                return "الملف كبير (${c127Human(f.length())}) للتحليل النصي الثابت؛ حلّل جزءاً منه."
            val text = withContext(Dispatchers.IO) {
                try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { "" } }
            if (text.isBlank()) return "ملف غير نصي/فارغ: لا تحليل ثابت ممكناً بصدق."
            val findings = crow127SecurityFindings(text, f.name)
            val sha = withContext(Dispatchers.IO) { c127Sha256(f) }
            buildString {
                append("تحليل أمني ثابت دفاعي: ${c127Rel(store, f)} ")
                append("(${c127Human(f.length())}، SHA-256=${sha.take(16)}…)\n")
                if (findings.isEmpty())
                    append("لا نتائج ضمن قواعد فحصي الثابتة (هذا لا يعني أماناً كاملاً).")
                else {
                    append("نتائج (${findings.size}):\n")
                    findings.forEach { append("- $it\n") }
                    append("إصلاحات دفاعية: انقل الأسرار لخزنة مشفرة، استبدل MD5/SHA1 بـSHA-256، ")
                    append("AES-GCM بدل ECB، https بدل http، عطّل وصول ملفات WebView، ")
                    append("واستعمل استعلامات مهيأة بدل دمج SQL.")
                }
                append(disclaimer)
            }
        }
        "analyze_code" -> {
            val code = a.optString("code")
            if (code.isBlank()) return "أعطني code لتحليله ثابتاً دفاعياً."
            val filename = a.optString("filename").ifBlank { "snippet" }.take(80)
            val findings = crow127SecurityFindings(code, filename)
            if (findings.isEmpty())
                "لا نتائج ضمن قواعد فحصي الثابتة على «$filename» (لا يعني أماناً كاملاً)." + disclaimer
            else "نتائج تحليل ثابت دفاعي على «$filename» (${findings.size}):\n" +
                findings.joinToString("\n") { "- $it" } + disclaimer
        }
        "headers" -> {
            val headersText = a.optString("headers_text").trim()
            val url = a.optString("url").trim()
            val headers: Map<String, String>
            val source: String
            if (headersText.isNotBlank()) {
                headers = headersText.lines().mapNotNull { line ->
                    val idx = line.indexOf(':')
                    if (idx <= 0) null
                    else line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                }.toMap()
                source = "ترويسات محفوظة أعطيتها"
                if (headers.isEmpty()) return "نص الترويسات غير قابل للقراءة (صيغة Name: value)."
            } else {
                val u = try { URL(url) } catch (e: Throwable) { null }
                if (u == null || u.protocol !in listOf("http", "https"))
                    return "أعطني url عاماً أو headers_text محفوظة لفحص الترويسات."
                if (withContext(Dispatchers.IO) { isPrivateHost(u.host) })
                    return "محظور: لا فحص لعناوين داخلية/خاصة."
                val fetched = withContext(Dispatchers.IO) {
                    val conn = u.openConnection() as HttpURLConnection
                    conn.connectTimeout = 20_000; conn.readTimeout = 20_000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", "TheCrow/1.27 security-lab")
                    val code = conn.responseCode
                    val map = LinkedHashMap<String, String>()
                    conn.headerFields.forEach { (k, v) ->
                        if (k != null) map[k] = v.joinToString("; ") }
                    conn.disconnect()
                    code to map
                }
                headers = fetched.second
                source = "$url (HTTP ${fetched.first})"
            }
            val findings = crow127HeaderFindings(headers)
            buildString {
                append("فحص ترويسات أمان: $source\n")
                append("ترويسات مقروءة: ${headers.keys.joinToString().take(300)}\n")
                findings.forEach { append("- $it\n") }
                append("إصلاح دفاعي: أضف HSTS وCSP وnosniff وframe-ancestors، ")
                append("واجعل الكوكيز Secure+HttpOnly+SameSite.")
                append(disclaimer)
            }
        }
        else -> "action غير معروفة (analyze_file/analyze_code/headers)."
    }
}

// ---------- deep_research_verified ----------
private data class C127Source(val title: String, val url: String, val domain: String)

private fun c127ParseSearchResults(raw: String): List<C127Source> {
    val out = mutableListOf<C127Source>()
    val lines = raw.lines()
    var title = ""
    for (line in lines) {
        val t = line.trim()
        when {
            t.startsWith("- ") -> title = t.removePrefix("- ").trim()
            t.startsWith("http://") || t.startsWith("https://") -> {
                val domain = try { URL(t).host.removePrefix("www.") }
                    catch (e: Throwable) { "" }
                if (domain.isNotBlank())
                    out += C127Source(title.ifBlank { domain }, t, domain)
                title = ""
            }
        }
    }
    return out.distinctBy { it.url }
}

private suspend fun c127DeepResearch(store: CrowStore, a: JSONObject): String {
    val query = a.optString("query").trim()
    if (query.isBlank()) return "أعطني query لأبحث بحثاً موثّقاً متقاطعاً."
    val formulations = crow127ResearchQueries(query)
    val perQuery = coroutineScope {
        formulations.map { q ->
            async(Dispatchers.IO) {
                q to try { WebTools.search(q) } catch (e: Throwable) { "" } }
        }.map { it.await() }
    }
    val all = perQuery.flatMap { c127ParseSearchResults(it.second) }
        .distinctBy { it.url }
    if (all.isEmpty())
        return "تعذّر البحث الموثّق عن «$query» الآن من كل الصياغات " +
            "(${formulations.joinToString("؛ ")}). لا نتيجة مختلقة؛ جرّب بعد قليل."
    val domains = all.groupBy { it.domain }
    // تقاطع: كلمات السؤال الجوهرية في عناوين نطاقات مستقلة
    val keyTokens = crow127Tokens(query).toSet()
    val supporting = domains.filter { (_, sources) ->
        sources.any { s ->
            val titleTokens = crow127Tokens(s.title).toSet()
            keyTokens.isEmpty() || titleTokens.intersect(keyTokens).isNotEmpty()
        }
    }
    val contradicting = all.count { s ->
        listOf("نفي", "تكذيب", "غير صحيح", "إشاعة", "false", "debunked")
            .any { crow127NormalizeArabic(s.title).contains(crow127NormalizeArabic(it)) } }
    val overallClass = crow127ClassifyClaim(supporting.size, contradicting)
    // تحقق فعلي: افتح أقوى مصدرين من نطاقين مختلفين وابحث مصطلحات السؤال
    val toFetch = domains.values.map { it.first() }.take(2)
    val fetchedNotes = mutableListOf<String>()
    for (src in toFetch) {
        val body = try { WebTools.fetch(src.url) } catch (e: Throwable) { "" }
        val bodyTokens = crow127Tokens(body).toSet()
        val matched = keyTokens.intersect(bodyTokens)
        fetchedNotes += if (body.startsWith("المصدر:"))
            "فتحت ${src.domain} فعلياً: مصطلحات مطابقة ${matched.size}/${keyTokens.size} " +
                "(${matched.joinToString().take(80)})"
        else "تعذّر فتح ${src.domain} للتحقق (${body.take(90)})"
    }
    val noteFile = File(c127Dir(store), "research")
        .apply { mkdirs() }
        .let { File(it, "research-${System.currentTimeMillis()}.md") }
    val report = buildString {
        append("بحث موثّق متقاطع عن «$query»\n")
        append("صياغات بحث حقيقية: ${formulations.joinToString("؛ ")}\n")
        append("مصادر: ${all.size} رابطاً من ${domains.size} نطاقاً مستقلاً؛ ")
        append("نطاقات مؤيدة بمصطلحات السؤال: ${supporting.size}؛ ")
        append("إشارات تعارض بالعناوين: $contradicting.\n")
        append("التصنيف العام: $overallClass ")
        append("(مؤكد=3+ نطاقات بلا تعارض، محتمل=نطاقان، ظن=أقل)\n")
        append("تحقق بالفتح الفعلي:\n")
        fetchedNotes.forEach { append("- $it\n") }
        append("المصادر مصنفة بنطاقاتها:\n")
        domains.entries.sortedByDescending { it.value.size }.take(12)
            .forEach { (domain, sources) ->
                val cls = crow127ClassifyClaim(
                    if (domain in supporting) supporting.size else 1, contradicting)
                append("- [$cls] $domain (${sources.size}):\n")
                sources.take(3).forEach { s ->
                    append("  ${s.title.take(110)}\n  ${s.url}\n") }
            }
        append("حدّ صادق: التصنيف بتقاطع النطاقات والعناوين وفتح مصدرين، ")
        append("لا قراءة بشرية كاملة لكل مصدر؛ افتح الروابط للحكم النهائي.")
    }
    c127WriteAtomic(noteFile, "# بحث: $query\n\n$report\n")
    LiveWork.log("بحث موثّق: $query", "تصنيف $overallClass من ${domains.size} نطاقاً", "result")
    return report + "\n(حُفظت مذكرة البحث في ${c127Rel(store, noteFile)})"
}
