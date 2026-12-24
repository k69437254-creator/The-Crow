package com.thecrow.app

// 1.48 acceptance (آرام's live screenshots): he asked for a new repo
// named exactly «Youtubecrowmax» with a professional YouTube downloader;
// the agent created «crow-app-72668» instead, the build failed, and
// instead of fixing it himself he returned asking «تريدني أستمر؟»
// after «نفذ», plus unrelated stop narration. Root fixes on the class:
// exact requested repo name, self-repairing build loop, no continue
// question, no invented stop narration.

/** Exact repository name آرام asked for, or "" when he named none.
 *  «تسوي مستودع جديد اسمه Youtubecrowmax» -> Youtubecrowmax. */
fun crow148RequestedRepoName(text: String): String {
    val patterns = listOf(
        Regex("""(?:مستودع|repo(?:sitory)?)[^A-Za-z0-9_.-]{0,40}?(?:اسمه|اسمها|باسم|named|called|name\s*[:=]?)\s*["«']?([A-Za-z0-9][A-Za-z0-9_.-]{0,99})""",
            RegexOption.IGNORE_CASE),
        Regex("""(?:اسمه|اسمها|باسم)\s*["«']?([A-Za-z0-9][A-Za-z0-9_.-]{0,99})"""),
        Regex("""repo_name\s*[:=]\s*["']?([A-Za-z0-9][A-Za-z0-9_.-]{0,99})""",
            RegexOption.IGNORE_CASE))
    for (p in patterns) {
        val m = p.find(text) ?: continue
        val name = m.groupValues[1].trim('.', '-', '_')
        if (name.isNotBlank() && !name.endsWith(".git")) return name
    }
    return ""
}

/** Asking آرام whether to continue work he already ordered — above all
 *  after a failed build he told the agent to fix — is a review issue
 *  regardless of tool evidence. He answers «نفذ», not permission twice. */
fun crow148AskContinueIssue(text: String, userText: String,
                             toolEvidence: List<String>): String? {
    val asks = listOf("تريدني أستمر", "تريدني استمر", "أستمر؟", "استمر؟",
        "هل أكمل", "هل اكمل", "أكمل؟", "اكمل؟", "تريدني أكمل",
        "تريدني اكمل", "should i continue", "want me to continue")
        .any { text.lowercase().contains(it.lowercase()) }
    if (!asks) return null
    val ordered = listOf("نفذ", "نفّذ", "يلا", "استمر", "كمل", "واصل",
        "اصلح", "أصلح", "ابني", "ابنِ", "اصنع", "سوي", "سوّي", "تسوي")
        .any { userText.contains(it) } ||
        toolEvidence.any { it.contains("failure") || it.contains("فشل") }
    return if (ordered)
        "سألتَ آرام «أستمر؟» وهو أمرك بالتنفيذ/الإصلاح صراحة؛ " +
            "أصلح فشل البناء بنفسك من سجله وكرر حتى يخضرّ ويسلّم " +
            "APK فعلياً دون سؤال استمرار"
    else null
}

/** Stop narration آرام never ordered («أوقفت كل شيء… لا أعيد فتحها إلا
 *  إذا أمرتني بمراسلة نموذج أو شخص») while his actual order was to
 *  build/fix an app. */
fun crow148StopNarrationIssue(text: String, userText: String): String? {
    val stopTalk = listOf("أوقفت كل شيء", "اوقفت كل شيء",
        "لا أعيد فتحها", "لا اعيد فتحها", "إيقاف المحادثة",
        "ايقاف المحادثة", "أوقفت المحادثة", "اوقفت المحادثة")
        .any { text.contains(it) }
    if (!stopTalk) return null
    val userStopped = listOf("توقف", "وقف", "أوقف", "اوقف", "لا تراسل")
        .any { userText.contains(it) }
    return if (!userStopped)
        "رددتَ كلام إيقاف محادثة لم يطلبه آرام ولا علاقة له بطلبه " +
            "الفعلي؛ نفّذ طلبه الحقيقي بدل سرد الإيقاف"
    else null
}

/** Deterministic template repairs from a real CI log. Returns patched
 *  files (only changed entries) or empty when no known class matches —
 *  the caller then keeps diagnosing from the log, never asks آرام. */
fun crow148RepairPatch(log: String,
                       files: Map<String, String>): Map<String, String> {
    val out = linkedMapOf<String, String>()
    val l = log.lowercase()
    // Wrapper jar missing/unfetchable on his network: gradlew died with
    // exit code 1 before any compile. The workflow must not depend on a
    // jar the agent may fail to download/commit — setup-gradle instead.
    if (l.contains("gradle-wrapper.jar") ||
        l.contains("gradlewrappermain") ||
        l.contains("could not find or load main class org.gradle") ||
        (l.contains("process completed with exit code 1") &&
            files[".github/workflows/android.yml"]
                ?.contains("./gradlew") == true)) {
        out[".github/workflows/android.yml"] = crow148WorkflowYaml()
    }
    if (l.contains("unresolved reference: crowdesign") &&
        files.keys.none { it.endsWith("CrowDesign.kt") }) {
        out["app/src/main/java/com/crowbuilt/app/CrowDesign.kt"] =
            crow145DesignTokensKt()
    }
    if (l.contains("uses-sdk:minSdkversion") ||
        l.contains("min sdk version")) {
        files["app/build.gradle.kts"]?.let { g ->
            out["app/build.gradle.kts"] =
                g.replace(Regex("minSdk\\s*=\\s*\\d+"), "minSdk = 26")
        }
    }
    return out.filter { (k, v) -> files[k] != v }
}

/** Build workflow that cannot die on a missing wrapper jar. */
fun crow148WorkflowYaml(): String = """
    name: Android
    on:
      push:
        branches: [main]
      workflow_dispatch:
    jobs:
      build:
        runs-on: ubuntu-latest
        steps:
          - uses: actions/checkout@v4
          - uses: actions/setup-java@v4
            with:
              distribution: temurin
              java-version: '17'
          - uses: gradle/actions/setup-gradle@v4
            with:
              gradle-version: '8.9'
          - name: Build debug APK
            run: gradle :app:assembleDebug --stacktrace
          - uses: actions/upload-artifact@v4
            with:
              name: crow-built-apk
              path: app/build/outputs/apk/debug/app-debug.apk
""".trimIndent() + "\n"
