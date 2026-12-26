package com.thecrow.app

// 1.99.28 (آرام): guardian badge number clearly visible,
// green effect truly neural-visual, English names beside
// pictures, conversation fully open full-screen, a new
// luxurious phrase — and the professional guardian fix:
// the crow sends ONLY the compact error + involved files,
// the guardian returns a small correction per error, the
// crow verifies BEFORE pushing that every missing reference
// is now defined; one remaining error = no push, back to
// the guardian in the same round. No 0% promise: nothing
// pushes unverified, no success without evidence.

const val CROW19928_BATCH = true
const val CROW19928_GUARDIAN_PHRASE =
    "في حضرة الراعي تُولد الإصلاحات من رماد الفشل"
const val CROW19928_CROW_NAME = "Crow Agent"
const val CROW19928_GUARDIAN_NAME = "Crow Guardian"

/** Rounds back to the guardian in ONE consult before the
 *  unverified patch is refused whole. Pure. */
fun crow19928MaxVerifyRounds(): Int = 4

data class Crow19928Error(val file: String, val line: Int,
    val symbol: String, val text: String)

/** Compact real errors from the CI log: compiler error
 *  lines only, deduped, bounded — never the giant log. */
fun crow19928CompactErrors(log: String): List<Crow19928Error> {
    val out = LinkedHashMap<String, Crow19928Error>()
    val unresolved = Regex(
        """(?i)unresolved reference[:\s]+['`]([^'`]+)['`]""")
    val fileLine = Regex(
        """([\w./-]+\.(?:kt|kts|java|xml|gradle|dart|yaml|properties))[:(\s](\d+)""")
    for (raw in redactSecrets(log).lines()) {
        val line = raw.trim()
        if (line.isBlank()) continue
        val low = line.lowercase()
        val isError = low.contains("unresolved reference") ||
            low.startsWith("e: ") || low.contains("error:") ||
            low.contains("compilation error") ||
            low.contains("cannot find symbol") ||
            low.contains("does not exist") ||
            low.contains("no such") ||
            low.contains("failed to resolve")
        if (!isError) continue
        if (low.contains("compilation error. see log")) continue
        // 1.99.53: resource errors carry their symbol too
        // (AAPT "resource array/notes not found").
        val symbol = unresolved.find(line)?.groupValues
            ?.get(1)?.trim()?.ifBlank { null }
            ?: Regex("""resource\s+(\w+)/(\w+)\s+not found""")
                .find(line)?.let {
                    it.groupValues[1] + "/" + it.groupValues[2] }
            ?: Regex("""cannot find symbol\s+(\w+)""")
                .find(line)?.groupValues?.get(1)
            ?: ""
        val fl = fileLine.find(line)
        val file = fl?.groupValues?.get(1)?.trimStart('/')
            .orEmpty()
        val ln = fl?.groupValues?.get(2)?.toIntOrNull() ?: 0
        val text = line.take(220)
        val key = "$file|$ln|$symbol|$text"
        if (key !in out) out[key] =
            Crow19928Error(file, ln, symbol, text)
        if (out.size >= 24) break
    }
    return out.values.toList()
}

/** The compact error text sent to the guardian. Pure. */
fun crow19928CompactErrorText(log: String): String {
    val errors = crow19928CompactErrors(log)
    if (errors.isEmpty())
        return crow1993FailureReason(log).take(1200)
    return errors.joinToString("\n") { e ->
        buildString {
            if (e.file.isNotBlank()) append(e.file)
            if (e.line > 0) append(":").append(e.line)
            if (e.symbol.isNotBlank())
                append(" — مرجع ناقص: ").append(e.symbol)
            append(" — ").append(e.text)
        }
    }.take(3000)
}

/** Only the involved files: named in errors, defining or
 *  using a missing symbol, plus build files when the error
 *  is a build-system error. Bounded, redacted. Pure. */
fun crow19928InvolvedFiles(log: String,
        files: Map<String, String>): Map<String, String> {
    val errors = crow19928CompactErrors(log)
    val symbols = errors.map { it.symbol }
        .filter { it.isNotBlank() }.toSet()
    val named = errors.map { it.file }
        .filter { it.isNotBlank() }.toSet()
    val buildError = errors.any {
        it.file.contains("gradle") ||
            it.text.lowercase().contains("gradle") ||
            it.text.lowercase().contains("dependency") }
    val picked = LinkedHashMap<String, String>()
    var budget = 24000
    for ((path, content) in files) {
        if (budget <= 0 || picked.size >= 6) break
        if (content.startsWith("base64:") ||
            path == "CROW_NOTICE.md" ||
            path.startsWith("licenses/")) continue
        val name = path.substringAfterLast('/')
        val involved = named.any { n ->
            path.endsWith(n) || n.endsWith(name) } ||
            symbols.any { s -> content.contains(s) } ||
            (buildError && name in setOf("build.gradle",
                "build.gradle.kts", "settings.gradle",
                "settings.gradle.kts", "gradle.properties",
                "pubspec.yaml"))
        if (!involved) continue
        val body = redactSecrets(content)
            .take(minOf(8000, budget))
        picked[path] = body
        budget -= body.length
    }
    if (picked.isEmpty())
        return crow1993ContextFiles(log, files)
            .entries.take(4).associate { it.key to it.value }
    return picked
}

/** Is [symbol] defined or imported anywhere in [files]?
 *  val/var/fun/class/object/interface/typealias/enum,
 *  import, Android resource (R.array.x / @array/x), or a
 *  same-file local. Pure. */
fun crow19928SymbolDefined(symbol: String,
        files: Map<String, String>): Boolean {
    val s = symbol.trim().substringAfterLast('.')
    if (s.isBlank()) return true
    val esc = Regex.escape(s)
    val def = Regex(
        """(?m)\b(val|var|fun|class|object|interface|typealias|enum\s+class|data\s+class|sealed\s+class)\s+""" +
            esc + """\b""")
    val imp = Regex("""(?m)^\s*import\s+[\w.]*\.""" + esc +
        """\b""")
    val res = Regex("""(R\.\w+\.""" + esc + """\b|@\w+/""" +
        esc + """\b|name\s*=\s*"""" + esc + """")""")
    // 1.99.53: a definition inside a comment/string is not
    // a definition — check code only.
    return files.values.any { rawBody ->
        val body = crow19940CodeOnly(rawBody)
        def.containsMatchIn(body) ||
            imp.containsMatchIn(body) ||
            (symbol.contains('.') &&
                res.containsMatchIn(body)) ||
            body.contains("R.") && res.containsMatchIn(body)
    }
}

/** Errors still unresolved after applying [patch] to
 *  [files]. Empty = every missing reference now defined. */
fun crow19928RemainingErrors(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): List<Crow19928Error> {
    val merged = files + patch
    // 1.99.53: a non-symbol error (type mismatch, overload,
    // AAPT, manifest…) is NOT "gone" by default — it remains
    // unless the patch actually touches its file.
    return crow19928CompactErrors(log).filter { e ->
        if (e.symbol.isNotBlank())
            !crow19928SymbolDefined(e.symbol, merged)
        else e.file.isBlank() || patch.keys.none { path ->
            path.endsWith(e.file) || e.file.endsWith(path) }
    }
}

/** A guardian patch may push ONLY when verified: relevant,
 *  every missing reference defined after it, and preflight
 *  raises no problem on the merged project. Pure. */
fun crow19928PatchVerified(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): Boolean {
    if (patch.isEmpty()) return false
    if (crow19928RemainingErrors(log, files, patch)
            .isNotEmpty()) return false
    return try {
        crow159Preflight(files + patch).problems.isEmpty()
    } catch (e: Throwable) { false }
}

/** Small-correction-per-error guardian prompt: compact
 *  error + involved files only, JSON patch only. Pure. */
fun crow19928GuardianPrompt(appName: String, repo: String,
        failedRepairs: Int, log: String,
        files: Map<String, String>,
        remaining: List<Crow19928Error> = emptyList()): String {
    return buildString {
        append("أنت Crow Guardian: وظيفتك الوحيدة إصلاح ")
        append("فشل بناء تطبيق أندرويد بدقة تامة. عجز ")
        append("Crow Agent بعد ").append(failedRepairs)
        append(" إصلاحات. أجب تصحيحاً صغيراً لكل خطأ فقط، ")
        append("مختصراً، دون نقاش أو شرح.\n")
        append("التطبيق: ").append(appName)
        append(" — المستودع: ").append(repo).append("\n\n")
        append("الأخطاء المختصرة الحقيقية:\n")
        append(crow19935ErrorLinesOnly(log)).append("\n")
        if (remaining.isNotEmpty()) {
            append("\nتصحيحك السابق لم يُتحقق منه: ما يزال ")
            append("ناقصاً ")
            append(remaining.joinToString("، ") {
                it.symbol.ifBlank { it.text } })
            append(". عرّف كل مرجع ناقص فعلاً أو أزله، ")
            append("ولا تعيد ملفاً يرجع بنفس النقص.\n")
        }
        append("\nمقتطفات دقيقة من الملفات المعنية فقط:\n")
        append(crow19935Excerpts(log, files))
        append("\n").append(crow19934EditFormatNote())
        append("\nكل مرجع ناقص يجب أن يصير معرّفاً أو ")
        append("مستورداً في تصحيحك نفسه، والمرجع المؤهل مثل ")
        append("CrowDesign.hero يُعرَّف داخل CrowDesign نفسه؛ ")
        append("سيُتحقق تحققاً صارماً قبل الرفع ولن يُرفع إن ")
        append("بقي خطأ واحد.")
    }
}

/** The crow's visible compact message to the guardian. */
fun crow19928CrowMessage(repo: String, failedRepairs: Int,
        log: String): String =
    "عجزت عن إصلاح بناء $repo بعد $failedRepairs إصلاحات " +
        "فاشلة، وتوقفت عن التخبط. الخطأ المختصر الحقيقي:\n" +
        crow19928CompactErrorText(log) +
        "\nأريد تصحيحاً صغيراً لكل خطأ بصيغة JSON فقط، " +
        "وسأتحقق قبل الرفع أن كل مرجع ناقص صار معرّفاً؛ " +
        "إن بقي خطأ واحد لن أرفع وأرجع إليك بنفس الجولة."

fun crow19928PromptNote(): String =
    "\nقاعدة 1.99.28 الملزمة من آرام: علامة رد الراعي رقم " +
    "واضح فوق رمز الدماغ، والتأثير الأخضر عصبي بصري " +
    "فعلاً أثناء محادثة الراعي، واسما Crow Agent وCrow " +
    "Guardian بالإنجليزي جوار صورتيهما بمحادثتهما " +
    "المفتوحة بالكامل بملء الشاشة. وحل الراعي احترافي: " +
    "ترسل الخطأ المختصر فقط مع الملفات المعنية، يرجع " +
    "تصحيحاً صغيراً لكل خطأ، وتتحقق قبل الرفع أن كل " +
    "مرجع ناقص صار معرّفاً؛ إن بقي خطأ واحد لا ترفع " +
    "وترجع للراعي بنفس الجولة. لا وعد بنسبة خطأ صفر؛ " +
    "المضمون لا رفع إلا بعد تحقق ولا نجاح إلا بدليل. " +
    "مدمج حتمياً.\n"
