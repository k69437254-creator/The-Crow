package com.thecrow.app

import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import androidx.work.WorkManager
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Power layer (batch items 14/16/17/18/20): real browser hands on the shared
 * CrowBrowser WebView, account creation / site login with آرام's own identity
 * from encrypted settings only, multi-step workflows, visual memory,
 * persistent storage, a local SQLite database, headless reading, visual
 * recognition (ML Kit), smart scheduling, a LAN web server, an approval-only
 * tunnel, and approval-only outreach.
 *
 * Hard limits, by design: CAPTCHA/2FA/SMS codes are shown to آرام and never
 * bypassed; no fake numbers, no temporary email, no payment cards, no
 * Metasploit. The password is read from SecretStore inside this file only,
 * injected into the page, and never returned to the model or written to logs.
 */

// ---------------------------------------------------------------- JS engine

/** Evaluate JS on the shared live WebView; returns the unquoted string. */
private suspend fun powerJs(store: CrowStore, script: String): String =
    withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        val d = CompletableDeferred<String>()
        try {
            wv.evaluateJavascript(script) { d.complete(it ?: "null") }
        } catch (e: Throwable) { d.complete("null") }
        val raw = withTimeoutOrNull(20000) { d.await() } ?: "null"
        runCatching { JSONObject("{\"v\":$raw}").optString("v") }
            .getOrElse { raw.trim('"') }
    }

private const val POWER_JS_HELPERS = """
function crowLabel(e){
  var id=e.id||'';
  var lab='';
  if(id){var l=document.querySelector('label[for="'+id+'"]');if(l)lab=l.innerText||'';}
  if(!lab&&e.closest){var p=e.closest('label');if(p)lab=p.innerText||'';}
  return (lab+' '+(e.getAttribute('aria-label')||'')+' '+(e.placeholder||'')+' '+
    (e.name||'')+' '+id+' '+(e.autocomplete||'')+' '+(e.type||'')).toLowerCase();
}
function crowVisible(e){
  var r=e.getBoundingClientRect();var st=window.getComputedStyle(e);
  return r.width>0&&r.height>0&&st.display!=='none'&&st.visibility!=='hidden';
}
function crowSet(e,v){
  e.scrollIntoView({block:'center'});e.focus();
  var proto=e.tagName==='TEXTAREA'?window.HTMLTextAreaElement.prototype:
    (e.tagName==='SELECT'?window.HTMLSelectElement.prototype:window.HTMLInputElement.prototype);
  var desc=Object.getOwnPropertyDescriptor(proto,'value');
  if(desc&&desc.set){desc.set.call(e,v);}else{e.value=v;}
  e.dispatchEvent(new Event('input',{bubbles:true}));
  e.dispatchEvent(new Event('change',{bubbles:true}));
  e.dispatchEvent(new KeyboardEvent('keyup',{bubbles:true}));
  var r=e.getBoundingClientRect();
  return {x:(r.left+r.width/2)/Math.max(1,window.innerWidth),
          y:(r.top+r.height/2)/Math.max(1,window.innerHeight)};
}
function crowBlockers(){
  var t=document.body?document.body.innerText.toLowerCase():'';
  var captcha=!!document.querySelector(
    'iframe[src*=captcha i],iframe[src*=recaptcha i],iframe[src*=hcaptcha i],.g-recaptcha,.h-captcha,[class*=captcha i]')
    ||t.indexOf('verify you are human')>=0||t.indexOf('are you a robot')>=0
    ||t.indexOf('أثبت أنك لست روبوت')>=0;
  var otp=!!document.querySelector(
    'input[autocomplete=one-time-code],input[name*=otp i],input[id*=otp i],input[name*=verification i]')
    ||t.indexOf('verification code')>=0||t.indexOf('رمز التحقق')>=0
    ||t.indexOf('enter the code')>=0||t.indexOf('أدخل الرمز')>=0;
  return {captcha:captcha,otp:otp};
}
"""

/** Full page state as JSON: fields (never values), buttons, links, blockers. */
suspend fun powerPageState(store: CrowStore): JSONObject {
    val script = "(function(){" + POWER_JS_HELPERS + """
      var fields=[].slice.call(document.querySelectorAll('input,textarea,select'))
        .filter(crowVisible).slice(0,40).map(function(e){
          return {type:(e.type||e.tagName).toLowerCase(),name:e.name||'',id:e.id||'',
            placeholder:e.placeholder||'',label:crowLabel(e).trim().slice(0,90),
            required:!!e.required,autocomplete:e.autocomplete||'',
            disabled:!!e.disabled,
            x:Math.round(((e.getBoundingClientRect().left+
              e.getBoundingClientRect().width/2)/Math.max(1,window.innerWidth))*1000)/1000,
            y:Math.round(((e.getBoundingClientRect().top+
              e.getBoundingClientRect().height/2)/Math.max(1,window.innerHeight))*1000)/1000};});
      var buttons=[].slice.call(document.querySelectorAll(
          'button,input[type=submit],input[type=button],[role=button]'))
        .filter(crowVisible).slice(0,25)
        .map(function(e){return (e.innerText||e.value||'').trim().slice(0,60);})
        .filter(function(x){return x.length>0;});
      var links=[].slice.call(document.querySelectorAll('a[href]'))
        .filter(crowVisible).slice(0,40).map(function(e){
          return {text:(e.innerText||'').trim().slice(0,60),href:e.href};})
        .filter(function(x){return x.text.length>0;});
      var alerts=[].slice.call(document.querySelectorAll(
          '[role=alert],[class*=error i],[class*=alert i]'))
        .filter(crowVisible).slice(0,8)
        .map(function(e){return (e.innerText||'').trim().slice(0,220);})
        .filter(function(x){return x.length>2;});
      var b=crowBlockers();
      var text=document.body?document.body.innerText:'';
      var low=text.toLowerCase();
      var loggedIn=low.indexOf('log out')>=0||low.indexOf('logout')>=0||
        low.indexOf('sign out')>=0||low.indexOf('تسجيل الخروج')>=0;
      var hasPassword=!!document.querySelector('input[type=password]');
      var images=document.querySelectorAll('img,canvas,video,svg').length;
      return JSON.stringify({url:location.href,title:document.title||'',
        captcha:b.captcha,otp:b.otp,loggedIn:loggedIn,fields:fields,
        buttons:buttons,links:links,alerts:alerts,text:text.slice(0,5000),
        hasPassword:hasPassword,loading:document.readyState!=='complete',
        readyState:document.readyState,mediaCount:images,
        capturedAt:Date.now()});
    })()"""
    val raw = powerJs(store, script)
    return runCatching { JSONObject(raw) }.getOrElse {
        JSONObject().put("url", CrowBrowser.url.value).put("title", CrowBrowser.title.value)
            .put("text", CrowBrowser.extractText().take(5000))
    }
}

private fun stateSummary(st: JSONObject, textChars: Int = 3500): String = buildString {
    append("الصفحة: ${st.optString("url")} — ${st.optString("title")}\n")
    append("حالة الصفحة الموحدة (1.45): ${crow145ClassifyPage(st)}\n")
    if (st.optBoolean("captcha")) append("⚠ CAPTCHA ظاهر: يعرض لآرام، لا تجاوز.\n")
    if (st.optBoolean("otp")) append("⚠ رمز تحقق/2FA مطلوب: آرام يدخله بنفسه.\n")
    if (st.optBoolean("loggedIn")) append("✓ علامات جلسة مسجلة (تسجيل خروج ظاهر).\n")
    val fields = st.optJSONArray("fields")
    if (fields != null && fields.length() > 0) {
        append("الحقول:\n")
        for (i in 0 until fields.length()) {
            val f = fields.getJSONObject(i)
            append("- ${f.optString("type")} name=${f.optString("name")} " +
                "placeholder=${f.optString("placeholder")} ${f.optString("label").take(60)}\n")
        }
    }
    val buttons = st.optJSONArray("buttons")
    if (buttons != null && buttons.length() > 0)
        append("الأزرار: " + (0 until buttons.length()).joinToString(" | ") {
            buttons.optString(it) } + "\n")
    val alerts = st.optJSONArray("alerts")
    if (alerts != null && alerts.length() > 0)
        append("تنبيهات الصفحة: " + (0 until alerts.length()).joinToString(" | ") {
            alerts.optString(it) } + "\n")
    append(st.optString("text").take(textChars))
}

// ------------------------------------------------------- identity + accounts

private data class CrowIdentity(val email: String, val password: String,
                                val phone: String, val username: String)

/** Identity comes only from آرام's encrypted settings; never from the model. */
private fun crowIdentity(store: CrowStore): CrowIdentity {
    val email = store.secrets.get("agent_email").trim()
    return CrowIdentity(email, store.secrets.get("agent_email_pass"),
        store.agentPhone.trim(),
        email.substringBefore('@').replace(Regex("[^A-Za-z0-9_.-]"), "_"))
}

private fun identityMissing(id: CrowIdentity, needPassword: Boolean = true): String? = when {
    id.email.isBlank() ->
        "إيميل الغراب غير مدخل بالإعدادات. وجّه آرام: الإعدادات ← إيميل الغراب الخاص " +
            "(إيميله الحقيقي ورقمه وباسورده، يُحفظ مشفراً). لا أستعمل إيميلاً مؤقتاً أبداً."
    needPassword && id.password.isBlank() ->
        "باسورد الغراب غير مدخل بالإعدادات المشفرة. وجّه آرام لإدخاله بنفسه من الإعدادات."
    else -> null
}

/** Encrypted account registry: site/status only, never any password. */
private fun loadAccounts(store: CrowStore): JSONArray =
    runCatching { JSONArray(store.secrets.get("crow_accounts_v1")) }
        .getOrElse { JSONArray() }

private fun saveAccount(store: CrowStore, url: String, status: String, purpose: String) {
    try {
        val host = accountHostKey(url)
        val all = loadAccounts(store)
        val kept = JSONArray()
        for (i in 0 until all.length()) {
            val o = all.optJSONObject(i) ?: continue
            if (o.optString("host") != host) kept.put(o)
        }
        val id = crowIdentity(store)
        kept.put(JSONObject().put("host", host).put("url", url.take(300))
            .put("status", status).put("purpose", purpose.take(200))
            .put("email", maskEmail(id.email))
            .put("phoneUsed", id.phone.isNotBlank())
            .put("updatedAt", System.currentTimeMillis()))
        store.secrets.put("crow_accounts_v1", kept.toString())
    } catch (e: Throwable) { /* registry must never crash the flow */ }
}

fun powerAccountSummary(store: CrowStore): String {
    val id = crowIdentity(store)
    val accounts = loadAccounts(store)
    return "الهوية الجاهزة للتعبئة: إيميل ${maskEmail(id.email)}، " +
        "رقم آرام ${maskPhone(id.phone)}، باسورد ${if (id.password.isNotBlank()) "محفوظ مشفراً" else "ناقص"}. " +
        "حسابات مسجلة عندي: ${accounts.length()} (account_list للتفاصيل دون أي باسورد)."
}

fun powerAccountList(store: CrowStore): String {
    val all = loadAccounts(store)
    if (all.length() == 0)
        return "لا حسابات مسجلة بعد في سجلي المشفر. أنشئ حساباً بـaccount_create بموافقة آرام."
    return buildString {
        append("حسابات الغراب (سجل مشفر، بلا باسوردات):\n")
        for (i in 0 until all.length()) {
            val o = all.getJSONObject(i)
            append("- ${o.optString("host")} [${o.optString("status")}] " +
                "إيميل ${o.optString("email")} " +
                (if (o.optBoolean("phoneUsed")) "برقم آرام " else "") +
                "آخر تحديث ${scheduleLabel(o.optLong("updatedAt"))}" +
                (if (o.optString("purpose").isNotBlank()) " — ${o.optString("purpose")}" else "") +
                "\n")
        }
    }.trim()
}

suspend fun powerAccountForget(store: CrowStore, site: String,
                               approval: suspend (String, String) -> Boolean): String {
    val host = accountHostKey(site)
    val all = loadAccounts(store)
    val kept = JSONArray(); var removed = false
    for (i in 0 until all.length()) {
        val o = all.optJSONObject(i) ?: continue
        if (o.optString("host") == host) removed = true else kept.put(o)
    }
    if (!removed) return "لا حساب مسجلاً عندي لـ$host."
    if (!approval("account_forget", "حذف سجل حساب $host من سجل الغراب المشفر (لا يحذف الحساب من الموقع نفسه)"))
        return "رفض آرام حذف سجل $host."
    store.secrets.put("crow_accounts_v1", kept.toString())
    return "حُذف سجل $host من سجلي المشفر. الحساب نفسه بالموقع لم يُمس."
}

// ------------------------------------------------------------ form filling

private data class FillSpec(val kind: String, val field: String,
                            val value: String, val selector: String = "")

/**
 * Fill real fields. kind=email/phone/password/username/name resolves from
 * encrypted settings inside this function; the model only ever sends the
 * placeholder/kind, so secrets never pass through it or the logs.
 */
private suspend fun powerFill(store: CrowStore, specs: List<FillSpec>,
                              tickTerms: Boolean = false): JSONObject {
    val id = crowIdentity(store)
    val resolved = JSONArray()
    for (spec in specs) {
        val value = when (spec.kind) {
            "email" -> id.email
            "phone" -> id.phone
            "password", "password_confirm" -> id.password
            "username" -> id.username
            "name" -> "Aram Aoyal"
            else -> spec.value
                .replace("{{email}}", id.email)
                .replace("{{phone}}", id.phone)
                .replace("{{username}}", id.username)
                .replace("{{password}}", id.password)
        }
        resolved.put(JSONObject().put("kind", spec.kind).put("field", spec.field)
            .put("selector", spec.selector).put("value", value))
    }
    val specsJs = resolved.toString()
    val script = "(function(){" + POWER_JS_HELPERS + """
      var specs=$specsJs;
      var used=[];
      function candidates(){return [].slice.call(
        document.querySelectorAll('input,textarea,select')).filter(crowVisible);}
      function scoreFor(e,spec){
        var type=(e.type||'').toLowerCase();var lab=crowLabel(e);
        var want=(spec.field||'').toLowerCase();var score=0;
        if(used.indexOf(e)>=0)return -1;
        if(type==='hidden'||type==='submit'||type==='button'||type==='file')return -1;
        if(spec.kind==='email'){
          if(type==='email')score+=60;
          if(lab.indexOf('email')>=0||lab.indexOf('e-mail')>=0||lab.indexOf('بريد')>=0)score+=40;
          if((e.autocomplete||'')==='email')score+=40;
        }else if(spec.kind==='phone'){
          if(type==='tel')score+=60;
          if(lab.indexOf('phone')>=0||lab.indexOf('mobile')>=0||lab.indexOf('هاتف')>=0||
             lab.indexOf('جوال')>=0||lab.indexOf('رقم')>=0)score+=40;
          if((e.autocomplete||'').indexOf('tel')>=0)score+=40;
        }else if(spec.kind==='password'||spec.kind==='password_confirm'){
          if(type!=='password')return -1;
          score+=60;
          var confirm=lab.indexOf('confirm')>=0||lab.indexOf('repeat')>=0||
            lab.indexOf('تأكيد')>=0||lab.indexOf('اعد')>=0||lab.indexOf('أعد')>=0;
          if(spec.kind==='password_confirm'&&confirm)score+=30;
          if(spec.kind==='password'&&confirm)score-=30;
        }else if(spec.kind==='username'){
          if(lab.indexOf('username')>=0||lab.indexOf('user name')>=0||
             lab.indexOf('اسم المستخدم')>=0)score+=60;
          if((e.autocomplete||'')==='username')score+=40;
          if(type==='email')score-=50;
        }else if(spec.kind==='name'){
          if(lab.indexOf('full name')>=0||lab.indexOf('your name')>=0||
             lab.indexOf('الاسم الكامل')>=0)score+=60;
          else if(lab.indexOf('name')>=0||lab.indexOf('الاسم')>=0)score+=30;
          if(type==='email'||type==='tel'||type==='password')score-=80;
        }else{
          if(want){
            if(lab.indexOf(want)>=0)score+=60;
            if((e.name||'').toLowerCase()===want||(e.id||'').toLowerCase()===want)score+=60;
            if((e.placeholder||'').toLowerCase().indexOf(want)>=0)score+=40;
            if(e.tagName==='TEXTAREA'&&(want.indexOf('message')>=0||
               want.indexOf('رسالة')>=0||want.indexOf('comment')>=0))score+=35;
          }else if(type==='text'||e.tagName==='TEXTAREA')score+=10;
          if(type==='password')return -1;
        }
        return score;
      }
      var filled=[];var missing=[];var at=null;
      specs.forEach(function(spec){
        if(!spec.value){missing.push(spec.kind+':empty');return;}
        var target=null;
        if(spec.selector){target=document.querySelector(spec.selector);}
        if(!target){
          var best=0;
          candidates().forEach(function(e){
            var sc=scoreFor(e,spec);
            if(sc>best){best=sc;target=e;}
          });
          if(best<20)target=null;
        }
        if(!target){missing.push(spec.kind+(spec.field?':'+spec.field:''));return;}
        used.push(target);
        at=crowSet(target,spec.value);
        filled.push(spec.kind+(spec.field?':'+spec.field:''));
      });
      var termsTicked=false;
      if(${if (tickTerms) "true" else "false"}){
        var boxes=[].slice.call(document.querySelectorAll('input[type=checkbox]'))
          .filter(crowVisible);
        boxes.forEach(function(b){
          var lab=crowLabel(b);
          if(lab.indexOf('terms')>=0||lab.indexOf('agree')>=0||lab.indexOf('accept')>=0||
             lab.indexOf('شروط')>=0||lab.indexOf('أوافق')>=0||lab.indexOf('اوافق')>=0){
            if(!b.checked){b.click();termsTicked=true;}
          }
        });
      }
      var bl=crowBlockers();
      return JSON.stringify({filled:filled,missing:missing,terms:termsTicked,
        captcha:bl.captcha,otp:bl.otp,url:location.href,
        x:at?at.x:0.5,y:at?at.y:0.5});
    })()"""
    val raw = powerJs(store, script)
    val out = runCatching { JSONObject(raw) }.getOrElse {
        JSONObject().put("filled", JSONArray()).put("missing", JSONArray().put("js-error"))
    }
    CrowBrowser.moveMouse(out.optDouble("x", 0.5).toFloat(),
        out.optDouble("y", 0.5).toFloat(), "يعبّي الحقول بنفسه")
    return out
}

/** Click the form's real submit control (never a cancel/social button). */
private suspend fun powerSubmit(store: CrowStore): String {
    val script = "(function(){" + POWER_JS_HELPERS + """
      var els=[].slice.call(document.querySelectorAll(
        'button,input[type=submit],[role=button]')).filter(crowVisible);
      var words=['sign up','signup','create account','register','join','إنشاء حساب',
        'انشاء حساب','سجل','تسجيل','log in','login','sign in','دخول','submit',
        'continue','متابعة','next','التالي','send','إرسال','ارسال','save','حفظ'];
      var best=null;var bestScore=0;
      els.forEach(function(e){
        var t=(e.innerText||e.value||'').trim().toLowerCase();var sc=0;
        if((e.type||'').toLowerCase()==='submit')sc+=30;
        words.forEach(function(w){if(t.indexOf(w)>=0)sc+=40;});
        if(t.indexOf('google')>=0||t.indexOf('facebook')>=0||t.indexOf('apple')>=0)sc-=60;
        if(t.indexOf('cancel')>=0||t.indexOf('إلغاء')>=0)sc-=80;
        if(sc>bestScore){bestScore=sc;best=e;}
      });
      if(!best||bestScore<10)return JSON.stringify({s:'no-submit'});
      best.scrollIntoView({block:'center'});
      var r=best.getBoundingClientRect();
      var label=(best.innerText||best.value||'').trim().slice(0,60);
      setTimeout(function(){best.click();},500);
      return JSON.stringify({s:'clicked',label:label,
        x:(r.left+r.width/2)/Math.max(1,window.innerWidth),
        y:(r.top+r.height/2)/Math.max(1,window.innerHeight)});
    })()"""
    val raw = powerJs(store, script)
    val o = runCatching { JSONObject(raw) }.getOrNull() ?: return "no-submit"
    if (o.optString("s") == "clicked") {
        CrowBrowser.moveMouse(o.optDouble("x", 0.5).toFloat(),
            o.optDouble("y", 0.5).toFloat(), "يضغط: ${o.optString("label")}", click = true)
        delay(3500)
        return "clicked:" + o.optString("label")
    }
    return "no-submit"
}

private fun jsonArrayText(a: JSONArray?): String =
    if (a == null || a.length() == 0) "لا شيء"
    else (0 until a.length()).joinToString("، ") { a.optString(it) }

/**
 * browser_type: type into real fields on the live page. Identity fields are
 * always filled from encrypted settings ({{email}}/{{phone}}/{{password}}/
 * {{username}} placeholders, or field names email/phone/password); a raw
 * password from the model is refused. Submitting needs آرام's approval.
 */
suspend fun powerBrowserType(store: CrowStore, url: String, fieldsJson: String,
                             field: String, value: String, submit: Boolean,
                             approval: suspend (String, String) -> Boolean): String {
    if (url.isNotBlank()) CrowBrowser.open(store.appContext, url)
    val specs = mutableListOf<FillSpec>()
    val trimmed = fieldsJson.trim()
    if (trimmed.startsWith("[")) {
        val arr = runCatching { JSONArray(trimmed) }.getOrElse {
            return "fields يجب أن يكون JSON array: [{\"field\":\"email\"},{\"field\":\"الاسم\",\"value\":\"...\"}]"
        }
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            specs += FillSpec(o.optString("kind"), o.optString("field"),
                o.optString("value"), o.optString("selector"))
        }
    } else if (field.isNotBlank() || value.isNotBlank()) {
        specs += FillSpec("", field, value)
    }
    if (specs.isEmpty()) {
        if (!submit) return "حدّد حقلاً واحداً على الأقل (field/value أو fields JSON)."
        // Submit-only: press the current form's real submit control.
        if (!approval("browser_type", "إرسال النموذج الحالي في ${CrowBrowser.url.value}"))
            return "رفض آرام إرسال النموذج؛ لم يُرسل شيء."
        val clicked = powerSubmit(store)
        return "الإرسال: $clicked\n" + stateSummary(powerPageState(store), 2500)
    }
    // Normalise identity fields: the model names them, settings supply values.
    val normalised = specs.map { spec ->
        val f = spec.field.lowercase()
        val kind = when {
            spec.kind.isNotBlank() -> spec.kind.lowercase()
            spec.value.contains("{{password}}") || f in setOf("password", "باسورد", "كلمة السر") -> "password"
            spec.value.contains("{{email}}") || f in setOf("email", "e-mail", "إيميل", "ايميل", "بريد") -> "email"
            spec.value.contains("{{phone}}") || f in setOf("phone", "tel", "mobile", "هاتف", "جوال", "رقم") -> "phone"
            spec.value.contains("{{username}}") || f in setOf("username", "اسم المستخدم") -> "username"
            else -> "generic"
        }
        if (kind == "password" && spec.value.isNotBlank() &&
            !spec.value.contains("{{password}}"))
            return "رفضت كتابة باسورد جاء من النموذج. الباسورد يُعبّأ فقط من إعدادات آرام المشفرة: استعمل field=password أو {{password}}."
        spec.copy(kind = kind, value = if (kind == "generic") spec.value else "")
    }
    val needsIdentity = normalised.any { it.kind in setOf("email", "phone", "password", "username") }
    if (needsIdentity) {
        val identity = crowIdentity(store)
        identityMissing(identity, normalised.any { it.kind == "password" })
            ?.let { return it }
        if (normalised.any { it.kind == "phone" } && identity.phone.isBlank())
            return "رقم آرام غير مدخل بالإعدادات؛ وجّهه لإدخال رقمه الحقيقي مع رمز الدولة من الإعدادات. لا أستعمل رقماً وهمياً أبداً."
    }
    val filled = powerFill(store, normalised)
    var out = "عبّيت فعلياً في ${CrowBrowser.url.value}: " +
        jsonArrayText(filled.optJSONArray("filled")) +
        " | لم أجد: " + jsonArrayText(filled.optJSONArray("missing")) +
        " (القيم الحساسة من الإعدادات المشفرة ولا تظهر هنا)."
    if (filled.optBoolean("captcha")) out += "\n⚠ CAPTCHA ظاهر: يعرض لآرام ولا أتجاوزه."
    if (filled.optBoolean("otp")) out += "\n⚠ رمز تحقق مطلوب: آرام يدخله بنفسه."
    if (submit) {
        if (!approval("browser_type", "إرسال النموذج في ${CrowBrowser.url.value} بعد تعبئة: " +
                jsonArrayText(filled.optJSONArray("filled"))))
            return out + "\nرفض آرام إرسال النموذج؛ الحقول معبأة ولم يُرسل شيء."
        val clicked = powerSubmit(store)
        val st = powerPageState(store)
        out += "\nالإرسال: $clicked\n" + stateSummary(st, 2500)
    }
    return out
}

// ------------------------------------------------- account create / login

private fun outcomeOf(st: JSONObject, beforeUrl: String): String {
    val text = st.optString("text").lowercase()
    if (listOf("already exists", "already registered", "already taken",
            "email is taken", "username is taken", "موجود مسبقاً", "مسجل مسبقاً",
            "مستعمل من قبل").any { text.contains(it) }) return "already-exists"
    if (listOf("verify your email", "check your email", "confirmation email",
            "activation link", "تحقق من بريدك", "رابط التفعيل", "أكد بريدك")
            .any { text.contains(it) }) return "verify-email"
    // 1.45 unified classifier: URL change or CAPTCHA disappearance alone
    // never proves success; AUTHENTICATED needs account evidence.
    return when (crow145ClassifyPage(st, beforeUrl, submitted = true)) {
        Crow145PageState.CAPTCHA_OR_2FA -> "needs-user-captcha"
        Crow145PageState.OTP -> "needs-user-code"
        Crow145PageState.AUTHENTICATED -> "logged-in"
        Crow145PageState.INVALID_CREDENTIALS -> "rejected"
        Crow145PageState.SESSION_EXPIRED -> "session-expired"
        Crow145PageState.WEBVIEW_BLOCKED -> "webview-blocked"
        Crow145PageState.NETWORK_ERROR -> "network-error"
        else -> "unclear"
    }
}

/** 1.45 auth checkpoint: non-sensitive resume point in encrypted store. */
fun crow145SaveAuthCheckpoint(store: CrowStore, cp: Crow145AuthCheckpoint) {
    try { store.secrets.put("crow145_auth_checkpoint", cp.toJson().toString()) }
    catch (e: Throwable) { }
}
fun crow145LoadAuthCheckpoint(store: CrowStore): Crow145AuthCheckpoint? =
    runCatching {
        Crow145AuthCheckpoint.fromJson(
            JSONObject(store.secrets.get("crow145_auth_checkpoint")))
    }.getOrNull()

/** After آرام completes CAPTCHA/OTP: poll the real page (SPA-safe, no
 *  onPageFinished needed) until AUTHENTICATED is proven or timeout.
 *  His «أكملت» press alone is never proof. */
suspend fun crow145WaitAuthenticated(store: CrowStore,
                                     timeoutMs: Long = 45000): JSONObject {
    var st = powerPageState(store)
    var waited = 0L
    while (waited < timeoutMs &&
        crow145ClassifyPage(st, submitted = true) !=
            Crow145PageState.AUTHENTICATED) {
        delay(2500); waited += 2500
        st = powerPageState(store)
    }
    return st
}

/** 1.45 live browser perception snapshot: DOM + elements/coords + page
 *  state + actual screenshot + OCR/vision when asked. Sources separated. */
suspend fun crow145BrowserSnapshot(store: CrowStore, withScreenshot: Boolean,
                                   withVision: Boolean): String {
    val st = powerPageState(store)
    val capturedAt = System.currentTimeMillis()
    var shotPath = ""; var ocr = ""; var vision = ""; var stale = ""
    if (withScreenshot) {
        val shot = powerScreenshot(store, "إدراك بصري حي")
        shotPath = shot.file.absolutePath
        val bmp = withContext(Dispatchers.IO) {
            android.graphics.BitmapFactory.decodeFile(shot.file.absolutePath)
        }
        if (bmp != null) {
            ocr = CrowMedia.ocrUnified(store, bmp, shot.file)
            if (withVision) {
                val v = crow145VisionAnalyze(store, bmp,
                    "صف واجهة المتصفح هذه: العناصر والأزرار وأي تحقق أو خطأ ظاهر")
                vision = v.text.ifBlank { v.diagnostic }
            }
            bmp.recycle()
        } else stale = "اللقطة لا تُفك"
    }
    val (fresh, why) = crow145SnapshotFresh(capturedAt,
        System.currentTimeMillis(), st.optString("url"), CrowBrowser.url.value)
    if (!fresh) stale = why
    val snap = BrowserPerceptionSnapshot(
        url = st.optString("url"), title = st.optString("title"),
        loading = st.optBoolean("loading"),
        visibleText = st.optString("text").take(5000),
        elementsJson = (st.optJSONArray("fields")?.toString() ?: "[]"),
        pageState = crow145ClassifyPage(st),
        capturedAt = capturedAt, fresh = fresh && stale.isBlank(),
        staleReason = stale, screenshotPath = shotPath,
        ocrText = ocr, visionText = vision)
    return crow145FormatSnapshot(snap) + "\n" + stateSummary(st, 2500)
}

/**
 * account_create (approval-gated as a sensitive tool): open the real signup
 * page, fill Crow's real email + آرام's real phone + encrypted password,
 * tick the terms box only under that approval, submit, verify the outcome,
 * and record the account in the encrypted registry. CAPTCHA/2FA/SMS stops
 * and shows the page to آرام via the login window — never bypassed.
 */
suspend fun powerAccountCreate(store: CrowStore, url: String, purpose: String,
                               login: suspend (String, String) -> Boolean): String {
    val target = loginUrlFor(url) ?: url
    if (!target.startsWith("http"))
        return "أعطني رابط صفحة إنشاء الحساب الكامل (أو اسم موقع معروف) لأفتحه فعلياً."
    val id = crowIdentity(store)
    identityMissing(id)?.let { return it }
    // 1.29: consult the social-login catalog + autonomous VPN for
    // blocked hosts before opening the login page.
    val guide = socialGuideFor(target)
    if (guide != null) LiveWork.log("دليل دخول ${guide.name}",
        guide.steps.take(300), "step")
    ensureVpnForBlockedSite(store, target)
    LiveWork.browser(target)
    CrowBrowser.open(store.appContext, target)
    delay(1200)
    var st = powerPageState(store)
    if (st.optBoolean("captcha") || st.optBoolean("otp")) {
        val done = login(target, "الموقع طلب CAPTCHA/تحققاً قبل إنشاء الحساب — أكمله أنت يا آرام")
        if (!done) return "توقف إنشاء الحساب عند CAPTCHA/تحقق في $target؛ لم أتجاوز الحاجز ولم يُنشأ شيء."
        st = powerPageState(store)
    }
    // Landed on a login page? Follow its real signup link first.
    val landed = st.optString("url").lowercase()
    if (listOf("signup", "register", "join", "create").none { landed.contains(it) }) {
        val links = st.optJSONArray("links")
        var signupHref = ""
        if (links != null) for (i in 0 until links.length()) {
            val link = links.getJSONObject(i)
            val href = link.optString("href"); val label = link.optString("text").lowercase()
            if (listOf("signup", "sign-up", "register", "join").any { href.lowercase().contains(it) } ||
                listOf("sign up", "create account", "إنشاء حساب", "انشاء حساب", "حساب جديد")
                    .any { label.contains(it) }) { signupHref = href; break }
        }
        if (signupHref.startsWith("http")) {
            CrowBrowser.open(store.appContext, signupHref)
            delay(1200)
            st = powerPageState(store)
        }
    }
    val specs = mutableListOf(
        FillSpec("email", "email", ""), FillSpec("username", "username", ""),
        FillSpec("name", "name", ""), FillSpec("password", "password", ""),
        FillSpec("password_confirm", "confirm", ""))
    if (id.phone.isNotBlank()) specs.add(2, FillSpec("phone", "phone", ""))
    val beforeUrl = CrowBrowser.url.value
    val filled = powerFill(store, specs, tickTerms = true)
    if (filled.optJSONArray("filled")?.length() == 0)
        return "فتحت $target لكن لم أجد حقول إنشاء حساب قابلة للتعبئة (قد تكون الصفحة خلف حاجز أو تسجيل اجتماعي فقط).\n" +
            stateSummary(st, 2000)
    val clicked = powerSubmit(store)
    if (clicked == "no-submit")
        return "عبّيت الحقول (${jsonArrayText(filled.optJSONArray("filled"))}) في $target " +
            "لكن لم أجد زر إرسال واضحاً؛ لم يُنشأ الحساب بعد.\n" + stateSummary(powerPageState(store), 2000)
    st = powerPageState(store)
    var outcome = outcomeOf(st, beforeUrl)
    if (outcome.startsWith("needs-user")) {
        val why = if (outcome.contains("captcha")) "CAPTCHA" else "رمز تحقق/2FA"
        val done = login(CrowBrowser.url.value.ifBlank { target },
            "إنشاء الحساب في ${accountHostKey(target)} طلب $why — أكمله أنت يا آرام ثم أتابع وحدي")
        if (!done) {
            saveAccount(store, target, "بانتظار تحقق آرام", purpose)
            return "عبّيت وأرسلت نموذج إنشاء الحساب في ${accountHostKey(target)} بإيميل ${maskEmail(id.email)}" +
                (if (id.phone.isNotBlank()) " ورقمك ${maskPhone(id.phone)}" else "") +
                "، وتوقف عند $why بانتظارك؛ لم أتجاوزه. سجلت الحالة بسجلي المشفر."
        }
        delay(1500)
        st = powerPageState(store)
        outcome = outcomeOf(st, beforeUrl)
    }
    val status = when (outcome) {
        "logged-in", "likely-success", "moved-on" -> "منشأ ومسجل دخوله"
        "verify-email" -> "منشأ بانتظار تأكيد الإيميل"
        "already-exists" -> "موجود مسبقاً"
        "rejected" -> "رفضه الموقع"
        else -> "غير مؤكد"
    }
    saveAccount(store, target, status, purpose)
    store.rememberVisual("حساب", "${accountHostKey(target)}: $status")
    return buildString {
        append("إنشاء حساب ${accountHostKey(target)}: $status. ")
        append("عبّيت ${jsonArrayText(filled.optJSONArray("filled"))} بإيميل ${maskEmail(id.email)}")
        if (id.phone.isNotBlank()) append(" ورقم آرام ${maskPhone(id.phone)}")
        append(" وباسوردك المشفر من الإعدادات (لا يظهر هنا ولا بالسجلات)")
        if (filled.optBoolean("terms")) append("، ووافقت على خانة الشروط بموافقتك")
        append("، وضغطت زر الإرسال فعلياً.\n")
        when (outcome) {
            "verify-email" -> append("الموقع أرسل تأكيداً للإيميل؛ افتح بريدك واضغط رابط التفعيل ثم أستطيع تسجيل الدخول بـsite_login.\n")
            "already-exists" -> append("الحساب موجود مسبقاً بهذا الإيميل/المستخدم؛ جرّب site_login بدل الإنشاء.\n")
            "rejected" -> append("الموقع رفض الإرسال؛ تنبيهاته أدناه. قد يحتاج باسورد أقوى بالإعدادات أو بيانات إضافية منك.\n")
            "unclear" -> append("لم تظهر علامة نجاح قاطعة؛ حالة الصفحة أدناه ولا أدّعي إنشاءً مؤكداً.\n")
        }
        append(stateSummary(st, 2200))
    }
}

/**
 * site_login, upgraded: Crow signs in himself on the live WebView with the
 * encrypted identity (email or phone + password), verifies the session, and
 * only shows the page to آرام when CAPTCHA/2FA/SMS appears.
 */
suspend fun powerSiteLogin(store: CrowStore, url: String, reason: String,
                           login: suspend (String, String) -> Boolean): String {
    val target = loginUrlFor(url) ?: url
    if (!target.startsWith("http"))
        return "أعطني رابط الموقع أو اسمه (GitHub/فيسبوك/إنستا...) لأفتحه وأسجل دخولي بنفسي."
    val id = crowIdentity(store)
    identityMissing(id)?.let { return it }
    val host = accountHostKey(target)
    var cp = Crow145AuthCheckpoint(target, host, Crow145AuthPhase.OPENING,
        reason, reason, System.currentTimeMillis(), 0)
    crow145SaveAuthCheckpoint(store, cp)
    LiveWork.browser(target)
    CrowBrowser.open(store.appContext, target)
    delay(1200)
    var st = powerPageState(store)
    cp = cp.copy(phase = Crow145AuthPhase.INSPECTING,
        updatedAt = System.currentTimeMillis())
    crow145SaveAuthCheckpoint(store, cp)
    if (crow145ClassifyPage(st) == Crow145PageState.AUTHENTICATED) {
        saveAccount(store, target, "مسجل دخوله", reason)
        crow145SaveAuthCheckpoint(store, cp.copy(
            phase = Crow145AuthPhase.AUTHENTICATED,
            updatedAt = System.currentTimeMillis()))
        return "أنا مسجل دخولي أصلاً في $host (جلستي محفوظة ومتحقق منها)؛ أكمل من هناك دون تدخلك."
    }
    // Multi-step / dynamic (React/Vue) login: fill what is present, submit
    // once per step, re-observe; submit guard prevents endless resubmits.
    var outcome = "unclear"
    var step = 0
    while (step < 3) {
        step++
        val pageState = crow145ClassifyPage(st, submitted = step > 1)
        if (pageState == Crow145PageState.CAPTCHA_OR_2FA ||
            pageState == Crow145PageState.OTP) {
            cp = cp.copy(phase = Crow145AuthPhase.WAITING_FOR_USER,
                reason = "تحقق بشري مطلوب في $host",
                updatedAt = System.currentTimeMillis())
            crow145SaveAuthCheckpoint(store, cp)
            val done = login(CrowBrowser.url.value.ifBlank { target },
                "دخولي إلى $host طلب CAPTCHA/رمزاً — أكمله أنت يا آرام ثم أتابع وحدي")
            if (!done) return "توقف تسجيل الدخول إلى $host عند تحقق بشري؛ " +
                "لم أتجاوزه، ونقطة الاستئناف محفوظة."
            cp = cp.copy(phase = Crow145AuthPhase.VERIFYING,
                updatedAt = System.currentTimeMillis())
            crow145SaveAuthCheckpoint(store, cp)
            st = crow145WaitAuthenticated(store)
            outcome = outcomeOf(st, target)
            break
        }
        if (pageState == Crow145PageState.WEBVIEW_BLOCKED) {
            cp = cp.copy(phase = Crow145AuthPhase.UNSUPPORTED_LOGIN_FLOW,
                reason = "الموقع يرفض WebView", updatedAt = System.currentTimeMillis())
            crow145SaveAuthCheckpoint(store, cp)
            return "الموقع $host يرفض الدخول من WebView (حظر متصفح مضمّن). " +
                "افتحه بمتصفحك العادي وسجّل، أو جرّب نافذة الدخول؛ لا أتجاوز الحظر.\n" +
                stateSummary(st, 1800)
        }
        val specs = mutableListOf(FillSpec("email", "email", ""),
            FillSpec("password", "password", ""))
        if (id.phone.isNotBlank()) specs.add(1, FillSpec("phone", "phone", ""))
        cp = cp.copy(phase = Crow145AuthPhase.FILLING,
            updatedAt = System.currentTimeMillis())
        crow145SaveAuthCheckpoint(store, cp)
        var filled = powerFill(store, specs)
        if (filled.optJSONArray("filled")?.length() == 0) {
            CrowBrowser.clickText("تسجيل الدخول")
            delay(1500)
            filled = powerFill(store, specs)
            if (filled.optJSONArray("filled")?.length() == 0) {
                cp = cp.copy(phase = Crow145AuthPhase.UNSUPPORTED_LOGIN_FLOW,
                    reason = "لا نموذج دخول قابل للتعبئة",
                    updatedAt = System.currentTimeMillis())
                crow145SaveAuthCheckpoint(store, cp)
                return "فتحت $target ولم أجد نموذج دخول أعبّيه بنفسي. " +
                    "قد يكون الدخول اجتماعياً فقط أو خلف حاجز.\n" +
                    stateSummary(powerPageState(store), 2000)
            }
        }
        if (!crow145MaySubmit(cp, System.currentTimeMillis())) {
            return "أوقفت إعادة الإرسال في $host منعاً للتكرار " +
                "(محاولات ${cp.submitCount})؛ نقطة الاستئناف محفوظة.\n" +
                stateSummary(st, 1800)
        }
        cp = cp.copy(phase = Crow145AuthPhase.SUBMITTING,
            submitCount = cp.submitCount + 1,
            updatedAt = System.currentTimeMillis())
        crow145SaveAuthCheckpoint(store, cp)
        val clicked = powerSubmit(store)
        if (clicked == "no-submit")
            return "عبّيت بياناتي المشفرة في $target لكن لم أجد زر دخول واضحاً؛ لم يكتمل الدخول."
        delay(1500)
        st = powerPageState(store)
        outcome = outcomeOf(st, target)
        if (outcome != "unclear") break
        // unclear + password field appeared = next step of two-step login;
        // unclear + no form = keep observing briefly (SPA transition).
        if (!hasPasswordField(st)) {
            st = crow145WaitAuthenticated(store, 15000)
            outcome = outcomeOf(st, target)
            break
        }
    }
    if (outcome.startsWith("needs-user")) {
        val why = if (outcome.contains("captcha")) "CAPTCHA" else "رمز تحقق/2FA"
        cp = cp.copy(phase = Crow145AuthPhase.WAITING_FOR_USER,
            reason = why, updatedAt = System.currentTimeMillis())
        crow145SaveAuthCheckpoint(store, cp)
        val done = login(CrowBrowser.url.value.ifBlank { target },
            "دخولي إلى $host طلب $why — أكمله أنت يا آرام ثم أتابع وحدي")
        if (!done)
            return "عبّيت وأرسلت دخولي إلى $host بنفسي وتوقف عند $why بانتظارك؛ " +
                "لم أتجاوزه، ونقطة الاستئناف محفوظة."
        cp = cp.copy(phase = Crow145AuthPhase.VERIFYING,
            updatedAt = System.currentTimeMillis())
        crow145SaveAuthCheckpoint(store, cp)
        st = crow145WaitAuthenticated(store)
        outcome = outcomeOf(st, target)
    }
    val ok = outcome == "logged-in"
    cp = cp.copy(phase = when (outcome) {
        "logged-in" -> Crow145AuthPhase.AUTHENTICATED
        "rejected" -> Crow145AuthPhase.INVALID_CREDENTIALS
        "session-expired" -> Crow145AuthPhase.SESSION_EXPIRED
        "network-error" -> Crow145AuthPhase.NETWORK_ERROR
        "webview-blocked" -> Crow145AuthPhase.UNSUPPORTED_LOGIN_FLOW
        else -> Crow145AuthPhase.UNKNOWN
    }, updatedAt = System.currentTimeMillis())
    crow145SaveAuthCheckpoint(store, cp)
    saveAccount(store, target, if (ok) "مسجل دخوله" else "محاولة دخول: $outcome", reason)
    return if (ok)
        "سجّلت دخولي بنفسي فعلياً إلى $host بإيميلي ${maskEmail(id.email)}" +
            " وباسوردي المشفر، دون تدخلك، وتحققت من الجلسة. أكمل من: ${st.optString("url")}"
    else
        "حاولت تسجيل الدخول بنفسي إلى $host (عبّيت وأرسلت) لكن النتيجة غير مؤكدة ($outcome)؛ " +
            "لا أدّعي دخولاً لم يثبت، ونقطة الاستئناف محفوظة.\n" +
            stateSummary(st, 2200)
}

private fun hasPasswordField(st: JSONObject): Boolean {
    val fields = st.optJSONArray("fields") ?: return false
    for (i in 0 until fields.length())
        if (fields.getJSONObject(i).optString("type") == "password") return true
    return false
}

// ---------------------------------------------- full / headless browser

/** Screenshot the live WebView to a real PNG in his computer. */
suspend fun powerScreenshot(store: CrowStore, note: String = ""): CreatedMedia {
    // 1.45: wait for the page to settle, capture the actual surface
    // (PixelCopy when possible, verified draw fallback), and reject
    // blank/stale frames instead of trusting PNG creation.
    var bmp: Bitmap? = null
    var blank = true
    var attempt = 0
    while (attempt < 3 && blank) {
        if (attempt > 0) delay(900)
        bmp?.recycle()
        bmp = CrowBrowser.captureBitmap()
        val b = bmp
        blank = b == null || crow145BitmapBlank(b)
        attempt++
    }
    val shot = bmp ?: throw IllegalStateException(
        "تعذّر التقاط لقطة فعلية من المتصفح (لا سطح صالح الآن).")
    val dir = File(store.computer, "workspace/output/screenshots").apply { mkdirs() }
    val file = File(dir, "crow_screen_${System.currentTimeMillis()}.png")
    withContext(Dispatchers.IO) {
        file.outputStream().buffered().use { shot.compress(Bitmap.CompressFormat.PNG, 92, it) }
    }
    val st = powerPageState(store)
    val desc = "${st.optString("title")} — ${st.optString("url")} " +
        st.optString("text").replace(Regex("\\s+"), " ").take(300) +
        (if (note.isNotBlank()) " | $note" else "") +
        (if (blank) " | تحذير: اللقطة شبه فارغة" else "")
    store.rememberVisual("لقطة شاشة", "${file.name}: $desc")
    val noteText = if (blank)
        "لقطة ملتقطة لكنها شبه فارغة/قديمة (${st.optString("url")})؛ لا أعتمد عليها وحدها."
    else "لقطة شاشتي الحقيقية المتحقق منها: ${st.optString("title")} (${st.optString("url")})"
    shot.recycle()
    return CreatedMedia(file, "image", noteText)
}

/** Blank-frame detector: near-uniform sampled pixels = blank/stale. */
fun crow145BitmapBlank(bmp: Bitmap): Boolean {
    if (bmp.width <= 0 || bmp.height <= 0) return true
    val small = Bitmap.createScaledBitmap(bmp, 24, 24, true)
    val colors = HashSet<Int>()
    for (x in 0 until 24) for (y in 0 until 24) colors += small.getPixel(x, y)
    small.recycle()
    return colors.size <= 3
}

// ---------------------------------------------- full / headless browser

/** Screenshot the live WebView to a real PNG in his computer. */
suspend fun powerScreenshot(store: CrowStore, note: String = ""): CreatedMedia {
    val bmp = withContext(Dispatchers.Main) {
        val wv = CrowBrowser.obtain(store.appContext)
        if (wv.width <= 0 || wv.height <= 0) {
            wv.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(1080,
                    android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1920,
                    android.view.View.MeasureSpec.EXACTLY))
            wv.layout(0, 0, 1080, 1920)
        }
        val b = Bitmap.createBitmap(wv.width.coerceAtLeast(1),
            wv.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        wv.draw(Canvas(b))
        b
    }
    val dir = File(store.computer, "workspace/output/screenshots").apply { mkdirs() }
    val file = File(dir, "crow_screen_${System.currentTimeMillis()}.png")
    withContext(Dispatchers.IO) {
        file.outputStream().buffered().use { bmp.compress(Bitmap.CompressFormat.PNG, 92, it) }
    }
    val st = powerPageState(store)
    val desc = "${st.optString("title")} — ${st.optString("url")} " +
        st.optString("text").replace(Regex("\\s+"), " ").take(300) +
        (if (note.isNotBlank()) " | $note" else "")
    store.rememberVisual("لقطة شاشة", "${file.name}: $desc")
    return CreatedMedia(file, "image",
        "لقطة شاشتي الحقيقية: ${st.optString("title")} (${st.optString("url")})")
}

/**
 * full_browser: open/click/type/submit/scroll/back/forward/reload/read/
 * state/screenshot/download/wait on the one live WebView آرام can watch.
 */
suspend fun powerFullBrowser(store: CrowStore, action: String, url: String,
                             text: String, value: String, fieldsJson: String,
                             approval: suspend (String, String) -> Boolean,
                             onAttachment: (CreatedMedia) -> Unit): String {
    return when (action.lowercase()) {
        "open", "goto", "navigate" -> {
            val target = if (url.startsWith("http")) url else "https://$url"
            // 1.29: blocked site -> autonomous verified VPN first.
            val vpnNote = ensureVpnForBlockedSite(store, target)
            val ok = CrowBrowser.open(store.appContext, target)
            delay(800)
            (if (vpnNote.isNotBlank()) vpnNote + "\n" else "") +
            (if (ok) "فتحت فعلياً" else "فتحت مع تحميل غير مكتمل (${CrowBrowser.lastError.value})") +
                ":\n" + stateSummary(powerPageState(store))
        }
        "click" -> {
            if (text.isBlank()) "حدّد نص الزر/الرابط الذي أضغطه."
            else CrowBrowser.clickText(text) + "\n" + stateSummary(powerPageState(store), 2000)
        }
        "type" -> powerBrowserType(store, url, fieldsJson, text, value,
            submit = false, approval)
        "type_submit", "submit" -> powerBrowserType(store, url, fieldsJson,
            text, value, submit = true, approval)
        "fill_identity" -> powerBrowserType(store, url,
            "[{\"field\":\"email\"},{\"field\":\"phone\"},{\"field\":\"password\"}]",
            "", "", submit = false, approval)
        "back" -> withContext(Dispatchers.Main) {
            val wv = CrowBrowser.obtain(store.appContext)
            if (wv.canGoBack()) { wv.goBack(); delay(1800); "رجعت للخلف: ${CrowBrowser.url.value}" }
            else "لا صفحة سابقة في سجل متصفحي."
        } + "\n" + stateSummary(powerPageState(store), 2000)
        "forward" -> withContext(Dispatchers.Main) {
            val wv = CrowBrowser.obtain(store.appContext)
            if (wv.canGoForward()) { wv.goForward(); delay(1800); "تقدمت للأمام: ${CrowBrowser.url.value}" }
            else "لا صفحة تالية في سجل متصفحي."
        } + "\n" + stateSummary(powerPageState(store), 2000)
        "reload" -> {
            withContext(Dispatchers.Main) {
                CrowBrowser.obtain(store.appContext).reload()
            }
            delay(2500)
            "أعدت تحميل ${CrowBrowser.url.value}:\n" + stateSummary(powerPageState(store), 2000)
        }
        "scroll" -> {
            val amount = value.toIntOrNull() ?: 900
            val found = if (text.isNotBlank()) {
                val q = JSONObject.quote(text)
                powerJs(store, "(function(){var els=[].slice.call(document.querySelectorAll('a,button,h1,h2,h3,p,li,div'));" +
                    "var e=els.find(function(x){return (x.innerText||'').indexOf($q)>=0&&x.innerText.length<400;});" +
                    "if(!e)return 'not-found';e.scrollIntoView({block:'center'});return 'scrolled-to';})()")
            } else powerJs(store, "(function(){window.scrollBy(0,$amount);return 'scrolled';})()")
            delay(700)
            "التمرير: $found في ${CrowBrowser.url.value}\n" +
                CrowBrowser.extractText().take(3000)
        }
        "read", "state" -> stateSummary(powerPageState(store), 6000)
        "screenshot" -> {
            // 1.29: no auto-screenshots while browsing — Aram's explicit
            // request this turn only.
            if (!ScreenshotGate.maySend()) ScreenshotGate.refusal else {
            val shot = powerScreenshot(store, text)
            onAttachment(shot)
            shot.note + " وحفظتها بذاكرتي البصرية: workspace/output/screenshots/${shot.file.name}"
            }
        }
        "download" -> {
            val href = when {
                url.startsWith("http") -> url
                text.isNotBlank() -> {
                    val q = JSONObject.quote(text)
                    powerJs(store, "(function(){var a=[].slice.call(document.querySelectorAll('a[href]'))" +
                        ".find(function(x){return (x.innerText||'').toLowerCase().indexOf($q.toLowerCase())>=0;});" +
                        "return a?a.href:'not-found';})()")
                }
                else -> "not-found"
            }
            if (!href.startsWith("http")) "لم أجد رابط تحميل مطابقاً في الصفحة الحالية."
            else if (!approval("full_browser_download", "تحميل ملف من $href إلى حاسوب الغراب"))
                "رفض آرام التحميل من $href."
            else downloadLargeFile(store, href, value)
        }
        "wait" -> {
            val secs = (value.toIntOrNull() ?: 3).coerceIn(1, 30)
            delay(secs * 1000L)
            "انتظرت $secs ثانية على ${CrowBrowser.url.value}:\n" +
                stateSummary(powerPageState(store), 2000)
        }
        "close" -> {
            CrowBrowser.open(store.appContext, "about:blank")
            "أغلقت الصفحة الحالية في متصفحي الحي."
        }
        else -> "إجراء full_browser غير معروف: $action " +
            "(open/click/type/submit/fill_identity/back/forward/reload/scroll/read/state/screenshot/download/wait/close)"
    }
}

/**
 * headless_browser: load a page in the WebView engine without showing UI and
 * return its real structure (title/text/links/forms/blockers). Honest limit:
 * it is the app's WebView, not a desktop Chrome.
 */
suspend fun powerHeadlessBrowser(store: CrowStore, url: String,
                                 query: String): String {
    val target = when {
        url.startsWith("http") -> url
        url.isNotBlank() -> "https://$url"
        query.isNotBlank() -> "https://duckduckgo.com/html/?q=" +
            URLEncoder.encode(query, "UTF-8")
        else -> return "أعطني رابطاً أو استعلام بحث للتصفح الخفي."
    }
    val ok = CrowBrowser.open(store.appContext, target)
    delay(1000)
    val st = powerPageState(store)
    val links = st.optJSONArray("links")
    return buildString {
        append("تصفح خفي (محرك WebView داخل التطبيق، بلا واجهة) ")
        append(if (ok) "اكتمل" else "بتحميل غير مكتمل (${CrowBrowser.lastError.value})")
        append(":\n").append(stateSummary(st, 5000))
        if (links != null && links.length() > 0) {
            append("\nروابط الصفحة:\n")
            for (i in 0 until minOf(links.length(), 20)) {
                val l = links.getJSONObject(i)
                append("- ${l.optString("text")} → ${l.optString("href")}\n")
            }
        }
        if (st.optBoolean("captcha") || st.optBoolean("otp"))
            append("\nالحاجز ظاهر ولا أتجاوزه؛ افتحها بـfull_browser/site_login ليعرض لآرام.")
    }
}

// ------------------------------------------------- visual memory / vision

suspend fun powerVisualMemory(store: CrowStore, action: String, note: String,
                              onAttachment: (CreatedMedia) -> Unit): String =
    when (action.lowercase()) {
        "save", "capture", "screenshot" -> {
            if (!ScreenshotGate.maySend()) ScreenshotGate.refusal else {
            val shot = powerScreenshot(store, note)
            onAttachment(shot)
            shot.note + " — حُفظت اللقطة ووصفها بذاكرتي البصرية " +
                "(workspace/output/screenshots/${shot.file.name})."
            }
        }
        "note" -> {
            if (note.isBlank()) "اكتب الوصف الذي أحفظه بذاكرتي البصرية."
            else { store.rememberVisual("وصف شاشة", note); "حفظت بذاكرتي البصرية: ${note.take(200)}" }
        }
        "recall", "search", "list" -> {
            val memory = store.readVisualMemory()
            val shots = File(store.computer, "workspace/output/screenshots")
                .listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }
                ?.take(15).orEmpty()
            val hits = if (note.isBlank()) memory.lines().takeLast(20)
                else memory.lines().filter { it.contains(note, true) }.takeLast(20)
            buildString {
                append("ذاكرتي البصرية").append(if (note.isNotBlank()) " عن «$note»" else "")
                append(":\n")
                append(if (hits.isEmpty()) "لا وصف محفوظاً مطابقاً." else hits.joinToString("\n"))
                if (shots.isNotEmpty()) append("\nلقطات محفوظة: " +
                    shots.joinToString("، ") { it.name })
            }
        }
        else -> "إجراء visual_memory غير معروف: $action (save/note/recall)"
    }

/**
 * visual_recognize: on-device ML Kit labels + OCR of a workspace image or
 * the current browser screen. Real recognition, no key, no guessing people.
 */
suspend fun powerVisualRecognize(store: CrowStore, path: String): String {
    val file = if (path.isBlank()) powerScreenshot(store, "تعرف بصري").file
        else {
            val root = store.computer.canonicalFile
            val f = File(root, path.removePrefix("/")).canonicalFile
            if (!f.path.startsWith(root.path)) return "مسار خارج حاسوبي."
            if (!f.isFile) return "لا صورة في $path داخل حاسوبي."
            f
        }
    val analysis = CrowMedia.analyzeImageUnified(store, file,
        "صف الصورة وعناصرها ونصوصها بدقة")
    store.rememberVisual("تعرف بصري", "${file.name}: ${analysis.take(400)}")
    return "تحليل بصري موحد فعلي لـ${file.name}:\n$analysis\n" +
        "حفظت الوصف بذاكرتي البصرية. لا أخمّن هوية أشخاص خاصين من صورة."
}

// ------------------------------------------- persistent storage + database

private val storageLock = Any()

private fun storageFile(store: CrowStore): File =
    File(store.computer, "memory/persistent.json").apply { parentFile?.mkdirs() }

/** persistent_storage: durable key/value JSON in his computer (not secrets). */
fun powerPersistentStorage(store: CrowStore, action: String, key: String,
                           value: String): String = synchronized(storageLock) {
    val file = storageFile(store)
    val data = runCatching { JSONObject(if (file.exists()) file.readText() else "{}") }
        .getOrElse { JSONObject() }
    fun persist() {
        val tmp = File(file.parentFile, "persistent.json.tmp")
        tmp.writeText(data.toString())
        if (!tmp.renameTo(file)) { file.writeText(data.toString()); tmp.delete() }
    }
    when (action.lowercase()) {
        "set", "put", "save" -> when {
            key.isBlank() -> "حدّد مفتاح التخزين."
            isSensitiveStorageKey(key) ->
                "رفضت حفظ «$key» بالتخزين العادي: الأسرار مكانها إعدادات آرام المشفرة فقط."
            value.length > 20000 -> "القيمة أطول من 20000 حرف؛ احفظها ملفاً بـcreate_file."
            else -> {
                data.put(key, value); persist()
                "حُفظ فعلياً بالتخزين الدائم: $key (${value.length} حرفاً، يبقى بعد إغلاق التطبيق)."
            }
        }
        "get", "read" -> if (data.has(key)) "$key = ${data.optString(key).take(4000)}"
            else "لا قيمة محفوظة للمفتاح $key."
        "list", "keys" -> {
            val keys = data.keys().asSequence().toList()
            if (keys.isEmpty()) "التخزين الدائم فارغ."
            else "مفاتيح التخزين الدائم (${keys.size}): " + keys.joinToString("، ") {
                "$it (${data.optString(it).length} حرفاً)" }
        }
        "delete", "remove" -> if (data.has(key)) {
            data.remove(key); persist(); "حُذف $key من التخزين الدائم."
        } else "لا مفتاح $key لأحذفه."
        else -> "إجراء persistent_storage غير معروف: $action (set/get/list/delete)"
    }
}

private fun validIdent(name: String): Boolean =
    Regex("^[A-Za-z_][A-Za-z0-9_]{0,40}$").matches(name.trim())

/**
 * database_local: a real SQLite database in his computer. Parameterised
 * inserts, SELECT-only queries, validated identifiers — no raw DDL/DML
 * passthrough beyond CREATE TABLE with a checked column list.
 */
fun powerDatabaseLocal(store: CrowStore, action: String, table: String,
                       columns: String, valuesJson: String, query: String): String {
    val dbFile = File(store.computer, "memory/crow.db").apply { parentFile?.mkdirs() }
    val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
        return when (action.lowercase()) {
            "list_tables", "tables" -> {
                val names = mutableListOf<String>()
                db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' " +
                    "AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { c ->
                    while (c.moveToNext()) names += c.getString(0)
                }
                if (names.isEmpty()) "قاعدة بياناتي المحلية فارغة (memory/crow.db)."
                else "جداول قاعدة بياناتي المحلية: " + names.joinToString("، ") { name ->
                    val count = db.rawQuery("SELECT COUNT(*) FROM \"$name\"", null)
                        .use { c -> if (c.moveToFirst()) c.getLong(0) else 0 }
                    "$name ($count صفاً)"
                }
            }
            "create_table" -> {
                if (!validIdent(table)) "اسم جدول غير صالح: $table"
                else {
                    val cols = columns.split(',').map { it.trim() }.filter { it.isNotBlank() }
                    val bad = cols.firstOrNull { col ->
                        val parts = col.split(Regex("\\s+"))
                        !validIdent(parts[0]) || parts.drop(1).any { p ->
                            p.uppercase() !in setOf("TEXT", "INTEGER", "REAL", "BLOB",
                                "PRIMARY", "KEY", "NOT", "NULL", "UNIQUE", "DEFAULT",
                                "AUTOINCREMENT") }
                    }
                    if (cols.isEmpty() || bad != null)
                        "أعمدة غير صالحة: ${bad ?: columns}. مثال: id INTEGER PRIMARY KEY, name TEXT, score REAL"
                    else {
                        db.execSQL("CREATE TABLE IF NOT EXISTS \"${table.trim()}\" " +
                            "(${cols.joinToString(", ")})")
                        "أُنشئ الجدول ${table.trim()} فعلياً في قاعدة بياناتي المحلية."
                    }
                }
            }
            "insert" -> {
                if (!validIdent(table)) "اسم جدول غير صالح: $table"
                else {
                    val values = runCatching { JSONObject(valuesJson) }.getOrNull()
                        ?: return "values يجب أن يكون JSON: {\"name\":\"...\",\"score\":5}"
                    val cv = android.content.ContentValues()
                    values.keys().forEach { k ->
                        if (!validIdent(k)) return "اسم عمود غير صالح: $k"
                        when (val v = values.get(k)) {
                            is Number -> if (v is Int || v is Long) cv.put(k, v.toLong())
                                else cv.put(k, v.toDouble())
                            is Boolean -> cv.put(k, if (v) 1 else 0)
                            else -> cv.put(k, v.toString())
                        }
                    }
                    val rowId = db.insertOrThrow(table.trim(), null, cv)
                    "أُدخل صف فعلياً في ${table.trim()} (rowid=$rowId)."
                }
            }
            "query", "select" -> {
                val sql = query.trim().trimEnd(';')
                val upper = sql.uppercase()
                if (!upper.startsWith("SELECT") || sql.contains(';') ||
                    Regex("\\b(PRAGMA|ATTACH|DETACH|DROP|DELETE|UPDATE|INSERT|ALTER|CREATE|REPLACE|VACUUM)\\b")
                        .containsMatchIn(upper))
                    "الاستعلام SELECT واحد فقط للقراءة؛ الإدخال بـinsert والإنشاء بـcreate_table."
                else db.rawQuery(sql, null).use { c ->
                    val cols = c.columnNames.toList()
                    val rows = mutableListOf<String>()
                    while (c.moveToNext() && rows.size < 100) {
                        rows += cols.indices.joinToString(" | ") { i ->
                            if (c.isNull(i)) "NULL" else c.getString(i)?.take(200) ?: "" }
                    }
                    buildString {
                        append(cols.joinToString(" | ")).append("\n")
                        append(if (rows.isEmpty()) "(لا صفوف)" else rows.joinToString("\n"))
                        if (rows.size >= 100) append("\n(أول 100 صف فقط)")
                    }
                }
            }
            else -> "إجراء database_local غير معروف: $action (list_tables/create_table/insert/query)"
        }
    } catch (e: Throwable) {
        return "خطأ قاعدة البيانات المحلية: ${e.message ?: e.javaClass.simpleName}"
    } finally { try { db.close() } catch (e: Throwable) {} }
}

// -------------------------------------------------------- smart scheduling

/** smart_scheduler: Arabic times, explicit dates, repeats that chain. */
fun powerSmartScheduler(store: CrowStore, action: String, request: String): String {
    return when (action.lowercase()) {
        "list" -> {
            val list = store.loadSchedules()
            if (list.isEmpty()) "لا مهام مجدولة قادمة."
            else list.joinToString("\n") { "⏰ ${scheduleLabel(it.atMillis)} — ${it.task}" }
        }
        "cancel" -> {
            if (request.isBlank()) return "حدّد المهمة المجدولة التي ألغيها (اسمها أو معرفها)."
            val list = store.loadSchedules()
            val match = list.firstOrNull {
                it.id == request.trim() || it.task.contains(request.trim(), true) }
                ?: return "لا مهمة مجدولة مطابقة لـ«$request»."
            store.removeSchedule(match.id)
            // No per-job name exists, so clear the tag and re-queue the rest.
            try {
                WorkManager.getInstance(store.appContext)
                    .cancelAllWorkByTag("crow_schedule")
                store.loadSchedules().forEach { enqueueSchedule(store.appContext, it) }
            } catch (e: Throwable) { /* list removal still stands */ }
            "أُلغيت فعلياً: «${match.task}» (${scheduleLabel(match.atMillis)}). " +
                "بقية المهام أُعيدت جدولتها كما هي."
        }
        else -> {
            val smart = parseSmartSchedule(request)
                ?: return "ما فهمت وقت الجدولة؛ جرّب: «باجر الصبح ابحث عن كذا»، " +
                    "«بعد ٣ أيام الساعة 6»، «2026-12-25 18:30»، أو «كل يوم الساعة 9»."
            store.saveSchedule(smart.schedule)
            enqueueSchedule(store.appContext, smart.schedule)
            "⏰ جُدولت فعلياً: «${smart.schedule.task.take(160)}» — " +
                scheduleLabel(smart.schedule.atMillis) +
                (if (smart.repeat.isNotBlank())
                    "، وتتكرر ${smart.repeat} (أعيد جدولة نفسي عند كل تنفيذ)" else "") +
                ". سأنفذها بالتوقيت وأشعرك."
        }
    }
}

// ------------------------------------------------------------- web server

/** LAN web server over a workspace folder. Approval-gated start, GET only. */
object CrowWebServer {
    @Volatile private var socket: ServerSocket? = null
    @Volatile var port: Int = 0; private set
    @Volatile var rootPath: String = ""; private set
    @Volatile var requests: Int = 0; private set
    val running: Boolean get() = socket?.isClosed == false

    fun localIp(): String = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress ?: "127.0.0.1"
    } catch (e: Throwable) { "127.0.0.1" }

    @Synchronized fun start(root: File, wantedPort: Int): String {
        if (running) return "الخادم يعمل أصلاً على http://${localIp()}:$port/ من $rootPath"
        val server = ServerSocket(wantedPort)
        socket = server; port = server.localPort
        rootPath = root.absolutePath; requests = 0
        val pool = Executors.newCachedThreadPool { r ->
            Thread(r, "crow-web").apply { isDaemon = true } }
        Thread({
            while (!server.isClosed) {
                val client = try { server.accept() } catch (e: Throwable) { break }
                pool.execute { serve(client, root) }
            }
        }, "crow-web-accept").apply { isDaemon = true }.start()
        return "شغّلت خادم ويب حقيقياً: http://${localIp()}:$port/ " +
            "(محلياً http://127.0.0.1:$port/) يقدّم ${root.name}/ فقط، قراءة GET فقط. " +
            "أوقفه بـweb_server stop متى شئت."
    }

    @Synchronized fun stop(): String {
        val was = running
        try { socket?.close() } catch (e: Throwable) {}
        socket = null
        return if (was) "أوقفت خادم الويب (خدم $requests طلباً)." else "خادم الويب غير مشغّل."
    }

    private fun serve(client: Socket, root: File) {
        try {
            client.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val requestLine = reader.readLine() ?: return
            while (true) { val h = reader.readLine(); if (h.isNullOrBlank()) break }
            val parts = requestLine.split(' ')
            val out = client.getOutputStream()
            fun respond(code: Int, type: String, body: ByteArray) {
                out.write(("HTTP/1.1 $code\r\nContent-Type: $type\r\n" +
                    "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n")
                    .toByteArray(Charsets.UTF_8))
                out.write(body); out.flush()
            }
            if (parts.size < 2 || parts[0] != "GET") {
                respond(405, "text/plain; charset=utf-8", "GET only".toByteArray()); return
            }
            requests++
            val rawPath = URLDecoder.decode(parts[1].substringBefore('?'), "UTF-8")
            val rel = rawPath.trim('/').ifBlank { "index.html" }
            val rootCanon = root.canonicalFile
            var file = File(rootCanon, rel).canonicalFile
            if (!file.path.startsWith(rootCanon.path)) {
                respond(403, "text/plain; charset=utf-8", "Forbidden".toByteArray()); return
            }
            if (file.isDirectory) file = File(file, "index.html")
            if (!file.isFile) {
                // Directory listing for folders without index, names only.
                val dir = File(rootCanon, rel).canonicalFile
                if (dir.isDirectory && dir.path.startsWith(rootCanon.path)) {
                    val items = dir.listFiles()?.sortedBy { it.name }.orEmpty()
                        .joinToString("") { f ->
                            val href = URLEncoder.encode(f.name, "UTF-8")
                                .replace("+", "%20")
                            "<li><a href=\"$href\">${f.name}</a>" +
                                (if (f.isDirectory) "/" else " (${f.length()} B)") + "</li>" }
                    respond(200, "text/html; charset=utf-8",
                        ("<html dir=\"rtl\"><meta charset=\"utf-8\">" +
                            "<title>الغراب</title><h2>ملفات الغراب</h2><ul>$items</ul></html>")
                            .toByteArray(Charsets.UTF_8))
                } else respond(404, "text/plain; charset=utf-8",
                    "Not found".toByteArray())
                return
            }
            if (file.length() > 100L * 1024 * 1024) {
                respond(413, "text/plain; charset=utf-8", "Too large".toByteArray()); return
            }
            val type = when (file.extension.lowercase()) {
                "html", "htm" -> "text/html; charset=utf-8"
                "css" -> "text/css"; "js" -> "text/javascript"
                "json" -> "application/json"; "txt", "md" -> "text/plain; charset=utf-8"
                "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"
                "gif" -> "image/gif"; "svg" -> "image/svg+xml"
                "mp4" -> "video/mp4"; "mp3" -> "audio/mpeg"; "pdf" -> "application/pdf"
                else -> "application/octet-stream"
            }
            respond(200, type, file.readBytes())
        } catch (e: Throwable) { /* one bad request never kills the server */ }
        finally { try { client.close() } catch (e: Throwable) {} }
    }
}

suspend fun powerWebServer(store: CrowStore, action: String, portText: String,
                           path: String,
                           approval: suspend (String, String) -> Boolean): String {
    return when (action.lowercase()) {
        "status" -> if (CrowWebServer.running)
            "خادم الويب يعمل: http://${CrowWebServer.localIp()}:${CrowWebServer.port}/ " +
                "من ${CrowWebServer.rootPath}، خدم ${CrowWebServer.requests} طلباً."
        else "خادم الويب متوقف. شغّله بـweb_server start (بموافقتك، يظهر على شبكتك المحلية)."
        "stop" -> CrowWebServer.stop()
        else -> {
            if (CrowWebServer.running)
                return "خادم الويب يعمل أصلاً: http://${CrowWebServer.localIp()}:${CrowWebServer.port}/ " +
                    "من ${CrowWebServer.rootPath} (أوقفه أولاً إن أردت مجلداً/منفذاً آخر)."
            val root = store.computer.canonicalFile
            val dir = File(root, path.ifBlank { "workspace/webroot" }.removePrefix("/"))
                .canonicalFile
            if (!dir.path.startsWith(root.path)) "مسار خارج حاسوبي."
            else {
                dir.mkdirs()
                val index = File(dir, "index.html")
                if (!index.exists()) index.writeText(
                    "<html dir=\"rtl\"><meta charset=\"utf-8\"><title>الغراب</title>" +
                        "<body style=\"background:#0b0507;color:#f5e9ec;font-family:sans-serif\">" +
                        "<h1>🐦‍⬛ خادم الغراب</h1><p>ملفاتي في ${dir.name}/ تظهر هنا.</p></body></html>")
                val port = portText.toIntOrNull()?.coerceIn(1024, 65535) ?: 8765
                if (!approval("web_server",
                        "تشغيل خادم ويب على الشبكة المحلية: http://${CrowWebServer.localIp()}:$port/ " +
                            "يقدّم ${dir.name}/ قراءة فقط لأجهزة شبكتك"))
                    "رفض آرام تشغيل خادم الويب."
                else withContext(Dispatchers.IO) { CrowWebServer.start(dir, port) }
            }
        }
    }
}

// ------------------------------------------------------------------ tunnel

/** Approval-only public tunnel via a real cloudflared/ngrok binary if present. */
object CrowTunnel {
    @Volatile private var process: Process? = null
    @Volatile var publicUrl: String = ""; private set
    @Volatile var logTail: String = ""; private set
    val running: Boolean get() = process?.isAlive == true

    fun findBinary(store: CrowStore): Pair<File, String>? {
        val candidates = listOf(
            "tools/cloudflared" to "cloudflared", "workspace/tools/cloudflared" to "cloudflared",
            "tools/ngrok" to "ngrok", "workspace/tools/ngrok" to "ngrok")
        for ((rel, kind) in candidates) {
            val f = File(store.computer, rel)
            if (f.isFile && f.length() > 1_000_000) return f to kind
        }
        return null
    }

    @Synchronized fun start(binary: File, kind: String, port: Int): String {
        if (running) return "النفق يعمل أصلاً: $publicUrl"
        binary.setExecutable(true)
        val cmd = if (kind == "cloudflared")
            listOf(binary.absolutePath, "tunnel", "--url",
                "http://127.0.0.1:$port", "--no-autoupdate")
        else listOf(binary.absolutePath, "http", port.toString(), "--log=stdout")
        val p = ProcessBuilder(cmd).redirectErrorStream(true).start()
        process = p; publicUrl = ""; logTail = ""
        Thread({
            try {
                p.inputStream.bufferedReader().forEachLine { line ->
                    logTail = (logTail + "\n" + line).takeLast(3000)
                    Regex("https://[A-Za-z0-9.-]+\\.(trycloudflare\\.com|ngrok-free\\.app|ngrok\\.io)")
                        .find(line)?.let { publicUrl = it.value }
                }
            } catch (e: Throwable) { /* process ended */ }
        }, "crow-tunnel-log").apply { isDaemon = true }.start()
        return "بدأت النفق بـ$kind نحو المنفذ $port؛ الرابط العام يظهر بـtunnel status خلال ثوانٍ."
    }

    @Synchronized fun stop(): String {
        val was = running
        try { process?.destroy() } catch (e: Throwable) {}
        process = null; publicUrl = ""
        return if (was) "أوقفت النفق العام." else "لا نفق يعمل."
    }
}

suspend fun powerTunnel(store: CrowStore, action: String, portText: String,
                        approval: suspend (String, String) -> Boolean): String {
    return when (action.lowercase()) {
        "status" -> when {
            CrowTunnel.running && CrowTunnel.publicUrl.isNotBlank() ->
                "النفق العام يعمل: ${CrowTunnel.publicUrl} (بموافقتك فقط؛ أوقفه بـtunnel stop)"
            CrowTunnel.running -> "النفق يبدأ؛ آخر سجل:\n${CrowTunnel.logTail.takeLast(800)}"
            else -> "لا نفق يعمل. النفق لا يشتغل إلا بموافقتك الصريحة كل مرة."
        }
        "stop" -> CrowTunnel.stop()
        else -> {
            if (CrowTunnel.running)
                return "النفق يعمل أصلاً: ${CrowTunnel.publicUrl.ifBlank { "(الرابط يجهز)" }}"
            val port = portText.toIntOrNull()?.coerceIn(1, 65535)
                ?: if (CrowWebServer.running) CrowWebServer.port else 8765
            val found = CrowTunnel.findBinary(store)
            if (found == null)
                "لا يوجد cloudflared/ngrok مثبّتاً في حاسوبي بعد، فلا أدّعي نفقاً وهمياً. " +
                    "ثبّته بـfind_install_tool (حزمة cloudflared الرسمية، بموافقتك وتحقق مصدر) " +
                    "ثم اطلب tunnel start من جديد، وسأشغّله فعلياً نحو المنفذ $port."
            else if (!approval("tunnel",
                    "فتح نفق عام (${found.second}) يجعل http://127.0.0.1:$port مكشوفاً على الإنترنت برابط عام"))
                "رفض آرام فتح النفق؛ لم يُكشف شيء."
            else withContext(Dispatchers.IO) { CrowTunnel.start(found.first, found.second, port) }
        }
    }
}

// ---------------------------------------------------------------- outreach

/**
 * outreach (approval-gated sensitive tool): one real recipient, message
 * shown in the approval card. Web forms are filled+submitted by Crow after
 * approval; email/WhatsApp/Telegram open the real compose screen with the
 * text ready and آرام presses send — no bulk, no spam, no fake accounts.
 */
suspend fun powerOutreach(store: CrowStore, channel: String, to: String,
                          subject: String, message: String): String {
    outreachProblem(channel, to, message)?.let { return it }
    val ctx = store.appContext
    return when (channel.lowercase()) {
        "form", "web_form", "website" -> {
            CrowBrowser.open(ctx, to)
            delay(1000)
            val st = powerPageState(store)
            if (st.optBoolean("captcha") || st.optBoolean("otp"))
                return "فتحت نموذج التواصل في $to لكنه يطلب CAPTCHA/رمزاً؛ " +
                    "يعرض لك ولا أتجاوزه، والرسالة لم تُرسل."
            val filled = powerFill(store, listOf(
                FillSpec("name", "name", ""), FillSpec("email", "email", ""),
                FillSpec("generic", "subject", subject),
                FillSpec("generic", "message", message),
                FillSpec("generic", "رسالة", message)))
            if (filled.optJSONArray("filled")?.length() == 0)
                return "فتحت $to ولم أجد حقول تواصل أعبّيها؛ الرسالة لم تُرسل.\n" +
                    stateSummary(st, 2000)
            val clicked = powerSubmit(store)
            if (clicked == "no-submit")
                "عبّيت نموذج التواصل في $to لكن لم أجد زر إرسال؛ لم تُرسل الرسالة بعد."
            else "أرسلت رسالتك فعلياً عبر نموذج $to بموافقتك " +
                "(عبّيت ${jsonArrayText(filled.optJSONArray("filled"))} وضغطت الإرسال). " +
                "حالة الصفحة بعدها:\n" + stateSummary(powerPageState(store), 1800)
        }
        "email", "mail" -> {
            val uri = Uri.parse("mailto:" + Uri.encode(to) +
                "?subject=" + Uri.encode(subject) + "&body=" + Uri.encode(message))
            withContext(Dispatchers.Main) {
                ctx.startActivity(Intent(Intent.ACTION_SENDTO, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "جهّزت إيميلاً حقيقياً إلى $to في تطبيق بريدك بموافقتك؛ " +
                "راجعه واضغط إرسال بنفسك (لا أرسل بريداً من حسابك خفية)."
        }
        "whatsapp" -> {
            val number = to.replace(Regex("[^0-9]"), "")
            val uri = Uri.parse("https://wa.me/$number?text=" + Uri.encode(message))
            withContext(Dispatchers.Main) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "فتحت محادثة واتساب حقيقية مع $to ورسالتك جاهزة بموافقتك؛ اضغط إرسال بنفسك."
        }
        "telegram" -> {
            val user = to.trim().removePrefix("@")
            val uri = Uri.parse("https://t.me/$user")
            withContext(Dispatchers.Main) {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, uri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "فتحت محادثة تيليغرام @$user بموافقتك؛ الصق رسالتك واضغط إرسال بنفسك: $message"
        }
        else -> "قناة تواصل غير معروفة: $channel"
    }
}

// ------------------------------------------------------- download + run file

/** Download a file then run it if it is a script — approval before execution. */
suspend fun powerDownloadAndRun(store: CrowStore, url: String, path: String,
                                approval: suspend (String, String) -> Boolean,
                                onAttachment: (CreatedMedia) -> Unit): String {
    var file: File? = null
    if (url.isNotBlank()) {
        if (!approval("download_and_run", "تحميل $url ثم تشغيله إن كان سكربتاً"))
            return "رفض آرام التحميل والتشغيل."
        val downloaded = downloadLargeFile(store, url, "")
        if (!downloaded.contains("نُزّل فعلياً")) return downloaded
        val name = downloaded.substringAfter("workspace/downloads/")
            .substringBefore(' ').trim()
        file = File(store.computer, "workspace/downloads/$name")
    } else if (path.isNotBlank()) {
        val root = store.computer.canonicalFile
        val f = File(root, path.removePrefix("/")).canonicalFile
        if (!f.path.startsWith(root.path) || !f.isFile) return "لا ملف في $path داخل حاسوبي."
        if (!approval("download_and_run", "تشغيل ملف من حاسوبي: $path"))
            return "رفض آرام تشغيل $path."
        file = f
    } else return "أعطني رابطاً للتحميل أو مسار ملف في حاسوبي."
    val target = file ?: return "تعذّر تحديد الملف."
    val language = when (target.extension.lowercase()) {
        "py" -> "python"; "js" -> "javascript"; "lua" -> "lua"
        "java" -> "java"; "sql" -> "sql"; "sh" -> "shell"
        else -> ""
    }
    if (language.isBlank()) {
        onAttachment(CreatedMedia(target, "file", ""))
        return "الملف جاهز في حاسوبي وأرسلته لك: ${target.name} (${target.length()} بايت). " +
            "امتداده لا يُشغَّل مباشرة هنا؛ أفتحه/أحلله بأدواتي إن طلبت."
    }
    val code = target.readText(Charsets.UTF_8).take(400000)
    return "شغّلت ${target.name} فعلياً ($language) بعد موافقتك:\n" +
        runCode(store, language, code, target.name, onAttachment)
}

// ---------------------------------------------------------------- workflow

/**
 * workflow: a real multi-step run on the live browser/computer, step by
 * step with a log, stopping honestly at CAPTCHA/2FA (shown to آرام) or the
 * first failed assertion. Sensitive steps share ONE approval card up front.
 * Steps JSON: [{"action":"open","url":"..."},{"action":"type","field":"email"},
 * {"action":"submit"},{"action":"assert_text","text":"welcome"},
 * {"action":"screenshot"},{"action":"download","url":"..."},
 * {"action":"run_file","path":"workspace/x.py"},{"action":"wait","seconds":3},
 * {"action":"schedule","request":"باجر الساعة 9 ..."}]
 */
suspend fun powerWorkflow(store: CrowStore, name: String, stepsJson: String,
                          approval: suspend (String, String) -> Boolean,
                          login: suspend (String, String) -> Boolean,
                          onAttachment: (CreatedMedia) -> Unit): String {
    val steps = runCatching { JSONArray(stepsJson) }.getOrElse {
        return "steps يجب أن يكون JSON array من الخطوات، كل خطوة {\"action\":...}."
    }
    if (steps.length() == 0) return "سير العمل فارغ؛ أعطني خطوات حقيقية."
    if (steps.length() > 30) return "سير العمل أطول من 30 خطوة؛ قسّمه."
    val sensitive = workflowSensitiveSteps(stepsJson)
    if (sensitive.isNotEmpty() && !approval("workflow",
            "سير عمل «${name.ifBlank { "بلا اسم" }}» (${steps.length()} خطوة) فيه خطوات حساسة: " +
                sensitive.joinToString("، ")))
        return "رفض آرام سير العمل؛ لم تُنفذ أي خطوة."
    // Inside an approved workflow, per-step approval is already covered.
    val covered: suspend (String, String) -> Boolean = { _, _ -> true }
    val log = StringBuilder("سير عمل «${name.ifBlank { "بلا اسم" }}»:\n")
    for (i in 0 until steps.length()) {
        val step = steps.optJSONObject(i) ?: continue
        val action = step.optString("action").lowercase()
        LiveWork.log("خطوة ${i + 1}/${steps.length()}: $action",
            step.toString().take(300), "step")
        val result = try {
            when (action) {
                "open", "goto" -> powerFullBrowser(store, "open",
                    step.optString("url"), "", "", "", covered, onAttachment)
                "click" -> powerFullBrowser(store, "click", "",
                    step.optString("text"), "", "", covered, onAttachment)
                "type" -> powerBrowserType(store, step.optString("url"),
                    step.optString("fields"), step.optString("field"),
                    step.optString("value"), step.optBoolean("submit", false), covered)
                "type_submit", "submit" -> powerBrowserType(store,
                    step.optString("url"), step.optString("fields"),
                    step.optString("field"), step.optString("value"), true, covered)
                "fill_identity" -> powerFullBrowser(store, "fill_identity",
                    step.optString("url"), "", "", "", covered, onAttachment)
                "account_create" -> powerAccountCreate(store,
                    step.optString("url"), step.optString("purpose"), login)
                "site_login" -> powerSiteLogin(store, step.optString("url"),
                    step.optString("reason"), login)
                "scroll" -> powerFullBrowser(store, "scroll", "",
                    step.optString("text"), step.optString("value"), "",
                    covered, onAttachment)
                "back", "forward", "reload", "read", "state" ->
                    powerFullBrowser(store, action, "", "", "", "", covered, onAttachment)
                "screenshot" -> powerFullBrowser(store, "screenshot", "",
                    step.optString("text"), "", "", covered, onAttachment)
                "download" -> powerFullBrowser(store, "download",
                    step.optString("url"), step.optString("text"),
                    step.optString("name"), "", covered, onAttachment)
                "download_and_run" -> powerDownloadAndRun(store,
                    step.optString("url"), step.optString("path"), covered, onAttachment)
                "run_file" -> powerDownloadAndRun(store, "",
                    step.optString("path"), covered, onAttachment)
                "wait" -> {
                    val secs = step.optInt("seconds", 3).coerceIn(1, 30)
                    delay(secs * 1000L); "انتظرت $secs ثانية."
                }
                "assert_text" -> {
                    val needle = step.optString("text")
                    val page = CrowBrowser.extractText()
                    if (needle.isNotBlank() && page.contains(needle, true))
                        "✓ وجدت «$needle» في الصفحة فعلاً."
                    else "✗ لم أجد «$needle» في الصفحة؛ أوقف سير العمل هنا بصدق."
                }
                "schedule" -> powerSmartScheduler(store, "add",
                    step.optString("request"))
                "outreach" -> powerOutreach(store, step.optString("channel"),
                    step.optString("to"), step.optString("subject"),
                    step.optString("message"))
                "web_server" -> powerWebServer(store, step.optString("op", "start"),
                    step.optString("port"), step.optString("path"), covered)
                "tunnel" -> powerTunnel(store, step.optString("op", "start"),
                    step.optString("port"), covered)
                else -> "خطوة غير معروفة: $action"
            }
        } catch (e: Throwable) {
            "تعثرت الخطوة: ${e.message ?: e.javaClass.simpleName}"
        }
        log.append("${i + 1}. $action ← ").append(result.take(700)).append("\n")
        val st = powerPageState(store)
        if ((st.optBoolean("captcha") || st.optBoolean("otp")) &&
            action !in setOf("account_create", "site_login")) {
            val done = login(CrowBrowser.url.value,
                "سير العمل توقف عند CAPTCHA/رمز تحقق — أكمله أنت يا آرام")
            log.append(if (done) "أكمل آرام التحقق؛ أتابع الخطوات.\n"
                else "توقف سير العمل عند CAPTCHA/رمز بانتظار آرام؛ لم أتجاوزه.\n")
            if (!done) break
        }
        if (result.startsWith("✗") || result.contains("رفض آرام")) break
    }
    store.rememberVisual("سير عمل", "${name.ifBlank { "بلا اسم" }}: " +
        log.toString().replace(Regex("\\s+"), " ").take(300))
    return log.toString().take(12000)
}

/** power_status: honest live state of every power tool. */
fun powerStatus(store: CrowStore): String = buildString {
    append("أدوات القوة عندي وحالتها الحقيقية:\n")
    append("- متصفح حي كامل full_browser + browser_type + headless_browser: ")
    append(if (CrowBrowser.url.value.isBlank()) "جاهز، لا صفحة مفتوحة"
        else "على ${CrowBrowser.url.value}").append("\n")
    append("- حسابات: ").append(powerAccountSummary(store)).append("\n")
    append("- خادم ويب: ").append(if (CrowWebServer.running)
        "يعمل http://${CrowWebServer.localIp()}:${CrowWebServer.port}/" else "متوقف").append("\n")
    append("- نفق: ").append(when {
        CrowTunnel.running && CrowTunnel.publicUrl.isNotBlank() -> CrowTunnel.publicUrl
        CrowTunnel.running -> "يبدأ"
        CrowTunnel.findBinary(store) != null -> "متوقف (ثنائي جاهز، بموافقتك فقط)"
        else -> "متوقف (لا cloudflared مثبّتاً بعد)"
    }).append("\n")
    append("- تخزين دائم + قاعدة SQLite محلية + ذاكرة بصرية + تعرف بصري ML Kit + جدولة ذكية: جاهزة\n")
    append("- مهام مجدولة قادمة: ${store.loadSchedules().size}\n")
    append("حدود صادقة: CAPTCHA/2FA/رمز SMS يعرض لآرام ولا يُتجاوز، لا أرقام وهمية، " +
        "لا إيميل مؤقت، لا بطاقات دفع، لا Metasploit. الحسابات والتواصل والنفق والخادم بموافقة آرام.")
}
