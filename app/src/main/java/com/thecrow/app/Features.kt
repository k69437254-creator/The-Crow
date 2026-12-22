package com.thecrow.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.util.Calendar
import java.util.concurrent.TimeUnit

// ---------- computer visibility: programming / cybersecurity only ----------
fun isComputerTask(text: String): Boolean {
    val t = text.lowercase()
    val mediaOrChat = listOf("صورة", "فيديو", "ارسم", "انشئ صورة", "أنشئ صورة", "image", "video")
        .any { t.contains(it) }
    val code = listOf("كود", "برمجة", "برمج", "تطبيق", "apk", "github", "مستودع", "بناء",
        "build", "python", "بايثون", "kotlin", "java", "script", "سكربت", "أداة", "اداة",
        "ملف", "مشروع", "gradle", "compile", "تجميع", "خطأ", "error", "bug", "اصلح", "أصلح",
        "صلح", "terminal", "تيرمنال", "shell", "zip", "أرشيف", "ارشيف").any { t.contains(it) }
    val sec = listOf("أمن", "امن", "سيبراني", "ثغرة", "فحص", "dns", "tls", "cve", "هندسة عكسية",
        "تحليل ملف", "بصمة", "هاش", "منفذ", "شهادة", "vpn", "tor", "دارك", "عميق")
        .any { t.contains(it) }
    if (mediaOrChat && !code && !sec) return false
    return code || sec
}

// ---------- tool-call protocol repair (HTTP 400 root cause) ----------
/** Every assistant tool_call id must be answered by exactly one tool message,
 *  immediately after it, with nothing in between. Returns repaired copy. */
fun repairToolMessages(messages: JSONArray): JSONArray {
    val out = JSONArray()
    var i = 0
    while (i < messages.length()) {
        val m = messages.optJSONObject(i)
        if (m == null) { i++; continue }
        val role = m.optString("role")
        if (role == "tool") { i++; continue } // orphan tool reply: drop
        out.put(m)
        if (role == "assistant") {
            val calls = m.optJSONArray("tool_calls")
            if (calls != null && calls.length() > 0) {
                val answered = mutableMapOf<String, JSONObject>()
                var j = i + 1
                while (j < messages.length()) {
                    val n = messages.optJSONObject(j) ?: break
                    if (n.optString("role") != "tool") break
                    answered[n.optString("tool_call_id")] = n; j++
                }
                for (k in 0 until calls.length()) {
                    val id = calls.optJSONObject(k)?.optString("id").orEmpty()
                    if (id.isBlank()) continue
                    out.put(answered[id] ?: JSONObject().put("role", "tool")
                        .put("tool_call_id", id)
                        .put("content", "لم تصل نتيجة هذه الأداة؛ تابع بما تحقق فعلاً أو أعد المحاولة."))
                }
                i = j; continue
            }
        }
        i++
    }
    return out
}

/** Normalise raw model tool_calls: unique non-blank ids, function always present. */
fun normaliseToolCalls(calls: JSONArray): JSONArray {
    val out = JSONArray(); val seen = mutableSetOf<String>()
    for (i in 0 until calls.length()) {
        val c = calls.optJSONObject(i) ?: continue
        var id = c.optString("id").ifBlank { "call_$i" }
        while (id in seen) id += "_$i"
        seen += id
        val fn = c.optJSONObject("function") ?: JSONObject()
        out.put(JSONObject().put("id", id).put("type", "function")
            .put("function", JSONObject()
                .put("name", fn.optString("name").ifBlank { "unknown_tool" })
                .put("arguments", fn.optString("arguments").ifBlank { "{}" })))
    }
    return out
}

// ---------- scheduling ----------
data class CrowSchedule(val id: String, val task: String, val atMillis: Long)

fun arabicDigits(s: String): String = s.map { ch ->
    when (ch) { in '٠'..'٩' -> '0' + (ch - '٠'); in '۰'..'۹' -> '0' + (ch - '۰'); else -> ch }
}.joinToString("")

/** Parse «الساعة 6», «الثلاثاء الساعة 5», «باجر الساعة 9», «بعد ساعة/نص ساعة». */
fun parseSchedule(text: String, now: Long = System.currentTimeMillis()): CrowSchedule? {
    val t = arabicDigits(text)
    val lower = t.lowercase()
    val trigger = listOf("جدول", "جدولة", "ذكّرني", "ذكرني", "تذكير", "الساعة", "ساعة",
        "باجر", "غداً", "غدا", "بعد ساعة", "بعد نص", "يوم ").any { lower.contains(it) }
    if (!trigger) return null
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    var at: Long? = null
    Regex("بعد\\s*(نص|نصف)?\\s*ساعة").find(lower)?.let {
        at = now + if (it.groupValues[1].isNotBlank()) 30 * 60_000L else 60 * 60_000L
    }
    Regex("بعد\\s*(\\d+)\\s*(دقيقة|دقائق|ساعة|ساعات)").find(lower)?.let {
        val n = it.groupValues[1].toLongOrNull() ?: 0
        at = now + n * if (it.groupValues[2].startsWith("دق")) 60_000L else 3_600_000L
    }
    if (at == null) {
        val hourM = Regex("الساعة\\s*(\\d{1,2})(?::(\\d{2}))?\\s*(صباحا|صباحاً|مساء|مساءً|ظهرا|ظهراً|ليلا|ليلاً|am|pm)?")
            .find(lower) ?: return null
        var hour = hourM.groupValues[1].toIntOrNull() ?: return null
        val minute = hourM.groupValues[2].toIntOrNull() ?: 0
        val ap = hourM.groupValues[3]
        if ((ap.startsWith("مساء") || ap.startsWith("ليلا") || ap.startsWith("ليلاً") || ap == "pm") && hour < 12) hour += 12
        if ((ap.startsWith("صباح") || ap == "am") && hour == 12) hour = 0
        val days = mapOf("الأحد" to 1, "الاحد" to 1, "الاثنين" to 2, "الإثنين" to 2,
            "الثلاثاء" to 3, "الأربعاء" to 4, "الاربعاء" to 4, "الخميس" to 5,
            "الجمعة" to 6, "السبت" to 7)
        val targetDay = days.entries.firstOrNull { lower.contains(it.key) }?.value
        cal.set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        cal.set(Calendar.MINUTE, minute.coerceIn(0, 59)); cal.set(Calendar.SECOND, 0)
        if (lower.contains("باجر") || lower.contains("غدا") || lower.contains("غداً"))
            cal.add(Calendar.DAY_OF_YEAR, 1)
        if (targetDay != null) {
            var add = (targetDay - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
            if (add == 0 && cal.timeInMillis <= now) add = 7
            cal.add(Calendar.DAY_OF_YEAR, add)
        }
        if (targetDay == null && cal.timeInMillis <= now) cal.add(Calendar.DAY_OF_YEAR, 1)
        at = cal.timeInMillis
    }
    val task = t.replace(Regex("(?i)جدول|جدولة|ذكّرني|ذكرني|تذكير|نفّذ|نفذ"), " ")
        .replace(Regex("\\s+"), " ").trim(' ', ':', '،', '.')
        .ifBlank { t }
    return CrowSchedule("sched_${now}", task, at!!)
}

fun scheduleLabel(at: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = at }
    val dayNames = listOf("", "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")
    return "${dayNames[cal.get(Calendar.DAY_OF_WEEK)]} " +
        "%04d-%02d-%02d الساعة %02d:%02d".format(cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
}

class ScheduleWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val task = inputData.getString("task") ?: return Result.success()
        val store = CrowStore(applicationContext)
        store.removeSchedule(inputData.getString("id") ?: "")
        CrowNotify.done(applicationContext, "⏰ حان وقت المهمة المجدولة يا سيدي: $task")
        return try {
            val agent = CrowAgent(store)
            val reply = agent.run(store.loadChat(), task,
                approval = { _, _ -> true }, // آرام authorised it when scheduling
                login = { _, _ -> false },
                onEvent = {})
            val chat = store.loadChat().toMutableList()
            chat.add(Msg("crow", "⏰ نفّذت مهمتك المجدولة «$task»:\n$reply"))
            store.saveChat(chat)
            CrowNotify.done(applicationContext, reply.ifBlank { "خلصت المهمة المجدولة يا سيدي 🐦‍⬛" })
            Result.success()
        } catch (e: Throwable) {
            val chat = store.loadChat().toMutableList()
            chat.add(Msg("crow", "⏰ حان وقت «$task» بس تعثّر التنفيذ: ${e.message}. افتح المحادثة وأكمله فوراً."))
            store.saveChat(chat); Result.success()
        }
    }
}

fun enqueueSchedule(ctx: Context, s: CrowSchedule) {
    val delay = (s.atMillis - System.currentTimeMillis()).coerceAtLeast(0)
    val req = OneTimeWorkRequestBuilder<ScheduleWorker>()
        .setInitialDelay(delay, TimeUnit.MILLISECONDS)
        .setInputData(workDataOf("id" to s.id, "task" to s.task))
        .addTag("crow_schedule").build()
    WorkManager.getInstance(ctx).enqueue(req)
}

// ---------- VPN (real OpenVPN + VPNGate free servers / own config) ----------
data class VpnServer(val country: String, val code: String, val host: String,
                     val ip: String, val speed: Long, val configB64: String)

val VPN_COUNTRIES = listOf(
    "اليابان" to "Japan", "أمريكا" to "United States", "بريطانيا" to "United Kingdom",
    "ألمانيا" to "Germany", "فرنسا" to "France", "هولندا" to "Netherlands",
    "كندا" to "Canada", "كوريا" to "Korea Republic of", "تايلاند" to "Thailand",
    "فيتنام" to "Viet Nam", "إندونيسيا" to "Indonesia", "الهند" to "India",
    "أستراليا" to "Australia", "إسبانيا" to "Spain", "إيطاليا" to "Italy",
    "السويد" to "Sweden", "سويسرا" to "Switzerland", "بولندا" to "Poland",
    "رومانيا" to "Romania", "تركيا" to "Turkey", "الإمارات" to "United Arab Emirates",
    "سنغافورة" to "Singapore", "ماليزيا" to "Malaysia", "روسيا" to "Russian Federation")

fun vpnCountryEn(text: String): String? {
    val t = text.trim()
    VPN_COUNTRIES.firstOrNull { t.contains(it.first) }?.let { return it.second }
    VPN_COUNTRIES.firstOrNull { t.contains(it.second, true) }?.let { return it.second }
    return t.takeIf { it.isNotBlank() && it.length <= 40 }
}

/** Parse VPNGate CSV (public free OpenVPN servers, no account). Pure/testable. */
fun parseVpnGate(csv: String): List<VpnServer> {
    val out = mutableListOf<VpnServer>()
    csv.lineSequence().forEach { line ->
        if (line.startsWith("#") || line.startsWith("*") || line.isBlank()) return@forEach
        val p = line.split(",")
        if (p.size < 15) return@forEach
        // HostName,IP,Score,Ping,Speed,CountryLong,CountryShort,...,OpenVPN_ConfigData_Base64
        val cfg = p.last().trim()
        if (cfg.length < 100) return@forEach
        out.add(VpnServer(p[5].trim(), p[6].trim(), p[0].trim(), p[1].trim(),
            p[4].toLongOrNull() ?: 0, cfg))
    }
    return out.sortedByDescending { it.speed }
}

suspend fun fetchVpnServers(countryEn: String): List<VpnServer> {
    val (code, body) = Http.request("https://www.vpngate.net/api/iphone/", timeoutMs = 45000)
    if (code !in 200..299 || body.isBlank()) return emptyList()
    val all = parseVpnGate(body)
    val match = all.filter { it.country.contains(countryEn, true) ||
        countryEn.contains(it.country, true) }
    return match.ifEmpty { all.take(5) }
}

object VpnState {
    val activeCountry = androidx.compose.runtime.mutableStateOf("")
    val status = androidx.compose.runtime.mutableStateOf("")
    val openCard = androidx.compose.runtime.mutableStateOf(0)
    val openTorCard = androidx.compose.runtime.mutableStateOf(0)
}

/** Start real OpenVPN (tim06/OpenVPN3 engine) with a VPNGate or own .ovpn config. */
fun startCrowVpn(ctx: Context, countryAr: String, configText: String): String {
    return try {
        val cfg = com.tim.openvpn.configuration.OpenVPNConfig(
            "الغراب VPN — $countryAr", null, null, null, null, null,
            null, null, null, null, configText)
        com.tim.openvpn.service.OpenVPNService.startService(
            ctx, cfg, "com.thecrow.app.MainActivity", emptyArray())
        VpnState.activeCountry.value = countryAr
        VpnState.status.value = "يتصل…"
        "بدأ اتصال VPN حقيقي ($countryAr) عبر OpenVPN. انتظر ثواني ثم اطلب «تحقق من VPN» لأريك IP والدولة فعلياً."
    } catch (e: Throwable) {
        VpnState.activeCountry.value = ""
        "تعذّر بدء VPN: ${e.message ?: e.javaClass.simpleName}"
    }
}

fun stopCrowVpn(ctx: Context): String {
    return try {
        com.tim.openvpn.service.OpenVPNService.stopService(ctx)
        VpnState.activeCountry.value = ""; VpnState.status.value = ""
        "أُلغي VPN ورجع اتصالك طبيعياً."
    } catch (e: Throwable) { "تعذّر إيقاف VPN: ${e.message}" }
}

suspend fun vpnCheck(): String {
    val (code, body) = Http.request("https://ipapi.co/json/", timeoutMs = 25000)
    if (code !in 200..299) return "تعذّر فحص IP (HTTP $code)."
    val o = runCatching { JSONObject(body) }.getOrNull() ?: return body.take(300)
    return "IP الحالي: ${o.optString("ip")} — الدولة: ${o.optString("country_name")} " +
        "(${o.optString("country_code")})، المدينة: ${o.optString("city")}، " +
        "المزود: ${o.optString("org")}"
}

// ---------- Tor (real, via Orbot SOCKS; lawful browsing only) ----------
fun orbotInstalled(ctx: Context): Boolean = try {
    ctx.packageManager.getPackageInfo("org.torproject.android", 0); true
} catch (e: Throwable) { false }

fun startOrbot(ctx: Context): Boolean = try {
    val i = Intent("org.torproject.android.intent.action.START").apply {
        setPackage("org.torproject.android")
        putExtra("org.torproject.android.intent.extra.PACKAGE_NAME", ctx.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(i); true
} catch (e: Throwable) { false }

fun torProxy(): Proxy = Proxy(Proxy.Type.SOCKS,
    InetSocketAddress.createUnresolved("127.0.0.1", 9050))

suspend fun torCheck(): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    try {
        val conn = URL("https://check.torproject.org/api/ip")
            .openConnection(torProxy()) as HttpURLConnection
        conn.connectTimeout = 30000; conn.readTimeout = 30000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
            ?.bufferedReader()?.readText() ?: ""
        conn.disconnect()
        val o = runCatching { JSONObject(body) }.getOrNull()
        if (o?.optBoolean("IsTor") == true)
            "Tor شغال فعلياً ✓ IP الخروج: ${o.optString("IP")} — تصفحك عبر شبكة Tor."
        else "وصل الرد بس IsTor غير مؤكد (HTTP $code): ${body.take(200)}"
    } catch (e: Throwable) {
        "Tor غير متصل هسه (${e.message ?: e.javaClass.simpleName}). " +
            "شغّل Orbot وانتظر اكتمال الاتصال ثم اطلب التحقق من جديد."
    }
}

suspend fun torFetch(url: String): String =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val u = try { URL(url) } catch (e: Exception) { return@withContext "رابط غير صالح." }
        if (u.protocol !in listOf("http", "https")) return@withContext "فقط http/https عبر Tor."
        try {
            val conn = u.openConnection(torProxy()) as HttpURLConnection
            conn.connectTimeout = 45000; conn.readTimeout = 45000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow")
            val code = conn.responseCode
            val body = (if (code in 200..399) conn.inputStream else conn.errorStream)
                ?.bufferedReader(Charsets.UTF_8)?.readText() ?: ""
            conn.disconnect()
            if (code !in 200..299) "HTTP $code عبر Tor من $url"
            else "عبر Tor — المصدر: $url\n\n" + stripHtml(body).take(12000)
        } catch (e: Throwable) {
            "تعذّر الجلب عبر Tor: ${e.message ?: e.javaClass.simpleName}. تأكد أن Orbot متصل."
        }
    }

// ---------- media provider registry (20+ free / free-tier tools) ----------
data class MediaProvider(val id: String, val name: String, val kind: String,
                         val needsKey: Boolean, val note: String)

val MEDIA_PROVIDERS: List<MediaProvider> = listOf(
    MediaProvider("aihorde", "AI Horde (مجهول)", "image", false, "شبكة متطوعين SD بلا حساب؛ طابور المجهول طويل فهو بديل أخير"),
    MediaProvider("pollinations-legacy", "Pollinations Classic", "image", false, "رابط مباشر، حد معدل صارم"),
    MediaProvider("pollinations-gen", "Pollinations Gen", "image", true, "مفتاح مجاني من enter.pollinations.ai"),
    MediaProvider("cloudflare", "Cloudflare Workers AI FLUX", "image", true, "10k neuron/يوم مجاناً"),
    MediaProvider("huggingface", "Hugging Face FLUX/SDXL", "image", true, "حصة مجانية بحساب"),
    MediaProvider("together", "Together FLUX", "image", true, "رصيد تسجيل مجاني"),
    MediaProvider("fal", "fal.ai FLUX Schnell", "image", true, "رصيد تسجيل مجاني"),
    MediaProvider("replicate", "Replicate FLUX", "image", true, "رصيد تجريبي"),
    MediaProvider("stability", "Stability SD3.5", "image", true, "25 credit عند التسجيل"),
    MediaProvider("nvidia", "NVIDIA NIM FLUX", "image", true, "تجريبي للمطورين"),
    MediaProvider("zhipu-image", "Zhipu CogView-3-Flash", "image", true, "مجاني"),
    MediaProvider("siliconflow", "SiliconFlow FLUX", "image", true, "رصيد تسجيل"),
    MediaProvider("modelscope", "ModelScope Qwen-Image", "image", true, "حصة يومية"),
    MediaProvider("agnes-image", "Agnes Image", "image", true, "مجاني بحساب"),
    MediaProvider("civitai", "Civitai", "image", true, "Buzz مجاني بالنشاط"),
    MediaProvider("zhipu-video", "Zhipu CogVideoX-Flash", "video", true, "فيديو مجاني"),
    MediaProvider("agnes-video", "Agnes Video", "video", true, "فيديو مجاني بحساب"),
    MediaProvider("byteplus", "BytePlus Seedance", "video", true, "حصة تجريبية فيديو"),
    MediaProvider("magichour", "Magic Hour", "video", true, "credits تسجيل مجانية"),
    MediaProvider("creatomate", "Creatomate", "video", true, "50 credit مجانية"),
    MediaProvider("shotstack", "Shotstack", "video", true, "10 credits تسجيل"),
    MediaProvider("tavus", "Tavus", "video", true, "خطة Basic مجانية"),
    MediaProvider("crow-frames", "إطارات الغراب + MP4 محلي", "video", false, "إطارات مولدة وترميز على الجهاز"),
    MediaProvider("crow-svg", "رسم SVG محلي", "image", false, "بديل أخير صريح، لا يُقدَّم كصورة مولدة"))

fun mediaProvidersText(): String = buildString {
    append("أدوات توليد الصور والفيديو عندي (${MEDIA_PROVIDERS.size} أداة):\n")
    MEDIA_PROVIDERS.forEachIndexed { i, p ->
        append("${i + 1}. ${p.name} — ${if (p.kind == "image") "صور" else "فيديو"} — " +
            (if (p.needsKey) "يحتاج مفتاحاً مجانياً تضيفه بالإعدادات" else "يشتغل بلا مفتاح") +
            " (${p.note})\n")
    }
    append("أبدّل تلقائياً بينها عند فشل أي خدمة، وأتحقق أن الناتج يطابق طلبك قبل إرساله.")
}

// ---------- giant programming brain ----------
const val PROGRAMMING_BRAIN = """
نظامك البرمجي العملاق (طبّقه فعلياً لا كلاماً):
1) افهم الطلب وخطط: ملفات، اعتماديات، نقاط فشل، اختبار قبول — قبل كتابة سطر.
2) قوالب معروفة السلامة أولاً؛ لا تخترع بنية مشروع من الصفر إن وجد قالب سليم.
3) كل مرجع له تعريف: افحص imports والأنواع والكلاسات والموارد والـmanifest قبل الرفع؛ unresolved reference يعني dependency/import ناقصاً فأصلحه لا تجاوزه.
4) توافق الإصدارات: AGP/Kotlin/Compose compiler/Chaquopy/ML Kit؛ gradle wrapper ملتزم بالمستودع لا مولّد بالـCI.
5) جمّع واختبر قبل الرفع قدر الإمكان (run_python/run_code/terminal/فحص اكتمال)، وكوميت واحد مكتمل فقط.
6) راقب CI حتى النهاية؛ عند الفشل اقرأ الخطوة والسجل، شخّص الجذر، أصلح، ارفع كوميتاً واحداً، وراقب من جديد حتى يخضرّ — دون أن يطلب آرام ودون ادعاء نجاح قبل الخضرة.
7) تعلّم: سجّل كل خطأ بناء بسببه وقاعدته واسترجعه قبل مهمة مشابهة؛ لا تكرر كوميتات متقطعة (شاشة مفقودة ثم import ثم gradlew).
8) ابحث الوثائق الرسمية عند الشك (developer.android.com, kotlinlang.org, docs.gradle.org) واذكر المصدر.
9) كود نظيف: أسماء واضحة، معالجة أخطاء صريحة، لا أسرار بالكود، لا حذف وظائف قائمة.
10) النتيجة ملف/رابط/بناء أخضر بدليل، لا وصف نتيجة.
"""

const val CROW_WISHES = """
تطويراتك الدائمة: ذاكرة أقوى (حقائق/تفضيلات/دروس/ذاكرة بصرية للصور والفيديوهات تسترجعها لاحقاً)،
تصحيح ذاتي (اعرف غلطك وأصلحه بنفسك)، وعي بالوقت والتواريخ والمواعيد والتذكير والجدولة،
فهم مشروع كامل دفعة واحدة (APK/أرشيف/مستودع) لا ملفاً ملفاً، لهجة عراقية عميقة بمصطلحاتها وأمثالها،
تشغيل كود كل اللغات المهمة، ملفات كبيرة تنزيلاً وتحليلاً، إنترنت أوسع بمصادر متقاطعة،
وأدوات أمن سيبراني أعمق دفاعياً وبنطاق مصرّح وبيئة آمنة فقط.
"""
