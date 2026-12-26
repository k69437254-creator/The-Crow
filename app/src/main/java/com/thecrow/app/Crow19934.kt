package com.thecrow.app

import org.json.JSONObject

// 1.99.34 (آرام live, 15 failed repairs): the guardian
// rewrote the WHOLE CrowDesign file every round and brought
// back the same array/art/ghost errors, and the crow
// accepted it. Root, in the protocol itself: the consult
// prompt asked for {"files":{path:"full new content"}} and
// the parser accepted full files; verification also counted
// a top-level `val hero` as fixing `CrowDesign.hero`.
// Radical fix, deterministic in code, not prompt wording:
//  1. Full-file rewrites from the guardian/DeepSeek are
//     FORBIDDEN — the only accepted answer is line edits
//     {"edits":[{path,find,replace}]} where find is an exact
//     unique snippet of the current file, bounded small.
//  2. The crow defines every missing reference himself
//     before pushing, including qualified members
//     (CrowDesign.hero is defined INSIDE CrowDesign).
//  3. Strict verification that the error really vanished
//     before any push; otherwise nothing pushes and the
//     exact remaining errors go back in the same round.
// No 100% promise: nothing pushes unverified.

const val CROW19934_BATCH = true

/* -------- line-edit protocol: no full-file rewrites -------- */

/** True when the answer is a full-file rewrite — refused. */
fun crow19934IsFullFileRewrite(answer: String): Boolean {
    val start = answer.indexOf('{')
    val end = answer.lastIndexOf('}')
    if (start < 0 || end <= start) return false
    return try {
        JSONObject(answer.substring(start, end + 1))
            .has("files")
    } catch (e: Throwable) { false }
}

private fun crow19934SafePath(path: String): Boolean {
    val lower = path.lowercase()
    return path.isNotBlank() && !path.contains('\\') &&
        path.split('/').none { it == ".." || it == "." } &&
        !lower.startsWith(".git/") &&
        !lower.startsWith(".github/workflows/") &&
        lower != "crow_notice.md" &&
        !lower.startsWith("licenses/") &&
        !lower.endsWith("local.properties") &&
        !lower.endsWith("google-services.json") &&
        !lower.endsWith(".jks") && !lower.endsWith(".keystore")
}

private fun crow19934Occurrences(body: String,
        find: String): Int {
    var count = 0
    var at = body.indexOf(find)
    while (at >= 0) {
        count++
        at = body.indexOf(find, at + find.length)
    }
    return count
}

/** Parse ONLY line edits. A full-file {"files":...} answer,
 *  an ambiguous/absent find, an oversized replacement, an
 *  unsafe path or a secret refuses the WHOLE answer — the
 *  crow never applies half a correction. A small create is
 *  allowed only for a file that does not exist yet. Pure. */
fun crow19934ParseLineEdits(answer: String,
        files: Map<String, String>): Map<String, String> {
    val start = answer.indexOf('{')
    val end = answer.lastIndexOf('}')
    if (start < 0 || end <= start) return emptyMap()
    val root = try {
        JSONObject(answer.substring(start, end + 1))
    } catch (e: Throwable) { return emptyMap() }
    if (root.has("files")) return emptyMap()
    val edits = root.optJSONArray("edits")
        ?: return emptyMap()
    if (edits.length() == 0 || edits.length() > 24)
        return emptyMap()
    val work = LinkedHashMap(files)
    val changed = LinkedHashSet<String>()
    for (i in 0 until edits.length()) {
        val e = edits.optJSONObject(i) ?: return emptyMap()
        val path = e.optString("path").trim().trimStart('/')
        if (!crow19934SafePath(path)) return emptyMap()
        val create = e.optString("create")
        if (create.isNotBlank()) {
            if (work.containsKey(path) ||
                    create.length > 4000 ||
                    create.lines().size > 40 ||
                    create.startsWith("base64:") ||
                    redactSecrets(create) != create)
                return emptyMap()
            work[path] = create
            changed += path
            continue
        }
        val find = e.optString("find")
        val replace = e.optString("replace")
        val current = work[path] ?: return emptyMap()
        if (find.isBlank() || find == replace ||
                find.length > 1200 ||
                find.lines().size > 8 ||
                replace.length > 3000 ||
                replace.lines().size > 16 ||
                replace.startsWith("base64:") ||
                redactSecrets(replace) != replace ||
                // A find covering most of the file is a
                // rewrite wearing a line-edit costume.
                (current.length > 400 &&
                    find.length > current.length / 4))
            return emptyMap()
        if (crow19934Occurrences(current, find) != 1)
            return emptyMap()
        work[path] = current.replace(find, replace)
        changed += path
    }
    val out = LinkedHashMap<String, String>()
    changed.forEach { path ->
        val body = work[path] ?: return@forEach
        if (files[path] != body) out[path] = body
    }
    return out
}

/** Exact excerpts around the error lines / missing-symbol
 *  usages — the model edits THESE lines, it never receives
 *  or returns a whole file. Bounded, redacted. Pure. */
fun crow19934Excerpts(log: String,
        files: Map<String, String>): String {
    val errors = crow19928CompactErrors(log)
    val symbols = errors.map { it.symbol }
        .filter { it.isNotBlank() }.toSet()
    val out = StringBuilder()
    var budget = 9000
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
        if (hits.isEmpty() && !named) continue
        if (hits.isEmpty()) hits += 0
        out.append("\n--- ").append(path)
            .append(" (مقتطفات دقيقة) ---\n")
        val shown = sortedSetOf<Int>()
        hits.take(8).forEach { hit ->
            for (i in maxOf(0, hit - 3)..
                    minOf(lines.size - 1, hit + 3)) {
                if (i in shown || budget <= 0) continue
                shown += i
                val text = redactSecrets(lines[i])
                out.append(text).append("\n")
                budget -= text.length + 1
            }
            out.append("...\n")
        }
    }
    return out.toString().ifBlank { "(لا مقتطفات متاحة)\n" }
}

/** The one line-edit answer format, stated identically to
 *  the guardian and DeepSeek. Pure. */
fun crow19934EditFormatNote(): String =
    "ممنوع إعادة كتابة أي ملف كاملاً. أعد JSON فقط حصراً " +
    "بلا نص وبلا أسوار بهذا الشكل:\n" +
    "{\"edits\":[{\"path\":\"relative/path\"," +
    "\"find\":\"سطر أو أسطر حالية حرفياً كما هي\"," +
    "\"replace\":\"الأسطر المصححة\"}]}\n" +
    "كل find يجب أن يطابق الملف الحالي حرفياً مرة واحدة " +
    "فقط، وكل replace صغير (تصحيح سطر بسطر). ملف جديد " +
    "صغير فقط بصيغة {\"path\":...,\"create\":...}. " +
    "إجابة {\"files\":...} بمحتوى كامل تُرفض كاملة. " +
    "لا أسرار، لا حذف، لا مساس بالرخص أو workflow."

/* -------- qualified members: CrowDesign.hero -------- */

/** Qualifiers a missing symbol is used through:
 *  CrowDesign.hero -> CrowDesign. R.* excluded. Pure. */
fun crow19934Qualifiers(symbol: String,
        files: Map<String, String>): Set<String> {
    val s = symbol.trim().substringAfterLast('.')
    if (s.isBlank()) return emptySet()
    val re = Regex("""\b([A-Za-z_]\w*)\.""" +
        Regex.escape(s) + """\b""")
    val out = LinkedHashSet<String>()
    files.values.forEach { body ->
        if (body.startsWith("base64:")) return@forEach
        re.findAll(body).forEach { m ->
            val q = m.groupValues[1]
            if (q != "R" && q != s) out += q
        }
    }
    return out
}

/** Body span of `object/class/interface Qualifier { ... }`
 *  in [body]: (openBraceIndex, closeBraceIndex) or null. */
private fun crow19934TypeBody(body: String,
        qualifier: String): Pair<Int, Int>? {
    val decl = Regex("""\b(object|class|interface)\s+""" +
        Regex.escape(qualifier) + """\b""").find(body)
        ?: return null
    val open = body.indexOf('{', decl.range.last)
    if (open < 0) return null
    var depth = 0
    var i = open
    var inString = false
    var inChar = false
    var escaped = false
    while (i < body.length) {
        val c = body[i]
        when {
            escaped -> escaped = false
            c == '\\' && (inString || inChar) ->
                escaped = true
            c == '"' && !inChar -> inString = !inString
            c == '\'' && !inString -> inChar = !inChar
            !inString && !inChar && c == '{' -> depth++
            !inString && !inChar && c == '}' -> {
                depth--
                if (depth == 0) return open to i
            }
        }
        i++
    }
    return null
}

/** Is Qualifier.symbol really defined: a member inside the
 *  type body, or an extension property/function? A stray
 *  top-level `val symbol` does NOT count. Pure. */
fun crow19934MemberDefined(qualifier: String,
        symbol: String,
        files: Map<String, String>): Boolean {
    val s = symbol.trim().substringAfterLast('.')
    val esc = Regex.escape(s)
    val member = Regex(
        """\b(val|var|fun)\s+(?:<[^>]+>\s*)?""" + esc +
            """\b""")
    val extension = Regex(
        """\b(val|var|fun)\s+(?:<[^>]+>\s*)?""" +
            Regex.escape(qualifier) + """\.""" + esc + """\b""")
    return files.values.any { body ->
        if (body.startsWith("base64:")) false
        else if (extension.containsMatchIn(body)) true
        else {
            val span = crow19934TypeBody(body, qualifier)
            span != null && member.containsMatchIn(
                body.substring(span.first, span.second + 1))
        }
    }
}

private fun crow19934MemberDefinition(qualifier: String,
        symbol: String, files: Map<String, String>): String {
    val s = symbol.trim().substringAfterLast('.')
    val usage = files.values.flatMap { it.lines() }
        .filter { it.contains("$qualifier.$s") }
        .joinToString("\n")
    val compose = files.values.any {
        it.contains("androidx.compose") }
    val designLike = listOf("Design", "Theme", "Color",
        "Palette", "Style").any {
            qualifier.contains(it, true) }
    val colorLike = designLike || listOf("hero", "primary",
        "accent", "surface", "background", "tint", "art",
        "ghost", "gold", "blood", "color").any {
            s.contains(it, true) } ||
        usage.contains("Color") ||
        usage.contains("background") ||
        usage.contains("tint")
    return when {
        Regex("""\b""" + Regex.escape(qualifier) +
                """\.""" + Regex.escape(s) + """\s*\(""")
                .containsMatchIn(usage) ->
            "fun $s(vararg args: Any?): Unit { }"
        colorLike && compose ->
            "val $s = androidx.compose.ui.graphics" +
                ".Color(0xFFE01B3C)"
        colorLike -> "val $s: Int = 0xFFE01B3C.toInt()"
        listOf(".forEach", ".size", ".map", ".filter")
            .any { usage.contains(it) } || s == "array" ->
            "val $s: List<Any> = emptyList()"
        usage.contains("Text(") || usage.contains("title") ->
            "val $s: String = \"\""
        else -> "val $s: Any? = null"
    }
}

/** Define Qualifier.symbol inside Qualifier itself (or
 *  create the object in the usage package). Deterministic
 *  line insertion — the rest of the file is untouched. */
private fun crow19934DefineMember(qualifier: String,
        symbol: String,
        patch: MutableMap<String, String>,
        files: Map<String, String>): Boolean {
    val merged = files + patch
    if (crow19934MemberDefined(qualifier, symbol, merged))
        return true
    val definition = crow19934MemberDefinition(
        qualifier, symbol, merged)
    for ((path, body) in merged) {
        if (!path.endsWith(".kt") &&
                !path.endsWith(".java")) continue
        val span = crow19934TypeBody(body, qualifier)
            ?: continue
        val insertAt = span.first + 1
        patch[path] = body.substring(0, insertAt) +
            "\n    " + definition + "\n" +
            body.substring(insertAt)
        return true
    }
    // Qualifier itself missing: create it beside a usage.
    val usagePath = merged.entries.firstOrNull { (p, b) ->
        p.endsWith(".kt") &&
            b.contains("$qualifier.")
    }?.key ?: return false
    val dir = usagePath.substringBeforeLast('/', "")
    val fixPath = if (dir.isBlank())
        "CrowGuardianFixes.kt"
    else "$dir/CrowGuardianFixes.kt"
    val pkg = Regex("""(?m)^package\s+([\w.]+)""")
        .find(merged[usagePath].orEmpty())
        ?.groupValues?.get(1).orEmpty()
    val existing = patch[fixPath] ?: files[fixPath]
    val obj = "object $qualifier {\n    " +
        definition + "\n}"
    patch[fixPath] = when {
        existing == null ->
            (if (pkg.isBlank()) "" else "package $pkg\n\n") +
            "// تعريفات حتمية لمراجع ناقصة (1.99.34)\n" +
            obj + "\n"
        existing.contains("object $qualifier") -> existing
        else -> existing.trimEnd() + "\n\n" + obj + "\n"
    }
    return true
}

/** Strict remaining errors: a qualified usage is resolved
 *  ONLY by a real member; an unqualified one by a real
 *  definition/import; a resource by its resource file; a
 *  symbol no longer used is gone. Pure. */
fun crow19934StrictRemaining(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): List<Crow19928Error> {
    val merged = files + patch
    return crow19928CompactErrors(log).filter { e ->
        val s = e.symbol.trim()
        if (s.isBlank()) return@filter false
        val name = s.substringAfterLast('.')
        val used = merged.values.any { body ->
            !body.startsWith("base64:") &&
                Regex("""\b""" + Regex.escape(name) + """\b""")
                    .containsMatchIn(body) }
        if (!used) return@filter false
        val qualifiers = crow19934Qualifiers(s, merged)
        if (qualifiers.isNotEmpty())
            return@filter qualifiers.any { q ->
                !crow19934MemberDefined(q, s, merged) }
        // Resource type/name: resolved once no such missing
        // resource remains (the live R.array root).
        val missingRes = crow19930MissingResources(merged)
        if (missingRes.any { it.first == name ||
                it.second == name ||
                s == "${it.first}.${it.second}" })
            return@filter true
        // Resource type (array): resolved once every
        // referenced resource of that type exists — there
        // is no `val array` to define.
        if (name in setOf("string", "color", "dimen",
                "bool", "integer", "array", "drawable",
                "layout", "id", "style", "attr", "mipmap",
                "raw", "xml", "menu", "anim", "animator",
                "font", "plurals", "fraction") &&
                // 1.99.48: plain 'array' is a variable,
                // never resolved by a resource file.
                !crow19948PlainUsage(name, merged) &&
                missingRes.none { it.first == name } &&
                merged.values.any {
                    it.contains("R.$name.") })
            return@filter false
        if (s.contains('.') &&
                crow19928SymbolDefined(s, merged))
            return@filter false
        !crow19928SymbolDefined(s, merged)
    }
}

data class Crow19934Repair(val patch: Map<String, String>,
    val fixed: List<String>,
    val remaining: List<Crow19928Error>)

/** The crow defines every missing reference himself before
 *  pushing: 1.99.30 repair first, then qualified members
 *  inside their own type, re-checked strictly until the
 *  error really vanished (bounded passes). Pure. */
fun crow19934AutoRepair(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): Crow19934Repair {
    // Qualified members FIRST: the 1.99.30 base repair
    // would otherwise mangle an unknown qualified usage
    // (CrowDesign.art -> CrowDesign.0) before its member
    // ever gets defined inside CrowDesign.
    val pre = LinkedHashMap(patch)
    val preFixed = LinkedHashSet<String>()
    crow19928CompactErrors(log).forEach { e ->
        crow19934Qualifiers(e.symbol, files + pre)
            .forEach { q ->
                if (!crow19934MemberDefined(
                        q, e.symbol, files + pre) &&
                        crow19934DefineMember(
                            q, e.symbol, pre, files))
                    preFixed += "$q." + e.symbol
                        .substringAfterLast('.')
            }
    }
    val base = crow19930AutoRepairMissing(log, files, pre)
    val out = LinkedHashMap(base.patch)
    val fixed = LinkedHashSet(preFixed + base.fixed)
    repeat(4) {
        val remaining = crow19934StrictRemaining(
            log, files, out)
        if (remaining.isEmpty()) return@repeat
        var progressed = false
        remaining.forEach { e ->
            crow19934Qualifiers(e.symbol, files + out)
                .forEach { q ->
                    if (!crow19934MemberDefined(
                            q, e.symbol, files + out) &&
                            crow19934DefineMember(
                                q, e.symbol, out, files)) {
                        fixed += "$q." + e.symbol
                            .substringAfterLast('.')
                        progressed = true
                    }
                }
        }
        if (!progressed) return@repeat
    }
    return Crow19934Repair(out, fixed.toList(),
        crow19934StrictRemaining(log, files, out))
}

/** A patch may push ONLY when the error really vanished:
 *  strict remaining empty AND full build check clean.
 *  Returns the auto-repaired patch, or empty = no push,
 *  back to the guardian/DeepSeek with the exact remaining. */
fun crow19934VerifiedPatch(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): Map<String, String> {
    if (patch.isEmpty()) return emptyMap()
    val repair = crow19934AutoRepair(log, files, patch)
    if (repair.remaining.isNotEmpty()) return emptyMap()
    if (crow19930FullBuildProblems(files + repair.patch)
            .isNotEmpty()) return emptyMap()
    return repair.patch
}

fun crow19934PromptNote(): String =
    "\nقاعدة 1.99.34 الملزمة من آرام: ممنوع إعادة كتابة " +
    "ملف كاملاً من راعي الغراب أو DeepSeek نهائياً؛ " +
    "تصحيح سطر بسطر فقط بصيغة edits حيث find يطابق " +
    "الملف الحالي حرفياً مرة واحدة، وإجابة files بمحتوى " +
    "كامل تُرفض كاملة. تعرّف كل مرجع ناقص بنفسك قبل " +
    "الرفع، والمرجع المؤهل مثل CrowDesign.hero يُعرَّف " +
    "داخل CrowDesign نفسه لا كمتغير خارجي، وتتحقق " +
    "تحققاً صارماً أن الخطأ اختفى فعلاً قبل الرفع؛ إن " +
    "بقي خطأ واحد لا ترفع وترجع بالناقص نفسه بنفس " +
    "الجولة. لا وعد 100%؛ المضمون لا رفع إلا بعد تحقق. " +
    "مدمج حتمياً.\n"
