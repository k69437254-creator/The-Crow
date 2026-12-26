package com.thecrow.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

// Crow Agent 1.99.69 — آرام live screenshots: «شنو هذا
// الغباء!» He said «راسل @Ro_gy» and gave the user; Crow
// wrote the WHOLE intro message together with the user
// into Telegram's SEARCH box, sent 0, received 0, and a
// browser globe sat over the Telegram window. His exact
// correction: write the user or the person's name in the
// search box, enter his account, then send him the
// message. Roots: no code anywhere knew a search box
// from a message composer — every field picker accepted
// the biggest visible input, so with the chat not yet
// open the search box WAS the "composer"; the foreign-
// draft guard then read Crow's own mistaken text as
// someone else's and returned asking «استمر». And the
// connector window identity was split (catalog
// "telegram" vs opened "connector:telegram" vs forced
// "browser"), so title said Telegram over a browser icon.
//
// Fix, general for every connector:
//  1. Field kind is classified everywhere (search fields
//     are NEVER a message composer; a message is typed
//     only into a real chat composer).
//  2. Messaging a person runs آرام's exact sequence:
//     search box gets ONLY the @user or name, the result
//     matching that person is opened, the chat composer
//     is verified, only then the message is sent there,
//     and the loop stays active until آرام stops it.
//  3. Crow's own mistaken draft in a search box is
//     cleared by Crow himself and the sequence redone —
//     never a blocked return asking «استمر».
//  4. One canonical connector identity
//     (connector:<id>) in catalog, window, taskbar, live
//     surface and Using badge, with the connector's real
//     official logo — never a browser globe over it.
// VPN is NOT part of this batch (آرام: «لا عادي مشكلة
// الـvpn طبيعية»); the standing VPN/Tor policy is kept.

const val CROW19969_BATCH = true

/** What a page input really is. Pure. A search box must
 *  never receive a message; only "message" may. */
fun crow19969FieldKind(type: String, placeholder: String,
                       ariaLabel: String, role: String,
                       idAndClass: String,
                       contentEditable: Boolean): String {
    val t = type.lowercase().trim()
    val hay = (placeholder + " " + ariaLabel + " " + role +
        " " + idAndClass).lowercase()
    if (t == "password") return "password"
    if (t == "search" || role.lowercase() == "searchbox" ||
        listOf("search", "بحث", "ابحث", "find people",
            "find a chat", "search chats", "search messages")
            .any { it in hay }) return "search"
    if (listOf("message", "رسالة", "اكتب رسالة",
            "write a message", "type a message",
            "send a message", "reply", "رد على",
            "comment", "تعليق", "اكتب تعليق")
            .any { it in hay }) return "message"
    if (contentEditable) return "message"
    return "other"
}

/** The ONLY text that may go into a search box when
 *  messaging a person: his @user or his name, never the
 *  message. Pure. */
fun crow19969SearchQuery(person: String): String =
    person.trim().removePrefix("@").trim()

/** Canonical desktop/window identity of a connector.
 *  Pure. One identity everywhere, no bare-id split. */
fun crow19969ConnectorAppId(connectorId: String): String =
    "connector:" + connectorId.trim().lowercase()

/** Normalize any app identity: a bare connector id and
 *  "browser" inside an active connector session both
 *  become the canonical connector identity, so title
 *  and icon can never disagree. Pure. */
fun crow19969CanonicalApp(app: String,
                          activeConnectorId: String): String {
    val a = app.trim()
    if (a.startsWith("connector:")) return a.lowercase()
    if (crow19954Connector(a) != null && a != "browser")
        return crow19969ConnectorAppId(a)
    if (a == "browser" && activeConnectorId.isNotBlank())
        return crow19969ConnectorAppId(activeConnectorId)
    return a
}

/** Is this draft Crow's own mistaken text (the pending
 *  message, or containing it) rather than someone
 *  else's? Then Crow clears it himself and redoes the
 *  sequence instead of blocking. Pure. */
fun crow19969OwnMistakenDraft(draft: String,
                              pending: String): Boolean {
    val handle = Regex("@[A-Za-z0-9_]+")
    val punct = Regex("[،,.:؛;!?؟\"'«»()\\[\\]]")
    val d = crow136Normalize(
        draft.replace(handle, " ").replace(punct, " "))
    val p = crow136Normalize(
        pending.replace(handle, " ").replace(punct, " "))
    if (d.isBlank() || p.isBlank()) return false
    return d == p || d.contains(p) || p.contains(d)
}

fun crow19969PromptNote(): String =
    "\nقواعد 1.99.69 الملزمة من آرام: من يقول لك راسل " +
    "هذا الشخص وينطيك user أو اسم، التسلسل حرفياً: " +
    "اكتب الـuser أو اسم الشخص وحده بخانة البحث، " +
    "ادخل على حسابه من النتيجة المطابقة، وبعدها دز " +
    "له الرسالة بخانة رسالته الحقيقية وابقَ نشطاً " +
    "ترد عليه كلما جاوب حتى يوقفك آرام. ممنوع " +
    "نهائياً كتابة الرسالة أو أي جزء منها بخانة البحث، " +
    "وممنوع اعتبار خانة البحث خانة رسالة. إن كتبت " +
    "غلطاً بخانة البحث امسحها بنفسك وأعد التسلسل، " +
    "لا ترجع تطلب «استمر»."

// -------------------------------------------------- page JS
// Tag the real search box / message composer / matching
// result so Kotlin drives them by selector. Search and
// message fields are classified by the same rules as
// crow19969FieldKind; a search box is never a composer.

private const val CROW19969_JS = """
function crow19969Vis(e){if(!e||!e.getBoundingClientRect)
  return false;var r=e.getBoundingClientRect();
  if(r.width<2||r.height<2)return false;
  var st=window.getComputedStyle(e);
  return st.display!=='none'&&st.visibility!=='hidden'&&
    parseFloat(st.opacity||'1')>0.05;}
function crow19969Kind(e){
  var t=(e.type||'').toLowerCase();
  var hay=((e.getAttribute('placeholder')||'')+' '+
    (e.getAttribute('aria-label')||'')+' '+
    (e.getAttribute('role')||'')+' '+(e.id||'')+' '+
    ((e.className&&e.className.baseVal!==undefined?
      e.className.baseVal:e.className)||'')).toLowerCase();
  if(t==='password')return 'password';
  if(t==='search'||e.getAttribute('role')==='searchbox'||
     /search|بحث|ابحث|find people|find a chat|search chats/.test(hay))
    return 'search';
  if(/message|رسالة|اكتب رسالة|write a message|type a message|send a message|reply|comment|تعليق/.test(hay))
    return 'message';
  if(e.isContentEditable)return 'message';
  return 'other';}
function crow19969Fields(){
  return [].slice.call(document.querySelectorAll(
    'textarea,[contenteditable="true"],[contenteditable=""],'+
    'input[type=text],input[type=search],input:not([type])'))
    .filter(function(e){return crow19969Vis(e)&&
      !e.disabled&&!e.readOnly;});}
function crow19969Val(e){
  return e.isContentEditable?(e.innerText||''):(e.value||'');}
function crow19969Clear(e){
  try{e.focus();}catch(_){}
  if(e.isContentEditable){e.innerHTML='';}
  else{var proto=e.tagName==='TEXTAREA'?
      window.HTMLTextAreaElement.prototype:
      window.HTMLInputElement.prototype;
    var d=Object.getOwnPropertyDescriptor(proto,'value');
    if(d&&d.set)d.set.call(e,'');else e.value='';}
  e.dispatchEvent(new Event('input',{bubbles:true}));
  e.dispatchEvent(new Event('change',{bubbles:true}));
  return crow19969Val(e).length;}
function crow19969Tag(){
  var search=null,composer=null,bestS=0,bestC=0;
  crow19969Fields().forEach(function(e){
    var k=crow19969Kind(e);var r=e.getBoundingClientRect();
    var area=r.width*r.height;
    if(k==='search'&&area>bestS){bestS=area;search=e;}
    if(k==='message'){
      var sc=area+(r.bottom>window.innerHeight*0.5?100000:0);
      if(sc>bestC){bestC=sc;composer=e;}}});
  document.querySelectorAll('[data-crow-search]').forEach(
    function(e){e.removeAttribute('data-crow-search');});
  document.querySelectorAll('[data-crow-composer]').forEach(
    function(e){e.removeAttribute('data-crow-composer');});
  if(search)search.setAttribute('data-crow-search','1');
  if(composer)composer.setAttribute('data-crow-composer','1');
  var body=document.body?document.body.innerText:'';
  var head='';
  [].slice.call(document.querySelectorAll(
    'header,[class*=header i],[class*=Header]'))
   .forEach(function(e){if(crow19969Vis(e))
     head+=' '+(e.innerText||'');});
  return JSON.stringify({
    url:location.href,head:head.slice(0,500),
    hasSearch:!!search,hasComposer:!!composer,
    searchVal:search?crow19969Val(search):'',
    composerVal:composer?crow19969Val(composer):'',
    login:!!document.querySelector('input[type=password]')||
      /confirm your country code|log in to telegram|sign in to continue/i.test(body),
    captcha:!!document.querySelector(
      'iframe[src*=captcha i],iframe[src*=recaptcha i],.g-recaptcha')});
}
function crow19969ClickResult(query){
  var q=query.toLowerCase().replace(/^@/,'');
  var els=[].slice.call(document.querySelectorAll(
    'a,button,[role=button],[role=listitem],li,div,span'))
    .filter(function(e){return crow19969Vis(e);});
  var best=null,bestScore=-1;
  els.forEach(function(e){
    var t=((e.innerText||e.textContent||'')+'')
      .replace(/\s+/g,' ').trim().toLowerCase();
    if(!t||t.length>220)return;
    var score=-1;
    if(t==='@'+q||t===q)score=100;
    else if(t.indexOf('@'+q)>=0)score=90;
    else if(t.indexOf(q)>=0)score=60;
    if(score<0)return;
    var r=e.getBoundingClientRect();
    score-=Math.min(30,(r.width*r.height)/40000);
    if(score>bestScore){bestScore=score;best=e;}});
  if(!best)return JSON.stringify({clicked:false});
  var target=best.closest('a,button,[role=button],li')||best;
  try{target.scrollIntoView({block:'center'});}catch(_){}
  target.click();
  return JSON.stringify({clicked:true,
    text:(best.innerText||'').slice(0,120)});
}
"""

private suspend fun crow19969Js(script: String): String {
    val wv = CrowBrowser.currentView() ?: return ""
    val raw = withContext(Dispatchers.Main) {
        val d = CompletableDeferred<String>()
        try {
            wv.evaluateJavascript(script) { d.complete(it ?: "\"\"") }
        } catch (e: Throwable) { d.complete("\"\"") }
        withTimeoutOrNull(10000) { d.await() } ?: "\"\""
    }
    return runCatching {
        JSONObject("{\"v\":$raw}").optString("v")
    }.getOrElse { raw.trim('"') }
}

private suspend fun crow19969Tag(): JSONObject? =
    runCatching {
        JSONObject(crow19969Js(
            "(function(){" + CROW19969_JS +
                "return crow19969Tag();})()"))
    }.getOrNull()

/** آرام's exact sequence for messaging a person, general
 *  for every connector: search box gets ONLY the @user
 *  or name, the matching result is opened, the real chat
 *  composer is verified. Returns "ready" when the
 *  person's chat composer is open, "blocked:<reason>"
 *  on a real blocker (login/CAPTCHA — shown to آرام,
 *  never bypassed), or "searching" while still working.
 *  The message itself is NEVER typed here. */
suspend fun crow19969OpenPersonChat(store: CrowStore,
        person: String, pendingMessage: String): String {
    val query = crow19969SearchQuery(person)
    if (query.isBlank()) return "ready"
    var attempt = 0
    while (attempt < 6) {
        attempt++
        crow141CheckStop(store)
        val tag = crow19969Tag()
        if (tag == null) { delay(1200); continue }
        if (tag.optBoolean("captcha"))
            return "blocked:CAPTCHA ظاهر بالصفحة"
        val identityOk = run {
            val u = tag.optString("url").lowercase()
            val head = tag.optString("head").lowercase()
            val q = query.lowercase()
            u.contains("@$q") || u.contains("/$q") ||
                head.contains("@$q") || head.contains(q) ||
                !tag.optBoolean("hasSearch")
        }
        if (tag.optBoolean("hasComposer") &&
            !tag.optBoolean("login") && identityOk) {
            // Chat composer open: if Crow's own mistaken
            // text sits in the search box, clear it first.
            if (tag.optBoolean("hasSearch") &&
                crow19969OwnMistakenDraft(
                    tag.optString("searchVal"),
                    pendingMessage)) {
                crow19969Js("(function(){" + CROW19969_JS +
                    "var e=document.querySelector(" +
                    "'[data-crow-search=\"1\"]');" +
                    "return e?String(crow19969Clear(e)):'-1';})()")
            }
            return "ready"
        }
        if (tag.optBoolean("login") &&
            !tag.optBoolean("hasSearch"))
            return "blocked:تسجيل دخول مطلوب بالصفحة"
        if (!tag.optBoolean("hasSearch")) {
            delay(1500); continue
        }
        // Search box: clear whatever is there (Crow's own
        // mistaken message included), type ONLY the
        // @user or name, open the matching result.
        val current = tag.optString("searchVal").trim()
        if (current.isNotBlank() &&
            !current.equals(query, ignoreCase = true) &&
            !current.equals("@" + query, ignoreCase = true)) {
            crow19969Js("(function(){" + CROW19969_JS +
                "var e=document.querySelector(" +
                "'[data-crow-search=\"1\"]');" +
                "return e?String(crow19969Clear(e)):'-1';})()")
            delay(400)
        }
        val afterClear = crow19969Tag()
        if (afterClear != null &&
            afterClear.optString("searchVal").isBlank()) {
            LiveWork.log("يبحث عن الشخص بخانة البحث",
                "أكتب الـuser أو الاسم وحده: $query، " +
                    "ثم أدخل حسابه وأدز الرسالة بخانة رسالته",
                "step")
            crowRealInput(store, query,
                "[data-crow-search=\"1\"]")
            delay(1800)
        }
        val click = runCatching {
            JSONObject(crow19969Js(
                "(function(){" + CROW19969_JS +
                    "return crow19969ClickResult(" +
                    JSONObject.quote(query) + ");})()"))
        }.getOrNull()
        if (click?.optBoolean("clicked") == true) {
            LiveWork.log("يدخل حساب الشخص",
                "فتحت نتيجة $query المطابقة؛ أتحقق من " +
                    "خانة رسالته قبل أي إرسال", "step")
            delay(2000)
            val opened = crow19969Tag()
            if (opened?.optBoolean("hasComposer") == true)
                return "ready"
        }
        delay(1500)
    }
    return "searching"
}
