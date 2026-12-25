package com.thecrow.app

import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

// 1.61 — آرام: «اطلب منه طلب، خلينا نگول تطبيق تحميل من اليوتيوب،
// هو يروح يدور بالمستودعات تطبيقات جاهزة وياخذ ملفاتهن ويرفعن
// بمستودعنا بس يغير على التفاصيل المهمة، مثلا يسويه عربي، يغير
// الايقونة واسم التطبيق وبعض التفاصيل» + «نريده تطبيق جديد بهويتنا
// يعني يختلف عن الاصلي ببعض التفاصيل» + خوفه «خاف يخرب التطبيق».
// General system for ANY app request, never one example:
//  1) Search GitHub for a close, ready, OPEN-SOURCE Android app.
//     License gate is hard: an SPDX open license AND its LICENSE
//     file in the tree, or the candidate is rejected. No closed
//     code, no hiding source/license/attribution ever.
//  2) Pick the most suitable + most recent (relevance, stars,
//     recency, Android language, not archived, sane size).
//  3) Copy its files into OUR repo and make it a new app with OUR
//     identity by SURGICAL edits only: Arabic name/RTL, new icon,
//     new applicationId, new label — working functions, code
//     package, namespace and build system untouched, so the
//     working original is not broken («خاف يخرب»).
//  4) Preflight before push, build, repair ALL causes in one
//     commit until green; if the adapted build still fails, fall
//     back to the untouched original files and build those.
//  5) No suitable open-source project -> the proven pinned
//     template of 1.59, exactly as before.

data class Crow161Candidate(
    val fullName: String, val description: String,
    val language: String, val stars: Int, val forks: Int,
    val pushedAt: String, val licenseSpdx: String,
    val archived: Boolean, val fork: Boolean, val sizeKb: Int,
    val defaultBranch: String, val htmlUrl: String,
    val topics: List<String> = emptyList())

data class Crow161Adapted(
    val candidate: Crow161Candidate,
    val files: Map<String, String>,
    val originalFiles: Map<String, String>,
    val changes: List<String>)

/** Hard license gate: only real open-source SPDX ids pass.
 *  No license / NOASSERTION / proprietary never passes. */
fun crow161LicenseAllowed(spdx: String): Boolean =
    spdx.trim() in setOf(
        "MIT", "Apache-2.0", "BSD-2-Clause", "BSD-3-Clause",
        "MPL-2.0", "GPL-2.0", "GPL-2.0-only", "GPL-2.0-or-later",
        "GPL-3.0", "GPL-3.0-only", "GPL-3.0-or-later",
        "LGPL-2.1", "LGPL-2.1-only", "LGPL-2.1-or-later",
        "LGPL-3.0", "LGPL-3.0-only", "LGPL-3.0-or-later",
        "AGPL-3.0", "AGPL-3.0-only", "AGPL-3.0-or-later",
        "Unlicense", "CC0-1.0", "ISC", "EPL-2.0", "0BSD")

fun crow161Tokens(text: String): List<String> =
    text.lowercase().split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in setOf(
            "android", "app", "application", "the", "for", "with") }
        .distinct()

/** Suitability score; -1 = rejected outright. Pure. */
fun crow161Score(c: Crow161Candidate, keywords: String,
                 currentYear: Int = 2026): Int {
    if (!crow161LicenseAllowed(c.licenseSpdx)) return -1
    if (c.archived) return -1
    if (c.sizeKb > 150_000) return -1
    val lang = c.language.lowercase()
    val androidish = lang in setOf("kotlin", "java", "dart") ||
        c.topics.any { it.contains("android") || it.contains("flutter") } ||
        c.description.lowercase().contains("android")
    if (!androidish) return -1
    val hay = (c.fullName + " " + c.description + " " +
        c.topics.joinToString(" ")).lowercase()
    val tokens = crow161Tokens(keywords)
    if (tokens.isEmpty()) return -1
    val matched = tokens.count { hay.contains(it) }
    // Relevance is mandatory: at least half the request's own
    // keywords must really appear in the project itself.
    if (matched * 2 < tokens.size) return -1
    var score = matched * 40
    // 1.96 (آرام: «يستخدم قوالب من مستودعات فخمة»): luxury
    // ranking — loved, design-led repos outrank bare ones.
    score += crow196LuxuryRepoBonus(c)
    val year = c.pushedAt.take(4).toIntOrNull() ?: 0
    score += when {
        year >= currentYear -> 30
        year == currentYear - 1 -> 22
        year == currentYear - 2 -> 12
        year == currentYear - 3 -> 4
        else -> -25
    }
    if (lang == "kotlin" || lang == "dart") score += 10
    if (c.fork) score -= 15
    return score
}

fun crow161PickBest(candidates: List<Crow161Candidate>,
                    keywords: String): Crow161Candidate? =
    candidates.map { it to crow161Score(it, keywords) }
        .filter { it.second >= 0 }
        .maxByOrNull { it.second }?.first

fun crow161CandidateFromJson(o: JSONObject): Crow161Candidate {
    val topics = mutableListOf<String>()
    o.optJSONArray("topics")?.let { arr ->
        for (i in 0 until arr.length()) topics += arr.optString(i) }
    return Crow161Candidate(
        fullName = o.optString("full_name"),
        description = o.optString("description"),
        language = o.optString("language"),
        stars = o.optInt("stargazers_count"),
        forks = o.optInt("forks_count"),
        pushedAt = o.optString("pushed_at"),
        licenseSpdx = o.optJSONObject("license")
            ?.optString("spdx_id").orEmpty(),
        archived = o.optBoolean("archived"),
        fork = o.optBoolean("fork"),
        sizeKb = o.optInt("size"),
        defaultBranch = o.optString("default_branch", "main"),
        htmlUrl = o.optString("html_url"),
        topics = topics)
}

fun crow161PromptNote(): String =
    "\nقاعدة بناء تطبيق من آرام: عند أي طلب تطبيق ابحث أولاً عن " +
    "تطبيق جاهز قريب مفتوح المصدر برخصة تسمح وخذ ملفاته واجعله " +
    "جديداً بهويتنا (عربي واسم وأيقونة وحزمة جديدة) بتعديلات " +
    "جراحية فقط دون تخريب وظائفه الشغالة، مع بقاء رخصته ومصدره " +
    "ظاهرين. مرّر لأداة build_android_app حقل search_keywords " +
    "بكلمات إنجليزية دقيقة تصف التطبيق (مثل youtube downloader) " +
    "حتى يبحث النظام فعلياً؛ إن لم يوجد مشروع مناسب يبني من " +
    "القالب المثبت. ممنوع كود مغلق أو بلا رخصة وممنوع إخفاء " +
    "المصدر أو الرخصة.\n"

/** Files that must never be copied from upstream: secrets/signing. */
fun crow161ForbiddenPath(path: String): Boolean {
    val p = path.lowercase()
    val name = p.substringAfterLast('/')
    return p.startsWith(".git/") || name.endsWith(".jks") ||
        name.endsWith(".keystore") || name.endsWith(".pem") ||
        name == "google-services.json" || name == "local.properties" ||
        name == ".env" || name.startsWith(".env.") ||
        name == "key.properties" || name == "id_rsa"
}

private fun crow161IsText(bytes: ByteArray): Boolean {
    if (bytes.any { it == 0.toByte() }) return false
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes)); true
    } catch (e: Throwable) { false }
}

/** Extract a GitHub zipball into repo-relative files, bounded.
 *  Binary assets ride as base64: (githubPushOneCommit blobs). */
fun crow161ExtractZipball(data: ByteArray): Map<String, String>? {
    val out = LinkedHashMap<String, String>()
    var total = 0L
    try {
        ZipInputStream(ByteArrayInputStream(data)).use { zin ->
            var entry = zin.nextEntry
            while (entry != null) {
                val raw = entry.name.replace('\\', '/')
                // Strip the single top folder GitHub adds.
                val path = raw.substringAfter('/', "")
                if (!entry.isDirectory && path.isNotBlank() &&
                    !crow161ForbiddenPath(path) &&
                    githubSafePath(path) != null) {
                    val bytes = zin.readBytes()
                    total += bytes.size
                    if (out.size > 900 || total > 32L * 1024 * 1024)
                        return null
                    if (bytes.size <= 3 * 1024 * 1024) {
                        out[path] = if (crow161IsText(bytes))
                            String(bytes, Charsets.UTF_8)
                        else "base64:" + android.util.Base64
                            .encodeToString(bytes,
                                android.util.Base64.NO_WRAP)
                    }
                }
                zin.closeEntry(); entry = zin.nextEntry
            }
        }
    } catch (e: Throwable) { return null }
    return out.ifEmpty { null }
}

/** Re-root at the shallowest real Android/Flutter project dir. */
fun crow161Reroot(files: Map<String, String>): Map<String, String>? {
    val markers = files.keys.filter {
        it == "pubspec.yaml" || it.endsWith("/pubspec.yaml") ||
            it == "settings.gradle" || it == "settings.gradle.kts" ||
            it.endsWith("/settings.gradle") ||
            it.endsWith("/settings.gradle.kts") }
    if (markers.isEmpty()) return null
    val root = markers.minByOrNull { it.count { ch -> ch == '/' } }
        ?.substringBeforeLast('/', "") ?: return null
    val scoped = if (root.isBlank()) files else files.entries
        .filter { it.key.startsWith("$root/") }
        .associate { it.key.removePrefix("$root/") to it.value }
    val isFlutter = scoped.containsKey("pubspec.yaml")
    val hasManifest = scoped.keys.any {
        it.endsWith("AndroidManifest.xml") }
    if (!hasManifest) return null
    if (!isFlutter && scoped.keys.none {
            it.endsWith("build.gradle") ||
                it.endsWith("build.gradle.kts") }) return null
    return scoped
}

fun crow161Slug(text: String, fallback: String): String {
    val s = text.lowercase().replace(Regex("[^a-z0-9]"), "")
    return when {
        s.length >= 3 && s.first().isLetter() -> s.take(24)
        fallback.isNotBlank() -> crow161Slug(fallback, "crowapp")
        else -> "crowapp"
    }
}

private fun crow161XmlEscape(s: String): String = s
    .replace("&", "&amp;").replace("<", "&lt;")
    .replace(">", "&gt;").replace("\"", "&quot;")

/** Surgical identity adaptation. Working code, code package,
 *  namespace and build system are NOT touched. Pure. */
fun crow161Adapt(candidate: Crow161Candidate,
                 rawFiles: Map<String, String>, appName: String,
                 repoName: String): Crow161Adapted? {
    val rooted = crow161Reroot(rawFiles) ?: return null
    // The LICENSE file itself must be in the tree — SPDX metadata
    // alone is not permission we can ship; never hide it.
    val licensePath = rooted.keys.firstOrNull {
        val n = it.substringAfterLast('/').lowercase()
        n == "license" || n.startsWith("license.") ||
            n == "licence" || n.startsWith("licence.") ||
            n == "copying" || n.startsWith("copying.") }
        ?: return null
    val files = LinkedHashMap(rooted)
    val changes = mutableListOf<String>()
    val slug = crow161Slug(repoName,
        candidate.fullName.substringAfter('/') + "crow")
    val newAppId = "com.crowbuilt.$slug"
    val safeName = crow161XmlEscape(appName)

    // 1) applicationId only (install identity). Namespace and code
    //    package stay — changing them breaks R/imports (تخريب).
    files.keys.filter {
        it.endsWith("build.gradle") || it.endsWith("build.gradle.kts")
    }.forEach { path ->
        val before = files[path] ?: return@forEach
        val after = before.replace(
            Regex("""applicationId\s*=?\s*["'][^"']+["']"""),
            "applicationId = \"$newAppId\"")
            .replace(Regex("""applicationId\s+["'][^"']+["']"""),
                "applicationId \"$newAppId\"")
        if (after != before) {
            files[path] = after
            changes += "حزمة جديدة $newAppId في $path" }
    }
    // 2) Arabic app name: values-ar + default app_name string.
    val manifestPath = files.keys.firstOrNull {
        it.endsWith("AndroidManifest.xml") }
    val resPrefix = manifestPath
        ?.substringBeforeLast("AndroidManifest.xml")?.plus("res")
    if (resPrefix != null) {
        files["$resPrefix/values-ar/strings.xml"] =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <string name=\"app_name\">" +
            "$safeName</string>\n</resources>\n"
        changes += "تعريب اسم التطبيق «$appName» (values-ar)"
        val stringsPath = "$resPrefix/values/strings.xml"
        val strings = files[stringsPath]
        if (strings != null && strings.contains("name=\"app_name\"")) {
            files[stringsPath] = strings.replace(
                Regex("""(<string name="app_name"[^>]*>)[^<]*(</string>)"""),
                "$1$safeName$2")
            changes += "اسم التطبيق الافتراضي صار «$appName»"
        }
        // 3) Our icon (adaptive, crow gold on dark) over theirs.
        crow159IconFiles(resPrefix).forEach { (k, v) -> files[k] = v }
        changes += "أيقونة جديدة بهوية عربية فخمة"
    }
    // 4) Manifest: label + icon + RTL, nothing else.
    if (manifestPath != null) {
        var m = files[manifestPath] ?: ""
        val before = m
        m = m.replace(Regex("""android:label="[^"]*""""),
            "android:label=\"@string/app_name\"")
        m = m.replace(Regex("""android:icon="[^"]*""""),
            "android:icon=\"@mipmap/ic_launcher\"")
        m = m.replace(Regex("""android:roundIcon="[^"]*""""),
            "android:roundIcon=\"@mipmap/ic_launcher_round\"")
        if (!m.contains("supportsRtl"))
            m = m.replace("<application",
                "<application android:supportsRtl=\"true\"")
        if (m != before) {
            files[manifestPath] = m
            changes += "المانيفست: اسم وأيقونة جديدان ودعم RTL" }
    }
    // 5) Flutter identity: pubspec name/description only; Dart
    //    package imports of the original stay valid because the
    //    pubspec name is what they import — so only rename when
    //    no lib file imports package:<old>/.
    files["pubspec.yaml"]?.let { pub ->
        val oldName = Regex("""(?m)^name:\s*(\S+)""")
            .find(pub)?.groupValues?.get(1).orEmpty()
        val importsOld = oldName.isNotBlank() && files.any {
            it.key.endsWith(".dart") &&
                it.value.contains("package:$oldName/") }
        var after = pub.replace(
            Regex("""(?m)^description:.*$"""),
            "description: \"$appName — بهوية عربية فخمة، مبني على " +
                "مشروع مفتوح المصدر (${candidate.licenseSpdx})\"")
        if (!importsOld && oldName.isNotBlank()) {
            after = after.replace(Regex("""(?m)^name:\s*\S+"""),
                "name: $slug")
            changes += "اسم حزمة Flutter صار $slug" }
        if (after != pub) files["pubspec.yaml"] = after
    }
    // 6) Build workflow that uploads the APK, if theirs does not.
    val hasApkWorkflow = files.any {
        it.key.contains(".github/workflows/") &&
            it.value.contains("upload-artifact") &&
            it.value.contains("apk", ignoreCase = true) }
    if (!hasApkWorkflow) {
        files[".github/workflows/crow-build.yml"] =
            if (files.containsKey("pubspec.yaml"))
                crow159FlutterWorkflowYaml()
            else crow161KotlinWorkflowYaml()
        changes += "workflow بناء يرفع APK كأرتيفاكت"
    }
    // 7) Attribution, visible forever. License file untouched.
    files["CROW_NOTICE.md"] =
        "# $appName\n\n" +
        "تطبيق بهوية عربية فخمة صُنع لآرام أويال، مبني على " +
        "مشروع مفتوح المصدر:\n\n" +
        "- المصدر الأصلي: ${candidate.htmlUrl}\n" +
        "- الرخصة: ${candidate.licenseSpdx} " +
        "(ملف `$licensePath` كما هو دون تغيير)\n" +
        "- التعديلات: تعريب الاسم ودعم RTL، أيقونة جديدة، " +
        "حزمة تطبيق جديدة ($newAppId)، وworkflow بناء. " +
        "وظائف المشروع الأصلي وكوده كما هي.\n"
    changes += "إشعار مصدر ورخصة ظاهر (CROW_NOTICE.md)"
    return Crow161Adapted(candidate, files, rooted, changes)
}

fun crow161KotlinWorkflowYaml(): String = """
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
          - name: Build debug APK
            run: |
              if [ -f gradlew ]; then chmod +x gradlew && ./gradlew assembleDebug --stacktrace; else gradle assembleDebug --stacktrace; fi
          - uses: actions/upload-artifact@v4
            with:
              name: crow-built-apk
              path: '**/build/outputs/apk/debug/*.apk'
""".trimIndent() + "\n"

/** Search GitHub, pick, download, adapt. Null = no suitable
 *  licensed project (caller falls back to the pinned template).
 *  Tries the best few candidates until one really adapts. */
suspend fun crow161FindAndAdapt(store: CrowStore, feature: String,
                                appName: String, repoName: String,
                                englishKeywords: String):
        Crow161Adapted? {
    val keywords = englishKeywords.ifBlank {
        crow161Tokens(feature).joinToString(" ") }
    if (keywords.isBlank()) return null
    val token = store.secrets.get("github_token")
    val headers = mutableMapOf(
        "Accept" to "application/vnd.github+json",
        "X-GitHub-Api-Version" to "2022-11-28")
    if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
    val queries = listOf(
        "$keywords android language:Kotlin",
        "$keywords android language:Dart",
        "$keywords android language:Java",
        "$keywords android")
    val found = LinkedHashMap<String, Crow161Candidate>()
    for (q in queries) {
        val enc = java.net.URLEncoder.encode(q, "UTF-8")
        val (code, body) = Http.request(
            "https://api.github.com/search/repositories?q=$enc" +
                "&sort=stars&order=desc&per_page=30",
            headers = headers, timeoutMs = 30000)
        if (code != 200) continue
        val items = JSONObject(body).optJSONArray("items") ?: continue
        for (i in 0 until items.length()) {
            val c = crow161CandidateFromJson(items.getJSONObject(i))
            if (c.fullName.isNotBlank()) found[c.fullName] = c
        }
        if (found.size >= 40) break
    }
    val ranked = found.values
        .map { it to crow161Score(it, keywords) }
        .filter { it.second >= 0 }
        .sortedByDescending { it.second }
        .map { it.first }
    if (ranked.isEmpty()) {
        LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
            "لا مشروع مرخّص مناسب لـ«$keywords» — بناء من القالب المثبت",
            "step")
        return null
    }
    for (candidate in ranked.take(4)) {
        LiveWork.log("وجدت تطبيقاً جاهزاً مفتوح المصدر",
            "${candidate.fullName} ★${candidate.stars} " +
                "رخصة ${candidate.licenseSpdx} — أفحص ملفاته",
            "step")
        val (code, data) = Http.bytesAuth(
            "https://api.github.com/repos/${candidate.fullName}" +
                "/zipball/${candidate.defaultBranch}",
            headers, timeoutMs = 180000)
        if (code !in 200..299 || data.size < 1000) continue
        val extracted = crow161ExtractZipball(data) ?: continue
        val adapted = crow161Adapt(candidate, extracted,
            appName, repoName) ?: continue
        LiveWork.log("كيّفت التطبيق بهويتنا",
            adapted.changes.joinToString("؛ "), "step")
        return adapted
    }
    LiveWork.log("بحث تطبيق جاهز مفتوح المصدر",
        "المرشحون المرخّصون لم يكونوا مشاريع أندرويد قابلة للنسخ " +
            "— بناء من القالب المثبت", "step")
    return null
}
