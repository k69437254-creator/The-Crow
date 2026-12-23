package com.thecrow.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipFile
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sqrt

/**
 * 1.34 — خمسون أداة حقيقية جديدة تجعل الغراب مستقلاً أكثر دون تدخل آرام:
 * جرد/فحص ملفات، نصوص وبيانات، شبكة عامة (RSS/sitemap/robots/OG/API/طقس/
 * عملات/كتب/OSV)، حساب، صور، وسجلات ذاتية (قرارات/عادات/مصاريف/إحاطة).
 * كل أداة تنفذ عملاً فعلياً وترجع نتيجة قابلة للتحقق (مسار/بصمة/رقم/حالة).
 *
 * حدود ثابتة: لا كابتشا/أرقام وهمية/إيميل مؤقت/بطاقات/Metasploit؛ الأمن
 * مصرّح/دفاعي فقط (مسح أسرار دون كشف قيمها، تدقيق بريد نطاق، OSV)؛
 * الشبكة للروابط العامة فقط — host خاص/داخلي/محلي/.onion وبيانات اعتماد
 * داخل الرابط محظورة، وكل إعادة توجيه تُفحص من جديد؛ مهلات وحدود حجم
 * لكل جلب؛ لا أسرار في النتائج (redactSecrets على كل مخرج، وGPS الصور
 * لا تُعرض إحداثياته). الكتابة/الحذف/الإرسال الخارجي في CROW134_SENSITIVE
 * فيطلب موافقة آرام قبلها؛ بقية الحفظ داخل كمبيوتر الغراب فقط بمسارات
 * canonical محققة داخل store.computer.
 *
 * دمج الأب: crow134Tools(all) داخل crowTools، ودمج CROW134_SENSITIVE في
 * فحص الموافقة، وcrow134Tool(store, name, a) قبل fallback (null لغير
 * أدواته)، وcrow134PromptNote() في موجه النظام.
 */
val CROW134_SENSITIVE: Set<String> = setOf(
    "batch_rename_plan", "safe_trash_move", "workspace_search_replace",
    "unified_patch_apply", "webhook_post_json")

private fun c134S(desc: String) =
    JSONObject().put("type", "string").put("description", desc)
private fun c134N(desc: String) =
    JSONObject().put("type", "number").put("description", desc)
private fun c134B(desc: String) =
    JSONObject().put("type", "boolean").put("description", desc)
private fun c134P(vararg pairs: Pair<String, JSONObject>): JSONObject {
    val o = JSONObject(); pairs.forEach { o.put(it.first, it.second) }; return o
}
private fun c134Def(all: JSONArray, name: String, desc: String,
                    props: JSONObject, required: List<String> = emptyList()) {
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", name).put("description", desc)
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", props).put("required", JSONArray(required)))))
}

fun crow134Tools(all: JSONArray) {
    c134Def(all, "workspace_snapshot",
        "جرد فعلي لمجلد بكمبيوترك: عدد ملفات/حجم كلي/توزيع امتدادات/أكبر ملفات/أحدثها وبصمات SHA-256 (لملفات ≤5MB حتى 500) وحفظ تقرير JSON في logs. استعملها قبل أي عمل كبير لتعرف ما عندك فعلاً",
        c134P("path" to c134S("مجلد داخل كمبيوتر الغراب (افتراضي workspace)"),
            "save" to c134B("حفظ تقرير JSON (افتراضي true)")))
    c134Def(all, "file_tail_head",
        "اقرأ بداية و/أو نهاية ملف نصي كبير بأسطر مرقمة دون تحميله كله (حتى 20MB)",
        c134P("path" to c134S("مسار الملف"), "lines" to c134N("عدد الأسطر (افتراضي 40، حد 300)"),
            "mode" to c134S("head/tail/both (افتراضي both)")), listOf("path"))
    c134Def(all, "file_grep_lines",
        "ابحث Regex داخل ملف أو مجلد كاملاً وأعد المطابقات بأرقام الأسطر ومساراتها (ملفات نصية فقط، حدود حجم وعدد)",
        c134P("path" to c134S("ملف أو مجلد"), "pattern" to c134S("نمط Regex"),
            "ignore_case" to c134B("تجاهل حالة الأحرف"), "max" to c134N("حد النتائج (افتراضي 60)")),
        listOf("path", "pattern"))
    c134Def(all, "duplicate_file_finder",
        "اعثر على الملفات المكررة فعلاً بالحجم ثم بصمة SHA-256 داخل مجلد، مع الحجم المهدر بكل مجموعة",
        c134P("path" to c134S("المجلد (افتراضي workspace)")))
    c134Def(all, "disk_usage_breakdown",
        "استهلاك التخزين مفصلاً: حجم كل مجلد فرعي وعدد ملفاته، أكبر 15 ملفاً، والمساحة الحرة الفعلية",
        c134P("path" to c134S("المجلد (افتراضي جذر الكمبيوتر)")))
    c134Def(all, "archive_inspect",
        "افحص أرشيف ZIP دون استخراجه: عدد العناصر/أحجام/نسبة ضغط/أكبر عناصر/مسارات خطرة (../ أو مطلقة) قبل أي فك",
        c134P("path" to c134S("مسار ملف ZIP")), listOf("path"))
    c134Def(all, "project_todo_scan",
        "امسح مشروعاً عن TODO/FIXME/HACK/XXX بمواقعها الدقيقة (ملف:سطر) وعدّها لكل نوع",
        c134P("path" to c134S("مجلد المشروع (افتراضي workspace)")))
    c134Def(all, "checksum_manifest",
        "أنشئ manifest بصمات SHA-256 لمجلد أو تحقق منه لاحقاً: سليم/مفقود/متغير/زائد، بدليل بصمة لكل ملف",
        c134P("action" to c134S("create/verify"), "path" to c134S("المجلد"),
            "manifest" to c134S("مسار ملف manifest (افتراضي logs/checksums.txt)")),
        listOf("action", "path"))
    c134Def(all, "text_encoding_fix",
        "اكشف ترميز ملف نصي (UTF-8/UTF-16 BOM/‏windows-1256 عربي) وحوّله إلى نسخة UTF-8 نظيفة بجانبه مع تقرير الكشف",
        c134P("path" to c134S("مسار الملف"), "output" to c134S("مسار الإخراج اختيارياً")),
        listOf("path"))
    c134Def(all, "batch_rename_plan",
        "إعادة تسمية جماعية آمنة: معاينة خطة find→replace بملفات مجلد وكشف التصادمات أولاً، والتنفيذ فقط بـexecute=true (يحتاج موافقة آرام)",
        c134P("path" to c134S("المجلد"), "find" to c134S("نص يُبحث عنه بالاسم"),
            "replace" to c134S("البديل"), "execute" to c134B("نفّذ فعلاً (افتراضي معاينة فقط)"),
            "recursive" to c134B("شمل المجلدات الفرعية")), listOf("path", "find"))
    c134Def(all, "safe_trash_move",
        "مهملات داخلية قابلة للاسترجاع بدل الحذف النهائي: move/list/restore/purge_old (حذف ما تجاوز أياماً). يحتاج موافقة آرام",
        c134P("action" to c134S("move/list/restore/purge_old"),
            "path" to c134S("مسار الملف عند move"), "id" to c134S("معرف العنصر عند restore"),
            "days" to c134N("أيام الاحتفاظ عند purge_old (افتراضي 30)")), listOf("action"))
    c134Def(all, "workspace_search_replace",
        "بحث واستبدال عبر ملفات مجلد: معاينة عدد الاستبدالات بكل ملف أولاً، والتنفيذ بـexecute=true مع نسخة احتياطية للأصول (يحتاج موافقة آرام)",
        c134P("path" to c134S("المجلد"), "find" to c134S("النص أو Regex"),
            "replace" to c134S("البديل"), "regex" to c134B("find تعبير نمطي"),
            "execute" to c134B("نفّذ فعلاً (افتراضي معاينة)")), listOf("path", "find"))
    c134Def(all, "unified_patch_apply",
        "طبّق unified diff على ملف واحد مع تحقق سياق كل hunk قبل الكتابة؛ dry_run افتراضياً يعرض ما سيحدث دون لمس الملف (الكتابة تحتاج موافقة آرام)",
        c134P("path" to c134S("الملف الهدف"), "patch" to c134S("نص الـdiff"),
            "dry_run" to c134B("معاينة فقط (افتراضي true)")), listOf("path", "patch"))
    c134Def(all, "text_stats_report",
        "إحصاء نص حقيقي: أحرف/كلمات/جمل/فقرات/متوسطات/زمن قراءة/نسبة عربي-إنجليزي/أكثر كلمات تكراراً/تنوع مفردات",
        c134P("text" to c134S("النص"), "path" to c134S("أو ملف نصي بدلاً عنه")))
    c134Def(all, "csv_profile",
        "حلّل CSV (نصاً أو ملفاً، فاصل يُكتشف تلقائياً، اقتباس مدعوم): صفوف/أعمدة، ولكل عمود نوعه ومفقوداته ومميزاته وإحصاءه الرقمي أو أكثر قيمه",
        c134P("text" to c134S("نص CSV"), "path" to c134S("أو ملف CSV"),
            "delimiter" to c134S("فاصل صريح اختيارياً ( , ; \\t | )")))
    c134Def(all, "json_schema_infer",
        "استنتج بنية JSON فعلياً: أنواع الحقول ونسب حضورها بكل كائن وبنية عناصر المصفوفات المدمجة وعمق التداخل",
        c134P("text" to c134S("نص JSON"), "path" to c134S("أو ملف JSON")))
    c134Def(all, "log_analyzer",
        "حلّل سجلاً (نصاً أو ملفاً): عدّ مستويات ERROR/WARN/INFO/DEBUG، أكثر رسائل متكررة (أرقام مطبّعة)، أول/آخر طابع زمني، عينات أخطاء",
        c134P("text" to c134S("نص السجل"), "path" to c134S("أو ملف سجل")))
    c134Def(all, "arabic_text_normalize",
        "طبّع نصاً عربياً: إزالة تشكيل وتطويل، توحيد همزات/ألف/ياء/تاء مربوطة اختيارياً، أرقام عربية→غربية، مع عدّ التغييرات والنص الناتج",
        c134P("text" to c134S("النص العربي"),
            "aggressive" to c134B("توحيد ة→ه وى→ي أيضاً (افتراضي false)")), listOf("text"))
    c134Def(all, "keyword_extract",
        "استخرج كلمات مفتاحية من نص/ملف بتكرار فعلي مع استبعاد كلمات وقف عربية/إنجليزية، مرتبة بدرجة",
        c134P("text" to c134S("النص"), "path" to c134S("أو ملف"),
            "count" to c134N("عدد الكلمات (افتراضي 15)")))
    c134Def(all, "summarize_extractive",
        "لخّص نصاً/ملفاً تلخيصاً استخراجياً صادقاً: جمل أصلية مختارة بدرجة كلمات مفتاحية وموقع، بترتيبها الأصلي ونسبة ضغط معلنة",
        c134P("text" to c134S("النص"), "path" to c134S("أو ملف"),
            "sentences" to c134N("عدد جمل الملخص (افتراضي 5)")))
    c134Def(all, "text_redact_pii",
        "نقّح نصاً قبل مشاركته: إيميلات/هواتف/بطاقات (تحقق Luhn)/IBAN/روابط بتوكنات تُستبدل بعلامات، مع عدّ كل نوع دون عرض الأصل",
        c134P("text" to c134S("النص المراد تنقيحه")), listOf("text"))
    c134Def(all, "translation_glossary",
        "قاموس مصطلحات دائم خاص بك: add/lookup (بحث جزئي)/list/remove محفوظ بكمبيوترك لتوحيد ترجماتك",
        c134P("action" to c134S("add/lookup/list/remove"), "term" to c134S("المصطلح"),
            "translation" to c134S("الترجمة عند add"), "note" to c134S("ملاحظة اختيارياً")),
        listOf("action"))
    c134Def(all, "url_health_batch",
        "افحص حتى 10 روابط عامة بالتوازي فعلياً: حالة HTTP/زمن استجابة/رابط نهائي/عنوان صفحة، بمهلات وحدود حجم وروابط خاصة محظورة",
        c134P("urls" to c134S("روابط مفصولة بأسطر أو فواصل")), listOf("urls"))
    c134Def(all, "rss_feed_read",
        "اقرأ خلاصة RSS/Atom عامة واستخرج عناوين وروابط وتواريخ أحدث عناصرها فعلياً",
        c134P("url" to c134S("رابط الخلاصة"), "limit" to c134N("عدد العناصر (افتراضي 10)")),
        listOf("url"))
    c134Def(all, "sitemap_fetch_list",
        "اجلب sitemap.xml لموقع عام (أو رابط sitemap مباشر، وفهرس sitemaps يُتتبع مستوى واحداً) واعرض روابطه مجمعة بأقسامها",
        c134P("url" to c134S("رابط الموقع أو sitemap")), listOf("url"))
    c134Def(all, "robots_txt_check",
        "اقرأ robots.txt لموقع عام وقيّم فعلياً هل مسار معين مسموح لوكيل معين (أطول قاعدة مطابقة) مع sitemaps وcrawl-delay",
        c134P("url" to c134S("رابط الموقع"), "path" to c134S("المسار المراد فحصه (افتراضي /)"),
            "agent" to c134S("اسم الوكيل (افتراضي *)")), listOf("url"))
    c134Def(all, "open_graph_extract",
        "استخرج بيانات Open Graph/Twitter/canonical/وصف/عنوان من صفحة عامة كما هي بالمصدر",
        c134P("url" to c134S("رابط الصفحة")), listOf("url"))
    c134Def(all, "webpage_link_audit",
        "دقّق روابط صفحة عامة: داخلية/خارجية بعدّها، وفحص فعلي لعينة منها (حتى 15) لاكتشاف المكسور بحالته",
        c134P("url" to c134S("رابط الصفحة"),
            "check_limit" to c134N("عدد روابط تُفحص فعلياً (افتراضي 15)")), listOf("url"))
    c134Def(all, "webpage_archive_save",
        "أرشف صفحة عامة: نصها المستخرج وعنوانها ومصدرها وتاريخ الجلب وبصمة HTML في ملف Markdown بمساحتك، وأعد مساره وحجمه",
        c134P("url" to c134S("رابط الصفحة")), listOf("url"))
    c134Def(all, "public_api_get",
        "GET من API عامة بلا مفاتيح: يجلب JSON فعلياً ويستخرج مساراً نقطياً (a.b.0.c) إن حددته، بحد حجم ومهلة وروابط خاصة محظورة، دون أي ترويسات مصادقة",
        c134P("url" to c134S("رابط API العام"), "json_path" to c134S("مسار نقطي اختيارياً")),
        listOf("url"))
    c134Def(all, "webhook_post_json",
        "أرسل JSON بـPOST إلى رابط HTTPS عام (webhook) وأعد حالة الرد وجسمه المحدود منقحاً. إرسال خارجي يحتاج موافقة آرام، وترويسات مصادقة ممنوعة",
        c134P("url" to c134S("رابط HTTPS العام"), "json" to c134S("جسم JSON")),
        listOf("url", "json"))
    c134Def(all, "email_domain_audit",
        "تدقيق دفاعي لوضعية بريد نطاق عبر DNS-over-HTTPS العام: MX وSPF وDMARC (سياسة/نسبة/تقارير) مع درجة وتوصيات، دون إرسال أي بريد",
        c134P("domain" to c134S("النطاق مثل example.com")), listOf("domain"))
    c134Def(all, "secret_scan_workspace",
        "امسح ملفات مجلد بحثاً عن أسرار مضمنة (مفاتيح خاصة/AWS/GitHub/OpenAI/JWT/تعيينات password=) وأعد ملف:سطر:نوع فقط دون كشف أي قيمة أبداً",
        c134P("path" to c134S("المجلد (افتراضي workspace)")))
    c134Def(all, "weather_forecast_public",
        "طقس حقيقي من Open-Meteo المجاني بلا مفتاح: مدينة بالاسم أو lat/lon، حالي وتوقعات أيام (حرارة/رياح/احتمال مطر) بمصدره",
        c134P("city" to c134S("اسم مدينة"), "lat" to c134N("خط عرض بديلاً"),
            "lon" to c134N("خط طول"), "days" to c134N("أيام التوقع 1-7 (افتراضي 3)")))
    c134Def(all, "currency_convert_live",
        "حوّل عملة بسعر صرف حي من Frankfurter (ECB) مع السعر وتاريخه الفعليين، بلا مفتاح",
        c134P("amount" to c134N("المبلغ"), "from" to c134S("عملة المصدر ISO مثل USD"),
            "to" to c134S("عملة الهدف مثل IQD")), listOf("amount", "from", "to"))
    c134Def(all, "book_isbn_lookup",
        "ابحث كتاباً برقم ISBN أو عنوان/مؤلف عبر OpenLibrary العام: عنوان/مؤلف/سنة/صفحات/ناشر فعلياً من المصدر",
        c134P("query" to c134S("ISBN أو عنوان أو مؤلف")), listOf("query"))
    c134Def(all, "unit_convert_pro",
        "حوّل وحدات بدقة: طول/كتلة/حرارة/بيانات (KB وKiB مميزتان)/سرعة/ضغط/مساحة/حجم/زمن/طاقة، واعرض عامل التحويل",
        c134P("value" to c134N("القيمة"), "from" to c134S("وحدة المصدر مثل km, lb, MiB, F"),
            "to" to c134S("وحدة الهدف")), listOf("value", "from", "to"))
    c134Def(all, "date_math_planner",
        "حساب تواريخ فعلي: diff بين تاريخين/‏add أيام/‏business_days أيام عمل بينهما/‏countdown لموعد، مع يوم الأسبوع",
        c134P("action" to c134S("diff/add/business_days/countdown"),
            "date" to c134S("تاريخ yyyy-MM-dd"), "date2" to c134S("تاريخ ثانٍ عند diff/business_days"),
            "days" to c134N("أيام تُضاف عند add (سالب للطرح)")), listOf("action", "date"))
    c134Def(all, "loan_installment_calc",
        "احسب قسط قرض/تمويل: قسط شهري بمعادلة الإطفاء، مجموع فائدة ومدفوع، وملخص أول/آخر سنة وتاريخ انتهاء",
        c134P("principal" to c134N("أصل المبلغ"), "annual_rate" to c134N("فائدة سنوية %"),
            "months" to c134N("عدد الأشهر"), "down_payment" to c134N("دفعة أولى اختيارياً")),
        listOf("principal", "annual_rate", "months"))
    c134Def(all, "statistics_calc",
        "إحصاء قائمة أرقام: متوسط/وسيط/منوال/انحراف/ربيعيات/مدى، ومع قائمة ثانية ارتباط بيرسون وخط انحدار",
        c134P("numbers" to c134S("أرقام مفصولة بفواصل/مسافات"),
            "numbers2" to c134S("قائمة ثانية اختيارية للارتباط")), listOf("numbers"))
    c134Def(all, "expression_evaluator",
        "قيّم تعبيراً رياضياً بمحلّل آمن خاص (لا تنفيذ كود): + - * / % ^ أقواس ودوال sqrt/abs/log/ln/sin/cos/tan/round/floor/ceil وثوابت pi/e",
        c134P("expression" to c134S("التعبير مثل (3+4)*sqrt(16)")), listOf("expression"))
    c134Def(all, "dependency_vuln_osv",
        "افحص حزمة وإصداراً ضد قاعدة OSV.dev العامة دفاعياً: ثغرات معروفة بمعرفاتها وملخصها وإصدارات الإصلاح إن وُجدت",
        c134P("ecosystem" to c134S("PyPI/npm/Maven/Go/crates.io/NuGet"),
            "package" to c134S("اسم الحزمة"), "version" to c134S("الإصدار")),
        listOf("ecosystem", "package", "version"))
    c134Def(all, "timezone_meeting_planner",
        "حوّل موعداً بين مناطق زمنية وبيّن لكل منطقة وقتها المحلي وهل يقع ضمن ساعات عمل 9-17، لتخطيط اجتماع دون لبس",
        c134P("datetime" to c134S("yyyy-MM-dd HH:mm"), "from_tz" to c134S("منطقة المصدر مثل Asia/Baghdad"),
            "to_tzs" to c134S("مناطق هدف مفصولة بفواصل")), listOf("datetime", "from_tz", "to_tzs"))
    c134Def(all, "color_palette_extract",
        "استخرج الألوان المهيمنة فعلياً من صورة بمساحتك بتكميم بكسلاتها: hex ونسبة كل لون",
        c134P("path" to c134S("مسار الصورة"), "count" to c134N("عدد الألوان (افتراضي 6)")),
        listOf("path"))
    c134Def(all, "image_metadata_read",
        "اقرأ بيانات صورة فعلياً: أبعاد/نوع/حجم وEXIF (تاريخ/كاميرا/اتجاه) مع إخفاء إحداثيات GPS تماماً (وجودها فقط يُذكر)",
        c134P("path" to c134S("مسار الصورة")), listOf("path"))
    c134Def(all, "image_resize_compress",
        "صغّر/اضغط صورة بمساحتك واحفظ نسخة بأبعاد وحجم متحقق منهما بعد الحفظ، دون لمس الأصل",
        c134P("path" to c134S("مسار الصورة"), "max_dim" to c134N("أكبر بعد بالبكسل (افتراضي 1280)"),
            "quality" to c134N("جودة JPEG 10-100 (افتراضي 82)"),
            "format" to c134S("jpeg/png (افتراضي jpeg)")), listOf("path"))
    c134Def(all, "decision_log",
        "سجل قرارات دائم: add (قرار/سبب/بدائل/مراجعة بعد أيام)/list/review_due لما حان مراجعته، محفوظ بكمبيوترك",
        c134P("action" to c134S("add/list/review_due"), "decision" to c134S("القرار"),
            "reason" to c134S("السبب"), "alternatives" to c134S("بدائل رُفضت"),
            "review_days" to c134N("مراجعة بعد كم يوم")), listOf("action"))
    c134Def(all, "habit_tracker_log",
        "تتبع عادات يومية فعلي: checkin/stats (سلسلة حالية وأطول وآخر 14 يوماً)/list، محفوظ بكمبيوترك",
        c134P("action" to c134S("checkin/stats/list"), "habit" to c134S("اسم العادة"),
            "date" to c134S("تاريخ yyyy-MM-dd اختيارياً (افتراضي اليوم)")), listOf("action"))
    c134Def(all, "expense_ledger",
        "دفتر مصاريف دائم: add (مبلغ/فئة/ملاحظة/عملة)/list/summary بمجاميع فئات وهذا الشهر، محفوظ بكمبيوترك",
        c134P("action" to c134S("add/list/summary"), "amount" to c134N("المبلغ"),
            "category" to c134S("الفئة"), "note" to c134S("ملاحظة"),
            "currency" to c134S("عملة (افتراضي IQD)")), listOf("action"))
    c134Def(all, "daily_briefing_build",
        "ابنِ إحاطة يومك من بيانات فعلية: جدولة قادمة/مهمة معلقة/نقطة استئناف/ملفات حديثة/مساحة حرة/مصاريف الشهر/عادات اليوم، واحفظها Markdown في logs",
        c134P("save" to c134B("حفظ الإحاطة ملفاً (افتراضي true)")))
}

fun crow134PromptNote(): String = """
قواعد 1.34 الملزمة:
- عندك 50 أداة جديدة حقيقية (workspace_snapshot/file_grep_lines/duplicate_file_finder/csv_profile/rss_feed_read/weather_forecast_public/currency_convert_live/secret_scan_workspace/expense_ledger/daily_briefing_build وغيرها): استعملها بنفسك دون سؤال آرام متى احتجت جرداً أو فحصاً أو حساباً أو معلومة عامة، واذكر دليل نتيجتها (مسار/بصمة/رقم/مصدر) ولا تدّعِ نتيجة بلا أداة.
- أدوات الشبكة الجديدة للروابط العامة فقط؛ رابط خاص/داخلي محظور ولا تحاول تجاوزه. webhook_post_json وبقية CROW134_SENSITIVE (إعادة تسمية/مهملات/بحث واستبدال/تطبيق patch) تحتاج موافقة آرام، وبقية الأدوات تعمل وحدك.
- المعاينة قبل التدمير: batch_rename_plan وworkspace_search_replace وunified_patch_apply تعاين أولاً ولا تنفذ إلا بطلب صريح؛ safe_trash_move بدل الحذف النهائي.
- secret_scan_workspace وtext_redact_pii وimage_metadata_read لا تكشف قيم أسرار ولا إحداثيات GPS أبداً؛ انقل نتيجتها كما هي دون إعادة بناء القيم.
""".trimIndent()

// ---------- shared helpers (paths, hashing, capped public HTTP) ----------

private fun JSONObject.c134Str(k: String): String = optString(k).trim()
private fun JSONObject.c134Num(k: String, def: Double): Double {
    val v = optDouble(k, Double.NaN); return if (v.isNaN()) def else v
}
private fun JSONObject.c134Int(k: String, def: Int): Int =
    c134Num(k, def.toDouble()).toInt()
private fun JSONObject.c134Bool(k: String, def: Boolean): Boolean =
    if (has(k)) optBoolean(k, def) else def

/** Canonical file strictly inside the crow computer; null when escaping. */
private fun c134File(store: CrowStore, path: String): File? {
    val root = store.computer.canonicalFile
    val f = File(root, path.removePrefix("/")).canonicalFile
    return if (f.path == root.path || f.path.startsWith(root.path + File.separator)) f else null
}
private fun c134Rel(store: CrowStore, f: File): String =
    f.canonicalFile.path.removePrefix(store.computer.canonicalFile.path)
        .removePrefix(File.separator).ifBlank { "." }

private fun c134Walk(dir: File, maxFiles: Int = 3000): List<File> {
    if (dir.isFile) return listOf(dir)
    val out = ArrayList<File>()
    val stack = java.util.ArrayDeque<File>(); stack.add(dir)
    while (stack.isNotEmpty() && out.size < maxFiles) {
        val cur = stack.removeLast()
        val kids = cur.listFiles() ?: continue
        for (k in kids) {
            if (k.isDirectory) stack.add(k) else { out.add(k); if (out.size >= maxFiles) break }
        }
    }
    return out
}

private fun c134Sha256(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes)
        .joinToString("") { "%02x".format(it) }
private fun c134Sha256(f: File): String {
    val md = MessageDigest.getInstance("SHA-256")
    f.inputStream().use { input ->
        val buf = ByteArray(64 * 1024)
        while (true) { val n = input.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
    }
    return md.digest().joinToString("") { "%02x".format(it) }
}
private fun c134Human(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(Locale.US, bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(Locale.US, bytes / 1048576.0)
    else -> "%.2f GB".format(Locale.US, bytes / 1073741824.0)
}
private fun c134Fmt(v: Double): String =
    if (v == floor(v) && abs(v) < 1e15) "%,.0f".format(Locale.US, v)
    else "%,.4f".format(Locale.US, v).trimEnd('0').trimEnd('.')
private fun c134Stamp(ms: Long = System.currentTimeMillis()): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

private val C134_TEXT_EXT = setOf("txt", "md", "kt", "kts", "java", "py", "js", "ts",
    "json", "xml", "html", "htm", "css", "csv", "log", "sh", "yml", "yaml", "toml",
    "ini", "cfg", "gradle", "properties", "c", "cpp", "h", "rs", "go", "php", "rb",
    "swift", "dart", "sql", "env", "gitignore", "pro", "rules")

/** Small JSON-array stores under memory/crow134 (glossary, ledgers...). */
@Synchronized
private fun c134LoadArr(store: CrowStore, name: String): JSONArray {
    val f = File(store.computer, "memory/crow134/$name")
    if (!f.isFile) return JSONArray()
    return try { JSONArray(f.readText(Charsets.UTF_8)) } catch (e: Throwable) { JSONArray() }
}
@Synchronized
private fun c134SaveArr(store: CrowStore, name: String, arr: JSONArray) {
    val f = File(store.computer, "memory/crow134/$name")
    f.parentFile?.mkdirs()
    val tmp = File(f.parentFile, "$name.tmp")
    tmp.writeText(arr.toString(), Charsets.UTF_8)
    if (!tmp.renameTo(f)) { f.writeText(arr.toString(), Charsets.UTF_8); tmp.delete() }
}

private class C134Resp(val code: Int, val finalUrl: String, val body: ByteArray,
                       val contentType: String, val ms: Long, val truncated: Boolean,
                       val location: String = "") {
    fun text(): String {
        val cs = Regex("charset=([\\w.-]+)", RegexOption.IGNORE_CASE)
            .find(contentType)?.groupValues?.get(1)
        val charset = try { if (cs != null) Charset.forName(cs) else Charsets.UTF_8 }
            catch (e: Throwable) { Charsets.UTF_8 }
        return String(body, charset)
    }
}

/**
 * Public-only HTTP with hard guards: http/https, no URL credentials, host
 * must resolve public (isPrivateHost), .onion refused, manual redirects
 * re-checked per hop, timeout + body cap. Throws IllegalArgumentException
 * with an Arabic reason when blocked; never sends auth headers.
 */
private suspend fun c134Http(url: String, method: String = "GET",
                             body: String? = null, cap: Int = 512_000,
                             timeoutMs: Int = 15_000,
                             accept: String = "*/*"): C134Resp =
    withContext(Dispatchers.IO) {
        var current = url.trim()
        var hops = 0
        while (true) {
            val u = try { URL(current) } catch (e: Throwable) {
                throw IllegalArgumentException("رابط غير صالح: ${current.take(120)}") }
            if (u.protocol != "http" && u.protocol != "https")
                throw IllegalArgumentException("فقط http/https مسموح.")
            if (u.userInfo != null)
                throw IllegalArgumentException("رابط يحمل بيانات اعتماد مرفوض.")
            val host = u.host?.lowercase().orEmpty()
            if (host.isBlank() || host.endsWith(".onion") || host.endsWith(".local") ||
                host.endsWith(".internal") || isPrivateHost(host))
                throw IllegalArgumentException("محظور: مضيف خاص/داخلي/محلي ($host).")
            val started = System.currentTimeMillis()
            val conn = u.openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "TheCrow/1.34 (personal agent)")
            conn.setRequestProperty("Accept", accept)
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val location = conn.getHeaderField("Location").orEmpty()
            if (method == "GET" && code in listOf(301, 302, 303, 307, 308) &&
                location.isNotBlank()) {
                conn.disconnect()
                if (++hops > 5) throw IllegalArgumentException("إعادات توجيه كثيرة (>5).")
                current = URL(u, location).toString()
                continue
            }
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val out = ByteArrayOutputStream()
            var truncated = false
            stream?.use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf); if (n <= 0) break
                    if (out.size() + n > cap) {
                        out.write(buf, 0, max(0, cap - out.size())); truncated = true; break
                    }
                    out.write(buf, 0, n)
                }
            }
            val resp = C134Resp(code, current, out.toByteArray(),
                conn.contentType.orEmpty(), System.currentTimeMillis() - started,
                truncated, location)
            conn.disconnect()
            return@withContext resp
        }
        @Suppress("UNREACHABLE_CODE")
        throw IllegalStateException("unreachable")
    }

private fun c134TitleOf(html: String): String =
    Regex("(?is)<title[^>]*>(.*?)</title>").find(html)?.groupValues?.get(1)
        ?.let { stripHtml(it) }?.take(140).orEmpty()
private fun c134Enc(s: String): String = URLEncoder.encode(s, "UTF-8")

// ---------- file / workspace tools ----------

private fun c134Snapshot(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path").ifBlank { "workspace" })
        ?: return "workspace_snapshot: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "workspace_snapshot: لا يوجد ${a.c134Str("path")}."
    val files = c134Walk(dir)
    val total = files.sumOf { it.length() }
    val byExt = files.groupingBy { it.extension.lowercase().ifBlank { "(بلا امتداد)" } }
        .eachCount().entries.sortedByDescending { it.value }.take(10)
    val largest = files.sortedByDescending { it.length() }.take(10)
    val newest = files.sortedByDescending { it.lastModified() }.take(5)
    var hashed = 0
    val entries = JSONArray()
    for (f in files.take(500)) {
        val o = JSONObject().put("path", c134Rel(store, f)).put("bytes", f.length())
            .put("modified", f.lastModified())
        if (f.length() <= 5_000_000) { o.put("sha256", c134Sha256(f)); hashed++ }
        entries.put(o)
    }
    var reportNote = ""
    if (a.c134Bool("save", true)) {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val report = File(store.computer, "logs/crow134-snapshot-$stamp.json")
        report.parentFile?.mkdirs()
        report.writeText(JSONObject().put("generated", c134Stamp())
            .put("root", c134Rel(store, dir)).put("files", files.size)
            .put("totalBytes", total).put("entries", entries).toString(1),
            Charsets.UTF_8)
        reportNote = "\nالتقرير محفوظ: ${c134Rel(store, report)} (${c134Human(report.length())})"
    }
    return buildString {
        append("workspace_snapshot ✓ ${c134Rel(store, dir)}: ${files.size} ملفاً، ")
        append("${c134Human(total)} إجمالاً، بصمات SHA-256 محسوبة لـ$hashed ملفاً.\n")
        append("الامتدادات: " + byExt.joinToString("، ") { "${it.key}×${it.value}" } + "\n")
        append("أكبر ملفات:\n" + largest.joinToString("\n") {
            "- ${c134Rel(store, it)} (${c134Human(it.length())})" })
        append("\nأحدث ملفات:\n" + newest.joinToString("\n") {
            "- ${c134Rel(store, it)} (${c134Stamp(it.lastModified())})" })
        append(reportNote)
    }
}

private fun c134TailHead(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "file_tail_head: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "file_tail_head: لا ملف ${a.c134Str("path")}."
    if (f.length() > 20_000_000) return "file_tail_head: الملف ${c134Human(f.length())} فوق حد 20MB."
    val lines = f.readLines(Charsets.UTF_8)
    val n = a.c134Int("lines", 40).coerceIn(1, 300)
    val mode = a.c134Str("mode").lowercase().ifBlank { "both" }
    fun numbered(range: IntRange): String = range.joinToString("\n") {
        "${it + 1}: ${lines[it].take(300)}" }
    return buildString {
        append("file_tail_head ✓ ${c134Rel(store, f)} — ${lines.size} سطراً، ${c134Human(f.length())}\n")
        if (mode != "tail") append("--- البداية ---\n" +
            numbered(0 until min(n, lines.size)) + "\n")
        if (mode != "head" && lines.size > n) append("--- النهاية ---\n" +
            numbered(max(0, lines.size - n) until lines.size))
    }
}

private fun c134Grep(store: CrowStore, a: JSONObject): String {
    val root = c134File(store, a.c134Str("path"))
        ?: return "file_grep_lines: مسار خارج كمبيوتر الغراب مرفوض."
    if (!root.exists()) return "file_grep_lines: لا يوجد ${a.c134Str("path")}."
    val regex = try {
        Regex(a.c134Str("pattern"),
            if (a.c134Bool("ignore_case", false)) setOf(RegexOption.IGNORE_CASE)
            else emptySet())
    } catch (e: Throwable) { return "file_grep_lines: نمط Regex غير صالح: ${e.message}" }
    val maxHits = a.c134Int("max", 60).coerceIn(1, 300)
    val hits = ArrayList<String>(); var scanned = 0
    for (f in c134Walk(root, 1500)) {
        if (hits.size >= maxHits) break
        if (f.extension.lowercase() !in C134_TEXT_EXT || f.length() > 2_000_000) continue
        scanned++
        val lines = try { f.readLines(Charsets.UTF_8) } catch (e: Throwable) { continue }
        lines.forEachIndexed { i, line ->
            if (hits.size < maxHits && regex.containsMatchIn(line))
                hits.add("${c134Rel(store, f)}:${i + 1}: ${line.trim().take(220)}")
        }
    }
    return "file_grep_lines ✓ فحصت $scanned ملفاً نصياً، ${hits.size} مطابقة" +
        (if (hits.size >= maxHits) " (بلغت الحد)" else "") + ":\n" +
        if (hits.isEmpty()) "(لا مطابقات)" else hits.joinToString("\n")
}

private fun c134Duplicates(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path").ifBlank { "workspace" })
        ?: return "duplicate_file_finder: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "duplicate_file_finder: لا يوجد ${a.c134Str("path")}."
    val files = c134Walk(dir, 2000).filter { it.length() > 0 }
    val groups = files.groupBy { it.length() }.values.filter { it.size > 1 }
        .flatMap { sameSize -> sameSize.groupBy { c134Sha256(it) }.values }
        .filter { it.size > 1 }.sortedByDescending { it[0].length() * (it.size - 1) }
    if (groups.isEmpty())
        return "duplicate_file_finder ✓ فحصت ${files.size} ملفاً بالبصمة: لا مكررات."
    val wasted = groups.sumOf { it[0].length() * (it.size - 1) }
    return "duplicate_file_finder ✓ ${groups.size} مجموعة مكررة، مهدر ${c134Human(wasted)}:\n" +
        groups.take(25).joinToString("\n") { g ->
            "- ${g.size}× ${c134Human(g[0].length())} sha256=${c134Sha256(g[0]).take(12)}…\n" +
                g.joinToString("\n") { "  ${c134Rel(store, it)}" } }
}

private fun c134DiskUsage(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path"))
        ?: return "disk_usage_breakdown: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "disk_usage_breakdown: لا يوجد ${a.c134Str("path")}."
    val files = c134Walk(dir, 5000)
    val total = files.sumOf { it.length() }
    val byTop = files.groupBy {
        c134Rel(store, it).substringBefore(File.separator) }
        .mapValues { e -> e.value.size to e.value.sumOf { it.length() } }
        .entries.sortedByDescending { it.value.second }
    return buildString {
        append("disk_usage_breakdown ✓ ${c134Rel(store, dir)}: ${files.size} ملفاً، ")
        append("${c134Human(total)}، حر فعلياً ${c134Human(dir.usableSpace)}.\n")
        append(byTop.joinToString("\n") {
            "- ${it.key}: ${it.value.first} ملفاً، ${c134Human(it.value.second)}" })
        append("\nأكبر 15 ملفاً:\n" + files.sortedByDescending { it.length() }.take(15)
            .joinToString("\n") { "- ${c134Rel(store, it)} (${c134Human(it.length())})" })
    }
}

private fun c134ArchiveInspect(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "archive_inspect: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "archive_inspect: لا ملف ${a.c134Str("path")}."
    val zip = try { ZipFile(f) } catch (e: Throwable) {
        return "archive_inspect: ليس ZIP صالحاً (${e.message?.take(120)})." }
    zip.use {
        val entries = java.util.Collections.list(it.entries())
        val uncompressed = entries.sumOf { e -> max(0L, e.size) }
        val dangerous = entries.filter { e ->
            e.name.startsWith("/") || e.name.split('/').contains("..") }
        val ratio = if (uncompressed > 0) f.length() * 100 / uncompressed else 0
        return buildString {
            append("archive_inspect ✓ ${c134Rel(store, f)} (${c134Human(f.length())}): ")
            append("${entries.size} عنصراً، غير مضغوط ${c134Human(uncompressed)}، ")
            append("حجم الأرشيف $ratio% منه.\n")
            if (dangerous.isNotEmpty()) append("⚠ مسارات خطرة (zip-slip) ${dangerous.size}: " +
                dangerous.take(10).joinToString("، ") { e -> e.name } + "\n")
            append("أكبر عناصر:\n" + entries.sortedByDescending { e -> e.size }.take(15)
                .joinToString("\n") { e -> "- ${e.name} (${c134Human(max(0L, e.size))})" })
        }
    }
}

private fun c134TodoScan(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path").ifBlank { "workspace" })
        ?: return "project_todo_scan: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "project_todo_scan: لا يوجد ${a.c134Str("path")}."
    val regex = Regex("\\b(TODO|FIXME|HACK|XXX)\\b[: ]?(.*)")
    val hits = ArrayList<Pair<String, String>>(); var scanned = 0
    for (f in c134Walk(dir, 2000)) {
        if (f.extension.lowercase() !in C134_TEXT_EXT || f.length() > 2_000_000) continue
        scanned++
        try { f.readLines(Charsets.UTF_8).forEachIndexed { i, line ->
            regex.find(line)?.let { m ->
                if (hits.size < 300) hits.add(m.groupValues[1] to
                    "${c134Rel(store, f)}:${i + 1}: ${m.groupValues[2].trim().take(160)}") } }
        } catch (e: Throwable) { /* skip unreadable */ }
    }
    if (hits.isEmpty()) return "project_todo_scan ✓ فحصت $scanned ملفاً: لا TODO/FIXME/HACK/XXX."
    val counts = hits.groupingBy { it.first }.eachCount()
    return "project_todo_scan ✓ فحصت $scanned ملفاً، ${hits.size} علامة " +
        counts.entries.joinToString("، ") { "${it.key}×${it.value}" } + ":\n" +
        hits.take(80).joinToString("\n") { "- [${it.first}] ${it.second}" }
}

private fun c134ChecksumManifest(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path"))
        ?: return "checksum_manifest: مسار خارج كمبيوتر الغراب مرفوض."
    val manifest = c134File(store, a.c134Str("manifest").ifBlank { "logs/checksums.txt" })
        ?: return "checksum_manifest: مسار manifest خارج كمبيوتر الغراب مرفوض."
    val files = c134Walk(dir, 3000).filter { it.canonicalFile != manifest.canonicalFile }
    return when (a.c134Str("action").lowercase()) {
        "create" -> {
            manifest.parentFile?.mkdirs()
            manifest.writeText(files.sortedBy { c134Rel(store, it) }.joinToString("\n") {
                "${c134Sha256(it)}  ${c134Rel(store, it)}" } + "\n", Charsets.UTF_8)
            "checksum_manifest ✓ أُنشئ ${c134Rel(store, manifest)} ببصمات ${files.size} ملفاً " +
                "من ${c134Rel(store, dir)}."
        }
        "verify" -> {
            if (!manifest.isFile) return "checksum_manifest: لا manifest في " +
                "${c134Rel(store, manifest)}؛ أنشئه بـaction=create أولاً."
            val expected = manifest.readLines(Charsets.UTF_8).mapNotNull { line ->
                val parts = line.split("  ", limit = 2)
                if (parts.size == 2) parts[1].trim() to parts[0].trim() else null }.toMap()
            var ok = 0; val missing = ArrayList<String>(); val changed = ArrayList<String>()
            for ((rel, sha) in expected) {
                val f = c134File(store, rel)
                when {
                    f == null || !f.isFile -> missing.add(rel)
                    c134Sha256(f) == sha -> ok++
                    else -> changed.add(rel)
                }
            }
            val extra = files.map { c134Rel(store, it) }.filter { it !in expected }
            buildString {
                append("checksum_manifest ✓ تحقق من ${expected.size} بصمة: سليم $ok، ")
                append("مفقود ${missing.size}، متغير ${changed.size}، زائد ${extra.size}.")
                if (missing.isNotEmpty()) append("\nمفقود:\n" +
                    missing.take(20).joinToString("\n") { "- $it" })
                if (changed.isNotEmpty()) append("\nمتغير:\n" +
                    changed.take(20).joinToString("\n") { "- $it" })
                if (extra.isNotEmpty()) append("\nزائد:\n" +
                    extra.take(20).joinToString("\n") { "- $it" })
            }
        }
        else -> "checksum_manifest: action يجب أن تكون create أو verify."
    }
}

private fun c134EncodingFix(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "text_encoding_fix: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "text_encoding_fix: لا ملف ${a.c134Str("path")}."
    if (f.length() > 10_000_000) return "text_encoding_fix: فوق حد 10MB."
    val bytes = f.readBytes()
    val (detected, text) = when {
        bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() &&
            bytes[2] == 0xBF.toByte() ->
            "UTF-8 مع BOM" to String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
            "UTF-16LE" to String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
        bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
            "UTF-16BE" to String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        else -> {
            val strict = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
            try {
                "UTF-8 سليم" to strict.decode(ByteBuffer.wrap(bytes)).toString()
            } catch (e: Throwable) {
                "windows-1256 (عربي)" to String(bytes, Charset.forName("windows-1256"))
            }
        }
    }
    val out = c134File(store, a.c134Str("output").ifBlank {
        c134Rel(store, f).substringBeforeLast('.') + ".utf8.txt" })
        ?: return "text_encoding_fix: مسار إخراج خارج كمبيوتر الغراب مرفوض."
    out.parentFile?.mkdirs()
    out.writeText(text, Charsets.UTF_8)
    val replacements = text.count { it == '�' }
    return "text_encoding_fix ✓ كُشف الترميز: $detected. كُتبت نسخة UTF-8 إلى " +
        "${c134Rel(store, out)} (${text.length} حرفاً، ${c134Human(out.length())}" +
        (if (replacements > 0) "، ⚠ $replacements حرف استبدال" else "") +
        ")؛ الأصل لم يُلمس."
}

private fun c134BatchRename(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path"))
        ?: return "batch_rename_plan: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.isDirectory) return "batch_rename_plan: لا مجلد ${a.c134Str("path")}."
    val find = a.c134Str("find"); val replace = a.optString("replace")
    if (find.isEmpty()) return "batch_rename_plan: find فارغ."
    val candidates = (if (a.c134Bool("recursive", false)) c134Walk(dir, 2000)
        else (dir.listFiles()?.filter { it.isFile } ?: emptyList()))
        .filter { it.name.contains(find) }
    if (candidates.isEmpty()) return "batch_rename_plan: لا ملفات تحمل «$find» باسمها هنا."
    val plan = candidates.map { f -> f to File(f.parentFile, f.name.replace(find, replace)) }
    val collisions = plan.filter { (src, dst) ->
        dst.exists() && dst.canonicalFile != src.canonicalFile }
    val dupTargets = plan.groupBy { it.second.canonicalPath }.filter { it.value.size > 1 }
    val preview = plan.take(40).joinToString("\n") {
        "- ${c134Rel(store, it.first)} ← ${it.second.name}" }
    if (!a.c134Bool("execute", false))
        return "batch_rename_plan (معاينة فقط، لم يُغيَّر شيء): ${plan.size} ملفاً\n$preview" +
            (if (collisions.isNotEmpty() || dupTargets.isNotEmpty())
                "\n⚠ تصادمات ${collisions.size + dupTargets.size}: التنفيذ سيُرفض حتى تُحل."
            else "\nلا تصادمات؛ execute=true ينفذ.")
    if (collisions.isNotEmpty() || dupTargets.isNotEmpty())
        return "batch_rename_plan: رُفض التنفيذ لوجود تصادمات أسماء " +
            "(${collisions.size + dupTargets.size})؛ لم يُغيَّر شيء.\n$preview"
    var done = 0
    for ((src, dst) in plan) if (src.renameTo(dst)) done++
    return "batch_rename_plan ✓ أُعيدت تسمية $done من ${plan.size} ملفاً فعلياً:\n$preview"
}

private fun c134SafeTrash(store: CrowStore, a: JSONObject): String {
    val trashDir = File(store.computer, "memory/crow134/trash").apply { mkdirs() }
    val index = c134LoadArr(store, "trash-index.json")
    return when (a.c134Str("action").lowercase()) {
        "move" -> {
            val f = c134File(store, a.c134Str("path"))
                ?: return "safe_trash_move: مسار خارج كمبيوتر الغراب مرفوض."
            if (!f.exists()) return "safe_trash_move: لا يوجد ${a.c134Str("path")}."
            if (c134Rel(store, f).startsWith("memory/crow134/trash"))
                return "safe_trash_move: الملف أصلاً بالمهملات."
            val id = System.currentTimeMillis().toString(36) + "-" +
                (1000..9999).random()
            val dest = File(trashDir, "$id-${f.name}")
            val moved = if (f.isDirectory) f.copyRecursively(dest, overwrite = false) &&
                f.deleteRecursively() else f.renameTo(dest) ||
                (f.copyTo(dest, overwrite = false).exists() && f.delete())
            if (!moved) return "safe_trash_move: تعذّر نقل ${c134Rel(store, f)}؛ بقي مكانه."
            index.put(JSONObject().put("id", id).put("original", c134Rel(store, f))
                .put("stored", dest.name).put("at", System.currentTimeMillis())
                .put("bytes", if (dest.isFile) dest.length() else
                    c134Walk(dest).sumOf { it.length() }))
            c134SaveArr(store, "trash-index.json", index)
            "safe_trash_move ✓ نُقل إلى المهملات الداخلية بمعرف $id " +
                "(أصله ${c134Rel(store, f)})؛ restore يعيده، لا حذف نهائي حدث."
        }
        "list" -> {
            if (index.length() == 0) return "safe_trash_move: المهملات فارغة."
            "safe_trash_move: ${index.length()} عنصراً بالمهملات:\n" +
                (0 until index.length()).joinToString("\n") { i ->
                    val o = index.getJSONObject(i)
                    "- ${o.optString("id")}: ${o.optString("original")} " +
                        "(${c134Human(o.optLong("bytes"))}، ${c134Stamp(o.optLong("at"))})" }
        }
        "restore" -> {
            val id = a.c134Str("id")
            var found: JSONObject? = null; var foundIdx = -1
            for (i in 0 until index.length()) {
                val o = index.getJSONObject(i)
                if (o.optString("id") == id) { found = o; foundIdx = i; break }
            }
            val entry = found ?: return "safe_trash_move: لا عنصر بمعرف $id."
            val stored = File(trashDir, entry.optString("stored"))
            val target = c134File(store, entry.optString("original"))
                ?: return "safe_trash_move: مسار أصلي غير صالح."
            if (!stored.exists()) return "safe_trash_move: العنصر مفقود من المهملات فعلياً."
            if (target.exists()) return "safe_trash_move: الهدف ${c134Rel(store, target)} " +
                "موجود أصلاً؛ لن أكتب فوقه."
            target.parentFile?.mkdirs()
            val ok = if (stored.isDirectory)
                stored.copyRecursively(target, overwrite = false) &&
                    stored.deleteRecursively()
            else stored.renameTo(target) ||
                (stored.copyTo(target, overwrite = false).exists() && stored.delete())
            if (!ok) return "safe_trash_move: تعذّرت الاستعادة؛ العنصر باقٍ بالمهملات."
            index.remove(foundIdx); c134SaveArr(store, "trash-index.json", index)
            "safe_trash_move ✓ استُعيد إلى ${c134Rel(store, target)} فعلياً."
        }
        "purge_old" -> {
            val days = a.c134Int("days", 30).coerceIn(0, 3650)
            val cutoff = System.currentTimeMillis() - days * 86_400_000L
            var purged = 0; var freed = 0L
            val keep = JSONArray()
            for (i in 0 until index.length()) {
                val o = index.getJSONObject(i)
                if (o.optLong("at") < cutoff) {
                    val stored = File(trashDir, o.optString("stored"))
                    freed += o.optLong("bytes")
                    if (stored.exists()) stored.deleteRecursively()
                    purged++
                } else keep.put(o)
            }
            c134SaveArr(store, "trash-index.json", keep)
            "safe_trash_move ✓ حُذف نهائياً $purged عنصراً أقدم من $days يوماً " +
                "(${c134Human(freed)})؛ باقي ${keep.length()} بالمهملات."
        }
        else -> "safe_trash_move: action يجب أن تكون move/list/restore/purge_old."
    }
}

private fun c134SearchReplace(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path"))
        ?: return "workspace_search_replace: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "workspace_search_replace: لا يوجد ${a.c134Str("path")}."
    val find = a.c134Str("find"); val replace = a.optString("replace")
    if (find.isEmpty()) return "workspace_search_replace: find فارغ."
    val regex = if (a.c134Bool("regex", false)) try { Regex(find) }
        catch (e: Throwable) { return "workspace_search_replace: Regex غير صالح: ${e.message}" }
        else null
    data class Hit(val file: File, val count: Int, val newText: String)
    val hits = ArrayList<Hit>(); var scanned = 0
    for (f in c134Walk(dir, 2000)) {
        if (f.extension.lowercase() !in C134_TEXT_EXT || f.length() > 2_000_000) continue
        scanned++
        val text = try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { continue }
        val count = if (regex != null) regex.findAll(text).count()
            else text.split(find).size - 1
        if (count > 0) hits.add(Hit(f, count,
            if (regex != null) regex.replace(text, replace) else text.replace(find, replace)))
    }
    if (hits.isEmpty())
        return "workspace_search_replace: فحصت $scanned ملفاً؛ لا مطابقات لـ«${find.take(60)}»."
    val total = hits.sumOf { it.count }
    val preview = hits.take(40).joinToString("\n") {
        "- ${c134Rel(store, it.file)}: ${it.count} استبدالاً" }
    if (!a.c134Bool("execute", false))
        return "workspace_search_replace (معاينة فقط، لم يُغيَّر شيء): $total استبدالاً " +
            "في ${hits.size} ملفاً من $scanned مفحوصاً:\n$preview\nexecute=true ينفذ مع نسخة احتياطية."
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val backupDir = File(store.computer, "logs/crow134-backups/$stamp")
    var written = 0
    for (hit in hits) {
        val backup = File(backupDir, c134Rel(store, hit.file))
        backup.parentFile?.mkdirs()
        hit.file.copyTo(backup, overwrite = true)
        hit.file.writeText(hit.newText, Charsets.UTF_8)
        written++
    }
    return "workspace_search_replace ✓ نُفّذ $total استبدالاً في $written ملفاً فعلياً؛ " +
        "الأصول محفوظة في ${c134Rel(store, backupDir)}:\n$preview"
}

private fun c134PatchApply(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "unified_patch_apply: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "unified_patch_apply: لا ملف ${a.c134Str("path")}."
    val original = f.readLines(Charsets.UTF_8).toMutableList()
    val patchLines = a.optString("patch").lines()
    data class Hunk(val start: Int, val body: List<String>)
    val hunks = ArrayList<Hunk>(); var i = 0
    val header = Regex("^@@ -(\\d+)(?:,\\d+)? \\+\\d+(?:,\\d+)? @@")
    while (i < patchLines.size) {
        val m = header.find(patchLines[i])
        if (m == null) { i++; continue }
        val start = m.groupValues[1].toInt() - 1
        val body = ArrayList<String>(); i++
        while (i < patchLines.size && !patchLines[i].startsWith("@@ ") &&
            !patchLines[i].startsWith("diff ") && !patchLines[i].startsWith("--- ") &&
            !patchLines[i].startsWith("+++ ")) {
            val line = patchLines[i]
            if (line.startsWith("\\")) { i++; continue }
            if (line.isEmpty() || line[0] in " +-") body.add(line) else break
            i++
        }
        hunks.add(Hunk(start, body))
    }
    if (hunks.isEmpty()) return "unified_patch_apply: لا hunks صالحة بالـdiff المُعطى."
    val result = original.toMutableList(); var offset = 0
    var added = 0; var removed = 0
    for ((index, hunk) in hunks.withIndex()) {
        val expected = hunk.body.filter { it.startsWith(" ") || it.startsWith("-") }
            .map { it.drop(1) }
        val replacement = hunk.body.filter { it.startsWith(" ") || it.startsWith("+") }
            .map { it.drop(1) }
        // Locate the expected block at/near the declared position.
        var pos = -1
        val declared = (hunk.start + offset).coerceIn(0, result.size)
        for (candidate in listOf(declared) +
            (max(0, declared - 30)..min(result.size - expected.size, declared + 30))) {
            if (candidate < 0 || candidate + expected.size > result.size) continue
            if (result.subList(candidate, candidate + expected.size) == expected) {
                pos = candidate; break
            }
        }
        if (pos < 0) return "unified_patch_apply: hunk رقم ${index + 1} لا يطابق " +
            "سياق الملف الحالي؛ لم يُكتب شيء. حدّث الـdiff من نسخة الملف الحالية."
        repeat(expected.size) { result.removeAt(pos) }
        result.addAll(pos, replacement)
        offset += replacement.size - expected.size
        added += hunk.body.count { it.startsWith("+") }
        removed += hunk.body.count { it.startsWith("-") }
    }
    if (a.c134Bool("dry_run", true))
        return "unified_patch_apply (dry_run، لم يُكتب شيء): ${hunks.size} hunk سياقها " +
            "مطابق فعلياً، +$added/-$removed سطراً، الناتج ${result.size} سطراً بدل " +
            "${original.size}. dry_run=false يكتب."
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val backup = File(store.computer, "logs/crow134-backups/$stamp/" + c134Rel(store, f))
    backup.parentFile?.mkdirs(); f.copyTo(backup, overwrite = true)
    f.writeText(result.joinToString("\n") + "\n", Charsets.UTF_8)
    return "unified_patch_apply ✓ طُبّق ${hunks.size} hunk (+$added/-$removed) على " +
        "${c134Rel(store, f)} فعلياً؛ الأصل في ${c134Rel(store, backup)}، " +
        "بصمة الجديد ${c134Sha256(f).take(16)}…"
}

// ---------- text / data tools ----------

private fun c134TextArg(store: CrowStore, a: JSONObject, tool: String): String? {
    val path = a.c134Str("path")
    if (path.isNotBlank()) {
        val f = c134File(store, path) ?: return null
        if (!f.isFile || f.length() > 5_000_000) return null
        return try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { null }
    }
    return a.optString("text").ifBlank { null }
}
private val C134_STOP = setOf("في", "من", "إلى", "على", "أن", "إن", "ما", "لا", "هو",
    "هي", "كان", "مع", "عن", "بعد", "قبل", "عند", "لدى", "بين", "غير", "أي", "كل",
    "هذا", "هذه", "ذلك", "التي", "الذي", "وهو", "وهي", "ثم", "أو", "و", "يا", "قد",
    "لم", "لن", "إذا", "لو", "كما", "حتى", "أيضا", "أيضاً", "the", "a", "an", "and",
    "or", "of", "to", "in", "is", "are", "was", "were", "for", "on", "with", "as",
    "by", "at", "it", "this", "that", "be", "from", "not", "but", "have", "has")
private fun c134Words(text: String): List<String> =
    text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }

private fun c134TextStats(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "text_stats_report")
        ?: return "text_stats_report: أعطني text أو path لملف نصي ≤5MB."
    val words = c134Words(text)
    val sentences = text.split(Regex("[.!؟?\\n]+")).count { it.isNotBlank() }
    val paragraphs = text.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() }
    val arabic = text.count { it in '\u0600'..'\u06FF' }
    val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
    val digits = text.count { it.isDigit() }
    val top = words.filter { it !in C134_STOP }.groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }.take(10)
    val wpm = if (arabic > latin) 180.0 else 220.0
    return buildString {
        append("text_stats_report ✓ ${text.length} حرفاً، ${words.size} كلمة، ")
        append("$sentences جملة، $paragraphs فقرة، ${text.lines().size} سطراً.\n")
        append("متوسط طول كلمة ${c134Fmt(words.sumOf { it.length }.toDouble() /
            max(1, words.size))} حرفاً، جملة ${c134Fmt(words.size.toDouble() /
            max(1, sentences))} كلمة، زمن قراءة ≈${c134Fmt(words.size / wpm)} دقيقة.\n")
        append("عربي $arabic حرفاً، لاتيني $latin، أرقام $digits، مفردات فريدة ")
        append("${words.toSet().size} (${c134Fmt(words.toSet().size * 100.0 /
            max(1, words.size))}%).\n")
        append("أكثر كلمات: " + top.joinToString("، ") { "${it.key}×${it.value}" })
    }
}

private fun c134ParseCsv(text: String, delim: Char): List<List<String>> {
    val rows = ArrayList<List<String>>(); var row = ArrayList<String>()
    val cell = StringBuilder(); var inQuotes = false; var i = 0
    while (i < text.length) {
        val ch = text[i]
        when {
            inQuotes && ch == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                cell.append('"'); i++ }
            ch == '"' -> inQuotes = !inQuotes
            !inQuotes && ch == delim -> { row.add(cell.toString()); cell.clear() }
            !inQuotes && (ch == '\n' || ch == '\r') -> {
                if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                row.add(cell.toString()); cell.clear()
                if (row.any { it.isNotBlank() }) rows.add(row)
                row = ArrayList()
            }
            else -> cell.append(ch)
        }
        i++
    }
    row.add(cell.toString())
    if (row.any { it.isNotBlank() }) rows.add(row)
    return rows
}

private fun c134CsvProfile(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "csv_profile")
        ?: return "csv_profile: أعطني text أو path لملف CSV ≤5MB."
    val explicit = a.c134Str("delimiter")
    val delim = when {
        explicit == "\\t" || explicit.equals("tab", true) -> '\t'
        explicit.isNotEmpty() -> explicit[0]
        else -> listOf(',', ';', '\t', '|').maxByOrNull { d ->
            text.lines().take(5).sumOf { line -> line.count { it == d } } } ?: ','
    }
    val rows = c134ParseCsv(text, delim)
    if (rows.size < 2) return "csv_profile: لا صفوف بيانات كافية (وجدت ${rows.size})."
    val header = rows[0]; val data = rows.drop(1)
    return buildString {
        append("csv_profile ✓ فاصل '${if (delim == '\t') "\\t" else delim}'، ")
        append("${data.size} صف بيانات، ${header.size} عموداً.\n")
        header.forEachIndexed { col, name ->
            val values = data.map { it.getOrElse(col) { "" }.trim() }
            val present = values.filter { it.isNotEmpty() }
            val nums = present.mapNotNull { it.replace(",", "").toDoubleOrNull() }
            append("- ${name.ifBlank { "عمود ${col + 1}" }}: مفقود " +
                "${values.size - present.size}، مميز ${present.toSet().size}")
            if (nums.size == present.size && nums.isNotEmpty()) {
                val sorted = nums.sorted()
                append("، رقمي: min=${c134Fmt(sorted.first())} max=${c134Fmt(sorted.last())} " +
                    "متوسط=${c134Fmt(nums.average())} وسيط=${c134Fmt(sorted[sorted.size / 2])}")
            } else {
                val top = present.groupingBy { it }.eachCount().entries
                    .sortedByDescending { it.value }.take(3)
                append("، نصي: أكثر قيم " +
                    top.joinToString("، ") { "${it.key.take(30)}×${it.value}" })
            }
            append("\n")
        }
    }.trimEnd()
}

private fun c134JsonSchema(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "json_schema_infer")
        ?: return "json_schema_infer: أعطني text أو path لملف JSON ≤5MB."
    val root = try {
        val t = text.trim()
        if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
    } catch (e: Throwable) { return "json_schema_infer: JSON غير صالح: ${e.message?.take(140)}" }
    fun typeOf(v: Any?): String = when (v) {
        null, JSONObject.NULL -> "null"; is JSONObject -> "object"
        is JSONArray -> "array"; is Boolean -> "boolean"; is Number -> "number"
        else -> "string"
    }
    fun describe(v: Any?, depth: Int, sb: StringBuilder, indent: String) {
        if (depth > 6) { sb.append("…"); return }
        when (v) {
            is JSONObject -> {
                if (v.length() == 0) { sb.append("{}"); return }
                sb.append("{\n")
                val keys = v.keys().asSequence().toList()
                keys.forEachIndexed { idx, k ->
                    sb.append("$indent  \"$k\": ")
                    describe(v.opt(k), depth + 1, sb, "$indent  ")
                    if (idx < keys.size - 1) sb.append(",")
                    sb.append("\n")
                }
                sb.append("$indent}")
            }
            is JSONArray -> {
                sb.append("[${v.length()} × ")
                if (v.length() == 0) sb.append("فارغة]")
                else {
                    // Merge object keys across items with presence %.
                    val objects = (0 until v.length()).mapNotNull { v.opt(it) as? JSONObject }
                    if (objects.size == v.length() && objects.isNotEmpty()) {
                        val allKeys = objects.flatMap { it.keys().asSequence().toList() }
                            .toSet()
                        sb.append("{\n")
                        allKeys.forEachIndexed { idx, k ->
                            val present = objects.count { it.has(k) }
                            val sample = objects.firstOrNull { it.has(k) }?.opt(k)
                            sb.append("$indent  \"$k\" (${present * 100 / objects.size}%): ")
                            describe(sample, depth + 1, sb, "$indent  ")
                            if (idx < allKeys.size - 1) sb.append(",")
                            sb.append("\n")
                        }
                        sb.append("$indent}]")
                    } else {
                        val types = (0 until v.length()).map { typeOf(v.opt(it)) }
                            .groupingBy { it }.eachCount()
                        sb.append(types.entries.joinToString("|") { "${it.key}×${it.value}" }
                            + "]")
                    }
                }
            }
            else -> sb.append(typeOf(v))
        }
    }
    val sb = StringBuilder()
    describe(root, 0, sb, "")
    return "json_schema_infer ✓ بنية مستنتجة فعلياً (نسب حضور حقول المصفوفات بين قوسين):\n" +
        sb.toString().take(6000)
}

private fun c134LogAnalyze(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "log_analyzer")
        ?: return "log_analyzer: أعطني text أو path لملف سجل ≤5MB."
    val lines = text.lines().filter { it.isNotBlank() }
    fun countLevel(vararg names: String): Int = lines.count { line ->
        names.any { Regex("\\b$it\\b", RegexOption.IGNORE_CASE).containsMatchIn(line) } }
    val stamps = lines.mapNotNull {
        Regex("\\d{4}-\\d{2}-\\d{2}[ T]\\d{2}:\\d{2}(:\\d{2})?").find(it)?.value }
    val normalized = lines.map {
        it.replace(Regex("\\d+"), "#").replace(Regex("[0-9a-f]{8,}"), "#").take(140) }
    val top = normalized.groupingBy { it }.eachCount().entries
        .filter { it.value > 1 }.sortedByDescending { it.value }.take(8)
    val errors = lines.filter {
        Regex("\\b(ERROR|FATAL|EXCEPTION|CRASH)\\b", RegexOption.IGNORE_CASE)
            .containsMatchIn(it) }.take(8)
    return buildString {
        append("log_analyzer ✓ ${lines.size} سطراً: ERROR/FATAL ${countLevel("ERROR", "FATAL")}، ")
        append("WARN ${countLevel("WARN", "WARNING")}، INFO ${countLevel("INFO")}، ")
        append("DEBUG ${countLevel("DEBUG")}.\n")
        if (stamps.isNotEmpty()) append("المدى الزمني: ${stamps.first()} ← ${stamps.last()}\n")
        if (top.isNotEmpty()) append("أكثر رسائل متكررة:\n" +
            top.joinToString("\n") { "- ×${it.value} ${it.key.trim()}" } + "\n")
        if (errors.isNotEmpty()) append("عينات أخطاء:\n" +
            errors.joinToString("\n") { "- ${it.trim().take(220)}" })
        else append("لا أسطر ERROR/FATAL بالسجل.")
    }
}

private fun c134ArabicNormalize(a: JSONObject): String {
    val input = a.optString("text")
    if (input.isBlank()) return "arabic_text_normalize: النص فارغ."
    var diacritics = 0; var tatweel = 0; var alefs = 0; var digits = 0; var other = 0
    val aggressive = a.c134Bool("aggressive", false)
    val out = StringBuilder()
    for (ch in input) {
        when {
            ch in '\u064B'..'\u0652' || ch == '\u0670' -> diacritics++
            ch == '\u0640' -> tatweel++
            ch in "أإآٱ" -> { out.append('ا'); alefs++ }
            ch in '٠'..'٩' -> { out.append('0' + (ch - '٠')); digits++ }
            ch in '۰'..'۹' -> { out.append('0' + (ch - '۰')); digits++ }
            aggressive && ch == 'ة' -> { out.append('ه'); other++ }
            aggressive && ch == 'ى' -> { out.append('ي'); other++ }
            else -> out.append(ch)
        }
    }
    val normalized = out.toString().replace(Regex("[ \\t]{2,}"), " ").trim()
    return "arabic_text_normalize ✓ أُزيل تشكيل $diacritics، تطويل $tatweel، " +
        "وُحّدت همزات/ألف $alefs، أرقام $digits" +
        (if (aggressive) "، ة/ى $other" else "") + ".\nالنص المطبّع:\n" +
        normalized.take(6000)
}

private fun c134Keywords(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "keyword_extract")
        ?: return "keyword_extract: أعطني text أو path لملف ≤5MB."
    val words = c134Words(text).filter { it !in C134_STOP && it.length >= 3 }
    if (words.isEmpty()) return "keyword_extract: لا كلمات كافية بالنص."
    val count = a.c134Int("count", 15).coerceIn(1, 50)
    val scored = words.groupingBy { it }.eachCount().entries
        .map { it.key to it.value * (1.0 + min(it.key.length, 10) / 20.0) }
        .sortedByDescending { it.second }.take(count)
    val freq = words.groupingBy { it }.eachCount()
    return "keyword_extract ✓ من ${words.size} كلمة محتوى:\n" +
        scored.joinToString("\n") { "- ${it.first} (×${freq[it.first]}، درجة ${c134Fmt(it.second)})" }
}

private fun c134Summarize(store: CrowStore, a: JSONObject): String {
    val text = c134TextArg(store, a, "summarize_extractive")
        ?: return "summarize_extractive: أعطني text أو path لملف ≤5MB."
    val sentences = text.replace("\n", " ")
        .split(Regex("(?<=[.!؟?])\\s+")).map { it.trim() }
        .filter { it.length >= 25 }
    if (sentences.size < 3)
        return "summarize_extractive: النص قصير (${sentences.size} جملة)؛ لا حاجة لتلخيص."
    val freq = c134Words(text).filter { it !in C134_STOP }
        .groupingBy { it }.eachCount()
    val wanted = a.c134Int("sentences", 5).coerceIn(1, 20)
    val scored = sentences.mapIndexed { idx, s ->
        val ws = c134Words(s).filter { it !in C134_STOP }
        val score = ws.sumOf { freq[it] ?: 0 }.toDouble() / max(1, ws.size) +
            if (idx < 3) 0.5 else 0.0
        Triple(idx, s, score)
    }
    val chosen = scored.sortedByDescending { it.third }.take(wanted)
        .sortedBy { it.first }
    val summary = chosen.joinToString(" ") { it.second }
    return "summarize_extractive ✓ ملخص استخراجي (${chosen.size} جملة أصلية من " +
        "${sentences.size}، ضغط إلى ${summary.length * 100 / max(1, text.length)}%):\n$summary"
}

private fun c134Luhn(digits: String): Boolean {
    var sum = 0; var alt = false
    for (i in digits.length - 1 downTo 0) {
        var d = digits[i] - '0'
        if (alt) { d *= 2; if (d > 9) d -= 9 }
        sum += d; alt = !alt
    }
    return digits.length in 13..19 && sum % 10 == 0
}

private fun c134RedactPii(a: JSONObject): String {
    var text = a.optString("text")
    if (text.isBlank()) return "text_redact_pii: النص فارغ."
    var emails = 0; var phones = 0; var cards = 0; var ibans = 0; var tokens = 0
    text = text.replace(Regex("[\\w.+-]+@[\\w-]+\\.[\\w.-]+")) { emails++; "[بريد]" }
    text = text.replace(Regex("\\b[A-Z]{2}\\d{2}(?:[ ]?[A-Z0-9]{4}){3,7}\\b")) {
        ibans++; "[IBAN]" }
    text = text.replace(Regex("\\b(?:\\d[ -]?){13,19}\\b")) { m ->
        val digits = m.value.filter { it.isDigit() }
        if (c134Luhn(digits)) { cards++; "[بطاقة]" } else m.value }
    text = text.replace(Regex("(?<![\\d+])(?:\\+?964|00964|0)?7[3-9]\\d{8}(?![\\d])")) {
        phones++; "[هاتف]" }
    text = text.replace(Regex("(?<![\\d+])\\+\\d{1,3}[ -]?\\d{6,12}(?![\\d])")) {
        phones++; "[هاتف]" }
    text = text.replace(Regex("(?i)([?&](?:token|key|api_key|access_token|password)=)[^&\\s]+")) {
        tokens++; it.groupValues[1] + "[محذوف]" }
    return "text_redact_pii ✓ نُقّح: بريد $emails، هاتف $phones، بطاقة $cards، " +
        "IBAN $ibans، توكنات روابط $tokens (الأصول لا تُعرض):\n" + text.take(6000)
}

private fun c134Glossary(store: CrowStore, a: JSONObject): String {
    val arr = c134LoadArr(store, "glossary.json")
    val term = a.c134Str("term")
    return when (a.c134Str("action").lowercase()) {
        "add" -> {
            val translation = a.c134Str("translation")
            if (term.isBlank() || translation.isBlank())
                return "translation_glossary: add يحتاج term وtranslation."
            var replaced = false
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("term").equals(term, true)) {
                    o.put("translation", translation).put("note", a.c134Str("note"))
                    replaced = true
                }
            }
            if (!replaced) arr.put(JSONObject().put("term", term)
                .put("translation", translation).put("note", a.c134Str("note"))
                .put("at", System.currentTimeMillis()))
            c134SaveArr(store, "glossary.json", arr)
            "translation_glossary ✓ ${if (replaced) "حُدّث" else "أُضيف"}: " +
                "$term ← $translation (القاموس الآن ${arr.length()} مصطلحاً)."
        }
        "lookup" -> {
            if (term.isBlank()) return "translation_glossary: lookup يحتاج term."
            val hits = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optString("term").contains(term, true) ||
                    it.optString("translation").contains(term, true) }
            if (hits.isEmpty()) "translation_glossary: لا مصطلح يطابق «$term» بقاموسك (${arr.length()})."
            else "translation_glossary ✓:\n" + hits.joinToString("\n") {
                "- ${it.optString("term")} ← ${it.optString("translation")}" +
                    if (it.optString("note").isNotBlank()) " (${it.optString("note")})" else "" }
        }
        "list" -> if (arr.length() == 0) "translation_glossary: القاموس فارغ بعد."
            else "translation_glossary: ${arr.length()} مصطلحاً:\n" +
                (0 until arr.length()).joinToString("\n") { i ->
                    val o = arr.getJSONObject(i)
                    "- ${o.optString("term")} ← ${o.optString("translation")}" }
        "remove" -> {
            var removed = 0; val keep = JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("term").equals(term, true)) removed++ else keep.put(o)
            }
            c134SaveArr(store, "glossary.json", keep)
            "translation_glossary ✓ حُذف $removed مصطلحاً؛ باقي ${keep.length()}."
        }
        else -> "translation_glossary: action يجب أن تكون add/lookup/list/remove."
    }
}

// ---------- public-network tools (guarded, capped, timed) ----------

private suspend fun c134UrlHealth(a: JSONObject): String {
    val urls = a.optString("urls").split(Regex("[\\n,;]+"))
        .map { it.trim() }.filter { it.isNotBlank() }.take(10)
    if (urls.isEmpty()) return "url_health_batch: أعطني رابطاً عاماً واحداً على الأقل."
    val results = coroutineScope {
        urls.map { url -> async {
            try {
                val r = c134Http(url, cap = 65_536, timeoutMs = 12_000)
                val title = if (r.contentType.contains("html", true))
                    c134TitleOf(r.text()) else ""
                "- HTTP ${r.code} في ${r.ms}ms — ${r.finalUrl}" +
                    if (title.isNotBlank()) "\n  «$title»" else ""
            } catch (e: Throwable) { "- فشل: $url — ${e.message?.take(140)}" }
        } }.map { it.await() }
    }
    return "url_health_batch ✓ فُحصت ${urls.size} روابط فعلياً بالتوازي:\n" +
        results.joinToString("\n")
}

private fun c134XmlItems(xml: String, limit: Int): List<Triple<String, String, String>> {
    val items = ArrayList<Triple<String, String, String>>()
    val blocks = Regex("(?is)<(item|entry)\\b.*?</\\1>").findAll(xml)
    for (block in blocks) {
        if (items.size >= limit) break
        val b = block.value
        fun tag(name: String): String =
            Regex("(?is)<$name[^>]*>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</$name>")
                .find(b)?.groupValues?.get(1)?.let { stripHtml(it) }?.trim().orEmpty()
        var link = tag("link")
        if (link.isBlank()) link = Regex("(?is)<link[^>]+href=\"([^\"]+)\"")
            .find(b)?.groupValues?.get(1).orEmpty()
        val date = tag("pubDate").ifBlank { tag("updated") }.ifBlank { tag("published") }
        val title = tag("title")
        if (title.isNotBlank() || link.isNotBlank())
            items.add(Triple(title.ifBlank { "(بلا عنوان)" }, link, date))
    }
    return items
}

private suspend fun c134RssRead(a: JSONObject): String {
    val url = a.c134Str("url")
    val limit = a.c134Int("limit", 10).coerceIn(1, 30)
    val r = c134Http(url, cap = 1_048_576, accept = "application/rss+xml, application/atom+xml, text/xml, */*")
    if (r.code !in 200..299) return "rss_feed_read: HTTP ${r.code} من ${r.finalUrl}."
    val items = c134XmlItems(r.text(), limit)
    if (items.isEmpty())
        return "rss_feed_read: جُلب ${c134Human(r.body.size.toLong())} من ${r.finalUrl} " +
            "لكن لا عناصر item/entry وُجدت؛ قد لا تكون خلاصة RSS/Atom."
    val feedTitle = Regex("(?is)<channel>.*?<title[^>]*>(.*?)</title>")
        .find(r.text())?.groupValues?.get(1)?.let { stripHtml(it) }.orEmpty()
    return "rss_feed_read ✓ ${feedTitle.ifBlank { r.finalUrl }} — أحدث ${items.size}:\n" +
        items.joinToString("\n") { "- ${it.first}" +
            (if (it.third.isNotBlank()) " (${it.third.take(40)})" else "") +
            "\n  ${it.second}" }
}

private suspend fun c134Sitemap(a: JSONObject): String {
    val input = a.c134Str("url")
    val start = if (input.contains("sitemap") && input.contains(".xml")) input
        else input.trimEnd('/') + "/sitemap.xml"
    val urls = LinkedHashSet<String>(); var fetched = 0
    suspend fun fetchSitemap(url: String, depth: Int) {
        if (fetched >= 6 || urls.size >= 500) return
        val r = try { c134Http(url, cap = 1_048_576, accept = "application/xml, text/xml, */*") }
            catch (e: Throwable) { return }
        fetched++
        if (r.code !in 200..299) return
        val locs = Regex("(?is)<loc>\\s*(.*?)\\s*</loc>").findAll(r.text())
            .map { it.groupValues[1].replace("&amp;", "&").trim() }.toList()
        val isIndex = r.text().contains("<sitemapindex", true)
        for (loc in locs) {
            if (urls.size >= 500) break
            if (isIndex && depth == 0) fetchSitemap(loc, depth + 1) else urls.add(loc)
        }
    }
    fetchSitemap(start, 0)
    if (urls.isEmpty())
        return "sitemap_fetch_list: لم أجد روابط في $start (جُلبت $fetched ملفات sitemap)."
    val bySection = urls.groupBy {
        try { URL(it).path.trim('/').substringBefore('/').ifBlank { "(الرئيسية)" } }
        catch (e: Throwable) { "(أخرى)" } }
        .entries.sortedByDescending { it.value.size }.take(12)
    return "sitemap_fetch_list ✓ ${urls.size} رابطاً من $fetched ملف sitemap بدءاً بـ$start:\n" +
        "الأقسام: " + bySection.joinToString("، ") { "${it.key}×${it.value.size}" } +
        "\nعينة:\n" + urls.take(30).joinToString("\n") { "- $it" }
}

private suspend fun c134Robots(a: JSONObject): String {
    val input = a.c134Str("url")
    val base = try { val u = URL(input); "${u.protocol}://${u.host}" +
        if (u.port > 0) ":${u.port}" else "" }
        catch (e: Throwable) { return "robots_txt_check: رابط غير صالح." }
    val r = c134Http("$base/robots.txt", cap = 262_144)
    if (r.code == 404) return "robots_txt_check ✓ لا robots.txt عند $base (404)؛ " +
        "لا قيود معلنة من الموقع."
    if (r.code !in 200..299) return "robots_txt_check: HTTP ${r.code} من $base/robots.txt."
    val path = a.c134Str("path").ifBlank { "/" }
    val agent = a.c134Str("agent").ifBlank { "*" }.lowercase()
    data class Rule(val allow: Boolean, val pattern: String)
    val groups = LinkedHashMap<String, MutableList<Rule>>()
    var currentAgents = ArrayList<String>(); var crawlDelay = ""
    val sitemaps = ArrayList<String>()
    for (rawLine in r.text().lines()) {
        val line = rawLine.substringBefore('#').trim()
        if (line.isBlank()) { currentAgents = ArrayList(); continue }
        val key = line.substringBefore(':').trim().lowercase()
        val value = line.substringAfter(':', "").trim()
        when (key) {
            "user-agent" -> { currentAgents.add(value.lowercase())
                groups.getOrPut(value.lowercase()) { ArrayList() } }
            "allow", "disallow" -> if (value.isNotEmpty())
                currentAgents.forEach { groups.getOrPut(it) { ArrayList() }
                    .add(Rule(key == "allow", value)) }
            "crawl-delay" -> crawlDelay = value
            "sitemap" -> sitemaps.add(value)
        }
    }
    val rules = groups[agent] ?: groups["*"] ?: emptyList()
    fun matches(pattern: String): Boolean {
        val anchored = pattern.endsWith("$")
        val p = pattern.removeSuffix("$")
        val regex = Regex("^" + p.split("*").joinToString(".*") { Regex.escape(it) } +
            if (anchored) "$" else "")
        return regex.containsMatchIn(path)
    }
    val matched = rules.filter { matches(it.pattern) }
        .maxByOrNull { it.pattern.length }
    val verdict = when {
        matched == null -> "مسموح (لا قاعدة مطابقة)"
        matched.allow -> "مسموح بقاعدة Allow: ${matched.pattern}"
        else -> "ممنوع بقاعدة Disallow: ${matched.pattern}"
    }
    return "robots_txt_check ✓ $base/robots.txt: المسار $path لوكيل " +
        "${a.c134Str("agent").ifBlank { "*" }}: $verdict." +
        (if (crawlDelay.isNotBlank()) " crawl-delay=$crawlDelay." else "") +
        (if (sitemaps.isNotEmpty()) "\nSitemaps: " + sitemaps.joinToString("، ") else "") +
        "\nمجموعات وكلاء معلنة: ${groups.keys.joinToString("، ").take(300)}"
}

private suspend fun c134OpenGraph(a: JSONObject): String {
    val r = c134Http(a.c134Str("url"), cap = 524_288, accept = "text/html, */*")
    if (r.code !in 200..299) return "open_graph_extract: HTTP ${r.code} من ${r.finalUrl}."
    val html = r.text()
    val metas = LinkedHashMap<String, String>()
    val metaRegex = Regex("(?is)<meta\\s+[^>]*?(?:property|name)\\s*=\\s*\"([^\"]+)\"[^>]*?content\\s*=\\s*\"([^\"]*)\"")
    val metaRegexRev = Regex("(?is)<meta\\s+[^>]*?content\\s*=\\s*\"([^\"]*)\"[^>]*?(?:property|name)\\s*=\\s*\"([^\"]+)\"")
    metaRegex.findAll(html).forEach { metas[it.groupValues[1].lowercase()] =
        stripHtml(it.groupValues[2]) }
    metaRegexRev.findAll(html).forEach {
        metas.putIfAbsent(it.groupValues[2].lowercase(), stripHtml(it.groupValues[1])) }
    val canonical = Regex("(?is)<link[^>]+rel=\"canonical\"[^>]+href=\"([^\"]+)\"")
        .find(html)?.groupValues?.get(1).orEmpty()
    val wanted = listOf("og:title", "og:description", "og:image", "og:url", "og:type",
        "og:site_name", "twitter:card", "twitter:title", "twitter:description",
        "twitter:image", "description", "author")
    val found = wanted.filter { metas.containsKey(it) }
    return buildString {
        append("open_graph_extract ✓ ${r.finalUrl}\nعنوان الصفحة: ${c134TitleOf(html)}\n")
        if (canonical.isNotBlank()) append("canonical: $canonical\n")
        if (found.isEmpty()) append("لا وسوم OG/Twitter/وصف بالصفحة.")
        else append(found.joinToString("\n") { "- $it: ${metas[it]?.take(300)}" })
    }
}

private suspend fun c134LinkAudit(a: JSONObject): String {
    val r = c134Http(a.c134Str("url"), cap = 524_288, accept = "text/html, */*")
    if (r.code !in 200..299) return "webpage_link_audit: HTTP ${r.code} من ${r.finalUrl}."
    val base = URL(r.finalUrl)
    val hrefs = Regex("(?is)<a\\s+[^>]*?href\\s*=\\s*\"([^\"]+)\"")
        .findAll(r.text()).map { it.groupValues[1].trim() }
        .filter { it.isNotBlank() && !it.startsWith("#") &&
            !it.startsWith("mailto:", true) && !it.startsWith("tel:", true) &&
            !it.startsWith("javascript:", true) }
        .mapNotNull { try { URL(base, it.replace("&amp;", "&")).toString() }
            catch (e: Throwable) { null } }
        .distinct().toList()
    val internal = hrefs.count { try { URL(it).host == base.host }
        catch (e: Throwable) { false } }
    val checkLimit = a.c134Int("check_limit", 15).coerceIn(0, 30)
    val sample = hrefs.take(checkLimit)
    val checked = coroutineScope {
        sample.map { link -> async {
            try {
                val resp = c134Http(link, cap = 16_384, timeoutMs = 10_000)
                link to resp.code
            } catch (e: Throwable) { link to -1 }
        } }.map { it.await() }
    }
    val broken = checked.filter { it.second !in 200..399 }
    return buildString {
        append("webpage_link_audit ✓ ${r.finalUrl}: ${hrefs.size} رابطاً فريداً ")
        append("(داخلي $internal، خارجي ${hrefs.size - internal}).\n")
        append("فُحص فعلياً ${checked.size}: سليم ${checked.size - broken.size}، ")
        append("مكسور/محجوب ${broken.size}.")
        if (broken.isNotEmpty()) append("\nالمكسور:\n" + broken.joinToString("\n") {
            "- HTTP ${if (it.second < 0) "فشل اتصال" else it.second.toString()} ${it.first}" })
    }
}

private suspend fun c134ArchiveSave(store: CrowStore, a: JSONObject): String {
    val url = a.c134Str("url")
    val r = c134Http(url, cap = 1_048_576, accept = "text/html, */*")
    if (r.code !in 200..299) return "webpage_archive_save: HTTP ${r.code} من ${r.finalUrl}."
    val html = r.text()
    val title = c134TitleOf(html).ifBlank { "(بلا عنوان)" }
    val text = stripHtml(html).take(60_000)
    val host = try { URL(r.finalUrl).host } catch (e: Throwable) { "page" }
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val file = File(store.computer, "workspace/archive/$host-$stamp.md")
    file.parentFile?.mkdirs()
    file.writeText("# $title\n\n- المصدر: ${r.finalUrl}\n- جُلب: ${c134Stamp()}\n" +
        "- بصمة HTML: ${c134Sha256(r.body)}\n\n$text\n", Charsets.UTF_8)
    return "webpage_archive_save ✓ أُرشفت «$title» في ${c134Rel(store, file)} " +
        "(${c134Human(file.length())}، نص ${text.length} حرفاً، بصمة HTML " +
        "${c134Sha256(r.body).take(16)}…)."
}

private suspend fun c134PublicApiGet(a: JSONObject): String {
    val r = c134Http(a.c134Str("url"), cap = 1_048_576,
        accept = "application/json, */*")
    val body = r.text()
    if (r.code !in 200..299)
        return "public_api_get: HTTP ${r.code} من ${r.finalUrl}:\n${body.take(600)}"
    val path = a.c134Str("json_path")
    val parsed: Any? = try {
        val t = body.trim()
        if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
    } catch (e: Throwable) { null }
    if (parsed == null)
        return "public_api_get ✓ HTTP ${r.code} (${r.ms}ms) من ${r.finalUrl} " +
            "— الرد ليس JSON:\n${body.take(3000)}"
    var node: Any? = parsed
    if (path.isNotBlank()) {
        for (part in path.split('.')) {
            node = when (val n = node) {
                is JSONObject -> if (n.has(part)) n.opt(part) else
                    return "public_api_get: المسار $path ينقطع عند «$part»؛ " +
                        "مفاتيح متاحة: ${n.keys().asSequence().take(20).joinToString("، ")}"
                is JSONArray -> part.toIntOrNull()?.let { idx ->
                    if (idx in 0 until n.length()) n.opt(idx) else
                        return "public_api_get: فهرس $idx خارج مصفوفة طولها ${n.length()}." }
                    ?: return "public_api_get: «$part» ليس فهرس مصفوفة صالحاً."
                else -> return "public_api_get: المسار $path يتجاوز قيمة بسيطة عند «$part»."
            }
        }
    }
    val rendered = when (node) {
        is JSONObject -> node.toString(1)
        is JSONArray -> node.toString(1)
        else -> node?.toString().orEmpty()
    }
    return "public_api_get ✓ HTTP ${r.code} (${r.ms}ms) من ${r.finalUrl}" +
        (if (path.isNotBlank()) " — المسار $path" else "") +
        (if (r.truncated) " (الرد مقصوص عند حد الحجم)" else "") +
        ":\n" + rendered.take(6000)
}

private suspend fun c134WebhookPost(a: JSONObject): String {
    val url = a.c134Str("url")
    if (!url.startsWith("https://", true))
        return "webhook_post_json: HTTPS فقط للإرسال الخارجي؛ لم يُرسل شيء."
    val json = a.optString("json").trim()
    try {
        if (json.startsWith("[")) JSONArray(json) else JSONObject(json)
    } catch (e: Throwable) {
        return "webhook_post_json: جسم JSON غير صالح؛ لم يُرسل شيء." }
    if (json.length > 65_536) return "webhook_post_json: الجسم فوق حد 64KB؛ لم يُرسل شيء."
    val r = c134Http(url, method = "POST", body = json, cap = 65_536,
        accept = "application/json, */*")
    return "webhook_post_json ✓ أُرسل POST (${json.length} حرفاً) إلى ${r.finalUrl}: " +
        "HTTP ${r.code} في ${r.ms}ms" +
        (if (r.location.isNotBlank()) "، Location: ${r.location}" else "") +
        "\nالرد: " + r.text().take(1500)
}

private suspend fun c134DnsTxt(name: String, type: String): List<String> {
    val r = c134Http("https://dns.google/resolve?name=${c134Enc(name)}&type=$type",
        cap = 131_072, accept = "application/dns-json, application/json")
    if (r.code !in 200..299) return emptyList()
    val answers = try { JSONObject(r.text()).optJSONArray("Answer") }
        catch (e: Throwable) { null } ?: return emptyList()
    return (0 until answers.length()).map {
        answers.getJSONObject(it).optString("data").trim().trim('"') }
}

private suspend fun c134EmailDomainAudit(a: JSONObject): String {
    val domain = a.c134Str("domain").lowercase()
        .removePrefix("https://").removePrefix("http://").substringBefore('/')
        .substringAfter('@')
    if (!Regex("^[a-z0-9.-]+\\.[a-z]{2,}$").matches(domain))
        return "email_domain_audit: نطاق غير صالح: ${a.c134Str("domain")}"
    val (mx, txt, dmarc) = coroutineScope {
        val m = async { c134DnsTxt(domain, "MX") }
        val t = async { c134DnsTxt(domain, "TXT") }
        val d = async { c134DnsTxt("_dmarc.$domain", "TXT") }
        Triple(m.await(), t.await(), d.await())
    }
    val spf = txt.firstOrNull { it.startsWith("v=spf1", true) }
    val dmarcRec = dmarc.firstOrNull { it.startsWith("v=DMARC1", true) }
    var score = 0
    if (mx.isNotEmpty()) score += 30
    if (spf != null) score += if (spf.contains("-all")) 30 else 20
    if (dmarcRec != null) score += when {
        dmarcRec.contains("p=reject", true) -> 40
        dmarcRec.contains("p=quarantine", true) -> 30
        else -> 15
    }
    return buildString {
        append("email_domain_audit ✓ $domain — درجة وضعية $score/100 (دفاعي، بلا إرسال بريد):\n")
        append("- MX: " + if (mx.isEmpty()) "لا سجلات (لا يستقبل بريداً غالباً)"
            else mx.joinToString("، ") + "\n")
        append("- SPF: " + (spf ?: "مفقود ⚠") + "\n")
        append("- DMARC: " + (dmarcRec ?: "مفقود ⚠") + "\n")
        append("توصيات: " + listOfNotNull(
            if (spf == null) "أضف SPF بـ-all" else if (!spf.contains("-all"))
                "شدّد SPF إلى -all" else null,
            if (dmarcRec == null) "أضف DMARC ولو p=none للمراقبة"
            else if (dmarcRec.contains("p=none", true))
                "ارفع DMARC تدريجياً إلى quarantine ثم reject" else null,
            if (mx.isEmpty()) "تحقق أن النطاق لا يحتاج استقبال بريد" else null
        ).joinToString("؛ ").ifBlank { "الوضعية قوية؛ راقب تقارير DMARC." })
    }
}

private fun c134SecretScan(store: CrowStore, a: JSONObject): String {
    val dir = c134File(store, a.c134Str("path").ifBlank { "workspace" })
        ?: return "secret_scan_workspace: مسار خارج كمبيوتر الغراب مرفوض."
    if (!dir.exists()) return "secret_scan_workspace: لا يوجد ${a.c134Str("path")}."
    val patterns = listOf(
        "مفتاح خاص PEM" to Regex("-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----"),
        "AWS access key" to Regex("\\bAKIA[A-Z0-9]{16}\\b"),
        "GitHub token" to Regex("\\b(ghp_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,})\\b"),
        "OpenAI-style key" to Regex("\\bsk-[A-Za-z0-9_-]{20,}\\b"),
        "JWT" to Regex("\\beyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{5,}\\b"),
        "تعيين سر" to Regex("(?i)\\b(api[_-]?key|password|passwd|secret|token)\\s*[:=]\\s*[\"'][^\"'\\s]{8,}[\"']"))
    val findings = ArrayList<String>(); var scanned = 0
    for (f in c134Walk(dir, 1500)) {
        if (findings.size >= 100) break
        if (f.extension.lowercase() !in C134_TEXT_EXT || f.length() > 1_000_000) continue
        scanned++
        try { f.readLines(Charsets.UTF_8).forEachIndexed { i, line ->
            for ((label, regex) in patterns)
                if (regex.containsMatchIn(line) && findings.size < 100)
                    findings.add("${c134Rel(store, f)}:${i + 1} — $label (القيمة محجوبة)")
        } } catch (e: Throwable) { /* skip unreadable */ }
    }
    return if (findings.isEmpty())
        "secret_scan_workspace ✓ فحصت $scanned ملفاً نصياً: لا أسرار مضمنة مكتشفة بالأنماط المعروفة."
    else "secret_scan_workspace ⚠ فحصت $scanned ملفاً؛ ${findings.size} موضعاً مشبوهاً " +
        "(القيم لا تُعرض أبداً، دوّرها وانقلها لأسرار مشفرة):\n" +
        findings.joinToString("\n") { "- $it" }
}

private suspend fun c134Weather(a: JSONObject): String {
    var lat = a.c134Num("lat", Double.NaN); var lon = a.c134Num("lon", Double.NaN)
    var place = "إحداثيات ${c134Fmt(lat)},${c134Fmt(lon)}"
    val city = a.c134Str("city")
    if ((lat.isNaN() || lon.isNaN()) && city.isNotBlank()) {
        val geo = c134Http("https://geocoding-api.open-meteo.com/v1/search?name=" +
            "${c134Enc(city)}&count=1&language=ar&format=json",
            cap = 65_536, accept = "application/json")
        val results = try { JSONObject(geo.text()).optJSONArray("results") }
            catch (e: Throwable) { null }
        if (results == null || results.length() == 0)
            return "weather_forecast_public: لم أجد مدينة «$city» بمصدر Open-Meteo."
        val first = results.getJSONObject(0)
        lat = first.optDouble("latitude"); lon = first.optDouble("longitude")
        place = first.optString("name") +
            (if (first.optString("country").isNotBlank())
                "، " + first.optString("country") else "")
    }
    if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0)
        return "weather_forecast_public: أعطني city أو lat/lon صالحة."
    val days = a.c134Int("days", 3).coerceIn(1, 7)
    val r = c134Http("https://api.open-meteo.com/v1/forecast?latitude=$lat" +
        "&longitude=$lon&current=temperature_2m,relative_humidity_2m,wind_speed_10m," +
        "weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min," +
        "precipitation_probability_max&forecast_days=$days&timezone=auto",
        cap = 131_072, accept = "application/json")
    if (r.code !in 200..299) return "weather_forecast_public: HTTP ${r.code} من Open-Meteo."
    val root = try { JSONObject(r.text()) } catch (e: Throwable) {
        return "weather_forecast_public: رد غير مفهوم من المصدر." }
    fun describe(code: Int): String = when (code) {
        0 -> "صافٍ"; 1, 2 -> "غائم جزئياً"; 3 -> "غائم"; 45, 48 -> "ضباب"
        51, 53, 55, 56, 57 -> "رذاذ"; 61, 63, 65, 66, 67 -> "مطر"
        71, 73, 75, 77 -> "ثلج"; 80, 81, 82 -> "زخات مطر"
        95, 96, 99 -> "عواصف رعدية"; else -> "رمز طقس $code"
    }
    val current = root.optJSONObject("current")
    val daily = root.optJSONObject("daily")
    return buildString {
        append("weather_forecast_public ✓ $place (Open-Meteo، ${root.optString("timezone")}):\n")
        if (current != null) append("الآن: ${c134Fmt(current.optDouble("temperature_2m"))}°C، " +
            "${describe(current.optInt("weather_code"))}، رطوبة " +
            "${current.optInt("relative_humidity_2m")}%، رياح " +
            "${c134Fmt(current.optDouble("wind_speed_10m"))} كم/س.\n")
        if (daily != null) {
            val dates = daily.optJSONArray("time")
            val codes = daily.optJSONArray("weather_code")
            val maxs = daily.optJSONArray("temperature_2m_max")
            val mins = daily.optJSONArray("temperature_2m_min")
            val probs = daily.optJSONArray("precipitation_probability_max")
            if (dates != null) for (i in 0 until dates.length()) {
                append("- ${dates.optString(i)}: ${describe(codes?.optInt(i) ?: -1)}، " +
                    "${c134Fmt(mins?.optDouble(i) ?: Double.NaN)}–" +
                    "${c134Fmt(maxs?.optDouble(i) ?: Double.NaN)}°C، احتمال مطر " +
                    "${probs?.optInt(i) ?: 0}%\n")
            }
        }
    }.trimEnd()
}

private suspend fun c134Currency(a: JSONObject): String {
    val amount = a.c134Num("amount", Double.NaN)
    val from = a.c134Str("from").uppercase(); val to = a.c134Str("to").uppercase()
    if (amount.isNaN() || !Regex("^[A-Z]{3}$").matches(from) ||
        !Regex("^[A-Z]{3}$").matches(to))
        return "currency_convert_live: مبلغ ورمزا عملة ISO من 3 أحرف مطلوبة."
    if (from == to) return "currency_convert_live: نفس العملة؛ ${c134Fmt(amount)} $from."
    val r = c134Http("https://api.frankfurter.app/latest?amount=$amount&from=$from&to=$to",
        cap = 65_536, accept = "application/json")
    if (r.code !in 200..299)
        return "currency_convert_live: HTTP ${r.code} من Frankfurter (قد تكون عملة غير مدعومة: $from/$to)."
    val root = try { JSONObject(r.text()) } catch (e: Throwable) {
        return "currency_convert_live: رد غير مفهوم من المصدر." }
    val converted = root.optJSONObject("rates")?.optDouble(to, Double.NaN)
        ?: Double.NaN
    if (converted.isNaN()) return "currency_convert_live: لا سعر لـ$to بالرد."
    return "currency_convert_live ✓ ${c134Fmt(amount)} $from = ${c134Fmt(converted)} $to " +
        "(سعر ${c134Fmt(converted / amount)}، بتاريخ ${root.optString("date")}، " +
        "مصدر Frankfurter/ECB)."
}

private suspend fun c134BookLookup(a: JSONObject): String {
    val query = a.c134Str("query")
    if (query.isBlank()) return "book_isbn_lookup: أعطني ISBN أو عنواناً."
    val digits = query.filter { it.isDigit() || it == 'X' || it == 'x' }
    val isIsbn = digits.length in listOf(10, 13) &&
        query.all { it.isDigit() || it in "- Xx" }
    val url = if (isIsbn) "https://openlibrary.org/isbn/${c134Enc(digits)}.json"
        else "https://openlibrary.org/search.json?q=${c134Enc(query)}&limit=5" +
            "&fields=title,author_name,first_publish_year,number_of_pages_median,publisher,isbn"
    val r = c134Http(url, cap = 262_144, accept = "application/json")
    if (r.code == 404) return "book_isbn_lookup: لا كتاب بهذا ISBN في OpenLibrary."
    if (r.code !in 200..299) return "book_isbn_lookup: HTTP ${r.code} من OpenLibrary."
    val root = try { JSONObject(r.text()) } catch (e: Throwable) {
        return "book_isbn_lookup: رد غير مفهوم من المصدر." }
    if (isIsbn) {
        return "book_isbn_lookup ✓ (OpenLibrary):\n- ${root.optString("title")}\n" +
            "- نُشر: ${root.optString("publish_date").ifBlank { "غير مذكور" }}، " +
            "صفحات: ${root.optInt("number_of_pages").takeIf { it > 0 } ?: "غير مذكور"}\n" +
            "- ناشر: ${root.optJSONArray("publishers")?.optString(0).orEmpty()}"
    }
    val docs = root.optJSONArray("docs")
    if (docs == null || docs.length() == 0)
        return "book_isbn_lookup: لا نتائج عن «$query» في OpenLibrary."
    return "book_isbn_lookup ✓ ${root.optInt("numFound")} نتيجة في OpenLibrary، أولها:\n" +
        (0 until docs.length()).joinToString("\n") { i ->
            val d = docs.getJSONObject(i)
            val authors = d.optJSONArray("author_name")?.let { arr ->
                (0 until min(3, arr.length())).joinToString("، ") { arr.optString(it) } }
                .orEmpty()
            "- ${d.optString("title")}" +
                (if (authors.isNotBlank()) " — $authors" else "") +
                " (${d.optInt("first_publish_year").takeIf { it > 0 } ?: "؟"}، " +
                "${d.optInt("number_of_pages_median").takeIf { it > 0 } ?: "؟"} صفحة)"
        }
}

// ---------- compute tools ----------

private fun c134UnitConvert(a: JSONObject): String {
    val value = a.c134Num("value", Double.NaN)
    val from = a.c134Str("from"); val to = a.c134Str("to")
    if (value.isNaN() || from.isBlank() || to.isBlank())
        return "unit_convert_pro: value وfrom وto مطلوبة."
    // category -> unit -> factor to base unit
    val table: Map<String, Map<String, Double>> = mapOf(
        "طول (متر)" to mapOf("mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
            "in" to 0.0254, "ft" to 0.3048, "yd" to 0.9144, "mi" to 1609.344,
            "nmi" to 1852.0),
        "كتلة (كغ)" to mapOf("mg" to 1e-6, "g" to 0.001, "kg" to 1.0, "t" to 1000.0,
            "oz" to 0.028349523125, "lb" to 0.45359237),
        "بيانات (بايت)" to mapOf("B" to 1.0, "KB" to 1e3, "MB" to 1e6, "GB" to 1e9,
            "TB" to 1e12, "KiB" to 1024.0, "MiB" to 1048576.0,
            "GiB" to 1073741824.0, "TiB" to 1099511627776.0, "bit" to 0.125),
        "سرعة (م/ث)" to mapOf("m/s" to 1.0, "km/h" to 1 / 3.6, "mph" to 0.44704,
            "kn" to 0.514444),
        "ضغط (باسكال)" to mapOf("Pa" to 1.0, "kPa" to 1000.0, "bar" to 100000.0,
            "atm" to 101325.0, "psi" to 6894.757, "mmHg" to 133.322),
        "مساحة (م²)" to mapOf("cm2" to 0.0001, "m2" to 1.0, "ha" to 10000.0,
            "km2" to 1e6, "acre" to 4046.8564224, "ft2" to 0.09290304),
        "حجم (لتر)" to mapOf("ml" to 0.001, "l" to 1.0, "m3" to 1000.0,
            "gal" to 3.785411784, "cup" to 0.2365882365),
        "زمن (ثانية)" to mapOf("ms" to 0.001, "s" to 1.0, "min" to 60.0, "h" to 3600.0,
            "day" to 86400.0, "week" to 604800.0),
        "طاقة (جول)" to mapOf("J" to 1.0, "kJ" to 1000.0, "cal" to 4.184,
            "kcal" to 4184.0, "kWh" to 3.6e6, "Wh" to 3600.0))
    val tempUnits = setOf("C", "F", "K")
    if (from in tempUnits && to in tempUnits) {
        val celsius = when (from) { "C" -> value; "F" -> (value - 32) * 5 / 9
            else -> value - 273.15 }
        val result = when (to) { "C" -> celsius; "F" -> celsius * 9 / 5 + 32
            else -> celsius + 273.15 }
        return "unit_convert_pro ✓ ${c134Fmt(value)}°$from = ${c134Fmt(result)}°$to."
    }
    for ((category, units) in table) {
        val f = units[from]; val t = units[to]
        if (f != null && t != null) {
            val result = value * f / t
            return "unit_convert_pro ✓ ${c134Fmt(value)} $from = ${c134Fmt(result)} $to " +
                "($category، عامل ${c134Fmt(f / t)})."
        }
    }
    return "unit_convert_pro: وحدة غير معروفة أو فئتان مختلفتان ($from ← $to). " +
        "مدعوم: " + table.entries.joinToString("؛ ") {
            "${it.key}: ${it.value.keys.joinToString("/")}" } + "؛ حرارة C/F/K."
}

private fun c134ParseDate(s: String): Date? {
    for (pattern in listOf("yyyy-MM-dd", "dd/MM/yyyy", "yyyy/MM/dd")) {
        try {
            val fmt = SimpleDateFormat(pattern, Locale.US); fmt.isLenient = false
            return fmt.parse(s.trim())
        } catch (e: Throwable) { /* try next */ }
    }
    return null
}
private fun c134DayName(d: Date): String =
    SimpleDateFormat("EEEE", Locale("ar")).format(d)
private fun c134DateStr(d: Date): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)

private fun c134DateMath(a: JSONObject): String {
    val action = a.c134Str("action").lowercase()
    val date = c134ParseDate(a.c134Str("date"))
        ?: return "date_math_planner: تاريخ غير صالح (yyyy-MM-dd)."
    return when (action) {
        "diff" -> {
            val other = c134ParseDate(a.c134Str("date2"))
                ?: return "date_math_planner: diff يحتاج date2 صالحاً."
            val days = Math.round((other.time - date.time) / 86_400_000.0)
            "date_math_planner ✓ من ${c134DateStr(date)} (${c134DayName(date)}) إلى " +
                "${c134DateStr(other)} (${c134DayName(other)}): $days يوماً " +
                "(${c134Fmt(days / 7.0)} أسبوعاً، ${c134Fmt(days / 365.25)} سنة)."
        }
        "add" -> {
            val days = a.c134Int("days", 0)
            val cal = Calendar.getInstance().apply { time = date; add(Calendar.DAY_OF_YEAR, days) }
            "date_math_planner ✓ ${c134DateStr(date)} ${if (days >= 0) "+" else ""}$days يوماً = " +
                "${c134DateStr(cal.time)} (${c134DayName(cal.time)})."
        }
        "business_days" -> {
            val other = c134ParseDate(a.c134Str("date2"))
                ?: return "date_math_planner: business_days يحتاج date2 صالحاً."
            val (start, end) = if (date <= other) date to other else other to date
            val cal = Calendar.getInstance().apply { time = start }
            var count = 0; var total = 0
            while (cal.time <= end) {
                total++
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                if (dow != Calendar.FRIDAY && dow != Calendar.SATURDAY) count++
                cal.add(Calendar.DAY_OF_YEAR, 1)
                if (total > 3660) break
            }
            "date_math_planner ✓ بين ${c134DateStr(start)} و${c134DateStr(end)}: " +
                "$count يوم عمل (أحد-خميس) من $total يوماً تقويمياً شاملاً الطرفين."
        }
        "countdown" -> {
            val today = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
            val days = Math.round((date.time - today.timeInMillis) / 86_400_000.0)
            "date_math_planner ✓ ${c134DateStr(date)} (${c134DayName(date)}) " + when {
                days > 0 -> "بعد $days يوماً من اليوم."
                days < 0 -> "قبل ${-days} يوماً من اليوم."
                else -> "هو اليوم."
            }
        }
        else -> "date_math_planner: action يجب أن تكون diff/add/business_days/countdown."
    }
}

private fun c134Loan(a: JSONObject): String {
    val principal = a.c134Num("principal", Double.NaN)
    val rate = a.c134Num("annual_rate", Double.NaN)
    val months = a.c134Int("months", 0)
    val down = a.c134Num("down_payment", 0.0)
    if (principal.isNaN() || principal <= 0 || rate.isNaN() || rate < 0 ||
        months !in 1..600 || down < 0 || down >= principal)
        return "loan_installment_calc: مدخلات غير صالحة (أصل>0، فائدة≥0، أشهر 1-600، دفعة أولى<الأصل)."
    val financed = principal - down
    val r = rate / 100.0 / 12.0
    val payment = if (r == 0.0) financed / months
        else financed * r / (1 - (1 + r).pow(-months.toDouble()))
    val totalPaid = payment * months
    val totalInterest = totalPaid - financed
    var balance = financed; var firstYearInterest = 0.0; var lastYearInterest = 0.0
    for (m in 1..months) {
        val interest = balance * r
        if (m <= 12) firstYearInterest += interest
        if (m > months - 12) lastYearInterest += interest
        balance -= (payment - interest)
    }
    val end = Calendar.getInstance().apply { add(Calendar.MONTH, months) }
    return "loan_installment_calc ✓ ممول ${c134Fmt(financed)}" +
        (if (down > 0) " (بعد دفعة أولى ${c134Fmt(down)})" else "") +
        " بفائدة سنوية ${c134Fmt(rate)}% على $months شهراً:\n" +
        "- قسط شهري: ${c134Fmt(payment)}\n" +
        "- مجموع مدفوع: ${c134Fmt(totalPaid)}، منه فائدة ${c134Fmt(totalInterest)}\n" +
        "- فائدة أول سنة ${c134Fmt(firstYearInterest)}، آخر سنة ${c134Fmt(lastYearInterest)}\n" +
        "- ينتهي تقريباً ${c134DateStr(end.time)} إن بدأ اليوم."
}

private fun c134ParseNumbers(s: String): List<Double> =
    s.split(Regex("[,;\\s]+")).mapNotNull { it.trim().toDoubleOrNull() }

private fun c134Statistics(a: JSONObject): String {
    val nums = c134ParseNumbers(a.optString("numbers"))
    if (nums.size < 2) return "statistics_calc: أعطني رقمين على الأقل."
    val sorted = nums.sorted(); val mean = nums.average()
    val median = if (sorted.size % 2 == 1) sorted[sorted.size / 2]
        else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
    val variance = nums.sumOf { (it - mean).pow(2) } / nums.size
    val mode = nums.groupingBy { it }.eachCount().entries
        .maxByOrNull { it.value }?.takeIf { it.value > 1 }
    fun percentile(p: Double): Double {
        val idx = (p / 100.0) * (sorted.size - 1)
        val lo = floor(idx).toInt(); val hi = ceil(idx).toInt()
        return if (lo == hi) sorted[lo]
            else sorted[lo] + (sorted[hi] - sorted[lo]) * (idx - lo)
    }
    val sb = StringBuilder()
    sb.append("statistics_calc ✓ n=${nums.size}، مجموع ${c134Fmt(nums.sum())}، ")
    sb.append("متوسط ${c134Fmt(mean)}، وسيط ${c134Fmt(median)}، ")
    sb.append("منوال ${mode?.let { c134Fmt(it.key) + "×" + it.value } ?: "لا تكرار"}، ")
    sb.append("انحراف معياري ${c134Fmt(sqrt(variance))}، ")
    sb.append("min ${c134Fmt(sorted.first())}، max ${c134Fmt(sorted.last())}، ")
    sb.append("Q1 ${c134Fmt(percentile(25.0))}، Q3 ${c134Fmt(percentile(75.0))}.")
    val nums2 = c134ParseNumbers(a.optString("numbers2"))
    if (nums2.isNotEmpty()) {
        if (nums2.size != nums.size)
            sb.append("\nالقائمة الثانية (${nums2.size}) لا تساوي الأولى؛ لا ارتباط.")
        else {
            val mean2 = nums2.average()
            val cov = nums.indices.sumOf { (nums[it] - mean) * (nums2[it] - mean2) }
            val denom = sqrt(nums.sumOf { (it - mean).pow(2) } *
                nums2.sumOf { (it - mean2).pow(2) })
            if (denom == 0.0) sb.append("\nارتباط غير معرف (قائمة ثابتة).")
            else {
                val corr = cov / denom
                val slope = cov / nums.sumOf { (it - mean).pow(2) }
                sb.append("\nارتباط بيرسون r=${c134Fmt(corr)}، انحدار: y = " +
                    "${c134Fmt(slope)}x + ${c134Fmt(mean2 - slope * mean)}.")
            }
        }
    }
    return sb.toString()
}

private class C134ExprParser(private val input: String) {
    private var pos = 0
    fun parse(): Double {
        val v = expr()
        skipSpaces()
        if (pos < input.length)
            throw IllegalArgumentException("بقايا غير مفهومة عند «${input.substring(pos).take(20)}»")
        return v
    }
    private fun skipSpaces() { while (pos < input.length && input[pos] == ' ') pos++ }
    private fun peek(): Char? { skipSpaces(); return input.getOrNull(pos) }
    private fun expr(): Double {
        var v = term()
        while (true) when (peek()) {
            '+' -> { pos++; v += term() }
            '-' -> { pos++; v -= term() }
            else -> return v
        }
    }
    private fun term(): Double {
        var v = factor()
        while (true) when (peek()) {
            '*' -> { pos++; v *= factor() }
            '/' -> { pos++; val d = factor()
                if (d == 0.0) throw IllegalArgumentException("قسمة على صفر"); v /= d }
            '%' -> { pos++; val d = factor()
                if (d == 0.0) throw IllegalArgumentException("باقي قسمة على صفر"); v %= d }
            else -> return v
        }
    }
    private fun factor(): Double {
        var v = unary()
        if (peek() == '^') { pos++; v = v.pow(factor()) }
        return v
    }
    private fun unary(): Double = when (peek()) {
        '-' -> { pos++; -unary() }
        '+' -> { pos++; unary() }
        else -> primary()
    }
    private fun primary(): Double {
        skipSpaces()
        val ch = input.getOrNull(pos)
            ?: throw IllegalArgumentException("نهاية تعبير غير متوقعة")
        if (ch == '(') {
            pos++; val v = expr()
            if (peek() != ')') throw IllegalArgumentException("قوس إغلاق مفقود")
            pos++; return v
        }
        if (ch.isDigit() || ch == '.') {
            val start = pos
            while (pos < input.length &&
                (input[pos].isDigit() || input[pos] == '.' ||
                    input[pos] == 'e' || input[pos] == 'E' ||
                    ((input[pos] == '-' || input[pos] == '+') &&
                        (input[pos - 1] == 'e' || input[pos - 1] == 'E')))) pos++
            return input.substring(start, pos).toDoubleOrNull()
                ?: throw IllegalArgumentException("رقم غير صالح")
        }
        if (ch.isLetter()) {
            val start = pos
            while (pos < input.length && input[pos].isLetter()) pos++
            val name = input.substring(start, pos).lowercase()
            return when (name) {
                "pi" -> Math.PI; "e" -> Math.E
                "sqrt", "abs", "log", "ln", "sin", "cos", "tan",
                "round", "floor", "ceil" -> {
                    if (peek() != '(') throw IllegalArgumentException("$name تحتاج قوسين")
                    pos++; val arg = expr()
                    if (peek() != ')') throw IllegalArgumentException("قوس إغلاق مفقود")
                    pos++
                    when (name) {
                        "sqrt" -> { if (arg < 0) throw IllegalArgumentException("جذر سالب")
                            sqrt(arg) }
                        "abs" -> abs(arg)
                        "log" -> { if (arg <= 0) throw IllegalArgumentException("log لغير موجب")
                            log10(arg) }
                        "ln" -> { if (arg <= 0) throw IllegalArgumentException("ln لغير موجب")
                            ln(arg) }
                        "sin" -> kotlin.math.sin(arg); "cos" -> kotlin.math.cos(arg)
                        "tan" -> kotlin.math.tan(arg)
                        "round" -> round(arg); "floor" -> floor(arg)
                        else -> ceil(arg)
                    }
                }
                else -> throw IllegalArgumentException("اسم غير معروف: $name")
            }
        }
        throw IllegalArgumentException("حرف غير متوقع: $ch")
    }
}

private fun c134Expression(a: JSONObject): String {
    val expr = a.c134Str("expression")
    if (expr.isBlank() || expr.length > 500)
        return "expression_evaluator: تعبير مطلوب حتى 500 حرف."
    return try {
        val value = C134ExprParser(expr).parse()
        if (value.isNaN() || value.isInfinite())
            "expression_evaluator: النتيجة غير منتهية ($value) لــ$expr."
        else "expression_evaluator ✓ $expr = ${c134Fmt(value)}"
    } catch (e: Throwable) {
        "expression_evaluator: تعبير غير صالح — ${e.message?.take(140)}"
    }
}

private suspend fun c134Osv(a: JSONObject): String {
    val ecosystem = a.c134Str("ecosystem")
    val allowed = listOf("PyPI", "npm", "Maven", "Go", "crates.io", "NuGet",
        "RubyGems", "Packagist", "Hex", "Pub")
    val eco = allowed.firstOrNull { it.equals(ecosystem, true) }
        ?: return "dependency_vuln_osv: نظام غير مدعوم؛ اختر من ${allowed.joinToString("/")}"
    val pkg = a.c134Str("package"); val version = a.c134Str("version")
    if (pkg.isBlank() || version.isBlank())
        return "dependency_vuln_osv: package وversion مطلوبان."
    val body = JSONObject().put("version", version).put("package",
        JSONObject().put("name", pkg).put("ecosystem", eco)).toString()
    val r = c134Http("https://api.osv.dev/v1/query", method = "POST", body = body,
        cap = 524_288, accept = "application/json")
    if (r.code !in 200..299) return "dependency_vuln_osv: HTTP ${r.code} من OSV.dev."
    val vulns = try { JSONObject(r.text()).optJSONArray("vulns") }
        catch (e: Throwable) { null }
    if (vulns == null || vulns.length() == 0)
        return "dependency_vuln_osv ✓ $eco/$pkg@$version: لا ثغرات معروفة في OSV.dev " +
            "حالياً (غياب سجل لا يعني أماناً مطلقاً)."
    return "dependency_vuln_osv ⚠ $eco/$pkg@$version: ${vulns.length()} ثغرة معروفة:\n" +
        (0 until min(10, vulns.length())).joinToString("\n") { i ->
            val v = vulns.getJSONObject(i)
            val fixed = ArrayList<String>()
            val affected = v.optJSONArray("affected")
            if (affected != null) for (j in 0 until affected.length()) {
                val ranges = affected.getJSONObject(j).optJSONArray("ranges")
                if (ranges != null) for (k in 0 until ranges.length()) {
                    val events = ranges.getJSONObject(k).optJSONArray("events")
                    if (events != null) for (m in 0 until events.length()) {
                        val fx = events.getJSONObject(m).optString("fixed")
                        if (fx.isNotBlank()) fixed.add(fx)
                    }
                }
            }
            "- ${v.optString("id")}: ${v.optString("summary").take(160)}" +
                if (fixed.isNotEmpty()) " (إصلاح: ${fixed.distinct().joinToString("، ")})"
                else ""
        }
}

private fun c134TimezonePlanner(a: JSONObject): String {
    val raw = a.c134Str("datetime")
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply { isLenient = false }
    val fromTz = TimeZone.getTimeZone(a.c134Str("from_tz"))
    if (fromTz.id == "GMT" && !a.c134Str("from_tz").equals("GMT", true) &&
        !a.c134Str("from_tz").equals("UTC", true))
        return "timezone_meeting_planner: منطقة مصدر غير معروفة: ${a.c134Str("from_tz")}"
    fmt.timeZone = fromTz
    val instant: Date = try {
        fmt.parse(raw) ?: return "timezone_meeting_planner: datetime غير صالح."
    } catch (e: Throwable) {
        return "timezone_meeting_planner: datetime بصيغة yyyy-MM-dd HH:mm مطلوب."
    }
    val targets = a.c134Str("to_tzs").split(',').map { it.trim() }
        .filter { it.isNotBlank() }.take(8)
    if (targets.isEmpty()) return "timezone_meeting_planner: to_tzs فارغة."
    val lines = targets.map { tzName ->
        val tz = TimeZone.getTimeZone(tzName)
        if (tz.id == "GMT" && !tzName.equals("GMT", true) &&
            !tzName.equals("UTC", true)) return@map "- $tzName: منطقة غير معروفة"
        val local = SimpleDateFormat("yyyy-MM-dd HH:mm EEEE", Locale.US)
            .apply { timeZone = tz }.format(instant)
        val hour = Calendar.getInstance(tz).apply { time = instant }
            .get(Calendar.HOUR_OF_DAY)
        "- $tzName: $local " + if (hour in 9..16) "(ضمن ساعات عمل 9-17)"
            else "(خارج ساعات عمل 9-17)"
    }
    return "timezone_meeting_planner ✓ $raw بتوقيت ${fromTz.id} يساوي:\n" +
        lines.joinToString("\n")
}

// ---------- image tools ----------

private fun c134DecodeSampled(f: File, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= maxDim ||
        bounds.outHeight / (sample * 2) >= maxDim) sample *= 2
    return BitmapFactory.decodeFile(f.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sample })
}

private fun c134Palette(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "color_palette_extract: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "color_palette_extract: لا ملف ${a.c134Str("path")}."
    val bmp = c134DecodeSampled(f, 160)
        ?: return "color_palette_extract: تعذّر فك الصورة (ليست صورة مدعومة؟)."
    val buckets = HashMap<Int, LongArray>() // key -> [count, rSum, gSum, bSum]
    var total = 0L
    val step = max(1, min(bmp.width, bmp.height) / 120)
    var y = 0
    while (y < bmp.height) {
        var x = 0
        while (x < bmp.width) {
            val px = bmp.getPixel(x, y)
            val r = (px shr 16) and 0xFF; val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val key = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
            val bucket = buckets.getOrPut(key) { LongArray(4) }
            bucket[0]++; bucket[1] += r; bucket[2] += g; bucket[3] += b
            total++; x += step
        }
        y += step
    }
    val count = a.c134Int("count", 6).coerceIn(1, 16)
    val top = buckets.values.sortedByDescending { it[0] }.take(count)
    bmp.recycle()
    return "color_palette_extract ✓ ${c134Rel(store, f)} — ألوان مهيمنة من $total بكسلاً معايناً:\n" +
        top.joinToString("\n") { bucket ->
            val r = (bucket[1] / bucket[0]).toInt()
            val g = (bucket[2] / bucket[0]).toInt()
            val b = (bucket[3] / bucket[0]).toInt()
            "- #%02X%02X%02X (%d%%)".format(r, g, b,
                Math.round(bucket[0] * 100.0 / max(1L, total)))
        }
}

private fun c134ImageMetadata(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "image_metadata_read: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "image_metadata_read: لا ملف ${a.c134Str("path")}."
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, bounds)
    if (bounds.outWidth <= 0)
        return "image_metadata_read: تعذّر قراءة أبعاد الصورة (ليست صورة مدعومة؟)."
    val sb = StringBuilder()
    sb.append("image_metadata_read ✓ ${c134Rel(store, f)}: ${bounds.outWidth}×")
    sb.append("${bounds.outHeight}، ${bounds.outMimeType ?: "نوع غير معروف"}، ")
    sb.append("${c134Human(f.length())}، عُدّلت ${c134Stamp(f.lastModified())}.")
    try {
        val exif = ExifInterface(f.absolutePath)
        val fields = listOf(
            "تاريخ الالتقاط" to exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
            "كاميرا" to listOfNotNull(exif.getAttribute(ExifInterface.TAG_MAKE),
                exif.getAttribute(ExifInterface.TAG_MODEL)).joinToString(" "),
            "برنامج" to exif.getAttribute(ExifInterface.TAG_SOFTWARE),
            "اتجاه" to exif.getAttribute(ExifInterface.TAG_ORIENTATION))
            .filter { !it.second.isNullOrBlank() }
        if (fields.isNotEmpty()) sb.append("\nEXIF: " +
            fields.joinToString("، ") { "${it.first}: ${it.second}" })
        val hasGps = exif.getAttribute(ExifInterface.TAG_GPS_LATITUDE) != null ||
            exif.getAttribute(ExifInterface.TAG_GPS_LONGITUDE) != null
        sb.append(if (hasGps) "\n⚠ الصورة تحمل GPS — الإحداثيات محجوبة عمداً؛ " +
            "لا تشارك الأصل إن كان الموقع حساساً."
            else "\nلا بيانات GPS بالصورة.")
    } catch (e: Throwable) {
        sb.append("\nلا EXIF قابل للقراءة بهذا الملف.")
    }
    return sb.toString()
}

private fun c134ImageResize(store: CrowStore, a: JSONObject): String {
    val f = c134File(store, a.c134Str("path"))
        ?: return "image_resize_compress: مسار خارج كمبيوتر الغراب مرفوض."
    if (!f.isFile) return "image_resize_compress: لا ملف ${a.c134Str("path")}."
    val maxDim = a.c134Int("max_dim", 1280).coerceIn(64, 4096)
    val quality = a.c134Int("quality", 82).coerceIn(10, 100)
    val png = a.c134Str("format").lowercase() == "png"
    val bmp = c134DecodeSampled(f, maxDim * 2)
        ?: return "image_resize_compress: تعذّر فك الصورة."
    val scale = min(1.0, maxDim.toDouble() / max(bmp.width, bmp.height))
    val scaled = if (scale < 1.0) Bitmap.createScaledBitmap(bmp,
        max(1, (bmp.width * scale).toInt()), max(1, (bmp.height * scale).toInt()), true)
        else bmp
    val outDir = File(store.computer, "workspace/images").apply { mkdirs() }
    val out = File(outDir, f.nameWithoutExtension + "-$maxDim." +
        if (png) "png" else "jpg")
    val ok = out.outputStream().use { stream ->
        scaled.compress(if (png) Bitmap.CompressFormat.PNG
            else Bitmap.CompressFormat.JPEG, quality, stream) }
    val outBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(out.absolutePath, outBounds)
    if (scaled != bmp) scaled.recycle()
    bmp.recycle()
    if (!ok || outBounds.outWidth <= 0)
        return "image_resize_compress: فشل الحفظ/التحقق؛ لا تدّعِ نسخة جاهزة."
    return "image_resize_compress ✓ حُفظت نسخة ${outBounds.outWidth}×${outBounds.outHeight} " +
        "(${c134Human(out.length())} بدل ${c134Human(f.length())}) في " +
        "${c134Rel(store, out)}؛ الأصل لم يُلمس."
}

// ---------- self records / briefing ----------

private fun c134DecisionLog(store: CrowStore, a: JSONObject): String {
    val arr = c134LoadArr(store, "decisions.json")
    return when (a.c134Str("action").lowercase()) {
        "add" -> {
            val decision = a.c134Str("decision")
            if (decision.isBlank()) return "decision_log: add يحتاج decision."
            val reviewDays = a.c134Int("review_days", 0)
            arr.put(JSONObject().put("decision", decision)
                .put("reason", a.c134Str("reason"))
                .put("alternatives", a.c134Str("alternatives"))
                .put("at", System.currentTimeMillis())
                .put("review_at", if (reviewDays > 0)
                    System.currentTimeMillis() + reviewDays * 86_400_000L else 0L))
            c134SaveArr(store, "decisions.json", arr)
            "decision_log ✓ سُجّل القرار «${decision.take(100)}»" +
                (if (reviewDays > 0) " ومراجعته بعد $reviewDays يوماً" else "") +
                " (السجل ${arr.length()} قراراً)."
        }
        "list" -> if (arr.length() == 0) "decision_log: لا قرارات مسجلة بعد."
            else "decision_log: ${arr.length()} قراراً، أحدثها:\n" +
                (max(0, arr.length() - 15) until arr.length()).joinToString("\n") { i ->
                    val o = arr.getJSONObject(i)
                    "- [${c134Stamp(o.optLong("at"))}] ${o.optString("decision")}" +
                        (if (o.optString("reason").isNotBlank())
                            " — ${o.optString("reason")}" else "") }
        "review_due" -> {
            val now = System.currentTimeMillis()
            val due = (0 until arr.length()).map { arr.getJSONObject(it) }
                .filter { it.optLong("review_at") in 1..now }
            if (due.isEmpty()) "decision_log ✓ لا قرارات حان مراجعتها."
            else "decision_log ⚠ ${due.size} قراراً حان مراجعته:\n" +
                due.joinToString("\n") { "- ${it.optString("decision")} " +
                    "(سُجّل ${c134Stamp(it.optLong("at"))}، سببه: ${it.optString("reason")})" }
        }
        else -> "decision_log: action يجب أن تكون add/list/review_due."
    }
}

private fun c134HabitLog(store: CrowStore, a: JSONObject): String {
    val arr = c134LoadArr(store, "habits.json")
    val habit = a.c134Str("habit")
    fun find(name: String): JSONObject? = (0 until arr.length())
        .map { arr.getJSONObject(it) }
        .firstOrNull { it.optString("name").equals(name, true) }
    return when (a.c134Str("action").lowercase()) {
        "checkin" -> {
            if (habit.isBlank()) return "habit_tracker_log: checkin يحتاج habit."
            val day = a.c134Str("date").ifBlank { c134DateStr(Date()) }
            if (c134ParseDate(day) == null)
                return "habit_tracker_log: date بصيغة yyyy-MM-dd."
            val entry = find(habit) ?: JSONObject().put("name", habit)
                .put("days", JSONArray()).also { arr.put(it) }
            val days = entry.optJSONArray("days") ?: JSONArray()
                .also { entry.put("days", it) }
            val existing = (0 until days.length()).map { days.optString(it) }
            if (day !in existing) {
                val merged = (existing + day).sorted()
                entry.put("days", JSONArray(merged))
            }
            c134SaveArr(store, "habits.json", arr)
            val total = entry.optJSONArray("days")?.length() ?: 0
            "habit_tracker_log ✓ سُجّل «$habit» ليوم $day (مجموع أيام مسجلة: $total)."
        }
        "stats" -> {
            if (habit.isBlank()) return "habit_tracker_log: stats يحتاج habit."
            val entry = find(habit)
                ?: return "habit_tracker_log: لا عادة باسم «$habit» بعد."
            val days = (0 until (entry.optJSONArray("days")?.length() ?: 0))
                .map { entry.optJSONArray("days")!!.optString(it) }.toSet()
            fun streakFrom(endOffset: Int): Int {
                var streak = 0
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -endOffset)
                while (c134DateStr(cal.time) in days) {
                    streak++; cal.add(Calendar.DAY_OF_YEAR, -1)
                }
                return streak
            }
            val current = max(streakFrom(0), streakFrom(1))
            var longest = 0
            for (day in days) {
                val parsed = c134ParseDate(day) ?: continue
                val prev = Calendar.getInstance().apply {
                    time = parsed; add(Calendar.DAY_OF_YEAR, -1) }
                if (c134DateStr(prev.time) !in days) {
                    var len = 0; val cal = Calendar.getInstance()
                        .apply { time = parsed }
                    while (c134DateStr(cal.time) in days) {
                        len++; cal.add(Calendar.DAY_OF_YEAR, 1) }
                    longest = max(longest, len)
                }
            }
            val last14 = (13 downTo 0).joinToString("") { offset ->
                val cal = Calendar.getInstance()
                cal.add(Calendar.DAY_OF_YEAR, -offset)
                if (c134DateStr(cal.time) in days) "●" else "○" }
            "habit_tracker_log ✓ «$habit»: سلسلة حالية $current يوماً، أطول $longest، " +
                "مجموع ${days.size} يوماً.\nآخر 14 يوماً (الأحدث يميناً): $last14"
        }
        "list" -> if (arr.length() == 0) "habit_tracker_log: لا عادات بعد."
            else "habit_tracker_log: ${arr.length()} عادة:\n" +
                (0 until arr.length()).joinToString("\n") { i ->
                    val o = arr.getJSONObject(i)
                    "- ${o.optString("name")}: ${o.optJSONArray("days")?.length() ?: 0} يوماً" }
        else -> "habit_tracker_log: action يجب أن تكون checkin/stats/list."
    }
}

private fun c134ExpenseLedger(store: CrowStore, a: JSONObject): String {
    val arr = c134LoadArr(store, "expenses.json")
    return when (a.c134Str("action").lowercase()) {
        "add" -> {
            val amount = a.c134Num("amount", Double.NaN)
            if (amount.isNaN() || amount == 0.0)
                return "expense_ledger: add يحتاج amount غير صفري (سالب = دخل)."
            val currency = a.c134Str("currency").uppercase().ifBlank { "IQD" }
            arr.put(JSONObject().put("amount", amount)
                .put("category", a.c134Str("category").ifBlank { "عام" })
                .put("note", a.c134Str("note")).put("currency", currency)
                .put("at", System.currentTimeMillis()))
            c134SaveArr(store, "expenses.json", arr)
            "expense_ledger ✓ سُجّل ${c134Fmt(amount)} $currency " +
                "(${a.c134Str("category").ifBlank { "عام" }})؛ الدفتر ${arr.length()} قيداً."
        }
        "list" -> if (arr.length() == 0) "expense_ledger: الدفتر فارغ بعد."
            else "expense_ledger: أحدث القيود:\n" +
                (max(0, arr.length() - 20) until arr.length()).joinToString("\n") { i ->
                    val o = arr.getJSONObject(i)
                    "- [${c134Stamp(o.optLong("at"))}] ${c134Fmt(o.optDouble("amount"))} " +
                        "${o.optString("currency")} — ${o.optString("category")}" +
                        (if (o.optString("note").isNotBlank())
                            " (${o.optString("note")})" else "") }
        "summary" -> {
            if (arr.length() == 0) return "expense_ledger: الدفتر فارغ بعد."
            val monthStart = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
            val byCurrency = HashMap<String, DoubleArray>() // total, month
            val byCategory = HashMap<String, Double>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val cur = o.optString("currency", "IQD")
                val sums = byCurrency.getOrPut(cur) { DoubleArray(2) }
                sums[0] += o.optDouble("amount")
                if (o.optLong("at") >= monthStart) sums[1] += o.optDouble("amount")
                val key = "${o.optString("category")} ($cur)"
                byCategory[key] = (byCategory[key] ?: 0.0) + o.optDouble("amount")
            }
            "expense_ledger ✓ ${arr.length()} قيداً:\n" +
                byCurrency.entries.joinToString("\n") {
                    "- ${it.key}: مجموع ${c134Fmt(it.value[0])}، هذا الشهر ${c134Fmt(it.value[1])}" } +
                "\nحسب الفئة:\n" + byCategory.entries.sortedByDescending { it.value }
                    .take(12).joinToString("\n") { "- ${it.key}: ${c134Fmt(it.value)}" }
        }
        else -> "expense_ledger: action يجب أن تكون add/list/summary."
    }
}

private fun c134DailyBriefing(store: CrowStore, a: JSONObject): String {
    val now = System.currentTimeMillis()
    val schedules = store.loadSchedules().filter { it.atMillis > now - 3_600_000 }
        .sortedBy { it.atMillis }.take(8)
    val recentFiles = c134Walk(File(store.computer, "workspace"), 3000)
        .filter { it.lastModified() > now - 86_400_000 }
        .sortedByDescending { it.lastModified() }.take(10)
    val expenses = c134LoadArr(store, "expenses.json")
    val monthStart = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
    val monthSpend = HashMap<String, Double>()
    for (i in 0 until expenses.length()) {
        val o = expenses.getJSONObject(i)
        if (o.optLong("at") >= monthStart && o.optDouble("amount") > 0) {
            val cur = o.optString("currency", "IQD")
            monthSpend[cur] = (monthSpend[cur] ?: 0.0) + o.optDouble("amount")
        }
    }
    val habits = c134LoadArr(store, "habits.json")
    val today = c134DateStr(Date())
    val habitsToday = (0 until habits.length()).map { habits.getJSONObject(it) }
        .filter { entry ->
            val days = entry.optJSONArray("days")
            days != null && (0 until days.length()).any { days.optString(it) == today } }
        .map { it.optString("name") }
    val decisions = c134LoadArr(store, "decisions.json")
    val dueReviews = (0 until decisions.length()).map { decisions.getJSONObject(it) }
        .count { it.optLong("review_at") in 1..now }
    val briefing = buildString {
        append("# إحاطة ${c134DateStr(Date())} (${c134DayName(Date())})\n\n")
        append("## جدولة قادمة\n")
        append(if (schedules.isEmpty()) "- لا مهام مجدولة قريبة.\n"
            else schedules.joinToString("\n") {
                "- ${c134Stamp(it.atMillis)}: ${it.task}" } + "\n")
        if (store.pendingTask.isNotBlank())
            append("\n## مهمة معلقة\n- ${store.pendingTask}\n")
        if (store.checkpointTask.isNotBlank())
            append("\n## نقطة استئناف محفوظة\n- ${store.checkpointTask.take(300)}\n")
        append("\n## ملفات حديثة (24 ساعة)\n")
        append(if (recentFiles.isEmpty()) "- لا ملفات جديدة بمساحة العمل.\n"
            else recentFiles.joinToString("\n") {
                "- ${c134Rel(store, it)} (${c134Human(it.length())})" } + "\n")
        append("\n## حالة ذاتية\n")
        append("- مساحة حرة: ${c134Human(store.computer.usableSpace)}\n")
        append("- مصاريف هذا الشهر: " + if (monthSpend.isEmpty()) "لا قيود"
            else monthSpend.entries.joinToString("، ") {
                "${c134Fmt(it.value)} ${it.key}" } + "\n")
        append("- عادات أُنجزت اليوم: " +
            habitsToday.joinToString("، ").ifBlank { "لا شيء مسجل بعد" } + "\n")
        append("- قرارات حان مراجعتها: $dueReviews\n")
    }
    var note = ""
    if (a.c134Bool("save", true)) {
        val file = File(store.computer, "logs/briefing-${c134DateStr(Date())}.md")
        file.parentFile?.mkdirs()
        file.writeText(briefing, Charsets.UTF_8)
        note = "\nحُفظت في ${c134Rel(store, file)}."
    }
    return "daily_briefing_build ✓\n$briefing$note"
}

// ---------- dispatch ----------

/** Returns null when [name] is not a 1.34 tool (parent falls through). */
suspend fun crow134Tool(store: CrowStore, name: String, a: JSONObject): String? {
    val known = setOf("workspace_snapshot", "file_tail_head", "file_grep_lines",
        "duplicate_file_finder", "disk_usage_breakdown", "archive_inspect",
        "project_todo_scan", "checksum_manifest", "text_encoding_fix",
        "batch_rename_plan", "safe_trash_move", "workspace_search_replace",
        "unified_patch_apply", "text_stats_report", "csv_profile",
        "json_schema_infer", "log_analyzer", "arabic_text_normalize",
        "keyword_extract", "summarize_extractive", "text_redact_pii",
        "translation_glossary", "url_health_batch", "rss_feed_read",
        "sitemap_fetch_list", "robots_txt_check", "open_graph_extract",
        "webpage_link_audit", "webpage_archive_save", "public_api_get",
        "webhook_post_json", "email_domain_audit", "secret_scan_workspace",
        "weather_forecast_public", "currency_convert_live", "book_isbn_lookup",
        "unit_convert_pro", "date_math_planner", "loan_installment_calc",
        "statistics_calc", "expression_evaluator", "dependency_vuln_osv",
        "timezone_meeting_planner", "color_palette_extract",
        "image_metadata_read", "image_resize_compress", "decision_log",
        "habit_tracker_log", "expense_ledger", "daily_briefing_build")
    if (name !in known) return null
    val result = try {
        withContext(Dispatchers.IO) {
            when (name) {
                "workspace_snapshot" -> c134Snapshot(store, a)
                "file_tail_head" -> c134TailHead(store, a)
                "file_grep_lines" -> c134Grep(store, a)
                "duplicate_file_finder" -> c134Duplicates(store, a)
                "disk_usage_breakdown" -> c134DiskUsage(store, a)
                "archive_inspect" -> c134ArchiveInspect(store, a)
                "project_todo_scan" -> c134TodoScan(store, a)
                "checksum_manifest" -> c134ChecksumManifest(store, a)
                "text_encoding_fix" -> c134EncodingFix(store, a)
                "batch_rename_plan" -> c134BatchRename(store, a)
                "safe_trash_move" -> c134SafeTrash(store, a)
                "workspace_search_replace" -> c134SearchReplace(store, a)
                "unified_patch_apply" -> c134PatchApply(store, a)
                "text_stats_report" -> c134TextStats(store, a)
                "csv_profile" -> c134CsvProfile(store, a)
                "json_schema_infer" -> c134JsonSchema(store, a)
                "log_analyzer" -> c134LogAnalyze(store, a)
                "arabic_text_normalize" -> c134ArabicNormalize(a)
                "keyword_extract" -> c134Keywords(store, a)
                "summarize_extractive" -> c134Summarize(store, a)
                "text_redact_pii" -> c134RedactPii(a)
                "translation_glossary" -> c134Glossary(store, a)
                "url_health_batch" -> c134UrlHealth(a)
                "rss_feed_read" -> c134RssRead(a)
                "sitemap_fetch_list" -> c134Sitemap(a)
                "robots_txt_check" -> c134Robots(a)
                "open_graph_extract" -> c134OpenGraph(a)
                "webpage_link_audit" -> c134LinkAudit(a)
                "webpage_archive_save" -> c134ArchiveSave(store, a)
                "public_api_get" -> c134PublicApiGet(a)
                "webhook_post_json" -> c134WebhookPost(a)
                "email_domain_audit" -> c134EmailDomainAudit(a)
                "secret_scan_workspace" -> c134SecretScan(store, a)
                "weather_forecast_public" -> c134Weather(a)
                "currency_convert_live" -> c134Currency(a)
                "book_isbn_lookup" -> c134BookLookup(a)
                "unit_convert_pro" -> c134UnitConvert(a)
                "date_math_planner" -> c134DateMath(a)
                "loan_installment_calc" -> c134Loan(a)
                "statistics_calc" -> c134Statistics(a)
                "expression_evaluator" -> c134Expression(a)
                "dependency_vuln_osv" -> c134Osv(a)
                "timezone_meeting_planner" -> c134TimezonePlanner(a)
                "color_palette_extract" -> c134Palette(store, a)
                "image_metadata_read" -> c134ImageMetadata(store, a)
                "image_resize_compress" -> c134ImageResize(store, a)
                "decision_log" -> c134DecisionLog(store, a)
                "habit_tracker_log" -> c134HabitLog(store, a)
                "expense_ledger" -> c134ExpenseLedger(store, a)
                "daily_briefing_build" -> c134DailyBriefing(store, a)
                else -> return@withContext null
            }
        }
    } catch (e: IllegalArgumentException) {
        "$name: ${e.message?.take(300)}"
    } catch (e: Throwable) {
        "$name: فشل فعلي (${e.javaClass.simpleName}: ${e.message?.take(220)}). " +
            "لا تدّعِ نجاحاً؛ غيّر المدخلات أو الطريقة."
    }
    return result?.let { redactSecrets(it).take(14_000) }
}
