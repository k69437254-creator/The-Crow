package com.thecrow.app

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 1.34 core (items 4+5+6+8+9) — one linkable unit, no existing file touched.
 *
 * 4. New agent email/password sent by Aram in chat are detected, written to
 *    the encrypted settings (SecretStore keys agent_email/agent_email_pass,
 *    same keys Settings/site_login/Gmail already read) and become the
 *    originals. Values never appear in the confirmation, logs or memory:
 *    the caller replaces the raw message with [Crow134CredentialResult.sanitizedText]
 *    BEFORE persisting it, and [crow134ScrubCredentialFromMemory] removes
 *    exact copies already saved.
 * 5. Any link Aram sends is detected and actually opened/browsed: live
 *    browser first (CrowBrowser, visible in the popup), then WebTools.fetch,
 *    then the headless browser; the real page text is injected as context
 *    for an Iraqi summary, or an honest barrier reason is returned.
 * 6. Deep search + deep thinking auto-activate only when the task deserves
 *    it (classifier): real deepSearchWithTor runs, planning/critique context
 *    is injected, and the header indicator shows «الغراب يبحث…» via the
 *    existing CrowTaskState/onEvent path.
 * 8. Tool failure / unsupported claim: a permanent rule is recorded (existing
 *    error_rules store + lessons.md + own failure log), retrieved later by
 *    crow127ContextFor, and the loop is instructed to retry a DIFFERENT way
 *    before reporting failure. Pure classifiers are unit-testable.
 * 9. A task left pending (open task / checkpoint / pendingTask) is watched
 *    by a periodic WorkManager worker even outside the app: notification +
 *    chat message, quiet 23:00–08:00, shared daily cap, per-task dedupe.
 *
 * Honest limits: the worker notifies, it does not run the brain in the
 * background (auto-resume on app open already exists). A password with
 * spaces is only captured when quoted after its label. Pages behind
 * login/CAPTCHA/paywall are reported, never bypassed.
 */

fun crow134CorePromptNote(): String = """
قواعد 1.34 الملزمة:
- إيميلك وباسوردك: إن أرسل آرام إيميلاً/باسورداً جديدين لك بالمحادثة فالتطبيق نفسه يحدّث إعداداتك المشفرة ويصير الجديد هو الأصلي فوراً، وتأكيدك له بلا أي قيمة أبداً: لا تكرر الإيميل ولا الباسورد ولا تلمّح لهما بمحادثة أو سجل أو ذاكرة، ولا تطلبهما بالمحادثة أصلاً (الإعدادات أو رسالته هو). site_login وGmail يستعملان الجديد تلقائياً من الإعدادات المشفرة؛ لا تقل إن بياناتك غير موجودة قبل account_status.
- أي رابط يرسله آرام: افتحه وتصفحه فعلياً بمتصفحك الحي/أدوات الجلب واقرأ صفحته الحقيقية ثم لخّصها بعراقي واذكر مصدرها، وأجب عن سؤاله منها إن سأل. إن تعذّر (تسجيل دخول/CAPTCHA/حاجز/رابط داخلي/مهلة) قل السبب الحقيقي كما هو ولا تدّعِ أنك قرأته ولا تتجاوز حاجزاً؛ تسجيل الدخول بحسابك المشفر بـsite_login أو يعرض لآرام عند CAPTCHA/2FA.
- البحث العميق والتفكير العميق يشتغلان تلقائياً عند المهام المستحقة فقط (مقارنة/قرار/معلومة حديثة/بحث/مهمة معقدة): عندها ابحث بعدة صياغات، افتح أقوى المصادر، قارن وانتقد الادعاءات، واذكر مصادرك بروابطها، وأعلن لآرام أنك فعّلتهما. الكلام العادي والسوالف والطلبات البسيطة تبقى طبيعية خفيفة بلا بحث ولا تقارير.
- التعلم من الخطأ وتصحيح ذاتي: إن فشلت أداة أو ادعيت بلا دليل، سجّل قاعدة دائمة بـerror_rules ودرساً بذاكرتك، وجرّب طريقة مختلفة فعلاً قبل أن تبلّغ آرام بالفشل، ولا تكرر نفس الاستدعاء بنفس المدخلات. راجع قواعد أخطائك ذات الصلة قبل مهام مشابهة وطبّقها.
- مهمة معلقة لم تُنفّذ: لا تنساها ولا تسكت عنها؛ تُراقب دورياً حتى خارج التطبيق ويُبلَّغ آرام إشعاراً ورسالة بحدود سكون 23:00–08:00 وبلا إزعاج، وتستأنفها عند فتح التطبيق/عودة النت من حيث توقفت.
""".trimIndent()

// =====================================================================
// 4) New agent email/password from chat -> encrypted settings, no reveal
// =====================================================================

/**
 * Result of a credential update. Carries NO secret values: only which
 * fields changed, the value-free confirmation to show Aram, and the
 * sanitized replacement for his raw message (persist THIS, never the raw).
 */
data class Crow134CredentialResult(
    val confirmation: String,
    val sanitizedText: String,
    val emailUpdated: Boolean,
    val passwordUpdated: Boolean,
    val emailChanged: Boolean,
    val passwordChanged: Boolean,
    val needsValue: Boolean = false
)

private val C134_EMAIL_RE =
    Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")

/** Labelled password: «الباسورد: x» / «كلمة السر هي "x y"» / password=x. */
private val C134_PASS_LABEL_RE = Regex(
    """(?i)(?:الباسورد|باسوردك|باسورد|كلمة\s*السر|كلمة\s*سرك|كلمه\s*السر|password|passwd|pass)\s*(?:الجديد|الجديده|الجديدة)?\s*(?:هو|هي|:|=|—|-)?\s*(?:"([^"]{4,128})"|'([^']{4,128})'|(\S{4,128}))"""
)

/** Intent: the credentials are Crow's own / an update for him. Normalized. */
private val C134_CRED_INTENT = listOf(
    "ايميلك", "بريدك", "حسابك", "باسوردك", "كلمه سرك", "بياناتك",
    "ايميل الغراب", "بريد الغراب", "حساب الغراب", "باسورد الغراب",
    "هذا لك", "هذا الك", "هذا إلك", "خاصك", "الخاص بيك", "الخاص بك",
    "غير ايميل", "غيّر ايميل", "بدل ايميل", "بدّل ايميل",
    "حدث ايميل", "حدّث ايميل", "غير الباسورد", "بدل الباسورد",
    "حدث الباسورد", "غير كلمه السر", "بدل كلمه السر",
    "ايميل جديد", "بريد جديد", "باسورد جديد", "كلمه سر جديده",
    "حساب جديد", "بيانات جديده", "your email", "your password",
    "your new email", "your new password", "new email for you",
    "new password for you"
)

/** Not an update: question about it, login with it, or a third party's. */
private fun c134CredExcluded(norm: String): Boolean {
    val question = listOf(
        "شنو ايميلك", "شنو باسوردك", "ما هو ايميلك", "ايميلك شنو",
        "باسوردك شنو", "تذكر ايميلك", "what is your email",
        "what is your password"
    ).any { norm.contains(it) }
    val loginWith = listOf(
        "سجل دخول بهذا", "سجل دخول بهاي", "ادخل بهذا الايميل",
        "سجل بهذا الايميل", "login with this", "sign in with this"
    ).any { norm.contains(it) }
    val thirdParty = listOf(
        "ايميل صديقي", "ايميل اخوي", "ايميل أخوي", "ايميل فلان",
        "حساب صديقي", "باسورد صديقي", "ايميل الزبون", "ايميل العميل"
    ).any { norm.contains(it) }
    return question || loginWith || thirdParty
}

private fun c134CleanPassword(raw: String): String =
    raw.trim().trim('"', '\'', '«', '»', '(', ')', '[', ']', '،', ',', '؛', ';', '.')

/** Pure parse (testable): email/password found in [text], values stay local. */
internal fun crow134ParseCredentials(text: String): Pair<String?, String?> {
    val email = C134_EMAIL_RE.find(text)?.value?.trim()?.trimEnd('.', '،', ')')
    val m = C134_PASS_LABEL_RE.find(text)
    var pass = m?.let {
        c134CleanPassword(
            it.groupValues[1].ifBlank { it.groupValues[2] }
                .ifBlank { it.groupValues[3] }
        )
    }?.takeIf { it.length in 4..128 && it != email }
    // Bare hand-over: the whole message is just «email password» (2 tokens).
    if (pass == null && email != null) {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.size == 2) {
            val other = tokens.firstOrNull { it != email }
            if (other != null && other.length in 4..128 && !other.contains('@'))
                pass = c134CleanPassword(other)
        }
    }
    return email to pass
}

/** Explicit update verb for Crow's credentials, values not yet sent. */
fun crow134HasCredentialIntent(text: String): Boolean {
    val norm = crow127NormalizeArabic(text)
    if (c134CredExcluded(norm)) return false
    return listOf(
        "غير ايميلك", "بدل ايميلك", "حدث ايميلك", "غير باسوردك",
        "بدل باسوردك", "حدث باسوردك", "غير بياناتك", "بدل بياناتك",
        "حدث بياناتك", "اغير ايميلك", "ابدل باسوردك", "تحديث ايميلك",
        "تحديث بياناتك", "غير ايميل الغراب", "بدل باسورد الغراب"
    ).any { norm.contains(crow127NormalizeArabic(it)) }
}

/** True when [text] is Aram handing Crow new credentials (pure, testable). */
fun crow134IsCredentialUpdate(text: String): Boolean {
    val (email, pass) = crow134ParseCredentials(text)
    if (email == null && pass == null) return crow134HasCredentialIntent(text)
    val norm = crow127NormalizeArabic(text)
    if (c134CredExcluded(norm)) return false
    if (C134_CRED_INTENT.any { norm.contains(crow127NormalizeArabic(it)) })
        return true
    // Bare «email password» with nothing else is a hand-over, not chat.
    val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return email != null && pass != null && tokens.size <= 3 &&
        text.trim().length <= 140
}

/** Sanitized replacement for the raw message: placeholders, never values. */
fun crow134SanitizeCredentialMessage(text: String): String {
    val (email, pass) = crow134ParseCredentials(text)
    var out = text
    if (pass != null && pass.isNotBlank())
        out = out.replace(pass, "[باسورد الغراب محفوظ مشفراً]")
    if (email != null && email.isNotBlank())
        out = out.replace(email, "[إيميل الغراب محفوظ مشفراً]")
    out = crow127Sanitize(redactSecrets(out))
    return out.ifBlank { "[بيانات الغراب الجديدة محفوظة مشفرة]" }
}

/**
 * Item 4 entry point. Returns null when [userText] is not a credential
 * hand-over. Otherwise writes the new value(s) to the encrypted settings
 * (agent_email / agent_email_pass — the keys Settings, site_login and
 * Gmail already read, so the new one becomes the original everywhere),
 * verifies by read-back internally, scrubs exact copies from saved
 * chat/memory, and returns a value-free confirmation + sanitized text.
 * The caller MUST persist [Crow134CredentialResult.sanitizedText] instead
 * of the raw message and show the confirmation; the raw text must not
 * reach history, pending/checkpoint, LiveWork or the model.
 */
fun crow134ApplyCredentialUpdate(
    store: CrowStore, userText: String
): Crow134CredentialResult? {
    if (!crow134IsCredentialUpdate(userText)) return null
    val (email, pass) = crow134ParseCredentials(userText)
    val sanitized = crow134SanitizeCredentialMessage(userText)
    if (email == null && pass == null) {
        return Crow134CredentialResult(
            confirmation = "تمام يا آرام، فهمت أنك تريد تحديث بياناتي. " +
                "دزّ لي الإيميل الجديد والباسورد الجديد وأحدّث إعداداتي " +
                "المشفرة بنفسي فوراً، وما راح أعيد كتابتهما بالمحادثة أبداً.",
            sanitizedText = sanitized,
            emailUpdated = false, passwordUpdated = false,
            emailChanged = false, passwordChanged = false,
            needsValue = true
        )
    }
    val oldEmail = store.secrets.get("agent_email")
    val oldPass = store.secrets.get("agent_email_pass")
    val emailChanged = email != null &&
        !email.equals(oldEmail, ignoreCase = true)
    val passChanged = pass != null && pass != oldPass
    try {
        if (email != null) store.secrets.put("agent_email", email.trim())
        if (pass != null) store.secrets.put("agent_email_pass", pass)
    } catch (e: Throwable) {
        return Crow134CredentialResult(
            confirmation = "حاولت أحدّث بياناتي المشفرة يا آرام بس تعذّر " +
                "الحفظ (${e.javaClass.simpleName})، فما غيّرت شيئاً. " +
                "جرّب تدزّها مرة ثانية أو حدّثها من الإعدادات ← إيميل الغراب الخاص.",
            sanitizedText = sanitized,
            emailUpdated = false, passwordUpdated = false,
            emailChanged = false, passwordChanged = false
        )
    }
    // Internal read-back verification only; values never leave this scope.
    val emailOk = email == null ||
        store.secrets.get("agent_email").equals(email.trim(), ignoreCase = true)
    val passOk = pass == null || store.secrets.get("agent_email_pass") == pass
    // Remove exact copies that may already sit in saved chat/memory.
    crow134ScrubCredentialFromMemory(store)
    val what = when {
        email != null && pass != null -> "إيميلي وباسوردي الجديدين"
        email != null -> "إيميلي الجديد"
        else -> "باسوردي الجديد"
    }
    val sameNote = if (!emailChanged && !passChanged)
        " وهي نفس المحفوظة عندي أصلاً، فبقيت كما هي." else ""
    val gmailNote = if (emailChanged && store.secrets.has("gmail_app_password"))
        " تنبيه: كلمة سر تطبيق Gmail المحفوظة كانت للحساب السابق، " +
            "فقد يرفضها Gmail مع الإيميل الجديد؛ حدّثها من الإعدادات " +
            "إن احتجت قراءة بريدي بـIMAP."
    else ""
    val missingNote = when {
        email != null && pass == null && !store.secrets.has("agent_email_pass") ->
            " الباسورد بعده ناقص عندي؛ دزّه لي أو ضيفه من الإعدادات حتى أكمل."
        pass != null && email == null && !store.secrets.has("agent_email") ->
            " الإيميل بعده ناقص عندي؛ دزّه لي أو ضيفه من الإعدادات حتى أكمل."
        else -> ""
    }
    val confirmation = if (emailOk && passOk)
        "تم يا آرام 🐦‍⬛ حدّثت إعداداتي المشفرة بنفسي وصار $what هو " +
            "الأصلي عندي من هسه، ويستعمله تسجيل دخولي وGmail تلقائياً. " +
            "ما كتبت القيم هنا ولا بسجلاتي ولا بذاكرتي، ونقّيت رسالتك " +
            "من المحادثة.$sameNote$missingNote$gmailNote"
    else
        "حفظت $what يا آرام بس التحقق الداخلي ما طابق تماماً؛ " +
            "راجع الإعدادات ← إيميل الغراب الخاص وتأكد بنفسك، " +
            "وما راح أعرض أي قيمة هنا."
    return Crow134CredentialResult(
        confirmation = confirmation,
        sanitizedText = sanitized,
        emailUpdated = email != null && emailOk,
        passwordUpdated = pass != null && passOk,
        emailChanged = emailChanged,
        passwordChanged = passChanged
    )
}

/**
 * Remove exact copies of the CURRENT agent password (everywhere) and email
 * (in messages that also carried the password) from saved chat + permanent
 * conversation memory. Returns how many messages were scrubbed. Values are
 * read from encrypted settings and never returned or logged.
 */
fun crow134ScrubCredentialFromMemory(store: CrowStore): Int {
    var scrubbed = 0
    try {
        val pass = store.secrets.get("agent_email_pass")
        val email = store.secrets.get("agent_email")
        if (pass.isBlank() && email.isBlank()) return 0
        fun scrub(t: String): String {
            var out = t
            val hadPass = pass.isNotBlank() && out.contains(pass)
            if (hadPass) out = out.replace(pass, "[باسورد الغراب محفوظ مشفراً]")
            if (hadPass && email.isNotBlank() && out.contains(email))
                out = out.replace(email, "[إيميل الغراب محفوظ مشفراً]")
            return out
        }
        val chat = store.loadChat()
        val fixed = chat.map { m ->
            val s = scrub(m.text)
            if (s != m.text) { scrubbed++; m.copy(text = s) } else m
        }
        if (scrubbed > 0) store.saveChat(fixed)
        val archive = store.conversationMemoryFile
        if (archive.exists()) {
            val lines = archive.readLines()
            val fixedLines = lines.map { line ->
                try {
                    val o = JSONObject(line)
                    val s = scrub(o.optString("text"))
                    if (s != o.optString("text")) {
                        scrubbed++; o.put("text", s).toString()
                    } else line
                } catch (e: Throwable) { line }
            }
            if (fixedLines != lines)
                archive.writeText(fixedLines.joinToString("\n") + "\n")
        }
    } catch (e: Throwable) { /* scrubbing must never crash the chat */ }
    return scrubbed
}

// =====================================================================
// 5) Any link Aram sends: detect, open/browse for real, summarize
// =====================================================================

enum class Crow134LinkIntent {
    OPEN_BROWSE, READ_SUMMARIZE, DOWNLOAD, LOGIN,
    DEFER_EXISTING, GENERIC
}

data class Crow134LinkRequest(
    val urls: List<String>,
    val intent: Crow134LinkIntent,
    /** Existing specialised path that already owns this link, if any. */
    val deferReason: String = ""
)

private val C134_URL_RE = Regex("""https?://[^\s<>"']+""")
private val C134_WWW_RE = Regex("""(?i)\bwww\.[A-Za-z0-9.\-]+\.[A-Za-z]{2,}(?:/[^\s<>"']*)?""")
private val C134_BARE_RE = Regex(
    """(?i)\b(?:[A-Za-z0-9\-]+\.)+(?:com|net|org|io|dev|app|me|info|xyz|site|online|co|tv|gg|ai)(?:/[^\s<>"']*)?"""
)
private val C134_FILE_EXT = setOf(
    "apk", "kt", "java", "json", "xml", "gradle", "properties", "md",
    "txt", "png", "jpg", "jpeg", "mp4", "mp3", "zip", "pdf", "py", "js"
)

/** All real links in [text] (scheme, www., bare domain), deduped, capped. */
fun crow134ExtractUrls(text: String): List<String> {
    fun clean(u: String) = u.trim().trimEnd(
        '.', '،', ',', ')', ']', '}', '»', '"', '\'', '؛', ';', ':', '!', '?', '؟'
    )
    val out = LinkedHashSet<String>()
    C134_URL_RE.findAll(text).forEach { out += clean(it.value) }
    C134_WWW_RE.findAll(text).forEach { out += "https://" + clean(it.value) }
    // Bare domains only when the token is not an email or a file name.
    text.split(Regex("\\s+")).forEach { tok ->
        val t = clean(tok.trim('(', '[', '«', '"', '\''))
        if (t.contains('@') || t.contains("://")) return@forEach
        val m = C134_BARE_RE.matchEntire(t) ?: return@forEach
        val ext = t.substringAfterLast('.', "").substringBefore('/')
            .lowercase()
        if (ext in C134_FILE_EXT) return@forEach
        out += "https://" + m.value
    }
    return out.filter { it.length in 10..2048 }.take(5)
}

/** Link + intent classification (pure, testable). */
fun crow134LinkRequest(text: String): Crow134LinkRequest? {
    val urls = crow134ExtractUrls(text)
    if (urls.isEmpty()) return null
    val norm = crow127NormalizeArabic(text)
    val first = urls.first().lowercase()
    // Specialised existing paths keep owning their links (no double work):
    // skill install, YouTube play/download, social fetch, onion via Tor.
    when {
        isSkillInstallRequest(text) -> return Crow134LinkRequest(
            urls, Crow134LinkIntent.DEFER_EXISTING,
            "تثبيت مهارة GitHub بمساره الحالي")
        first.contains(".onion") -> return Crow134LinkRequest(
            urls, Crow134LinkIntent.DEFER_EXISTING,
            "رابط onion بمسار Tor الحالي")
        listOf("youtube.com", "youtu.be").any { first.contains(it) } ->
            return Crow134LinkRequest(
                urls, Crow134LinkIntent.DEFER_EXISTING,
                "يوتيوب بمساره الحالي (تشغيل/تنزيل)")
        listOf("instagram.com", "facebook.com", "fb.watch", "tiktok.com",
            "twitter.com", "x.com/", "t.me/").any { first.contains(it) } &&
            listOf("نزّل", "نزل", "حمّل", "حمل", "download")
                .any { norm.contains(crow127NormalizeArabic(it)) } ->
            return Crow134LinkRequest(
                urls, Crow134LinkIntent.DEFER_EXISTING,
                "تنزيل سوشيال بمساره الحالي")
    }
    val intent = when {
        isLoginRequest(text) -> Crow134LinkIntent.LOGIN
        listOf("نزّل", "نزل", "حمّل", "حمل", "download", "تنزيل")
            .any { norm.contains(crow127NormalizeArabic(it)) } ->
            Crow134LinkIntent.DOWNLOAD
        listOf("افتح", "تصفح", "ادخل", "روح", "open", "browse", "visit")
            .any { norm.contains(crow127NormalizeArabic(it)) } ->
            Crow134LinkIntent.OPEN_BROWSE
        listOf("اقرأ", "اقرا", "لخص", "لخّص", "شنو هذا", "شنو هاي",
            "حلل", "حلّل", "اشرح", "read", "summarize", "summary")
            .any { norm.contains(crow127NormalizeArabic(it)) } ->
            Crow134LinkIntent.READ_SUMMARIZE
        else -> Crow134LinkIntent.GENERIC
    }
    return Crow134LinkRequest(urls, intent)
}

private fun c134BarrierOf(text: String): String? {
    val t = text.lowercase()
    return when {
        listOf("captcha", "verify you are human", "are you a robot",
            "تحقق أنك إنسان", "تحقق انك انسان").any { t.contains(it) } ->
            "الصفحة تطلب CAPTCHA/تحقق إنسان"
        listOf("sign in to continue", "log in to continue",
            "سجل دخولك للمتابعة", "تسجيل الدخول مطلوب").any { t.contains(it) } ->
            "الصفحة محمية بتسجيل دخول"
        listOf("subscribe to read", "paywall", "اشترك للقراءة")
            .any { t.contains(it) } -> "المحتوى خلف حاجز مدفوع"
        else -> null
    }
}

data class Crow134BrowseResult(
    val url: String,
    val ok: Boolean,
    /** Real page text (title first) when ok; honest reason when not. */
    val text: String,
    val via: String
)

/**
 * Actually open/browse [url]: live browser first (visible to Aram in the
 * popup, real DOM text), then WebTools.fetch, then headless browser.
 * Private/internal hosts are refused; login/CAPTCHA/paywall barriers are
 * reported honestly and never bypassed.
 */
suspend fun crow134BrowseLink(
    store: CrowStore, url: String, onEvent: (String) -> Unit = {}
): Crow134BrowseResult {
    val host = try { URL(url).host } catch (e: Throwable) { "" }
    if (host.isBlank() || !(url.startsWith("http://") ||
            url.startsWith("https://")))
        return Crow134BrowseResult(url, false,
            "الرابط غير صالح أو بلا نطاق واضح، فما فتحته.", "none")
    if (withContext(Dispatchers.IO) { isPrivateHost(host) })
        return Crow134BrowseResult(url, false,
            "هذا عنوان داخلي/خاص ($host) ومحظور تصفحه من عندي؛ " +
                "أرسل رابطاً عاماً وأفتحه فوراً.", "none")
    onEvent("reading")
    val attempts = mutableListOf<String>()
    // 1) Live browser: Aram sees the real page in the top popup.
    try {
        CrowPresence.show("browser", byAgentUse = true)
        val opened = CrowBrowser.open(store.appContext, url)
        val pageText = if (opened) CrowBrowser.extractText() else ""
        val barrier = c134BarrierOf(pageText)
        when {
            opened && barrier != null -> return Crow134BrowseResult(
                url, false,
                "فتحت الرابط فعلياً بمتصفحي الحي بس $barrier، " +
                    "وما أتجاوز الحواجز. سجّل دخولك بنفسك بالنافذة " +
                    "أو قلّي «سجل دخول» وأدخل بحسابي المشفر إن أمكن.",
                "live-browser")
            opened && pageText.trim().length >= 120 ->
                return Crow134BrowseResult(url, true,
                    pageText.trim().take(9000), "live-browser")
            else -> attempts += "المتصفح الحي: " +
                (CrowBrowser.lastError.value.ifBlank {
                    if (opened) "صفحة شبه فارغة" else "ما اكتمل التحميل" })
        }
    } catch (e: Throwable) {
        attempts += "المتصفح الحي: ${e.javaClass.simpleName}"
    }
    // 2) Direct fetch (existing guarded path).
    try {
        val fetched = WebTools.fetch(url)
        val barrier = c134BarrierOf(fetched)
        when {
            barrier != null -> return Crow134BrowseResult(url, false,
                "جلبت الرابط فعلياً بس $barrier، وما أتجاوز الحواجز؛ " +
                    "افتحه بنافذة تسجيل الدخول وسجّل بنفسك إن لزم.",
                "web-fetch")
            fetched.startsWith("المصدر:") &&
                fetched.trim().length >= 160 ->
                return Crow134BrowseResult(url, true,
                    fetched.trim().take(9000), "web-fetch")
            else -> attempts += "الجلب المباشر: " +
                fetched.lineSequence().firstOrNull().orEmpty().take(120)
        }
    } catch (e: Throwable) {
        attempts += "الجلب المباشر: ${e.javaClass.simpleName}"
    }
    // 3) Headless browser (same session, does not steal the screen).
    try {
        val headless = CrowHeadless.run(store, "open", url, "", "")
        val barrier = c134BarrierOf(headless)
        if (barrier == null && headless.trim().length >= 200)
            return Crow134BrowseResult(url, true,
                headless.trim().take(9000), "headless-browser")
        attempts += "المتصفح الخفي: " +
            (barrier ?: "محتوى غير كافٍ للقراءة")
    } catch (e: Throwable) {
        attempts += "المتصفح الخفي: ${e.javaClass.simpleName}"
    }
    return Crow134BrowseResult(url, false,
        "حاولت فتح الرابط فعلياً بثلاث طرق وتعذّر: " +
            attempts.joinToString("؛ ") +
            ". ما أدّعي أني قرأته؛ جرّب رابطاً ثانياً أو افتحه بنفسك " +
            "ودزّ لي لقطة/نصه وأحلله فوراً.", "none")
}

/**
 * Context block for the agent loop when Aram sent link(s): browses up to
 * two links for real and returns their page text + summarise instruction,
 * or the honest failure reason. Null = no link, or an existing specialised
 * path owns it (skill/YouTube/social/onion), or a login intent that
 * the existing strict path handles.
 */
suspend fun crow134LinkContext(
    store: CrowStore, userText: String, onEvent: (String) -> Unit = {}
): String? {
    val req = crow134LinkRequest(userText) ?: return null
    // LOGIN keeps its existing strict path in Agent.run; a generic
    // DOWNLOAD link still gets browsed here so the page text (real
    // download target) reaches the model instead of a guess.
    if (req.intent == Crow134LinkIntent.DEFER_EXISTING ||
        req.intent == Crow134LinkIntent.LOGIN) return null
    val sb = StringBuilder()
    for (url in req.urls.take(2)) {
        val r = crow134BrowseLink(store, url, onEvent)
        if (r.ok) {
            sb.append("\n\n[رابط أرسله آرام وفتحته وتصفحته فعلياً عبر ")
                .append(r.via).append(" — محتوى الصفحة الحقيقي]\n")
                .append("المصدر: ").append(url).append("\n")
                .append(redactSecrets(r.text))
            LiveWork.log("تصفح رابط آرام فعلياً", url, "browser")
        } else {
            sb.append("\n\n[رابط أرسله آرام وحاولت فتحه فعلياً وتعذّر]\n")
                .append("المصدر: ").append(url).append("\n")
                .append(r.text)
            LiveWork.log("تعذّر تصفح رابط آرام", url, "browser")
        }
    }
    sb.append(
        "\nتعليمات الرابط: لخّص ما قرأته فعلاً بلهجة عراقية واذكر " +
            "المصدر برابطه داخل كلامك، وأجب عن سؤال آرام من الصفحة " +
            "إن سأل. إن تعذّر الفتح انقل السبب الحقيقي أعلاه كما هو " +
            "ولا تختلق محتوى الصفحة أبداً.")
    return sb.toString()
}

// =====================================================================
// 6) Deep search + deep thinking auto-activate when deserved
// =====================================================================

data class Crow134Depth(
    val worthy: Boolean,
    val score: Int,
    val reasons: List<String>,
    val deepSearch: Boolean,
    val deepThink: Boolean,
    val queries: List<String>
) {
    /** Short Iraqi label for the header/detail indicator. */
    val indicator: String get() = when {
        deepSearch && deepThink -> "بحث عميق + تفكير عميق"
        deepSearch -> "بحث عميق"
        deepThink -> "تفكير عميق"
        else -> ""
    }
    /** One-line announcement Aram sees in the reply (value-free, honest). */
    fun announcement(): String = if (!worthy) "" else
        "فعّلت $indicator تلقائياً لأن طلبك يستحق" +
            (if (reasons.isNotEmpty())
                " (${reasons.joinToString("، ")})" else "") + " 🐦‍⬛"
}

private fun c134Has(norm: String, vararg words: String): Boolean =
    words.any { norm.contains(crow127NormalizeArabic(it)) }

/**
 * Worthiness classifier (pure, testable): comparison / decision / current
 * information / research / complex multi-part / technical depth deserve
 * deep search+thinking; greetings, casual chat, media creation, login and
 * credential hand-overs never do.
 */
fun crow134ClassifyDepth(
    userText: String, hasAttachment: Boolean = false
): Crow134Depth {
    val text = userText.trim()
    val norm = crow127NormalizeArabic(text)
    fun none() = Crow134Depth(false, 0, emptyList(), false, false, emptyList())
    if (text.isBlank() || hasAttachment) return none()
    if (crow134IsCredentialUpdate(text) || isLoginRequest(text) ||
        mediaIntent(text) != null || crow134ExtractUrls(text).isNotEmpty() &&
        text.length <= 160) return none()
    val casual = c134Has(norm,
        "شلونك", "هلا", "مرحبا", "صباح الخير", "مساء الخير", "شكرا",
        "تسلم", "احبك", "ههه", "نكتة", "نكتة", "سولف", "اشتقت")
    if (casual && text.length <= 60) return none()

    var score = 0
    val reasons = mutableListOf<String>()
    var search = false
    var think = false
    if (isDeepSearchRequest(text) || c134Has(norm,
            "فكر بعمق", "تفكير عميق", "حلل بعمق", "حلّل بعمق",
            "ادرس الموضوع", "ابحث زين", "دقق", "تحقق من")) {
        score += 5; reasons += "طلب عمق صريح"; search = true; think = true
    }
    if (c134Has(norm, "قارن", "مقارنة", "الفرق بين", "افضل", "أفضل",
            "ايهما", "أيهما", " vs ", "مقابل")) {
        score += 3; reasons += "مقارنة"; search = true; think = true
    }
    if (c134Has(norm, "قرر", "اختر", "تنصح", "نصيحتك", "رأيك", "رايك",
            "شنو اسوي", "شنو أسوي", "يستاهل", "اشتري لو")) {
        score += 3; reasons += "قرار"; think = true
    }
    if (c134Has(norm, "ابحث", "بحث عن", "دور على", "فتش", "معلومات عن",
            "اخبار", "أخبار", "سعر", "نتيجة", "ترتيب", "احدث", "أحدث")) {
        // Changing facts (news/price/result/standings) always deserve
        // a verified search, never memory.
        score += 3; reasons += "معلومة حديثة/بحث"; search = true
    } else if (c134Has(norm, "اليوم", "هسه شنو", "اخر", "آخر",
            "متى", "موعد", "كم صار", "شكد صار")) {
        score += 2; reasons += "معلومة حديثة/بحث"; search = true
    }
    if (c134Has(norm, "ليش", "لماذا", "شلون يشتغل", "كيف يعمل",
            "اشرح بالتفصيل", "شرح مفصل", "حلل", "حلّل", "تحليل")) {
        score += 2; reasons += "شرح/تحليل عميق"; think = true
    }
    if (c134Has(norm, "ابنِ تطبيق", "ابني تطبيق", "اصنع تطبيق",
            "اصلح خطأ", "أصلح خطأ", "خطأ بناء", "مشروع كامل",
            "خطة", "خطوات", "استراتيجية")) {
        score += 2; reasons += "مهمة تقنية/خطة"; think = true
    }
    val questions = text.count { it == '؟' || it == '?' }
    if (text.length > 220 || questions >= 2 ||
        Regex("""(?m)^\s*\d+[\.\)]""").findAll(text).count() >= 2) {
        score += 2; reasons += "طلب معقد متعدد الأجزاء"; think = true
    }
    val worthy = score >= 3
    if (!worthy) return Crow134Depth(false, score, reasons, false, false,
        emptyList())
    // A decision/comparison without fresh facts still thinks deep; search
    // joins when facts are needed or the score is high.
    if (score >= 5) search = true
    val query = text.replace(Regex("\\s+"), " ").take(200)
    return Crow134Depth(
        worthy = true, score = score, reasons = reasons.distinct(),
        deepSearch = search, deepThink = think || search,
        queries = if (search) crow127ResearchQueries(query) else emptyList()
    )
}

/**
 * Activates depth for real when deserved: header indicator via onEvent
 * («الغراب يبحث…») + LiveWork/CrowTaskState detail, an actual
 * deepSearchWithTor run whose verified multi-source results are injected,
 * and a planning/critique instruction block. Returns "" when not worthy
 * (casual chat stays light). Pair with [Crow134Depth.announcement] as a
 * reply prefix, like the existing Tor networkNote.
 */
suspend fun crow134DeepContext(
    store: CrowStore, userText: String, onEvent: (String) -> Unit = {}
): Pair<Crow134Depth, String> {
    val depth = crow134ClassifyDepth(userText)
    if (!depth.worthy) return depth to ""
    onEvent(if (depth.deepSearch) "searching" else "thinking")
    CrowTaskState.progress(
        store, if (depth.deepSearch) "searching" else "thinking",
        depth.indicator + ": " + userText.take(120))
    LiveWork.log("فعّل ${depth.indicator} تلقائياً",
        depth.reasons.joinToString("، "), "step")
    val sb = StringBuilder()
    sb.append("\n\n[عمق تلقائي 1.34: ").append(depth.indicator)
        .append(" لأن الطلب يستحق (")
        .append(depth.reasons.joinToString("، ")).append(")]")
    if (depth.deepThink) sb.append(
        "\nتفكير عميق ملزم: (1) افهم قصد آرام وحدّد الناتج القابل " +
            "للتحقق، (2) قسّم الطلب أسئلة فرعية وخطوات مرتبة، " +
            "(3) قارن البدائل بأدلة ومخاطر وكلفة، (4) انتقد ادعاءاتك " +
            "قبل التسليم ولا تدّعِ بلا مصدر/أداة، (5) اختم بخلاصة " +
            "واضحة وتوصية مبررة إن كان قراراً.")
    if (depth.deepSearch) {
        sb.append("\nصياغات بحث متقاطعة: ")
            .append(depth.queries.joinToString(" | "))
        val results = try {
            if (crow150TorAllowed(userText))
                deepSearchWithTor(store.appContext, depth.queries.first(),
                    store.secrets.get("github_token"))
            else ExtraNet.deepSearch(depth.queries.first(),
                store.secrets.get("github_token"), viaTor = false)
        } catch (e: Throwable) {
            "تعذّر البحث العميق التلقائي (${e.javaClass.simpleName})؛ " +
                "استعمل deep_search/web_search بنفسك الآن ولا تخمّن."
        }
        sb.append("\n[نتائج بحث عميق متعدد المصادر نفّذته فعلاً قبل الرد]\n")
            .append(redactSecrets(results).take(12000))
        sb.append(
            "\nتعليمات البحث: ابنِ جوابك على هذه المصادر، افتح أقواها " +
                "بـweb_fetch عند الحاجة، قارن بينها واذكر مصادرك " +
                "بروابطها، وميّز المؤكد من المحتمل، ولا تختلق رقماً " +
                "أو نتيجة غير موجودة فيها.")
    }
    return depth to sb.toString()
}

// =====================================================================
// 8) Learn from error + self-correct: permanent rule, different retry
// =====================================================================

enum class Crow134FailKind {
    NETWORK, AUTH, NOT_FOUND, RATE_LIMIT, PERMISSION, PARSE, EMPTY, UNKNOWN
}

data class Crow134Failure(
    val tool: String,
    val kind: Crow134FailKind,
    val summary: String
)

private val C134_FAIL_MARKERS = listOf(
    "تعذّر", "تعذر", "فشل", "فشلت", "خطأ:", "خطا:", "exception",
    "timed out", "timeout", "connection refused", "unknownhost",
    "unable to resolve", "ما لقيت", "لا نتائج", "غير موجود",
    "رفض", "ممنوع", "محظور", "غير صالح", "http 4", "http 5",
    "(http 4", "(http 5", "failed", "error:"
)

/** Failure classifier for a tool result (pure, testable); null = success. */
fun crow134ClassifyToolFailure(tool: String, result: String): Crow134Failure? {
    val r = result.trim()
    if (r.isBlank()) return Crow134Failure(tool, Crow134FailKind.EMPTY,
        "نتيجة فارغة من $tool")
    val low = r.lowercase()
    val head = low.take(400)
    val failed = C134_FAIL_MARKERS.any { head.contains(it) } ||
        Regex("""(?i)\bhttp\s*(40[0-9]|41[0-9]|42[0-9]|429|5\d\d)\b""")
            .containsMatchIn(head)
    if (!failed) return null
    // Success reports that merely mention an old error are not failures.
    if (listOf("نجح", "تم بنجاح", "اكتمل", "success", "✓")
            .any { head.contains(it) } &&
        !head.startsWith("تعذ") && !head.startsWith("فشل")) return null
    val kind = when {
        listOf("401", "403", "unauthorized", "forbidden", "تسجيل دخول",
            "كلمة السر", "token", "صلاحية").any { low.contains(it) } &&
            !low.contains("404") -> Crow134FailKind.AUTH
        listOf("404", "not found", "غير موجود", "ما لقيت", "لا نتائج")
            .any { low.contains(it) } -> Crow134FailKind.NOT_FOUND
        listOf("429", "rate limit", "حد المعدل", "too many")
            .any { low.contains(it) } -> Crow134FailKind.RATE_LIMIT
        listOf("timeout", "timed out", "unknownhost", "connection",
            "unable to resolve", "انقطع", "شبكة").any { low.contains(it) } ->
            Crow134FailKind.NETWORK
        listOf("موافقة", "إذن", "اذن", "permission", "ممنوع", "محظور")
            .any { low.contains(it) } -> Crow134FailKind.PERMISSION
        listOf("json", "parse", "غير مفهوم", "صيغة").any { low.contains(it) } ->
            Crow134FailKind.PARSE
        r.length < 40 -> Crow134FailKind.EMPTY
        else -> Crow134FailKind.UNKNOWN
    }
    return Crow134Failure(tool, kind,
        crow127Sanitize(r).replace(Regex("\\s+"), " ").take(220))
}

/** Permanent future rule for a failure class (pure, testable). */
fun crow134RuleFor(f: Crow134Failure): String = when (f.kind) {
    Crow134FailKind.NETWORK ->
        "عند فشل شبكة بأداة ${f.tool}: لا تكرر نفس الاستدعاء فوراً؛ " +
            "تحقق من الاتصال/Tor/VPN، جرّب مصدراً أو صياغة بديلة، " +
            "واحفظ المهمة checkpoint قبل الإبلاغ."
    Crow134FailKind.AUTH ->
        "عند رفض دخول/صلاحية بأداة ${f.tool}: تحقق account_status " +
            "والحساب المرتبط أولاً، لا تخمّن بيانات ولا تطلب باسورداً " +
            "بالمحادثة، واعرض نافذة الدخول لآرام عند CAPTCHA/2FA."
    Crow134FailKind.NOT_FOUND ->
        "عند عدم وجود نتيجة بأداة ${f.tool}: تحقق الإملاء/الاسم " +
            "الدقيق وابحث بصياغة أوسع أو مصدر آخر قبل أن تقول غير موجود."
    Crow134FailKind.RATE_LIMIT ->
        "عند حد معدل بأداة ${f.tool}: انتظر بتراجع أو بدّل المصدر/" +
            "الصياغة، ولا تكرر الطلب نفسه بسرعة."
    Crow134FailKind.PERMISSION ->
        "عند حاجة موافقة/إذن بأداة ${f.tool}: اطلب موافقة آرام ببطاقة " +
            "واضحة مرة واحدة ولا تحاول تجاوزها بطريق آخر."
    Crow134FailKind.PARSE ->
        "عند خطأ صيغة/تحليل بأداة ${f.tool}: افحص المدخلات والأنواع " +
            "والمراجع قبل إعادة المحاولة، وغيّر البنية لا المحتوى فقط."
    Crow134FailKind.EMPTY ->
        "عند نتيجة فارغة من ${f.tool}: لا تدّعِ نجاحاً؛ تحقق المدخلات " +
            "وجرّب أداة/مصدراً بديلاً يرجع بدليل فعلي."
    Crow134FailKind.UNKNOWN ->
        "عند فشل ${f.tool}: اقرأ سبب الفشل الحقيقي، غيّر الطريقة " +
            "جذرياً، تحقق بدليل، ولا تكرر نفس الاستدعاء بنفس المدخلات."
}

/** A genuinely different next attempt per failure (pure, testable). */
fun crow134RetryPlan(f: Crow134Failure, attempt: Int): String {
    val alt = when {
        f.tool in setOf("web_fetch", "browser_open") ->
            "جرّب headless_browser أو المتصفح الحي، أو ابحث عن نفس " +
                "المحتوى بـweb_search وافتح مصدراً بديلاً"
        f.tool in setOf("web_search", "deep_search") ->
            "غيّر صياغة البحث جذرياً (مرادفات/إنجليزي/أضيق) وافتح " +
                "أقوى نتيجة بـweb_fetch"
        f.tool.startsWith("github_") ->
            "تحقق اسم المالك/المستودع بـgithub_repo_search أو github_me " +
                "ثم أعد بالاسم الدقيق"
        f.kind == Crow134FailKind.NETWORK ->
            "تحقق tor_check/vpn_check والاتصال ثم أعد مرة واحدة أو " +
                "احفظ checkpoint وبلّغ بصدق"
        f.kind == Crow134FailKind.AUTH ->
            "افحص account_status وجرّب site_login بحسابك المشفر، " +
                "وCAPTCHA/2FA اعرضه لآرام"
        f.kind == Crow134FailKind.NOT_FOUND ->
            "وسّع البحث/صحّح الإملاء وجرّب مصدراً آخر قبل الحكم"
        else -> "غيّر الأداة أو المدخلات جذرياً وتحقق من النتيجة بدليل"
    }
    return "فشلت أداة ${f.tool} (${f.kind}) محاولة ${attempt + 1}: " +
        "${f.summary}. ممنوع تكرار نفس الاستدعاء وممنوع الإبلاغ " +
        "بالفشل هسه: $alt، ثم ارجع لآرام بالنتيجة الفعلية أو " +
        "بالسبب الحقيقي بعد محاولة مختلفة فعلاً."
}

/** Retry budget per tool per turn: two different attempts, then report. */
fun crow134ShouldRetry(f: Crow134Failure, attempt: Int): Boolean =
    attempt < 2 && f.kind != Crow134FailKind.PERMISSION

private fun c134Dir(store: CrowStore): File =
    File(store.computer, "memory/crow134").apply { mkdirs() }

private fun c134Sha(text: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }.take(16)

/**
 * Record a failure as a permanent rule: existing error_rules store (so
 * crow127ContextFor retrieves it before similar work) + lessons.md via
 * recordLesson inside error_rules + own deduped failure log with hits.
 * Sanitized only — a secret-like summary records nothing. Returns the rule.
 */
suspend fun crow134RecordFailure(
    store: CrowStore, f: Crow134Failure, userText: String = ""
): String {
    val rule = crow134RuleFor(f)
    if (crow127IsSecretLike(f.summary)) return rule
    try {
        crow127Tool(store, "error_rules", JSONObject()
            .put("action", "add")
            .put("error", crow127Sanitize(
                "فشل ${f.tool} (${f.kind}): ${f.summary}").take(300))
            .put("cause", crow127Sanitize(
                "طلب: ${userText.take(120)}").take(200))
            .put("rule", rule)
            .put("tags", "1.34 ${f.tool} ${f.kind}"),
            { _, _ -> false }, {})
    } catch (e: Throwable) { /* learning must never break the turn */ }
    try {
        val file = File(c134Dir(store), "failures.jsonl")
        val sig = c134Sha(f.tool + "|" + f.kind + "|" + f.summary.take(80))
        val lines = if (file.exists()) file.readLines()
            .filter { it.isNotBlank() } else emptyList()
        var hits = 1
        val kept = lines.mapNotNull { line ->
            try {
                val o = JSONObject(line)
                if (o.optString("sig") == sig) {
                    hits = o.optInt("hits", 1) + 1; null
                } else o
            } catch (e: Throwable) { null }
        }.takeLast(199)
        val entry = JSONObject().put("sig", sig).put("tool", f.tool)
            .put("kind", f.kind.name).put("summary", f.summary)
            .put("rule", rule).put("hits", hits)
            .put("lastAt", System.currentTimeMillis())
        file.writeText((kept + entry).joinToString("\n") { it.toString() } +
            "\n")
    } catch (e: Throwable) { /* learning must never break the turn */ }
    LiveWork.log("تعلّم من خطأ ${f.tool}", rule.take(200), "step")
    return rule
}

/** Unsupported-claim lesson: same permanent-rule path, claim wording. */
suspend fun crow134RecordClaimLesson(
    store: CrowStore, unsupported: List<String>
): String {
    val f = Crow134Failure("claim_guard", Crow134FailKind.UNKNOWN,
        "ادعاء بلا دليل أداة: " + unsupported.joinToString("، ").take(160))
    val rule = "لا تدّعِ فعلاً (تثبيت/دخول/VPN/تنزيل/بناء/سكرين) " +
        "إلا بنتيجة أداة حقيقية بهذه المهمة؛ نفّذ بأداة وارجع بالدليل " +
        "أو قل بصدق إنك لم تنفّذه وسببك."
    try {
        crow127Tool(store, "error_rules", JSONObject()
            .put("action", "add").put("error", f.summary)
            .put("cause", "رد بلا نتيجة أداة داعمة")
            .put("rule", rule).put("tags", "1.34 claim_guard"),
            { _, _ -> false }, {})
    } catch (e: Throwable) { }
    LiveWork.log("تعلّم من ادعاء بلا دليل", rule.take(200), "step")
    return rule
}

/**
 * Per-turn failure guard for the agent loop: call [beginTurn] at run()
 * start, then [instructionFor] after each tool result. Returns a system
 * instruction forcing a different retry (and records the permanent rule)
 * or null when the result is fine / budget spent / permission needed.
 */
object Crow134FailureGuard {
    private val attempts = mutableMapOf<String, Int>()
    @Synchronized fun beginTurn() { attempts.clear() }

    suspend fun instructionFor(
        store: CrowStore, tool: String, result: String,
        userText: String = ""
    ): String? {
        val f = crow134ClassifyToolFailure(tool, result) ?: return null
        val attempt = synchronized(this) {
            val n = attempts[tool] ?: 0
            attempts[tool] = n + 1; n
        }
        crow134RecordFailure(store, f, userText)
        return if (crow134ShouldRetry(f, attempt))
            crow134RetryPlan(f, attempt) + "\nقاعدة دائمة سجّلتها: " +
                crow134RuleFor(f)
        else null
    }
}

// =====================================================================
// 9) Pending task never forgotten: periodic watch outside the app
// =====================================================================

/** Pending at least this long (no progress) before Aram is reminded. */
const val CROW134_PENDING_MIN_MS = 45 * 60 * 1000L
/** Same task reminded at most this often, and at most 3 times total. */
const val CROW134_PENDING_REPEAT_MS = 6 * 60 * 60 * 1000L
const val CROW134_PENDING_MAX_PER_TASK = 3

data class Crow134PendingDecision(
    val notify: Boolean,
    val message: String = "",
    val taskKey: String = "",
    val skipReason: String = ""
)

private fun c134WatchStateFile(store: CrowStore) =
    File(c134Dir(store), "pending-watch.json")

private fun c134LoadWatchState(store: CrowStore): JSONObject = try {
    val f = c134WatchStateFile(store)
    if (f.exists()) JSONObject(f.readText()) else JSONObject()
} catch (e: Throwable) { JSONObject() }

private fun c134SaveWatchState(store: CrowStore, o: JSONObject) {
    try {
        val f = c134WatchStateFile(store)
        val tmp = File(f.parentFile, "pending-watch.json.tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(f)) { f.writeText(o.toString()); tmp.delete() }
    } catch (e: Throwable) { }
}

/** Quiet hours 23:00–08:00 (same bounds as ProactiveWorker). Pure. */
fun crow134IsQuietHour(hour: Int): Boolean = hour >= 23 || hour < 8

/**
 * Decision (pure given store state + clock): is there a task Crow still
 * owes Aram — open task (1.28 registry), checkpoint, or pendingTask —
 * stale enough to remind, outside quiet hours, within the shared daily
 * proactive cap and per-task dedupe? Message is Iraqi, sanitized, and
 * honest: it promises resume on open/reconnect, not background execution.
 */
fun crow134PendingDecision(
    store: CrowStore, now: Long = System.currentTimeMillis(),
    hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
): Crow134PendingDecision {
    fun skip(r: String) = Crow134PendingDecision(false, skipReason = r)
    if (!store.proactive) return skip("المبادرة مطفأة بالإعدادات")
    if (crow134IsQuietHour(hour)) return skip("ساعات سكون 23:00–08:00")
    val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val countToday = if (store.proactiveDay == today)
        store.proactiveCount else 0
    if (countToday >= CROW196_PROACTIVE_DAILY) return skip("بلغ حد 8 إشعارات باليوم")

    // The one owed task, most authoritative source first.
    val (task, since, lastProgress) = when {
        store.openTaskText.isNotBlank() -> Triple(
            store.openTaskText, store.openTaskAt,
            maxOf(store.openTaskProgressAt, store.openTaskAt))
        store.checkpointTask.isNotBlank() -> Triple(
            store.checkpointTask, store.checkpointAt, store.checkpointAt)
        store.pendingTask.isNotBlank() -> Triple(
            store.pendingTask, store.pendingSince, store.pendingSince)
        else -> return skip("لا مهمة معلقة")
    }
    if (since <= 0L) return skip("لا وقت بدء للمهمة")
    val staleMs = now - maxOf(lastProgress, since)
    if (staleMs < CROW134_PENDING_MIN_MS)
        return skip("المهمة حديثة أو تتقدم")

    val key = c134Sha(task.take(200) + "|" + since)
    val state = c134LoadWatchState(store)
    if (state.optString("taskKey") == key) {
        if (state.optInt("count") >= CROW134_PENDING_MAX_PER_TASK)
            return skip("ذُكّر آرام بهذه المهمة بما يكفي")
        if (now - state.optLong("lastNotifiedAt") <
            CROW134_PENDING_REPEAT_MS)
            return skip("تذكير قريب بنفس المهمة")
    }
    val hours = staleMs / 3600000.0
    val ageLabel = when {
        hours < 1.5 -> "منذ حوالي ساعة"
        hours < 24 -> "منذ حوالي ${hours.toInt()} ساعة"
        else -> "منذ أكثر من يوم"
    }
    val excerpt = crow127Sanitize(redactSecrets(task))
        .replace(Regex("\\s+"), " ").take(120)
    val message = "يا آرام 🐦‍⬛ عندك مهمة معلقة عندي ما نسيتها " +
        "($ageLabel): «$excerpt». هي محفوظة بكمبيوتري، وافتح " +
        "المحادثة وأستأنفها من حيث توقفت وأبلغك بالنتيجة، " +
        "أو قلّي «أوقفها» وألغيها. ما راح أزعجك بتكرارها."
    return Crow134PendingDecision(true, message, key)
}

/**
 * One watch pass: notify + chat message when [crow134PendingDecision]
 * says so, sharing the proactive daily cap so this and ProactiveWorker
 * never double-annoy. Returns the message sent, or null.
 */
fun crow134PendingCheck(store: CrowStore): String? {
    val d = crow134PendingDecision(store)
    if (!d.notify) return null
    // 1.42 anti-repetition: a near-identical reminder already
    // in chat is never sent again.
    try {
        val chat = store.loadChat().toMutableList()
        if (!crow142ShouldSendStatus(d.message,
                chat.filter { it.role != "user" }.map { it.text }))
            return null
        CrowNotify.done(store.appContext, d.message)
        chat.add(Msg("crow", d.message)); store.saveChat(chat)
    } catch (e: Throwable) {
        CrowNotify.done(store.appContext, d.message)
    }
    val today = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    if (store.proactiveDay != today) {
        store.proactiveDay = today; store.proactiveCount = 0
    }
    store.proactiveCount += 1
    val state = c134LoadWatchState(store)
    val same = state.optString("taskKey") == d.taskKey
    c134SaveWatchState(store, JSONObject()
        .put("taskKey", d.taskKey)
        .put("count", if (same) state.optInt("count") + 1 else 1)
        .put("lastNotifiedAt", System.currentTimeMillis()))
    return d.message
}

/**
 * Periodic pending-task watch (WorkManager, same pattern as
 * ProactiveWorker but hourly so a stale open/checkpoint task is caught
 * sooner; all anti-annoyance bounds live in the decision). Runs outside
 * the app; honest limit: it reminds, the brain resumes on app open.
 */
class Crow134PendingWorker(ctx: Context, params: WorkerParameters) :
    CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        return try {
            crow134PendingCheck(CrowStore(applicationContext))
            Result.success()
        } catch (e: Throwable) {
            Result.success() // never retry-loop a reminder
        }
    }
}

/** Schedule the hourly watch once (KEEP: safe to call every app open). */
fun scheduleCrow134PendingWatch(ctx: Context) {
    try {
        val req = PeriodicWorkRequestBuilder<Crow134PendingWorker>(
            1, TimeUnit.HOURS)
            .setInitialDelay(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(
            "crow134_pending_watch", ExistingPeriodicWorkPolicy.KEEP, req)
    } catch (e: Throwable) { /* battery policy may refuse; honest limit */ }
}
