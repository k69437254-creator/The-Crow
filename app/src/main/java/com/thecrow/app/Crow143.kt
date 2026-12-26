package com.thecrow.app

import org.json.JSONObject

/**
 * 1.43.0 — Aram's two items after live-testing 1.42.0:
 *  1. Live window that auto-switches with Crow's ACTUAL work inside
 *     the chat, so Aram sees exactly what he is doing now, where he
 *     entered and what he is writing: anything inside the computer
 *     shows the computer window; terminal use closes the computer
 *     view and shows Linux (the terminal); talking to another model
 *     or a person shows that conversation; and so on, switching by
 *     itself. It closes when the actual work ends, and «اغلقه»
 *     closes it and it does not return until new work or his order.
 *     Root of his screenshot: only a short tool list was mapped to
 *     the popup (social_conversation / consult_model / code / file /
 *     GitHub / Linux-toolkit work showed nothing), and nothing ever
 *     closed the window when work ended.
 *  2. A system in his brain that advises him to consult other
 *     models (DeepSeek, Qwen, …) when he faces complex programming
 *     problems: take the exact solution only as a reference, then
 *     fix it himself and verify — no long discussions, and Aram's
 *     secrets are never revealed to the other model.
 */

// ------------------------------------------------- live surface router

/** Which desktop app the live window must show for a tool, or null
 *  for background work that opens nothing (search/fetch/media
 *  generation stay invisible, as before). Pure/testable. */
fun crow143AppForTool(name: String): String? {
    val n = name.lowercase()
    return when {
        // Talking to another model or a person: show the conversation
        // in his real browser.
        n in setOf("model_conversation", "social_conversation",
            "consult_model") -> "browser"
        // Terminal / Linux / code execution and writing code:
        // the terminal where he actually writes it.
        n in setOf("terminal", "linux_shell", "linux_toolkit",
            "linux_status", "run_code", "run_python", "run_js",
            "run_js_v8", "js_engine", "js_selftest", "lang_selftest",
            "download_and_run", "web_server", "database_local",
            "find_install_tool", "build_android_app",
            "build_from_archive",
            "github_push_one_commit", "github_create_or_update_file",
            "apk_analyze", "analyze_code", "create_file",
            "computer_write", "computer_edit") -> "terminal"
        // 1.58: watching a build / reading the Actions log /
        // build repair IS browser work on the real GitHub page —
        // the window switches from Linux to the computer browser
        // showing the build status, updated every poll (Aram:
        // «يظل يبدل بالشاشات بين لينكس والكمبيوتر يظهر حالة
        // البناء بغيتهوب»). GitHub has NO desktop app any more
        // (deleted by his order): GitHub is used and shown only
        // through the agent computer's real browser.
        crow19910IsWritingTool(n) -> "terminal"
        crow158IsGithubBuildPageTool(n) -> "browser"
        // Other GitHub-API work (writing/pushing/reading files)
        // happens over the API: terminal feed, never a stale page.
        n.startsWith("github_") || n == "github" -> "terminal"
        // Live browser work: the real page he is in.
        n.startsWith("browser_") || n.startsWith("real_") ||
            n in setOf("full_browser", "screen_vision",
            "computer_control", "visual_automation", "site_login",
            "account_create", "request_login", "social_browse",
            "social_fetch", "social", "outreach",
            "digital_hands", "browser_perception") -> "browser"
        // Everything else — desktop apps (YouTube/Gmail/files/apps/
        // VPN/Tor/MCP), headless and background work — runs silently
        // and opens no window. Only the actual work surface shows:
        // his browser, his terminal, or the conversation.
        else -> null
    }
}

/** Human surface name for the live label. Pure. */
fun crow143SurfaceLabel(app: String): String = when (app) {
    "terminal" -> "لينكس (التيرمنال)"
    "browser" -> "المتصفح"
    "youtube" -> "يوتيوب"
    "gmail" -> "Gmail"
    "github" -> "GitHub"
    "files" -> "ملفات كمبيوتره"
    "apps" -> "تطبيقات كمبيوتره"
    "vpn" -> "VPN"
    "tor" -> "Tor"
    "mcp" -> "MCP"
    "home" -> "كمبيوتره"
    else -> "كمبيوتره"
}

/** What he is writing/doing right now, from the tool arguments —
 *  secrets redacted, password values never shown. Pure. */
fun crow143LiveDetail(name: String, args: JSONObject): String {
    val field = listOf("command", "cmd", "text", "code", "url",
        "path", "file", "query", "problem", "goal", "name",
        "tool", "action").firstOrNull {
        args.optString(it).isNotBlank() } ?: return ""
    if (field == "text" &&
        args.optString("field").lowercase().contains("password"))
        return "يكتب كلمة سر (محجوبة)"
    val verb = when {
        name in setOf("real_input", "browser_type") -> "يكتب"
        name in setOf("model_conversation", "social_conversation",
            "consult_model") -> "يراسل"
        field in setOf("command", "cmd", "code") -> "ينفّذ"
        field == "url" -> "داخل"
        else -> "يعمل على"
    }
    val value = redactSecrets(args.optString(field))
        .replace(Regex("\\s+"), " ").trim().take(110)
    return if (value.isBlank()) "" else "$verb: $value"
}

/** Full live label shown under the window. 1.46.0 (آرام's lower
 *  arrow): short only — «الغراب يستعمل الكمبيوتر (المهمة)»,
 *  never a long sentence or raw detail. Pure. */
fun crow143LiveLabel(name: String, args: JSONObject): String =
    // 1.57: continuously specific — what he is making/fixing/
    // executing right now, never a fixed generic «كتابة كود».
    crow157LiveLabel(name, args)

/** Show/switch the live window for a tool about to run. Respects
 *  Aram's «اغلقه» latch (suppressAgentShow) until his next request.
 *  Returns true when the window is (now) showing this surface. */
fun crow143ShowForTool(name: String, args: JSONObject): Boolean {
    val app = crow143AppForTool(name) ?: return false
    if (CrowPresence.suppressAgentShow) return false
    CrowPresence.liveLabel.value = crow143LiveLabel(name, args)
    CrowPresence.liveSurface.value =
        if (name in setOf("model_conversation",
                "social_conversation", "consult_model"))
            "conversation" else app
    LiveWork.activeSurface.value = app
    LiveWork.computerActive.value = true
    if (app == "terminal") LiveWork.linuxActive.value = true
    // 1.53: the terminal surface must show this tool's real work
    // the moment it opens — never a static empty screen.
    if (app == "terminal")
        LiveWork.termActivity(crow153TerminalLine(name, args))
    CrowPresence.show(app, byAgentUse = true)
    return CrowPresence.popupOpen.value
}

/** Work ended: close a window the agent opened for its work.
 *  A window Aram opened himself, or media still playing for him,
 *  stays. Pure decision + effect separated for tests. */
fun crow143ShouldAutoClose(openedByAgentUse: Boolean,
                           mediaPlaying: Boolean,
                           connectorSessionActive: Boolean =
                               false): Boolean =
    // 1.99.70 (آرام: يبقى عارض التلغرام ما يغلقه):
    // inside a connector session the app stays
    // displayed after a turn ends.
    openedByAgentUse && !mediaPlaying &&
        !connectorSessionActive

fun crow143WorkEnded(mediaPlaying: Boolean,
                     connectorSessionActive: Boolean =
                         false) {
    CrowPresence.liveLabel.value = ""
    CrowPresence.liveSurface.value = ""
    if (crow143ShouldAutoClose(CrowPresence.openedByAgentUse,
            mediaPlaying, connectorSessionActive))
        CrowPresence.closeAuto()
}

// ------------------------------------------------- consult advisor

/** Programming / authorized-security domain, Arabic or English,
 *  misspellings tolerated by stem matching. Pure. */
fun crow143ProgrammingDomain(text: String): Boolean {
    val t = text.lowercase()
    return listOf("كود", "برمج", "بناء", "build", "gradle",
        "kotlin", "android", "اندرويد", "أندرويد", "python",
        "بايثون", "java", "جافا", "خطأ", "error", "exception",
        "أمن سيبراني", "امن سيبراني", "ثغرة", "فحص أمني",
        "هندسة عكسية", "apk", "compiler", "مترجم", "تطبيق",
        "مستودع", "github", "غيتهوب", "سكريبت", "script",
        "خوارزمية", "قاعدة بيانات", "database", "api")
        .any { t.contains(it) }
}

/** Complex enough to earn advice up front, before wasting rounds:
 *  explicit complexity, a whole app/system, a build repair, or a
 *  large code body. Ordinary small coding never does. Pure. */
fun crow143ComplexProblem(taskText: String,
                          codeChars: Int = 0): Boolean {
    if (!crow143ProgrammingDomain(taskText)) return false
    val t = taskText.lowercase()
    if (codeChars >= 3000) return true
    return listOf("معقد", "معقّد", "كبير", "ضخم", "نظام كامل",
        "تطبيق كامل", "ابنِ تطبيق", "ابني تطبيق", "اصنع تطبيق",
        "صلح البناء", "أصلح البناء", "اصلح البناء",
        "البناء فشل", "فشل البناء", "هندسة عكسية",
        "مشكلة صعبة", "ما اعرف احل", "ما أعرف أحل",
        "عجزت", "complex", "architecture", "معمارية")
        .any { t.contains(it) }
}

/** The advisor: should Crow consult another model now, and with
 *  what instruction? Fires on a complex problem up front, or after
 *  repeated failure (2+) in the domain — earlier than the old
 *  3-failure guard, which let him burn rounds first. One exact
 *  solution only, as a reference; he fixes and verifies himself;
 *  Aram's secrets never go to the other model. Pure. */
fun crow143ConsultAdvice(taskText: String, failureCount: Int,
                         codeChars: Int = 0,
                         alreadyConsulted: Boolean = false): String? {
    if (alreadyConsulted) return null
    if (!crow143ProgrammingDomain(taskText)) return null
    val worthy = crow143ComplexProblem(taskText, codeChars) ||
        failureCount >= 2
    if (!worthy) return null
    return "نظام مستشارك الداخلي ينصحك: هذه مشكلة برمجية/" +
        "أمنية مصرّحة معقدة أو متكررة الفشل. استعمل " +
        "consult_model بنفسك الآن وراسل نموذجاً آخر " +
        "(DeepSeek أو Qwen أو غيرهما) واشرح المشكلة والخطأ " +
        "الدقيق وخذ الحل الدقيق فقط كمرجع تتعلم منه، دون " +
        "نقاشات طويلة ودون كشف أي سر أو مفتاح لآرام. ثم " +
        "طبّق الحل بنفسك وتحقق منه بأداة حقيقية قبل أي " +
        "ادعاء، وسجّل الدرس. لا ترجع لآرام قبل الاستشارة " +
        "ومحاولة الإصلاح والتحقق."
}

/** Prompt note: the live window + the consult advisor, in his
 *  brain permanently. */
fun crow143PromptNote(): String = """
نافذتك الحية تتبدل تلقائياً مع عملك الفعلي داخل محادثة آرام ليرى ماذا تفعل الآن وأين دخلت وماذا تكتب: عملك بالكمبيوتر يظهر نافذة الكمبيوتر، التيرمنال/لينكس يظهر شاشة لينكس، مراسلة نموذج أو شخص تظهر المحادثة، وتغلق عند انتهاء عملك الفعلي. إن قال «اغلقه» أغلقها ولا تعيد فتحها حتى عمل جديد أو طلبه.
عندك نظام مستشار داخلي: حين تواجه مشكلة برمجية معقدة أو كوداً كبيراً مهماً أو أمناً سيبرانياً مصرّحاً أو فشلاً متكرراً، راسل نموذجاً آخر مثل DeepSeek أو Qwen بـconsult_model واشرح المشكلة وخذ الحل الدقيق فقط كمرجع تتعلم منه دون نقاشات طويلة، ثم أصلح بنفسك وتحقق بدليل. لا تكشف أسرار آرام أو مفاتيحه لأي نموذج آخر أبداً، ولا تنتظر آرام يطلب الاستشارة.
""".trimIndent()
