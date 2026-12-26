package com.thecrow.app

import androidx.compose.runtime.mutableStateOf

// Crow Agent 1.99.57 — connector SESSION mode (آرام):
// + menu -> «الموصلات» -> only apps he actually linked ->
// choosing one shows «Using <app>» above, one connector at
// a time, «استعمل تطبيق (الاسم)» enters it at once (mere
// mention never does), «اخرج من تطبيق (الاسم)» ends the
// session, and while a session is active his goal is that
// connector only: an app-creation or unrelated request is
// refused until he ends the session. GitHub is a real
// connector in the list; while the GitHub connector session
// is primary, the settings-token account is disabled.

const val CROW19957_BATCH = true

object Crow19957Session {
    val activeId = mutableStateOf("")
    val activeName = mutableStateOf("")
    fun isActive(): Boolean = activeId.value.isNotBlank()
    fun badge(): String =
        if (isActive()) "Using " + activeName.value else ""
}

/** Connected connectors only (never the whole catalog, and
 *  My Browser is not a linked app). Pure-ish. */
fun crow19957LinkedConnectors(store: CrowStore):
        List<Crow19954Connector> =
    CROW19954_CONNECTORS.filter {
        crow19954IsConnected(store, it) }

fun crow19957Enter(store: CrowStore,
                   c: Crow19954Connector): String {
    // One connector at a time: entering replaces any other.
    crow19957Exit(store, silent = true)
    Crow19957Session.activeId.value = c.id
    Crow19957Session.activeName.value = c.name
    store.secrets.put("connector_session_id", c.id)
    store.secrets.put("connector_session_name", c.name)
    if (c.id == "github") {
        // Connector account is primary: disable the
        // settings-token account for the session (kept
        // encrypted aside, restored on exit, never shown).
        val tok = store.secrets.get("github_token")
        if (tok.isNotBlank() &&
            store.secrets.get("connector_github_connected") == "1") {
            store.secrets.put(
                "github_token_disabled_settings", tok)
            store.secrets.put("github_token", "")
            store.secrets.put(
                "connector_github_primary", "1")
        } else {
            store.secrets.put(
                "connector_github_primary", "1")
        }
    }
    LiveWork.log("جلسة موصّل: " + c.name,
        "الهدف الآن " + c.name + " فقط — Using " + c.name,
        "step")
    return "Using " + c.name + " — دخلت جلسة " + c.name +
        " يا آرام، وهدفي هسه هذا الموصّل فقط. اطلب ما " +
        "تريده داخله وأنفّذه قدامك live بكمبيوتري، وقل " +
        "«اخرج من تطبيق " + c.name + "» لإنهاء الجلسة."
}

fun crow19957Exit(store: CrowStore,
                  silent: Boolean = false): String {
    val name = Crow19957Session.activeName.value
        .ifBlank { store.secrets.get("connector_session_name") }
    val id = Crow19957Session.activeId.value
        .ifBlank { store.secrets.get("connector_session_id") }
    Crow19957Session.activeId.value = ""
    Crow19957Session.activeName.value = ""
    store.secrets.put("connector_session_id", "")
    store.secrets.put("connector_session_name", "")
    if (id == "github") {
        val disabled = store.secrets.get(
            "github_token_disabled_settings")
        if (disabled.isNotBlank() &&
            store.secrets.get("github_token").isBlank())
            store.secrets.put("github_token", disabled)
        store.secrets.put("github_token_disabled_settings", "")
        store.secrets.put("connector_github_primary", "")
    }
    if (name.isBlank()) return if (silent) "" else
        "ما عندي جلسة موصّل مفتوحة هسه يا آرام."
    LiveWork.log("انتهت جلسة موصّل: " + name,
        "رجعت للمهمات العامة", "step")
    return if (silent) "" else
        "خرجت من تطبيق " + name + " وأنهيت جلسته يا آرام؛ " +
        "أقدر هسه أشتغل بأي مهمة جديدة."
}

fun crow19957Restore(store: CrowStore) {
    val id = store.secrets.get("connector_session_id")
    val c = crow19954Connector(id)
    if (c != null && crow19954IsConnected(store, c)) {
        Crow19957Session.activeId.value = c.id
        Crow19957Session.activeName.value = c.name
    }
}

/** «استعمل تطبيق X» / «استخدم موصّل X» — explicit use order
 *  only; mere mention of an app name returns null. Pure. */
fun crow19957UseOrder(text: String): Crow19954Connector? {
    val t = crow162Normalize(text)
    val heads = listOf("استعمل تطبيق", "استخدم تطبيق",
        "استعمل موصل", "استخدم موصل", "اشتغل بتطبيق",
        "اشتغل بموصل", "ادخل تطبيق", "افتح موصل",
        "use app", "use connector", "open connector")
    if (heads.none { t.contains(crow162Normalize(it)) })
        return null
    return CROW19954_CONNECTORS.firstOrNull { c ->
        t.contains(crow162Normalize(c.name)) ||
            t.contains(c.id.replace('_', ' ')) ||
            crow19957ArabicAlias(c.id).any {
                t.contains(crow162Normalize(it)) } }
}

fun crow19957ArabicAlias(id: String): List<String> = when (id) {
    "github" -> listOf("غيتهوب", "جيت هب", "قيتهب")
    "gmail" -> listOf("جيميل", "بريد جوجل", "ايميل جوجل")
    "google_calendar" -> listOf("تقويم جوجل", "التقويم")
    "google_workspace" -> listOf("درايف", "جوجل ورك سبيس")
    "outlook" -> listOf("اوتلوك", "بريد اوتلوك")
    "instagram" -> listOf("انستغرام", "انستقرام", "انستا")
    "facebook" -> listOf("فيسبوك", "فيس بوك")
    "meta_ads" -> listOf("اعلانات ميتا", "مدير الاعلانات")
    "youtube" -> listOf("يوتيوب")
    "telegram" -> listOf("تيليغرام", "تلغرام", "تليجرام")
    "x" -> listOf("تويتر", "اكس")
    "whatsapp" -> listOf("واتساب", "واتس")
    "browser" -> listOf("المتصفح", "متصفحي", "متصفح")
    "tiktok" -> listOf("تيكتوك", "تيك توك")
    "discord" -> listOf("ديسكورد")
    "reddit" -> listOf("ريديت")
    "linkedin" -> listOf("لينكد ان", "لينكدان")
    "twitch" -> listOf("تويتش")
    "pinterest" -> listOf("بينترست")
    "snapchat" -> listOf("سناب شات", "سناب")
    "spotify" -> listOf("سبوتيفاي")
    "notion" -> listOf("نوشن")
    "slack" -> listOf("سلاك")
    else -> emptyList()
}

/** «اخرج من تطبيق X» / end-session order. Pure. */
fun crow19957ExitOrder(text: String): Boolean {
    val t = crow162Normalize(text)
    return listOf("اخرج من تطبيق", "اخرج من موصل",
        "انهي جلسة", "انهي جلسه", "اخرج من الجلسة",
        "اخرج من الجلسه", "سكر جلسة", "اغلق جلسة",
        "exit connector", "end session", "leave app")
        .any { t.contains(crow162Normalize(it)) }
}

/** While a connector session is active, is this request
 *  outside it (app creation / another connector / unrelated
 *  system task)? Pure. */
fun crow19957OutsideRequest(text: String,
                            activeId: String): Boolean {
    if (activeId.isBlank()) return false
    if (crow19957ExitOrder(text)) return false
    val use = crow19957UseOrder(text)
    if (use != null) return use.id != activeId
    if (crow187IsAppOrder(text)) return true
    val t = crow162Normalize(text)
    val outside = listOf("ابني تطبيق", "اصنع تطبيق",
        "سوي تطبيق", "انشئ تطبيق", "اصنع صورة", "ارسم صورة",
        "اصنع فيديو", "فعل vpn", "شغل vpn", "فعل تور",
        "جدول مهمة", "ذكرني بعد", "ثبت مهارة",
        "create an app", "build an app", "make an image")
    return outside.any { t.contains(crow162Normalize(it)) }
}

fun crow19957Refusal(activeName: String): String =
    "أني بجلسة موصّل " + activeName + " هسه يا آرام وهدفي " +
    "هذا الموصّل فقط، فما أقدر أنفّذ مهمة خارجها. " +
    "أنهِ جلسة الموصل أولاً بقولك «اخرج من تطبيق " +
    activeName + "» وبعدها أعمل بالمهمة الجديدة فوراً."

/** Tools allowed inside a connector session: the live
 *  browser surface only, so every step is visible live on
 *  the computer screen. Pure. */
fun crow19957ToolAllowed(tool: String,
                         activeId: String): Boolean {
    if (activeId.isBlank()) return true
    if (tool == "connector") return true
    return tool.startsWith("browser_") ||
        tool.startsWith("real_") ||
        tool in setOf("screenshot", "site_login",
            "social_browse")
}

fun crow19957PromptNote(): String =
    "\nجلسة موصّل 1.99.57: من علامة + > الموصلات تظهر فقط " +
    "التطبيقات المربوطة فعلاً، واختيار واحد يعرض Using " +
    "واسمه فوق ويدخلك جلسته وحده — موصّل واحد فقط بوقت " +
    "واحد. «استعمل تطبيق (الاسم)» يدخلك فوراً وذكر الاسم " +
    "وحده لا يفعل شيئاً، و«اخرج من تطبيق (الاسم)» ينهي " +
    "الجلسة. أثناء الجلسة هدفك الموصّل فقط: طلب إنشاء " +
    "تطبيق أو مهمة لا تخصه يُرفض وتطلب إنهاء الجلسة " +
    "أولاً. GitHub موصّل حقيقي بالقائمة، وحين جلسته هي " +
    "الأساسية حساب التوكن من الإعدادات معطّل. كل عمل " +
    "بالموصّل يظهر live بشاشة كمبيوترك خطوة بخطوة، لا " +
    "صورة ثابتة."
