package com.thecrow.app

import org.json.JSONObject

/**
 * 1.46.0 — آرام's arrows on his screenshot:
 *  1. Upper red pill over the browser window: exactly what Crow is
 *     doing now, ONE short word (يكتب / يرسل / ينفّذ / يقرأ /
 *     يفحص / …) from his actual action — never a long phrase like
 *     «يكتب فعلياً: Message DeepSeek».
 *  2. Lower label under the window: «الغراب يستعمل الكمبيوتر
 *     (المهمة المحددة)» — محادثة / كتابة كود / بناء تطبيق / … —
 *     short, never a long sentence with raw detail.
 * Pure/testable; no secrets ever enter either label.
 */

/** One short action word for a tool about to run. Pure. */
fun crow146ActionWord(name: String, args: JSONObject): String {
    val n = name.lowercase()
    val action = args.optString("action").lowercase()
    return when {
        n in setOf("real_submit", "browser_submit") ||
            action.contains("submit") || action.contains("send") ->
            "يرسل"
        n in setOf("real_input", "browser_type", "computer_write",
            "computer_edit", "create_file",
            "github_create_or_update_file") ||
            action.contains("type") || action.contains("write") ->
            "يكتب"
        n in setOf("model_conversation", "social_conversation",
            "consult_model") -> "يراسل"
        n.contains("build") || n == "github_build_repair" -> "يبني"
        n in setOf("terminal", "linux_shell", "run_code",
            "run_python", "run_js", "run_js_v8", "js_engine",
            "download_and_run", "linux_toolkit") ||
            args.optString("command").isNotBlank() ||
            args.optString("cmd").isNotBlank() -> "ينفّذ"
        n.contains("search") || n.contains("find") -> "يبحث"
        n.contains("perception") || n.contains("vision") ||
            n.contains("screenshot") || n.contains("see") ||
            n.contains("inspect") || n.contains("check") ||
            n.contains("status") || n.contains("verify") -> "يفحص"
        n.contains("read") || n.contains("fetch") ||
            n.contains("get") || n.contains("list") ||
            n.contains("open") || n == "full_browser" -> "يقرأ"
        n.contains("click") || n.contains("tap") ||
            n == "computer_control" || n == "visual_automation" ||
            n == "digital_hands" -> "يضغط"
        n.contains("login") || n.contains("account") -> "يدخل"
        n.contains("push") || n.contains("upload") -> "يرفع"
        n.contains("download") -> "ينزّل"
        n.contains("analyze") || n.contains("analyse") -> "يحلّل"
        else -> "ينفّذ"
    }
}

/** Shorten any existing mouse/cursor label to one action word, so
 *  every caller of moveMouse shows exactly what he does now.
 *  Pure. */
fun crow146ShortMouseLabel(label: String): String {
    val t = label.trim()
    if (t.isBlank()) return ""
    val low = t.lowercase()
    return when {
        t.contains("يرسل") || t.contains("إرسال") ||
            t.contains("ارسال") || low.contains("submit") ||
            low.contains("send") -> "يرسل"
        t.contains("يكتب") || t.contains("كتابة") ||
            low.contains("message ") || low.contains("type") ->
            "يكتب"
        t.contains("يراسل") || t.contains("محادثة") -> "يراسل"
        t.contains("ينتظر") || t.contains("انتظار") -> "ينتظر"
        t.contains("يفحص") || t.contains("فحص") ||
            t.contains("يتأكد") || t.contains("يرى") ||
            t.contains("لقطة") -> "يفحص"
        t.contains("يقرأ") || t.contains("قراءة") ||
            t.contains("يفتح") || t.contains("فتح") ||
            t.contains("شريط العنوان") -> "يقرأ"
        t.contains("يضغط") || t.contains("ضغط") ||
            t.contains("ينقر") -> "يضغط"
        t.contains("يمرر") || t.contains("تمرير") -> "يمرّر"
        t.contains("يبني") || t.contains("بناء") -> "يبني"
        t.contains("يبحث") || t.contains("بحث") -> "يبحث"
        t.contains("يدخل") || t.contains("دخول") -> "يدخل"
        t.contains("ينفّذ") || t.contains("ينفذ") ||
            t.contains("تنفيذ") || t.contains("يشغّل") ||
            t.contains("يشغل") -> "ينفّذ"
        // Already one short word: keep it; anything longer
        // collapses to the generic doing-word, never a phrase.
        !t.contains(" ") && t.length <= 12 -> t
        else -> "ينفّذ"
    }
}

/** The specific short task for the lower label. Pure. */
fun crow146TaskName(name: String, args: JSONObject): String {
    val n = name.lowercase()
    val text = listOf("goal", "problem", "name", "query")
        .joinToString(" ") { args.optString(it) }.lowercase()
    return when {
        n in setOf("model_conversation", "social_conversation",
            "consult_model") -> "محادثة"
        n.contains("build") || text.contains("بناء تطبيق") ||
            text.contains("ابني تطبيق") ||
            text.contains("اصنع تطبيق") -> "بناء تطبيق"
        n.startsWith("github_") || n == "github" -> "GitHub"
        n in setOf("create_file", "computer_write",
            "computer_edit", "analyze_code", "apk_analyze") ->
            "كتابة كود"
        n in setOf("terminal", "linux_shell", "linux_toolkit",
            "linux_status", "run_code", "run_python", "run_js",
            "run_js_v8", "js_engine", "download_and_run",
            "web_server", "database_local", "find_install_tool") ->
            "كتابة كود"
        n.contains("login") || n.contains("account") ->
            "تسجيل دخول"
        n.contains("search") -> "بحث"
        crow143AppForTool(name) == "browser" -> "تصفح"
        crow143AppForTool(name) == "terminal" -> "كتابة كود"
        else -> "عمل"
    }
}

/** Lower label, exactly آرام's form, short. Pure. */
fun crow146TaskLabel(name: String, args: JSONObject): String {
    if (crow143AppForTool(name) == null) return ""
    return "الغراب يستعمل الكمبيوتر (${crow146TaskName(name, args)})"
}
