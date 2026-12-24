package com.thecrow.app

import org.json.JSONObject

/**
 * 1.53.0 — Aram's live screenshots: the Linux terminal window sat
 * static and empty while Crow worked («بس شاشة لينكس ثابتة»), then
 * the window switched to an empty DuckDuckGo page («يقرأ» /
 * «الغراب يتأكد») with no real work visible.
 *
 * Roots, confirmed in code:
 *  1. crow143AppForTool maps code/file/build/GitHub-API tools to the
 *     "terminal" surface, but only linux_shell / terminal ever wrote
 *     into LiveWork.terminal — so the window opened on a blank,
 *     frozen terminal for every other kind of work.
 *  2. Fast commands never streamed: output was read only after the
 *     process ended and never pushed to the live terminal, and the
 *     plain terminal tool never streamed at all.
 *  3. DesktopBrowser auto-opened the DuckDuckGo home page whenever
 *     the browser was blank, and GitHub-API tools switched the
 *     window to the browser before any real page existed — an empty
 *     search page presented as if it were work.
 *
 * Fix, general principle: the live window shows only the actual
 * live work surface. Every tool that opens the terminal writes its
 * real command/activity line before it runs and its real result
 * after; shell output streams moment by moment; a blank browser
 * shows the live activity feed, never an empty page; and no
 * surface switch happens without real visible work behind it.
 */

/** Tools that write their own real command line into the terminal
 *  (CrowLinux / Computer.terminal) — no synthetic line for them. */
fun crow153WritesOwnCommand(name: String): Boolean =
    name.lowercase() in setOf("terminal", "linux_shell")

/** The live terminal line for a tool about to run, or "" when the
 *  tool writes its own command / does not belong on the terminal.
 *  Pure/testable; secrets redacted. */
fun crow153TerminalLine(name: String, args: JSONObject): String {
    if (crow143AppForTool(name) != "terminal") return ""
    if (crow153WritesOwnCommand(name)) return ""
    val detail = crow143LiveDetail(name, args)
    val head = if (detail.isNotBlank()) "$ $detail" else "$ $name"
    // Code being written is the actual work — show its first lines
    // live in the terminal, not an empty screen.
    val code = listOf("code", "content").firstNotNullOfOrNull {
        args.optString(it).takeIf { c -> c.isNotBlank() } }
    if (code == null) return head
    val preview = redactSecrets(code).lineSequence()
        .take(8).joinToString("\n")
    return head + "\n" + preview
}

/** The live result line appended after a terminal-surface tool
 *  finishes: real outcome, redacted, bounded. Pure. */
fun crow153ResultLine(name: String, result: String): String {
    if (crow143AppForTool(name) != "terminal") return ""
    val body = redactSecrets(result).trim()
    if (body.isBlank()) return "✓ $name"
    return "✓ $name\n" + body.lineSequence().take(12)
        .joinToString("\n").take(1200)
}

/** What the terminal window displays: real terminal content when
 *  there is any; while Crow is working and nothing has reached the
 *  terminal yet, the live activity feed (never a static blank);
 *  the idle hint only when truly idle. Pure. */
fun crow153FeedText(terminal: String, working: Boolean,
                    title: String, stepTitles: List<String>): String {
    if (terminal.isNotBlank()) return terminal
    if (!working)
        return "أوامر لينكس حقيقية داخل بيئة الغراب (روت وهمي داخلها فقط)."
    val sb = StringBuilder()
    sb.append("$ ").append(title.ifBlank { "الغراب يعمل الآن…" })
    stepTitles.takeLast(6).forEach { sb.append("\n• ").append(it) }
    return sb.toString()
}

/** A browser page counts as real visible work only when a real
 *  page (not blank, not a bare search-engine home page) is loaded
 *  or loading. Pure. */
fun crow153RealPage(url: String, loading: Boolean): Boolean {
    val u = url.trim().lowercase()
    if (u.isBlank() || u == "about:blank") return false
    // Aram's order: DuckDuckGo never appears in the live window,
    // ever — the window shows Linux, the computer and the sites
    // he actually enters only.
    if (u.contains("duckduckgo.com")) return false
    val bareHome = listOf(
        "https://duckduckgo.com", "https://duckduckgo.com/",
        "https://www.google.com", "https://www.google.com/",
        "https://www.bing.com", "https://www.bing.com/")
    if (u in bareHome && !loading) return false
    return true
}

/** GitHub-API tools do their real work over the API, not in the
 *  browser — showing the browser for them displayed whatever stale
 *  or empty page was there. They belong on the live terminal feed;
 *  an actual browser navigation still switches surfaces by itself
 *  when a real page starts loading. Pure. */
fun crow153IsGithubApiTool(name: String): Boolean {
    val n = name.lowercase()
    return n.startsWith("github_") || n == "github"
}
