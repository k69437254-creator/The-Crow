package com.thecrow.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * 1.35 — Aram's video, generalised: «مو فقط بديب سيك! هو ما يعرف
 * يميز وما يقدر يرسل فقط يكتب!» The text reached the DeepSeek box
 * and stayed there while the mouse pressed up at «Get App» instead
 * of the blue ↑, then the agent claimed real_input had failed even
 * though the typing had visibly succeeded.
 *
 * Root cause: real_submit (1.33/1.34) already picks the send
 * control smartly, but it is only ONE of many click paths the model
 * can choose — browser_click, real_browser/screen_vision
 * click_text/click_xy, computer_control click, visual_automation
 * click, type+submit variants. When the model picked a generic
 * path with guessed coordinates or a wrong label, nothing stopped
 * the press landing on Get App / the paperclip / new-chat, and
 * nothing verified the message actually left the box.
 *
 * Fix: a deterministic routing guard in front of EVERY generic
 * click/type-submit path. A click whose stated target is send-like,
 * a click landing on a never-send control (Get App, download/
 * install app, new chat, attach, deep-think, search, tools, mic)
 * while a typed message is pending submission, and a
 * type-with-submit into a chat/search box are all redirected to
 * the verified real_submit (smart picker + tap-time centre +
 * cleared-box/message-visible verification + different-method
 * retries), behind the same approval as real_submit itself.
 * Legitimate non-send clicks with no pending message pass through
 * untouched. Pending state is set by real_input's verified typing
 * and cleared only by a verified send.
 */

object Crow135Pending {
    @Volatile private var host: String = ""
    @Volatile private var at: Long = 0L

    fun mark(h: String) {
        host = h
        at = System.currentTimeMillis()
    }

    fun clear() {
        host = ""
        at = 0L
    }

    fun active(h: String): Boolean =
        host.isNotBlank() && host == h &&
            System.currentTimeMillis() - at < 15 * 60 * 1000L
}

/** The click's stated target IS a send control. */
fun crow135IsSendLabel(text: String): Boolean {
    val t = text.trim().lowercase()
    if (t.isEmpty()) return false
    if (t in setOf("↑", "➤", "⬆", "➜", "➔", "send", "submit",
            "إرسال", "ارسال", "أرسل", "ارسل")) return true
    return Regex(
        "(^|\\s)(send|submit)(\\s|$)|إرسال|ارسال|أرسل|ارسل|زر الإرسال|سهم الإرسال"
    ).containsMatchIn(t)
}

/** Controls that are never the send button of a composer. */
fun crow135IsNeverSendLabel(text: String): Boolean {
    val t = text.trim().lowercase()
    if (t.isEmpty()) return false
    if (t == "+" || t == "＋") return true
    return Regex(
        "get app|download( the)? app|install( the)? app|open (in )?app|" +
            "new chat|new conversation|attach|upload|paperclip|" +
            "deep ?think|mic|voice|camera|gallery|" +
            "تنزيل التطبيق|حمّل التطبيق|حمل التطبيق|تثبيت التطبيق|" +
            "دردشة جديدة|محادثة جديدة|إرفاق|ارفاق|تفكير عميق|ميكروفون"
    ).containsMatchIn(t)
}

fun crow135PromptNote(): String = """
قاعدة 1.35 الملزمة (الإرسال عام بكل المواقع، مو فقط DeepSeek):
- أنت تكتب ولا ترسل إن ضغطت غير زر الإرسال: بعد real_input الإرسال يكون بـreal_submit فقط، وهو يميز السهم/زر الإرسال عن Get App والمشبك ودردشة جديدة وتفكير عميق وبحث، ويضغط مركزه الحقيقي ويتحقق أن الخانة فرغت والرسالة ظهرت. أي ضغط عام (browser_click/screen_vision/computer_control/visual_automation/click_xy) على زر إرسال أو على عنصر غير إرسال ورسالتك مكتوبة بالخانة يُحوَّل حتمياً إلى real_submit المتحقق، فلا تخمّن إحداثيات ولا تضغط أعلى الصفحة.
- لا تدّعِ فشل الكتابة إن نجح real_input بعدد حروف متحقق، ولا تدّعِ الإرسال إلا بدليل real_submit (خانة فرغت ورسالة ظهرت)؛ إن بقي النص بالخانة فالمشكلة بالضغط/العنصر، أعد بـreal_submit وغيّر الطريقة، ولا تلم جلسة/ضيوفاً دون دليل بالصفحة.
""".trimIndent()

private suspend fun crow135LabelAt(x: Double, y: Double): String {
    val wv = CrowBrowser.currentView() ?: return ""
    val raw = withContext(Dispatchers.Main) {
        val d = CompletableDeferred<String>()
        try {
            wv.evaluateJavascript(
                "(function(){var e=document.elementFromPoint(" +
                    "$x*window.innerWidth,$y*window.innerHeight);" +
                    "if(!e)return '';" +
                    "var t=e.closest('a,button,[role=button],input')||e;" +
                    "return ((t.innerText||t.value||'')+' '+" +
                    "(t.getAttribute('aria-label')||'')+' '+" +
                    "(t.getAttribute('title')||'')).trim()" +
                    ".replace(/\\s+/g,' ').slice(0,80);})()"
            ) { d.complete(it ?: "\"\"") }
        } catch (e: Throwable) { d.complete("\"\"") }
        withTimeoutOrNull(8000) { d.await() } ?: "\"\""
    }
    return runCatching {
        JSONObject("{\"v\":$raw}").optString("v")
    }.getOrElse { raw.trim('"') }
}

private suspend fun crow135ApprovedSubmit(
    store: CrowStore,
    approval: suspend (String, String) -> Boolean,
    why: String
): String {
    val host = CrowBrowser.hostOf(CrowBrowser.url.value)
    val ok = approval(
        "إرسال الرسالة المكتوبة",
        "الغراب يريد ضغط زر الإرسال الحقيقي في $host " +
            "وإرسال النص المكتوب بخانة الكتابة هناك.\n" +
            "▸ الإجراء: إرسال رسالة بالمتصفح الحي\n" +
            "▸ الموقع: ${CrowBrowser.url.value}\n" +
            "▸ التوجيه: $why")
    if (!ok) return "رفض آرام إرسال الرسالة، فما ضغطت زر الإرسال " +
        "ولا أي عنصر آخر. النص بعده بخانة الكتابة في $host."
    val result = crowRealSubmit(store, "")
    if (result.contains("✓ أُرسلت فعلياً")) Crow135Pending.clear()
    return "حوّلت الضغط إلى real_submit المتحقق ($why) حتى لا يقع " +
        "على Get App/المشبك/غيره:\n$result"
}

/**
 * Returns a result when this generic click/type-submit must be
 * redirected to the verified send path, or null to let the
 * original tool run untouched.
 */
suspend fun crow135Route(
    store: CrowStore,
    name: String,
    a: JSONObject,
    approval: suspend (String, String) -> Boolean
): String? {
    val host = CrowBrowser.hostOf(CrowBrowser.url.value)
    val pending = Crow135Pending.active(host)
    val action = a.optString("action").lowercase()

    // type + submit into a chat/search box: type for real, then
    // the verified send — never the old JS value-set + blind click.
    val typeSubmit = a.optBoolean("submit", false) &&
        ((name in setOf("real_browser", "screen_vision",
            "computer_control", "visual_automation") &&
            action == "type") ||
            (name == "full_browser" && action == "type"))
    if (typeSubmit) {
        val text = a.optString("text")
            .ifBlank { a.optString("value") }
        if (text.isBlank()) return null
        val typed = crowRealInput(store, text,
            a.optString("selector").trim())
        if (!typed.contains("كتبت فعلياً"))
            return "$typed\nما أرسلت شيئاً لأن الكتابة نفسها لم " +
                "تتحقق كاملة."
        Crow135Pending.mark(host)
        return typed + "\n" + crow135ApprovedSubmit(store, approval,
            "كتابة+إرسال عامة حُوّلت لكتابة حقيقية ثم إرسال متحقق")
    }

    val clickText: String? = when {
        name == "browser_click" -> a.optString("text")
        name in setOf("real_browser", "screen_vision") &&
            action in setOf("click", "click_text") ->
            a.optString("text")
        name in setOf("computer_control", "visual_automation") &&
            action == "click" -> a.optString("text")
        name == "full_browser" && action == "click" ->
            a.optString("text").ifBlank { a.optString("value") }
        else -> null
    }
    if (clickText != null && clickText.isNotBlank()) {
        if (crow135IsSendLabel(clickText))
            return crow135ApprovedSubmit(store, approval,
                "ضغط عام على «${clickText.take(40)}» وهو زر إرسال")
        if (pending && crow135IsNeverSendLabel(clickText))
            return crow135ApprovedSubmit(store, approval,
                "رسالة مكتوبة تنتظر الإرسال والضغط العام كان " +
                    "سيقع على «${clickText.take(40)}» وهو مو زر إرسال")
        return null
    }

    val clickXy = (name in setOf("screen_vision",
        "computer_control", "visual_automation") &&
        action in setOf("click", "click_xy")) ||
        (name == "real_browser" && action == "click_xy")
    if (clickXy) {
        val x = a.optDouble("x", -1.0)
        val y = a.optDouble("y", -1.0)
        if (x !in 0.0..1.0 || y !in 0.0..1.0) return null
        val label = crow135LabelAt(x, y)
        if (crow135IsSendLabel(label))
            return crow135ApprovedSubmit(store, approval,
                "إحداثيات الضغط على زر الإرسال «${label.take(40)}»")
        if (pending && crow135IsNeverSendLabel(label))
            return crow135ApprovedSubmit(store, approval,
                "رسالة مكتوبة تنتظر الإرسال وإحداثيات الضغط " +
                    "كانت على «${label.take(40)}» وهو مو زر إرسال")
        if (pending && label.isBlank())
            return crow135ApprovedSubmit(store, approval,
                "رسالة مكتوبة تنتظر الإرسال وإحداثيات الضغط " +
                    "بلا عنصر معروف، فلا تخمين")
    }
    return null
}
