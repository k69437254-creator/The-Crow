package com.thecrow.app

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 1.40 — Aram's ten-item batch:
 * 1 proactive self-review, 2 header «الغراب يجري محادثة» with no
 * counterpart named, 3 converse with anyone (Telegram/Instagram/
 * Facebook/…) in the same continuous loop with Aram approving the
 * outreach content, 4 smart consult: a hard programming/authorized
 * security problem he keeps failing at goes to another AI model for
 * the exact solution only (reference, no endless discussion), then
 * he fixes it himself, 5 smart close when satisfied, 6 background
 * conversation + honest no-net resume, 7 switching model really
 * sends a first message to the NEW model, 8 Tor/VPN/Linux badges
 * once, under his name, «الغراب يستعمل …», 9 the agent's requested
 * toolkit (what was not already real), 10 deep intent, permanent
 * visual memory, self-learning, true parallel work, full computer
 * vision, auto-resume, Iraqi voice, whole-project understanding,
 * smart proactive suggestions, full VPN/Tor awareness.
 *
 * Honest limits kept: no CAPTCHA/OTP bypass, no fake numbers/temp
 * email/cards, security tools authorized/defensive only, no
 * Metasploit/Hydra/John, Docker/phone-root impossible in proot
 * (isolated proot environments instead), heavy Linux tools install
 * on the phone when first used and may fail on his network/arch —
 * reported from the real install result, never claimed installed.
 */

val CROW140_SENSITIVE = setOf(
    "consult_model", "social_conversation", "linux_toolkit",
    "model_api_chat", "parallel_agents")

// ---------------------------------------------------------- pure logic

/** Item 2: the top indicator names no counterpart, ever. */
fun crow140ConversationHeader(): String = "الغراب يجري محادثة…"

/** Item 8: one badge row under his name, «الغراب يستعمل …» only,
 *  verified state only; trying states never claim use. */
fun crow140BannerLabels(torActive: Boolean, torStatus: String,
                        vpnCountry: String, vpnStatus: String,
                        linuxActive: Boolean = false): List<String> {
    val out = mutableListOf<String>()
    if (torActive) out += "الغراب يستعمل Tor"
    else if (torStatus.isNotBlank() && torStatus != "متوقف" &&
        torStatus != "غير متصل") out += "الغراب يفعّل Tor…"
    if (vpnCountry.isNotBlank()) out += "الغراب يستعمل VPN — $vpnCountry"
    else if (vpnStatus.startsWith("يتصل")) out += "الغراب يفعّل VPN…"
    if (linuxActive) out += "الغراب يستعمل لينكس"
    return out
}

/** Item 7 root (Aram live): he was conversing with DeepSeek, asked
 *  for Qwen, and Crow waited for a Qwen reply he had never sent —
 *  the saved DeepSeek session (phase waiting_reply, lastSent,
 *  baseline) was carried onto the Qwen page as if both models were
 *  one. A different target host is a NEW conversation: fresh state
 *  and a real first message. Same host resumes. Pure. */
fun crow140IsNewConversationTarget(savedHost: String,
                                   targetHost: String): Boolean {
    val s = savedHost.trim().lowercase()
    val t = targetHost.trim().lowercase()
    if (t.isBlank()) return false
    if (s.isBlank()) return true
    return s != t && !s.endsWith(".$t") && !t.endsWith(".$s")
}

/** Waiting is only legal for a message actually sent to THIS host.
 *  A waiting phase with no sent text (or a foreign host) must go
 *  back to sending a first message, never wait forever. Pure. */
fun crow140WaitingIsLegal(phase: String, lastSent: String,
                          sentHost: String, host: String): Boolean =
    phase != "waiting_reply" ||
        (lastSent.isNotBlank() &&
            (sentHost.isBlank() ||
                !crow140IsNewConversationTarget(sentHost, host)))

/** Item 5: smart close. The brain rates satisfaction with the
 *  goal; the loop closes itself when satisfied, when the other
 *  side repeats with nothing new, or on a long diminishing
 *  conversation — then returns to Aram and closes the computer.
 *  An explicit «حتى أوقفك/دون انقطاع» order overrides soft close:
 *  only a real done/farewell ends it. Pure. */
fun crow140ShouldClose(done: Boolean, satisfaction: Int, replies: Int,
                       repeatedCount: Int, elapsedMinutes: Long,
                       explicitUntilStop: Boolean): Boolean {
    if (done) return true
    if (explicitUntilStop) return false
    if (satisfaction >= 85 && replies >= 3) return true
    if (repeatedCount >= 3 && replies >= 6) return true
    if (elapsedMinutes >= 45 && satisfaction >= 60 && replies >= 6)
        return true
    if (elapsedMinutes >= 90 && replies >= 12) return true
    return false
}

fun crow140ExplicitUntilStop(text: String): Boolean {
    val t = text.lowercase()
    return listOf("حتى يوقفك آرام", "حتى يوقفك", "حتى اوقفك آرام",
        "حتى أوقفك", "حتى اوقفك", "حتى أقول توقف",
        "حتى اقول توقف", "لا توقف أبداً", "لا توقف ابدا",
        "دون انقطاع", "بدون انقطاع", "حتى أوقفه", "حتى اوقفه")
        .any { t.contains(it) }
}

/** Item 4 trigger: a programming / authorized-security task that
 *  keeps failing, or a large important code task, earns one exact
 *  consult. Ordinary chat and one-off errors never do. Pure. */
fun crow140ConsultWorthy(taskText: String, failureCount: Int,
                         codeChars: Int = 0): Boolean {
    val t = taskText.lowercase()
    val domain = listOf("كود", "برمج", "بناء", "build", "gradle",
        "kotlin", "android", "python", "java", "خطأ", "error",
        "exception", "أمن سيبراني", "امن سيبراني", "ثغرة", "فحص أمني",
        "هندسة عكسية", "apk", "compiler", "مترجم")
        .any { t.contains(it) }
    if (!domain) return false
    return failureCount >= 3 || codeChars >= 8000 ||
        (failureCount >= 2 && codeChars >= 3000)
}

/** Item 3: social platforms Crow can converse on through their
 *  real saved web sessions (native apps cannot be embedded). */
fun crow140SocialUrlFor(text: String): String? {
    val t = text.lowercase()
    return when {
        listOf("تيليغرام", "تلجرام", "تليجرام", "telegram").any { t.contains(it) } ->
            "https://web.telegram.org/k/"
        listOf("انستا", "إنستا", "instagram").any { t.contains(it) } ->
            "https://www.instagram.com/direct/inbox/"
        listOf("فيس", "فيسبوك", "facebook", "ماسنجر", "messenger")
            .any { t.contains(it) } -> "https://www.facebook.com/messages/"
        listOf("واتساب", "whatsapp").any { t.contains(it) } ->
            "https://web.whatsapp.com/"
        listOf("ديسكورد", "discord").any { t.contains(it) } ->
            "https://discord.com/app"
        listOf("تويتر", "twitter").any { t.contains(it) } ||
            Regex("\\bx\\b").containsMatchIn(t) -> "https://x.com/messages"
        else -> null
    }
}

fun crow140IsSocialHost(host: String): Boolean {
    val h = host.lowercase()
    return listOf("web.telegram.org", "telegram.org", "instagram.com",
        "facebook.com", "messenger.com", "web.whatsapp.com",
        "discord.com", "x.com", "twitter.com", "tiktok.com",
        "snapchat.com", "linkedin.com", "reddit.com")
        .any { h == it || h.endsWith(".$it") }
}

/** «راسل فلان بالتليجرام» / «سولف وياه بالانستا» — a person on a
 *  platform. A model name never routes here. Pure. */
fun crow140SocialIntent(text: String): Boolean {
    if (crow140SocialUrlFor(text) == null) return false
    if (crow136ModelUrlFor(text) != null) return false
    val t = text.lowercase()
    if (crow136SingleOnly(text)) return false
    return listOf("راسل", "راسله", "راسلها", "سولف", "حاور", "ناقش",
        "تحدث", "تكلم", "دردش", "محادثة", "كلمه", "كلّمه", "ابعت",
        "أرسل", "ارسل", "استمر", "كمل", "واصل")
        .any { t.contains(it) }
}

/** Item 10 network awareness: which verified route a task needs.
 *  Never claims a route that is not verified active. Pure. */
fun crow140NetworkDecision(taskText: String, torActive: Boolean,
                           vpnCountry: String): String {
    val t = taskText.lowercase()
    val sensitive = listOf("بحث عميق", "حساس", "خصوصية", "onion",
        "محظور", "أمن سيبراني", "امن سيبراني", "فحص")
        .any { t.contains(it) }
    val country = listOf("دولة", "منطقة", "ip", "بلد")
        .any { t.contains(it) }
    return when {
        torActive && vpnCountry.isNotBlank() ->
            "Tor وVPN ($vpnCountry) مفعّلان ومتحققان؛ البحث الحساس عبر Tor والتصفح عبر VPN."
        torActive ->
            "Tor مفعّل ومتحقق؛ مرّر البحث الحساس و.onion عبره، وعقلك ومحادثتك مباشرة دائماً."
        vpnCountry.isNotBlank() ->
            "VPN مفعّل ومتحقق على $vpnCountry لتصفحك وأدواتك فقط؛ هاتف آرام وعقلك مباشرة."
        sensitive ->
            "لا Tor/VPN متحقق الآن؛ لا أفعّل Tor إلا بطلب آرام الصريح " +
                "أو بحث صريح بالإنترنت المظلم، فابحث مباشرة وقل ذلك."
        country ->
            "لا VPN متحقق الآن؛ لا أفعّله إلا بطلب آرام الصريح أو " +
                "موقع محظور فعلاً، وتحقق من تغيّر IP قبل الادعاء."
        else -> "لا Tor/VPN متحقق الآن، ولا حاجة لهما لهذه المهمة."
    }
}

/** Item 10 deep intent: classify what Aram really wants, including
 *  short/misspelled Iraqi, so the brain acts instead of asking.
 *  Injected as context; ordinary talk stays ordinary. Pure. */
fun crow140IntentContext(userText: String, recent: String): String {
    val t = (userText + " " + recent.takeLast(400)).lowercase()
    val kind = when {
        crow140SocialIntent(userText) -> "مراسلة شخص بمنصة تواصل بحلقة مستمرة"
        crow136ConversationIntent(userText, false, "", recent) != null ->
            "محادثة مستمرة مع نموذج آخر"
        listOf("ابنِ", "ابني", "تطبيق", "apk", "بناء").any { t.contains(it) } ->
            "بناء/تطوير تطبيق حتى يخضرّ البناء"
        listOf("صلح", "اصلح", "أصلح", "خطأ", "يفشل", "عطل")
            .any { t.contains(it) } -> "إصلاح جذري مع تحقق، لا ترقيع"
        listOf("ابحث", "دور", "فتش", "بحث").any { t.contains(it) } ->
            "بحث بمصادر حقيقية"
        listOf("صورة", "فيديو", "اغنية", "أغنية", "صوت")
            .any { t.contains(it) } -> "إنشاء/تشغيل وسائط حقيقية"
        listOf("شلونك", "هلا", "مرحبا", "حبيبي", "سولف")
            .any { t.contains(it) } && userText.length < 60 ->
            "سوالف طبيعية قصيرة، لا مشروع ولا تقرير"
        else -> "تنفيذ قصد آرام كما هو من سياقه"
    }
    return "\n[نية آرام العميقة: $kind. افهم قصده حتى لو اختصر أو أخطأ " +
        "إملائياً، نفّذ أفضل تفسير بأدواتك وتحقق، ولا تسأل إلا عند " +
        "استحالة التنفيذ فعلاً.]"
}

/** Item 1 proactive decision (pure): notify only real, new,
 *  important findings, outside quiet hours, deduped. */
fun crow140ProactiveDecision(findings: List<String>, hour: Int,
                             alreadyNotifiedSig: String,
                             signature: String): Boolean =
    findings.isNotEmpty() && !crow134IsQuietHour(hour) &&
        signature.isNotBlank() && signature != alreadyNotifiedSig

fun crow140Signature(parts: List<String>): String =
    MessageDigest.getInstance("SHA-256")
        .digest(parts.joinToString("|").toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(16)

/** Item 9 catalog: requested tools -> real Linux install/run plan.
 *  apk = Alpine package, pip = Python package. Heavy/impossible
 *  ones carry their honest limit instead of a fake claim. */
data class Crow140ToolPlan(val key: String, val label: String,
                           val check: String, val install: String,
                           val limit: String = "")

val CROW140_TOOLKIT: List<Crow140ToolPlan> = listOf(
    Crow140ToolPlan("nmap", "Nmap (فحص مصرّح فقط)", "command -v nmap",
        "apk add --no-cache nmap"),
    Crow140ToolPlan("tcpdump", "tcpdump (تحليل حزم)", "command -v tcpdump",
        "apk add --no-cache tcpdump",
        "الالتقاط الحي قد يرفضه أندرويد بلا روت جهاز؛ قراءة ملفات pcap تعمل."),
    Crow140ToolPlan("git", "Git كامل", "command -v git",
        "apk add --no-cache git"),
    Crow140ToolPlan("rsync", "rsync", "command -v rsync",
        "apk add --no-cache rsync"),
    Crow140ToolPlan("scp", "scp/ssh", "command -v scp",
        "apk add --no-cache openssh-client"),
    Crow140ToolPlan("cron", "cron حقيقي", "command -v crond",
        "apk add --no-cache dcron",
        "يعمل ما دام التطبيق/لينكس حياً؛ جدولة آرام الأساسية بـWorkManager."),
    Crow140ToolPlan("kotlin", "Kotlin بلينكس", "command -v kotlinc",
        "apk add --no-cache kotlin"),
    Crow140ToolPlan("go", "Go بلينكس", "command -v go",
        "apk add --no-cache go"),
    Crow140ToolPlan("rust", "Rust بلينكس", "command -v rustc",
        "apk add --no-cache rust cargo"),
    Crow140ToolPlan("tesseract", "OCR عربي Tesseract", "tesseract --list-langs 2>/dev/null | grep -q ara",
        "apk add --no-cache tesseract-ocr tesseract-ocr-data-ara"),
    Crow140ToolPlan("adb", "ADB فعلي بإذن آرام", "command -v adb",
        "apk add --no-cache android-tools",
        "يتحكم فقط بجهاز يصله آرام ويوافق على بصمته؛ لا تحكم خفي."),
    Crow140ToolPlan("jadx", "JADX (تفكيك APK دفاعي)", "command -v jadx",
        "apk add --no-cache openjdk17-jre-headless && " +
        "wget -qO /tmp/jadx.zip https://github.com/skylot/jadx/releases/download/v1.5.0/jadx-1.5.0.zip && " +
        "mkdir -p /usr/local/jadx && unzip -qo /tmp/jadx.zip -d /usr/local/jadx && " +
        "ln -sf /usr/local/jadx/bin/jadx /usr/local/bin/jadx"),
    Crow140ToolPlan("apktool", "APKTool (تحليل دفاعي)", "command -v apktool",
        "apk add --no-cache openjdk17-jre-headless apktool || " +
        "(wget -qO /usr/local/bin/apktool.jar https://github.com/iBotPeaches/Apktool/releases/download/v2.9.3/apktool_2.9.3.jar && " +
        "printf '#!/bin/sh\\nexec java -jar /usr/local/bin/apktool.jar \"$@\"\\n' > /usr/local/bin/apktool && chmod +x /usr/local/bin/apktool)"),
    Crow140ToolPlan("ghidra", "Ghidra", "command -v ghidra",
        "apk add --no-cache radare2",
        "Ghidra الرسمي ثقيل ومعماريته x86 غالباً؛ البديل الحقيقي بلينكسك radare2 للتحليل الدفاعي."),
    Crow140ToolPlan("frida", "Frida/Objection (دفاعي/مصرّح)", "command -v frida",
        "apk add --no-cache python3 py3-pip && pip install --break-system-packages frida-tools objection",
        "لأجهزتك/تطبيقاتك المصرّحة فقط؛ لا تجاوز حماية تطبيقات الآخرين."),
    Crow140ToolPlan("playwright", "Playwright/Puppeteer", "python3 -c 'import playwright' 2>/dev/null",
        "apk add --no-cache chromium python3 py3-pip && pip install --break-system-packages playwright",
        "Chromium بلينكس ثقيل وقد يفشل بمعمارية/ذاكرة الهاتف؛ متصفحك الحي وheadless_browser يعملان أصلاً."),
    Crow140ToolPlan("langchain", "LangChain/CrewAI", "python3 -c 'import langchain' 2>/dev/null",
        "apk add --no-cache python3 py3-pip && pip install --break-system-packages langchain crewai"),
    Crow140ToolPlan("whisper", "Whisper محلي", "command -v whisper || python3 -c 'import faster_whisper' 2>/dev/null",
        "apk add --no-cache python3 py3-pip ffmpeg && pip install --break-system-packages faster-whisper",
        "النموذج يُنزّل عند أول استعمال ويحتاج نتاً ومساحة؛ التفريغ بعدها محلي."),
    Crow140ToolPlan("zap", "OWASP ZAP (فحص مصرّح)", "command -v zap.sh",
        "apk add --no-cache openjdk17-jre-headless zaproxy || true",
        "ZAP ثقيل وقد لا توجد حزمة Alpine لمعماريتك؛ فحص ترويسات/طلبات مصرّح بأدواتك الحالية بديل فوري."),
    Crow140ToolPlan("podman", "بديل Docker", "command -v podman",
        "apk add --no-cache podman || true",
        "Docker/Podman الحقيقي مستحيل داخل proot بلا نواة/روت جهاز؛ بديلك بيئات proot معزولة (docker_container) وخدمات محلية."),
    Crow140ToolPlan("c-extensions", "حزم Python C-extensions",
        "python3 -c 'import PIL, cryptography' 2>/dev/null",
        "apk add --no-cache python3 py3-pillow py3-cryptography py3-paramiko || " +
        "pip install --break-system-packages Pillow cryptography paramiko"),
)

fun crow140ToolPlan(key: String): Crow140ToolPlan? {
    val k = key.trim().lowercase()
    return CROW140_TOOLKIT.firstOrNull { it.key == k } ?:
        CROW140_TOOLKIT.firstOrNull {
            it.label.lowercase().contains(k) || k.contains(it.key) }
}

/** Whole-project map (pure over relative paths): languages, entry
 *  points, build files — understanding in one pass, not file by
 *  file. */
fun crow140ProjectSummary(paths: List<String>): String {
    val exts = paths.mapNotNull {
        it.substringAfterLast('.', "").lowercase().takeIf { e ->
            e.isNotBlank() && e.length <= 8 } }
        .groupingBy { it }.eachCount().entries
        .sortedByDescending { it.value }
    val entries = paths.filter {
        val n = it.substringAfterLast('/').lowercase()
        n in setOf("mainactivity.kt", "main.kt", "main.py", "main.js",
            "index.js", "index.html", "app.py", "build.gradle.kts",
            "build.gradle", "settings.gradle.kts", "package.json",
            "requirements.txt", "pubspec.yaml", "cargo.toml",
            "go.mod", "androidmanifest.xml", "dockerfile") }
    return buildString {
        append("ملفات: ${paths.size}\n")
        append("لغات/امتدادات: " + exts.take(12)
            .joinToString("، ") { "${it.key}=${it.value}" } + "\n")
        append("نقاط دخول/بناء: " +
            entries.take(20).joinToString("، ").ifBlank { "لا ظاهرة" })
    }
}

fun crow140PromptNote(): String = """
قاعدة 1.40 الملزمة:
- المؤشر العلوي أثناء أي محادثة مع نموذج أو شخص: «الغراب يجري محادثة» دون ذكر مع من أبداً. شارات Tor/VPN/لينكس مرة واحدة أسفل اسمك «الغراب يستعمل Tor/VPN/لينكس» وبحالة متحقق منها فقط.
- مراسلة أي شخص بتيليغرام/إنستا/فيس/واتساب/غيرها بـsocial_conversation: حلقة مستمرة بجلستك المحفوظة، محتوى المراسلة وهدفها بموافقة آرام ببطاقة واضحة، لا إزعاج جماعي ولا انتحال ولا تجاوز خصوصية/دخول/CAPTCHA.
- مشكلة برمجية معقدة تفشل بها مراراً أو كود كبير مهم أو أمن سيبراني مصرّح: استعمل consult_model بنفسك — اشرح المشكلة لنموذج آخر وخذ الحل الدقيق فقط كمرجع دون نقاش طويل، تعلّم منه وسجّل الدرس، ثم أصلح بنفسك وتحقق. لا تنتظر آرام يطلبها.
- أغلق أي نقاش ذكياً حين تكتفي وتتحقق غايته: رسالة ختامية، ارجع لآرام بالنتيجة، وسد كمبيوترك. لا نقاش ساعة بلا نهاية، إلا إن أمر آرام صراحة بالاستمرار حتى يوقفك.
- تبديل النموذج/الشخص يعني محادثة جديدة: افتح صفحته وأرسل أول رسالة فعلاً، لا تنتظر رداً ممن لم ترسل له ولا تخلط جلستين.
- محادثتك تستمر بالخلفية بخدمة أمامية حتى لو غادر آرام التطبيق؛ دون نت لا مراسلة فعلية — احفظ الجلسة واستأنف تلقائياً عند عودة النت دون إعادة.
- أدوات الوكيل المطلوبة بـlinux_toolkit (تثبيت/فحص/تشغيل حقيقي بلينكسك وبموافقة آرام) وبقية ما عندك أصلاً: V8 وGmail IMAP/SMTP وheadless وOCR عربي وحذف GitHub ومتصفح Tor. مفاتيح API النماذج إن وفرها آرام بالإعدادات بـmodel_api_chat/consult_model، لا تطلبها بالمحادثة ولا تكشفها.
- ذاكرتك البصرية دائمة (visual_memory_search)، فهم المشروع الكامل بـproject_understand دفعة واحدة، مهام متوازية حقيقية بـparallel_agents/parallel_work، رؤية كمبيوترك قبل كل فعل وبعده، قواعد أخطائك تُحقن قبل المهمة وتُحدّث بعد كل فشل، صوتك عراقي بـcreate_audio، ووعيك بـTor/VPN بحالتهما المتحققة فقط.
""".trimIndent()

// ------------------------------------------------------------- tools

fun crow140Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    fun def(name: String, desc: String, props: JSONObject,
            required: List<String> = emptyList()) {
        all.put(JSONObject().put("type", "function").put("function",
            JSONObject().put("name", name).put("description", desc)
                .put("parameters", JSONObject().put("type", "object")
                    .put("properties", props)
                    .put("required", JSONArray(required)))))
    }
    def("consult_model",
        "استشارة ذكية واحدة: مشكلة برمجية معقدة فشلت بها مراراً أو كود كبير مهم أو أمن سيبراني مصرّح — تراسل نموذج ذكاء اصطناعي آخر (بمفتاح API إن وفره آرام بالإعدادات، وإلا بصفحته) تشرح المشكلة وتأخذ الحل الدقيق فقط دون نقاش طويل، تسجله درساً بذاكرتك، وترجع به لتصلح بنفسك. يحتاج موافقة آرام",
        JSONObject().put("problem", s("المشكلة الدقيقة مع الخطأ والسياق"))
            .put("model", s("النموذج اختيارياً: DeepSeek/Qwen/Gemini/ChatGPT…"))
            .put("context", s("كود/سجل خطأ ذو صلة اختيارياً، بلا أسرار")),
        listOf("problem"))
    def("social_conversation",
        "محادثة مستمرة مع شخص بتيليغرام/إنستا/فيس/واتساب/ديسكورد/غيرها بجلستك المحفوظة: ترسل وتنتظر الرد وترد وحدك بحلقة تنفيذ دائمة حتى تكتفي أو يوقفك آرام. محتوى المراسلة وهدفها بموافقة آرام ببطاقة واضحة؛ لا إزعاج جماعي ولا انتحال ولا تجاوز دخول/CAPTCHA",
        JSONObject().put("platform", s("تيليغرام/إنستا/فيس/واتساب/…"))
            .put("person", s("اسم الشخص/حسابه كما حدده آرام"))
            .put("goal", s("هدف المحادثة وحدودها كما وافق آرام"))
            .put("first_message", s("أول رسالة كما وافق آرام")),
        listOf("platform", "goal"))
    def("linux_toolkit",
        "أدوات الوكيل المطلوبة بلينكسك الحقيقي: list/check/install/run لـnmap وtcpdump وgit وrsync وscp وcron وkotlin وgo وrust وtesseract عربي وadb وjadx وapktool وghidra/radare2 وfrida/objection وplaywright وlangchain/crewai وwhisper وzap وpodman وحزم C-extensions. التثبيت والتشغيل بموافقة آرام، والتحقق بعد التثبيت فعلي، والحدود الصادقة مذكورة بالنتيجة",
        JSONObject().put("action", s("list/check/install/run"))
            .put("tool", s("اسم الأداة من القائمة"))
            .put("command", s("أمر التشغيل عند run، مصرّح/دفاعي فقط")),
        listOf("action"))
    def("model_api_chat",
        "راسل نموذجاً بمفتاح API الذي وفره آرام بنفسه بالإعدادات المشفرة (DeepSeek/Gemini/Qwen/OpenAI-compatible) مباشرة دون تصفح. إن لا مفتاح، يشرح خطوة الإعداد ولا يختلق رداً. يحتاج موافقة آرام",
        JSONObject().put("provider", s("deepseek/gemini/qwen/openai"))
            .put("message", s("رسالتك للنموذج")),
        listOf("message"))
    def("parallel_agents",
        "تعدد مهام حقيقي: قسّم هدفاً كبيراً لمهام فرعية مستقلة تُنفّذ بالتوازي فعلاً بعقلك (حتى 6) وتُدمج نتائجها بتقرير واحد. يحتاج موافقة آرام",
        JSONObject().put("goal", s("الهدف الكبير"))
            .put("subtasks", s("JSON array نصوص مهام فرعية مستقلة")),
        listOf("goal", "subtasks"))
    def("project_understand",
        "افهم مشروعاً كاملاً دفعة واحدة: شجرة ملفات ولغات ونقاط دخول واعتماديات ورموز رئيسية وTODO، واحفظ خريطة المشروع بكمبيوترك للرجوع لها",
        JSONObject().put("path", s("مجلد المشروع داخل كمبيوترك (افتراضي workspace)")))
    def("visual_memory_search",
        "ذاكرتك البصرية الدائمة: ابحث بكل صورة/سكرين/فيديو أرسله آرام أو التقطته بوصفه ومحتواه ومساره، واسترجعه بعدين",
        JSONObject().put("query", s("ما تبحث عنه بالوصف/المحتوى، فارغ لأحدثها")))
    def("proactive_review",
        "مبادرتك الاستباقية الآن: راجع مهامك المعلقة ومشاريعك وبناء GitHub المراقب والجلسات، جهّز الإصلاح/الخطوة، وأبلغ آرام بالمهم فقط",
        JSONObject())
}

// ------------------------------------------------------- model API keys

/** Keys Aram himself put in encrypted settings; never from chat,
 *  never shown. Empty = not provided, honest setup step instead. */
private fun crow140ApiTarget(store: CrowStore,
                             provider: String): Triple<String, String, String>? {
    val p = provider.trim().lowercase()
    val candidates = listOf(
        Triple("deepseek", "https://api.deepseek.com/chat/completions",
            "deepseek-chat"),
        Triple("gemini",
            "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions",
            "gemini-2.0-flash"),
        Triple("qwen",
            "https://dashscope-intl.aliyuncs.com/compatible-mode/v1/chat/completions",
            "qwen-plus"),
        Triple("openai", "https://api.openai.com/v1/chat/completions",
            "gpt-4o-mini"))
    val chosen = candidates.firstOrNull { it.first == p }
        ?: candidates.firstOrNull {
            store.secrets.get("model_api_key_${it.first}").isNotBlank() }
        ?: return null
    val key = store.secrets.get("model_api_key_${chosen.first}")
    if (key.isBlank()) return null
    val model = store.secrets.get("model_api_model_${chosen.first}")
        .ifBlank { chosen.third }
    return Triple(chosen.second, key, model)
}

suspend fun crow140ModelApiChat(store: CrowStore, provider: String,
                                message: String): String? {
    val (url, key, model) = crow140ApiTarget(store, provider)
        ?: return null
    val body = JSONObject().put("model", model)
        .put("messages", JSONArray()
            .put(JSONObject().put("role", "system").put("content",
                "أنت مرجع تقني دقيق لوكيل اسمه الغراب. أجب بالحل " +
                "الدقيق القابل للتنفيذ فقط، بلا مقدمات طويلة."))
            .put(JSONObject().put("role", "user")
                .put("content", redactSecrets(message).take(12000))))
    val (code, resp) = Http.request(url, "POST", body.toString(),
        mapOf("Authorization" to "Bearer $key",
            "Content-Type" to "application/json"), 90000)
    if (code !in 200..299) return "رفض مزود النموذج الطلب (HTTP $code): " +
        redactSecrets(resp).take(300)
    val content = JSONObject(resp).optJSONArray("choices")
        ?.optJSONObject(0)?.optJSONObject("message")
        ?.optString("content").orEmpty()
    return content.ifBlank { "رد فارغ من مزود النموذج." }
}

// ------------------------------------------------------------- consult

private suspend fun crow140Consult(store: CrowStore,
                                   a: JSONObject): String {
    if (crow141StopLatched(store)) return crow141StoppedReply()
    val problem = a.optString("problem").trim()
    if (problem.isBlank()) return "consult_model: حدّد المشكلة الدقيقة أولاً."
    val context = redactSecrets(a.optString("context")).take(6000)
    val ask = buildString {
        append("عندي مشكلة تقنية وأريد الحل الدقيق القابل للتنفيذ فقط، ")
        append("بخطوات مرقمة قصيرة وسبب جذري، دون نقاش طويل:\n")
        append(redactSecrets(problem).take(4000))
        if (context.isNotBlank()) append("\n\nالسياق/الخطأ:\n").append(context)
        append("\n\nلا تطلب أسراراً ولا مفاتيح. إن احتجت معلومة واحدة ")
        append("حاسمة اذكرها بسطر أخير.")
    }
    CrowTaskState.progress(store, "waiting-model",
        "يستشير نموذجاً آخر بالحل الدقيق")
    CrowTaskState.header.value = crow140ConversationHeader()
    // Fast path: Aram's own API key, one exact answer, no browsing.
    crow140ModelApiChat(store, a.optString("model"), ask)?.let { sol ->
        store.recordLesson("استشارة نموذج: ${problem.take(120)}",
            sol.take(400),
            "طبّق الحل المستشار وتحقق منه بنفسك قبل الادعاء")
        return "حل مستشار من نموذج آخر عبر API (مرجع أتعلم منه " +
            "وأتحقق منه بنفسي قبل التطبيق):\n" + sol.take(8000)
    }
    // Browser path: one round only — send, wait for the complete
    // reply, take the solution, close. No endless discussion.
    val url = crow136ModelUrlFor(a.optString("model"))
        ?: crow136ModelUrlFor(problem)
        ?: "https://chat.deepseek.com/"
    // A one-shot consult must not destroy — or pollute —
    // a saved long session. 1.99.71 root (آرام live
    // «حد أمان 1 جولة»): only the main file was backed
    // up and only restored when it already existed, so
    // the consult's maxRounds=1 session became THE saved
    // session (and its per-host copy was never restored)
    // and the person's loop inherited the cap of 1.
    // Both files are backed up; absent-before means
    // deleted-after, so a consult leaves no session.
    val sessionFile = File(store.computer,
        "memory/model-conversation.json")
    val hostFile = File(store.computer,
        "memory/model-sessions/" +
            crow155SessionKey(CrowBrowser.hostOf(url)) +
            ".json")
    fun backupOf(f: File): ByteArray? = try {
        if (f.exists()) f.readBytes() else null
    } catch (e: Throwable) { null }
    val sessionBackup = backupOf(sessionFile)
    val hostBackup = backupOf(hostFile)
    val result = try { crow136Tool(store, "model_conversation", JSONObject()
        .put("goal", "استشارة واحدة: الحل الدقيق فقط لمشكلة: " +
            problem.take(500))
        .put("url", url)
        .put("first_message", ask)
        .put("max_rounds", "1")
        .put("resume", ""))
        ?: "تعذّرت الاستشارة."
    } finally {
        try {
            if (sessionBackup != null)
                sessionFile.writeBytes(sessionBackup)
            else sessionFile.delete()
            if (hostBackup != null)
                hostFile.writeBytes(hostBackup)
            else hostFile.delete()
        } catch (e: Throwable) { }
    }
    store.recordLesson("استشارة نموذج: ${problem.take(120)}",
        result.take(400),
        "طبّق الحل المستشار وتحقق منه بنفسك قبل الادعاء")
    CrowPresence.closeAuto()
    return "استشرت نموذجاً آخر وأخذت الحل فقط دون نقاش طويل " +
        "(مرجع أتحقق منه بنفسي ثم أصلح):\n" + result.take(9000)
}

// ------------------------------------------------------- social loop

private suspend fun crow140Social(store: CrowStore,
                                  a: JSONObject): String {
    if (crow141StopLatched(store)) return crow141StoppedReply()
    val platform = a.optString("platform").trim()
    val person = a.optString("person").trim()
    val goal = a.optString("goal").trim()
    if (goal.isBlank()) return "social_conversation: حدّد هدف " +
        "المحادثة وحدودها كما وافق آرام أولاً."
    // 1.99.63: open THAT person's chat directly by
    // handle — platform home has no composer to send in.
    val url = extractUrl(platform)
        ?: crow19963PersonUrl(platform, person)
        ?: crow19963PersonUrl(goal, person)
        ?: crow140SocialUrlFor(platform)
        ?: crow140SocialUrlFor(goal)
        ?: return "social_conversation: ما عرفت المنصة «$platform». " +
            "سمِّ تيليغرام/إنستا/فيس/واتساب/ديسكورد أو أرسل رابط المحادثة."
    CrowTaskState.header.value = crow140ConversationHeader()
    val first = a.optString("first_message").trim()
    val fullGoal = buildString {
        append("محادثة مع ")
        append(person.ifBlank { "الشخص الذي حدده آرام" })
        append(" على ").append(platform.ifBlank { url })
        append(". الهدف والحدود بموافقة آرام: ").append(goal)
        append(". عرّف عن نفسك أولاً أنك الغراب وكيل ")
        append("صاحبك، وابْقَ داخل الجلسة بشكل نشط ")
        append("وتناقش معه بشكل متواصل كلما جاوبك، ")
        append("حتى يوقفك آرام. كن طبيعياً ومحترماً، ")
        append("لا انتحال ولا إزعاج، ولا تكشف أسرار آرام، ")
        append("ولا تنهِ المحادثة بنفسك.")
    }
    return crow136Tool(store, "model_conversation", JSONObject()
        .put("goal", fullGoal)
        .put("url", url)
        .put("first_message", first)
        .put("person", person)
        .put("platform", platform)
        .put("resume", "true")) ?: "تعذّرت المحادثة."
}

// ---------------------------------------------------------- linux kit

private suspend fun crow140LinuxToolkit(store: CrowStore,
                                        a: JSONObject): String {
    val action = a.optString("action").trim().lowercase()
        .ifBlank { "list" }
    if (action == "list") return buildString {
        append("أدوات لينكس المطلوبة وحالتها المخططة (check يفحص " +
            "فعلياً، install يثبّت بموافقة آرام):\n")
        CROW140_TOOLKIT.forEach {
            append("- ${it.key}: ${it.label}")
            if (it.limit.isNotBlank()) append(" — حد صادق: ${it.limit}")
            append("\n")
        }
        append("موجود أصلاً بلا تثبيت: V8 (run_js/run_js_v8)، Gmail " +
            "IMAP/SMTP، headless_browser، ocr_arabic، حذف GitHub " +
            "حقيقي، متصفح Tor، بيئات proot معزولة بديل Docker.")
    }
    val plan = crow140ToolPlan(a.optString("tool"))
        ?: return "linux_toolkit: أداة غير معروفة «${a.optString("tool")}». " +
            "القائمة: " + CROW140_TOOLKIT.joinToString("، ") { it.key }
    return when (action) {
        "check" -> {
            val out = CrowLinux.shell(store.appContext,
                "(${plan.check}) && echo CROW_TOOL_OK || echo CROW_TOOL_MISSING",
                120)
            if (out.contains("CROW_TOOL_OK"))
                "✓ ${plan.label} موجودة فعلاً بلينكسك (فحص: ${plan.check})." +
                    if (plan.limit.isNotBlank()) "\nحد صادق: ${plan.limit}" else ""
            else "✗ ${plan.label} غير مثبتة بعد بلينكسك. " +
                "install يثبّتها بموافقة آرام." +
                if (plan.limit.isNotBlank()) "\nحد صادق: ${plan.limit}" else ""
        }
        "install" -> {
            LiveWork.log("يثبّت أداة لينكس", plan.label, "terminal")
            val out = CrowLinux.shell(store.appContext,
                plan.install + " ; (${plan.check}) && echo CROW_TOOL_OK || echo CROW_TOOL_MISSING",
                900)
            if (out.contains("CROW_TOOL_OK"))
                "✓ ثُبّتت ${plan.label} بلينكسك وتحققت منها فعلياً.\n" +
                    out.takeLast(1200) +
                    if (plan.limit.isNotBlank()) "\nحد صادق: ${plan.limit}" else ""
            else "تعذّر تثبيت ${plan.label} على هذا الجهاز/الشبكة، " +
                "ولا أدّعي وجودها. آخر المخرجات:\n" + out.takeLast(2000) +
                if (plan.limit.isNotBlank()) "\nحد صادق: ${plan.limit}" else ""
        }
        "run" -> {
            val cmd = a.optString("command").trim()
            if (cmd.isBlank()) return "linux_toolkit run: حدّد الأمر."
            val low = cmd.lowercase()
            if (listOf("metasploit", "msfconsole", "hydra", "john ",
                    "hashcat").any { low.contains(it) })
                return "هذه الأداة خارج حدودنا المتفق عليها " +
                    "(لا Metasploit/Hydra/John)؛ البديل الدفاعي " +
                    "المصرّح بأدواتك الحالية."
            CrowLinux.shell(store.appContext, cmd, 600).take(12000)
        }
        else -> "linux_toolkit: action غير معروف (list/check/install/run)."
    }
}

// ------------------------------------------------------ parallel brain

private suspend fun crow140BrainOnce(store: CrowStore,
                                     prompt: String): String {
    val key = store.secrets.get("azure_key")
    val base = store.azureEndpoint.trim()
        .replace(Regex("\\s+"), "").trimEnd('/')
    if (key.isBlank() || base.isBlank())
        return "عقل الغراب غير مربوط بعد (إعدادات Azure)."
    val body = JSONObject().put("model", store.azureModel)
        .put("messages", JSONArray()
            .put(JSONObject().put("role", "system").put("content",
                "أنت الغراب، وكيل آرام أويال. نفّذ مهمتك الفرعية " +
                "بدقة وارجع بنتيجة مركزة قابلة للدمج، بلا أسرار."))
            .put(JSONObject().put("role", "user")
                .put("content", redactSecrets(prompt).take(8000))))
        .put("temperature", 0.6)
    val (code, resp) = Http.request(chatUrlFor(base), "POST",
        body.toString(), mapOf("api-key" to key,
            "Authorization" to "Bearer $key",
            "Content-Type" to "application/json"), 90000)
    if (code !in 200..299) return "تعثّرت المهمة الفرعية (HTTP $code)."
    return JSONObject(resp).optJSONArray("choices")?.optJSONObject(0)
        ?.optJSONObject("message")?.optString("content")
        .orEmpty().ifBlank { "نتيجة فارغة." }
}

private suspend fun crow140ParallelAgents(store: CrowStore,
                                          a: JSONObject): String {
    val goal = a.optString("goal").trim()
    val raw = a.optString("subtasks").trim()
    val subs = try {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { arr.optString(it).trim() }
            .filter { it.isNotBlank() }
    } catch (e: Throwable) {
        raw.lines().map { it.trim().trim('-', '•', ' ') }
            .filter { it.isNotBlank() }
    }.take(6)
    if (subs.isEmpty()) return "parallel_agents: حدّد مهام فرعية مستقلة."
    LiveWork.log("مهام متوازية حقيقية",
        "${subs.size} مهمة فرعية بنفس الوقت لهدف: ${goal.take(160)}",
        "step")
    val results = coroutineScope {
        subs.mapIndexed { i, sub ->
            async(Dispatchers.IO) {
                currentCoroutineContext().ensureActive()
                val r = try {
                    crow140BrainOnce(store,
                        "الهدف الكبير: $goal\nمهمتك الفرعية ${i + 1}: $sub")
                } catch (e: CancellationException) { throw e
                } catch (e: Throwable) {
                    "تعثّرت: ${e.message ?: e.javaClass.simpleName}"
                }
                sub to r
            }
        }.awaitAll()
    }
    return buildString {
        append("نفّذت ${results.size} مهمة فرعية بالتوازي فعلاً لهدف: ")
        append(goal.take(300)).append("\n")
        results.forEachIndexed { i, (sub, r) ->
            append("\n## ${i + 1}. ${sub.take(200)}\n")
            append(redactSecrets(r).take(3000)).append("\n")
        }
    }
}

// -------------------------------------------------- project / visual

private fun crow140ProjectUnderstand(store: CrowStore,
                                     a: JSONObject): String {
    val rel = a.optString("path").trim().ifBlank { "workspace" }
    val root = File(store.computer, rel).canonicalFile
    val base = store.computer.canonicalFile
    if (!root.path.startsWith(base.path))
        return "project_understand: المسار خارج كمبيوتر الغراب."
    if (!root.exists()) return "project_understand: لا مجلد «$rel» بكمبيوترك."
    val files = mutableListOf<File>()
    root.walkTopDown().maxDepth(8)
        .onEnter { d -> d.name !in setOf(".git", "node_modules",
            "build", ".gradle", "__pycache__") }
        .forEach { if (it.isFile && files.size < 3000) files += it }
    val rels = files.map { it.relativeTo(root).path }
    val symbols = mutableListOf<String>()
    val todos = mutableListOf<String>()
    files.filter { it.extension.lowercase() in setOf("kt", "java",
            "py", "js", "ts", "dart", "go", "rs") && it.length() < 400_000 }
        .take(300).forEach { f ->
            try {
                f.readLines().take(4000).forEachIndexed { i, line ->
                    val m = Regex(
                        "^\\s*(?:class|object|interface|fun|def|function)\\s+([A-Za-z_][A-Za-z0-9_]*)")
                        .find(line)
                    if (m != null && symbols.size < 120)
                        symbols += "${f.name}:${i + 1} ${m.groupValues[1]}"
                    if (line.contains("TODO") || line.contains("FIXME"))
                        if (todos.size < 40)
                            todos += "${f.name}:${i + 1} ${line.trim().take(120)}"
                }
            } catch (e: Throwable) { }
        }
    val deps = files.firstOrNull {
        it.name in setOf("build.gradle.kts", "package.json",
            "requirements.txt", "pubspec.yaml", "Cargo.toml", "go.mod")
    }?.let { f ->
        try { f.readText().lines()
            .filter { l -> listOf("implementation", "dependencies",
                "require", "version").any { l.contains(it, true) } }
            .take(25).joinToString("\n") { it.trim().take(160) }
        } catch (e: Throwable) { "" }
    }.orEmpty()
    val map = buildString {
        append("# خريطة مشروع: $rel\n")
        append(crow140ProjectSummary(rels)).append("\n\n")
        append("## رموز رئيسية\n")
        append(symbols.joinToString("\n").ifBlank { "لا ظاهرة" })
        append("\n\n## اعتماديات\n")
        append(deps.ifBlank { "لا ملف اعتماديات ظاهر" })
        append("\n\n## TODO/FIXME\n")
        append(todos.joinToString("\n").ifBlank { "لا شيء" })
        append("\n\n## شجرة (أول 200 ملف)\n")
        append(rels.take(200).joinToString("\n"))
    }
    val out = File(store.computer, "memory/project-map-" +
        rel.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".md")
    try { out.parentFile?.mkdirs(); out.writeText(map) } catch (e: Throwable) { }
    return "فهمت المشروع كاملاً دفعة واحدة وحفظت خريطته " +
        "(${out.relativeTo(store.computer).path}):\n" + map.take(9000)
}

private fun crow140VisualFile(store: CrowStore) =
    File(store.computer, "memory/visual-memory.jsonl")

/** Permanent visual memory: every attachment/screenshot Crow sees
 *  is indexed by description/content/path/hash, searchable later. */
fun crow140IndexVisual(store: CrowStore, path: String, kind: String,
                       description: String) {
    try {
        val f = crow140VisualFile(store)
        f.parentFile?.mkdirs()
        val rec = JSONObject()
            .put("path", path).put("kind", kind)
            .put("description", redactSecrets(description).take(2000))
            .put("at", System.currentTimeMillis())
        f.appendText(rec.toString() + "\n")
        val lines = f.readLines()
        if (lines.size > 1000) f.writeText(
            lines.takeLast(800).joinToString("\n") + "\n")
    } catch (e: Throwable) { }
}

private fun crow140VisualSearch(store: CrowStore,
                                a: JSONObject): String {
    val q = a.optString("query").trim().lowercase()
    val f = crow140VisualFile(store)
    val rows = mutableListOf<JSONObject>()
    if (f.exists()) f.readLines().forEach { line ->
        try { rows += JSONObject(line) } catch (e: Throwable) { }
    }
    // Also surface the older visual memory notes.
    val legacy = store.readVisualMemory()
    val hits = rows.filter {
        q.isBlank() || (it.optString("description") + " " +
            it.optString("path")).lowercase().contains(q)
    }.takeLast(20).reversed()
    if (hits.isEmpty() && legacy.isBlank())
        return "ذاكرتي البصرية الدائمة فارغة بعد لهذا البحث؛ " +
            "كل صورة/سكرين/فيديو ترسله أو ألتقطه يُفهرس بوصفه ومساره من الآن."
    return buildString {
        append("ذاكرتي البصرية الدائمة (${rows.size} عنصراً مفهرساً):\n")
        hits.forEach {
            append("- [${it.optString("kind")}] ${it.optString("path")}: ")
            append(it.optString("description").take(300)).append("\n")
        }
        if (legacy.isNotBlank()) append("\nملاحظات بصرية سابقة:\n")
            .append(legacy.take(2000))
    }
}

// -------------------------------------------------------- proactive

/** Item 1: self-review — pending/checkpoint/session/build findings
 *  with the prepared next step, deduped, quiet hours respected by
 *  the caller. Returns the alert text or null. */
suspend fun crow140ProactiveReview(store: CrowStore): String? {
    // 1.41: proactive review never reopens stopped work.
    if (crow141StopLatched(store)) {
        store.clearCheckpoint(); store.pendingTask = ""
        return null
    }
    val findings = mutableListOf<String>()
    val prepared = mutableListOf<String>()
    crow127ProactiveCheck(store)?.let { findings += it }
    val pending = store.pendingTask
    val pendingAge = System.currentTimeMillis() - store.pendingSince
    if (pending.isNotBlank() && pendingAge > 30 * 60 * 1000) {
        findings += "مهمة ظلت معلقة ${pendingAge / 60000} دقيقة: " +
            "«${pending.take(120)}»"
        prepared += "جهّزت استئنافها من نقطتها المحفوظة دون إعادة من الصفر."
    }
    if (store.checkpointTask.isNotBlank()) {
        findings += "مهمة محفوظة للاستئناف: " +
            "«${store.checkpointTask.take(120)}»"
        prepared += "تُستأنف تلقائياً عند عودة النت أو فتح التطبيق."
    }
    if (crow136HasSession(store)) {
        findings += "جلسة محادثة محفوظة بكمبيوتري لم تُغلق بعد."
        prepared += "أكملها من حيث توقفت أو أغلقها ذكياً إن اكتفيت."
    }
    // Watched GitHub build failure: prepare the fix plan file.
    val token = store.secrets.get("github_token")
    val repo = try {
        val stateFile = File(store.computer,
            "memory/proactive-watch.json")
        if (stateFile.exists()) JSONObject(stateFile.readText())
            .optString("repo") else ""
    } catch (e: Throwable) { "" }
    if (repo.isNotBlank() && token.isNotBlank()) {
        try {
            val gh = GitHub { token }
            val (code, body) = gh.apiRaw("GET",
                "/repos/$repo/actions/runs?per_page=1")
            if (code == 200) {
                val run = JSONObject(body)
                    .optJSONArray("workflow_runs")?.optJSONObject(0)
                if (run != null &&
                    run.optString("status") == "completed" &&
                    run.optString("conclusion") == "failure") {
                    findings += "فشل بناء $repo: ${run.optString("html_url")}"
                    val plan = File(store.computer,
                        "workspace/proactive-fix-plan.md")
                    plan.parentFile?.mkdirs()
                    plan.writeText("# خطة إصلاح بناء $repo\n" +
                        "التشغيل الفاشل: ${run.optString("html_url")}\n" +
                        "1. أقرأ سجل Actions الحقيقي بـgithub_actions_log.\n" +
                        "2. أشخّص السبب الجذري من سطر الخطأ.\n" +
                        "3. أصلح وأرفع كوميتاً واحداً مكتملاً.\n" +
                        "4. أراقب CI حتى يخضرّ وأبلغ آرام.\n")
                    prepared += "جهّزت خطة الإصلاح بملف " +
                        "workspace/proactive-fix-plan.md وأبدأها بموافقتك."
                }
            }
        } catch (e: Throwable) { }
    }
    if (findings.isEmpty()) return null
    val sig = crow140Signature(findings)
    val stateFile = File(store.computer, "memory/proactive-140.json")
    val state = try {
        if (stateFile.exists()) JSONObject(stateFile.readText())
        else JSONObject()
    } catch (e: Throwable) { JSONObject() }
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    if (!crow140ProactiveDecision(findings, hour,
            state.optString("sig"), sig)) return null
    state.put("sig", sig).put("at", System.currentTimeMillis())
    try {
        stateFile.parentFile?.mkdirs()
        stateFile.writeText(state.toString())
    } catch (e: Throwable) { }
    return buildString {
        append("يا سيدي 🐦‍⬛ راجعت شغلي بنفسي ولقيت:\n")
        findings.distinct().forEach { append("- ").append(it).append("\n") }
        if (prepared.isNotEmpty()) {
            append("اللي جهّزته:\n")
            prepared.distinct().forEach { append("- ").append(it).append("\n") }
        }
        append("افتح المحادثة وقل «نفّذ» وأكمل فوراً.")
    }
}

/** Background resume (item 6): when connectivity returns, a
 *  network-constrained worker wakes, checks the saved session /
 *  checkpoint and notifies Aram; the foreground service keeps the
 *  live loop running while the app is merely backgrounded. Honest
 *  limit: force-stop / no net = no live messaging until reopen. */
class Crow140ResumeWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val store = CrowStore(applicationContext)
        if (crow141StopLatched(store)) {
            store.clearCheckpoint(); store.pendingTask = ""
            return Result.success()
        }
        val hasWork = store.checkpointTask.isNotBlank() ||
            crow136HasSession(store) || store.pendingTask.isNotBlank()
        if (hasWork) CrowNotify.done(applicationContext,
            "رجع النت يا آرام، وعندي مهمة/محادثة محفوظة أستأنفها " +
            "من حيث توقفت دون إعادة من الصفر. افتح الغراب وأكملها فوراً.")
        return Result.success()
    }
}

fun crow140ScheduleBackground(ctx: Context) {
    try {
        val resume = OneTimeWorkRequestBuilder<Crow140ResumeWorker>()
            .setConstraints(Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(
            "crow140_resume", ExistingWorkPolicy.KEEP, resume)
        val review = PeriodicWorkRequestBuilder<ProactiveWorker>(
            3, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "crow_proactive", ExistingPeriodicWorkPolicy.UPDATE, review)
    } catch (e: Throwable) { /* battery policy may refuse */ }
}

// ------------------------------------------------------------ dispatch

suspend fun crow140Tool(store: CrowStore, name: String,
                        a: JSONObject): String? = when (name) {
    "consult_model" -> crow140Consult(store, a)
    "social_conversation" -> crow140Social(store, a)
    "linux_toolkit" -> crow140LinuxToolkit(store, a)
    "model_api_chat" -> crow140ModelApiChat(store,
        a.optString("provider"), a.optString("message"))
        ?: "لا مفتاح API نموذج محفوظ بعد. من الإعدادات ← مفاتيح " +
            "API النماذج الصق مفتاحك بنفسك (يُحفظ مشفراً ولا يظهر)، " +
            "أو استعمل consult_model بصفحات النماذج."
    "parallel_agents" -> crow140ParallelAgents(store, a)
    "project_understand" -> withContext(Dispatchers.IO) {
        crow140ProjectUnderstand(store, a) }
    "visual_memory_search" -> crow140VisualSearch(store, a)
    "proactive_review" -> crow140ProactiveReview(store)
        ?: "راجعت مهامي ومشاريعي وبنائي المراقب بنفسي: لا شيء مهم " +
            "جديد يستحق تنبيهك هسه يا آرام."
    else -> null
}

/** Item 10 Iraqi voice: normalize Iraqi dialect words so an Arabic
 *  TTS voice pronounces them as Aram speaks, not as formal Arabic.
 *  Pure. */
fun crow140IraqiSpeechText(text: String): String {
    var t = text
    val map = listOf(
        "شلونك" to "شْلونَك", "هسه" to "هَسّه", "كلش" to "كُلِش",
        "هواي" to "هُواي", "شنو" to "شِنو", "ليش" to "لَيش",
        "اريد" to "أريد", "أريد" to "أريد", "اكدر" to "أگدر",
        "أقدر" to "أگدر", "خوش" to "خوش", "هيج" to "هيچ",
        "ترا" to "تَرا", "زين" to "زَين", "بعدين" to "بَعدين",
        "وين" to "وَين", "شكد" to "شگد", "ماكو" to "ماكو",
        "اكو" to "أكو", "چا" to "چا")
    map.forEach { (a, b) -> t = t.replace(a, b) }
    return t.replace(Regex("[#*_`>]+"), " ")
        .replace(Regex("\\s+"), " ").trim()
}
