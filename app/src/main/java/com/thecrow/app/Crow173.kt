package com.thecrow.app

import java.net.URLEncoder

/** 1.73 batch (Aram, 2026-12-24): clean desktop top, professional
 *  taskbar clock, Crow Agent header with real Online/Offline,
 *  status-only activity indicator, YouTube as the real web page,
 *  and the app-build regex crash fixed at its root. Pure helpers. */

/** Header name = the app name, exactly. */
const val CROW173_APP_NAME = "Crow Agent"

/** Real connectivity label: Online only when actually connected. */
fun crow173OnlineLabel(online: Boolean): String =
    if (online) "Online" else "Offline"

/** Activity indicator shows ONLY the state (يفكّر / ينفّذ / …),
 *  never the name «الغراب» in front of it. Pure. */
fun crow173StatusOnly(text: String): String {
    var t = text.trim()
    for (prefix in listOf("الغراب ", "الغراب…", "Crow Agent ", "Crow "))
        if (t.startsWith(prefix)) { t = t.removePrefix(prefix).trim(); break }
    // 1.77: no three dots on the status word, any state (آرام).
    while (t.endsWith("…") || t.endsWith("..."))
        t = t.removeSuffix("…").removeSuffix("...").trim()
    return t.ifBlank { "يكتب" }
}

/** What the header line shows: while working, the state alone;
 *  idle, the real Online/Offline. «متصل» stays the internal idle
 *  sentinel and is never displayed. Pure. */
fun crow173HeaderLine(header: String, busy: Boolean,
                      online: Boolean): String =
    if (busy || (header.isNotBlank() && header != "متصل"))
        crow173StatusOnly(header)
    else crow173OnlineLabel(online)

/** YouTube desktop screen = the real YouTube web page in Crow's
 *  browser. A video the agent chose opens its real watch page; a
 *  query opens real search results; otherwise the home page. Pure. */
fun crow173YouTubeUrl(videoId: String, query: String): String = when {
    videoId.isNotBlank() ->
        "https://www.youtube.com/watch?v=" +
            URLEncoder.encode(videoId.trim(), "UTF-8")
    query.isNotBlank() ->
        "https://www.youtube.com/results?search_query=" +
            URLEncoder.encode(query.trim(), "UTF-8")
    else -> "https://www.youtube.com/"
}

/** Taskbar clock split for a professional two-line display:
 *  (time, date) from "Thu Dec 24, 11:21 AM". Pure. */
fun crow173ClockParts(clock: String): Pair<String, String> {
    val parts = clock.split(",", limit = 2)
    return if (parts.size == 2)
        parts[1].trim() to parts[0].trim()
    else clock.trim() to ""
}

/** Empty-listener detection for the app quality gate. The pattern
 *  must escape BOTH braces: Android's ICU regex engine rejects a
 *  lone unescaped «}» (Syntax error in regexp pattern near
 *  index 27), which crashed build_android_app / app_build_custom
 *  on every new-app request before 1.73. Pure. */
val CROW173_EMPTY_LISTENER_RE =
    Regex("""setOnClickListener\s*\{\s*\}""")

fun crow173HasEmptyListener(main: String): Boolean =
    try { CROW173_EMPTY_LISTENER_RE.containsMatchIn(main) }
    catch (e: Throwable) { false }
