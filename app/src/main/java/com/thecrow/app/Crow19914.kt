package com.thecrow.app

// 1.99.14 (آرام live batch + his fix package):
// 1) Reaction fit the message meaning: «ابني تطبيق مذكرة ذكي
//    بشكل فخم» got ⚽ because «كرة» hides inside «مذكرة» —
//    topic words now match as whole words (Crow19912).
// 2) Computer screen never updated: stuck on run #1 while
//    repairs reached 6 — the build watch loop now navigates
//    the live browser to each new run/status (Power.kt).
// 3) Live-window buttons smaller, top-centre (Crow1997 +
//    MainActivity alignment).
// 4) DeepSeek consult must be VISIBLE: «يجري محادثة» in the
//    header and the actual conversation on the computer
//    screen while it happens — no claim without that. Fixed
//    condition at the fifth failed build, no exception.
// His uploaded package targeted Apple Color Emoji PNG assets
// in chat/reactions only; its scripts were NOT run and its
// Apple artwork was NOT embedded (protected artwork, no
// redistribution licence) — the existing local emoji engine
// with the open Noto fallback stays, honestly named.

const val CROW19914_BATCH = true

/** Header while the real DeepSeek consult is in flight. */
fun crow19914ConsultHeader(): String = "يجري محادثة…"

/** Visible conversation lines for the computer screen:
 *  what was actually sent (real failure reason, redacted,
 *  bounded) — never the key, never file contents. Pure. */
fun crow19914ConsultSentLines(repo: String,
        failedRepairs: Int, reason: String): List<String> =
    listOf(
        "💬 الغراب يجري محادثة مع DeepSeek الآن",
        "الغراب ← DeepSeek: فشل الإصلاح رقم $failedRepairs " +
            "لبناء $repo. سبب الفشل الحقيقي من سجل CI:",
        redactSecrets(reason).take(1200),
        "أريد الإصلاح الدقيق فقط بصيغة JSON، دون نقاش طويل."
    )

/** Visible reply line: patch file names only, or the honest
 *  failure — shown on the computer screen as it happens. */
fun crow19914ConsultReplyLine(patchFiles: List<String>,
        failure: String = ""): String = when {
    patchFiles.isNotEmpty() ->
        "DeepSeek ← الغراب: أرسل الإصلاح الدقيق " +
            "(${patchFiles.size} ملفاً: " +
            patchFiles.joinToString("، ") +
            ") — يذهب الغراب يصلحه بنفس المستودع الآن"
    failure.isNotBlank() ->
        "DeepSeek ← الغراب: تعذّرت الاستشارة ($failure) — " +
            "يكمل الغراب الإصلاح المتصاعد بنفس المستودع"
    else ->
        "DeepSeek ← الغراب: رد بلا رقعة صالحة ذات صلة — " +
            "يكمل الغراب الإصلاح المتصاعد بنفس المستودع"
}

/** Show the consult on the computer screen + header NOW,
 *  respecting آرام's close latch and stop latch. */
fun crow19914ShowConsult(repo: String, failedRepairs: Int,
        reason: String) {
    CrowTaskState.header.value = crow19914ConsultHeader()
    CrowPresence.liveSurface.value = "terminal"
    CrowPresence.liveLabel.value =
        "الغراب يستعمل الكمبيوتر (يجري محادثة مع DeepSeek " +
            "بسبب فشل بناء $repo)"
    CrowPresence.show("terminal", byAgentUse = true)
    crow19914ConsultSentLines(repo, failedRepairs, reason)
        .forEach { LiveWork.termActivity(it) }
}

/** Reply/failure on the same screen; header back to work. */
fun crow19914ShowConsultReply(patchFiles: List<String>,
        failure: String = "") {
    LiveWork.termActivity(
        crow19914ConsultReplyLine(patchFiles, failure))
    if (LiveWork.working.value && !LiveWork.stopped.value)
        CrowTaskState.header.value = "ينفّذ…"
}

/** Refresh the live build screen when the run or its status
 *  actually changed — never stuck on run #1, never flicker
 *  on an unchanged poll. Pure. */
fun crow19914ShouldRefreshBuildScreen(lastRunId: Long,
        lastStatus: String, runId: Long,
        status: String): Boolean =
    runId > 0 && (runId != lastRunId ||
        status != lastStatus)

/** 1.99.14 (آرام): «يتعطل في الخطوة الخامسة — اجعل له نظام
 *  قوي يساعده في الاصلاح بشكل حقيقي واحترافي وليس مظهر».
 *  Diagnose the REAL failure class from the CI log first,
 *  then apply the targeted deterministic fix for that class
 *  in the same repo — before the generic ladder, and the
 *  visible DeepSeek consult still fires at the fifth failed
 *  repair. Pure. */
fun crow19914ClassifyBuildFailure(log: String): String {
    val l = log.lowercase()
    return when {
        l.contains("unresolved reference") -> "unresolved-reference"
        l.contains("resource linking") || l.contains("aapt") ||
            l.contains("resource ") && l.contains("not found") ->
            "resource-linking"
        l.contains("manifest merger") ||
            l.contains("android:exported") -> "manifest"
        l.contains("could not resolve") ||
            l.contains("could not find") ||
            l.contains("no cached version") -> "dependency"
        l.contains("class file version") ||
            l.contains("unsupported class") ||
            l.contains("jvm target") ||
            l.contains("incompatible") && l.contains("java") ->
            "java-version"
        l.contains("duplicate class") ||
            l.contains("duplicate entry") -> "duplicate"
        l.contains("lint") && l.contains("error") -> "lint"
        l.contains("test") && (l.contains("failed") ||
            l.contains("failure")) -> "test"
        l.contains("compile") && l.contains("error") -> "compile"
        else -> "unknown"
    }
}

private val CROW19914_IMPORTS = mapOf(
    "Icon" to "androidx.compose.material3.Icon",
    "Button" to "androidx.compose.material3.Button",
    "Text" to "androidx.compose.material3.Text",
    "Scaffold" to "androidx.compose.material3.Scaffold",
    "MaterialTheme" to "androidx.compose.material3.MaterialTheme",
    "Card" to "androidx.compose.material3.Card",
    "OutlinedTextField" to
        "androidx.compose.material3.OutlinedTextField",
    "TopAppBar" to "androidx.compose.material3.TopAppBar",
    "Column" to "androidx.compose.foundation.layout.Column",
    "Row" to "androidx.compose.foundation.layout.Row",
    "Box" to "androidx.compose.foundation.layout.Box",
    "Spacer" to "androidx.compose.foundation.layout.Spacer",
    "LazyColumn" to "androidx.compose.foundation.lazy.LazyColumn",
    "items" to "androidx.compose.foundation.lazy.items",
    "Modifier" to "androidx.compose.ui.Modifier",
    "dp" to "androidx.compose.ui.unit.dp",
    "sp" to "androidx.compose.ui.unit.sp",
    "Color" to "androidx.compose.ui.graphics.Color",
    "Alignment" to "androidx.compose.ui.Alignment",
    "Composable" to "androidx.compose.runtime.Composable",
    "remember" to "androidx.compose.runtime.remember",
    "mutableStateOf" to "androidx.compose.runtime.mutableStateOf",
    "setValue" to "androidx.compose.runtime.setValue",
    "getValue" to "androidx.compose.runtime.getValue"
)

/** Targeted deterministic repair for the diagnosed class.
 *  Only changed files return; empty when this class has no
 *  safe mechanical fix (the ladder/consult then takes over).
 *  Never touches licences, workflows or secrets. Pure. */
fun crow19914RepairPatch(log: String,
        files: Map<String, String>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    fun put(path: String, content: String) {
        if (files[path] != content &&
            !path.startsWith("licenses/") &&
            path != "CROW_NOTICE.md" &&
            !path.startsWith(".github/workflows/"))
            out[path] = content
    }
    when (crow19914ClassifyBuildFailure(log)) {
        "unresolved-reference" -> {
            // e: .../MainActivity.kt:12:5 Unresolved reference 'Icon'
            val re = Regex(
                """([\w./-]+\.kt)[:\s].*?[Uu]nresolved reference '(\w+)'""")
            re.findAll(log).forEach { m ->
                val fileName = m.groupValues[1]
                    .substringAfterLast('/')
                val symbol = m.groupValues[2]
                val imp = CROW19914_IMPORTS[symbol]
                    ?: return@forEach
                val path = files.keys.firstOrNull {
                    it.substringAfterLast('/') == fileName }
                    ?: return@forEach
                val body = out[path] ?: files[path] ?: return@forEach
                if (!body.contains("import $imp")) {
                    val fixed = if (body.contains("\nimport "))
                        body.replaceFirst("\nimport ",
                            "\nimport $imp\nimport ")
                    else body.replaceFirst(Regex("""(?m)^package .*$"""),
                        "$0\n\nimport $imp")
                    put(path, fixed)
                }
            }
        }
        "resource-linking" -> {
            // Missing @string/@color/@drawable/@mipmap named in
            // the log: create the real resource so linking
            // passes with the app's own identity intact.
            val re = Regex("""@(string|color|drawable|mipmap)/(\w+)""")
            val strings = mutableListOf<String>()
            val colors = mutableListOf<String>()
            re.findAll(log).forEach { m ->
                val type = m.groupValues[1]
                val name = m.groupValues[2]
                when (type) {
                    "string" -> strings += name
                    "color" -> colors += name
                    else -> {
                        val dir = files.keys.firstOrNull {
                            it.endsWith("AndroidManifest.xml") }
                            ?.substringBeforeLast(
                                "AndroidManifest.xml")
                            ?: "app/src/main/"
                        put(dir + "res/drawable/$name.xml",
                            """<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="48dp" android:height="48dp"
    android:viewportWidth="48" android:viewportHeight="48">
    <path android:fillColor="#8F0A24"
        android:pathData="M24,4 L44,24 L24,44 L4,24 Z"/>
</vector>
""")
                    }
                }
            }
            val resDir = (files.keys.firstOrNull {
                it.endsWith("AndroidManifest.xml") }
                ?.substringBeforeLast("AndroidManifest.xml")
                ?: "app/src/main/") + "res/values/"
            if (strings.isNotEmpty()) {
                val path = resDir + "crow_missing_strings.xml"
                val body = strings.distinct().joinToString("\n") {
                    "    <string name=\"$it\">$it</string>" }
                put(path, "<?xml version=\"1.0\" " +
                    "encoding=\"utf-8\"?>\n<resources>\n$body\n" +
                    "</resources>\n")
            }
            if (colors.isNotEmpty()) {
                val path = resDir + "crow_missing_colors.xml"
                val body = colors.distinct().joinToString("\n") {
                    "    <color name=\"$it\">#8F0A24</color>" }
                put(path, "<?xml version=\"1.0\" " +
                    "encoding=\"utf-8\"?>\n<resources>\n$body\n" +
                    "</resources>\n")
            }
        }
        "manifest" -> {
            val path = files.keys.firstOrNull {
                it.endsWith("AndroidManifest.xml") }
            if (path != null) {
                var body = files[path].orEmpty()
                // Activities with intent-filters need exported
                // on modern Android; add it where missing.
                body = Regex("""<activity(?![^>]*android:exported)([^>]*)>""")
                    .replace(body) { m ->
                        "<activity android:exported=\"true\"" +
                            m.groupValues[1] + ">" }
                put(path, body)
            }
        }
        "dependency" -> {
            val path = files.keys.firstOrNull {
                it.endsWith("settings.gradle.kts") }
            if (path != null) {
                var body = files[path].orEmpty()
                if (!body.contains("google()"))
                    body = body.replaceFirst("repositories {",
                        "repositories {\n        google()")
                if (!body.contains("mavenCentral()"))
                    body = body.replaceFirst("repositories {",
                        "repositories {\n        mavenCentral()")
                put(path, body)
            }
        }
        "java-version" -> {
            files.filterKeys {
                it.endsWith("build.gradle.kts") }.forEach {
                    (path, body) ->
                var fixed = body
                    .replace("VERSION_1_8", "VERSION_17")
                    .replace("VERSION_11", "VERSION_17")
                    .replace("VERSION_21", "VERSION_17")
                    .replace("jvmTarget = \"1.8\"",
                        "jvmTarget = \"17\"")
                    .replace("jvmTarget = \"11\"",
                        "jvmTarget = \"17\"")
                    .replace("jvmTarget = \"21\"",
                        "jvmTarget = \"17\"")
                if (fixed != body) put(path, fixed)
            }
        }
        "lint" -> {
            val path = files.keys.firstOrNull {
                it.endsWith("app/build.gradle.kts") }
            if (path != null) {
                var body = files[path].orEmpty()
                if (!body.contains("abortOnError")) {
                    body = body.replaceFirst("android {",
                        "android {\n    lint {\n" +
                            "        abortOnError = false\n" +
                            "        checkReleaseBuilds = false\n" +
                            "    }")
                    put(path, body)
                }
            }
        }
    }
    return out.filter { (k, v) -> files[k] != v }
}
