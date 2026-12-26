package com.thecrow.app

import org.json.JSONObject

// 1.99.35 (آرام live, 22 repairs): line edits arrived, but
// the guardian returned EMPTY edits and the crow resent a
// giant log again and again. Root, in the flow itself:
//  1. The consult ran BEFORE the crow's own deterministic
//     repair, so known missing references waited on a free
//     model that answered {"edits":[]}.
//  2. Empty edits BROKE the verify loop instead of being
//     refused at once with a same-round retry.
//  3. An unverified patch degraded to a CROW_REPAIR.txt
//     rerun marker push — same failure, new run, consult
//     again, forever.
//  4. Prompts carried whole context files / 9k excerpts.
// Final fix, deterministic in code:
//  - The crow defines every missing reference himself FIRST,
//    from its type, and verifies the error vanished before
//    any push. The guardian/DeepSeek are messaged ONLY for
//    the unknown remainder he could not fix himself.
//  - Empty edits are refused immediately; the exact unknown
//    error lines go back in the same round.
//  - Only error lines are sent (bounded), never the giant
//    log, never whole files.
//  - No rerun-marker pushes: an unverified patch is replaced
//    by a verified proven template or the crow's own
//    deterministic repair — code that changes toward the fix.
// No 100% promise: nothing pushes unverified.

const val CROW19935_BATCH = true

/** Why a consult answer carries no usable correction. */
enum class Crow19935AnswerKind {
    OK, EMPTY_EDITS, FULL_REWRITE, NO_JSON, EMPTY_TEXT
}

/** Classify a guardian/DeepSeek answer. Pure. */
fun crow19935AnswerKind(answer: String): Crow19935AnswerKind {
    if (answer.isBlank()) return Crow19935AnswerKind.EMPTY_TEXT
    val start = answer.indexOf('{')
    val end = answer.lastIndexOf('}')
    if (start < 0 || end <= start)
        return Crow19935AnswerKind.NO_JSON
    val root = try {
        JSONObject(answer.substring(start, end + 1))
    } catch (e: Throwable) {
        return Crow19935AnswerKind.NO_JSON
    }
    if (root.has("files"))
        return Crow19935AnswerKind.FULL_REWRITE
    val edits = root.optJSONArray("edits")
        ?: return Crow19935AnswerKind.EMPTY_EDITS
    if (edits.length() == 0)
        return Crow19935AnswerKind.EMPTY_EDITS
    return Crow19935AnswerKind.OK
}

/** Empty edits (and every non-correction) refused at once. */
fun crow19935IsEmptyEdits(answer: String): Boolean =
    crow19935AnswerKind(answer) ==
        Crow19935AnswerKind.EMPTY_EDITS

/** Only the error lines: deduped compiler lines, bounded —
 *  never the giant log. Pure. */
fun crow19935ErrorLinesOnly(log: String): String {
    val errors = crow19928CompactErrors(log)
    if (errors.isNotEmpty())
        return errors.take(12).joinToString("\n") { e ->
            buildString {
                if (e.file.isNotBlank()) append(e.file)
                if (e.line > 0) append(":").append(e.line)
                if (e.symbol.isNotBlank())
                    append(" — مرجع ناقص: ").append(e.symbol)
                append(" — ").append(e.text.take(200))
            }
        }.take(1800)
    val markers = listOf("error", "failed", "exception",
        "unresolved", "e: ", "could not", "what went wrong")
    return redactSecrets(log).lines().map { it.trim() }
        .filter { line ->
            line.isNotBlank() && markers.any {
                line.lowercase().contains(it) } }
        .distinct().takeLast(8)
        .joinToString("\n") { it.take(200) }
        .take(1200)
        .ifBlank { "البناء انتهى بفشل دون سطر خطأ ظاهر." }
}

/** Tiny excerpts: the error line ±2 only, hard budget —
 *  the model edits these lines, never a whole file. Pure. */
fun crow19935Excerpts(log: String,
        files: Map<String, String>): String {
    val errors = crow19928CompactErrors(log)
    val symbols = errors.map { it.symbol }
        .filter { it.isNotBlank() }.toSet()
    val out = StringBuilder()
    var budget = 3500
    for ((path, body) in files) {
        if (budget <= 0) break
        if (body.startsWith("base64:") ||
                path == "CROW_NOTICE.md" ||
                path.startsWith("licenses/")) continue
        val name = path.substringAfterLast('/')
        val named = errors.any { e ->
            e.file.isNotBlank() &&
                (path.endsWith(e.file) ||
                    e.file.endsWith(name)) }
        val lines = body.lines()
        val hits = sortedSetOf<Int>()
        lines.forEachIndexed { idx, line ->
            if (symbols.any { s ->
                    Regex("""\b""" + Regex.escape(
                        s.substringAfterLast('.')) + """\b""")
                        .containsMatchIn(line) })
                hits += idx
        }
        errors.filter { it.line > 0 && named }
            .forEach { hits += (it.line - 1)
                .coerceIn(0, maxOf(0, lines.size - 1)) }
        if (hits.isEmpty()) continue
        out.append("\n--- ").append(path).append(" ---\n")
        val shown = sortedSetOf<Int>()
        hits.take(4).forEach { hit ->
            for (i in maxOf(0, hit - 2)..
                    minOf(lines.size - 1, hit + 2)) {
                if (i in shown || budget <= 0) continue
                shown += i
                val text = redactSecrets(lines[i])
                out.append(text).append("\n")
                budget -= text.length + 1
            }
        }
    }
    return out.toString().ifBlank { "(لا مقتطفات متاحة)\n" }
}

data class Crow19935SelfRepair(
    val patch: Map<String, String>,
    val fixed: List<String>,
    val remaining: List<Crow19928Error>,
    val fullProblems: List<String>,
    /** Verified: error really vanished + full check clean. */
    val verified: Boolean,
    /** Guardian/DeepSeek needed ONLY for this remainder. */
    val needsConsult: Boolean)

/** The crow repairs himself FIRST: define every missing
 *  reference from its type, verify before any push. A
 *  consult is needed only when an unknown remainder or a
 *  full-check problem survives his own repair. Pure. */
fun crow19935SelfRepair(log: String,
        files: Map<String, String>): Crow19935SelfRepair {
    val repair = crow19934AutoRepair(log, files, emptyMap())
    val patch = repair.patch.filter { (k, v) ->
        files[k] != v }
    val full = crow19930FullBuildProblems(files + patch)
    val verified = patch.isNotEmpty() &&
        repair.remaining.isEmpty() && full.isEmpty()
    val needs = !verified &&
        (repair.remaining.isNotEmpty() || full.isNotEmpty() ||
            crow19928CompactErrors(log).isEmpty())
    return Crow19935SelfRepair(patch, repair.fixed,
        repair.remaining, full, verified, needs)
}

/** Consult prompt: error lines only + tiny excerpts + the
 *  unknown remainder. Never the giant log or whole files. */
fun crow19935ConsultPrompt(who: String, appName: String,
        repo: String, failedRepairs: Int, log: String,
        files: Map<String, String>,
        remaining: List<Crow19928Error> = emptyList()):
        String = buildString {
    append("أنت ").append(who)
    append(": وظيفتك الوحيدة إصلاح فشل بناء تطبيق أندرويد ")
    append("بدقة تامة. عالج Crow Agent بنفسه كل مرجع يعرفه؛ ")
    append("المتبقي فقط ما لا يعرفه بعد ").append(failedRepairs)
    append(" إصلاحات. أجب تصحيحاً صغيراً لكل خطأ فقط، ")
    append("مختصراً، دون نقاش أو شرح.\n")
    append("التطبيق: ").append(appName)
    append(" — المستودع: ").append(repo).append("\n\n")
    append("أسطر الخطأ فقط:\n")
    append(crow19935ErrorLinesOnly(log)).append("\n")
    if (remaining.isNotEmpty()) {
        append("\nالمتبقي المجهول الذي لم يستطع الغراب ")
        append("إصلاحه بنفسه: ")
        append(remaining.joinToString("، ") {
            it.symbol.ifBlank { it.text } })
        append(". edits الفارغة مرفوضة فوراً؛ عرّف كل ")
        append("مرجع متبقٍ فعلاً بتصحيح سطر بسطر.\n")
    }
    // 1.99.48 (آرام): the guardian sees the repository —
    // link + involved files COMPLETE + failure reason;
    // private repo = the files themselves complete.
    append(crow19948RepoSection(repo, log, files))
    append("\n").append(crow19934EditFormatNote())
    append("\nedits الفارغة مرفوضة فوراً {\"edits\":[]} ولا ")
    append("تُقبل إجابة بلا تصحيح. سيُتحقق تحققاً صارماً ")
    append("قبل الرفع أن الخطأ اختفى فعلاً؛ إن بقي خطأ ")
    append("واحد لن يُرفع ويرجع إليك بنفس الجولة.")
}

/** The crow's visible message: error lines only. Pure. */
fun crow19935CrowMessage(repo: String, failedRepairs: Int,
        log: String,
        remaining: List<Crow19928Error> = emptyList()):
        String = buildString {
    append("عالجت بنفسي كل مرجع ناقص أعرفه، وبقي ما لا ")
    append("أعرفه في بناء ").append(repo).append(" بعد ")
    append(failedRepairs).append(" إصلاحات فاشلة. ")
    append("أسطر الخطأ فقط:\n")
    append(crow19935ErrorLinesOnly(log))
    append("\nرابط المستودع: ")
    append(crow19948RepoUrl(repo))
    append(" — وأرسلت لك الملفات المعنية كاملة وسبب ")
    append("الفشل، وإذا المستودع خاص فالملفات نفسها ")
    append("كاملة عندك الآن.")
    if (remaining.isNotEmpty()) {
        append("\nالمتبقي المجهول: ")
        append(remaining.joinToString("، ") {
            it.symbol.ifBlank { it.text } })
    }
    append("\nأريد تصحيحاً صغيراً لكل خطأ بصيغة JSON فقط؛ ")
    append("edits الفارغة مرفوضة فوراً، وسأتحقق قبل الرفع ")
    append("أن الخطأ اختفى فعلاً.")
}

fun crow19935PromptNote(): String =
    "\nقاعدة 1.99.35 الملزمة من آرام (إصلاح نهائي): " +
    "edits الفارغة تُرفض فوراً، وتعرّف كل مرجع ناقص " +
    "بنفسك تلقائياً من نوعه دون انتظار الراعي، ولا ترسل " +
    "إلا سطر الخطأ، والراعي وDeepSeek فقط للحالات التي " +
    "لا تعرفها، وفحص قبل الرفع يثبت اختفاء الخطأ. لا " +
    "علامات إعادة تشغيل تُرفع بلا إصلاح. لا وعد 100%؛ " +
    "المضمون لا رفع إلا بعد تحقق. مدمج حتمياً.\n"
