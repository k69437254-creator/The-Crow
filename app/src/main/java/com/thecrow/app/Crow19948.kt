package com.thecrow.app

import org.json.JSONObject
import java.io.File

// 1.99.48 (آرام live): Lumen Notes name fixed, but the
// 'array' error repeated through 7 repairs and the
// guardian repeated the same rejected correction. Roots:
//  1. A plain symbol named like a resource type ('array'
//     the variable) was hijacked by the R.array shortcut:
//     an empty arrays resource was created, verification
//     called it resolved, CI failed identically forever.
//     A name="x" anywhere also registered x under EVERY
//     resource type, so R.array.notes looked defined when
//     only <string name="notes"> existed.
//  2. Rejected corrections lived only inside ONE consult;
//     the next repair's consult forgot them, so the
//     guardian repeated the same wrong correction.
//  3. The guardian could not see the repository: only
//     error lines + tiny excerpts. آرام: send the repo
//     link and the involved files COMPLETE with the
//     failure reason; if the repo is private, send the
//     involved files themselves complete. The guardian
//     answers line edits only, verified before any push.
// No 100% promise: nothing pushes unverified.

const val CROW19948_BATCH = true

/** Repository link the guardian/DeepSeek can open. Pure. */
fun crow19948RepoUrl(repo: String): String =
    if (repo.startsWith("http")) repo
    else "https://github.com/" + repo.trim().trim('/')

/** Plain (non-resource) usage of [symbol]: occurrences
 *  that are not R.<symbol>. / @<symbol>/ references.
 *  'array' the variable is not R.array the resource. */
fun crow19948PlainUsage(symbol: String,
        files: Map<String, String>): Boolean {
    val s = symbol.trim().substringAfterLast('.')
    if (s.isBlank()) return false
    val word = Regex("""\b""" + Regex.escape(s) + """\b""")
    return files.entries.any { (path, body) ->
        if (body.startsWith("base64:") ||
                !(path.endsWith(".kt") ||
                    path.endsWith(".java") ||
                    path.endsWith(".dart"))) false
        else {
            val stripped = body
                .replace(Regex("""R\.""" +
                    Regex.escape(s) + """\.\w+"""), " ")
                .replace(Regex("""@""" +
                    Regex.escape(s) + """/[\w.]+"""), " ")
                .replace(Regex("""(?m)^\s*import\s+[\w.]*\.""" +
                    Regex.escape(s) + """\b.*$"""), " ")
            word.containsMatchIn(stripped)
        }
    }
}

/** Involved files COMPLETE for the guardian/DeepSeek:
 *  error-named files first, then files using a missing
 *  symbol, then manifest/build files. Whole bodies,
 *  secret-redacted, one total budget; anything that does
 *  not fit is named honestly instead of silently cut.
 *  Private repo: these files themselves are the access. */
fun crow19948InvolvedFilesFull(log: String,
        files: Map<String, String>,
        budget: Int = 60000): Pair<Map<String, String>,
        List<String>> {
    val errors = crow19928CompactErrors(log)
    val symbols = errors.map { it.symbol }
        .filter { it.isNotBlank() }.toSet()
    val named = errors.map { it.file }
        .filter { it.isNotBlank() }.toSet()
    fun rank(path: String, body: String): Int {
        val name = path.substringAfterLast('/')
        return when {
            named.any { path.endsWith(it) ||
                it.endsWith(name) } -> 0
            symbols.any { s -> body.contains(
                s.substringAfterLast('.')) } -> 1
            name == "AndroidManifest.xml" -> 2
            name in setOf("build.gradle", "build.gradle.kts",
                "settings.gradle", "settings.gradle.kts",
                "gradle.properties", "pubspec.yaml") -> 3
            else -> 9
        }
    }
    val picked = LinkedHashMap<String, String>()
    val omitted = mutableListOf<String>()
    var left = budget
    files.entries
        .filter { (path, body) ->
            !body.startsWith("base64:") &&
                path != "CROW_NOTICE.md" &&
                !path.startsWith("licenses/") &&
                !path.lowercase().endsWith("local.properties") &&
                !path.lowercase().endsWith("google-services.json") &&
                rank(path, body) < 9 }
        .sortedBy { rank(it.key, it.value) }
        .forEach { (path, body) ->
            val clean = redactSecrets(body)
            if (clean.length <= left) {
                picked[path] = clean
                left -= clean.length
            } else omitted += path
        }
    return picked to omitted
}

/** The guardian sees the repository: link + failure
 *  reason + involved files complete. Pure. */
fun crow19948RepoSection(repo: String, log: String,
        files: Map<String, String>): String {
    val (full, omitted) = crow19948InvolvedFilesFull(log, files)
    return buildString {
        append("\nرابط المستودع: ")
        append(crow19948RepoUrl(repo)).append("\n")
        append("إذا كان المستودع خاصاً فالرابط وحده لا ")
        append("يكفي، لذلك الملفات المعنية كاملة مرفقة ")
        append("هنا نفسها كما هي في المستودع.\n")
        append("سبب الفشل الحقيقي:\n")
        append(crow19935ErrorLinesOnly(log)).append("\n")
        append("\nالملفات المعنية كاملة (")
        append(full.size).append(" ملفاً):\n")
        full.forEach { (path, body) ->
            append("\n--- ").append(path)
            append(" (كامل) ---\n").append(body)
            if (!body.endsWith("\n")) append("\n")
        }
        if (omitted.isNotEmpty()) {
            append("\nملفات معنية لم تتسع للميزانية ولم ")
            append("تُرسل: ").append(omitted.joinToString("، "))
            append("\n")
        }
    }
}

/* ---- rejected corrections persist across consults ---- */

fun crow19948RejectedFile(store: CrowStore): File =
    File(store.computer, "memory/guardian-rejected.jsonl")

/** Every correction ever rejected on this repo, so the
 *  next consult refuses its repeat BEFORE applying. */
fun crow19948LoadRejected(store: CrowStore,
        repo: String): MutableList<String> = try {
    val f = crow19948RejectedFile(store)
    if (!f.exists()) mutableListOf()
    // 1.99.53: filter by repo FIRST — other repos must
    // never evict this repo's rejected corrections.
    else f.readLines(Charsets.UTF_8)
        .filter { it.isNotBlank() }
        .mapNotNull { line ->
            try {
                val o = JSONObject(line)
                if (o.optString("repo") != repo) null
                else o.optString("answer")
                    .takeIf { it.isNotBlank() }
            } catch (e: Throwable) { null }
        }.takeLast(60).toMutableList()
} catch (e: Throwable) { mutableListOf() }

/** Record one rejected correction forever (bounded,
 *  secret-redacted) and keep it in the session list. */
fun crow19948RecordRejected(store: CrowStore, repo: String,
        answer: String, session: MutableList<String>) {
    if (answer.isBlank()) return
    if (!crow19941IsRejectedRepeat(answer, session))
        session += answer
    try {
        val f = crow19948RejectedFile(store)
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("ts", System.currentTimeMillis())
            .put("repo", repo)
            .put("fingerprint",
                crow19941AnswerFingerprint(answer))
            .put("answer", redactSecrets(answer).take(4000))
            .toString() + "\n", Charsets.UTF_8)
    } catch (e: Throwable) { }
}

fun crow19948PromptNote(): String =
    "\nقاعدة 1.99.48 الملزمة من آرام: راعي الغراب يشوف " +
    "المستودع — ترسل له رابط المستودع والملفات المعنية " +
    "كاملة وسبب الفشل، وإذا المستودع خاص ترسل الملفات " +
    "المعنية نفسها كاملة، ويرد تصحيحاً سطراً بسطر تتحقق " +
    "منه قبل الرفع. تعرّف array وكل مرجع ناقص بنفسك " +
    "قبل الرفع وتتحقق أن الخطأ اختفى فعلاً، والراعي " +
    "للمجهول فقط ولا يكرر تصحيحاً مرفوضاً أبداً — " +
    "المرفوضات محفوظة عبر كل الاستشارات. لا وعد 100%؛ " +
    "المضمون لا رفع إلا بعد تحقق. مدمج حتمياً.\n"
