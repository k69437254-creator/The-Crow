package com.thecrow.app

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

// Crow Agent 1.99.70 — آرام live screenshots: search
// typed "ro_gy" alone (1.99.69 worked that far) and the
// account DID appear — display name "Aram", "last seen
// recently", under Chats and Contacts — but Crow never
// chose it, then said «ما لقيت خانة كتابة ظاهرة» and
// sent 0. Roots: the result picker only scored elements
// whose text contained the query, so a display-name
// result (the normal Telegram case: name ≠ @user) could
// never match; the open sequence gave up after 6 quick
// attempts instead of waiting in the search box until
// the result appears; and the caller then returned
// blocked-no-composer instead of staying and choosing.
// آرام's exact rule: wait in the search box until the
// result appears, choose the correct name, enter and
// message him; keep Telegram displayed, never close it,
// wait for the person's reply and answer him, and when
// he replies again answer again, and so on. And: every
// order آرام sends in chat must be understood and
// executed — «لازم تنتظر 30 ثانية» was answered as talk
// («انتظرت 30 ثانية كاملة») with nothing executed, and
// «طلع لك الحساب ترا اختاره» was not executed either.

const val CROW19970_BATCH = true

/** Score one search-result row for the person query.
 *  Pure mirror of the page JS. A display-name result
 *  under Chats/Contacts IS the match for a @user search
 *  (name ≠ handle is normal); a Global Search row with
 *  a different @handle is never the person. */
fun crow19970ResultScore(text: String, query: String,
                         section: String,
                         classHint: Boolean = false): Int {
    val t = text.replace(Regex("\\s+"), " ").trim()
        .lowercase()
    val q = query.trim().removePrefix("@").lowercase()
    if (t.isBlank() || q.isBlank() || t.length > 180)
        return -1
    if (t in setOf("chats", "channels", "apps", "posts",
            "chats and contacts", "global search",
            "show more", "contacts", "المحادثات",
            "القنوات", "عرض المزيد")) return -1
    if ("chats and contacts" in t || "global search" in t)
        return -1
    val handles = Regex("@([a-z0-9_]+)").findAll(t)
        .map { it.groupValues[1] }.toList()
    if (q in handles) return 100
    if (handles.isNotEmpty()) return -1
    if ("subscribers" in t || "مشترك" in t) return -1
    if (t == q || t.startsWith("$q ") ||
        " $q" in t || q in t) return 85
    return when (section.lowercase()) {
        "contacts" -> 70
        "chats" -> 55
        "global" -> -1
        else -> if (classHint) 45 else -1
    }
}

/** آرام correction/order about the visible work itself
 *  («طلع لك الحساب ترا اختاره», «لازم تنتظر 30 ثانية»,
 *  «ادخل عليه», «ابقى عارض التلغرام»): an order to
 *  execute now, never side-talk. Pure. */
fun crow19970IsSocialCorrection(text: String): Boolean {
    val t = crow162Normalize(text)
    if (t.isBlank() || crow19962IsQuestionTalk(text))
        return false
    val phrases = listOf(
        "اختاره", "اختار الحساب", "اختر الحساب",
        "اختار الاسم", "اختر الاسم", "طلع لك", "ظهر لك",
        "طلع الحساب", "ظهر الحساب", "ادخل عليه",
        "ادخل على حسابه", "افتح حسابه", "انتظر",
        "تنتظر", "ينتظر", "انتظار",
        "ابقى عارض", "ابقي عارض", "لا تغلق", "لا تسكر",
        "لا تسد", "يبقى عارض", "خليه مفتوح",
        "خلي التلغرام", "خلي التيليغرام",
        "choose it", "pick it", "open his account",
        "wait for the result", "keep telegram open")
    return phrases.any { crow162Normalize(it) in t }
}

/** An explicit order from آرام in chat, any wording:
 *  imperative/correction that must EXECUTE (joining the
 *  running task while busy), never be answered as talk
 *  with a claimed completion. Questions, greetings and
 *  ordinary talk are not orders. Pure. */
fun crow19970IsExplicitOrder(text: String): Boolean {
    val raw = text.trim()
    if (raw.isBlank()) return false
    if (crow19970IsSocialCorrection(raw)) return true
    if (crow19963MessagingIntent(raw)) return true
    if (crow19962IsQuestionTalk(raw)) return false
    val t = crow162Normalize(raw)
    // Greetings / thanks / opinion talk never execute.
    val talk = listOf("مرحبا", "هلا", "السلام", "شكرا",
        "مشكور", "حبيبي", "تمام", "زين", "حلو", "رائع",
        "شنو رايك", "ما رايك", "برايك", "احبك", "ههه",
        "😂", "♥", "❤")
    if (talk.any { crow162Normalize(it) == t }) return false
    val orders = listOf(
        "لازم", "نفذ", "نفّذ", "اختار", "اختر", "انتظر",
        "تنتظر", "ينتظر",
        "ادخل", "افتح", "راسل", "مراسلة", "دز", "ارسل",
        "ابعت", "ابعث", "اكتب", "سوي", "سوّي", "اعمل",
        "قم ب", "يلا", "كمل", "استمر", "واصل", "ابني",
        "انشئ", "اصنع", "شغل", "شغّل", "ابحث", "دور",
        "جيب", "حمل", "نزل", "ثبت", "احذف", "امسح",
        "غير", "بدل", "صلح", "اصلح", "عدل", "اضف",
        "اخرج", "اغلق", "سكر", "رد عليه", "جاوبه",
        "كلمه", "حادثه", "تواصل", "انشر", "شارك",
        "صور", "ارسم", "ترجم", "اشرح لي", "علمني",
        "open ", "send ", "message ", "choose ",
        "wait ", "search ", "build ", "create ",
        "fix ", "delete ", "install ", "download ")
    return orders.any { crow162Normalize(it) in t }
}

fun crow19970PromptNote(): String =
    "\nقواعد 1.99.70 الملزمة من آرام: من تراسل شخصاً " +
    "انتظر بخانة البحث حتى تطلع النتيجة واختار الاسم " +
    "الصحيح وادخل يراسله، حتى لو الاسم الظاهر غير " +
    "الـuser. ابقَ عارضاً التطبيق (تيليغرام وغيره) ما " +
    "تغلقه، انتظر جواب الشخص وجاوبه، ومن يجاوبك " +
    "ارجع رد عليه وهكذا حتى يوقفك آرام. وكل أمر " +
    "يرسله آرام بالمحادثة افهمه ونفّذه فعلاً، تصحيحه " +
    "أثناء الشغل ينضم للشغل وينفذ، ممنوع تجاوبه كلاماً " +
    "وتدّعي التنفيذ دون أداة ونتيجة حقيقية."

// -------------------------------------------------- page JS
// Result rows are scored by the same rules as
// crow19970ResultScore: section by heading geometry
// (Chats and Contacts vs Global Search), a different
// @handle never matches, display-name rows in Contacts
// do. Click = full pointer/mouse sequence (React apps
// ignore a bare .click() on some rows).

private const val CROW19970_JS = """
function crow19970Vis(e){if(!e||!e.getBoundingClientRect)
  return false;var r=e.getBoundingClientRect();
  if(r.width<2||r.height<2)return false;
  var st=window.getComputedStyle(e);
  return st.display!=='none'&&st.visibility!=='hidden'&&
    parseFloat(st.opacity||'1')>0.05;}
function crow19970Kind(e){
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
function crow19970Fields(){
  return [].slice.call(document.querySelectorAll(
    'textarea,[contenteditable="true"],[contenteditable=""],'+
    'input[type=text],input[type=search],input:not([type])'))
    .filter(function(e){return crow19970Vis(e)&&
      !e.disabled&&!e.readOnly;});}
function crow19970Val(e){
  return e.isContentEditable?(e.innerText||''):(e.value||'');}
function crow19970Clear(e){
  try{e.focus();}catch(_){}
  if(e.isContentEditable){e.innerHTML='';}
  else{var proto=e.tagName==='TEXTAREA'?
      window.HTMLTextAreaElement.prototype:
      window.HTMLInputElement.prototype;
    var d=Object.getOwnPropertyDescriptor(proto,'value');
    if(d&&d.set)d.set.call(e,'');else e.value='';}
  e.dispatchEvent(new Event('input',{bubbles:true}));
  e.dispatchEvent(new Event('change',{bubbles:true}));
  return crow19970Val(e).length;}
function crow19970Tag(){
  var search=null,composer=null,bestS=0,bestC=0;
  crow19970Fields().forEach(function(e){
    var k=crow19970Kind(e);var r=e.getBoundingClientRect();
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
   .forEach(function(e){if(crow19970Vis(e))
     head+=' '+(e.innerText||'');});
  return JSON.stringify({
    url:location.href,head:head.slice(0,500),
    hasSearch:!!search,hasComposer:!!composer,
    searchVal:search?crow19970Val(search):'',
    composerVal:composer?crow19970Val(composer):'',
    login:!!document.querySelector('input[type=password]')||
      /confirm your country code|log in to telegram|sign in to continue/i.test(body),
    captcha:!!document.querySelector(
      'iframe[src*=captcha i],iframe[src*=recaptcha i],.g-recaptcha')});
}
function crow19970SectionY(){
  var contacts=-1,global=-1;
  [].slice.call(document.querySelectorAll(
    'div,span,h1,h2,h3,h4,p'))
   .forEach(function(e){
    if(!crow19970Vis(e))return;
    var t=((e.innerText||e.textContent||'')+'')
      .replace(/\s+/g,' ').trim().toLowerCase();
    var r=e.getBoundingClientRect();
    if((t==='chats and contacts'||t==='contacts'||
        t==='المحادثات وجهات الاتصال')&&contacts<0)
      contacts=r.top;
    if((t==='global search'||t==='بحث عام')&&global<0)
      global=r.top;});
  return {contacts:contacts,global:global};}
function crow19970Score(e,query,sec){
  var t=((e.innerText||e.textContent||'')+'')
    .replace(/\s+/g,' ').trim().toLowerCase();
  var q=query.toLowerCase().replace(/^@/,'');
  if(!t||!q||t.length>180)return -1;
  if(['chats','channels','apps','posts',
      'chats and contacts','global search','show more',
      'contacts'].indexOf(t)>=0)return -1;
  if(t.indexOf('chats and contacts')>=0||
     t.indexOf('global search')>=0)return -1;
  var ev=t+' '+((e.getAttribute&&(
    (e.getAttribute('href')||'')+' '+
    (e.getAttribute('aria-label')||'')+' '+
    (e.getAttribute('title')||'')+' '+
    (e.getAttribute('data-username')||'')+' '+
    (e.getAttribute('data-peer-id')||'')))||'')
    .toLowerCase();
  if(ev.indexOf('@'+q)>=0||ev.indexOf('/'+q)>=0||
     ev.indexOf('#@'+q)>=0)return 100;
  var handles=t.match(/@[a-z0-9_]+/g)||[];
  for(var i=0;i<handles.length;i++)
    if(handles[i]==='@'+q)return 100;
  if(handles.length)return -1;
  if(t.indexOf('subscribers')>=0)return -1;
  if(t===q||t.indexOf(q+' ')===0||t.indexOf(' '+q)>=0||
     t.indexOf(q)>=0)return 85;
  var r=e.getBoundingClientRect();
  var cy=r.top+r.height/2;
  var section='other';
  if(sec.global>=0&&cy>sec.global)section='global';
  else if(sec.contacts>=0&&cy>sec.contacts)
    section='contacts';
  else if(sec.contacts>=0)section='chats';
  if(section==='contacts')return 70;
  if(section==='chats')return 55;
  if(section==='global')return -1;
  var cls=((e.className&&e.className.baseVal!==undefined?
    e.className.baseVal:e.className)||'').toLowerCase();
  var p=e.parentElement;
  if(p)cls+=' '+((p.className&&
    p.className.baseVal!==undefined?p.className.baseVal:
    p.className)||'').toLowerCase();
  if(/chat|contact|user|result|peer|listitem|dialog/.test(cls))
    return 45;
  if(e.querySelector&&e.querySelector('img')&&
     r.width>120&&r.height>=36&&r.height<=140)return 45;
  return -1;}
function crow19970Best(query){
  var sec=crow19970SectionY();
  var els=[].slice.call(document.querySelectorAll(
    'a,button,[role=button],[role=listitem],li,div,span'))
    .filter(function(e){return crow19970Vis(e)&&
      !(e.querySelector&&e.querySelector(
        'input,textarea,[contenteditable="true"]'));});
  var best=null,bestScore=-1,bestArea=1e18;
  els.forEach(function(e){
    var score=crow19970Score(e,query,sec);
    if(score<0)return;
    var r=e.getBoundingClientRect();
    if(r.width<50||r.height<24)return;
    var adj=score+Math.min(10,r.width/80);
    if(r.height<44)adj-=8;
    var area=r.width*r.height;
    if(adj>bestScore||(adj===bestScore&&area<bestArea)){
      bestScore=adj;best=e;bestArea=area;}});
  return {el:best,score:bestScore};}
function crow19970ClickResult(query){
  var found=crow19970Best(query);
  var best=found.el;
  if(!best)return JSON.stringify({clicked:false});
  var target=best.closest(
    'a,button,[role=button],[role=listitem],li')||best;
  try{target.scrollIntoView({block:'center'});}catch(_){}
  var r=target.getBoundingClientRect();
  var x=r.left+r.width/2,y=r.top+r.height/2;
  var cover=document.elementFromPoint(x,y);
  if(cover&&cover!==target&&target.contains(cover))
    target=cover;
  ['pointerdown','mousedown','pointerup','mouseup','click']
   .forEach(function(type){
    try{target.dispatchEvent(new MouseEvent(type,{
      bubbles:true,cancelable:true,view:window,
      clientX:x,clientY:y,button:0}));}catch(_){}});
  try{target.click();}catch(_){}
  return JSON.stringify({clicked:true,score:found.score,
    text:(best.innerText||'').replace(/\s+/g,' ')
      .trim().slice(0,120)});
}
"""

private suspend fun crow19970Js(script: String): String {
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

private suspend fun crow19970Tag(): JSONObject? =
    runCatching {
        JSONObject(crow19970Js(
            "(function(){" + CROW19970_JS +
                "return crow19970Tag();})()"))
    }.getOrNull()

private fun crow19970KeepDisplayed() {
    // آرام: يبقى عارض التلغرام ما يغلقه. show() itself
    // respects آرام's own hide/close (hiddenByBadge /
    // suppressAgentShow) and the stop latch.
    val active = Crow19957Session.activeId.value
    CrowPresence.show(
        if (active.isNotBlank()) "connector:$active"
        else "browser", byAgentUse = true)
}

/** آرام's sequence, patiently: search box gets ONLY the
 *  @user/name, WAIT in the search box until the result
 *  appears (display name may differ from the handle),
 *  choose the correct name, enter his account, verify
 *  his real message composer. Telegram stays displayed
 *  the whole time. Returns "ready" or "blocked:<real
 *  blocker>"; it never gives up into a no-composer
 *  return while results may still appear — only آرام's
 *  stop or a real login/CAPTCHA blocker ends the wait. */
suspend fun crow19970OpenPersonChat(store: CrowStore,
        person: String, pendingMessage: String): String {
    val query = crow19969SearchQuery(person)
    if (query.isBlank()) return "ready"
    var round = 0
    var lastLogAt = 0L
    var captchaSeen = 0
    var loginSeen = 0
    while (true) {
        round++
        crow141CheckStop(store)
        crow19970KeepDisplayed()
        val tag = crow19970Tag()
        if (tag == null) { delay(1500); continue }
        // Blocked only on a STABLE blocker (two
        // consecutive checks), never one transient tag.
        if (tag.optBoolean("captcha")) {
            if (++captchaSeen >= 2)
                return "blocked:CAPTCHA ظاهر بالصفحة"
            delay(2000); continue
        }
        captchaSeen = 0
        val q = query.lowercase()
        val url = tag.optString("url").lowercase()
        val head = tag.optString("head").lowercase()
        val identity = url.contains("@$q") ||
            url.contains("/$q") || head.contains("@$q") ||
            head.contains(q)
        val searchOpen = tag.optBoolean("hasSearch") &&
            tag.optString("searchVal").isNotBlank()
        if (tag.optBoolean("hasComposer") &&
            !tag.optBoolean("login") &&
            (identity || !searchOpen)) {
            if (tag.optBoolean("hasSearch") &&
                crow19969OwnMistakenDraft(
                    tag.optString("searchVal"),
                    pendingMessage)) {
                crow19970Js("(function(){" + CROW19970_JS +
                    "var e=document.querySelector(" +
                    "'[data-crow-search=\"1\"]');" +
                    "return e?String(crow19970Clear(e)):'-1';})()")
            }
            return "ready"
        }
        if (tag.optBoolean("login") &&
            !tag.optBoolean("hasSearch")) {
            if (++loginSeen >= 2)
                return "blocked:تسجيل دخول مطلوب بالصفحة"
            delay(2000); continue
        }
        loginSeen = 0
        if (!tag.optBoolean("hasSearch")) {
            // Page still loading / chat not open yet:
            // keep Telegram displayed and keep waiting.
            val now = System.currentTimeMillis()
            if (now - lastLogAt > 30000) {
                lastLogAt = now
                LiveWork.log("ينتظر ظهور خانة البحث",
                    "أبقى عارضاً التطبيق وما أغلقه؛ " +
                        "أنتظر حتى تظهر خانة البحث " +
                        "لأبحث عن $query وأختار الحساب " +
                        "الصحيح", "step")
            }
            delay(2000); continue
        }
        // Type ONLY the @user/name into search (clearing
        // Crow's own mistaken text first), then WAIT for
        // the result and choose the correct name.
        val current = tag.optString("searchVal").trim()
        val typedAlready = current.equals(query, true) ||
            current.equals("@$query", true)
        if (!typedAlready) {
            if (current.isNotBlank()) {
                crow19970Js("(function(){" + CROW19970_JS +
                    "var e=document.querySelector(" +
                    "'[data-crow-search=\"1\"]');" +
                    "return e?String(crow19970Clear(e)):'-1';})()")
                delay(500)
            }
            LiveWork.log("يبحث عن الشخص بخانة البحث",
                "أكتب الـuser أو الاسم وحده: $query، " +
                    "وأنتظر بخانة البحث حتى تطلع النتيجة " +
                    "وأختار الاسم الصحيح وأدخل حسابه",
                "step")
            crowRealInput(store, query,
                "[data-crow-search=\"1\"]")
        }
        // Patient wait for the result: poll and choose
        // the correct row the moment it appears — the
        // display name need not contain the handle.
        val waitStart = System.currentTimeMillis()
        var clicked = false
        var clickedName = ""
        while (System.currentTimeMillis() - waitStart <
                45000) {
            crow141CheckStop(store)
            crow19970KeepDisplayed()
            delay(1500)
            val click = runCatching {
                JSONObject(crow19970Js(
                    "(function(){" + CROW19970_JS +
                        "return crow19970ClickResult(" +
                        JSONObject.quote(query) + ");})()"))
            }.getOrNull()
            if (click?.optBoolean("clicked") == true) {
                clicked = true
                clickedName = click.optString("text")
                    .split(" ").firstOrNull()
                    ?.lowercase() ?: ""
                LiveWork.log("يختار الحساب الصحيح",
                    "طلعت نتيجة البحث واخترت «" +
                        click.optString("text") +
                        "»؛ أدخل حسابه وأتحقق من خانة " +
                        "رسالته قبل أي إرسال", "step")
                break
            }
            val now = System.currentTimeMillis()
            if (now - lastLogAt > 30000) {
                lastLogAt = now
                LiveWork.log("ينتظر نتيجة البحث",
                    "بعدني أنتظر بخانة البحث نتيجة " +
                        "$query وما أغلق التطبيق؛ من تطلع " +
                        "أختار الاسم الصحيح وأدخل حسابه",
                    "step")
            }
        }
        if (clicked) {
            // Verify his chat really opened: composer
            // present and the search overlay gone (or
            // identity in URL/header).
            val openStart = System.currentTimeMillis()
            while (System.currentTimeMillis() - openStart <
                    15000) {
                crow141CheckStop(store)
                crow19970KeepDisplayed()
                delay(1500)
                val opened = crow19970Tag() ?: continue
                if (opened.optBoolean("captcha"))
                    return "blocked:CAPTCHA ظاهر بالصفحة"
                val oUrl = opened.optString("url")
                    .lowercase()
                val oHead = opened.optString("head")
                    .lowercase()
                val oIdentity = oUrl.contains("@$q") ||
                    oUrl.contains("/$q") ||
                    oHead.contains("@$q") ||
                    oHead.contains(q) ||
                    (clickedName.length >= 2 &&
                        oHead.contains(clickedName))
                val oSearchOpen =
                    opened.optBoolean("hasSearch") &&
                        opened.optString("searchVal")
                            .isNotBlank()
                if (opened.optBoolean("hasComposer") &&
                    (oIdentity || !oSearchOpen))
                    return "ready"
            }
            // Click did not open his chat: search again
            // and choose again — never return 0-sent.
            LiveWork.log("يعيد اختيار الحساب",
                "الضغطة ما فتحت محادثته بعد؛ أعيد البحث " +
                    "عن $query وأختار النتيجة من جديد " +
                    "دون إغلاق التطبيق", "step")
            continue
        }
        // No result in this round: refresh the search
        // (clear + retype the user/name alone) and wait
        // again. Only آرام's stop ends this.
        LiveWork.log("يعيد البحث وينتظر النتيجة",
            "ما طلعت نتيجة $query بهذه الجولة؛ أعيد " +
                "كتابة الـuser وحده بخانة البحث وأنتظر " +
                "من جديد دون إغلاق التطبيق", "step")
        crow19970Js("(function(){" + CROW19970_JS +
            "var e=document.querySelector(" +
            "'[data-crow-search=\"1\"]');" +
            "return e?String(crow19970Clear(e)):'-1';})()")
        delay(1000)
    }
}
