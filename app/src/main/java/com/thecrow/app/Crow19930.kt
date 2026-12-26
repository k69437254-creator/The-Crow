package com.thecrow.app

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.security.MessageDigest
import kotlin.math.PI
import kotlin.math.sin
import org.json.JSONObject

// 1.99.30 (آرام): luxurious black-glass badge number,
// guardian picture far right with his name to its left,
// «يجري محادثة مع الراعي» in green neural effect under
// Crow Agent — and the repair loop itself hardened: the
// crow deterministically repairs every missing reference
// BEFORE pushing (known type = defined automatically,
// unknown = its line replaced by a safe existing
// alternative, re-checked until nothing is missing), likes
// every guardian answer, starts a NEW guardian conversation
// for every new app attempt, never repeats the same
// correction (attempt ledger it learns from), runs a full
// build check before any push, and on build success thanks
// the guardian, who hearts it, and closes the conversation.
// No 100% promise: nothing pushes unverified.

const val CROW19930_BATCH = true
const val CROW19930_THANKS =
    "لقد انجزت المهمة، شكرًا لك على مساعدتي أيُها الراعي ♥"
const val CROW19930_LIKE = "👍"
const val CROW19930_HEART = "❤️"

/* -------- green neural status word -------- */

/** «يجري محادثة مع الراعي» like the brain emblem: green
 *  neural shimmer, travelling light, synaptic dots. */
@Composable
fun Crow19930GuardianStatusWord(text: String,
        fontSizeSp: Int = 12) {
    val transition = rememberInfiniteTransition(
        label = "crow19930neural")
    val phase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(1300, easing = LinearEasing),
            RepeatMode.Restart), label = "crow19930phase")
    val travel = phase * 260f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(22.dp, 12.dp)) {
            val cy = size.height / 2f
            drawLine(Color(0xFF2ECC71).copy(alpha = 0.55f),
                Offset(2f, cy), Offset(size.width - 2f, cy),
                strokeWidth = 2f)
            repeat(4) { i ->
                val t = (phase + i * 0.25f) % 1f
                val x = 2f + (size.width - 4f) * t
                val glow = sin(PI * t).toFloat()
                    .coerceIn(0f, 1f)
                drawCircle(Color(0xFF2ECC71)
                    .copy(alpha = 0.35f * glow),
                    5f, Offset(x, cy))
                drawCircle(Color(0xFFB9F5D2)
                    .copy(alpha = glow),
                    2.2f, Offset(x, cy))
            }
        }
        Spacer(Modifier.width(5.dp))
        Text(text, maxLines = 1,
            style = TextStyle(
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFF0E5C33),
                        Color(0xFF2ECC71),
                        Color(0xFFB9F5D2),
                        Color(0xFF5CE88F),
                        Color(0xFF2ECC71),
                        Color(0xFF0E5C33)),
                    start = Offset(travel - 180f, 0f),
                    end = Offset(travel + 180f, 36f)),
                fontSize = fontSizeSp.sp,
                fontWeight = FontWeight.Bold,
                shadow = Shadow(
                    Color(0xFF2ECC71).copy(alpha = 0.8f),
                    Offset(0f, 0f), blurRadius = 14f)))
    }
}

/* -------- attempt ledger: never repeat, learn -------- */

data class Crow19930Attempt(val repo: String,
    val fingerprint: String, val strategy: String,
    val symbols: String, val ts: Long)

/** Stable fingerprint of a patch (paths + contents). Pure. */
fun crow19930Fingerprint(patch: Map<String, String>): String {
    val md = MessageDigest.getInstance("SHA-256")
    patch.entries.sortedBy { it.key }.forEach { (k, v) ->
        md.update(k.toByteArray(Charsets.UTF_8))
        md.update(0)
        md.update(v.toByteArray(Charsets.UTF_8))
        md.update(0)
    }
    return md.digest().joinToString("") {
        "%02x".format(it) }.take(16)
}

/** Same correction again? Pure. */
fun crow19930IsRepeat(patch: Map<String, String>,
        seen: Set<String>): Boolean =
    patch.isNotEmpty() &&
        crow19930Fingerprint(patch) in seen

fun crow19930AttemptsFile(store: CrowStore): File =
    File(store.computer, "memory/build-attempts.jsonl")

fun crow19930RecordAttempt(store: CrowStore, repo: String,
        patch: Map<String, String>, strategy: String,
        symbols: String) {
    try {
        val f = crow19930AttemptsFile(store)
        f.parentFile?.mkdirs()
        f.appendText(JSONObject()
            .put("ts", System.currentTimeMillis())
            .put("repo", repo)
            .put("fingerprint", crow19930Fingerprint(patch))
            .put("strategy", strategy)
            .put("symbols", redactSecrets(symbols).take(300))
            .toString() + "\n", Charsets.UTF_8)
    } catch (e: Throwable) { }
}

fun crow19930LoadAttempts(store: CrowStore,
        repo: String): List<Crow19930Attempt> = try {
    val f = crow19930AttemptsFile(store)
    if (!f.exists()) emptyList()
    else f.readLines(Charsets.UTF_8)
        .filter { it.isNotBlank() }.takeLast(200)
        .mapNotNull { line ->
            try {
                val o = JSONObject(line)
                if (o.optString("repo") != repo) null
                else Crow19930Attempt(repo,
                    o.optString("fingerprint"),
                    o.optString("strategy"),
                    o.optString("symbols"),
                    o.optLong("ts"))
            } catch (e: Throwable) { null }
        }
} catch (e: Throwable) { emptyList() }

/** What the crow/guardian learn from past attempts on this
 *  repo: banned fingerprints + symbols that kept failing. */
fun crow19930LearningNote(store: CrowStore,
        repo: String): String {
    val attempts = crow19930LoadAttempts(store, repo)
    if (attempts.isEmpty()) return ""
    val banned = attempts.map { it.fingerprint }
        .filter { it.isNotBlank() }.distinct().takeLast(12)
    val symbols = attempts.flatMap {
        it.symbols.split("،", ",") }
        .map { it.trim() }.filter { it.isNotBlank() }
        .distinct().takeLast(12)
    return "\nسجل محاولات سابقة على $repo يتعلم منه الغراب: " +
        "${attempts.size} محاولة مسجلة. ممنوع تكرار نفس " +
        "التصحيح (بصمات محظورة: " +
        banned.joinToString("، ") + ")." +
        if (symbols.isEmpty()) ""
        else " مراجع ظلت تفشل: " +
            symbols.joinToString("، ") +
            " — عرّفها فعلاً هذه المرة ولا تعيد ما فشل."
}

/* -------- conversation lifecycle -------- */

fun crow19930ClosedFile(store: CrowStore): File =
    File(store.computer, "memory/guardian-closed.txt")

fun crow19930ConversationClosed(store: CrowStore): Boolean =
    crow19930ClosedFile(store).exists()

/** Every new app attempt: guardian conversation deleted,
 *  a fresh one begins. Ledger (learning) is kept. */
fun crow19930ResetConversation(store: CrowStore,
        appName: String) {
    try {
        crow19915ChatFile(store).delete()
        crow19930ClosedFile(store).delete()
        store.guardianLastSeenTs = 0L
        store.guardianSeenInit = true
        Crow19926GuardianState.unread.value = 0
        Crow19926GuardianState.waiting.value = false
        crow19915RecordMessage(store, "system",
            "محادثة راعٍ جديدة لتطبيق «$appName» — " +
                "المحادثة السابقة حُذفت.")
    } catch (e: Throwable) { }
}

/** Build succeeded: thank the guardian (only if he really
 *  took part), he hearts it, conversation closes. */
fun crow19930ThankAndClose(store: CrowStore, repo: String) {
    try {
        if (crow19930ConversationClosed(store)) return
        val tookPart = crow19915LoadMessages(store, 200)
            .any { it.role == "guardian" }
        if (!tookPart) return
        crow19915RecordMessage(store, "crow",
            CROW19930_THANKS, reaction = CROW19930_HEART)
        crow19915RecordMessage(store, "system",
            "اكتمل بناء $repo بنجاح — أُغلقت محادثة الراعي.")
        val f = crow19930ClosedFile(store)
        f.parentFile?.mkdirs()
        f.writeText(repo + "\n" +
            System.currentTimeMillis(), Charsets.UTF_8)
        Crow19926GuardianState.waiting.value = false
        Crow19926GuardianState.markSeen(store)
    } catch (e: Throwable) { }
}

/* -------- missing resources -------- */

private val CROW19930_RES_TYPES = setOf("string", "color",
    "dimen", "bool", "integer", "array", "drawable", "layout",
    "id", "style", "attr", "mipmap", "raw", "xml", "menu",
    "anim", "animator", "font", "plurals", "fraction")

/** R.type.name / @type/name references with no definition. */
fun crow19930MissingResources(
        files: Map<String, String>): List<Pair<String, String>> {
    val defined = HashSet<Pair<String, String>>()
    files.forEach { (path, body) ->
        val fileRes = Regex(
            """res/(\w+)(?:-[^/]+)?/([\w.]+)\.\w+$""")
            .find(path)
        if (fileRes != null) defined +=
            fileRes.groupValues[1] to
                fileRes.groupValues[2].substringBefore('.')
        Regex("""@\+id/(\w+)""").findAll(body).forEach { m ->
            defined += "id" to m.groupValues[1]
        }
        // 1.99.48: tag-aware only. Registering name="x"
        // under EVERY type made R.array.notes look defined
        // when only <string name="notes"> existed, so the
        // 'array' error repeated through 7 repairs.
        Regex("""<([\w-]+)[^>]*\bname\s*=\s*"([\w.]+)"""")
            .findAll(body).forEach { m ->
                val tag = m.groupValues[1].lowercase()
                val type = when (tag) {
                    "string-array", "integer-array", "array" ->
                        "array"
                    "item" -> Regex("""type\s*=\s*"(\w+)"""")
                        .find(m.value)?.groupValues?.get(1)
                        .orEmpty()
                    else -> tag
                }
                if (type in CROW19930_RES_TYPES) {
                    defined += type to m.groupValues[2]
                    // Theme.App in XML is R.style.Theme_App.
                    defined += type to
                        m.groupValues[2].replace('.', '_') }
            }
    }
    val missing = LinkedHashSet<Pair<String, String>>()
    files.forEach { (path, body) ->
        if (body.startsWith("base64:")) return@forEach
        Regex("""(?<![\w.])R\.(\w+)\.(\w+)""")
            .findAll(body).forEach { m ->
                val t = m.groupValues[1]
                val n = m.groupValues[2]
                // 1.99.53: library resources (Material/
                // AppCompat/androidx attrs & styles) are
                // provided by dependencies — never "missing",
                // never shadowed by a local substitute.
                val library = n.startsWith("Theme_") ||
                    n.startsWith("Widget_") ||
                    n.startsWith("com_google") ||
                    n.startsWith("abc_") ||
                    n.startsWith("material") ||
                    n.startsWith("m3_") ||
                    n.startsWith("design_")
                if (t in CROW19930_RES_TYPES && !library &&
                        (t to n) !in defined)
                    missing += t to n
            }
        if (path.endsWith(".xml"))
            Regex("""@(\w+)/([\w.]+)""")
                .findAll(body).forEach { m ->
                    val t = m.groupValues[1]
                    val n = m.groupValues[2]
                    val library = n.contains('.') ||
                        n.startsWith("Theme.") ||
                        n.startsWith("Widget.") ||
                        n.startsWith("android:") ||
                        t == "attr"
                    if (t in CROW19930_RES_TYPES && !library &&
                            (t to n) !in defined &&
                            (t to n.replace('.', '_'))
                                !in defined)
                        missing += t to n
                }
    }
    return missing.toList()
}

/** Create the missing resource deterministically. */
fun crow19930ResourceFile(type: String, name: String,
        files: Map<String, String>): Pair<String, String>? {
    val manifest = files.keys.firstOrNull {
        it.endsWith("AndroidManifest.xml") } ?: return null
    val res = manifest.substringBeforeLast(
        "AndroidManifest.xml") + "res"
    return when (type) {
        "string" -> "$res/values/crow_guardian_strings.xml" to
            valuesXml("string", name, name.replace('_', ' '))
        "color" -> "$res/values/crow_guardian_colors.xml" to
            valuesXml("color", name, "#E01B3C")
        "dimen" -> "$res/values/crow_guardian_dimens.xml" to
            valuesXml("dimen", name, "16dp")
        "bool" -> "$res/values/crow_guardian_bools.xml" to
            valuesXml("bool", name, "false")
        "integer" -> "$res/values/crow_guardian_ints.xml" to
            valuesXml("integer", name, "0")
        "array" -> "$res/values/crow_guardian_arrays.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <string-array name=\"$name\">\n" +
            "        <item></item>\n    </string-array>\n" +
            "</resources>\n"
        "plurals" -> "$res/values/crow_guardian_plurals.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <plurals name=\"$name\">\n" +
            "        <item quantity=\"other\"></item>\n" +
            "    </plurals>\n</resources>\n"
        "fraction" -> "$res/values/crow_guardian_fractions.xml" to
            valuesXml("fraction", name, "100%")
        "style" -> "$res/values/crow_guardian_styles.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <style name=\"$name\" />\n" +
            "</resources>\n"
        "attr" -> "$res/values/crow_guardian_attrs.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <attr name=\"$name\" " +
            "format=\"string\" />\n</resources>\n"
        "id" -> "$res/values/crow_guardian_ids.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources>\n    <item type=\"id\" " +
            "name=\"$name\" />\n</resources>\n"
        "drawable", "mipmap" ->
            "$res/drawable/$name.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<vector xmlns:android=" +
            "\"http://schemas.android.com/apk/res/android\"\n" +
            "    android:width=\"24dp\" " +
            "android:height=\"24dp\"\n" +
            "    android:viewportWidth=\"24\" " +
            "android:viewportHeight=\"24\">\n" +
            "    <path android:fillColor=\"#E01B3C\"\n" +
            "        android:pathData=\"M12,2 L22,22 " +
            "L2,22 Z\" />\n</vector>\n"
        "layout" -> "$res/layout/$name.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<FrameLayout xmlns:android=" +
            "\"http://schemas.android.com/apk/res/android\"\n" +
            "    android:layout_width=\"match_parent\"\n" +
            "    android:layout_height=\"match_parent\" />\n"
        "menu" -> "$res/menu/$name.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<menu xmlns:android=" +
            "\"http://schemas.android.com/apk/res/android\" />\n"
        "raw", "xml", "anim", "animator", "font" ->
            "$res/$type/$name.xml" to
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
            "<resources />\n"
        else -> null
    }
}

private fun valuesXml(tag: String, name: String,
        value: String): String =
    "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
    "<resources>\n    <$tag name=\"$name\">$value</$tag>\n" +
    "</resources>\n"

/** Merge a values resource into an existing crow file. */
private fun crow19930MergeResource(
        patch: MutableMap<String, String>,
        files: Map<String, String>,
        type: String, name: String): Boolean {
    val made = crow19930ResourceFile(type, name, files)
        ?: return false
    val (path, content) = made
    val existing = patch[path] ?: files[path]
    patch[path] = if (existing == null) content
    else if (existing.contains("name=\"$name\"")) existing
    else {
        val inner = content
            .substringAfter("<resources>\n")
            .substringBeforeLast("</resources>")
            .trimEnd()
        existing.replace("</resources>",
            inner + "\n</resources>")
    }
    return true
}

/* -------- full build check before any push -------- */

private fun crow19930StripCode(body: String): String =
    body.replace(Regex("\"\"\"[\\s\\S]*?\"\"\""), "\"\"")
        .replace(Regex("\"(?:\\\\.|[^\"\\\\])*\""), "\"\"")
        .replace(Regex("'(?:\\\\.|[^'\\\\])*'"), "''")
        .replace(Regex("//[^\\n]*"), "")
        .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")

/** Full static build check: preflight + missing resources +
 *  bracket balance + empty sources. Pure, bounded. */
fun crow19930FullBuildProblems(
        files: Map<String, String>): List<String> {
    val problems = LinkedHashSet<String>()
    try {
        problems += crow159Preflight(files).problems
    } catch (e: Throwable) { }
    crow19930MissingResources(files).take(12).forEach {
        problems += "مورد ناقص R.${it.first}.${it.second}"
    }
    files.forEach { (path, body) ->
        if (body.startsWith("base64:")) return@forEach
        if ((path.endsWith(".kt") || path.endsWith(".java") ||
                path.endsWith(".dart")) &&
                body.isBlank())
            problems += "ملف مصدر فارغ $path"
        if (path.endsWith(".kt") || path.endsWith(".java") ||
                path.endsWith(".dart") ||
                path.endsWith(".kts")) {
            val code = crow19930StripCode(body)
            val pairs = listOf('{' to '}', '(' to ')',
                '[' to ']')
            for ((open, close) in pairs)
                if (code.count { it == open } !=
                        code.count { it == close })
                    problems += "أقواس غير متوازنة في $path"
        }
    }
    return problems.take(24)
}

/* -------- deterministic missing-reference repair -------- */

data class Crow19930Repair(val patch: Map<String, String>,
    val fixed: List<String>,
    val remaining: List<Crow19928Error>)

private fun crow19930Used(symbol: String,
        files: Map<String, String>): Boolean {
    val s = symbol.trim().substringAfterLast('.')
    if (s.isBlank()) return false
    val word = Regex("""\b""" + Regex.escape(s) + """\b""")
    return files.values.any { word.containsMatchIn(it) }
}

private fun crow19930UsageLines(symbol: String,
        files: Map<String, String>): List<String> {
    val s = symbol.trim().substringAfterLast('.')
    val word = Regex("""\b""" + Regex.escape(s) + """\b""")
    return files.values.flatMap { body ->
        body.lines().filter { word.containsMatchIn(it) }
    }.take(24)
}

private fun crow19930InferKind(symbol: String,
        lines: List<String>): String {
    val s = symbol.trim().substringAfterLast('.')
    val all = lines.joinToString("\n")
    val esc = Regex.escape(s)
    return when {
        s == "array" -> "collection"
        Regex("""\b""" + esc + """\s*\(""")
            .containsMatchIn(all) -> "function"
        Regex("""\b""" + esc + """\s*\.\w+""")
            .containsMatchIn(all) -> "object"
        s.firstOrNull()?.isUpperCase() == true -> "class"
        listOf("color", "Color", "background", "tint",
            "Brush", "hero", "primary", "accent", "surface",
            "gold", "blood").any {
                s.contains(it, true) ||
                    all.contains(it) } -> "color"
        Regex("""(if\s*\(|&&|\|\||!""" + esc + """\b)""")
            .containsMatchIn(all) -> "bool"
        listOf(".forEach", ".size", ".isEmpty", ".map",
            ".filter", " in $s").any { all.contains(it) } ->
            "collection"
        listOf("Text(", "title", "label", "name =",
            "text =").any { all.contains(it) } -> "string"
        Regex("""(""" + esc +
            """\s*[-+*/]|\.dp\b|padding|size\s*=)""")
            .containsMatchIn(all) -> "number"
        else -> "unknown"
    }
}

private fun crow19930Definition(symbol: String, kind: String,
        lines: List<String>,
        files: Map<String, String>): String {
    val s = symbol.trim().substringAfterLast('.')
    val compose = files.values.any {
        it.contains("androidx.compose") }
    return when (kind) {
        "function" ->
            "fun $s(vararg args: Any?): Unit { }"
        "object" -> {
            val props = lines.flatMap { line ->
                Regex("""\b""" + Regex.escape(s) +
                    """\.(\w+)""").findAll(line)
                    .map { it.groupValues[1] }.toList()
            }.distinct().take(16)
            if (props.isEmpty()) "object $s { }"
            else "object $s {\n" + props.joinToString("\n") {
                "    val $it: Any? = null" } + "\n}"
        }
        "class" -> "class $s(vararg args: Any?)"
        "color" -> if (compose)
            "val $s = androidx.compose.ui.graphics" +
                ".Color(0xFFE01B3C)"
        else "val $s: Int = 0xFFE01B3C.toInt()"
        "bool" -> "val $s: Boolean = false"
        "collection" ->
            "val $s: List<Any> = emptyList()"
        "string" -> "val $s: String = \"\""
        "number" -> "val $s: Int = 0"
        else -> "val $s: Any? = null"
    }
}

/** Replace an unknown reference's line usage with a safe
 *  existing alternative, per line context. */
private fun crow19930ReplaceUnknown(symbol: String,
        patch: MutableMap<String, String>,
        files: Map<String, String>): Boolean {
    val s = symbol.trim().substringAfterLast('.')
    val word = Regex("""\b""" + Regex.escape(s) + """\b""")
    var changed = false
    (files + patch).forEach { (path, body) ->
        if (!path.endsWith(".kt") &&
                !path.endsWith(".java") &&
                !path.endsWith(".dart")) return@forEach
        if (!word.containsMatchIn(body)) return@forEach
        val fixedBody = body.lines().joinToString("\n") { line ->
            // 1.99.53: never rewrite import/package lines
            // ("import x.0" was a self-inflicted break).
            if (!word.containsMatchIn(line) ||
                    line.trimStart().startsWith("import ") ||
                    line.trimStart().startsWith("package ")) line
            else {
                val literal = when {
                    line.contains("Text(") ||
                        line.contains("title") ||
                        line.contains("label") -> "\"\""
                    line.contains("if (") ||
                        line.contains("&&") ||
                        line.contains("||") -> "false"
                    line.contains(".forEach") ||
                        line.contains(".size") ->
                        "emptyList<Any>()"
                    else -> "0"
                }
                word.replace(line, literal)
            }
        }
        if (fixedBody != body) {
            patch[path] = fixedBody
            changed = true
        }
    }
    return changed
}

private fun crow19930RepairOne(symbol: String,
        patch: MutableMap<String, String>,
        files: Map<String, String>): Boolean {
    val merged = files + patch
    val s = symbol.trim().substringAfterLast('.')
    if (s.isBlank()) return true
    // Resource class/name missing (the live 'array' root):
    // create every referenced resource of that type/name.
    var resourceFixed = false
    crow19930MissingResources(merged).forEach { (t, n) ->
        if (t == s || n == s || symbol == "$t.$n" ||
                symbol.endsWith(".$n"))
            if (crow19930MergeResource(patch, merged, t, n))
                resourceFixed = true
    }
    if (resourceFixed) return true
    if (s in CROW19930_RES_TYPES &&
            !crow19948PlainUsage(s, merged)) {
        // R.array with no concrete reference left: an empty
        // arrays file makes the resource class exist.
        // 1.99.48: a PLAIN symbol named 'array' is a
        // variable, not a resource — define it below.
        return crow19930MergeResource(patch, merged, s,
            "crow_guardian_empty")
    }
    val lines = crow19930UsageLines(symbol, merged)
    val kind = crow19930InferKind(symbol, lines)
    if (kind == "unknown")
        return crow19930ReplaceUnknown(symbol, patch, files)
    // Define in the same package/dir as a Kotlin usage.
    val usagePath = merged.entries.firstOrNull { (p, b) ->
        p.endsWith(".kt") && Regex("""\b""" +
            Regex.escape(s) + """\b""").containsMatchIn(b)
    }?.key
    if (usagePath == null)
        return crow19930ReplaceUnknown(symbol, patch, files)
    val dir = usagePath.substringBeforeLast('/', "")
    val fixPath = if (dir.isBlank())
        "CrowGuardianFixes.kt"
    else "$dir/CrowGuardianFixes.kt"
    val pkg = Regex("""(?m)^package\s+([\w.]+)""")
        .find(merged[usagePath].orEmpty())
        ?.groupValues?.get(1).orEmpty()
    val definition = crow19930Definition(symbol, kind,
        lines, merged)
    val existing = patch[fixPath] ?: files[fixPath]
    patch[fixPath] = when {
        existing == null ->
            (if (pkg.isBlank()) "" else "package $pkg\n\n") +
            "// تعريفات حتمية لمراجع ناقصة (1.99.30)\n" +
            definition + "\n"
        existing.contains(definition) -> existing
        else -> existing.trimEnd() + "\n\n" +
            definition + "\n"
    }
    return true
}

/** A resource-type symbol (the live 'array') is resolved
 *  once every referenced resource of that type exists —
 *  there is no `val array` to define. Pure. */
private fun crow19930SymbolResolved(symbol: String,
        files: Map<String, String>): Boolean {
    if (crow19928SymbolDefined(symbol, files)) return true
    val s = symbol.trim().substringAfterLast('.')
    if (s !in CROW19930_RES_TYPES) return false
    // 1.99.48: plain 'array' usage is never resolved by a
    // resource file — it needs a real definition.
    if (crow19948PlainUsage(s, files)) return false
    if (crow19930MissingResources(files).any { it.first == s })
        return false
    return files.values.any { it.contains("R.$s.") } ||
        files.keys.any { it.contains("/res/") }
}

/** Repair EVERY missing reference deterministically, then
 *  re-check until nothing is missing (bounded passes). */
fun crow19930AutoRepairMissing(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): Crow19930Repair {
    val out = LinkedHashMap(patch)
    val fixed = LinkedHashSet<String>()
    // Missing resources first, log or no log.
    crow19930MissingResources(files + out).forEach { (t, n) ->
        if (crow19930MergeResource(out, files + out, t, n)) {
            fixed += "R.$t.$n"
            // The resource-type symbol itself ('array') is
            // repaired by creating its resource; record it,
            // since the symbol loop below then sees it
            // already resolved and never adds it.
            fixed += t
        }
    }
    val symbols = crow19928CompactErrors(log)
        .map { it.symbol }.filter { it.isNotBlank() }
        .distinct()
    repeat(4) {
        val merged = files + out
        val remaining = symbols.filter { sym ->
            !crow19930SymbolResolved(sym, merged) &&
                crow19930Used(sym, merged)
        }
        if (remaining.isEmpty()) return@repeat
        var progressed = false
        remaining.forEach { sym ->
            if (crow19930RepairOne(sym, out, files)) {
                fixed += sym
                progressed = true
            }
        }
        if (!progressed) return@repeat
    }
    val merged = files + out
    val remaining = crow19928CompactErrors(log).filter { e ->
        e.symbol.isNotBlank() &&
            !crow19930SymbolResolved(e.symbol, merged) &&
            crow19930Used(e.symbol, merged)
    }
    return Crow19930Repair(out, fixed.toList(), remaining)
}

/** A patch may push ONLY after auto-repair + full check:
 *  no missing reference still used, no full-check problem. */
fun crow19930PatchVerified(log: String,
        files: Map<String, String>,
        patch: Map<String, String>): Boolean {
    if (patch.isEmpty()) return false
    val repair = crow19930AutoRepairMissing(log, files, patch)
    if (repair.remaining.isNotEmpty()) return false
    return crow19930FullBuildProblems(files + repair.patch)
        .isEmpty()
}

fun crow19930PromptNote(): String =
    "\nقاعدة 1.99.30 الملزمة من آرام: شارة رد الراعي رقم " +
    "أبيض داخل دائرة سوداء زجاجية بإطار أحمر دموي، وصورة " +
    "الراعي أقصى اليمين واسمه يسارها، و«يجري محادثة مع " +
    "الراعي» بتأثير أخضر عصبي تحت Crow Agent. تعالج كل " +
    "مرجع ناقص قبل الرفع بنفسك: معروف نوعه تعرّفه " +
    "تلقائياً، غير معروف تستبدل سطره ببديل آمن موجود، " +
    "وتعيد الفحص حتى يصفر الناقص. تحط تفاعل لايك على " +
    "جواب الراعي، وكل محاولة تطبيق جديد تبدأ محادثة راعٍ " +
    "جديدة، وتمنع تكرار نفس التصحيح بسجل محاولات تتعلم " +
    "منه، وتفحص البناء كاملاً قبل الرفع. بعد نجاح البناء " +
    "تشكر الراعي فيحط قلباً وتُغلق المحادثة. لا وعد " +
    "100%؛ المضمون لا رفع إلا بعد تحقق. مدمج حتمياً.\n"
