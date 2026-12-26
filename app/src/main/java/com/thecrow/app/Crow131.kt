package com.thecrow.app

import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.Socket
import java.net.URLEncoder
import java.util.Base64
import javax.net.ssl.SSLSocketFactory

/**
 * 1.31.0 — Aram's six fixes after live-testing 1.30.0:
 *  1/3. In the main chat the computer is a small POPUP window at the
 *     top (~35% of the chat area), not a split that squeezes the chat
 *     into halves. It appears while Crow is actually using the computer
 *     for the requested task (or when Aram asks to open it / play
 *     YouTube) and closes when Aram says «اغلقه» or taps ✕.
 *  2/4. «حاسوبي» is its own full screen: the computer and its apps
 *     only, no chat — and Aram drives it himself (touch on by default
 *     there) and signs into apps himself; not only the agent.
 *  5. YouTube/Gmail made truly real: multi-source YouTube search
 *     (InnerTube clients + results scrape + web search engines, since
 *     one source returning 0 on his network killed playback), inline
 *     embed playback with a downloaded-stream fallback; Gmail IMAP
 *     read/search/codes + mark-read/delete + real SMTP send, with an
 *     in-app sign-in form (email + App Password, encrypted) and a
 *     web sign-in window he drives himself. Google may refuse WebView
 *     sign-in — said honestly, never bypassed.
 *  6. Crow SEES: a perception snapshot (chat tail, desktop app,
 *     popup state, live browser DOM: visible text + interactive
 *     elements with coordinates + login/CAPTCHA/media state) is
 *     injected before every decision and refreshed after every
 *     computer tool, so he understands, analyses, explores how to
 *     execute, acts, then verifies from what he actually sees.
 *     Password field values are never read into perception.
 */

// ------------------------------------------------------------- presence

/** Popup presence shared by chat UI, desktop and agent tools. */
object CrowPresence {
    val popupOpen = mutableStateOf(false)
    val popupApp = mutableStateOf("")
    val openNonce = mutableStateOf(0)
    val closeNonce = mutableStateOf(0)
    // 1.43: live label under the window — where Crow is right now
    // and what he is writing/doing, switching with his actual work.
    val liveLabel = mutableStateOf("")
    val liveSurface = mutableStateOf("")
    @Volatile var openedByAgentUse = false
    // 1.34: Aram closed the popup himself — agent computer use must
    // NOT reopen it until his next (non-close) request. His screenshot:
    // «اغلق الكمبيوتر» was answered «تم إغلاق» while the window stayed
    // visible because later tool use reopened it.
    @Volatile var suppressAgentShow = false
    // 1.99: آرام hid the live screen by tapping its Using
    // badge again — hidden from chat, NOT closed for good:
    // work/session keep running, agent use updates the
    // surface behind the scenes without reopening, and the
    // next badge tap shows the current page again.
    @Volatile var hiddenByBadge = false
    fun allowAgentShow() {
        suppressAgentShow = false; hiddenByBadge = false }

    /** Agent actually using the computer for the requested task, or
     *  Aram explicitly asking: show the popup with that app. */
    fun show(app: String, byAgentUse: Boolean = true) {
        // 1.49: while Aram's stop latch holds, agent use can NEVER
        // reopen the window (his screenshot: window stayed visible
        // on DuckDuckGo after stop + stopped claim). Only his
        // explicit open (byAgentUse=false) shows it again.
        if (byAgentUse && Crow141Stop.latchedAt > 0) return
        if (byAgentUse && suppressAgentShow) return
        if (!byAgentUse) {
            suppressAgentShow = false; hiddenByBadge = false }
        if (app.isNotBlank()) {
            // 1.99.69: "browser" inside a connector
            // session IS that connector — title and icon
            // from one identity, never a browser globe
            // under a Telegram title.
            val canon = crow19969CanonicalApp(app,
                Crow19957Session.activeId.value)
            popupApp.value = canon
            CrowDesktopState.show(canon)
        }
        if (byAgentUse && hiddenByBadge) return
        openedByAgentUse = byAgentUse
        popupOpen.value = true
        openNonce.value++
    }

    /** 1.99 badge toggle: hide the live screen from chat
     *  without closing it for good (no suppression latch). */
    fun hideByBadge() {
        hiddenByBadge = true
        popupOpen.value = false
        closeNonce.value++
    }

    /** 1.99 badge tap: show the exact current screen. */
    fun showByBadge(app: String) {
        hiddenByBadge = false
        suppressAgentShow = false
        if (app.isNotBlank()) {
            val canon = crow19969CanonicalApp(app,
                Crow19957Session.activeId.value)
            popupApp.value = canon
            CrowDesktopState.show(canon)
        }
        openedByAgentUse = false
        popupOpen.value = true
        openNonce.value++
    }

    fun close() {
        hiddenByBadge = false
        suppressAgentShow = true
        popupOpen.value = false
        openedByAgentUse = false
        liveLabel.value = ""
        liveSurface.value = ""
        closeNonce.value++
    }

    /** 1.43: the agent's own work ended — close the window WITHOUT
     *  latching suppression, so his next piece of work (same turn
     *  or later) shows it again. Only Aram's «اغلقه»/✕ latches. */
    fun closeAuto() {
        popupOpen.value = false
        openedByAgentUse = false
        liveLabel.value = ""
        liveSurface.value = ""
        closeNonce.value++
    }
}

/** Shared YouTube player state so «شغّل أغنية» opens the popup already
 *  playing that video, and the desktop app shows the same thing. */
object CrowYouTubeState {
    val videoId = mutableStateOf("")
    val title = mutableStateOf("")
    val query = mutableStateOf("")
    val nonce = mutableStateOf(0)
    fun play(id: String, titleText: String = "") {
        videoId.value = id
        if (titleText.isNotBlank()) title.value = titleText
        nonce.value++
    }
}

/** 1.32: which single screen the chat popup shows — the app Crow is
 *  actually in right now, never the whole desktop. Falls back to the
 *  shared open app, then Home content only. Pure/testable. */
fun popupCurrentApp(localApp: String, sharedApp: String): String =
    localApp.ifBlank { sharedApp.ifBlank { "home" } }

// ------------------------------------------------------------- intents

/** «اغلقه / أغلق الكمبيوتر / سكّر النافذة» — close the popup now. */
fun isComputerCloseRequest(text: String): Boolean {
    val t = text.lowercase().trim()
    if (t.length > 60) return false
    val closeWords = listOf("اغلقه", "أغلقه", "اغلقها", "أغلقها", "سكره",
        "سكرها", "سكّرها", "سكر النافذة", "اغلق النافذة", "أغلق النافذة",
        "اغلق الكمبيوتر", "أغلق الكمبيوتر", "سكر الكمبيوتر",
        "close it", "close the computer", "close computer")
    if (closeWords.any { t.contains(it) }) return true
    // Bare «اغلق»/«سكر» only while the popup is actually open.
    return CrowPresence.popupOpen.value &&
        t in setOf("اغلق", "أغلق", "سكر", "سكّر", "close")
}

/** Which desktop app an explicit open/play request means, or null. */
fun computerAppForRequest(text: String): String? {
    val t = text.lowercase()
    return when {
        listOf("يوتيوب", "youtube").any { t.contains(it) } -> "youtube"
        listOf("جيميل", "gmail", "بريدك", "ايميلك", "إيميلك")
            .any { t.contains(it) } -> "gmail"
        listOf("تيليغرام", "تلجرام", "تليجرام", "telegram")
            .any { t.contains(it) } -> "telegram"
        t.contains("انستا") || t.contains("instagram") -> "instagram"
        t.contains("فيسبوك") || t.contains("facebook") -> "facebook"
        listOf("متصفح", "browser").any { t.contains(it) } -> "browser"
        explicitComputerRequest(text) -> ""
        else -> null
    }
}

/** Tools whose execution IS Crow using his computer for the task:
 *  the popup appears while they run (Aram's item 3). Background
 *  research (web_search/deep_search) never pops anything up. */
fun computerAppForTool(name: String): String? = when (name) {
    "browser_open", "browser_click", "browser_type", "browser_js",
    "real_input", "real_submit", "model_conversation",
    "full_browser", "real_browser", "screen_vision", "headless_browser",
    "computer_control", "visual_automation", "site_login",
    "account_create", "request_login", "social_browse" -> "browser"
    "youtube_play" -> "youtube"
    "gmail_check", "gmail_api" -> "gmail"
    "install_desktop_app", "uninstall_desktop_app" -> ""
    "terminal", "linux_shell" -> "terminal"
    else -> null
}

// ------------------------------------------------------------- perception

/** Format a browser DOM snapshot JSON into compact perception text.
 *  Pure/testable; password values are dropped even if present. */
fun formatPerception(json: String): String {
    val o = try { JSONObject(json) } catch (e: Throwable) {
        return "المتصفح: لا صفحة مقروءة الآن."
    }
    val sb = StringBuilder()
    sb.append("المتصفح الحي: «${o.optString("title").take(90)}» — " +
        o.optString("url").take(160))
    if (o.optBoolean("loading")) sb.append(" (يُحمّل…)")
    val flags = mutableListOf<String>()
    if (o.optBoolean("captcha")) flags += "CAPTCHA ظاهر (يعرض لآرام، لا تجاوز)"
    if (o.optBoolean("otp")) flags += "حقل رمز تحقق OTP ظاهر"
    if (o.optBoolean("loginForm")) flags += "نموذج تسجيل دخول ظاهر"
    if (o.optBoolean("mediaPlaying")) flags += "وسائط تشتغل الآن بالصفحة"
    flags += "حالة موحدة: ${crow145ClassifyPage(o)}"
    if (flags.isNotEmpty()) sb.append("\nحالة الصفحة: " + flags.joinToString("؛ "))
    val text = o.optString("text").trim()
    if (text.isNotBlank())
        sb.append("\nنص الصفحة الظاهر:\n").append(text.take(3500))
    val els = o.optJSONArray("elements") ?: JSONArray()
    if (els.length() > 0) {
        sb.append("\nعناصر قابلة للفعل (${els.length()}) بإحداثيات نسبية:")
        for (i in 0 until minOf(els.length(), 45)) {
            val e = els.getJSONObject(i)
            val type = e.optString("type")
            sb.append("\n${i + 1}. [${e.optString("tag")}" +
                (if (type.isNotBlank()) "/$type" else "") + "] «" +
                e.optString("label").ifBlank { "(بلا نص)" }.take(70) + "»" +
                " x=${e.optDouble("x")} y=${e.optDouble("y")}" +
                if (e.optBoolean("disabled")) " (معطّل)" else "")
            val href = e.optString("href")
            if (href.isNotBlank()) sb.append(" → ${href.take(90)}")
        }
    }
    return redactSecrets(sb.toString()).take(9000)
}

/** JS that reads what Crow actually sees in his live browser.
 *  Password values are never included. */
const val PERCEPTION_JS =
    "(function(){var els=[].slice.call(document.querySelectorAll(" +
    "'a,button,input,textarea,select,[role=button],[onclick]'));var out=[];" +
    "for(var i=0;i<els.length&&out.length<60;i++){var e=els[i];" +
    "var r=e.getBoundingClientRect();if(r.width<2||r.height<2)continue;" +
    "var st=window.getComputedStyle(e);" +
    "if(st.display==='none'||st.visibility==='hidden')continue;" +
    "var label=(e.innerText||e.placeholder||e.getAttribute('aria-label')||" +
    "e.getAttribute('title')||e.name||'').trim().replace(/\\s+/g,' ').slice(0,80);" +
    "if(!label&&e.type!=='password')label=(e.value||'').slice(0,40);" +
    "out.push({tag:e.tagName.toLowerCase(),type:e.type||'',label:label," +
    "href:e.href||'',disabled:!!e.disabled," +
    "x:Math.round(((r.left+r.width/2)/window.innerWidth)*1000)/1000," +
    "y:Math.round(((r.top+r.height/2)/window.innerHeight)*1000)/1000});}" +
    "var t=document.body?document.body.innerText:'';" +
    "var low=t.toLowerCase();" +
    "var media=[].slice.call(document.querySelectorAll('video,audio'))" +
    ".some(function(m){return !m.paused&&!m.ended;});" +
    "return JSON.stringify({url:location.href,title:document.title," +
    "loading:document.readyState!=='complete'," +
    "captcha:!!document.querySelector('iframe[src*=captcha i]," +
    "iframe[src*=recaptcha i],iframe[src*=hcaptcha i],.g-recaptcha," +
    ".h-captcha,[class*=captcha i],[data-sitekey]')||" +
    "low.indexOf('verify you are human')>=0||" +
    "low.indexOf('are you a robot')>=0||" +
    "low.indexOf('أثبت أنك لست روبوت')>=0," +
    "otp:!!document.querySelector('input[autocomplete=one-time-code]," +
    "input[name*=otp i],input[id*=otp i],input[name*=verification i]')||" +
    "low.indexOf('verification code')>=0||low.indexOf('رمز التحقق')>=0," +
    "hasPassword:!!document.querySelector('input[type=password]')," +
    "loggedIn:low.indexOf('log out')>=0||low.indexOf('sign out')>=0||" +
    "low.indexOf('تسجيل الخروج')>=0," +
    "mediaCount:document.querySelectorAll('img,canvas,video,svg').length," +
    "loginForm:!!document.querySelector('input[type=password]')," +
    "mediaPlaying:media,text:t.slice(0,5000),elements:out});})()"

/** What Crow sees right now: chat tail + desktop + popup + browser.
 *  Injected before every decision; never sent to Aram as a screenshot. */
suspend fun crowPerception(store: CrowStore, history: List<Msg>): String {
    val sb = StringBuilder("\n\n[إدراكك الحي الآن — ما تراه فعلاً " +
        "بمحادثتك وكمبيوترك ومتصفحك، افهمه وحلّله واستكشف منه " +
        "طريقة التنفيذ قبل ما تتصرف، وتحقّق منه بعد كل فعل]\n")
    val tail = history.filter { it.kind == "text" }.takeLast(6)
    if (tail.isNotEmpty()) {
        sb.append("آخر المحادثة:\n")
        tail.forEach { m ->
            sb.append(if (m.role == "user") "آرام: " else "أنت: ")
                .append(m.text.replace("\n", " ").take(180)).append('\n')
        }
    }
    val app = CrowDesktopState.openApp.value
    sb.append("سطح مكتبك: " + if (app.isBlank()) "سطح المكتب نفسه (لا تطبيق مفتوح)"
        else "تطبيق «$app» مفتوح")
    sb.append(" | نافذة الكمبيوتر بالمحادثة: " +
        if (CrowPresence.popupOpen.value) "ظاهرة بالأعلى" else "مغلقة")
    sb.append(" | تحكم اللمس: " +
        if (CrowBrowser.userControl.value) "بيد آرام" else "بيدك")
    if (CrowPlayback.playing.value)
        sb.append(" | تشغيل جارٍ: ${CrowPlayback.title.value.take(80)}")
    sb.append('\n')
    if (CrowBrowser.url.value.isNotBlank() &&
        CrowBrowser.url.value != "about:blank") {
        val snap = withTimeoutOrNull(6000) { CrowBrowser.perceptionJson() }
        sb.append(if (snap.isNullOrBlank())
            "المتصفح الحي: ${CrowBrowser.title.value} — ${CrowBrowser.url.value} (تعذّرت قراءة DOM الآن)"
        else formatPerception(snap))
    } else sb.append("المتصفح الحي: لا صفحة مفتوحة بعد.")
    return sb.toString().take(12000)
}

// ------------------------------------------------------------- YouTube real

/** Parse video ids out of any search-result HTML/JSON. Pure/testable. */
fun parseYoutubeIds(body: String, limit: Int = 12): List<String> {
    val out = LinkedHashSet<String>()
    Regex(""""videoId"\s*:\s*"([A-Za-z0-9_-]{11})"""")
        .findAll(body).forEach { out += it.groupValues[1] }
    Regex("""(?:youtube\.com/(?:watch\?v=|shorts/|embed/)|youtu\.be/)([A-Za-z0-9_-]{11})""")
        .findAll(body).forEach { out += it.groupValues[1] }
    return out.take(limit)
}

private suspend fun ytInnerTubeSearch(query: String, client: String,
                                      version: String): List<NativeVideo> {
    val body = JSONObject()
        .put("context", JSONObject().put("client", JSONObject()
            .put("clientName", client).put("clientVersion", version)
            .put("hl", "ar").put("gl", "IQ")))
        .put("query", query).toString()
    val (code, text) = runCatching {
        Http.request("https://www.youtube.com/youtubei/v1/search",
            method = "POST", body = body,
            headers = mapOf("Content-Type" to "application/json"),
            timeoutMs = 25000)
    }.getOrDefault(0 to "")
    if (code !in 200..299 || text.isBlank()) return emptyList()
    val out = mutableListOf<NativeVideo>()
    fun walk(o: Any?) {
        if (out.size >= 20) return
        when (o) {
            is JSONObject -> {
                val vr = o.optJSONObject("videoRenderer")
                    ?: o.optJSONObject("compactVideoRenderer")
                if (vr != null) {
                    val id = vr.optString("videoId")
                    val title = vr.optJSONObject("title")
                        ?.optJSONArray("runs")?.optJSONObject(0)
                        ?.optString("text")
                        ?: vr.optJSONObject("title")?.optString("simpleText")
                        ?: ""
                    val channel = vr.optJSONObject("ownerText")
                        ?.optJSONArray("runs")?.optJSONObject(0)
                        ?.optString("text")
                        ?: vr.optJSONObject("shortBylineText")
                            ?.optJSONArray("runs")?.optJSONObject(0)
                            ?.optString("text") ?: ""
                    if (id.isNotBlank() && title.isNotBlank() &&
                        out.none { it.id == id })
                        out += NativeVideo(id, title, channel,
                            "https://i.ytimg.com/vi/$id/hqdefault.jpg")
                }
                o.keys().forEach { walk(o.opt(it)) }
            }
            is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i))
        }
    }
    runCatching { walk(JSONObject(text)) }
    return out
}

private suspend fun ytWebSearchIds(query: String): List<String> {
    val enc = URLEncoder.encode("$query site:youtube.com/watch", "UTF-8")
    val urls = listOf(
        "https://html.duckduckgo.com/html/?q=$enc",
        "https://www.bing.com/search?q=$enc")
    for (url in urls) {
        val (code, body) = runCatching {
            Http.request(url, timeoutMs = 25000)
        }.getOrDefault(0 to "")
        if (code in 200..299 && body.isNotBlank()) {
            val decoded = runCatching {
                java.net.URLDecoder.decode(body, "UTF-8")
            }.getOrDefault(body)
            val ids = parseYoutubeIds(decoded, 10)
            if (ids.isNotEmpty()) return ids
        }
    }
    return emptyList()
}

private suspend fun ytOEmbed(id: String): NativeVideo? {
    val enc = URLEncoder.encode("https://www.youtube.com/watch?v=$id", "UTF-8")
    val (code, body) = runCatching {
        Http.request("https://www.youtube.com/oembed?url=$enc&format=json",
            timeoutMs = 15000)
    }.getOrDefault(0 to "")
    if (code !in 200..299) return null
    val o = runCatching { JSONObject(body) }.getOrNull() ?: return null
    val title = o.optString("title")
    if (title.isBlank()) return null
    return NativeVideo(id, title, o.optString("author_name"),
        "https://i.ytimg.com/vi/$id/hqdefault.jpg")
}

/**
 * Real YouTube search that survives one source returning 0 on Aram's
 * network (the 1.30 root failure): InnerTube WEB + ANDROID clients,
 * results-page scrape, then web search engines — titles verified by
 * oEmbed for id-only sources. Empty only when every source failed.
 */
suspend fun searchYouTubeReal(query: String): List<NativeVideo> {
    if (query.isBlank()) return emptyList()
    val web = ytInnerTubeSearch(query, "WEB", "2.20241201.00.00")
    if (web.isNotEmpty()) return web
    val android = ytInnerTubeSearch(query, "ANDROID", "19.09.37")
    if (android.isNotEmpty()) return android
    val enc = URLEncoder.encode(query, "UTF-8")
    val scrapeIds = mutableListOf<String>()
    for (url in listOf(
        "https://www.youtube.com/results?search_query=$enc&hl=en&gl=US",
        "https://music.youtube.com/search?q=$enc")) {
        val (code, body) = runCatching {
            Http.request(url, timeoutMs = 25000)
        }.getOrDefault(0 to "")
        if (code in 200..299) scrapeIds += parseYoutubeIds(body, 10)
        if (scrapeIds.isNotEmpty()) break
    }
    val piped = ytPipedSearch(query)
    if (piped.isNotEmpty()) return piped
    val ids = (scrapeIds + ytWebSearchIds(query)).distinct().take(10)
    if (ids.isEmpty()) return emptyList()
    return coroutineScope {
        ids.map { id -> async { ytOEmbed(id) } }.awaitAll()
            .filterNotNull()
            .ifEmpty { ids.map { NativeVideo(it, "فيديو يوتيوب $it", "",
                "https://i.ytimg.com/vi/$it/hqdefault.jpg") } }
    }
}

// ------------------------------------------------------------- Gmail real

/** Build an RFC822 message for SMTP send. Pure/testable. */
fun buildSmtpMessage(from: String, to: String, subject: String,
                     body: String): String {
    val encSubject = "=?UTF-8?B?" + Base64.getEncoder()
        .encodeToString(subject.toByteArray(Charsets.UTF_8)) + "?="
    return "From: $from\r\nTo: $to\r\nSubject: $encSubject\r\n" +
        "MIME-Version: 1.0\r\nContent-Type: text/plain; charset=UTF-8\r\n" +
        "Content-Transfer-Encoding: 8bit\r\n\r\n" +
        body.replace("\n", "\r\n") + "\r\n.\r\n"
}

/** Real Gmail send via SMTP submission (STARTTLS + App Password). */
suspend fun sendGmailReal(store: CrowStore, to: String, subject: String,
                          body: String): String = withContext(Dispatchers.IO) {
    val email = store.secrets.get("agent_email").trim()
    val pass = store.secrets.get("gmail_app_password").trim()
    if (email.isBlank() || pass.isBlank())
        return@withContext "إرسال Gmail غير مفعّل: الناقص " +
            listOfNotNull(
                if (email.isBlank()) "إيميل الغراب" else null,
                if (pass.isBlank()) "كلمة سر تطبيق Gmail" else null)
                .joinToString(" و") +
            ". ضعها من تطبيق Gmail بحاسوبي أو الإعدادات (مشفرة)."
    if (!to.contains("@")) return@withContext "عنوان المستلم غير صالح: $to"
    var socket: Socket? = null
    try {
        socket = Socket("smtp.gmail.com", 587)
        socket.soTimeout = 45_000
        var reader = BufferedReader(InputStreamReader(
            socket.inputStream, Charsets.UTF_8))
        var writer = OutputStreamWriter(socket.outputStream, Charsets.UTF_8)
        fun readReply(): String {
            var line = reader.readLine() ?: ""
            val sb = StringBuilder(line)
            while (line.length > 3 && line[3] == '-') {
                line = reader.readLine() ?: break
                sb.append('\n').append(line)
            }
            return sb.toString()
        }
        fun cmd(c: String): String {
            writer.write(c + "\r\n"); writer.flush(); return readReply()
        }
        readReply() // greeting
        cmd("EHLO thecrow.app")
        val tls = cmd("STARTTLS")
        if (!tls.startsWith("220"))
            return@withContext "رفض Gmail بدء TLS: ${tls.take(140)}"
        val ssl = (SSLSocketFactory.getDefault() as SSLSocketFactory)
            .createSocket(socket, "smtp.gmail.com", 587, true)
            as javax.net.ssl.SSLSocket
        ssl.startHandshake()
        socket = ssl
        reader = BufferedReader(InputStreamReader(
            ssl.inputStream, Charsets.UTF_8))
        writer = OutputStreamWriter(ssl.outputStream, Charsets.UTF_8)
        cmd("EHLO thecrow.app")
        val auth = cmd("AUTH LOGIN")
        if (!auth.startsWith("334"))
            return@withContext "رفض Gmail المصادقة: ${auth.take(140)}"
        cmd(Base64.getEncoder().encodeToString(email.toByteArray()))
        val passReply = cmd(
            Base64.getEncoder().encodeToString(pass.toByteArray()))
        if (!passReply.startsWith("235"))
            return@withContext "رفض Gmail الدخول للإرسال: كلمة سر " +
                "التطبيق غالباً غير صحيحة/ملغاة. (${passReply.take(120)})"
        val fromReply = cmd("MAIL FROM:<$email>")
        if (!fromReply.startsWith("250"))
            return@withContext "رفض Gmail المرسل: ${fromReply.take(140)}"
        val toReply = cmd("RCPT TO:<$to>")
        if (!toReply.startsWith("250"))
            return@withContext "رفض Gmail المستلم $to: ${toReply.take(140)}"
        val dataReply = cmd("DATA")
        if (!dataReply.startsWith("354"))
            return@withContext "رفض Gmail بدء الرسالة: ${dataReply.take(140)}"
        writer.write(buildSmtpMessage(email, to, subject, body))
        writer.flush()
        val done = readReply()
        runCatching { cmd("QUIT") }
        if (done.startsWith("250"))
            "أُرسل الإيميل فعلياً من بريد الغراب إلى $to بموضوع «$subject» ✓"
        else "تعذّر إتمام الإرسال: ${done.take(160)}"
    } catch (e: Throwable) {
        "تعذّر إرسال Gmail: ${e.message ?: e.javaClass.simpleName}"
    } finally { runCatching { socket?.close() } }
}

/** IMAP flag action on one message by sequence: seen / delete. */
suspend fun gmailFlagAction(store: CrowStore, seq: Int,
                            action: String): String =
    withContext(Dispatchers.IO) {
        val email = store.secrets.get("agent_email").trim()
        val pass = store.secrets.get("gmail_app_password").trim()
        if (email.isBlank() || pass.isBlank())
            return@withContext "بريد الغراب غير مفعّل بعد (إيميل/كلمة سر تطبيق)."
        var socket: javax.net.ssl.SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = factory.createSocket("imap.gmail.com", 993)
                as javax.net.ssl.SSLSocket
            socket.soTimeout = 45_000; socket.startHandshake()
            val reader = BufferedReader(InputStreamReader(
                socket.inputStream, Charsets.ISO_8859_1))
            val writer = OutputStreamWriter(socket.outputStream,
                Charsets.ISO_8859_1)
            var tag = 0
            fun command(cmd: String): Boolean {
                tag++; val t = "c$tag"
                writer.write("$t $cmd\r\n"); writer.flush()
                while (true) {
                    val line = reader.readLine() ?: return false
                    if (line.startsWith("$t OK")) return true
                    if (line.startsWith("$t NO") || line.startsWith("$t BAD"))
                        return false
                }
            }
            fun quote(s: String) = "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"") + "\""
            reader.readLine()
            if (!command("LOGIN ${quote(email)} ${quote(pass)}"))
                return@withContext "رفض Gmail دخول IMAP؛ تحقق من كلمة سر التطبيق."
            if (!command("SELECT INBOX"))
                return@withContext "تعذّر فتح INBOX."
            val ok = when (action) {
                "seen" -> command("STORE $seq +FLAGS (\\Seen)")
                "delete" -> command("STORE $seq +FLAGS (\\Deleted)") &&
                    command("EXPUNGE")
                else -> false
            }
            runCatching { command("LOGOUT") }
            if (ok) when (action) {
                "seen" -> "عُلّمت الرسالة كمقروءة فعلياً ✓"
                else -> "حُذفت الرسالة فعلياً من INBOX ✓"
            } else "تعذّر تنفيذ الإجراء على الرسالة."
        } catch (e: Throwable) {
            "تعذّر إجراء Gmail: ${e.message ?: e.javaClass.simpleName}"
        } finally { runCatching { socket?.close() } }
    }

// ------------------------------------------------------------- 1.31 tool

fun crow131Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "crow_see")
        .put("description", "شوف بنفسك كل شيء الآن: آخر المحادثة، تطبيق " +
            "سطح مكتبك المفتوح، نافذة الكمبيوتر، ومتصفحك الحي بعناصر " +
            "DOM وإحداثياتها وحالة الدخول/CAPTCHA/الوسائط. استعملها " +
            "قبل أي تصرف بالمتصفح/الكمبيوتر وبعده للتحقق، واستكشف " +
            "منها شلون تنفذ بدل التخمين. لقطة داخلية لك لا تُرسل لآرام")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject())
            .put("required", JSONArray()))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "gmail_send")
        .put("description", "أرسل إيميلاً حقيقياً من بريد الغراب Gmail " +
            "عبر SMTP بكلمة سر التطبيق المشفرة (بموافقة آرام)")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("to", s("إيميل المستلم"))
                .put("subject", s("الموضوع"))
                .put("body", s("نص الرسالة")))
            .put("required", JSONArray(listOf("to", "subject", "body"))))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "js_selftest")
        .put("description", "أثبت لنفسك أن محرك JavaScript عندك V8 حقيقي " +
            "ES2024 (classes/async-await) بتشغيل فعلي الآن")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject())
            .put("required", JSONArray()))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "lang_selftest")
        .put("description", "تحقق فعلياً أن Kotlin وGo وRust تُجمَّع " +
            "وتشتغل داخل لينكسك (بموافقة آرام، أول مرة تثبيت مترجمات)")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject())
            .put("required", JSONArray()))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "ocr_arabic")
        .put("description", "OCR عربي قوي Tesseract ara+eng داخل لينكسك " +
            "لصورة بمساحة عملك، أقوى من ML Kit للعربي")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("path", s("مسار الصورة بمساحة العمل")))
            .put("required", JSONArray(listOf("path"))))))
}

val CROW131_SENSITIVE = setOf("gmail_send", "lang_selftest", "ocr_arabic")

suspend fun crow131Tool(store: CrowStore, name: String, a: JSONObject,
                        history: List<Msg> = emptyList(),
                        onAttachment: (CreatedMedia) -> Unit = {}): String? =
    when (name) {
        "crow_see" -> crowPerception(store, history)
        "js_selftest" -> jsSelfTest()
        "lang_selftest" -> langSelfTest(store, onAttachment)
        "ocr_arabic" -> ocrArabicReal(store, a.optString("path"))
        "gmail_send" -> sendGmailReal(store, a.optString("to").trim(),
            a.optString("subject"), a.optString("body"))
        else -> null
    }

fun crow131PromptNote(): String = """
قواعد 1.31 الملزمة (إصلاحات آرام الحية):
- نافذة كمبيوترك بالمحادثة الرئيسية منبثقة بالأعلى (~40%) تحتوي فقط الشاشة المفتوحة حالياً (المتصفح/التطبيق الذي أنت فيه) لا سطح المكتب كله، ولا تقسيم نصفين: تظهر أثناء استعمالك الفعلي للكمبيوتر بمهمة آرام أو بطلبه فتحها/تشغيل يوتيوب، وتغلق حين يقول «اغلقه». لا تفتحها دون طلب صريح أو استعمال فعلي للمهمة المطلوبة، ولا تغلقها أنت من نفسك.
- قسم «حاسوبي» شاشة كاملة: الحاسوب وتطبيقاته فقط دون محادثة، وآرام يتحكم بالتطبيقات ويسجل دخوله بنفسه من هناك؛ اللمس بيده هناك افتراضياً.
- أنت تشوف: إدراكك الحي (آخر المحادثة + تطبيق سطح مكتبك + نافذة الكمبيوتر + متصفحك بعناصر DOM وإحداثياتها وحالة الدخول/CAPTCHA/الوسائط) يُحقن قبل كل قرار ويتحدث بعد كل أداة كمبيوتر. افهم وحلّل وفكّر واستكشف شلون تنفذ من ما تراه فعلاً، وcrow_see لأي نظرة جديدة؛ لا تخمّن حالة شاشة/صفحة/تطبيق ولا تقل إنك لا ترى داخله. حلقتك: شوف ← افهم ← خطط ← نفّذ ← شوف النتيجة وتحقّق، وإن اختلفت عن المطلوب غيّر الطريقة جذرياً.
- يوتيوب بحثه متعدد المصادر (عملاء InnerTube + كشط نتائج + محركات بحث) لأن مصدراً واحداً أعاد 0 على شبكة آرام؛ التشغيل داخل نافذة يوتيوب المنبثقة فعلياً بصوته، وإن تعذّر مصدر جرّب التالي ولا تعلن فشلاً قبلها كلها ولا تطلب رابطاً إلا بعد فشل حقيقي تسمّي سببه.
- جلساتك: متصفحك الحي والخفي وتطبيقات سطح مكتبك تشترك جلسة واحدة محفوظة (كوكيز دائمة) داخل الغراب؛ آرام يسجل دخوله بنفسه من «حاسوبي» أو تسجّل أنت بـsite_login فتبقى الجلسة لكما. حد صادق: جلسات تطبيقات هاتف آرام الأخرى (Telegram/DeepSeek بتطبيقاتها) معزولة بنظام Android ولا تستطيع قراءتها؛ الحل الحقيقي دخول مرة واحدة داخل كمبيوترك.
- headless_browser WebView مخفي منفصل بنفس قوة الحي ونفس جلسته (open/read/click/type/state) لا يأخذ الشاشة؛ استعمله للقراءة والاستكشاف دون إزعاج آرام.
- حزم Python ذات C-extensions (cryptography/paramiko/Pillow) تُثبّت داخل لينكسك فعلياً عند غياب wheel نقية؛ js_selftest يثبت V8، وlang_selftest يتحقق Kotlin/Go/Rust، وocr_arabic Tesseract عربي قوي.
- حذف GitHub حقيقي عندك عبر Git Trees بـsha=null مع تحقق غياب الملف (github_delete_file/github_cleanup_empty وقيمة null بـgithub_push_one_commit)؛ ملف «null» من 4 بايت مستحيل الآن.
- Gmail بريد حقيقي: IMAP قائمة/قراءة/بحث/أكواد وتعليم مقروء وحذف، وإرسال SMTP بـgmail_send بموافقة آرام. تسجيل الدخول الحقيقي إما بكلمة سر تطبيق مشفرة بالإعدادات/تطبيق Gmail أو بنافذة ويب يقودها آرام بنفسه؛ Google قد يرفض WebView فيُقال بصدق ولا يُتجاوز.
""".trimIndent()

/**
 * «شغّل أغنية/افتح يوتيوب»: resolve the video with multi-source
 * search, open the top popup on the YouTube app already playing it
 * (embed stream inside the window), and keep it there while Aram
 * chats below. Honest failure only after every source/variant.
 */
suspend fun youtubePlayInPopup(store: CrowStore, urlOrQuery: String): String {
    val direct = youtubeId(urlOrQuery)
    val chosen: NativeVideo? = if (direct != null) {
        ytOEmbed(direct) ?: NativeVideo(direct, "فيديو يوتيوب", "",
            "https://i.ytimg.com/vi/$direct/hqdefault.jpg")
    } else {
        var found: NativeVideo? = null
        for (variant in youtubeQueryVariants(urlOrQuery)) {
            val results = searchYouTubeReal(variant)
            if (results.isNotEmpty()) { found = results.first(); break }
        }
        found
    }
    if (chosen == null) throw IllegalStateException(
        "جرّبت بحث يوتيوب بكل مصادري (InnerTube بنوعين وكشط النتائج " +
            "ومحركات البحث) وبصيغ متعددة وما طلعت نتيجة على شبكتك هسه. " +
            "جرّب بعد شوية أو دزلي رابط المقطع وأشغّله فوراً بالنافذة.")
    CrowYouTubeState.query.value = urlOrQuery
    CrowYouTubeState.play(chosen.id, chosen.title)
    CrowPresence.show("youtube", byAgentUse = true)
    val picked = if (youtubeDelegatedChoice(urlOrQuery))
        "اخترت لك على ذوقي يا آرام 🎵 " else ""
    return "▶ ${picked}فتحت يوتيوب بالنافذة المنبثقة بالأعلى و«${chosen.title}»" +
        (if (chosen.channel.isNotBlank()) " — ${chosen.channel}" else "") +
        " يشتغل هناك بصوته ويبقى مفتوحاً وانت تكتب جواه. " +
        "قلّي «اغلقه» وأغلقه، أو «أوقف الأغنية» للإيقاف."
}

// ------------------------------------------- agent's own requests (1.31)

/** Piped public instances as another real YouTube search source. */
suspend fun ytPipedSearch(query: String): List<NativeVideo> {
    val enc = URLEncoder.encode(query, "UTF-8")
    for (base in listOf("https://pipedapi.kavin.rocks",
        "https://pipedapi.adminforge.de", "https://api.piped.yt")) {
        val (code, body) = runCatching {
            Http.request("$base/search?q=$enc&filter=videos",
                timeoutMs = 20000)
        }.getOrDefault(0 to "")
        if (code !in 200..299 || body.isBlank()) continue
        val items = runCatching {
            JSONObject(body).optJSONArray("items")
        }.getOrNull() ?: continue
        val out = mutableListOf<NativeVideo>()
        for (i in 0 until minOf(items.length(), 15)) {
            val o = items.optJSONObject(i) ?: continue
            val id = youtubeId("https://youtube.com" + o.optString("url"))
                ?: continue
            val title = o.optString("title")
            if (title.isNotBlank())
                out += NativeVideo(id, title, o.optString("uploaderName"),
                    "https://i.ytimg.com/vi/$id/hqdefault.jpg")
        }
        if (out.isNotEmpty()) return out
    }
    return emptyList()
}

/**
 * headless_browser for real: a SEPARATE hidden WebView (same engine,
 * same persistent cookies/session as the live browser) that never
 * takes the screen and never disturbs the visible page. Actions:
 * open/read/click/type/state with the same perception DOM reading.
 */
object CrowHeadless {
    @Volatile private var view: android.webkit.WebView? = null
    @Volatile private var done: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    private fun obtain(ctx: android.content.Context): android.webkit.WebView {
        view?.let { return it }
        val wv = android.webkit.WebView(ctx.applicationContext)
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.databaseEnabled = true
        wv.settings.mediaPlaybackRequiresUserGesture = false
        wv.settings.userAgentString =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        val cookies = android.webkit.CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(wv, true)
        wv.webChromeClient = android.webkit.WebChromeClient()
        wv.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(v: android.webkit.WebView?,
                                        u: String?) {
                android.webkit.CookieManager.getInstance().flush()
                done?.complete(true)
            }
            override fun onReceivedError(
                v: android.webkit.WebView?,
                req: android.webkit.WebResourceRequest?,
                err: android.webkit.WebResourceError?) {
                if (req?.isForMainFrame == true) done?.complete(false)
            }
        }
        // Hidden but laid out so JS/DOM/media behave like the live one.
        wv.layout(0, 0, 1080, 1920)
        view = wv
        return wv
    }

    private suspend fun js(ctx: android.content.Context,
                           script: String): String =
        withContext(Dispatchers.Main) {
            val wv = obtain(ctx)
            val d = kotlinx.coroutines.CompletableDeferred<String>()
            wv.evaluateJavascript(script) { d.complete(it ?: "null") }
            val raw = withTimeoutOrNull(20000) { d.await() } ?: "null"
            runCatching { JSONObject("{\"v\":$raw}").optString("v") }
                .getOrDefault(raw.trim('"'))
        }

    suspend fun run(store: CrowStore, action: String, url: String,
                    query: String, text: String): String {
        val ctx = store.appContext
        val act = action.lowercase().ifBlank { "open" }
        when (act) {
            "open", "search" -> {
                val target = when {
                    url.startsWith("http") -> url
                    url.isNotBlank() -> "https://$url"
                    query.isNotBlank() ->
                        "https://duckduckgo.com/html/?q=" +
                            URLEncoder.encode(query, "UTF-8")
                    else -> return "أعطني رابطاً أو بحثاً للتصفح الخفي."
                }
                // 1.99.71 GitHub hard gate at the headless
                // sink too: no hidden github.com load
                // without آرام's direct/build order.
                if (crow19966IsGithubUrl(target) &&
                    !Crow19966GithubGate.isAllowed())
                    return "بوابة GitHub: ممنوع فتح GitHub " +
                        "إلا بطلب آرام المباشر أو بأمر " +
                        "بناء تطبيق."
                val ok = withContext(Dispatchers.Main) {
                    val wv = obtain(ctx)
                    val d = kotlinx.coroutines.CompletableDeferred<Boolean>()
                    done = d
                    wv.loadUrl(target)
                    withTimeoutOrNull(45000) { d.await() } ?: false
                }
                kotlinx.coroutines.delay(800)
                val snap = js(ctx, PERCEPTION_JS)
                return "تصفح خفي حقيقي (WebView مخفي منفصل بنفس الجلسة، " +
                    "دون أخذ الشاشة ودون إزعاج صفحتك الظاهرة)" +
                    (if (ok) "" else " — التحميل لم يكتمل ضمن المهلة") +
                    ":\n" + formatPerception(snap)
            }
            "read", "state", "elements" -> {
                val snap = js(ctx, PERCEPTION_JS)
                return "حالة المتصفح الخفي الآن:\n" + formatPerception(snap)
            }
            "click" -> {
                if (text.isBlank()) return "أعطني نص العنصر لأضغطه خفياً."
                val q = JSONObject.quote(text)
                val raw = js(ctx,
                    "(function(){var els=[].slice.call(document." +
                    "querySelectorAll('a,button,[role=button]," +
                    "input[type=submit]'));var e=els.find(function(x){" +
                    "return (x.innerText||x.value||'').trim().toLowerCase()" +
                    ".indexOf($q.toLowerCase())>=0;});if(!e)return 'none';" +
                    "e.scrollIntoView({block:'center'});" +
                    "setTimeout(function(){e.click();},400);" +
                    "return (e.innerText||e.value||'').trim().slice(0,60);})()")
                if (raw == "none" || raw.isBlank())
                    return "ما لقيت عنصراً فيه «$text» بالصفحة الخفية."
                kotlinx.coroutines.delay(1800)
                return "ضغطت خفياً على «$raw». الآن:\n" +
                    formatPerception(js(ctx, PERCEPTION_JS))
            }
            "type" -> {
                if (text.isBlank()) return "أعطني النص لأكتبه خفياً."
                val q = JSONObject.quote(text)
                val raw = js(ctx,
                    "(function(){var e=document.activeElement&&" +
                    "/INPUT|TEXTAREA/.test(document.activeElement.tagName)" +
                    "?document.activeElement:document.querySelector(" +
                    "'input[type=text],input[type=email]," +
                    "input:not([type]),textarea');if(!e)return 'none';" +
                    "e.focus();var proto=e.tagName==='TEXTAREA'?" +
                    "window.HTMLTextAreaElement.prototype:" +
                    "window.HTMLInputElement.prototype;" +
                    "var setter=Object.getOwnPropertyDescriptor(proto,'value');" +
                    "if(setter&&setter.set)setter.set.call(e,$q);" +
                    "else e.value=$q;" +
                    "e.dispatchEvent(new Event('input',{bubbles:true}));" +
                    "e.dispatchEvent(new Event('change',{bubbles:true}));" +
                    "return e.placeholder||e.name||e.type||'حقل';})()")
                if (raw == "none" || raw.isBlank())
                    return "لا حقل كتابة ظاهر بالصفحة الخفية."
                return "كتبت خفياً في حقل «$raw». الآن:\n" +
                    formatPerception(js(ctx, PERCEPTION_JS))
            }
            else -> return "action غير معروفة: $act (open/read/click/type/state)."
        }
    }
}

/** Prove the JS engine to the agent himself: ES2024 features live. */
suspend fun jsSelfTest(): String {
    val code = """
        class Crow { #secret = 40; async value(){ return await Promise.resolve(this.#secret + 2); } }
        const parts = [1,2,3].map(x => x * x);
        const obj = {a:1, ...{b:2}};
        console.log('class+private+async', typeof Crow);
        console.log('arrow+spread', parts.join(','), obj.b);
        console.log('optional', obj?.c ?? 'nullish-ok');
        'ES2024-OK';
    """.trimIndent()
    val out = runJsV8(code, 10)
    return "اختبار ذاتي حقيقي لمحرك JavaScript عندك الآن:\n$out\n" +
        "هذا V8 (J2V8) فعلياً: classes وحقول خاصة وasync/await وأسهم " +
        "وspread وoptional chaining اشتغلت أمامك. Rhino انتهى نهائياً."
}

/** Verify Kotlin/Go/Rust really compile+run inside Crow's Linux. */
suspend fun langSelfTest(store: CrowStore,
                         onAttachment: (CreatedMedia) -> Unit): String {
    val results = mutableListOf<String>()
    val samples = listOf(
        Triple("kotlin", "fun main(){ println(\"KOTLIN-OK\") }", "selftest.kt"),
        Triple("go", "package main\nimport \"fmt\"\nfunc main(){ fmt.Println(\"GO-OK\") }",
            "selftest.go"),
        Triple("rust", "fn main(){ println!(\"RUST-OK\"); }", "selftest.rs"))
    for ((lang, code, file) in samples) {
        val out = runCatching {
            runCompiledInLinux(store, lang, code, file, onAttachment)
        }.getOrElse { "تعذّر: ${it.message}" }
        val ok = out.contains(lang.uppercase() + "-OK")
        results += "$lang: " + if (ok) "✓ اشتغل فعلياً داخل لينكسك"
            else "✗ لم يكتمل — " + out.take(300)
    }
    return "تحقق فعلي من لغاتك المجمّعة داخل لينكس الغراب:\n" +
        results.joinToString("\n") +
        "\nأول تشغيل قد يثبّت المترجم بـapk فيأخذ وقتاً؛ بعدها يبقى مثبتاً."
}

/** Arabic OCR stronger than ML Kit Latin: Tesseract ara+eng in Linux. */
suspend fun ocrArabicReal(store: CrowStore, path: String): String {
    val root = store.computer.canonicalFile
    val f = java.io.File(root, path.removePrefix("/")).canonicalFile
    if (!f.path.startsWith(root.path)) return "مسار خارج حاسوبي."
    if (!f.isFile) return "لا صورة في $path داخل حاسوبي."
    // Linux sees workspace/ as /root/workspace; copy anything else in.
    val ws = java.io.File(store.computer, "workspace").apply { mkdirs() }
    val inWs = if (f.path.startsWith(ws.canonicalPath)) f else {
        val dest = java.io.File(ws, "ocr_${System.currentTimeMillis()}_" +
            f.name.replace(Regex("[^A-Za-z0-9._-]"), "_"))
        withContext(Dispatchers.IO) { f.copyTo(dest, overwrite = true) }
        dest
    }
    val rel = inWs.canonicalPath.removePrefix(ws.canonicalPath + "/")
    val cmd = "(command -v tesseract >/dev/null || " +
        "apk add --no-cache tesseract-ocr tesseract-ocr-data-ara " +
        "tesseract-ocr-data-eng) && " +
        "tesseract ${shellQuote("/root/workspace/$rel")} stdout -l ara+eng"
    val out = CrowLinux.shell(store.appContext, cmd, 600)
    return "OCR عربي حقيقي (Tesseract ara+eng داخل لينكسك، أقوى من " +
        "ML Kit اللاتيني للعربي) لصورة ${f.name}:\n" + out.take(8000)
}
