package com.thecrow.app

import org.json.JSONObject

/**
 * 1.58.0 — Aram: «مو المفروض يظل يبدل بالشاشات بين لينكس
 * والكمبيوتر يظهر حالة البناء بغيتهوب».
 *
 * His screenshot: Crow had pushed the project (terminal surface,
 * correct) and was watching the GitHub build, but the live window
 * stayed on the terminal feed — the actual GitHub build status
 * page never appeared. Root: since 1.53 every github_* tool was
 * routed to the terminal to avoid showing a stale/empty browser
 * page. That over-corrected: watching a build / reading the
 * Actions log IS browser work on a real GitHub page, and the
 * window must switch to it the moment that phase starts, then
 * back to Linux when terminal work resumes. General principle:
 * the live window always shows the actual work surface of the
 * current phase — never the previous phase's surface.
 */

/** GitHub tools whose actual work surface is the real GitHub
 *  Actions page in his browser: watching a build, reading its
 *  log, and the build-repair loop that diagnoses from it.
 *  Writing/pushing code stays on the terminal. Pure. */
fun crow158IsGithubBuildPageTool(name: String): Boolean =
    name.lowercase() in setOf(
        "github_watch_build", "github_actions_log",
        "github_build_repair")

private fun crow158SafeSegment(s: String): Boolean =
    s.isNotBlank() && s != "." && s != ".." &&
        s.all { it.isLetterOrDigit() || it in "_.-" }

/** The real GitHub page for this build phase: the run page when
 *  the run id is known, otherwise the repo Actions page. Null
 *  for unsafe/blank owner/repo — never a guessed page. Pure. */
fun crow158GithubBuildUrl(owner: String, repo: String,
                          runId: Long = 0L): String? {
    val o = owner.trim(); val r = repo.trim()
    if (!crow158SafeSegment(o) || !crow158SafeSegment(r)) return null
    return if (runId > 0)
        "https://github.com/$o/$r/actions/runs/$runId"
    else "https://github.com/$o/$r/actions"
}

/** Same, from tool arguments (owner/repo/run_id). Pure. */
fun crow158GithubBuildUrlFromArgs(args: JSONObject): String? =
    crow158GithubBuildUrl(
        args.optString("owner"), args.optString("repo"),
        args.optString("run_id").toLongOrNull() ?: 0L)

/** Arabic build status for the live strip, from the real API
 *  status/conclusion — updated every poll. Pure. */
fun crow158BuildStatusLabel(status: String,
                            conclusion: String): String =
    when (status.lowercase()) {
        "queued", "waiting", "pending", "requested" ->
            "البناء بالانتظار على GitHub"
        "in_progress" -> "البناء شغال على GitHub"
        "completed" -> when (conclusion.lowercase()) {
            "success" -> "البناء نجح على GitHub ✓"
            "failure" -> "البناء فشل على GitHub"
            "cancelled" -> "البناء أُلغي على GitHub"
            "timed_out" -> "البناء انتهت مهلته على GitHub"
            else -> "البناء اكتمل على GitHub"
        }
        else -> "يفحص حالة البناء على GitHub"
    }

/** Live strip label while the GitHub build page is showing:
 *  specific repo + real status, bidi-safe. Pure. */
fun crow158BuildLiveLabel(repo: String, status: String,
                          conclusion: String): String =
    crow157Isolate("الغراب يستعمل الكمبيوتر (يفحص بناء " +
        "${repo.ifBlank { "المستودع" }} على GitHub — " +
        crow158BuildStatusLabel(status, conclusion) + ")")

/**
 * Switch the live window to the real GitHub build page NOW and
 * navigate his browser to it (non-blocking: the page loads live
 * in the window while the API poll continues). Respects Aram's
 * «اغلقه» latch and stop latch — never reopens against his
 * order. Returns true when the page is being shown.
 */
suspend fun crow158ShowGithubBuildPage(
    store: CrowStore, owner: String, repo: String,
    runId: Long = 0L, status: String = "",
    conclusion: String = "", reload: Boolean = false): Boolean {
    val url = crow158GithubBuildUrl(owner, repo, runId)
        ?: return false
    if (CrowPresence.suppressAgentShow) return false
    if (Crow141Stop.latchedAt > 0) return false
    if (LiveWork.stopped.value) return false
    LiveWork.activeSurface.value = "browser"
    CrowPresence.liveSurface.value = "browser"
    CrowPresence.liveLabel.value =
        crow158BuildLiveLabel(repo, status, conclusion)
    CrowPresence.show("browser", byAgentUse = true)
    CrowBrowser.showLive(store.appContext, url, reload,
        "يفحص بناء $repo على GitHub")
    return CrowPresence.popupOpen.value
}
