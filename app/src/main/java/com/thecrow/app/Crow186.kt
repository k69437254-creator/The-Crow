package com.thecrow.app

// Crow Agent 1.86.0 — آرام 2026-12-25: «تمام بس لازم تجبره بدون
// ما يتعطل». Root of the Iraq-maps episode: the 1.62 gate only
// BLOCKED the manual write and returned redirect text + a gate
// card, so the model stalled, wrote files itself anyway, and the
// quality gate rejected its empty template — forced in words,
// never forced in execution. Fix, general for every app request:
// the gate itself deterministically RUNS build_android_app (which
// fetches ready open-source first: 10 licensed same-idea repos,
// best base + one ready file per donor unified under our Arabic
// luxurious identity, pre-push compatibility check, build and
// self-repair until green) instead of stopping the task. The
// build tool's own approval card still protects the write; a
// refusal is honored and never bypassed manually. Once per turn,
// so it can never loop or hang the task.

const val CROW186_FORCED_FETCH = true
const val CROW186_DONOR_TARGET = 10
const val CROW186_DONOR_ATTEMPTS = 60

data class Crow186BuildArgs(
    val appName: String, val feature: String,
    val repoName: String, val searchKeywords: String)

/** Derive the build-tool arguments from آرام's own words and the
 *  blocked tool call, so the forced fetch needs nothing from the
 *  model and cannot stall waiting for it. Pure. */
fun crow186BuildArgs(userText: String, recentContext: String,
                     blockedTool: String,
                     argName: String = "",
                     argRepo: String = ""): Crow186BuildArgs {
    val feature = when {
        crow162NewAppScore(userText) > 0 -> userText.trim()
        recentContext.isNotBlank() ->
            (recentContext.trim() + "\n" + userText.trim())
                .takeLast(1200)
        else -> userText.trim()
    }.ifBlank { "تطبيق أندرويد احترافي فخم" }
    val repo = argRepo.trim().ifBlank {
        if (blockedTool == "github_create_repo")
            argName.trim() else ""
    }.ifBlank { crow148RequestedRepoName(feature) }
        .ifBlank { crow148RequestedRepoName(recentContext) }
    val appName = argName.trim()
        .takeIf { it.isNotBlank() && blockedTool !=
            "github_create_repo" }
        ?: repo.takeIf { it.isNotBlank() }
        ?: "Velora Studio"
    val keywords = crow162SuggestKeywords(feature)
        .ifBlank { crow162SuggestKeywords(recentContext) }
    return Crow186BuildArgs(appName, feature, repo, keywords)
}

/** Keyword ladder for the forced fetch: if the first search finds
 *  no suitable licensed base, widen deterministically (drop the
 *  last token, then the head token alone) and search again inside
 *  the same build — never give up to a hand-written template on
 *  the first empty result, and never loop forever. Pure. */
fun crow186KeywordLadder(keywords: String,
                         feature: String): List<String> {
    val out = linkedSetOf<String>()
    val first = keywords.trim().ifBlank {
        crow162SuggestKeywords(feature) }
    if (first.isNotBlank()) out += first
    val tokens = crow161Tokens(first)
    if (tokens.size >= 3)
        out += tokens.dropLast(1).joinToString(" ")
    if (tokens.size >= 2) out += tokens.first()
    val suggested = crow162SuggestKeywords(feature)
    if (suggested.isNotBlank()) out += suggested
    return out.take(3)
}

fun crow186PromptNote(): String =
    "\nإجبار 1.86 من آرام («لازم تجبره بدون ما يتعطل»): بوابة " +
    "البحث الجاهز لا توقفك ولا تنتظر منك شيئاً — إن حاولت " +
    "كتابة ملفات تطبيق جديد بنفسك قبل أداة البناء، النظام " +
    "يشغّل build_android_app بنفسه فوراً بنفس الدور: يجلب 10 " +
    "مستودعات مرخّصة من نفس الفكرة، أفضل أساس وملف جاهز من " +
    "كل مانح موحداً بهويتنا العربية الفخمة، فحص توافق قبل " +
    "الرفع وبناء وإصلاح ذاتي حتى يخضرّ. لا بطاقة بوابة ولا " +
    "توقف وسط المهمة ولا كتابة يدوية بديلة.\n"
