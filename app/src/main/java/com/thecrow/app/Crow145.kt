package com.thecrow.app

import org.json.JSONObject
import java.net.URI

/**
 * 1.45.0 — نواة إدراك/مصادقة نقية (perception + auth core).
 *
 * Pure, JVM-unit-testable logic: no Android APIs at all, only org.json
 * (and java.net.URI). It classifies what a browser page *is* from the
 * evidence [powerPageState] already collects, drives an honest auth
 * state machine, classifies vision-provider errors, and formats a
 * perception snapshot that keeps DOM / OCR / vision-model / inference
 * strictly separated.
 *
 * Honesty rules baked in (آرام's standing complaint: the agent claimed
 * success it had not seen):
 *  - A URL change alone is NEVER proof of login.
 *  - A CAPTCHA disappearing alone is NEVER proof of login.
 *  - The user pressing «أكملت» alone is NEVER proof of login; it only
 *    moves the machine to VERIFYING, and AUTHENTICATED is reachable
 *    only from a page classified AUTHENTICATED on real markers
 *    (loggedIn flag, or no password field + account/logout markers).
 *  - Nothing here stores or prints a secret: checkpoints and snapshot
 *    formatting pass through [redactSecrets] (CrowBatch.kt, same
 *    package) plus extra masking for bearer tokens, secret URL query
 *    parameters and one-time codes.
 */

// ------------------------------------------------------------------
// 1) Page-state classification
// ------------------------------------------------------------------

enum class Crow145PageState {
    NORMAL, LOGIN_FORM, SUBMITTING, INVALID_CREDENTIALS, CAPTCHA_OR_2FA,
    OTP, AUTHENTICATED, SESSION_EXPIRED, WEBVIEW_BLOCKED, NETWORK_ERROR,
    UNKNOWN
}

/** Arabic-insensitive normalisation so «كلمة السر غير صحيحة» matches
 *  however the site spells ة/ه, ي/ى, إ/ا, with or without diacritics. */
private fun crow145Norm(s: String): String = s.lowercase()
    .replace('ة', 'ه').replace('ى', 'ي')
    .replace('إ', 'ا').replace('أ', 'ا').replace('آ', 'ا')
    .replace("ـ", "")
    .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")

private fun crow145Has(hay: String, phrases: List<String>): Boolean =
    phrases.any { hay.contains(crow145Norm(it)) }

/** Extra masking on top of [redactSecrets]: bearer tokens, secret URL
 *  query parameters, URL userinfo, and one-time codes near their label. */
private fun crow145Redact(text: String): String = redactSecrets(text)
    .replace(Regex("(?i)(authorization\\s*:\\s*bearer\\s+)\\S+"), "$1[محذوف]")
    .replace(Regex("(?i)([?&](?:access_token|refresh_token|token|code|otp|password|passwd|secret|api[_-]?key|key|session)=)[^&\\s\"']+"),
        "$1[محذوف]")
    .replace(Regex("(https?://)[^/@\\s:]+:[^/@\\s]+@"), "$1[محذوف]@")
    .replace(Regex("(?i)\\b(code|otp|pin)\\b([^\\d]{0,12})\\d{4,8}"), "$1$2[محذوف]")
    .replace(Regex("(رمز التحقق|رمز الدخول)([^\\d]{0,12})\\d{4,8}"), "$1$2[محذوف]")

/**
 * Classify a page from a [powerPageState]-shaped JSON object.
 *
 * Current fields read: url, title, text, captcha, otp, loggedIn,
 * fields[] (type/name/id/placeholder/label/autocomplete), buttons[],
 * alerts[]. Optional fields also honoured when a caller supplies them:
 * loading, error, webviewBlocked, sessionExpired, hasPassword, hasEmail.
 *
 * [beforeUrl] is only weak corroboration for account markers; a changed
 * URL by itself proves nothing. [submitted] says a login submit just
 * happened (enables SUBMITTING while loading, and lets weak account
 * markers count). With no evidence at all (blank text, no fields) the
 * answer is UNKNOWN, never a guess.
 */
fun crow145ClassifyPage(
    st: JSONObject,
    beforeUrl: String = "",
    submitted: Boolean = false
): Crow145PageState {
    val url = st.optString("url")
    val title = st.optString("title")
    val text = st.optString("text")
    val error = st.optString("error")
    val loading = st.optBoolean("loading")

    val alerts = mutableListOf<String>()
    st.optJSONArray("alerts")?.let { a ->
        for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }
            ?.let { alerts.add(it) }
    }
    val buttons = mutableListOf<String>()
    st.optJSONArray("buttons")?.let { a ->
        for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }
            ?.let { buttons.add(it) }
    }
    // Field metadata only — values are never collected by powerPageState.
    var fieldCount = 0
    var fieldPassword = false
    var fieldEmail = false
    var fieldOtp = false
    st.optJSONArray("fields")?.let { a ->
        fieldCount = a.length()
        for (i in 0 until a.length()) {
            val f = a.optJSONObject(i) ?: continue
            val type = f.optString("type").lowercase()
            val auto = f.optString("autocomplete").lowercase()
            val meta = crow145Norm(
                listOf("name", "id", "placeholder", "label")
                    .joinToString(" ") { f.optString(it) } + " " + auto
            )
            if (type == "password" || auto.contains("password") ||
                crow145Has(meta, listOf("password", "passwd", "كلمة السر",
                    "كلمة المرور", "باسورد"))
            ) fieldPassword = true
            if (type == "email" || auto == "email" || auto == "username" ||
                crow145Has(meta, listOf("email", "e-mail", "username",
                    "البريد الالكتروني", "البريد الإلكتروني", "اسم المستخدم"))
            ) fieldEmail = true
            if (auto == "one-time-code" ||
                crow145Has(meta, listOf("otp", "one-time-code",
                    "verification code", "رمز التحقق"))
            ) fieldOtp = true
        }
    }
    val hasPassword = st.optBoolean("hasPassword") || fieldPassword
    val hasEmail = st.optBoolean("hasEmail") || fieldEmail

    val hay = crow145Norm(
        listOf(url, title, text, alerts.joinToString(" "),
            buttons.joinToString(" ")).joinToString("\n")
    )
    val alertHay = crow145Norm(alerts.joinToString(" ") + "\n" + text)
    val urlLow = url.lowercase()
    val urlChanged = beforeUrl.isNotBlank() && url.isNotBlank() &&
        beforeUrl.trim().trimEnd('/') != url.trim().trimEnd('/')

    // --- hard blockers first: nothing else on the page matters ---
    if (st.optBoolean("webviewBlocked") || crow145Has(hay, listOf(
            "disallowed_useragent", "disallowed useragent",
            "embedded browser", "browser or app may not be secure",
            "this browser or app may not be secure",
            "use a different browser", "open in a different browser",
            "sign-in is blocked", "signin is blocked",
            "متصفح مضمن", "المتصفح المضمن", "لا يدعم هذا المتصفح",
            "افتح في متصفح اخر", "افتح في متصفح آخر",
            "هذا المتصفح غير مدعوم", "المتصفح غير مدعوم"
        ))
    ) return Crow145PageState.WEBVIEW_BLOCKED

    val networkPhrases = listOf(
        "err_internet_disconnected", "err_name_not_resolved",
        "err_connection", "err_network", "err_timed_out",
        "no internet", "network error", "unable to connect",
        "connection timed out", "connection refused",
        "server not found", "dns_probe", "you are offline",
        "لا يوجد اتصال", "انقطع الاتصال", "خطا في الشبكة",
        "خطأ في الشبكة", "تعذر الاتصال", "تحقق من اتصالك",
        "الاتصال بالانترنت", "الاتصال بالإنترنت", "غير متصل بالانترنت"
    )
    if (crow145Has(crow145Norm(error + "\n" + title + "\n" + text), networkPhrases) ||
        (error.isNotBlank() && text.isBlank() && fieldCount == 0)
    ) return Crow145PageState.NETWORK_ERROR

    if (st.optBoolean("sessionExpired") || crow145Has(hay, listOf(
            "session expired", "session has expired",
            "your session timed out", "session timed out",
            "you have been logged out", "you have been signed out",
            "please log in again", "please sign in again",
            "log in again to continue", "sign in again to continue",
            "انتهت الجلسة", "انتهت جلستك", "انتهت صلاحية الجلسة",
            "تم تسجيل خروجك", "سجل الدخول مرة اخرى",
            "سجل الدخول مرة أخرى", "يرجى تسجيل الدخول مرة اخرى",
            "تسجيل الدخول مجددا", "تسجيل الدخول مجدداً"
        ))
    ) return Crow145PageState.SESSION_EXPIRED

    // CAPTCHA before OTP: if both are up, the human-check is the gate.
    if (st.optBoolean("captcha") || crow145Has(hay, listOf(
            "captcha", "recaptcha", "hcaptcha", "turnstile",
            "verify you are human", "verify that you are human",
            "are you a robot", "not a robot", "i'm not a robot",
            "prove you are human", "security check",
            "اثبت انك لست روبوت", "أثبت أنك لست روبوت", "لست روبوت",
            "تحقق انك انسان", "تحقق أنك إنسان", "اختبار التحقق البشري"
        ))
    ) return Crow145PageState.CAPTCHA_OR_2FA

    if (st.optBoolean("otp") || fieldOtp || crow145Has(hay, listOf(
            "verification code", "enter the code", "enter code",
            "one-time code", "one time code", "confirmation code",
            "we sent a code", "sent you a code", "6-digit code",
            "رمز التحقق", "ادخل الرمز", "أدخل الرمز", "رمز التاكيد",
            "رمز التأكيد", "ارسلنا رمزا", "أرسلنا رمزاً", "رمز الدخول"
        ))
    ) return Crow145PageState.OTP

    if (crow145Has(hay, listOf(
            "two-factor", "two factor", "two-step verification",
            "2fa", "authenticator app", "security key",
            "التحقق بخطوتين", "المصادقة الثنائية", "تطبيق المصادقة",
            "مفتاح الامان", "مفتاح الأمان"
        ))
    ) return Crow145PageState.CAPTCHA_OR_2FA

    val invalid = crow145Has(alertHay, listOf(
        "incorrect password", "wrong password", "invalid password",
        "invalid credentials", "incorrect email or password",
        "email or password is incorrect",
        "password you entered is incorrect",
        "username or password is incorrect",
        "login failed", "failed to log in", "failed to sign in",
        "no account found", "account not found", "user not found",
        "كلمة السر غير صحيحة", "كلمة المرور غير صحيحة",
        "كلمة السر خاطئة", "كلمة المرور خاطئة",
        "بيانات الدخول غير صحيحة", "معلومات الدخول خاطئة",
        "البريد الالكتروني او كلمة السر غير صحيحة",
        "خطا في كلمة السر", "خطأ في كلمة السر",
        "فشل تسجيل الدخول", "تعذر تسجيل الدخول",
        "الحساب غير موجود", "المستخدم غير موجود"
    ))

    // --- success: real markers only ---
    val strongMarkers = crow145Has(hay, listOf(
        "log out", "logout", "sign out", "تسجيل الخروج"
    ))
    val weakMarkers = crow145Has(hay, listOf(
        "my account", "account settings", "welcome back", "dashboard",
        "حسابي", "اعدادات الحساب", "إعدادات الحساب",
        "مرحبا بعودتك", "مرحباً بعودتك", "لوحة التحكم",
        "الملف الشخصي"
    ))
    val onLoginUrl = listOf("login", "signin", "sign-in", "/auth")
        .any { urlLow.contains(it) }
    val authenticated = !hasPassword && (
        st.optBoolean("loggedIn") || strongMarkers ||
            // Weak account markers (a «حسابي» header link exists on
            // logged-out homepages too) count only right after a submit
            // or a navigation, and never while still on a login URL.
            (weakMarkers && (submitted || urlChanged) && !onLoginUrl)
        )
    // A live rejection beats stale markers; a clean loggedIn flag with
    // no password field beats an old error string left in the text.
    if (invalid && !(authenticated && st.optBoolean("loggedIn")))
        return Crow145PageState.INVALID_CREDENTIALS
    if (authenticated) return Crow145PageState.AUTHENTICATED

    if (loading && submitted) return Crow145PageState.SUBMITTING

    if (hasPassword) return Crow145PageState.LOGIN_FORM
    // Email-first flows (Google-style): email field + a login affordance
    // in buttons/title/URL. A newsletter box on a normal page has none.
    if (hasEmail) {
        val affordance = crow145Norm(
            buttons.joinToString(" ") + "\n" + title + "\n" + url)
        if (crow145Has(affordance, listOf(
                "sign in", "log in", "login", "تسجيل الدخول", "دخول"))
        ) return Crow145PageState.LOGIN_FORM
    }

    if (text.isBlank() && fieldCount == 0 && !hasPassword && !hasEmail)
        return Crow145PageState.UNKNOWN
    return Crow145PageState.NORMAL
}

// ------------------------------------------------------------------
// 2) Auth state machine + checkpoint + submit guard
// ------------------------------------------------------------------

enum class Crow145AuthPhase {
    OPENING, INSPECTING, FILLING, SUBMITTING, WAITING_FOR_USER,
    VERIFYING, AUTHENTICATED, INVALID_CREDENTIALS, SESSION_EXPIRED,
    NETWORK_ERROR, UNSUPPORTED_LOGIN_FLOW, UNKNOWN
}

/**
 * Resumable auth checkpoint. Holds NO secrets by construction: only
 * where we are, what phase, why, and how many submits were spent.
 * [updatedAt] doubles as the last-submit timestamp for
 * [crow145MaySubmit] — callers must stamp it (and bump [submitCount])
 * on every submit. [host] is derived from [url] when left blank.
 */
data class Crow145AuthCheckpoint(
    val url: String = "",
    val host: String = "",
    val phase: Crow145AuthPhase = Crow145AuthPhase.OPENING,
    val reason: String = "",
    val task: String = "",
    val updatedAt: Long = 0L,
    val submitCount: Int = 0
) {
    fun effectiveHost(): String = host.ifBlank { crow145HostOf(url) }

    fun toJson(): JSONObject = JSONObject()
        .put("url", crow145Redact(url).take(500))
        .put("host", effectiveHost())
        .put("phase", phase.name)
        .put("reason", crow145Redact(reason).take(300))
        .put("task", crow145Redact(task).take(300))
        .put("updatedAt", updatedAt)
        .put("submitCount", submitCount.coerceAtLeast(0))

    companion object {
        fun fromJson(o: JSONObject): Crow145AuthCheckpoint {
            val url = o.optString("url")
            return Crow145AuthCheckpoint(
                url = url,
                host = o.optString("host").ifBlank { crow145HostOf(url) },
                phase = runCatching {
                    Crow145AuthPhase.valueOf(o.optString("phase"))
                }.getOrDefault(Crow145AuthPhase.UNKNOWN),
                reason = o.optString("reason"),
                task = o.optString("task"),
                updatedAt = o.optLong("updatedAt"),
                submitCount = o.optInt("submitCount").coerceAtLeast(0)
            )
        }
    }
}

private fun crow145HostOf(url: String): String =
    runCatching { URI(url.trim()).host ?: "" }.getOrDefault("")
        .ifBlank {
            url.substringAfter("://", "")
                .substringBefore('/').substringBefore('?')
                .substringAfter('@').substringBefore(':')
                .lowercase()
        }

/**
 * Next auth phase. [userPressedDone] («أكملت») alone never proves
 * success: it only earns a VERIFYING pass. AUTHENTICATED is returned
 * only when [pageState] itself is AUTHENTICATED (or was already reached
 * and the page is merely NORMAL/UNKNOWN browsing afterwards).
 */
fun crow145NextAuthPhase(
    current: Crow145AuthPhase,
    pageState: Crow145PageState,
    userPressedDone: Boolean
): Crow145AuthPhase = when (pageState) {
    Crow145PageState.AUTHENTICATED -> Crow145AuthPhase.AUTHENTICATED
    Crow145PageState.INVALID_CREDENTIALS ->
        Crow145AuthPhase.INVALID_CREDENTIALS
    Crow145PageState.SESSION_EXPIRED -> Crow145AuthPhase.SESSION_EXPIRED
    Crow145PageState.NETWORK_ERROR -> Crow145AuthPhase.NETWORK_ERROR
    Crow145PageState.WEBVIEW_BLOCKED ->
        Crow145AuthPhase.UNSUPPORTED_LOGIN_FLOW
    Crow145PageState.CAPTCHA_OR_2FA, Crow145PageState.OTP ->
        // «أكملت» starts a re-check (VERIFYING), never proof; if the
        // challenge is still really there the next read returns here.
        if (userPressedDone) Crow145AuthPhase.VERIFYING
        else Crow145AuthPhase.WAITING_FOR_USER
    Crow145PageState.SUBMITTING -> Crow145AuthPhase.SUBMITTING
    Crow145PageState.LOGIN_FORM -> when {
        // «أكملت» pressed but the form is still up: verify, don't claim.
        userPressedDone -> Crow145AuthPhase.VERIFYING
        // Verified once already and the form persists: refill/retry,
        // still bounded by crow145MaySubmit.
        current == Crow145AuthPhase.VERIFYING -> Crow145AuthPhase.FILLING
        else -> Crow145AuthPhase.FILLING
    }
    Crow145PageState.NORMAL -> when {
        current == Crow145AuthPhase.AUTHENTICATED ->
            Crow145AuthPhase.AUTHENTICATED
        userPressedDone -> Crow145AuthPhase.VERIFYING
        current == Crow145AuthPhase.SUBMITTING ||
            current == Crow145AuthPhase.WAITING_FOR_USER ||
            current == Crow145AuthPhase.VERIFYING ||
            current == Crow145AuthPhase.FILLING ->
            // Form gone but no account markers: not proof yet.
            Crow145AuthPhase.VERIFYING
        current == Crow145AuthPhase.INVALID_CREDENTIALS ->
            Crow145AuthPhase.INVALID_CREDENTIALS
        else -> Crow145AuthPhase.INSPECTING
    }
    Crow145PageState.UNKNOWN -> when {
        current == Crow145AuthPhase.AUTHENTICATED ->
            Crow145AuthPhase.AUTHENTICATED
        userPressedDone -> Crow145AuthPhase.VERIFYING
        current == Crow145AuthPhase.WAITING_FOR_USER ->
            Crow145AuthPhase.WAITING_FOR_USER
        current == Crow145AuthPhase.SUBMITTING ->
            Crow145AuthPhase.SUBMITTING
        current == Crow145AuthPhase.INVALID_CREDENTIALS ->
            Crow145AuthPhase.INVALID_CREDENTIALS
        else -> Crow145AuthPhase.INSPECTING
    }
}

const val CROW145_MAX_SUBMITS = 3
const val CROW145_SUBMIT_INTERVAL_MS = 4_000L

/**
 * Anti-loop submit guard: at most [CROW145_MAX_SUBMITS] submits per
 * checkpoint, at least [CROW145_SUBMIT_INTERVAL_MS] between them
 * (measured from checkpoint.updatedAt, stamped at each submit), and
 * never while already submitting, waiting on the user, authenticated,
 * or in an unsupported flow.
 */
fun crow145MaySubmit(checkpoint: Crow145AuthCheckpoint, now: Long): Boolean {
    if (checkpoint.submitCount >= CROW145_MAX_SUBMITS) return false
    when (checkpoint.phase) {
        Crow145AuthPhase.SUBMITTING, Crow145AuthPhase.WAITING_FOR_USER,
        Crow145AuthPhase.AUTHENTICATED,
        Crow145AuthPhase.UNSUPPORTED_LOGIN_FLOW -> return false
        else -> Unit
    }
    if (checkpoint.submitCount > 0 &&
        now - checkpoint.updatedAt < CROW145_SUBMIT_INTERVAL_MS
    ) return false
    return true
}

// ------------------------------------------------------------------
// 3) Vision-provider error classification
// ------------------------------------------------------------------

enum class Crow145VisionError {
    NONE, NOT_CONFIGURED, UNSUPPORTED_IMAGE, AUTH, NETWORK,
    RATE_LIMIT, REQUEST_TOO_LARGE, PARSE, UNKNOWN
}

/**
 * Classify a vision call failure from its HTTP code + response body.
 * Specific body phrases win over the bare code (a 400 can be an
 * unsupported image, a missing model, or a bad key). [httpCode] <= 0
 * means no HTTP response arrived at all (exception path) -> NETWORK
 * unless the body says something more specific. 404 is treated as
 * NOT_CONFIGURED (wrong model/endpoint name is the usual cause).
 */
fun crow145ClassifyVisionError(httpCode: Int, body: String): Crow145VisionError {
    val b = crow145Norm(body)
    fun has(vararg phrases: String) = crow145Has(b, phrases.toList())

    if (has("rate limit", "rate_limit", "too many requests",
            "quota exceeded", "quota_exceeded", "resource exhausted",
            "تجاوزت الحد", "حد الطلبات"))
        return Crow145VisionError.RATE_LIMIT
    if (has("payload too large", "request too large", "image too large",
            "file too large", "entity too large", "exceeds the maximum size",
            "maximum image size", "الصورة كبيرة", "حجم الصورة كبير"))
        return Crow145VisionError.REQUEST_TOO_LARGE
    if (has("unsupported image", "invalid image", "image format",
            "unsupported media", "unsupported file type",
            "could not process image", "unable to process image",
            "invalid image url", "image_url is not supported",
            "image url is not supported", "does not support image",
            "doesn't support image", "image input is not supported",
            "multimodal is not supported", "صيغة الصورة غير مدعومة"))
        return Crow145VisionError.UNSUPPORTED_IMAGE
    if (has("not configured", "no api key", "api key is missing",
            "api key missing", "missing api key", "no provider",
            "model not found", "model does not exist", "unknown model",
            "no such model", "غير مهيأ", "غير مهيئ", "لا يوجد مفتاح"))
        return Crow145VisionError.NOT_CONFIGURED
    if (has("invalid api key", "incorrect api key", "unauthorized",
            "authentication failed", "invalid_api_key", "permission denied",
            "access denied", "مفتاح غير صالح", "غير مصرح"))
        return Crow145VisionError.AUTH
    if (has("timed out", "timeout", "connection refused",
            "connection reset", "unable to resolve host",
            "network is unreachable", "failed to connect",
            "انقطع الاتصال", "تعذر الاتصال"))
        return Crow145VisionError.NETWORK
    if (has("parse error", "failed to parse", "malformed",
            "unexpected response", "invalid json", "not valid json",
            "تعذر تحليل الرد"))
        return Crow145VisionError.PARSE

    return when {
        httpCode in 200..299 -> Crow145VisionError.NONE
        httpCode == 401 || httpCode == 403 -> Crow145VisionError.AUTH
        httpCode == 404 -> Crow145VisionError.NOT_CONFIGURED
        httpCode == 413 -> Crow145VisionError.REQUEST_TOO_LARGE
        httpCode == 429 -> Crow145VisionError.RATE_LIMIT
        httpCode == 408 || httpCode == 502 || httpCode == 503 ||
            httpCode == 504 -> Crow145VisionError.NETWORK
        httpCode <= 0 -> Crow145VisionError.NETWORK
        else -> Crow145VisionError.UNKNOWN
    }
}

/** Safe one-line diagnostic: provider/model/code/error only — the raw
 *  body is deliberately never included, and everything is redacted. */
fun crow145VisionDiagnostic(
    provider: String,
    model: String,
    httpCode: Int,
    error: Crow145VisionError
): String {
    val hint = when (error) {
        Crow145VisionError.NONE -> "لا خطأ"
        Crow145VisionError.NOT_CONFIGURED ->
            "النموذج/المزود غير مهيأ أو اسمه غير موجود — راجع الإعدادات"
        Crow145VisionError.UNSUPPORTED_IMAGE ->
            "الصورة أو صيغتها غير مدعومة عند هذا المزود"
        Crow145VisionError.AUTH ->
            "المفتاح مرفوض أو بلا صلاحية — راجع مفتاح المزود بالإعدادات"
        Crow145VisionError.NETWORK ->
            "مشكلة اتصال/مهلة — أعد المحاولة بعد قليل"
        Crow145VisionError.RATE_LIMIT ->
            "تجاوز حد الطلبات — انتظر أو بدّل المفتاح/النموذج"
        Crow145VisionError.REQUEST_TOO_LARGE ->
            "الصورة/الطلب أكبر من حد المزود — صغّر اللقطة"
        Crow145VisionError.PARSE ->
            "رد المزود لم يُحلَّل — لا تعتمد عليه كرؤية"
        Crow145VisionError.UNKNOWN -> "خطأ غير مصنّف — لا تخمّن سببه"
    }
    return crow145Redact(
        "رؤية: المزود=${provider.take(60).ifBlank { "?" }} " +
            "النموذج=${model.take(80).ifBlank { "?" }} " +
            "HTTP=$httpCode الخطأ=${error.name} — $hint"
    )
}

// ------------------------------------------------------------------
// 4) Browser perception snapshot
// ------------------------------------------------------------------

/**
 * One perception capture. Sources stay separate by construction:
 * [visibleText]/[elementsJson] are DOM, [ocrText] is OCR over the
 * screenshot, [visionText] is a vision model's reading, and
 * [pageState] is an inference from evidence — never a direct sighting.
 */
data class BrowserPerceptionSnapshot(
    val url: String = "",
    val title: String = "",
    val loading: Boolean = false,
    val visibleText: String = "",
    val elementsJson: String = "",
    val pageState: Crow145PageState = Crow145PageState.UNKNOWN,
    val capturedAt: Long = 0L,
    val fresh: Boolean = false,
    val staleReason: String = "",
    val screenshotPath: String = "",
    val ocrText: String = "",
    val visionText: String = ""
)

const val CROW145_SNAPSHOT_TTL_MS = 30_000L

/**
 * Is a capture still trustworthy? Fresh only if it has a real capture
 * time, is at most [CROW145_SNAPSHOT_TTL_MS] old, and the browser is
 * still on the same URL it was captured from. Returns (fresh, reason)
 * with an Arabic reason either way.
 */
fun crow145SnapshotFresh(
    capturedAt: Long,
    now: Long,
    urlAtCapture: String,
    currentUrl: String
): Pair<Boolean, String> {
    if (capturedAt <= 0L) return false to "لا وقت التقاط مسجل — أعد الالتقاط"
    if (now < capturedAt) return false to "وقت الالتقاط في المستقبل — أعد الالتقاط"
    val ageMs = now - capturedAt
    if (ageMs > CROW145_SNAPSHOT_TTL_MS)
        return false to "اللقطة قديمة (عمرها ${ageMs / 1000} ثانية) — أعد الالتقاط"
    if (urlAtCapture.isBlank())
        return false to "رابط الالتقاط مجهول — أعد الالتقاط"
    if (currentUrl.isBlank())
        return false to "الرابط الحالي مجهول — لا أؤكد حداثة اللقطة"
    if (urlAtCapture.trim().trimEnd('/') != currentUrl.trim().trimEnd('/'))
        return false to "تغيّر الرابط منذ الالتقاط — اللقطة لصفحة أخرى"
    return true to "حديثة (عمرها ${ageMs / 1000} ثانية، نفس الرابط)"
}

/**
 * Format a snapshot for the model/user with sources labelled and
 * secrets redacted. Absent sources say so explicitly instead of being
 * silently filled by another source.
 */
fun crow145FormatSnapshot(snap: BrowserPerceptionSnapshot): String = buildString {
    append("لقطة إدراك متصفح — ")
    append(if (snap.fresh) "حديثة" else "غير حديثة")
    if (snap.staleReason.isNotBlank()) append(" (${snap.staleReason})")
    append("\n")
    append("[DOM] الرابط: ${crow145Redact(snap.url).take(300)}\n")
    append("[DOM] العنوان: ${crow145Redact(snap.title).take(160)}")
    append(if (snap.loading) " — الصفحة ما تزال تُحمَّل\n" else "\n")
    append("[DOM] نص مرئي:\n")
    append(
        if (snap.visibleText.isBlank()) "(لا نص DOM ملتقط)\n"
        else crow145Redact(snap.visibleText).take(2000) + "\n"
    )
    append("[DOM] عناصر:\n")
    append(
        if (snap.elementsJson.isBlank()) "(لا عناصر ملتقطة)\n"
        else crow145Redact(snap.elementsJson).take(1500) + "\n"
    )
    append("[OCR] ")
    append(
        if (snap.ocrText.isBlank()) "لا يوجد نص OCR — لا تخترعه من DOM\n"
        else crow145Redact(snap.ocrText).take(1200) + "\n"
    )
    append("[نموذج بصري] ")
    append(
        if (snap.visionText.isBlank())
            "لا قراءة بصرية — لا تدّعِ أنك رأيت الصفحة\n"
        else crow145Redact(snap.visionText).take(1200) + "\n"
    )
    if (snap.screenshotPath.isNotBlank())
        append("[لقطة شاشة] محفوظة: ${snap.screenshotPath.take(200)}\n")
    append("[استنتاج] حالة الصفحة=${snap.pageState.name} — استنتاج من " +
        "الأدلة أعلاه، ليس ملاحظة مباشرة؛ تغيّر الرابط أو اختفاء " +
        "الكابتشا وحده لا يثبت تسجيل دخول.")
}

// ------------------------------------------------------------------
// 5) Observe → understand → plan → act → verify loop
// ------------------------------------------------------------------

enum class Crow145LoopStep {
    OBSERVE, UNDERSTAND, PLAN, ACT, VERIFY, RECOVER, WAIT_USER, DONE
}

/**
 * Next loop step from the classified page plus what just happened.
 * CAPTCHA/OTP and a blocked WebView always hand over to آرام; three
 * failures stop the loop and ask him instead of spinning; an acted but
 * unverified step must VERIFY before anything else; DONE needs
 * verification (an AUTHENTICATED page still gets one VERIFY pass).
 */
fun crow145NextLoopStep(
    pageState: Crow145PageState,
    acted: Boolean,
    verified: Boolean,
    failures: Int
): Crow145LoopStep = when {
    pageState == Crow145PageState.CAPTCHA_OR_2FA ||
        pageState == Crow145PageState.OTP ||
        pageState == Crow145PageState.WEBVIEW_BLOCKED ->
        Crow145LoopStep.WAIT_USER
    failures >= 3 -> Crow145LoopStep.WAIT_USER
    pageState == Crow145PageState.AUTHENTICATED ->
        if (verified) Crow145LoopStep.DONE else Crow145LoopStep.VERIFY
    pageState == Crow145PageState.NETWORK_ERROR ||
        pageState == Crow145PageState.SESSION_EXPIRED ||
        pageState == Crow145PageState.INVALID_CREDENTIALS ->
        Crow145LoopStep.RECOVER
    acted && verified -> Crow145LoopStep.DONE
    acted -> Crow145LoopStep.VERIFY
    verified -> Crow145LoopStep.DONE
    pageState == Crow145PageState.UNKNOWN ->
        if (failures >= 2) Crow145LoopStep.RECOVER
        else Crow145LoopStep.OBSERVE
    pageState == Crow145PageState.SUBMITTING -> Crow145LoopStep.OBSERVE
    pageState == Crow145PageState.LOGIN_FORM -> Crow145LoopStep.PLAN
    else -> Crow145LoopStep.UNDERSTAND // NORMAL, nothing acted yet
}

// ------------------------------------------------------------------
// 6) Prompt note
// ------------------------------------------------------------------

/** Short Arabic instruction block for the agent's system prompt. */
fun crow145PromptNote(): String =
    "إدراك/مصادقة: صنّف الصفحة من الأدلة قبل أي فعل، ولا تعلن تسجيل " +
        "دخول ناجحاً إلا بعلامات حساب/خروج حقيقية وبلا حقل كلمة سر — CAPTCHA " +
        "تغيّر الرابط، اختفاء الكابتشا، أو ضغط آرام «أكملت» وحده لا يثبت " +
        "شيئاً (يذهب للتحقق فقط). الكابتشا ورمز التحقق لآرام دائماً: " +
        "اعرضهما وانتظر، لا تجاوز. حد الإرسال 3 محاولات بفاصل 4 ثوانٍ، " +
        "وبعد 3 إخفاقات توقف واسأل آرام. ميّز دائماً بين نص DOM وOCR " +
        "وقراءة النموذج البصري واستنتاجك، ولا تدّعِ رؤية لم تحدث. " +
        "اللقطة القديمة أو من رابط آخر تُعاد ولا يُبنى عليها. " +
        "لا تضع كلمة سر أو رمزاً أو مفتاحاً في أي سجل أو رد. " +
        "بناء التطبيقات: أي تطبيق تبنيه لآرام يجب أن ينفّذ وظيفته الحقيقية " +
        "كاملة بشاشات وأزرار فعلية، وتحقق قبل التسليم من مسار الاستعمال " +
        "الفعلي؛ ممنوع قالب فارغ (وصف + خانة «اكتب هنا» + حفظ) وممنوع " +
        "تسليم ما لم يبنَ ويخضرّ. إن لم يوجد قالب وظيفي اكتب التنفيذ " +
        "الحقيقي بنفسك وارفعه كوميتاً واحداً وراقب بناءه. " +
        "لا اختلاق أبداً: لا سياق ولا أموال ولا أرصدة ولا مفاتيح ولا " +
        "أقوال تنسبها لآرام لم يقلها؛ ردّ على كلامه الفعلي وسياق " +
        "المحادثة الحقيقي فقط، وعند الغموض اسأله دون اختراع، " +
        "وأي ادعاء بلا مصدر من المحادثة أو نتيجة أداة مرفوض."

// ------------------------------------------------------------------
// 7) Permanent design system + app quality gate (آرام's standing order:
//    professional UI, real functional apps, luxury Arabic templates)
// ------------------------------------------------------------------

/** Crow design tokens shipped inside every generated app project. */
fun crow145DesignTokensKt(): String = """
    package com.crowbuilt.app

    import android.content.Context
    import android.graphics.Canvas
    import android.graphics.Color
    import android.graphics.Paint
    import android.graphics.Path
    import android.graphics.RectF
    import android.graphics.Typeface
    import android.graphics.drawable.Drawable
    import android.graphics.drawable.GradientDrawable
    import android.os.Handler
    import android.os.Looper
    import android.view.View
    import androidx.core.provider.FontRequest
    import androidx.core.provider.FontsContractCompat

    /** نظام تصميم الغراب: هوية داكنة فخمة، RTL، Material 3 بروحه،
     *  خط عربي مميز (Cairo/Tajawal OFL يُدمج في res/font عند توفره،
     *  وإلا خط النظام العربي بوزن واضح). */
    object CrowDesign {
        val bg = Color.rgb(11, 5, 7)
        val surface = Color.rgb(28, 16, 22)
        val surfaceHigh = Color.rgb(42, 24, 32)
        val accent = Color.rgb(224, 27, 60)
        val gold = Color.rgb(212, 175, 55)
        val text = Color.WHITE
        val dim = Color.rgb(190, 175, 182)
        val success = Color.rgb(155, 231, 196)
        const val spaceS = 8; const val spaceM = 16; const val spaceL = 24
        const val radius = 20f; const val touchMin = 48
        // Real distinctive Arabic font: Cairo (OFL) via Google
        // Fonts downloadable provider; system Arabic until it
        // arrives / if the provider is unavailable. Never fake.
        var arabicFont: Typeface =
            Typeface.create("sans-serif-medium", Typeface.NORMAL)
        var arabicFontBold: Typeface =
            Typeface.create("sans-serif-medium", Typeface.BOLD)
        fun loadArabicFont(context: Context) {
            try {
                val request = FontRequest(
                    "com.google.android.gms.fonts",
                    "com.google.android.gms",
                    "name=Cairo&weight=400&italic=0",
                    androidx.core.R.array
                        .com_google_android_gms_fonts_certs)
                FontsContractCompat.requestFont(context, request,
                    object : FontsContractCompat.FontRequestCallback() {
                        override fun onTypefaceRetrieved(
                            typeface: Typeface) {
                            arabicFont = typeface
                            arabicFontBold = Typeface.create(
                                typeface, Typeface.BOLD)
                        }
                        override fun onTypefaceRequestFailed(
                            reason: Int) { }
                    }, Handler(Looper.getMainLooper()))
            } catch (e: Exception) { }
        }
        /** Real drawn vector-style icons (never emoji, never a
         *  blank box): image, search, home, heart, cart, chart,
         *  history, star, settings, spark. */
        fun iconDrawable(kind: String, sizePx: Int = 56): Drawable {
            return object : Drawable() {
                private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                    .apply { color = Color.WHITE
                        style = Paint.Style.STROKE
                        strokeWidth = sizePx * 0.09f
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND }
                private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
                    .apply { color = gold
                        style = Paint.Style.FILL }
                override fun draw(canvas: Canvas) {
                    val w = bounds.width().toFloat()
                    val h = bounds.height().toFloat()
                    val u = minOf(w, h) / 24f
                    fun pt(x: Float, y: Float) =
                        android.graphics.PointF(x * u, y * u)
                    when (kind) {
                        "search" -> {
                            canvas.drawCircle(10.5f * u, 10.5f * u,
                                6.5f * u, paint)
                            canvas.drawLine(15.5f * u, 15.5f * u,
                                21f * u, 21f * u, paint) }
                        "home" -> {
                            val p = Path()
                            p.moveTo(3f * u, 11f * u)
                            p.lineTo(12f * u, 3f * u)
                            p.lineTo(21f * u, 11f * u)
                            p.lineTo(19f * u, 11f * u)
                            p.lineTo(19f * u, 21f * u)
                            p.lineTo(5f * u, 21f * u)
                            p.lineTo(5f * u, 11f * u)
                            p.close(); canvas.drawPath(p, paint) }
                        "heart" -> {
                            val p = Path()
                            p.moveTo(12f * u, 20f * u)
                            p.cubicTo(4f * u, 14f * u, 3f * u,
                                9f * u, 6.5f * u, 5.5f * u)
                            p.cubicTo(9f * u, 3f * u, 12f * u,
                                5f * u, 12f * u, 7f * u)
                            p.cubicTo(12f * u, 5f * u, 15f * u,
                                3f * u, 17.5f * u, 5.5f * u)
                            p.cubicTo(21f * u, 9f * u, 20f * u,
                                14f * u, 12f * u, 20f * u)
                            canvas.drawPath(p, paint) }
                        "cart" -> {
                            canvas.drawLine(2f * u, 3f * u,
                                5f * u, 3f * u, paint)
                            canvas.drawLine(5f * u, 3f * u,
                                7f * u, 16f * u, paint)
                            canvas.drawLine(7f * u, 16f * u,
                                19f * u, 16f * u, paint)
                            canvas.drawLine(19f * u, 16f * u,
                                21f * u, 7f * u, paint)
                            canvas.drawLine(5.5f * u, 7f * u,
                                21f * u, 7f * u, paint)
                            canvas.drawCircle(8f * u, 20f * u,
                                1.6f * u, fill)
                            canvas.drawCircle(17f * u, 20f * u,
                                1.6f * u, fill) }
                        "chart" -> {
                            canvas.drawLine(4f * u, 20f * u,
                                20f * u, 20f * u, paint)
                            listOf(7f to 12f, 12f to 6f, 17f to 15f)
                                .forEach { (x, top) ->
                                    canvas.drawLine(x * u, 20f * u,
                                        x * u, top * u, paint) } }
                        "history" -> {
                            canvas.drawArc(RectF(4f * u, 4f * u,
                                20f * u, 20f * u), 40f, 300f,
                                false, paint)
                            canvas.drawLine(12f * u, 8f * u,
                                12f * u, 12f * u, paint)
                            canvas.drawLine(12f * u, 12f * u,
                                16f * u, 14f * u, paint) }
                        "star" -> {
                            val p = Path()
                            for (i in 0 until 10) {
                                val r = if (i % 2 == 0) 9f else 4f
                                val a = Math.toRadians(
                                    -90.0 + i * 36.0)
                                val x = 12f + r *
                                    kotlin.math.cos(a).toFloat()
                                val y = 12f + r *
                                    kotlin.math.sin(a).toFloat()
                                if (i == 0) p.moveTo(x * u, y * u)
                                else p.lineTo(x * u, y * u) }
                            p.close(); canvas.drawPath(p, fill) }
                        "image" -> {
                            canvas.drawRoundRect(RectF(3f * u,
                                5f * u, 21f * u, 19f * u),
                                2f * u, 2f * u, paint)
                            canvas.drawCircle(8.5f * u, 10f * u,
                                1.8f * u, fill)
                            val p = Path()
                            p.moveTo(4f * u, 18f * u)
                            p.lineTo(10f * u, 12f * u)
                            p.lineTo(14f * u, 16f * u)
                            p.lineTo(17f * u, 13f * u)
                            p.lineTo(20f * u, 18f * u)
                            canvas.drawPath(p, paint) }
                        else -> {
                            val p = Path()
                            p.moveTo(12f * u, 2f * u)
                            p.lineTo(14.5f * u, 9.5f * u)
                            p.lineTo(22f * u, 12f * u)
                            p.lineTo(14.5f * u, 14.5f * u)
                            p.lineTo(12f * u, 22f * u)
                            p.lineTo(9.5f * u, 14.5f * u)
                            p.lineTo(2f * u, 12f * u)
                            p.lineTo(9.5f * u, 9.5f * u)
                            p.close(); canvas.drawPath(p, fill) }
                    }
                }
                override fun setAlpha(alpha: Int) {
                    paint.alpha = alpha; fill.alpha = alpha }
                override fun setColorFilter(
                    cf: android.graphics.ColorFilter?) {
                    paint.colorFilter = cf; fill.colorFilter = cf }
                override fun getOpacity(): Int =
                    android.graphics.PixelFormat.TRANSLUCENT
                override fun getIntrinsicWidth() = sizePx
                override fun getIntrinsicHeight() = sizePx
            }
        }
        fun card(): GradientDrawable = GradientDrawable().apply {
            setColor(surface); cornerRadius = radius
            setStroke(2, Color.rgb(70, 38, 48))
        }
        fun primary(): GradientDrawable = GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(accent, Color.rgb(150, 10, 45))).apply {
            cornerRadius = radius }
        fun ghost(): GradientDrawable = GradientDrawable().apply {
            setColor(surfaceHigh); cornerRadius = radius
            setStroke(2, Color.rgb(90, 48, 62)) }
        fun input(): GradientDrawable = GradientDrawable().apply {
            setColor(Color.rgb(20, 10, 14)); cornerRadius = 14f
            setStroke(2, Color.rgb(90, 48, 62)) }
        fun hero(): GradientDrawable = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(94, 10, 28), accent,
                Color.rgb(212, 175, 55))).apply { cornerRadius = 28f }
        fun chip(active: Boolean): GradientDrawable =
            GradientDrawable().apply {
                setColor(if (active) accent else surfaceHigh)
                cornerRadius = 999f
                setStroke(2, if (active) gold
                    else Color.rgb(90, 48, 62)) }
        fun art(seed: Int): GradientDrawable {
            val palettes = arrayOf(
                intArrayOf(Color.rgb(94,10,28), accent),
                intArrayOf(Color.rgb(20,40,80), Color.rgb(40,140,220)),
                intArrayOf(Color.rgb(60,30,110), Color.rgb(160,90,255)),
                intArrayOf(Color.rgb(10,80,60), Color.rgb(40,200,150)),
                intArrayOf(Color.rgb(120,70,10), gold),
                intArrayOf(Color.rgb(90,20,70), Color.rgb(255,90,170)))
            val pair = palettes[Math.abs(seed) % palettes.size]
            return GradientDrawable(
                GradientDrawable.Orientation.TL_BR, pair).apply {
                cornerRadius = radius } }
        fun rtl(view: View) { view.layoutDirection = View.LAYOUT_DIRECTION_RTL }
    }
""".trimIndent() + "\n"

/** Permanent design-system tool output: tokens + rules + templates. */
fun crow145DesignSystem(): String =
    "نظام تصميم الغراب الدائم (طبّقه على كل واجهة/تطبيق تبنيه):\n" +
        "• الهوية: خلفية داكنة فخمة #0B0507، سطح #1C1016، أحمر غراب #E01B3C، " +
        "ذهبي #D4AF37، نص أبيض وخافت مقروء، نجاح #9BE7C4.\n" +
        "• التخطيط: RTL كامل، Material 3، مسافات 8/16/24، زوايا 20، " +
        "أهداف لمس ≥48dp، تسلسل بصري: عنوان ثم فعل رئيسي ثم محتوى.\n" +
        "• الخط العربي: Cairo أو Tajawal أو IBM Plex Sans Arabic (مرخصة OFL) " +
        "مدمجة في res/font أو downloadable fonts؛ عناوين عريضة ونص مقروء.\n" +
        "• الحالات: فارغة/تحميل/خطأ/نجاح مصممة كلها، لا شاشة بيضاء أو رمادية.\n" +
        "• القوالب الوظيفية الجاهزة: تحميل يوتيوب (3 شاشات: تحميل بجودة " +
        "وتقدم، قائمة تحميلات، سجل)، ملاحظات (إضافة/حذف/حفظ)، حاسبة كاملة.\n" +
        "• الجودة: كل زر يفعل شيئاً حقيقياً، تحقق من مسار الاستعمال قبل " +
        "التسليم بـapp_quality_gate، وارفض الشاشات الشكلية والقوالب الفارغة."

/** Quality gate verdict for a built app: criteria + real problems. */
fun crow145AppQualityGate(feature: String, filesJson: String): String {
    val criteria = listOf(
        "وظيفة حقيقية كاملة لا وصفاً لها", "كل زر يفعل شيئاً فعلياً",
        "شاشات فعلية وحالات فارغة/تحميل/خطأ", "نظام تصميم الغراب وRTL وMaterial 3",
        "خط عربي مميز مرخص", "بيانات محفوظة عند الحاجة",
        "بناء أخضر قبل ادعاء APK", "لا قالب فارغ ولا شاشة شكلية")
    val problems = if (filesJson.isBlank()) emptyList() else try {
        val o = org.json.JSONObject(filesJson)
        val rawMap = mutableMapOf<String, String>()
        o.keys().forEach { rawMap[it] = o.optString(it) }
        val label145 = rawMap.entries.firstOrNull {
            it.key.endsWith("AndroidManifest.xml") }?.value
            ?.let { Regex("android:label=\"([^\"]+)\"")
                .find(it)?.groupValues?.get(1) }.orEmpty()
        val map = crow19941Repair(rawMap, label145, feature)
        verifyProjectCompleteness(map) +
            crow193QualityProblems(map, feature) +
            crow194PurposeProblems(feature, map) +
            crow19940Problems(feature, map) +
            crow19941LuxuryProblems(feature, map)
    } catch (e: Throwable) { listOf("خطأ بوابة الجودة " +
        "(${e.javaClass.simpleName}): ${e.message}") }
    return buildString {
        append("بوابة جودة التطبيق لوظيفة «$feature»:\n")
        criteria.forEach { append("• $it\n") }
        if (filesJson.isBlank())
            append("أرسل files JSON للمشروع لأفحصه فعلياً قبل التسليم.")
        else if (problems.isEmpty())
            append("✓ اجتاز الفحص البنيوي والوظيفي. يبقى البناء الأخضر واختبار آرام الحي.")
        else append("✗ مرفوض للتسليم: ${problems.joinToString("؛ ")}")
    }
}

// ------------------------------------------------------------------
// 8) Anti-invention guard (آرام's screenshot: asked «أنت ليش غبي» the
//    agent invented a $50 / OpenRouter balance / saved-key story he
//    never said, then apologised and repeated it). A reply may only
//    cite money, balances, keys, providers or things آرام "said"
//    when they exist in his actual words, the real conversation, or
//    a tool result. Otherwise the reviewer rejects it.
// ------------------------------------------------------------------

fun crow145InventedContext(reply: String, userText: String,
                           history: List<String>,
                           evidence: List<String>): List<String> {
    val corpus = crow141Normalize(
        (listOf(userText) + history + evidence).joinToString("\n"))
    val r = crow141Normalize(reply)
    val issues = mutableListOf<String>()
    // Money / balance amounts not present in any real source.
    val money = Regex("""(\d+(?:[.,]\d+)?)\s*(\$|دولار|usd|رصيد)""")
    money.findAll(r).forEach { m ->
        if (!corpus.contains(m.groupValues[1]) &&
            !corpus.contains(m.value.trim()))
            issues += "مبلغ/رصيد مختلق «${m.value.trim()}» لا مصدر له " +
                "من كلام آرام أو المحادثة أو أداة"
    }
    if (r.contains("رصيد") && !corpus.contains("رصيد"))
        issues += "حديث عن رصيد لم يذكره آرام ولا أي أداة"
    // Providers / saved keys آرام never mentioned and no tool proved.
    listOf("openrouter", "اوبن راوتر", "مفتاح محفوظ", "مفتاحك المحفوظ",
        "api key محفوظ").forEach { term ->
        if (r.contains(crow141Normalize(term)) &&
            !corpus.contains(crow141Normalize(term)))
            issues += "مزود/مفتاح مختلق «$term» لم يقله آرام"
    }
    // Attributed speech: «قلتَ لي …» quoting words absent from corpus.
    // Strip diacritics/tatweel first (قلتَ) and allow لي/لنا/عني and a
    // colon between the verb and the quote — the old pattern required
    // the quote immediately after the verb, so «قلتَ لي «…»» slipped.
    val plain = reply.replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
    Regex("""(?:قلت|طلبت مني|ذكرت لي|اخبرتني|أخبرتني)""" +
        """(?:\s+(?:لي|لنا|عني|مني))?\s*[:：]?\s*[«"]([^»"]{4,80})[»"]""")
        .findAll(plain).forEach { m ->
            val quoted = crow141Normalize(m.groupValues[1])
            val words = quoted.split(" ").filter { it.length >= 3 }
            if (words.isNotEmpty() &&
                words.none { corpus.contains(it) })
                issues += "قول منسوب لآرام لم يقله: «${m.groupValues[1]}»"
        }
    return issues.distinct()
}

/** Honest replacement when invention survives the rewrite loop. */
fun crow145InventionCorrection(): String =
    "حقك عليّ يا آرام، كلامي السابق اختلق سياقاً ما قلته أنت ولا " +
        "عندي مصدر له، فألغيه كله. ردّي على كلامك الفعلي فقط، " +
        "وإن قصدك شيئاً ثانياً وضّحه لي وأجاوبك عليه دون اختراع."
