package com.thecrow.app

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.webkit.WebView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/**
 * 1.33 — the agent's own request, implemented for real.
 *
 * Root cause he diagnosed live: modern React/Next/Vue/Svelte pages
 * (DeepSeek Chat) ignore programmatic JS value-setting — the text shows
 * but framework state never updates, the send button never appears.
 * real_input therefore types at ANDROID level into the live WebView:
 * a real touch tap focuses the field, then each character goes through
 * KeyCharacterMap key events dispatched to the WebView (falling back
 * per character to the WebView InputConnection.commitText — the IME
 * path), so Chromium itself fires native keydown/input/change/keyup.
 * No JS dispatchEvent value-setting. Every character is verified by
 * the field's actual length growing; the result reports the real count.
 *
 * real_submit finds the visible enabled send/submit control (selector
 * or heuristics), taps it with a real MotionEvent at its exact rect,
 * and reports the page state after.
 *
 * Honest limit: this is the strongest in-app path without extra
 * Android permissions. AccessibilityService / a custom IME would need
 * آرام to enable them in Android settings; they are NOT required here
 * and independence is not claimed until آرام's live test proves it.
 */

val CROW133_SENSITIVE = setOf("real_submit")

fun crow133Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "real_input")
        .put("description", "اكتب نصاً في حقل الصفحة المفتوحة بمتصفحك الحي " +
            "بشكل حقيقي حرفاً حرفاً بمستوى Android (لمس حقيقي للتركيز + " +
            "أحداث مفاتيح KeyCharacterMap وInputConnection.commitText)، " +
            "فيسمعها React/Next/Vue/Svelte ككتابة بشرية ويظهر زر الإرسال. " +
            "استعملها دائماً لصناديق الدردشة والبحث الحديثة بدل browser_type. " +
            "لا تكتب باسورداً بها أبداً (browser_type field=password من " +
            "الإعدادات المشفرة). يرجع بعدد الحروف الفعلية المكتوبة متحققاً منه")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("text", s("النص الذي يُكتب حرفاً حرفاً"))
                .put("selector", s("محدد CSS للحقل اختيارياً؛ فارغاً يختار " +
                    "حقل الكتابة الظاهر تلقائياً")))
            .put("required", JSONArray(listOf("text"))))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "real_submit")
        .put("description", "اضغط زر الإرسال/السهم/أي submit button ظاهر " +
            "بالصفحة الحالية ضغطة لمس حقيقية بإحداثياته الدقيقة بعد ظهوره " +
            "(بعد real_input عادة)، وارجع بتأكيد الضغط وحالة الصفحة بعده. " +
            "يحتاج موافقة آرام")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("selector", s("محدد CSS لزر الإرسال اختيارياً؛ فارغاً " +
                    "يبحث عن زر الإرسال الظاهر المفعّل تلقائياً")))
            .put("required", JSONArray()))))
}

fun crow133PromptNote(): String = """
قواعد 1.33 الملزمة:
- عندك real_input وreal_submit حقيقيتان بمستوى Android: لصناديق دردشة/بحث المواقع الحديثة (React/Next/Vue/Svelte مثل DeepSeek Chat) اكتب بـreal_input حرفاً حرفاً (لمس + أحداث مفاتيح أصلية + IME commitText) فيظهر زر الإرسال، ثم real_submit بموافقة آرام لضغطه بلمس حقيقي. لا تستعمل browser_type لهذه الصناديق ولا تقل إن الكتابة مستحيلة أو تحتاج تدخل آرام؛ تحقق من عدد الحروف الفعلية الذي ترجعه الأداة ومن حالة الصفحة بعد الإرسال، وإن فشل حرف غيّر الطريقة وسمِّ السبب الحقيقي. الباسورد وحده يبقى browser_type field=password من الإعدادات المشفرة.
- نافذة كمبيوترك المنبثقة بلا شريط علوي، أكبر قليلاً (~45%)، وأيقونتا التكبير والتحكم صغيرتان جداً أسفلها خارجها.
""".trimIndent()

private suspend fun crow133Js(wv: WebView, script: String): String =
    withContext(Dispatchers.Main) {
        val d = CompletableDeferred<String>()
        try {
            wv.evaluateJavascript(script) { d.complete(it ?: "null") }
        } catch (e: Throwable) { d.complete("null") }
        val raw = withTimeoutOrNull(15000) { d.await() } ?: "null"
        runCatching { JSONObject("{\"v\":$raw}").optString("v") }
            .getOrElse { raw.trim('"') }
    }

/** Wait until the shared live WebView is actually attached and laid out
 *  (popup composed), so Android-level touch/keys land on a real surface. */
private suspend fun crow133Attached(store: CrowStore): WebView? {
    CrowPresence.show("browser", byAgentUse = true)
    val wv = withContext(Dispatchers.Main) {
        CrowBrowser.obtain(store.appContext)
    }
    repeat(50) {
        val ready = withContext(Dispatchers.Main) {
            wv.isAttachedToWindow && wv.width > 0 && wv.height > 0
        }
        if (ready) return wv
        delay(120)
    }
    return null
}

private suspend fun crow133Tap(wv: WebView, fx: Double, fy: Double) {
    withContext(Dispatchers.Main) {
        val x = (fx * wv.width).toFloat()
            .coerceIn(1f, (wv.width - 1).coerceAtLeast(1).toFloat())
        val y = (fy * wv.height).toFloat()
            .coerceIn(1f, (wv.height - 1).coerceAtLeast(1).toFloat())
        val now = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0)
        down.source = InputDevice.SOURCE_TOUCHSCREEN
        wv.dispatchTouchEvent(down); down.recycle()
        val up = MotionEvent.obtain(now, now + 60, MotionEvent.ACTION_UP, x, y, 0)
        up.source = InputDevice.SOURCE_TOUCHSCREEN
        wv.dispatchTouchEvent(up); up.recycle()
    }
    delay(250)
}

private const val CROW133_FIELD_JS = """
function crow133Visible(e){var r=e.getBoundingClientRect();
  var st=window.getComputedStyle(e);
  return r.width>0&&r.height>0&&st.display!=='none'&&
    st.visibility!=='hidden'&&!e.disabled&&!e.readOnly;}
function crow133Len(e){if(!e)return -1;
  if(e.isContentEditable)return (e.innerText||'').length;
  return (e.value||'').length;}
function crow133Pick(sel){
  if(sel){var e=document.querySelector(sel);
    return crow133Visible(e)?e:null;}
  var ae=document.activeElement;
  if(ae&&(ae.tagName==='TEXTAREA'||ae.isContentEditable||
      (ae.tagName==='INPUT'&&/text|search|email|tel|url|number/.test(ae.type||'text')))&&
      crow133Visible(ae))return ae;
  var cands=[].slice.call(document.querySelectorAll(
    'textarea,[contenteditable="true"],[contenteditable=""],' +
    'input[type=text],input[type=search],input:not([type])'))
    .filter(crow133Visible);
  cands.sort(function(a,b){
    var ra=a.getBoundingClientRect(),rb=b.getBoundingClientRect();
    return (rb.width*rb.height)-(ra.width*ra.height);});
  return cands[0]||null;}
"""

suspend fun crowRealInput(store: CrowStore, text: String,
                          selector: String): String {
    if (text.isEmpty()) return "real_input: النص فارغ، ما كتبت شيئاً."
    val body = text.take(4000)
    val wv = crow133Attached(store) ?: return "real_input: متصفحي الحي " +
        "مو ظاهر على الشاشة هسه حتى أكتب فيه بمستوى Android. افتح " +
        "الصفحة بـbrowser_open أولاً ثم أعد المحاولة؛ ما ادّعي كتابة لم تحدث."
    val sel = JSONObject.quote(selector.trim())
    val focusRaw = crow133Js(wv, "(function(){" + CROW133_FIELD_JS + """
      var e=crow133Pick($sel);
      if(!e)return JSON.stringify({found:false});
      e.scrollIntoView({block:'center'});
      var r=e.getBoundingClientRect();
      window.__crow133Field=e;
      return JSON.stringify({found:true,
        type:(e.type||e.tagName||'').toLowerCase(),
        label:(e.getAttribute('aria-label')||e.placeholder||e.name||'')
          .slice(0,60),
        len:crow133Len(e),
        x:(r.left+r.width/2)/Math.max(1,window.innerWidth),
        y:(r.top+r.height/2)/Math.max(1,window.innerHeight)});
    })()""")
    val focus = runCatching { JSONObject(focusRaw) }.getOrNull()
    if (focus == null || !focus.optBoolean("found"))
        return "real_input: ما لقيت حقل كتابة ظاهراً بالصفحة الحالية " +
            "(${CrowBrowser.url.value}). شوف الصفحة بـcrow_see وحدّد " +
            "selector أو افتح الصفحة الصحيحة؛ ما كتبت شيئاً."
    if (focus.optString("type") == "password")
        return "real_input: الحقل المختار باسورد، والباسورد لا يُكتب " +
            "من النموذج أبداً. استعمل browser_type field=password من " +
            "إعدادات آرام المشفرة."
    // Real touch tap on the field + Android focus: Chromium gives the
    // editable real focus, exactly like آرام's own finger.
    crow133Tap(wv, focus.optDouble("x", 0.5), focus.optDouble("y", 0.5))
    withContext(Dispatchers.Main) {
        wv.isFocusable = true
        wv.isFocusableInTouchMode = true
        wv.requestFocus()
    }
    crow133Js(wv, "(function(){var e=window.__crow133Field;" +
        "if(e){e.focus();var v=e.value;" +
        "try{e.setSelectionRange(v.length,v.length);}catch(_){}}" +
        "return 'focused';})()")
    val before = focus.optInt("len", 0)
    var expected = before
    var viaKeys = 0
    var viaIme = 0
    var failedAt = -1
    val keyMap = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD)
    for ((index, ch) in body.withIndex()) {
        val target = expected + 1
        // 1) Android key events for this exact character.
        withContext(Dispatchers.Main) {
            if (ch == '\n') {
                val now = SystemClock.uptimeMillis()
                wv.dispatchKeyEvent(KeyEvent(now, now,
                    KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
                wv.dispatchKeyEvent(KeyEvent(now, now + 30,
                    KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
            } else {
                val events = try {
                    keyMap.getEvents(charArrayOf(ch))
                } catch (e: Throwable) { null }
                events?.forEach { wv.dispatchKeyEvent(it) }
            }
        }
        delay(35)
        var len = crow133FieldLen(wv)
        if (len >= target) { viaKeys++; expected = len; continue }
        // 2) IME path: the WebView's own InputConnection.commitText,
        // the same channel a real keyboard uses.
        val committed = withContext(Dispatchers.Main) {
            try {
                val ic = wv.onCreateInputConnection(EditorInfo())
                ic?.commitText(ch.toString(), 1) ?: false
            } catch (e: Throwable) { false }
        }
        delay(35)
        len = crow133FieldLen(wv)
        if (committed && len >= target) { viaIme++; expected = len; continue }
        failedAt = index
        break
    }
    val after = crow133FieldLen(wv)
    val typed = (after - before).coerceAtLeast(0)
    CrowBrowser.moveMouse(focus.optDouble("x", 0.5).toFloat(),
        focus.optDouble("y", 0.5).toFloat(),
        "يكتب فعلياً: ${focus.optString("label")}", click = typed > 0)
    val submitVisible = crow133Js(wv, "(function(){" + CROW133_FIELD_JS + """
      var els=[].slice.call(document.querySelectorAll(
        'button,input[type=submit],[role=button]')).filter(crow133Visible);
      var hit=els.some(function(e){
        var t=((e.innerText||e.value||'')+' '+
          (e.getAttribute('aria-label')||'')+' '+(e.title||'')).toLowerCase();
        return e.type==='submit'||/send|submit|إرسال|ارسال|➤|↑/.test(t);});
      return hit?'yes':'no';})()""") == "yes"
    return buildString {
        if (failedAt < 0 && typed >= body.length) {
            append("real_input ✓ كتبت فعلياً $typed حرفاً من ${body.length} " +
                "في حقل «${focus.optString("label")}» بمستوى Android " +
                "(أحداث مفاتيح: $viaKeys، IME commitText: $viaIme)، " +
                "وتحققّت من طول الحقل الفعلي قبل=$before بعد=$after. ")
            append(if (submitVisible)
                "زر الإرسال ظاهر الآن بالصفحة؛ real_submit يضغطه بموافقة آرام."
            else "زر إرسال واضح ما ظهر بعد بالصفحة؛ شوف بـcrow_see قبل الإرسال.")
        } else {
            append("real_input جزئي: انكتب $typed حرفاً فعلياً من " +
                "${body.length} (توقف عند الحرف ${failedAt + 1}) في " +
                "${CrowBrowser.url.value}. الصفحة/الحقل رفض الباقي؛ " +
                "شوف بـcrow_see وغيّر الطريقة (selector أدق أو صفحة أخرى) " +
                "ولا تدّعِ أن النص كامل.")
        }
    }
}

private suspend fun crow133FieldLen(wv: WebView): Int {
    val raw = crow133Js(wv, "(function(){" + CROW133_FIELD_JS +
        "var e=window.__crow133Field||crow133Pick('');" +
        "return String(crow133Len(e));})()")
    return raw.trim().toIntOrNull() ?: -1
}

suspend fun crowRealSubmit(store: CrowStore, selector: String): String {
    val wv = crow133Attached(store) ?: return "real_submit: متصفحي الحي " +
        "مو ظاهر على الشاشة هسه حتى أضغط زراً فيه بلمس حقيقي. افتح " +
        "الصفحة واكتب بـreal_input أولاً؛ ما ضغطت شيئاً."
    val sel = JSONObject.quote(selector.trim())
    val findRaw = crow133Js(wv, "(function(){" + CROW133_FIELD_JS + """
      function score(e){
        var t=((e.innerText||e.value||'')+' '+
          (e.getAttribute('aria-label')||'')+' '+(e.title||'')+' '+
          (e.className||'')).toLowerCase();
        var sc=0;
        if(e.type==='submit')sc+=50;
        if(/send|submit|إرسال|ارسال/.test(t))sc+=40;
        if(/➤|↑|paper|plane/.test(t))sc+=20;
        var r=e.getBoundingClientRect();
        if(r.top>window.innerHeight*0.55)sc+=10;
        if(r.width<90&&r.height<90)sc+=5;
        return sc;}
      var e=null;
      if($sel){e=document.querySelector($sel);
        if(e&&!crow133Visible(e))e=null;}
      if(!e){
        var els=[].slice.call(document.querySelectorAll(
          'button,input[type=submit],[role=button]'))
          .filter(crow133Visible)
          .map(function(x){return {e:x,sc:score(x)};})
          .filter(function(o){return o.sc>0;})
          .sort(function(a,b){return b.sc-a.sc;});
        e=els.length?els[0].e:null;}
      if(!e)return JSON.stringify({found:false});
      e.scrollIntoView({block:'center'});
      var r=e.getBoundingClientRect();
      return JSON.stringify({found:true,
        label:((e.innerText||e.value||e.getAttribute('aria-label')||'زر إرسال')
          .trim().slice(0,60)),
        x:(r.left+r.width/2)/Math.max(1,window.innerWidth),
        y:(r.top+r.height/2)/Math.max(1,window.innerHeight)});
    })()""")
    val found = runCatching { JSONObject(findRaw) }.getOrNull()
    if (found == null || !found.optBoolean("found"))
        return "real_submit: ما لقيت زر إرسال ظاهراً مفعّلاً بالصفحة " +
            "الحالية (${CrowBrowser.url.value}). اكتب بـreal_input أولاً " +
            "حتى يظهر، أو حدّد selector؛ ما ضغطت شيئاً."
    val beforeUrl = CrowBrowser.url.value
    val beforeLen = crow133FieldLen(wv)
    CrowBrowser.moveMouse(found.optDouble("x", 0.5).toFloat(),
        found.optDouble("y", 0.5).toFloat(),
        "يضغط الإرسال: ${found.optString("label")}", click = true)
    crow133Tap(wv, found.optDouble("x", 0.5), found.optDouble("y", 0.5))
    delay(2200)
    val afterLen = crow133FieldLen(wv)
    val cleared = beforeLen > 0 && afterLen in 0 until beforeLen
    val state = powerPageState(store)
    return buildString {
        append("real_submit ✓ ضغطت بلمس Android حقيقي على زر " +
            "«${found.optString("label")}» بإحداثياته الدقيقة في $beforeUrl. ")
        append(when {
            cleared -> "حقل الكتابة فرغ بعد الضغط (كان $beforeLen حرفاً " +
                "وصار $afterLen) — دليل إرسال فعلي. "
            CrowBrowser.url.value != beforeUrl ->
                "الصفحة انتقلت إلى ${CrowBrowser.url.value} بعد الضغط. "
            else -> "الحقل/الصفحة ما تغيّرا بوضوح بعد الضغط؛ تحقق " +
                "بـcrow_see قبل ادعاء أن الرسالة وصلت. "
        })
        append("\nحالة الصفحة بعد الإرسال:\n")
        append(state.optString("title")).append(" — ")
            .append(state.optString("url")).append("\n")
            .append(state.optString("text").take(2500))
        if (state.optBoolean("captcha"))
            append("\n⚠ CAPTCHA ظاهر: يعرض لآرام، لا تجاوز.")
        if (state.optBoolean("otp"))
            append("\n⚠ رمز تحقق مطلوب: آرام يدخله بنفسه.")
    }
}

suspend fun crow133Tool(store: CrowStore, name: String,
                        a: JSONObject): String? = when (name) {
    "real_input" -> crowRealInput(store, a.optString("text"),
        a.optString("selector"))
    "real_submit" -> crowRealSubmit(store, a.optString("selector"))
    else -> null
}
