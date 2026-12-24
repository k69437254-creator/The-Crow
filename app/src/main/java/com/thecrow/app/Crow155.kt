package com.thecrow.app

/**
 * 1.55.0 — Aram's order: «من يدخل محادثات مع وكلاء آخرين مثل
 * ديب سيك وغيرهم لازم يحفظ جلسة المحادثة معهم حتى من يرجع
 * يراسلهم لازم يراسلهم على نفس الجلسة ويعرف شنو محادثتهم
 * السابقة وهكذا».
 *
 * Root: one single session file for every model — talking to
 * Qwen overwrote DeepSeek's thread, and returning to a model
 * started from its home page with no memory of their talk.
 *
 * Fix, general: a saved session PER model/agent host
 * (memory/model-sessions/<host>.json) holding its real thread
 * URL, transcript path and exchanges. Returning to a model
 * reopens ITS saved thread and its brain sees their previous
 * conversation; switching models never mixes or erases another
 * model's session. Only an explicit «محادثة جديدة» starts fresh.
 */

/** Filesystem-safe per-model session key. Pure. */
fun crow155SessionKey(host: String): String =
    host.lowercase().replace(Regex("[^a-z0-9.-]"), "_")
        .trim('.', '-').ifBlank { "unknown" }

/** Aram explicitly wants a brand-new thread with this model. Pure. */
fun crow155WantsNewThread(text: String): Boolean {
    val t = text.lowercase()
    return listOf("محادثة جديدة", "خيط جديد", "جلسة جديدة",
        "ابدأ من الصفر", "ابدا من الصفر", "من الصفر وياه",
        "new chat", "new conversation", "fresh thread")
        .any { t.contains(it) }
}

/** A saved thread URL is reusable when it is a real page on the
 *  same host (not the bare home page). Pure. */
fun crow155ThreadReusable(savedUrl: String, host: String): Boolean {
    val u = savedUrl.trim()
    if (u.isBlank() || u == "about:blank") return false
    if (CrowBrowser.hostOf(u) != host) return false
    val path = u.substringAfter("://", "")
        .substringAfter("/", "")
    return path.isNotBlank()
}
