package com.thecrow.app

/**
 * Pure message-rendering model: Markdown-ish model output (headings, bold,
 * code fences, tables, lists, links) becomes real display blocks instead of
 * raw ## / ** / | | characters, and Arabic/English mixing is bidi-isolated
 * so sentences stay readable in either direction.
 */
sealed class Block {
    data class Heading(val level: Int, val text: String) : Block()
    data class Para(val text: String) : Block()
    data class Bullet(val text: String, val ordered: Boolean, val index: Int) : Block()
    data class Code(val lang: String, val code: String) : Block()
    data class Table(val header: List<String>, val rows: List<List<String>>) : Block()
    data class Quote(val text: String) : Block()
    object Divider : Block()
}

fun isArabicDominant(text: String): Boolean {
    // Paragraph direction follows the first strong character (bidi rule),
    // so an Arabic sentence full of English names stays RTL.
    for (c in text) when {
        c in '\u0600'..'\u06FF' -> return true
        c in 'a'..'z' || c in 'A'..'Z' -> return false
    }
    return true
}

/**
 * Wrap opposite-direction runs in Unicode bidi isolates (FSI..PDI) so an
 * English name/number inside Arabic (or Arabic inside English) cannot flip
 * the order of the whole sentence.
 */
fun bidiIsolate(text: String): String {
    val arabic = isArabicDominant(text)
    val sb = StringBuilder()
    var i = 0
    while (i < text.length) {
        val c = text[i]
        val isLat = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9'
        val isAr = c in '\u0600'..'\u06FF'
        if ((arabic && isLat) || (!arabic && isAr)) {
            var j = i
            while (j < text.length) {
                val d = text[j]
                val lat = d in 'a'..'z' || d in 'A'..'Z' || d in '0'..'9' ||
                    d in "._-/@:#%+()[]" ||
                    // space inside an English phrase stays in the same isolate
                    // ("Android Studio" must not split and flip)
                    (d == ' ' && j + 1 < text.length &&
                        (text[j + 1] in 'a'..'z' || text[j + 1] in 'A'..'Z' ||
                            text[j + 1] in '0'..'9'))
                val ar = d in '\u0600'..'\u06FF' || d == ' '
                if (if (arabic) lat else ar) j++ else break
            }
            val run = text.substring(i, j).trimEnd()
            val tail = text.substring(i + run.length, j)
            sb.append('\u2068').append(run).append('\u2069').append(tail)
            i = j
        } else { sb.append(c); i++ }
    }
    return sb.toString()
}

private fun splitTableRow(line: String): List<String> =
    line.trim().trim('|').split('|').map { it.trim() }

private fun isTableSeparator(line: String): Boolean =
    line.contains('-') && line.all { it in "|-: " } && line.contains('|')

fun parseBlocks(raw: String): List<Block> {
    val blocks = mutableListOf<Block>()
    val lines = raw.replace("\r\n", "\n").lines()
    var i = 0
    val para = mutableListOf<String>()
    fun flushPara() {
        if (para.isNotEmpty()) {
            blocks.add(Block.Para(para.joinToString("\n").trim()))
            para.clear()
        }
    }
    while (i < lines.size) {
        val line = lines[i]
        val t = line.trim()
        when {
            t.startsWith("```") -> {
                flushPara()
                val lang = t.removePrefix("```").trim()
                val code = mutableListOf<String>()
                i++
                while (i < lines.size && !lines[i].trim().startsWith("```")) {
                    code.add(lines[i]); i++
                }
                blocks.add(Block.Code(lang, code.joinToString("\n")))
            }
            t.matches(Regex("#{1,6}\\s+.*")) -> {
                flushPara()
                val level = t.takeWhile { it == '#' }.length
                blocks.add(Block.Heading(level, t.drop(level).trim()))
            }
            t == "---" || t == "***" || t == "___" -> { flushPara(); blocks.add(Block.Divider) }
            t.startsWith("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1].trim()) -> {
                flushPara()
                val header = splitTableRow(t)
                val rows = mutableListOf<List<String>>()
                i += 2
                while (i < lines.size && lines[i].trim().startsWith("|")) {
                    rows.add(splitTableRow(lines[i])); i++
                }
                blocks.add(Block.Table(header, rows))
                continue
            }
            t.startsWith("> ") -> { flushPara(); blocks.add(Block.Quote(t.removePrefix("> ").trim())) }
            t.matches(Regex("[-*•]\\s+.*")) -> {
                flushPara()
                blocks.add(Block.Bullet(t.replace(Regex("^[-*•]\\s+"), ""), false, 0))
            }
            t.matches(Regex("\\d+[.)]\\s+.*")) -> {
                flushPara()
                val n = t.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
                blocks.add(Block.Bullet(t.replace(Regex("^\\d+[.)]\\s+"), ""), true, n))
            }
            t.isEmpty() -> flushPara()
            else -> para.add(line)
        }
        i++
    }
    flushPara()
    return blocks.ifEmpty { listOf(Block.Para(raw.trim())) }
}

/**
 * Strip inline markdown markers for plain display; bold/code handled by UI
 * spans. Raw URLs never break across the bubble: a bare link becomes its
 * short elegant title and the full address lives in the link card below.
 */
fun stripInline(text: String): String = text
    .replace(Regex("\\*\\*(.+?)\\*\\*"), "$1")
    .replace(Regex("__(.+?)__"), "$1")
    .replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)"), "$1")
    .replace(Regex("`([^`]+)`"), "$1")
    .replace(Regex("\\[([^\\]]+)]\\((https?://[^)]+)\\)"), "$1")
    .replace(Regex("https?://[^\\s<>\"'()\\[\\]]+")) { m ->
        "🔗 " + linkDisplayTitle(m.value.trimEnd('.', '،', ')', ']'), "")
    }

data class LinkRef(val url: String, val label: String, val host: String) {
    val isOnion: Boolean get() = host.endsWith(".onion")
    /** Short elegant card title; never a broken 56-char onion address. */
    val title: String get() = linkDisplayTitle(url, label)
    /** Short one-line address for the card; full URL stays copyable. */
    val address: String get() = linkDisplayAddress(url)
}

fun extractLinks(text: String): List<LinkRef> {
    val out = linkedMapOf<String, LinkRef>()
    Regex("\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)").findAll(text).forEach { m ->
        val url = m.groupValues[2].trimEnd('.', '،', ')')
        out[url] = LinkRef(url, m.groupValues[1], hostOf(url))
    }
    Regex("https?://[^\\s<>\"'()\\[\\]]+").findAll(text).forEach { m ->
        val url = m.value.trimEnd('.', '،', ')', ']')
        if (url !in out) out[url] = LinkRef(url, hostOf(url), hostOf(url))
    }
    // Bare www. addresses are links too (but not the www inside a full URL).
    Regex("(?<![\\w/.-])www\\.[^\\s<>\"'()\\[\\]]+").findAll(text).forEach { m ->
        val url = "https://" + m.value.trimEnd('.', '،', ',', ';', ':', '!', '?', ')', ']', '}')
        if (url !in out) out[url] = LinkRef(url, hostOf(url), hostOf(url))
    }
    return out.values.toList()
}

/**
 * One link embedded inside the agent's own words: [start]..[end] is the raw
 * span in the source text, [label] is what آرام reads (the Markdown label,
 * or a short elegant title for a bare address) and [url] is the full
 * address a tap opens. The link cards below the message stay as they were;
 * this only makes the words themselves blue, underlined and tappable.
 */
data class InlineLink(val start: Int, val end: Int, val label: String, val url: String)

fun inlineLinks(text: String): List<InlineLink> {
    // Links inside `code` spans stay literal code, never tappable.
    val codeRanges = Regex("`[^`]+`").findAll(text).map { it.range }.toList()
    val pattern = Regex(
        "\\[([^\\]]+)]\\((https?://[^)\\s]+)\\)" +
            "|(https?://[^\\s<>\"'()\\[\\]]+)" +
            "|(?<![\\w/.-])(www\\.[^\\s<>\"'()\\[\\]]+)")
    val out = mutableListOf<InlineLink>()
    for (m in pattern.findAll(text)) {
        if (codeRanges.any { m.range.first in it }) continue
        val mdLabel = m.groupValues[1]
        val mdUrl = m.groupValues[2]
        val bare = m.groupValues[3]
        val www = m.groupValues[4]
        when {
            mdUrl.isNotEmpty() -> out.add(InlineLink(
                m.range.first, m.range.last + 1,
                mdLabel.replace("**", "").replace("`", "").trim(),
                mdUrl.trimEnd('.', '،', ')')))
            bare.isNotEmpty() -> {
                val url = bare.trimEnd('.', '،', ',', ';', ':', '!', '?', ')', ']', '}', '»')
                if (url.length > 8) out.add(InlineLink(
                    m.range.first, m.range.first + url.length,
                    linkDisplayTitle(url, ""), url))
            }
            www.isNotEmpty() -> {
                val shown = www.trimEnd('.', '،', ',', ';', ':', '!', '?', ')', ']', '}', '»')
                if (shown.length > 4) out.add(InlineLink(
                    m.range.first, m.range.first + shown.length,
                    if (shown.length <= 38) shown else linkDisplayAddress("https://$shown"),
                    "https://$shown"))
            }
        }
    }
    return out
}

/** File-card size exactly like the reference: 512 B, 2.3kB, 85.5MB. */
fun formatFileSize(bytes: Long): String {
    if (bytes < 1000) return "$bytes B"
    val units = listOf("kB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = -1
    while (value >= 1000 && unit < units.lastIndex) { value /= 1000; unit++ }
    return String.format(java.util.Locale.US, "%.1f%s", value, units[unit])
}

/** File-card type label: the extension (YML), else the MIME subtype. */
fun fileTypeLabel(name: String, mime: String): String {
    val ext = name.substringAfterLast('.', "")
    if (ext.isNotBlank() && ext.length <= 8 && ext != name) return ext.uppercase()
    val sub = mime.substringAfter('/', "").removePrefix("x-")
    return sub.ifBlank { "file" }.uppercase()
}

/** Whether a file's own text can be previewed at the top of its card. */
fun isTextPreviewable(name: String, mime: String): Boolean {
    if (mime.startsWith("text/") || mime in setOf(
            "application/json", "application/xml", "application/x-yaml",
            "application/javascript", "application/x-sh")) return true
    return name.substringAfterLast('.', "").lowercase() in setOf(
        "txt", "md", "yml", "yaml", "json", "xml", "csv", "log", "ini",
        "toml", "properties", "gradle", "kts", "kt", "java", "py", "js",
        "ts", "html", "css", "sh", "sql", "c", "h", "cpp", "rs", "go",
        "rb", "php", "swift", "dart", "env", "gitignore", "pro", "conf")
}

/** First lines of a text file for its card preview, … when there is more. */
fun filePreviewText(content: String, maxLines: Int = 11): String {
    val lines = content.replace("\r\n", "\n").trimEnd().lines()
    val shown = lines.take(maxLines).joinToString("\n").trimEnd()
    return if (lines.size > maxLines) "$shown\n…" else shown
}

fun hostOf(url: String): String =
    url.removePrefix("https://").removePrefix("http://").substringBefore('/').removePrefix("www.")

/** Middle-truncate a long host, keeping a .onion suffix visible. */
fun shortHost(host: String): String = when {
    host.endsWith(".onion") -> {
        val label = host.removeSuffix(".onion").substringAfterLast('.')
        if (label.length <= 14) host
        else label.take(6) + "…" + label.takeLast(4) + ".onion"
    }
    host.length <= 30 -> host
    else -> host.take(14) + "…" + host.takeLast(12)
}

fun linkDisplayTitle(url: String, label: String): String {
    val host = hostOf(url)
    val clean = label.trim()
    if (clean.isNotBlank() && clean != host && clean != url &&
        !clean.startsWith("http")) return clean
    return if (host.endsWith(".onion")) "رابط Tor مخفي 🧅"
        else shortHost(host)
}

fun linkDisplayAddress(url: String): String {
    val scheme = if (url.startsWith("https://")) "https://" else "http://"
    val rest = url.removePrefix(scheme)
    val host = rest.substringBefore('/')
    val path = rest.removePrefix(host)
    val shortPath = when {
        path.isBlank() || path == "/" -> ""
        path.length <= 26 -> path
        else -> path.take(16) + "…" + path.takeLast(8)
    }
    return scheme + shortHost(host.removePrefix("www.")) + shortPath
}

/** Split a long reply into several chat messages at paragraph boundaries.
 *  Limit is generous (6000) so a normal long answer stays one message. */
fun splitReply(rawText: String, maxChars: Int = 6000): List<String> {
    val text = stripDsmlToolCalls(rawText)
    val t = text.trim()
    if (t.length <= maxChars) return if (t.isEmpty()) emptyList() else listOf(t)
    val parts = mutableListOf<String>()
    var current = StringBuilder()
    for (para in t.split(Regex("\n{2,}"))) {
        if (current.isNotEmpty() && current.length + para.length > maxChars) {
            parts.add(current.toString().trim()); current = StringBuilder()
        }
        if (para.length > maxChars && current.isEmpty()) {
            var rest = para
            while (rest.length > maxChars) {
                var cut = rest.lastIndexOf('\n', maxChars)
                if (cut < maxChars / 2) cut = rest.lastIndexOf(' ', maxChars)
                if (cut < maxChars / 2) cut = maxChars
                parts.add(rest.substring(0, cut).trim()); rest = rest.substring(cut).trim()
            }
            current.append(rest)
        } else {
            if (current.isNotEmpty()) current.append("\n\n")
            current.append(para)
        }
    }
    if (current.isNotBlank()) parts.add(current.toString().trim())
    return parts.filter { it.isNotBlank() }
}

/**
 * Attachment places stay separate, never mixed: photos only, videos only,
 * and files (documents/archives/audio/code — no photos or videos) only.
 * The camera option opens the camera itself to take a new photo.
 */
fun attachMimeTypes(kind: String): Array<String> = when (kind) {
    "images" -> arrayOf("image/*")
    "videos" -> arrayOf("video/*")
    else -> arrayOf("application/*", "text/*", "audio/*", "font/*", "model/*")
}

/** Auto-approval on: the agent acts directly, no allow/deny card at all. */
fun shouldShowApproval(autoApprove: Boolean): Boolean = !autoApprove

/**
 * Muse-style approval request, in Crow's own words: a clear question, a
 * precise description of what the agent will do, and a details box with
 * label/value rows (action, account, repository, file, content…). Callers
 * may embed exact rows as lines starting with "▸ label: value"; without
 * them, rows are derived from the title/detail so every request is exact.
 */
data class ApprovalView(
    val question: String,
    val description: String,
    val rows: List<Pair<String, String>>,
    val service: String
)

fun approvalView(title: String, detail: String): ApprovalView {
    val lines = detail.lines()
    val rows = mutableListOf<Pair<String, String>>()
    val descLines = mutableListOf<String>()
    for (line in lines) {
        val t = line.trimStart()
        if (t.startsWith("▸ ")) {
            val body = t.removePrefix("▸ ")
            val label = body.substringBefore(": ", "").trim()
            val value = body.substringAfter(": ", "").trim()
            if (label.isNotBlank() && value.isNotBlank()) rows.add(label to value)
        } else if (rows.isEmpty()) descLines.add(line)
        else {
            // Multi-line content/code continues the last row's value.
            val last = rows.last()
            rows[rows.lastIndex] = last.first to (last.second + "\n" + line)
        }
    }
    var description = descLines.joinToString("\n").trim()
    if (description.isBlank() || description == title)
        description = "الغراب يريد تنفيذ هذا الإجراء الآن: $title"
    if (rows.isEmpty()) {
        rows.add("الإجراء" to title)
        if (detail.isNotBlank() && detail.trim() != title)
            rows.add("ما سيفعله الغراب" to detail.trim())
        Regex("https?://[^\\s<>\"'()\\[\\]]+").find(detail)?.let {
            rows.add("الرابط" to it.value.trimEnd('.', '،', ')'))
        }
        Regex("(?:/[\\w.\\-]+)+/?").find(detail)?.let {
            if (it.value.length > 3) rows.add("الملف / المسار" to it.value)
        }
    }
    val hay = (title + " " + detail).lowercase()
    val service = when {
        "github" in hay -> "GitHub"
        "mcp" in hay -> "MCP"
        "linux" in hay || "terminal" in hay -> "Linux"
        "browser" in hay || "account" in hay || "http" in hay -> "موقع"
        "computer" in hay || "file" in hay || "ملف" in hay -> "كمبيوتر الغراب"
        else -> "الغراب"
    }
    // 1.65 gate card: Crow's own question sits above the card,
    // exactly as he asked it; ordinary approvals keep theirs.
    val question = if (crow165IsGateCardTitle(title))
        descLines.firstOrNull()?.trim()?.ifBlank { null }
            ?: "بوابة وقفتني بنص الشغل، شنو قرارك؟"
    else if (service == "GitHub")
        "هل تريد السماح للغراب بتنفيذ هذا الإجراء في حسابك على GitHub؟"
    else "هل تريد السماح للغراب بتنفيذ هذا الإجراء؟"
    if (crow165IsGateCardTitle(title) && description == question)
        description = "اضغط «السماح» أو «رفض» وراح تنرسل رسالتك " +
            "داخل الشات لحالها وأنفذ بناءً عليها فوراً."
    return ApprovalView(question, description, rows, service)
}

/** Activity label for the smart status line; several can be active at once. */
fun activityLabel(key: String): String = when (key) {
    "writing" -> "يكتب"
    "verifying" -> "يتأكد"
    "checking" -> "يفحص"
    "waiting" -> "ينتظر"
    "waiting-model" -> "يفحص وينتظر اكتمال الرد"
    "waiting-approval" -> "ينتظر موافقتك"
    "waiting-login" -> "ينتظر تسجيل دخولك"
    "analyzing" -> "يحلل"
    "generating" -> "يُولّد"
    "searching" -> "يبحث"
    "thinking" -> "يفكّر"
    "reading" -> "يقرأ"
    "executing" -> "ينفّذ"
    "waiting-network" -> "ينتظر عودة النت ويستأنف مهمته تلقائياً"
    else -> key
}

fun statusLine(active: Collection<String>): String {
    if (active.isEmpty()) return "متصل"
    val labels = active.map { activityLabel(it) }.distinct()
    return labels.joinToString(" و") + "…"  // 1.73: state only
}

/** Which activity a tool belongs to (for the smart status line). */
fun activityForTool(name: String): String = when {
    name == "model_conversation" -> "waiting"
    name.startsWith("create_") -> "generating"
    name in setOf("web_search", "deep_search", "github_repo_search", "github_code_search",
        "arxiv_search", "crossref_search", "hackernews_search", "stackoverflow_search",
        "wiki_summary", "cve_lookup", "package_info") -> "searching"
    name in setOf("analyze_file", "analyze_code", "strings_extract", "file_type",
        "security_headers", "password_strength", "text_diff") -> "analyzing"
    name in setOf("web_fetch", "computer_read", "github_get_file", "wayback_lookup",
        "redirect_chain", "github_repo_info", "github_user_info", "github_issues",
        "github_releases") -> "reading"
    name in setOf("self_verify", "account_status", "vpn_check", "tor_check",
        "github_me", "github_actions_log", "github_build_repair",
        "github_watch_build", "system_status", "computer_info") ||
        name.endsWith("_check") || name.endsWith("_status") -> "verifying"
    name in setOf("dns_lookup", "rdap_domain", "rdap_ip", "ip_info", "http_headers",
        "tls_check", "port_check", "cert_transparency", "email_check",
        "github_list_repos", "github_list_commits", "security_headers",
        "analyze_error") -> "checking"
    else -> "executing"
}
