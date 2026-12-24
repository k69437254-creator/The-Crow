package com.thecrow.app

import org.json.JSONObject

/**
 * 1.57.0 — Aram's arrows on his two screenshots:
 *  1. The white transparent bar at the bottom of the terminal
 *     window (the manual command field) must never show while
 *     Crow works / in the chat popup — see CrowDesktop.
 *  2. The strip under the window («كتابة كود») is a fixed generic
 *     phrase. It must change continuously with what Crow is
 *     actually doing moment by moment and say specifically what
 *     he is making / fixing / executing.
 *  3. Progress messages were bidi-mangled raw text claiming a
 *     problem on success («واجهتني مشكلة بـlinux_shell: exit=0…»).
 *     Root: failure was detected by scanning the whole result body
 *     for words like "error", and the raw first line was pasted
 *     into an Arabic sentence. Fixed by class: structured outcome
 *     first (exit code / HTTP status), human specific wording,
 *     Latin fragments bidi-isolated, never raw tool text.
 * Pure/testable; secrets never enter a label or progress line.
 */

/** Wrap Latin/digit runs in bidi isolates so an Arabic sentence
 *  never renders mangled («0]=fake root uid»). Pure. */
fun crow157Isolate(text: String): String =
    Regex("[A-Za-z][A-Za-z0-9._\\-/]*").replace(text) {
        "\u2066" + it.value + "\u2069"
    }

private fun crow157Clean(s: String, max: Int = 64): String {
    val t = redactSecrets(s).replace(Regex("\\s+"), " ").trim()
    return if (t.length <= max) t else t.take(max - 1).trim() + "…"
}

private fun crow157Base(path: String): String =
    path.trim().trimEnd('/').substringAfterLast('/').ifBlank { path.trim() }

/** Specific Arabic task from a shell command — what he is actually
 *  making/fixing/executing, not «كتابة كود». Pure. */
fun crow157CommandTask(command: String): String {
    val c = command.replace(Regex("\\s+"), " ").trim()
    val low = c.lowercase()
    fun has(vararg w: String) = w.any { low.contains(it) }
    // which/where checks: «يتحقق من وجود Flutter بلينكس»
    Regex("""which\s+([a-z0-9._\-]+)""").find(low)?.let {
        val tool = it.groupValues[1]
            .replaceFirstChar { ch -> ch.uppercase() }
        return "يتحقق من وجود $tool بلينكس"
    }
    if (has("wget ", "curl ") && has("http")) {
        val file = Regex("""-o\s+([^\s]+)""").find(low)
            ?.groupValues?.get(1)
            ?: Regex("""https?://[^\s]+""").find(low)?.value
                ?.substringAfterLast('/')
        val what = when {
            low.contains("flutter") -> "Flutter"
            !file.isNullOrBlank() -> crow157Base(file)
            else -> "ملف"
        }
        return "ينزّل $what بلينكس"
    }
    if (has("tar -x", "tar xf", "unzip ")) {
        val file = Regex("""(?:tar\s+-\w+\s+|unzip\s+)([^\s]+)""")
            .find(low)?.groupValues?.get(1).orEmpty()
        val what = when {
            low.contains("flutter") -> "Flutter"
            file.isNotBlank() -> crow157Base(file)
            else -> "الأرشيف"
        }
        return "يفك ضغط $what بلينكس"
    }
    Regex("""(?:apk add|apt(?:-get)? install|pip install|npm install -g)\s+([a-z0-9._\- ]+)""")
        .find(low)?.let {
            val pkgs = it.groupValues[1].trim()
                .split(" ").filter { p -> !p.startsWith("-") }
                .take(3).joinToString(" و")
            if (pkgs.isNotBlank()) return "يثبّت $pkgs بلينكس"
        }
    if (has("gradlew", "gradle ") &&
        has("assemble", "build", "test"))
        return if (has("test")) "يختبر بناء التطبيق بـGradle"
        else "يبني التطبيق بـGradle"
    if (has("flutter build", "flutter run"))
        return "يبني التطبيق بـFlutter"
    if (has("git clone")) return "يستنسخ مستودعاً بلينكس"
    if (has("git push")) return "يرفع تغييراته إلى GitHub"
    if (has("git commit")) return "يحفظ تغييراته بكوميت"
    if (has("git status", "git diff", "git log"))
        return "يفحص حالة المستودع"
    Regex("""^(?:cd\s+[^\s]+\s*&&\s*)?(ls|cat|grep|find|head|tail)\s+([^\s|;&]+)""")
        .find(low)?.let {
            val verb = if (it.groupValues[1] == "ls") "يستعرض"
                else "يقرأ"
            return "$verb ${crow157Base(it.groupValues[2])} بلينكس"
        }
    if (has("python", "node ", "java ", "kotlin", "./"))
        return "يشغّل سكربتاً بلينكس"
    if (has("mkdir", "touch ", "echo ") && has(">"))
        return "ينشئ ملفات المشروع بلينكس"
    if (has("rm ", "mv ", "cp ", "chmod"))
        return "يرتّب ملفات المشروع بلينكس"
    // Fallback: the command's own first words, specific not generic.
    val head = c.split("&&", ";", "|").first().trim()
    return "ينفّذ بلينكس: " + crow157Clean(head, 44)
}

/** Specific current task for any tool, from its real arguments.
 *  Changes with every tool call — never a fixed generic phrase.
 *  Pure. */
fun crow157SpecificTask(name: String, args: JSONObject): String {
    val n = name.lowercase()
    fun a(vararg keys: String) = keys.firstNotNullOfOrNull {
        args.optString(it).takeIf { v -> v.isNotBlank() }
    }.orEmpty()
    val cmd = a("command", "cmd")
    if (cmd.isNotBlank() && n in setOf("terminal", "linux_shell",
            "linux_toolkit", "run_code", "download_and_run"))
        return crow157CommandTask(cmd)
    return when {
        n in setOf("model_conversation", "consult_model") -> {
            val model = a("model", "target", "site").ifBlank { "نموذج آخر" }
            val goal = a("goal", "problem", "topic")
            if (goal.isNotBlank())
                "يراسل $model عن ${crow157Clean(goal, 40)}"
            else "يراسل $model"
        }
        n == "social_conversation" ->
            "يراسل ${a("target", "platform").ifBlank { "شخصاً" }}"
        n in setOf("create_file", "computer_write", "computer_edit",
            "github_create_or_update_file") -> {
            val f = crow157Base(a("path", "name", "file", "filename"))
            if (f.isNotBlank()) "يكتب ملف $f" else "يكتب كود المشروع"
        }
        n == "github_push_one_commit" -> {
            val repo = a("repo", "repository")
            if (repo.isNotBlank()) "يرفع المشروع إلى مستودع $repo"
            else "يرفع المشروع إلى GitHub"
        }
        n.startsWith("github_") -> {
            val repo = a("repo", "repository")
            when {
                n.contains("build") || n.contains("actions") ->
                    "يفحص بناء ${repo.ifBlank { "المستودع" }} على GitHub"
                n.contains("create") && repo.isNotBlank() ->
                    "ينشئ مستودع $repo على GitHub"
                repo.isNotBlank() -> "يشتغل على مستودع $repo"
                else -> "يشتغل على GitHub"
            }
        }
        n.contains("build") -> {
            val app = a("name", "app_name", "goal")
            if (app.isNotBlank()) "يبني تطبيق ${crow157Clean(app, 36)}"
            else "يبني التطبيق ويراقب بنائه"
        }
        n in setOf("run_python", "run_code", "run_js", "run_js_v8",
            "js_engine") -> "يشغّل كوداً ويتحقق من نتيجته"
        n.contains("search") -> {
            val q = a("query", "q")
            if (q.isNotBlank()) "يبحث عن ${crow157Clean(q, 44)}"
            else "يبحث بالإنترنت"
        }
        n.startsWith("browser_") || n.startsWith("real_") ||
            n == "full_browser" -> {
            val url = a("url")
            val host = url.substringAfter("://").substringBefore("/")
            when {
                n.contains("submit") || n.contains("send") ->
                    "يرسل الرسالة بالمتصفح"
                n.contains("type") || n.contains("input") ->
                    "يكتب بالمتصفح"
                host.isNotBlank() -> "يتصفح موقع $host"
                else -> "يشتغل بالمتصفح"
            }
        }
        n.contains("login") || n.contains("account") ->
            "يسجّل الدخول لحسابه"
        n.contains("download") -> "ينزّل ملفاً ويتحقق منه"
        n.contains("analyze") || n.contains("analyse") ->
            "يحلّل ${crow157Base(a("path", "name")).ifBlank { "الملف" }}"
        else -> {
            val goal = a("goal", "problem", "query", "name", "path")
            if (goal.isNotBlank())
                "يشتغل على ${crow157Clean(goal, 48)}"
            else crow146TaskName(name, args)
        }
    }
}

/** Lower strip label: continuously specific, bidi-safe. Pure. */
fun crow157LiveLabel(name: String, args: JSONObject): String {
    if (crow143AppForTool(name) == null) return ""
    return crow157Isolate(
        "الغراب يستعمل الكمبيوتر (${crow157SpecificTask(name, args)})")
}

/** Structured outcome: exit code / HTTP status decide first; a
 *  success is never reported as a problem because the body
 *  mentions "error" somewhere. Pure. */
fun crow157Failed(result: String): Boolean {
    val body = result.trim()
    Regex("""exit[=\s]+(-?\d+)""").find(body)?.let {
        return it.groupValues[1].toInt() != 0
    }
    Regex("""HTTP[/ ]\s*(\d{3})""").find(body)?.let {
        return it.groupValues[1].toInt() >= 400
    }
    val head = body.lineSequence().take(2).joinToString(" ")
        .lowercase()
    if (listOf("✓", "نجح", "downloaded", "extracted", "build ok",
            "تم بنجاح", "كُتب", "حُفظ").any { head.contains(it) })
        return false
    return listOf("تعذّر", "تعذر", "فشل", "failed", "exception",
        "خطأ:", "error:", "لم ينجح", "رفض آرام")
        .any { head.contains(it) }
}

private val CROW157_PAST = mapOf(
    "يتحقق" to "تحققت", "ينزّل" to "نزّلت", "يفك" to "فككت ضغط",
    "يثبّت" to "ثبّت", "يكتب" to "كتبت", "يبني" to "بنيت",
    "يرفع" to "رفعت", "يفحص" to "فحصت", "يراسل" to "راسلت",
    "يبحث" to "بحثت", "ينفّذ" to "نفّذت", "يصلح" to "صلّحت",
    "يقرأ" to "قرأت", "يفتح" to "فتحت", "يشغّل" to "شغّلت",
    "يحلّل" to "حلّلت", "يستعرض" to "استعرضت", "ينشئ" to "أنشأت",
    "يستنسخ" to "استنسخت", "يحفظ" to "حفظت", "يرتّب" to "رتّبت",
    "يختبر" to "اختبرت", "يتصفح" to "تصفحت", "يرسل" to "أرسلت",
    "يشتغل" to "اشتغلت", "يسجّل" to "سجّلت")

/** Present-tense specific task -> past-tense accomplished line. */
fun crow157DonePhrase(task: String): String {
    val first = task.substringBefore(" ")
    val past = CROW157_PAST[first] ?: return task
    val rest = task.removePrefix(first).trim()
    // «يفك ضغط Flutter» -> «فككت ضغط Flutter» (no doubled ضغط).
    val cleaned = if (past.endsWith("ضغط") &&
        rest.startsWith("ضغط ")) rest.removePrefix("ضغط ").trim()
        else rest
    return if (cleaned.isBlank()) past else "$past $cleaned"
}

/** Meaningful outcome note from a result, human words only —
 *  never a raw line. Pure. */
fun crow157OutcomeNote(result: String): String {
    val body = result.uppercase()
    return when {
        body.contains("NO_FLUTTER") -> "Flutter مو موجود بلينكس بعد"
        body.contains("NO_DART") -> "Dart مو موجود بلينكس بعد"
        body.contains("DOWNLOADED") -> "اكتمل التنزيل"
        body.contains("EXTRACTED") -> "انفك الضغط بنجاح"
        body.contains("BUILD OK") ||
            body.contains("BUILD SUCCESSFUL") -> "البناء نجح"
        else -> ""
    }
}

/** One honest, human progress line. Pure. */
fun crow157ProgressLine(name: String, args: JSONObject,
                        result: String): String {
    val task = crow157SpecificTask(name, args)
    return if (crow157Failed(result))
        crow157Isolate("واجهتني مشكلة وأنا $task.\n" +
            "راح أعالج سببها وأعيد المحاولة بطريقة ثانية، " +
            "وأكمل المهمة دون ما أوقفها.")
    else {
        val note = crow157OutcomeNote(result)
        crow157Isolate("كملت: ${crow157DonePhrase(task)}" +
            if (note.isNotBlank()) " — $note" else "")
    }
}

/** Aggregate one round into ONE human progress message. Pure. */
fun crow157RoundMessage(
    triples: List<Triple<String, JSONObject, String>>): String {
    if (triples.isEmpty()) return ""
    val lines = triples.map {
        crow157ProgressLine(it.first, it.second, it.third)
    }.distinct().filter {
        // 1.60: generic filler is not progress — silence instead.
        it.contains("واجهتني مشكلة") ||
            crow160ProgressWorthSending(it) }
    if (lines.isEmpty()) return ""
    return "✅ تقدّم الشغل يا آرام:\n" + lines.joinToString("\n")
}
