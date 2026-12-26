package com.thecrow.app

import android.content.Context
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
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
 * 1.34 — Aram's live screenshots: the text reached the DeepSeek box
 * and the blue ↑ send button appeared at the bottom, yet real_submit
 * landed on the paperclip (mouse drawn there) and the agent then
 * claimed, without any page evidence, that DeepSeek refuses guests.
 * Two root causes, both fixed here:
 *
 *  1. Button choice: the old score gave the icon-only send arrow and
 *     the icon-only paperclip the same points (small + lower half),
 *     so DOM order picked the paperclip. The picker now rejects
 *     attach/new-chat/deep-think/search/tools/mic by label and icon,
 *     and rewards what really marks a send control: type=submit,
 *     send/إرسال aria-label/title/text, arrow/paper-plane icon, a
 *     saturated filled (blue) background, being inside the composer's
 *     own container next to the typing field, sitting at the end of
 *     the composer toolbar, and — strongest — having become
 *     enabled/visible/accented only after real_input typed (a
 *     before-typing snapshot of every candidate is kept in the page).
 *     Covered (elementFromPoint misses it), disabled, aria-disabled
 *     and off-visual-viewport controls are never auto-picked.
 *
 *  2. Coordinate drift: the old code called scrollIntoView(center)
 *     and read getBoundingClientRect() in the same tick (rect of the
 *     pre-scroll position, tap after the scroll), then mapped a
 *     fraction of innerWidth/innerHeight onto the WebView's device
 *     size — true only while the visual viewport exactly fills the
 *     view at scale 1. Pinch zoom/pan, the system keyboard resizing
 *     or panning the visual viewport, and the popup being resized
 *     between measuring and tapping all shifted the tap (and the
 *     drawn mouse, which used the same wrong fraction). Now the
 *     element centre is re-measured in CSS pixels immediately before
 *     the tap (after the mouse glide, and again if it moved), and
 *     converted through the visual viewport:
 *       deviceX = (cssCx - visualViewport.offsetLeft)
 *                 * webView.width / visualViewport.width
 *     which folds devicePixelRatio and pinch scale into one measured
 *     ratio (multiplying by DPR again would double-count). No
 *     scrollIntoView unless the centre is outside the visual
 *     viewport, and then a settle wait + fresh measure. The mouse
 *     overlay is placed from the same device point, so what Aram
 *     sees is where the tap lands.
 *
 *  After every press the result is verified from the page (field
 *  cleared AND the sent text visible / URL changed / body grew).
 *  Failure retries by a different method: Android touch, then DOM
 *  click on the element itself, then Android Enter in the field.
 *  A login request is reported only when login UI actually appears
 *  after a correct press (then it is shown to Aram with his touch
 *  control on); a guest/session refusal is never claimed without
 *  page evidence. Retries/failures record a lesson via
 *  store.recordLesson (the existing learning mechanism).
 *
 * Honest limit: this is the strongest in-app path without extra
 * Android permissions. AccessibilityService / a custom IME would need
 * آرام to enable them in Android settings; they are NOT required here
 * and independence is not claimed until آرام's live test proves it.
 */

val CROW133_SENSITIVE = setOf("real_submit")

/** 1.39 typing ladder order: radically different paths, each
 *  verified by actual field length before handing over. */
val CROW139_TYPING_PATHS =
    listOf("keys", "ime", "exec", "native", "paste")

fun crow133Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "real_input")
        .put("description", "اكتب نصاً في حقل الصفحة المفتوحة بمتصفحك الحي " +
            "بشكل حقيقي حرفاً حرفاً بمستوى Android (لمس حقيقي للتركيز + " +
            "أحداث مفاتيح KeyCharacterMap وInputConnection.commitText)، " +
            "فيسمعها React/Next/Vue/Svelte ككتابة بشرية ويظهر زر الإرسال. " +
            "الكتابة بكيبوردك الخاص: لوحة مفاتيح هاتف آرام لا تظهر أبداً " +
            "أثناء كتابتك. استعملها دائماً لصناديق الدردشة والبحث الحديثة " +
            "بدل browser_type. لا تكتب باسورداً بها أبداً (browser_type " +
            "field=password من الإعدادات المشفرة). يرجع بعدد الحروف " +
            "الفعلية المكتوبة متحققاً منه")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("text", s("النص الذي يُكتب حرفاً حرفاً"))
                .put("selector", s("محدد CSS للحقل اختيارياً؛ فارغاً يختار " +
                    "حقل الكتابة الظاهر تلقائياً")))
            .put("required", JSONArray(listOf("text"))))))
    all.put(JSONObject().put("type", "function").put("function", JSONObject()
        .put("name", "real_submit")
        .put("description", "اضغط زر الإرسال الحقيقي بالصفحة الحالية: " +
            "يختاره بذكاء مميزاً إياه عن المشبك/دردشة جديدة/تفكير عميق/" +
            "بحث/أدوات (نوع submit، aria-label/title إرسال، أيقونة سهم، " +
            "خلفية ملوّنة ممتلئة، قربه من حقل الكتابة وطرف شريط أدواته، " +
            "وتفعّله بعد الكتابة)، ويضغط مركز الزر الحقيقي بلمس Android " +
            "بإحداثيات مقاسة لحظة الضغط، ثم يتحقق من فراغ الخانة وظهور " +
            "الرسالة؛ عند الفشل يعيد بـDOM click ثم Enter. لا إرسال " +
            "يُدّعى ولا رفض ضيوف/جلسة يُلام دون دليل من الصفحة. " +
            "يحتاج موافقة آرام")
        .put("parameters", JSONObject().put("type", "object")
            .put("properties", JSONObject()
                .put("selector", s("محدد CSS لزر الإرسال اختيارياً؛ فارغاً " +
                    "يبحث عن زر الإرسال الظاهر المفعّل تلقائياً")))
            .put("required", JSONArray()))))
}

fun crow133PromptNote(): String = """
قواعد 1.33/1.34 الملزمة:
- عندك real_input وreal_submit حقيقيتان بمستوى Android: لصناديق دردشة/بحث المواقع الحديثة (React/Next/Vue/Svelte مثل DeepSeek Chat) اكتب بـreal_input حرفاً حرفاً (لمس + أحداث مفاتيح أصلية + IME commitText) فيظهر زر الإرسال، ثم real_submit بموافقة آرام لضغطه بلمس حقيقي. لا تستعمل browser_type لهذه الصناديق ولا تقل إن الكتابة مستحيلة أو تحتاج تدخل آرام؛ تحقق من عدد الحروف الفعلية الذي ترجعه الأداة ومن حالة الصفحة بعد الإرسال، وإن فشل حرف غيّر الطريقة وسمِّ السبب الحقيقي. الباسورد وحده يبقى browser_type field=password من الإعدادات المشفرة.
- كتابتك بكيبوردك الخاص: real_input لا يُظهر لوحة مفاتيح هاتف آرام أبداً أثناء كتابتك (inputmode=none مؤقتاً + تركيز Android حقيقي للمتصفح + إخفاء قسري + سلّم مسارات كتابة يبدّل الطريقة بنفسه عند فشل أي مسار)، وأحداث مفاتيحك الأصلية تعمل رغم ذلك؛ لا تطلب منه الكتابة عنك ولا تعتذر عن لوحة مفاتيحه.
- real_submit يختار زر الإرسال بذكاء ويميزه عن المشبك ودردشة جديدة وتفكير عميق وبحث وأدوات، ويضغط مركزه الحقيقي بإحداثيات مقاسة لحظة الضغط، ويتحقق بعده من فراغ الخانة و/أو ظهور الرسالة، ويعيد عند الفشل بطريقة مختلفة (لمس Android ثم DOM click ثم Enter). لا تدّعِ أن الرسالة أُرسلت إلا بدليل التحقق الذي ترجعه الأداة، ولا تلم جلسة/ضيوفاً ولا تقل إن الموقع يرفض الضيوف دون دليل ظاهر بالصفحة نفسها؛ إن بقي النص بالخانة فالضغط لم يُرسل بعد — قل ذلك وغيّر الطريقة. إن ظهر طلب تسجيل دخول فعلاً بعد ضغط صحيح يُبلَّغ كطلب دخول ويُعرض لآرام، وكابتشا/OTP لآرام دائماً دون تجاوز.
- نافذة كمبيوترك المنبثقة بلا شريط علوي، أكبر قليلاً (~45%)، وأيقونتا التكبير والتحكم صغيرتان جداً أسفلها خارجها.
""".trimIndent()

// ------------------------------------------------------------- page JS
// Shared by real_input/real_submit. No '$' in this JS on purpose: it
// lives in a Kotlin raw string and must never read as a template.

private const val CROW133_JS = """
function crow133Cls(e){var c=e.className||'';
  return (c.baseVal!==undefined?c.baseVal:c)||'';}
function crow133Style(e){try{return window.getComputedStyle(e);}
  catch(_){return {};}}
function crow133Rect(e){var r=e.getBoundingClientRect();
  return {left:r.left,top:r.top,right:r.right,bottom:r.bottom,
    width:r.width,height:r.height,
    cx:r.left+r.width/2,cy:r.top+r.height/2};}
function crow133Visible(e){if(!e||!e.getBoundingClientRect)return false;
  var r=e.getBoundingClientRect();if(r.width<2||r.height<2)return false;
  var st=crow133Style(e);
  return st.display!=='none'&&st.visibility!=='hidden'&&
    parseFloat(st.opacity||'1')>0.05;}
function crow133Enabled(e){return !!e&&!e.disabled&&
  e.getAttribute('aria-disabled')!=='true'&&
  crow133Style(e).pointerEvents!=='none';}
function crow133Len(e){if(!e)return -1;
  if(e.isContentEditable)return (e.innerText||'').length;
  return (e.value||'').length;}
function crow133Editable(e){return !!e&&(e.tagName==='TEXTAREA'||
  e.isContentEditable||(e.tagName==='INPUT'&&
  /text|search|email|tel|url|number|password/
    .test((e.type||'text').toLowerCase())));}
function crow133FieldKind(e){
  var t=(e.type||'').toLowerCase();
  var hay=((e.getAttribute('placeholder')||'')+' '+
    (e.getAttribute('aria-label')||'')+' '+
    (e.getAttribute('role')||'')+' '+(e.id||'')+' '+
    crow133Cls(e)).toLowerCase();
  if(t==='password')return 'password';
  if(t==='search'||e.getAttribute('role')==='searchbox'||
     /search|بحث|ابحث|find people|find a chat|search chats/.test(hay))
    return 'search';
  if(/message|رسالة|اكتب رسالة|write a message|type a message|send a message|reply|comment|تعليق/.test(hay))
    return 'message';
  if(e.isContentEditable)return 'message';
  return 'other';}
function crow133Pick(sel){
  if(sel){var e=document.querySelector(sel);
    return crow133Visible(e)&&!e.disabled&&!e.readOnly?e:null;}
  // 1.99.69 (آرام live): a search box is NEVER the
  // message composer. With the chat not yet open the
  // search box was the biggest visible input, so the
  // whole intro message was typed into Telegram search.
  var ae=document.activeElement;
  if(crow133Editable(ae)&&crow133Visible(ae)&&!ae.disabled&&
      !ae.readOnly&&crow133FieldKind(ae)!=='search'&&
      crow133FieldKind(ae)!=='password')return ae;
  var cands=[].slice.call(document.querySelectorAll(
    'textarea,[contenteditable="true"],[contenteditable=""],' +
    'input[type=text],input:not([type])'))
    .filter(function(e){return crow133Visible(e)&&!e.disabled&&
      !e.readOnly&&crow133FieldKind(e)!=='search'&&
      crow133FieldKind(e)!=='password';});
  cands.sort(function(a,b){
    var ra=a.getBoundingClientRect(),rb=b.getBoundingClientRect();
    var sa=(crow133FieldKind(a)==='message'?1000000:0)+
      ra.width*ra.height+
      (ra.bottom>window.innerHeight*0.5?100000:0);
    var sb=(crow133FieldKind(b)==='message'?1000000:0)+
      rb.width*rb.height+
      (rb.bottom>window.innerHeight*0.5?100000:0);
    return sb-sa;});
  return cands[0]||null;}
function crow133Field(){var e=window.__crow133Field;
  if(e&&e.isConnected&&crow133Visible(e))return e;
  return crow133Pick('');}
function crow133Vp(){var vv=window.visualViewport;
  return {iw:window.innerWidth||1,ih:window.innerHeight||1,
    dpr:window.devicePixelRatio||1,
    vvW:vv?vv.width:(window.innerWidth||1),
    vvH:vv?vv.height:(window.innerHeight||1),
    vvOffL:vv?vv.offsetLeft:0,vvOffT:vv?vv.offsetTop:0,
    vvScale:vv?vv.scale:1};}
function crow133InVp(r){var v=crow133Vp();
  return r.cx>=v.vvOffL-2&&r.cx<=v.vvOffL+v.vvW+2&&
    r.cy>=v.vvOffT-2&&r.cy<=v.vvOffT+v.vvH+2;}
function crow133HitOk(e,r){var v=crow133Vp();
  var pts=[[r.cx,r.cy]];
  if(Math.abs(v.vvOffL)>1||Math.abs(v.vvOffT)>1)
    pts.push([r.cx-v.vvOffL,r.cy-v.vvOffT]);
  for(var i=0;i<pts.length;i++){
    var h=document.elementFromPoint(pts[i][0],pts[i][1]);
    if(h&&(h===e||e.contains(h)||h.contains(e)))return true;}
  return false;}
function crow133Label(e){
  return ((e.innerText||e.value||'')+' '+
    (e.getAttribute('aria-label')||'')+' '+
    (e.getAttribute('title')||'')+' '+(e.name||'')+' '+
    (e.id||'')+' '+crow133Cls(e)).replace(/\s+/g,' ').trim();}
function crow133DisplayLabel(e){
  var t=((e.innerText||e.value||'')+' '+
    (e.getAttribute('aria-label')||'')+' '+
    (e.getAttribute('title')||'')).replace(/\s+/g,' ').trim();
  return t?t.slice(0,60):'زر أيقونة بلا نص';}
function crow133Accent(e){
  var bg=crow133Style(e).backgroundColor||'';
  var m=bg.match(/rgba?\(([^)]+)\)/);if(!m)return false;
  var p=m[1].split(',').map(function(x){return parseFloat(x);});
  if(p.length>3&&p[3]<0.5)return false;
  var mx=Math.max(p[0],p[1],p[2]),mn=Math.min(p[0],p[1],p[2]);
  return mx>80&&(mx-mn)>55;}
function crow133SvgText(e){
  var svg=e.querySelector?e.querySelector('svg'):null;
  if(!svg)return '';
  return ((svg.getAttribute('aria-label')||'')+' '+
    (svg.innerHTML||'')).toLowerCase();}
function crow133Negative(e,lab){
  var txt=(e.innerText||e.value||'').trim();
  if(txt==='+'||txt==='＋')return 'plus-new-chat';
  var t=lab.toLowerCase();
  if(/get app|download( the)? app|install( the)? app|open (in )?app|تنزيل التطبيق|تثبيت التطبيق|attach|upload|paperclip|attachment|إرفاق|ارفاق|مرفق|ملف|new chat|new conversation|دردشة جديدة|محادثة جديدة|تفكير|deep ?think|بحث|search|أدوات|ادوات|tools|mic|voice|ميكروفون|stop generating|إيقاف|ايقاف|camera|gallery|صورة/
      .test(t))return 'not-send-label';
  if(/paperclip|attach|upload/.test(crow133SvgText(e)))
    return 'attach-icon';
  return '';}
function crow133Positive(e,lab){
  var t=lab.toLowerCase();var sc=0;var why=[];
  if(e.type==='submit'){sc+=60;why.push('type=submit');}
  if(/send|submit|إرسال|ارسال|أرسل|ارسل/.test(t)){
    sc+=55;why.push('send-label');}
  if(/[↑➤⬆➜➔]/.test(e.innerText||e.value||'')){
    sc+=35;why.push('arrow-glyph');}
  if(/send|paper-plane|paperplane|arrow-up|arrow_up|sendmessage/
      .test(crow133SvgText(e))){sc+=35;why.push('send-icon');}
  return {sc:sc,why:why};}
function crow133Composer(field,e){
  if(!field)return {depth:99,h:99999};
  var a=e.parentElement;var d=1;
  while(a&&d<=10){
    if(a.contains(field)){
      var r=a.getBoundingClientRect();
      return {depth:d,h:r.height};}
    a=a.parentElement;d++;}
  return {depth:99,h:99999};}
function crow133Dist(fr,r){
  var dx=Math.max(0,Math.max(fr.left-r.right,r.left-fr.right));
  var dy=Math.max(0,Math.max(fr.top-r.bottom,r.top-fr.bottom));
  return Math.sqrt(dx*dx+dy*dy);}
function crow133BeforeState(e){
  var b=window.__crow133Before||[];
  for(var i=0;i<b.length;i++)if(b[i].e===e)return b[i];
  return null;}
function crow133SnapshotBefore(){
  var els=[].slice.call(document.querySelectorAll(
    'button,input[type=submit],[role=button]'));
  window.__crow133Before=els.slice(0,120).map(function(e){
    return {e:e,dis:!crow133Enabled(e),vis:crow133Visible(e),
      accent:crow133Accent(e),
      op:parseFloat(crow133Style(e).opacity||'1')};});
  return window.__crow133Before.length;}
function crow133SuppressImeAttr(e){
  if(!e)return;
  if(e.dataset&&e.dataset.crow133InputMode===undefined)
    e.dataset.crow133InputMode=e.getAttribute('inputmode')||'';
  e.setAttribute('inputmode','none');}
function crow133RestoreInputMode(){
  var e=window.__crow133Field;if(!e||!e.dataset)return 'none';
  var orig=e.dataset.crow133InputMode;
  if(orig===undefined)return 'none';
  if(orig)e.setAttribute('inputmode',orig);
  else e.removeAttribute('inputmode');
  delete e.dataset.crow133InputMode;
  return 'restored';}
function crow133Score(field,fr,v,e,idx){
  var r=crow133Rect(e);var lab=crow133Label(e);
  var why=[];var sc=0;var reject='';
  if(!crow133Visible(e))reject='hidden';
  else if(!crow133Enabled(e))reject='disabled';
  else if(!crow133InVp(r))reject='off-viewport';
  var neg=crow133Negative(e,lab);if(neg)reject=neg;
  // 1.35: a header control (Get App and friends) is never the
  // composer send button, whatever else it scores.
  if(!reject&&e.type!=='submit'&&
      !/send|submit|إرسال|ارسال/.test(lab.toLowerCase())&&
      r.cy<v.vvOffT+v.vvH*0.18)reject='header-not-send';
  var pos=crow133Positive(e,lab);
  sc+=pos.sc;why=why.concat(pos.why);
  if(field&&e.form&&field.form&&e.form===field.form){
    sc+=25;why.push('same-form');}
  if(crow133Accent(e)){sc+=40;why.push('accent-bg');}
  var before=crow133BeforeState(e);
  if(before&&((before.dis&&crow133Enabled(e))||
      (!before.vis&&crow133Visible(e))||
      (!before.accent&&crow133Accent(e))||
      (before.op<0.5&&
        parseFloat(crow133Style(e).opacity||'1')>=0.9))){
    sc+=50;why.push('enabled-after-typing');}
  var comp=crow133Composer(field,e);var composer=0;
  if(comp.depth<=4&&comp.h<=Math.max(340,v.ih*0.55))composer=30;
  else if(comp.depth<=6&&comp.h<=v.ih*0.75)composer=12;
  sc+=composer;if(composer)why.push('composer');
  if(fr){var dist=crow133Dist(fr,r);
    if(dist<80){sc+=20;why.push('near-field');}
    else if(dist<190){sc+=10;why.push('near-field');}
    else if(dist>v.ih*0.5){sc-=40;why.push('far-from-field');}}
  if(r.width>=22&&r.width<=68&&r.height>=22&&r.height<=68&&
      r.width<r.height*1.6){sc+=10;why.push('icon-square');}
  else if((r.width>96||r.width>r.height*2.2)&&pos.sc<55){
    sc-=35;why.push('wide-pill');}
  if(r.cy>v.vvOffT+v.vvH*0.45){sc+=6;why.push('lower-half');}
  if(!reject&&!crow133HitOk(e,r))reject='covered';
  return {e:e,idx:idx,r:r,label:crow133DisplayLabel(e),
    sc:sc,why:why,reject:reject,composer:composer};}
function crow133PickSubmit(sel){
  var field=crow133Field();
  if(field)window.__crow133Field=field;
  if(sel){
    var se=document.querySelector(sel);
    if(se&&crow133Visible(se)&&crow133Enabled(se)){
      return {e:se,field:field,sc:999,why:['explicit-selector'],
        label:crow133DisplayLabel(se),r:crow133Rect(se),
        explicit:true,cands:[]};}
    return {e:null,field:field,sc:0,why:[],label:'',r:null,
      explicit:true,selMissing:true,cands:[]};}
  var fr=field?crow133Rect(field):null;var v=crow133Vp();
  var all=[].slice.call(document.querySelectorAll(
    'button,input[type=submit],[role=button]'));
  var scored=all.map(function(e,idx){
    return crow133Score(field,fr,v,e,idx);});
  scored.forEach(function(o){
    if(o.reject||o.composer<=0)return;
    var peers=scored.filter(function(p){
      return p.composer>0&&crow133Visible(p.e)&&
        Math.abs(p.r.cy-o.r.cy)<
          Math.max(p.r.height,o.r.height,24);});
    if(peers.length>=2){
      var xs=peers.map(function(p){return p.r.cx;});
      if(o.r.cx<=Math.min.apply(null,xs)+1||
          o.r.cx>=Math.max.apply(null,xs)-1){
        o.sc+=18;o.why.push('toolbar-end');}}
    var comp=scored.filter(function(p){return p.composer>0;});
    if(comp.length&&o===comp[comp.length-1]){
      o.sc+=6;o.why.push('last-in-composer');}});
  var ok=scored.filter(function(o){return !o.reject;})
    .sort(function(a,b){return b.sc-a.sc;});
  var top=scored.slice()
    .sort(function(a,b){return b.sc-a.sc;}).slice(0,4)
    .map(function(o){return {label:o.label,score:o.sc,
      reject:o.reject,why:o.why.join(',')};});
  var best=ok.length?ok[0]:null;
  // A much stronger but covered/disabled/off-viewport candidate is
  // almost certainly the real send control blocked right now:
  // pressing the weaker runner-up (the paperclip) would be wrong.
  var blocked=!!best&&scored.some(function(o){
    return (o.reject==='covered'||o.reject==='disabled'||
      o.reject==='off-viewport')&&o.sc>best.sc+15;});
  var strong=!!best&&best.why.some(function(w){
    return w==='type=submit'||w==='send-label'||
      w==='arrow-glyph'||w==='send-icon'||w==='accent-bg'||
      w==='enabled-after-typing'||w==='toolbar-end';});
  var onlyComposer=ok.filter(function(o){
    return o.composer>0;}).length===1;
  if(!best||best.sc<35||blocked||(!strong&&!onlyComposer))
    return {e:null,field:field,sc:best?best.sc:0,why:[],
      label:'',r:null,cands:top,blocked:blocked};
  return {e:best.e,field:field,sc:best.sc,why:best.why,
    label:best.label,r:best.r,cands:top};}
function crow133SubmitJson(sel){
  var p=crow133PickSubmit(sel);
  if(p.e){window.__crow133Submit=p.e;
    window.__crow133SubmitSel=sel||'';}
  var v=crow133Vp();
  return JSON.stringify({found:!!p.e,explicit:!!p.explicit,
    selMissing:!!p.selMissing,blocked:!!p.blocked,score:p.sc||0,
    why:(p.why||[]).join(','),label:p.label||'زر إرسال',
    cx:p.r?p.r.cx:0,cy:p.r?p.r.cy:0,
    w:p.r?p.r.width:0,h:p.r?p.r.height:0,
    hit:p.e?crow133HitOk(p.e,p.r):false,
    iw:v.iw,ih:v.ih,dpr:v.dpr,vvW:v.vvW,vvH:v.vvH,
    vvOffL:v.vvOffL,vvOffT:v.vvOffT,vvScale:v.vvScale,
    fieldLen:p.field?crow133Len(p.field):-1,
    cands:p.cands||[]});}
function crow133FreshSubmitJson(){
  var e=window.__crow133Submit;
  if(e&&e.isConnected&&crow133Visible(e)&&crow133Enabled(e)){
    var r=crow133Rect(e);
    if(crow133InVp(r)){
      var v=crow133Vp();var field=crow133Field();
      return JSON.stringify({found:true,score:-1,why:'fresh-rect',
        label:crow133DisplayLabel(e),cx:r.cx,cy:r.cy,
        w:r.width,h:r.height,hit:crow133HitOk(e,r),
        iw:v.iw,ih:v.ih,dpr:v.dpr,vvW:v.vvW,vvH:v.vvH,
        vvOffL:v.vvOffL,vvOffT:v.vvOffT,vvScale:v.vvScale,
        fieldLen:field?crow133Len(field):-1,cands:[]});}}
  return crow133SubmitJson(window.__crow133SubmitSel||'');}
function crow133FieldJson(e){
  var r=crow133Rect(e);var v=crow133Vp();
  return JSON.stringify({found:true,
    type:(e.type||e.tagName||'').toLowerCase(),
    label:(e.getAttribute('aria-label')||e.placeholder||e.name||'')
      .slice(0,60),
    len:crow133Len(e),cx:r.cx,cy:r.cy,w:r.width,h:r.height,
    hit:crow133HitOk(e,r),
    iw:v.iw,ih:v.ih,dpr:v.dpr,vvW:v.vvW,vvH:v.vvH,
    vvOffL:v.vvOffL,vvOffT:v.vvOffT,vvScale:v.vvScale});}
function crow133FreshFieldJson(){
  var e=crow133Field();
  if(!e)return JSON.stringify({found:false});
  window.__crow133Field=e;
  return crow133FieldJson(e);}
function crow133LoginScore(){
  var score=0;
  score+=[].slice.call(document.querySelectorAll(
    'input[type=password]')).filter(crow133Visible).length*3;
  [].slice.call(document.querySelectorAll('[role=dialog],dialog'))
    .filter(crow133Visible).forEach(function(d){
      if(/log ?in|sign ?in|تسجيل الدخول/i.test(d.innerText||''))
        score+=2;});
  [].slice.call(document.querySelectorAll(
    'a,button,[role=button]')).filter(crow133Visible)
    .forEach(function(b){
      var t=(b.innerText||b.getAttribute('aria-label')||'').trim();
      if(t.length<=24&&/^(log ?in|sign ?in|تسجيل الدخول|دخول)/i
          .test(t))
        score+=1;});
  return score;}
function crow133Blockers(){
  var t=document.body?document.body.innerText.toLowerCase():'';
  var captcha=!!document.querySelector(
    'iframe[src*=captcha i],iframe[src*=recaptcha i],' +
    'iframe[src*=hcaptcha i],.g-recaptcha,.h-captcha,' +
    '[class*=captcha i]')||t.indexOf('verify you are human')>=0;
  var otp=!!document.querySelector(
    'input[autocomplete=one-time-code],input[name*=otp i],' +
    'input[id*=otp i]');
  return {captcha:captcha,otp:otp};}
function crow133Count(hay,needle){
  if(!needle)return 0;
  return hay.split(needle).length-1;}
function crow133StateJson(){
  var field=crow133Field();
  var body=document.body?document.body.innerText:'';
  var needle=(window.__crow133SentText||'').trim().slice(0,80);
  var b=crow133Blockers();var alert='';
  var alerts=[].slice.call(document.querySelectorAll(
    '[role=alert],[class*=toast i],[class*=error i]'))
    .filter(crow133Visible);
  if(alerts.length)
    alert=(alerts[0].innerText||'').trim().slice(0,220);
  return JSON.stringify({len:field?crow133Len(field):-1,
    url:location.href,bodyLen:body.length,
    sentOcc:needle.length>=4?crow133Count(body,needle):0,
    loginScore:crow133LoginScore(),
    captcha:b.captcha,otp:b.otp,alert:alert});}

function crow133FieldText(e){
  if(!e)return '';
  return e.isContentEditable?(e.innerText||''):(e.value||'');}
function crow133TypedOk(beforeLen,expected){
  var e=crow133Field();if(!e)return false;
  var t=crow133FieldText(e);
  return t.length>=beforeLen+expected.length&&
    t.substring(beforeLen,beforeLen+expected.length)===expected;}
function crow133PlaceCaretEnd(e){
  try{e.focus({preventScroll:true});}catch(_){try{e.focus();}catch(__){}}
  if(e.isContentEditable){
    try{var r=document.createRange();r.selectNodeContents(e);
      r.collapse(false);var sel=window.getSelection();
      sel.removeAllRanges();sel.addRange(r);}catch(_){}}
  else{try{var v=e.value||'';
    e.setSelectionRange(v.length,v.length);}catch(_){}}}
function crow133ExecInsert(text){
  var e=crow133Field();if(!e)return -1;
  crow133PlaceCaretEnd(e);
  var ok=false;
  try{ok=document.execCommand('insertText',false,text);}
  catch(_){ok=false;}
  return crow133Len(e);}
function crow133NativeInsert(text){
  var e=crow133Field();if(!e)return -1;
  crow133PlaceCaretEnd(e);
  try{e.dispatchEvent(new InputEvent('beforeinput',
    {bubbles:true,cancelable:true,inputType:'insertText',
     data:text}));}catch(_){}
  if(e.isContentEditable){
    var sel=window.getSelection();
    if(sel&&sel.rangeCount){
      var r=sel.getRangeAt(0);r.deleteContents();
      var node=document.createTextNode(text);
      r.insertNode(node);r.setStartAfter(node);r.collapse(true);
      sel.removeAllRanges();sel.addRange(r);}
    else e.appendChild(document.createTextNode(text));}
  else{
    var start=(e.selectionStart==null?(e.value||'').length:
      e.selectionStart);
    var end=(e.selectionEnd==null?start:e.selectionEnd);
    var v=e.value||'';
    var nv=v.slice(0,start)+text+v.slice(end);
    var proto=e.tagName==='TEXTAREA'?
      window.HTMLTextAreaElement.prototype:
      window.HTMLInputElement.prototype;
    var desc=Object.getOwnPropertyDescriptor(proto,'value');
    if(desc&&desc.set)desc.set.call(e,nv);else e.value=nv;
    try{e.setSelectionRange(start+text.length,
      start+text.length);}catch(_){}}
  try{e.dispatchEvent(new InputEvent('input',
    {bubbles:true,inputType:'insertText',data:text}));}
  catch(_){e.dispatchEvent(new Event('input',{bubbles:true}));}
  e.dispatchEvent(new Event('change',{bubbles:true}));
  return crow133Len(e);}
function crow133PasteInsert(text){
  var e=crow133Field();if(!e)return -1;
  crow133PlaceCaretEnd(e);
  try{
    var dt=new DataTransfer();
    dt.setData('text/plain',text);
    e.dispatchEvent(new ClipboardEvent('paste',
      {bubbles:true,cancelable:true,clipboardData:dt}));
  }catch(_){}
  return crow133Len(e);}
function crow133BeginSubmitJson(){
  var field=crow133Field();
  // Kept only in page memory for the sent-visible check; the text
  // itself is never returned to Kotlin, logged or shown.
  window.__crow133SentText=field?
    (field.isContentEditable?(field.innerText||''):
      (field.value||'')):'';
  return crow133StateJson();}
"""

// ------------------------------------------------------------- helpers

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

private fun crow133Parse(raw: String): JSONObject? =
    runCatching { JSONObject(raw) }.getOrNull()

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

/**
 * The agent's own keyboard (بند 2): real_input must never raise
 * Aram's phone IME. Three layers together, because no single one is
 * reliable alone in a shared WebView we cannot subclass here:
 *  1. The field gets inputmode="none" before focus (restored after):
 *     Chromium then treats it as hardware-keyboard-only and does not
 *     request a virtual keyboard for it, while native key events and
 *     InputConnection.commitText still insert text.
 *  2. (1.39 root fix) The WebView KEEPS Android focus: 1.34 made
 *     it non-focusable and cleared focus to hide the phone IME,
 *     but Chromium then drops dispatched KeyEvents and
 *     onCreateInputConnection returns no usable connection, so
 *     real_input typed 0 chars at char 1 in DeepSeek/Qwen while
 *     the tap/mouse still looked alive. Focus is therefore
 *     requested for real; the phone keyboard is kept away by
 *     inputmode=none (layer 1) plus forced hides (layer 3).
 *  3. hideSoftInputFromWindow is forced after the tap/focus and
 *     periodically while typing, covering any race (e.g. Aram's
 *     chat keyboard already open, or a page focusing itself).
 * Previous focusable flags and the field's original inputmode are
 * restored afterwards, so Aram's own touch/keyboard in «حاسوبي» or
 * control mode behave exactly as before; the keyboard is not
 * re-shown for him (he taps his chat box again if he wants it).
 */
private class Crow133ImeGuard(
    private val wv: WebView,
    private val prevFocusable: Boolean,
    private val prevFocusableInTouchMode: Boolean
) {
    fun hideNow() {
        // 1.51: Aram's keyboard stays fixed while Crow talks/works:
        // if his IME is up, never hide/move/shake it, in any state.
        if (!Crow151Keyboard.agentMayHideKeyboard()) return
        runCatching {
            val imm = wv.context.getSystemService(
                Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(wv.windowToken, 0)
        }
    }

    /** Fire-and-forget hide from any thread (typing loop). */
    fun hide() { wv.post { hideNow() } }

    suspend fun restore() {
        withContext(Dispatchers.Main) {
            wv.isFocusable = prevFocusable
            wv.isFocusableInTouchMode = prevFocusableInTouchMode
            // Android focus stays with the WebView (clearing it is
            // what broke typing in 1.34-1.38); Aram tapping his
            // chat box takes focus back naturally. Hide now and
            // again shortly after, covering inputmode restoration.
            hideNow()
            wv.postDelayed({ hideNow() }, 350)
        }
    }

    /** Real Android focus for the WebView, phone IME hidden. */
    suspend fun focusWebView() {
        withContext(Dispatchers.Main) {
            wv.isFocusable = true
            wv.isFocusableInTouchMode = true
            // 1.51: never steal focus from Aram's open keyboard;
            // JS typing paths still work without Android focus.
            if (!wv.hasFocus() &&
                Crow151Keyboard.agentMayHideKeyboard())
                wv.requestFocus()
            hideNow()
        }
    }
}

private suspend fun crow133BeginAgentKeyboard(
    wv: WebView
): Crow133ImeGuard = withContext(Dispatchers.Main) {
    val guard = Crow133ImeGuard(
        wv, wv.isFocusable, wv.isFocusableInTouchMode)
    // 1.39: focus, never clear it — see the class doc. The phone
    // keyboard stays away via inputmode=none + forced hides.
    wv.isFocusable = true
    wv.isFocusableInTouchMode = true
    if (!wv.hasFocus() && Crow151Keyboard.agentMayHideKeyboard())
        wv.requestFocus()
    guard.hideNow()
    guard
}

/**
 * CSS centre (layout-viewport pixels, from getBoundingClientRect)
 * to WebView device pixels through the visual viewport. The ratio
 * webView.width / visualViewport.width already contains
 * devicePixelRatio and pinch scale; the offset subtraction removes
 * visual-viewport pan (zoom / keyboard pan). Scroll needs no term:
 * the rect is already viewport-relative, adding scrollX/Y would
 * double-count it.
 */
private fun crow133DevicePoint(wv: WebView, o: JSONObject):
        Pair<Float, Float> {
    val vvW = o.optDouble("vvW", o.optDouble("iw", 1.0))
        .takeIf { it > 0 } ?: 1.0
    val vvH = o.optDouble("vvH", o.optDouble("ih", 1.0))
        .takeIf { it > 0 } ?: 1.0
    val x = ((o.optDouble("cx") - o.optDouble("vvOffL")) *
        wv.width / vvW).toFloat()
        .coerceIn(1f, (wv.width - 1).coerceAtLeast(1).toFloat())
    val y = ((o.optDouble("cy") - o.optDouble("vvOffT")) *
        wv.height / vvH).toFloat()
        .coerceIn(1f, (wv.height - 1).coerceAtLeast(1).toFloat())
    return x to y
}

/** Mouse overlay fraction from the same device point the tap uses,
 *  so the arrow Aram sees sits on the element actually tapped. */
private fun crow133MoveMouseTo(wv: WebView, o: JSONObject,
                               label: String, click: Boolean) {
    val (x, y) = crow133DevicePoint(wv, o)
    CrowBrowser.moveMouse(
        x / wv.width.coerceAtLeast(1),
        y / wv.height.coerceAtLeast(1), label, click = click)
}

private suspend fun crow133TapDevice(wv: WebView,
                                     x: Float, y: Float) {
    val downTime = SystemClock.uptimeMillis()
    fun event(action: Int, time: Long): MotionEvent {
        val props = arrayOf(MotionEvent.PointerProperties().apply {
            id = 0
            toolType = MotionEvent.TOOL_TYPE_FINGER
        })
        val coords = arrayOf(MotionEvent.PointerCoords().apply {
            this.x = x
            this.y = y
            pressure = 1f
            size = 1f
        })
        return MotionEvent.obtain(downTime, time, action, 1,
            props, coords, 0, 0, 1f, 1f, 0, 0,
            InputDevice.SOURCE_TOUCHSCREEN, 0)
    }
    withContext(Dispatchers.Main) {
        val down = event(MotionEvent.ACTION_DOWN, downTime)
        wv.dispatchTouchEvent(down); down.recycle()
    }
    delay(80)
    withContext(Dispatchers.Main) {
        val up = event(MotionEvent.ACTION_UP,
            SystemClock.uptimeMillis())
        wv.dispatchTouchEvent(up); up.recycle()
    }
    delay(250)
}

/**
 * Measure -> glide the mouse there -> measure AGAIN at tap time.
 * If the centre moved (scroll settling, popup resize, keyboard
 * pan, React re-render), glide to the fresh centre and measure a
 * last time, then tap immediately. Returns the final measurement
 * and whether a tap was actually dispatched (skipped when
 * requireHit and elementFromPoint says another element covers the
 * centre — tapping then would press that other element).
 */
private suspend fun crow133TapMeasured(
    wv: WebView,
    label: String,
    requireHit: Boolean,
    measure: suspend () -> JSONObject?
): Pair<JSONObject?, Boolean> {
    var o = measure() ?: return null to false
    if (!o.optBoolean("found")) return o to false
    var point = crow133DevicePoint(wv, o)
    crow133MoveMouseTo(wv, o, label, click = false)
    delay(420)
    val second = measure()
    if (second != null && !second.optBoolean("found"))
        return second to false
    if (second != null && second.optBoolean("found")) {
        val p2 = crow133DevicePoint(wv, second)
        val drift = kotlin.math.hypot(
            (p2.first - point.first).toDouble(),
            (p2.second - point.second).toDouble())
        o = second; point = p2
        if (drift > 6.0) {
            crow133MoveMouseTo(wv, o, label, click = false)
            delay(260)
            val third = measure()
            if (third != null && !third.optBoolean("found"))
                return third to false
            if (third != null && third.optBoolean("found")) {
                o = third
                point = crow133DevicePoint(wv, o)
            }
        }
    }
    crow133MoveMouseTo(wv, o, label, click = true)
    if (requireHit && !o.optBoolean("hit")) return o to false
    crow133TapDevice(wv, point.first, point.second)
    return o to true
}

private suspend fun crow133FieldLen(wv: WebView): Int {
    val raw = crow133Js(wv, "(function(){" + CROW133_JS +
        "return String(crow133Len(crow133Field()));})()")
    return raw.trim().toIntOrNull() ?: -1
}

/** Judge one post-press state against the pre-press snapshot.
 *  "sent" needs evidence (cleared + message visible / URL change /
 *  body growth); cleared alone is only "cleared" (a new-chat press
 *  also clears), and login/captcha/otp count only when they newly
 *  appear after the press. */
private fun crow133Judge(before: JSONObject, after: JSONObject,
                         beforeUrl: String): String {
    val lenB = before.optInt("len", -1)
    val lenA = after.optInt("len", -1)
    // Field removed from the page after the press also counts as
    // cleared (ambiguous): never retry into a possible duplicate.
    val cleared = lenB > 0 &&
        (lenA == -1 || lenA in 0..maxOf(2, lenB / 5))
    val sentVisible = after.optInt("sentOcc") >
        before.optInt("sentOcc") ||
        (cleared && after.optInt("sentOcc") >= 1)
    val urlChanged = after.optString("url").isNotBlank() &&
        after.optString("url") != beforeUrl
    val bodyDelta = after.optInt("bodyLen") -
        before.optInt("bodyLen")
    val loginNew = after.optInt("loginScore") >
        before.optInt("loginScore") &&
        (after.optInt("loginScore") -
            before.optInt("loginScore") >= 2 ||
            after.optInt("loginScore") >= 3)
    return when {
        after.optBoolean("captcha") &&
            !before.optBoolean("captcha") -> "captcha"
        after.optBoolean("otp") &&
            !before.optBoolean("otp") -> "otp"
        loginNew -> "login"
        cleared && (sentVisible || urlChanged || bodyDelta > 40) ->
            "sent"
        sentVisible && bodyDelta > 20 -> "sent"
        cleared -> "cleared"
        else -> "pending"
    }
}

private suspend fun crow133Verify(
    wv: WebView, before: JSONObject, beforeUrl: String
): Pair<String, JSONObject> {
    var last = before
    var kind = "pending"
    repeat(6) {
        delay(450)
        val after = crow133Parse(crow133Js(wv,
            "(function(){" + CROW133_JS +
                "return crow133StateJson();})()")) ?: last
        last = after
        kind = crow133Judge(before, after, beforeUrl)
        if (kind == "sent" || kind == "login" ||
            kind == "captcha" || kind == "otp")
            return kind to after
    }
    return kind to last
}

// ------------------------------------------------------------- real_input

suspend fun crowRealInput(store: CrowStore, text: String,
                          selector: String): String {
    crow141CheckStop(store)
    if (text.isEmpty()) return "real_input: النص فارغ، ما كتبت شيئاً."
    val body = text.take(4000)
    val wv = crow133Attached(store) ?: return "real_input: متصفحي الحي " +
        "مو ظاهر على الشاشة هسه حتى أكتب فيه بمستوى Android. افتح " +
        "الصفحة بـbrowser_open أولاً ثم أعد المحاولة؛ ما ادّعي كتابة لم تحدث."
    val sel = JSONObject.quote(selector.trim())
    // Agent's own keyboard from the first moment: no phone IME.
    val guard = crow133BeginAgentKeyboard(wv)
    try {
        val focusRaw = crow133Js(wv, "(function(){" + CROW133_JS + """
          var e=crow133Pick($sel);
          if(!e)return JSON.stringify({found:false});
          window.__crow133Field=e;
          var r=crow133Rect(e);
          var scrolled=false;
          if(!crow133InVp(r)){
            e.scrollIntoView({block:'nearest'});
            scrolled=true;}
          var out=JSON.parse(crow133FieldJson(e));
          out.scrolled=scrolled;
          return JSON.stringify(out);
        })()""")
        var focus = crow133Parse(focusRaw)
        if (focus == null || !focus.optBoolean("found"))
            return "real_input: ما لقيت حقل كتابة ظاهراً بالصفحة الحالية " +
                "(${CrowBrowser.url.value}). شوف الصفحة بـcrow_see وحدّد " +
                "selector أو افتح الصفحة الصحيحة؛ ما كتبت شيئاً."
        if (focus.optString("type") == "password")
            return "real_input: الحقل المختار باسورد، والباسورد لا يُكتب " +
                "من النموذج أبداً. استعمل browser_type field=password من " +
                "إعدادات آرام المشفرة."
        if (focus.optBoolean("scrolled")) {
            // Let the scroll settle, then measure the real centre.
            delay(380)
            crow133Parse(crow133Js(wv, "(function(){" + CROW133_JS +
                "return crow133FreshFieldJson();})()"))
                ?.takeIf { it.optBoolean("found") }
                ?.let { focus = it }
        }
        val fieldLabel = focus!!.optString("label")
        // Before-typing snapshot of every button candidate + the
        // inputmode=none layer, both before any focus happens, so
        // real_submit can tell which control typing itself enabled
        // and Chromium never asks for Aram's keyboard.
        crow133Js(wv, "(function(){" + CROW133_JS +
            "crow133SnapshotBefore();" +
            "crow133SuppressImeAttr(window.__crow133Field);" +
            "return 'ready';})()")
        // Real touch tap on the field at its tap-time centre: DOM
        // focus exactly like a finger, but the WebView holds no
        // Android focus, so no system keyboard follows.
        crow133TapMeasured(wv, "يكتب فعلياً: $fieldLabel",
            requireHit = false) {
            crow133Parse(crow133Js(wv, "(function(){" + CROW133_JS +
                "return crow133FreshFieldJson();})()"))
        }
        guard.hide()
        crow133Js(wv, "(function(){var e=window.__crow133Field;" +
            "if(e){try{e.focus({preventScroll:true});}" +
            "catch(_){e.focus();}var v=e.value||'';" +
            "try{e.setSelectionRange(v.length,v.length);}" +
            "catch(_){}}" +
            "return 'focused';})()")
        guard.hide()
        guard.focusWebView()
        guard.hide()
        val before = crow133FieldLen(wv)
            .takeIf { it >= 0 } ?: focus!!.optInt("len", 0)
        // 1.39 typing ladder. Root cause of "0 chars at char 1" in
        // DeepSeek/Qwen (Aram's screenshots): the 1.34 agent-
        // keyboard guard cleared Android focus, so Chromium
        // dropped every dispatched KeyEvent and gave no usable
        // InputConnection. Focus is now real (above), AND typing
        // no longer stops at the first failing path: each path
        // that makes no progress hands the REMAINING text to the
        // next, radically different path, verified by the field's
        // actual length + exact typed prefix after every step:
        //   keys  Android KeyCharacterMap events (focused WebView)
        //   ime   InputConnection.commitText (one connection)
        //   exec  document.execCommand('insertText') editing cmd
        //   native prototype value setter + InputEvent (React)
        //   paste ClipboardEvent paste with DataTransfer
        // All are the agent's own keyboard: inputmode=none plus
        // forced hides keep Aram's phone IME away throughout.
        val pathCounts = linkedMapOf<String, Int>()
        val pathNotes = mutableListOf<String>()
        suspend fun typedSoFar(): Int =
            (crow133FieldLen(wv) - before).coerceIn(0, body.length)
        suspend fun prefixOk(typed: Int): Boolean {
            if (typed <= 0) return true
            val raw = crow133Js(wv, "(function(){" + CROW133_JS +
                "return String(crow133TypedOk($before," +
                JSONObject.quote(body.take(typed)) + "));})()")
            return raw.trim() == "true"
        }
        suspend fun refocusField() {
            guard.focusWebView()
            crow133Js(wv, "(function(){" + CROW133_JS +
                "var e=crow133Field();" +
                "if(e)crow133PlaceCaretEnd(e);" +
                "return 'focused';})()")
            guard.hide()
        }
        val keyMap = KeyCharacterMap.load(
            KeyCharacterMap.VIRTUAL_KEYBOARD)
        var typedNow = 0
        for (path in CROW139_TYPING_PATHS) {
            if (typedNow >= body.length) break
            if (!prefixOk(typedNow)) {
                pathNotes += "$path:توقف-نص-غير-مطابق"
                break
            }
            refocusField()
            val startTyped = typedNow
            var noProgress = 0
            when (path) {
                "keys", "ime" -> {
                    val ic = if (path == "ime")
                        withContext(Dispatchers.Main) {
                            try {
                                wv.onCreateInputConnection(
                                    EditorInfo())
                            } catch (e: Throwable) { null }
                        } else null
                    if (path == "ime" && ic == null)
                        pathNotes += "ime:لا-اتصال-إدخال"
                    while (typedNow < body.length &&
                        noProgress < 3 &&
                        !(path == "ime" && ic == null)) {
                        crow141CheckStop(store)
                        val ch = body[typedNow]
                        withContext(Dispatchers.Main) {
                            if (path == "ime") {
                                runCatching {
                                    ic!!.commitText(
                                        ch.toString(), 1)
                                }
                            } else if (ch == '\n') {
                                val now =
                                    SystemClock.uptimeMillis()
                                wv.dispatchKeyEvent(KeyEvent(
                                    now, now, KeyEvent.ACTION_DOWN,
                                    KeyEvent.KEYCODE_ENTER, 0))
                                wv.dispatchKeyEvent(KeyEvent(
                                    now, now + 30,
                                    KeyEvent.ACTION_UP,
                                    KeyEvent.KEYCODE_ENTER, 0))
                            } else {
                                val events = try {
                                    keyMap.getEvents(
                                        charArrayOf(ch))
                                } catch (e: Throwable) { null }
                                events?.forEach {
                                    wv.dispatchKeyEvent(it)
                                }
                            }
                        }
                        delay(35)
                        val nowTyped = typedSoFar()
                        if (nowTyped > typedNow) {
                            typedNow = nowTyped
                            noProgress = 0
                        } else noProgress++
                        if (typedNow % 8 == 7) guard.hide()
                    }
                }
                else -> {
                    val fn = when (path) {
                        "exec" -> "crow133ExecInsert"
                        "native" -> "crow133NativeInsert"
                        else -> "crow133PasteInsert"
                    }
                    while (typedNow < body.length &&
                        noProgress < 2) {
                        crow141CheckStop(store)
                        val chunk = body.substring(typedNow,
                            minOf(body.length, typedNow + 40))
                        crow133Js(wv, "(function(){" +
                            CROW133_JS + "return String(" + fn +
                            "(" + JSONObject.quote(chunk) +
                            "));})()")
                        delay(60)
                        val nowTyped = typedSoFar()
                        if (nowTyped > typedNow) {
                            typedNow = nowTyped
                            noProgress = 0
                        } else noProgress++
                        guard.hide()
                    }
                }
            }
            val gained = typedNow - startTyped
            if (gained > 0) pathCounts[path] = gained
            pathNotes += "$path:+$gained"
            if (typedNow < body.length)
                LiveWork.log("مسار كتابة لم يكمل، أغيّر الطريقة",
                    "المسار $path كتب $gained من ${body.length} " +
                    "في $fieldLabel؛ أكمل الباقي بمسار آخر دون " +
                    "الرجوع لآرام", "step")
        }
        guard.hide()
        val after = crow133FieldLen(wv)
        val typed = (after - before).coerceAtLeast(0)
        crow133Parse(crow133Js(wv, "(function(){" + CROW133_JS +
            "return crow133FreshFieldJson();})()"))
            ?.takeIf { it.optBoolean("found") }
            ?.let {
                crow133MoveMouseTo(wv, it,
                    "يكتب فعلياً: $fieldLabel", click = typed > 0)
            }
        // Same smart picker as real_submit: paperclip/deep-think/
        // search no longer count as "send button visible".
        val submit = crow133Parse(crow133Js(wv,
            "(function(){" + CROW133_JS +
                "return crow133SubmitJson('');})()"))
        val submitVisible = submit?.optBoolean("found") == true
        if (typed >= body.length && pathCounts.size > 1)
            store.recordLesson(
                "real_input احتاج تبديل مسار كتابة في " +
                    CrowBrowser.hostOf(CrowBrowser.url.value),
                "مسار كتابة لم يتقدم فأكمل مسار آخر الباقي: " +
                    pathNotes.joinToString("، "),
                "لا تتوقف عند أول مسار كتابة فاشل ولا ترجع لآرام؛ " +
                    "بدّل الطريقة جذرياً وتحقق بعدد الحروف الفعلية")
        if (typed > 0) Crow135Pending.mark(
            CrowBrowser.hostOf(CrowBrowser.url.value))
        return buildString {
            if (typed >= body.length) {
                append("real_input ✓ كتبت فعلياً $typed حرفاً من " +
                    "${body.length} في حقل «$fieldLabel» بكيبوردي " +
                    "الخاص دون لوحة مفاتيح هاتف آرام (مسارات: " +
                    pathCounts.entries.joinToString("، ") {
                        "${it.key}=${it.value}" } +
                    ")، وتحققت من طول الحقل الفعلي والنص المكتوب " +
                    "قبل=$before بعد=$after. ")
                append(if (submitVisible)
                    "زر الإرسال الحقيقي ظاهر الآن بالصفحة " +
                        "(«${submit!!.optString("label")}» — " +
                        "${submit.optString("why")})؛ real_submit " +
                        "يضغطه بموافقة آرام."
                else "زر إرسال واضح ما ظهر بعد بالصفحة؛ شوف " +
                    "بـcrow_see قبل الإرسال.")
            } else {
                append("real_input جزئي: انكتب $typed حرفاً فعلياً " +
                    "من ${body.length} في ${CrowBrowser.url.value} " +
                    "بعد تجربة كل مسارات الكتابة " +
                    "(${pathNotes.joinToString("، ")}). " +
                    "لا تدّعِ أن النص كامل؛ الحلقة المستمرة تعيد " +
                    "المحاولة بنفسها دون طلب «استمر» من آرام.")
            }
        }
    } finally {
        // Restore the field's original inputmode and the WebView's
        // focusable flags; never re-show Aram's keyboard.
        runCatching {
            crow133Js(wv, "(function(){" + CROW133_JS +
                "return crow133RestoreInputMode();})()")
        }
        guard.restore()
    }
}

// ------------------------------------------------------------- real_submit

private fun crow133CandidatesText(pick: JSONObject?): String {
    val cands = pick?.optJSONArray("cands") ?: return ""
    if (cands.length() == 0) return ""
    val parts = mutableListOf<String>()
    for (i in 0 until cands.length()) {
        val c = cands.optJSONObject(i) ?: continue
        val reject = c.optString("reject")
        parts += "«${c.optString("label")}» نقاط=${c.optInt("score")}" +
            (if (reject.isNotBlank()) " مرفوض($reject)" else "") +
            (if (c.optString("why").isNotBlank())
                " [${c.optString("why")}]" else "")
    }
    return if (parts.isEmpty()) ""
    else "\nأقرب المرشحين بالصفحة: " + parts.joinToString("؛ ")
}

suspend fun crowRealSubmit(store: CrowStore, selector: String): String {
    crow141CheckStop(store)
    val wv = crow133Attached(store) ?: return "real_submit: متصفحي الحي " +
        "مو ظاهر على الشاشة هسه حتى أضغط زراً فيه بلمس حقيقي. افتح " +
        "الصفحة واكتب بـreal_input أولاً؛ ما ضغطت شيئاً."
    val sel = JSONObject.quote(selector.trim())
    val host = CrowBrowser.hostOf(CrowBrowser.url.value)
    // Pressing send / Enter must not pop Aram's keyboard either.
    val guard = crow133BeginAgentKeyboard(wv)
    try {
        val beforeUrl = CrowBrowser.url.value
        val before = crow133Parse(crow133Js(wv,
            "(function(){" + CROW133_JS +
                "return crow133BeginSubmitJson();})()"))
            ?: JSONObject().put("len", -1)
        val pick = crow133Parse(crow133Js(wv,
            "(function(){" + CROW133_JS +
                "return crow133SubmitJson($sel);})()"))
        if (pick == null || !pick.optBoolean("found")) {
            if (before.optInt("len", 0) > 0) store.recordLesson(
                "real_submit لم يجد زر إرسال في $host والنص بالخانة",
                "لا مرشح تجاوز عتبة الإرسال أو كلها مرفوضة " +
                    "(مشبك/تفكير/بحث/معطّل/مغطى)",
                "لا تضغط أي أيقونة عشوائياً؛ شوف بـcrow_see وحدّد " +
                    "selector لزر السهم بجانب خانة الكتابة")
            return "real_submit: ما لقيت زر إرسال حقيقياً ظاهراً مفعّلاً " +
                "بالصفحة الحالية ($beforeUrl)" +
                (if (pick?.optBoolean("selMissing") == true)
                    " — والـselector المحدد ما طابق عنصراً ظاهراً مفعّلاً"
                else if (pick?.optBoolean("blocked") == true)
                    " — أقوى مرشح إرسال موجود لكنه مغطى/معطّل/" +
                        "خارج منفذ العرض هسه، فما ضغطت بديلاً أضعف " +
                        "(المشبك) مكانه"
                else "") +
                ". اكتب بـreal_input أولاً حتى يظهر/يتفعّل، أو حدّد " +
                "selector؛ ما ضغطت شيئاً وما ألوم جلسة/ضيوفاً دون دليل." +
                crow133CandidatesText(pick)
        }
        val label = pick.optString("label")
            .ifBlank { "زر إرسال" }
            .let { if (it == "زر أيقونة بلا نص")
                "زر الإرسال (أيقونة السهم)" else it }
        val why = pick.optString("why")
        val attempts = mutableListOf<String>()
        var kind = "pending"
        var after = before

        // Attempt 1: real Android touch on the centre measured at
        // tap time (mouse glides to that same point first).
        val (measured, tapped) = crow133TapMeasured(
            wv, "يضغط الإرسال: $label", requireHit = true) {
            crow133Parse(crow133Js(wv, "(function(){" + CROW133_JS +
                "return crow133FreshSubmitJson();})()"))
        }
        if (tapped) {
            attempts += "لمس Android على مركز الزر المقاس لحظة الضغط"
            val v = crow133Verify(wv, before, beforeUrl)
            kind = v.first; after = v.second
        } else {
            attempts += "لمس Android تخطّيته: مركز الزر مغطى بعنصر " +
                "آخر عند القياس الأخير (hit=" +
                "${measured?.optBoolean("hit")}) حتى لا أضغط غيره"
        }
        guard.hide()

        // Attempt 2 (different method): DOM click on the element
        // itself — immune to coordinates, proves element identity.
        if (kind == "pending" && (after.optInt("len", -1) > 0 ||
                before.optInt("len", -1) <= 0)) {
            val clicked = crow133Js(wv, "(function(){" + CROW133_JS + """
              var e=window.__crow133Submit;
              if(!e||!e.isConnected||!crow133Visible(e)||
                  !crow133Enabled(e)){
                var p=crow133PickSubmit(
                  window.__crow133SubmitSel||'');
                e=p.e;
                if(e)window.__crow133Submit=e;}
              if(!e)return 'missing';
              e.click();
              return 'clicked:'+crow133DisplayLabel(e);
            })()""")
            if (clicked.startsWith("clicked")) {
                attempts += "DOM click على العنصر نفسه"
                val v = crow133Verify(wv, before, beforeUrl)
                kind = v.first; after = v.second
            } else {
                attempts += "DOM click تعذّر: العنصر اختفى/تعطّل"
            }
            guard.hide()
        }

        // Attempt 3 (different again): Android Enter in the field
        // (chat composers send on Enter), then — only if the text
        // is still there — Enter via the InputConnection channel.
        if (kind == "pending" && (after.optInt("len", -1) > 0 ||
                before.optInt("len", -1) <= 0)) {
            crow133Js(wv, "(function(){" + CROW133_JS +
                "var e=crow133Field();" +
                "if(e){window.__crow133Field=e;" +
                "crow133SuppressImeAttr(e);" +
                "try{e.focus({preventScroll:true});}" +
                "catch(_){e.focus();}}" +
                "return 'focused';})()")
            guard.hide()
            withContext(Dispatchers.Main) {
                val now = SystemClock.uptimeMillis()
                wv.dispatchKeyEvent(KeyEvent(now, now,
                    KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER, 0))
                wv.dispatchKeyEvent(KeyEvent(now, now + 40,
                    KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER, 0))
            }
            attempts += "Enter بمستوى Android داخل الخانة"
            val v = crow133Verify(wv, before, beforeUrl)
            kind = v.first; after = v.second
            if (kind == "pending" && after.optInt("len", -1) > 0) {
                val sentKey = withContext(Dispatchers.Main) {
                    try {
                        val ic = wv.onCreateInputConnection(
                            EditorInfo())
                        val now = SystemClock.uptimeMillis()
                        val down = ic?.sendKeyEvent(KeyEvent(
                            now, now, KeyEvent.ACTION_DOWN,
                            KeyEvent.KEYCODE_ENTER, 0)) ?: false
                        val up = ic?.sendKeyEvent(KeyEvent(
                            now, now + 40, KeyEvent.ACTION_UP,
                            KeyEvent.KEYCODE_ENTER, 0)) ?: false
                        down || up
                    } catch (e: Throwable) { false }
                }
                if (sentKey) {
                    attempts += "Enter عبر InputConnection"
                    val v2 = crow133Verify(wv, before, beforeUrl)
                    kind = v2.first; after = v2.second
                }
            }
            guard.hide()
        }

        val lenB = before.optInt("len", -1)
        val lenA = after.optInt("len", -1)
        val alert = after.optString("alert")
        if (kind == "login" || kind == "captcha" || kind == "otp") {
            // Show it to Aram with his own touch control on; he
            // signs in / solves it himself. Never bypassed.
            CrowPresence.show("browser", byAgentUse = true)
            CrowBrowser.userControl.value = true
        }
        when {
            kind == "sent" && attempts.size > 1 ->
                store.recordLesson(
                    "ضغط الإرسال الأول لم يُرسل في $host ثم نجحت " +
                        "طريقة لاحقة (${attempts.joinToString(" ← ")})",
                    "إحداثيات/عنصر/طريقة الضغط الأولى لم تصل للزر " +
                        "الفعلي رغم ظهوره",
                    "تحقق دائماً بعد الضغط من فراغ الخانة وظهور " +
                        "الرسالة، وعند الفشل بدّل الطريقة: لمس مقاس " +
                        "لحظة الضغط ثم DOM click ثم Enter")
            kind == "pending" || kind == "cleared" ->
                store.recordLesson(
                    "real_submit لم يتحقق إرساله في $host " +
                        "(النتيجة=$kind، الخانة $lenB←$lenA)",
                    "الزر المختار «$label» [$why] أو طرق الضغط " +
                        "(${attempts.joinToString(" ← ")}) لم تُحدث " +
                        "إرسالاً مثبتاً",
                    "لا تدّعِ إرسالاً ولا رفض ضيوف/جلسة دون دليل " +
                        "بالصفحة؛ شوف بـcrow_see وجرّب selector " +
                        "للسهم بجانب الخانة أو تحكم آرام اللمسي")
        }
        if (kind == "sent") Crow135Pending.clear()
        val state = powerPageState(store)
        return buildString {
            append("real_submit: اخترت زر «$label»" +
                (if (why.isNotBlank()) " [$why]" else "") +
                " في $beforeUrl. المحاولات: " +
                attempts.joinToString(" ← ") + ". ")
            append(when (kind) {
                "sent" -> "✓ أُرسلت فعلياً بدليل من الصفحة: خانة " +
                    "الكتابة كانت $lenB حرفاً وصارت $lenA" +
                    (if (after.optInt("sentOcc") >= 1)
                        " ونص الرسالة ظاهر الآن بالصفحة" else "") +
                    (if (after.optString("url") != beforeUrl)
                        " والصفحة انتقلت إلى ${after.optString("url")}"
                    else "") + ". "
                "login" -> "بعد ضغط صحيح ظهر طلب تسجيل دخول " +
                    "بالصفحة (مؤشر الدخول " +
                    "${before.optInt("loginScore")}←" +
                    "${after.optInt("loginScore")})" +
                    (if (alert.isNotBlank())
                        " وتنبيه الصفحة يقول: «$alert»" else "") +
                    " — هذا طلب دخول معروض لآرام الآن بتحكمه " +
                    "اللمسي ليسجل بنفسه؛ لا أدّعي أكثر مما ظهر. "
                "captcha" -> "⚠ ظهر CAPTCHA بعد الضغط: معروض " +
                    "لآرام بتحكمه اللمسي، لا تجاوز. "
                "otp" -> "⚠ ظهر طلب رمز تحقق OTP بعد الضغط: " +
                    "معروض لآرام ليدخله بنفسه، لا تجاوز. "
                "cleared" -> "خانة الكتابة فرغت ($lenB←$lenA) لكن " +
                    "الرسالة ما ظهرت بالصفحة ولا تغيّر الرابط — " +
                    "هذا وحده مو دليل إرسال كافٍ، فما أعيد الضغط " +
                    "حتى لا تتكرر؛ تحقق بـcrow_see قبل أي ادعاء. "
                else -> "ما أُرسلت بعد: النص بعده بخانة الكتابة " +
                    "($lenB←$lenA حرفاً) رغم المحاولات. لا دليل " +
                    "بالصفحة أن الموقع رفض أو أن السبب ضيوف/جلسة؛ " +
                    "المشكلة بالضغط/العنصر. شوف بـcrow_see وحدّد " +
                    "selector لسهم الإرسال بجانب الخانة أو فعّل " +
                    "تحكم آرام اللمسي. "
            })
            append(crow133CandidatesText(pick))
            append("\nحالة الصفحة بعد الإرسال:\n")
            append(state.optString("title")).append(" — ")
                .append(state.optString("url")).append("\n")
                .append(state.optString("text").take(2000))
            if (state.optBoolean("captcha") && kind != "captcha")
                append("\n⚠ CAPTCHA ظاهر: يعرض لآرام، لا تجاوز.")
            if (state.optBoolean("otp") && kind != "otp")
                append("\n⚠ رمز تحقق مطلوب: آرام يدخله بنفسه.")
        }
    } finally {
        runCatching {
            crow133Js(wv, "(function(){" + CROW133_JS +
                "return crow133RestoreInputMode();})()")
        }
        guard.restore()
    }
}

suspend fun crow133Tool(store: CrowStore, name: String,
                        a: JSONObject): String? = when (name) {
    "real_input" -> crowRealInput(store, a.optString("text"),
        a.optString("selector"))
    "real_submit" -> crowRealSubmit(store, a.optString("selector"))
    else -> null
}
