package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.zip.ZipInputStream
import javax.net.ssl.SSLSocketFactory
import kotlin.math.ln

/**
 * Professional free services for الغراب: code, reverse engineering and
 * authorized cybersecurity analysis. Local tools need no key at all; network
 * tools use free no-key public endpoints verified live before adoption
 * (dns.google, RDAP, ipwho.is, CIRCL CVE, PyPI, npm, GitHub search, Wikipedia).
 * Defensive/authorized use only: no bypassing logins, CAPTCHA or paywalls,
 * and private/internal hosts are refused.
 */

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

fun hashText(text: String): String {
    val b = text.toByteArray(Charsets.UTF_8)
    fun h(algo: String) = MessageDigest.getInstance(algo).digest(b)
        .joinToString("") { "%02x".format(it) }
    return "MD5: ${h("MD5")}\nSHA-1: ${h("SHA-1")}\nSHA-256: ${h("SHA-256")}\nSHA-512: ${h("SHA-512")}"
}

fun encodeDecode(op: String, text: String): String = try {
    when (op.lowercase()) {
        "base64_encode" -> Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8))
        "base64_decode" -> String(Base64.getDecoder().decode(text.trim()), Charsets.UTF_8)
        "hex_encode" -> text.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
        "hex_decode" -> String(text.trim().replace(" ", "").chunked(2)
            .map { it.toInt(16).toByte() }.toByteArray(), Charsets.UTF_8)
        "url_encode" -> URLEncoder.encode(text, "UTF-8")
        "url_decode" -> java.net.URLDecoder.decode(text, "UTF-8")
        "rot13" -> text.map { c -> when (c) {
            in 'a'..'z' -> 'a' + (c - 'a' + 13) % 26
            in 'A'..'Z' -> 'A' + (c - 'A' + 13) % 26
            else -> c } }.joinToString("")
        "jwt_decode" -> {
            val parts = text.trim().split(".")
            if (parts.size < 2) "ليس JWT صالحاً (يحتاج أجزاء مفصولة بنقاط)."
            else {
                fun part(p: String): String {
                    val pad = "=".repeat((4 - p.length % 4) % 4)
                    return String(Base64.getUrlDecoder().decode(p + pad), Charsets.UTF_8)
                }
                "Header: ${part(parts[0])}\nPayload: ${part(parts[1])}\n" +
                    "(فك ترميز فقط دون تحقق من التوقيع — لا تثق بالمحتوى قبل التحقق.)"
            }
        }
        else -> "عملية غير معروفة: $op (base64_encode/base64_decode/hex_encode/hex_decode/url_encode/url_decode/rot13/jwt_decode)"
    }
} catch (e: Throwable) { "تعذّر $op: ${e.message ?: e.javaClass.simpleName}" }

fun entropyOf(bytes: ByteArray): Double {
    if (bytes.isEmpty()) return 0.0
    val counts = IntArray(256)
    bytes.forEach { counts[it.toInt() and 0xFF]++ }
    var e = 0.0
    counts.forEach { c -> if (c > 0) { val p = c.toDouble() / bytes.size; e -= p * (ln(p) / ln(2.0)) } }
    return e
}

fun extractStrings(bytes: ByteArray, minLen: Int = 5, limit: Int = 60): List<String> {
    val out = mutableListOf<String>(); val sb = StringBuilder()
    fun flush() { if (sb.length >= minLen) out.add(sb.toString()); sb.clear() }
    for (byte in bytes) {
        val c = byte.toInt() and 0xFF
        if (c in 32..126) sb.append(c.toChar()) else flush()
        if (out.size >= limit) break
    }
    flush()
    return out.take(limit)
}

fun magicType(bytes: ByteArray): String {
    fun starts(vararg v: Int) = bytes.size >= v.size && v.indices.all { (bytes[it].toInt() and 0xFF) == v[it] }
    return when {
        starts(0x7F, 0x45, 0x4C, 0x46) -> "ELF (لينكس/أندرويد native)"
        starts(0x4D, 0x5A) -> "PE/EXE/DLL (ويندوز)"
        starts(0x50, 0x4B, 0x03, 0x04) -> "ZIP/APK/JAR"
        starts(0x64, 0x65, 0x78, 0x0A) -> "DEX (أندرويد)"
        starts(0x25, 0x50, 0x44, 0x46) -> "PDF"
        starts(0x89, 0x50, 0x4E, 0x47) -> "PNG"
        starts(0xFF, 0xD8, 0xFF) -> "JPEG"
        starts(0x47, 0x49, 0x46) -> "GIF"
        starts(0x1F, 0x8B) -> "GZIP"
        starts(0xCA, 0xFE, 0xBA, 0xBE) -> "Java class / Mach-O fat"
        starts(0xFE, 0xED, 0xFA, 0xCE) || starts(0xFE, 0xED, 0xFA, 0xCF) -> "Mach-O"
        bytes.take(512).all { (it.toInt() and 0xFF) in 9..13 || (it.toInt() and 0xFF) in 32..126 } -> "نصي على الأرجح"
        else -> "ثنائي غير معروف التوقيع"
    }
}

/** Static analysis of a file آرام owns/uploaded: hashes, type, entropy, strings, APK/ELF/PE structure. */
fun analyzeBytes(name: String, bytes: ByteArray): String {
    val sb = StringBuilder()
    sb.append("تحليل ثابت لملف «$name» (${bytes.size} بايت)\n")
    sb.append("النوع من التوقيع: ${magicType(bytes)}\n")
    sb.append("SHA-256: ${sha256Hex(bytes)}\n")
    sb.append("MD5: ${MessageDigest.getInstance("MD5").digest(bytes).joinToString("") { "%02x".format(it) }}\n")
    val ent = entropyOf(bytes)
    sb.append("الإنتروبيا: ${"%.2f".format(ent)}/8" +
        (if (ent > 7.2) " (عالية: مضغوط أو مشفّر/معبّأ غالباً)" else "") + "\n")
    when {
        bytes.size >= 20 && magicType(bytes).startsWith("ELF") -> {
            val cls = if ((bytes[4].toInt() and 0xFF) == 2) "64-bit" else "32-bit"
            val endian = if ((bytes[5].toInt() and 0xFF) == 2) "big-endian" else "little-endian"
            val machine = (bytes[18].toInt() and 0xFF) or ((bytes[19].toInt() and 0xFF) shl 8)
            val arch = when (machine) { 0x28 -> "ARM"; 0xB7 -> "AArch64"; 0x3E -> "x86-64"; 0x03 -> "x86"; else -> "machine=$machine" }
            sb.append("ELF: $cls، $endian، المعمارية $arch\n")
        }
        bytes.size >= 64 && magicType(bytes).startsWith("PE") -> {
            val peOff = (bytes[60].toInt() and 0xFF) or ((bytes[61].toInt() and 0xFF) shl 8) or
                ((bytes[62].toInt() and 0xFF) shl 16) or ((bytes[63].toInt() and 0xFF) shl 24)
            sb.append("PE header offset: $peOff")
            if (peOff + 6 < bytes.size) {
                val machine = (bytes[peOff + 4].toInt() and 0xFF) or ((bytes[peOff + 5].toInt() and 0xFF) shl 8)
                val sections = (bytes[peOff + 6].toInt() and 0xFF) or ((bytes[peOff + 7].toInt() and 0xFF) shl 8)
                sb.append("، machine=0x${machine.toString(16)}، عدد الأقسام $sections")
            }
            sb.append("\n")
        }
        magicType(bytes).startsWith("ZIP") -> {
            val names = mutableListOf<String>()
            try {
                ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                    var e = zip.nextEntry
                    while (e != null && names.size < 400) { names.add(e.name); e = zip.nextEntry }
                }
            } catch (ex: Throwable) { sb.append("تعذّرت قراءة بنية ZIP: ${ex.message}\n") }
            if (names.isNotEmpty()) {
                sb.append("مدخلات ZIP: ${names.size}\n")
                if (names.any { it == "AndroidManifest.xml" }) {
                    sb.append("APK: AndroidManifest.xml موجود، ملفات DEX: " +
                        "${names.count { it.endsWith(".dex") }}، مكتبات native: " +
                        "${names.count { it.endsWith(".so") }}، شهادات: " +
                        "${names.filter { it.startsWith("META-INF/") && (it.endsWith(".RSA") || it.endsWith(".DSA") || it.endsWith(".EC")) }}\n")
                }
                sb.append("أمثلة مدخلات: ${names.take(25).joinToString("، ")}\n")
            }
        }
    }
    val strings = extractStrings(bytes)
    if (strings.isNotEmpty())
        sb.append("سلاسل نصية مستخرجة (أول ${strings.size}):\n" + strings.joinToString("\n") { "- $it" })
    return sb.toString().take(14000)
}

fun regexTest(pattern: String, text: String): String = try {
    val matches = Regex(pattern).findAll(text).take(30).toList()
    if (matches.isEmpty()) "لا مطابقات للنمط «$pattern»."
    else "${matches.size} مطابقة:\n" + matches.joinToString("\n") { m ->
        "- «${m.value}» @${m.range.first}" +
            if (m.groupValues.size > 1) " مجموعات: ${m.groupValues.drop(1)}" else "" }
} catch (e: Throwable) { "نمط غير صالح: ${e.message}" }

fun jsonTool(action: String, text: String): String = try {
    val trimmed = text.trim()
    val value: Any = if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
    when (action.lowercase()) {
        "validate" -> "JSON صالح ✓ (" + (if (value is JSONArray) "${value.length()} عنصراً"
            else "${(value as JSONObject).length()} مفتاحاً") + ")"
        "minify" -> value.toString()
        else -> if (value is JSONArray) value.toString(2) else (value as JSONObject).toString(2)
    }
} catch (e: Throwable) { "JSON غير صالح: ${e.message}" }

fun generateSecret(kind: String, length: Int): String {
    val rnd = SecureRandom()
    return when (kind.lowercase()) {
        "uuid" -> java.util.UUID.randomUUID().toString()
        "pin" -> (1..length.coerceIn(4, 12)).map { rnd.nextInt(10) }.joinToString("")
        "hex" -> ByteArray(length.coerceIn(8, 64)).apply { rnd.nextBytes(this) }
            .joinToString("") { "%02x".format(it) }
        else -> {
            val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#%^&*-_=+"
            (1..length.coerceIn(8, 64)).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        }
    }
}

object ProNet {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun dnsLookup(name: String, type: String): String {
        val t = type.uppercase().ifBlank { "A" }
        val (code, body) = Http.request(
            "https://dns.google/resolve?name=${enc(name)}&type=${enc(t)}",
            headers = mapOf("Accept" to "application/dns-json"), timeoutMs = 20000)
        if (code != 200) return "فشل DNS (HTTP $code) لـ$name"
        val o = JSONObject(body)
        val answers = o.optJSONArray("Answer")
        if (answers == null || answers.length() == 0)
            return "لا سجلات $t لـ$name (Status=${o.optInt("Status")})."
        return "سجلات $t لـ$name (عبر dns.google):\n" + (0 until answers.length()).joinToString("\n") {
            val a = answers.getJSONObject(it)
            "- ${a.optString("data")} (TTL ${a.optInt("TTL")})" }
    }

    suspend fun rdapDomain(domain: String): String {
        val (code, body) = Http.request("https://rdap.org/domain/${enc(domain)}",
            headers = mapOf("Accept" to "application/rdap+json"), timeoutMs = 25000)
        if (code != 200) return "فشل RDAP (HTTP $code) لـ$domain"
        val o = JSONObject(body)
        val events = o.optJSONArray("events")
        val ev = if (events == null) "" else (0 until events.length()).joinToString("\n") {
            val e = events.getJSONObject(it); "- ${e.optString("eventAction")}: ${e.optString("eventDate")}" }
        val ns = o.optJSONArray("nameservers")
        val nss = if (ns == null) "" else (0 until ns.length()).joinToString("، ") {
            ns.getJSONObject(it).optString("ldhName") }
        return "RDAP $domain\nالحالة: ${o.optJSONArray("status")}\nالأحداث:\n$ev\nخوادم الأسماء: $nss"
    }

    suspend fun ipInfo(ip: String): String {
        val target = ip.trim()
        if (target.isNotBlank() && withContext(Dispatchers.IO) { isPrivateHost(target) })
            return "محظور: عنوان داخلي/خاص."
        val (code, body) = Http.request("https://ipwho.is/${enc(target)}", timeoutMs = 20000)
        if (code != 200) return "فشل معلومات IP (HTTP $code)"
        val o = JSONObject(body)
        if (!o.optBoolean("success", true)) return "لا معلومات عن $target: ${o.optString("message")}"
        val conn = o.optJSONObject("connection")
        return "IP ${o.optString("ip")} (${o.optString("type")})\n" +
            "البلد: ${o.optString("country")}، المنطقة: ${o.optString("region")}، المدينة: ${o.optString("city")}\n" +
            "المزوّد: ${conn?.optString("isp")} / ${conn?.optString("org")} (ASN ${conn?.optInt("asn")})\n" +
            "المنطقة الزمنية: ${o.optJSONObject("timezone")?.optString("id")}"
    }

    suspend fun httpHeaders(url: String): String = withContext(Dispatchers.IO) {
        val u = try { URL(url) } catch (e: Exception) { return@withContext "رابط غير صالح." }
        if (u.protocol !in listOf("http", "https")) return@withContext "فقط http/https."
        if (isPrivateHost(u.host)) return@withContext "محظور: عنوان داخلي/خاص."
        val conn = u.openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 20000; conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TheCrow/1.4")
        try {
            val code = conn.responseCode
            val headers = conn.headerFields.entries.joinToString("\n") { (k, v) ->
                "${k ?: "Status"}: ${v.joinToString(", ")}" }
            "HTTP $code من $url\n$headers".take(8000)
        } finally { conn.disconnect() }
    }

    suspend fun tlsCheck(host: String, port: Int): String = withContext(Dispatchers.IO) {
        val h = host.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (h.isBlank() || isPrivateHost(h)) return@withContext "محظور أو مضيف غير صالح: $host"
        val p = if (port in 1..65535) port else 443
        val socket = SSLSocketFactory.getDefault().createSocket() as javax.net.ssl.SSLSocket
        socket.soTimeout = 20000
        socket.connect(java.net.InetSocketAddress(h, p), 20000)
        socket.startHandshake()
        val session = socket.session
        val cert = session.peerCertificates.firstOrNull() as? X509Certificate
        val result = buildString {
            append("TLS $h:$p\nالبروتوكول: ${session.protocol}، التشفير: ${session.cipherSuite}\n")
            if (cert != null) {
                append("الشهادة لـ: ${cert.subjectX500Principal.name}\n")
                append("المُصدِر: ${cert.issuerX500Principal.name}\n")
                append("صالحة من ${cert.notBefore} إلى ${cert.notAfter}\n")
                append("أسماء بديلة: ${cert.subjectAlternativeNames?.map { it.getOrNull(1) } ?: "لا"}\n")
                try { cert.checkValidity(); append("الصلاحية الزمنية: سارية ✓") }
                catch (e: Exception) { append("الصلاحية الزمنية: غير سارية ✗ (${e.message})") }
            }
        }
        socket.close()
        result
    }

    suspend fun cveLookup(id: String): String {
        val cve = id.trim().uppercase()
        if (!Regex("CVE-\\d{4}-\\d{4,}").matches(cve)) return "صيغة CVE غير صالحة: $id (مثال CVE-2021-44228)"
        val (code, body) = Http.request("https://cve.circl.lu/api/cve/${enc(cve)}", timeoutMs = 25000)
        if (code != 200) return "فشل جلب $cve (HTTP $code)"
        val o = JSONObject(body)
        val containers = o.optJSONObject("containers")
        val cna = containers?.optJSONObject("cna")
        val title = cna?.optString("title") ?: ""
        val descs = cna?.optJSONArray("descriptions")
        val desc = if (descs != null && descs.length() > 0)
            descs.getJSONObject(0).optString("value") else ""
        val metrics = cna?.optJSONArray("metrics")?.toString()?.take(600) ?: ""
        return "$cve (عبر CIRCL، مصدر مجاني)\n$title\n${desc.take(1500)}\nالمقاييس: $metrics"
    }

    suspend fun packageInfo(ecosystem: String, name: String): String {
        val eco = ecosystem.lowercase()
        return when (eco) {
            "pypi", "python" -> {
                val (code, body) = Http.request("https://pypi.org/pypi/${enc(name)}/json", timeoutMs = 25000)
                if (code != 200) "حزمة PyPI غير موجودة أو فشل (HTTP $code): $name"
                else {
                    val info = JSONObject(body).optJSONObject("info")
                    "PyPI ${info?.optString("name")} ${info?.optString("version")}\n" +
                        "${info?.optString("summary")}\nالرخصة: ${info?.optString("license")}\n" +
                        "الصفحة: ${info?.optString("home_page") ?: info?.optString("project_url")}"
                }
            }
            "npm", "node", "javascript" -> {
                val (code, body) = Http.request("https://registry.npmjs.org/${enc(name)}/latest", timeoutMs = 25000)
                if (code != 200) "حزمة npm غير موجودة أو فشل (HTTP $code): $name"
                else {
                    val o = JSONObject(body)
                    "npm ${o.optString("name")} ${o.optString("version")}\n${o.optString("description")}\n" +
                        "الرخصة: ${o.optString("license")}\nالصفحة: ${o.optString("homepage")}"
                }
            }
            "maven", "java", "kotlin" -> {
                val (code, body) = Http.request(
                    "https://search.maven.org/solrsearch/select?q=${enc(name)}&rows=5&wt=json", timeoutMs = 25000)
                if (code != 200) "فشل بحث Maven (HTTP $code)"
                else {
                    val docs = JSONObject(body).optJSONObject("response")?.optJSONArray("docs")
                    if (docs == null || docs.length() == 0) "لا نتائج Maven عن $name"
                    else "نتائج Maven عن $name:\n" + (0 until docs.length()).joinToString("\n") {
                        val d = docs.getJSONObject(it)
                        "- ${d.optString("g")}:${d.optString("a")}:${d.optString("latestVersion")}" }
                }
            }
            else -> "نظام حزم غير مدعوم: $ecosystem (pypi/npm/maven)"
        }
    }

    suspend fun githubRepoSearch(query: String, token: String,
                                 viaTor: Boolean = false): String {
        val headers = mutableMapOf("Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28")
        if (token.isNotBlank()) headers["Authorization"] = "Bearer $token"
        val (code, body) = Http.request(
            "https://api.github.com/search/repositories?q=${enc(query)}&sort=stars&per_page=8",
            headers = headers, timeoutMs = if (viaTor) 45000 else 25000,
            viaTor = viaTor)
        if (code != 200) return "فشل بحث GitHub (HTTP $code): ${body.take(300)}"
        val items = JSONObject(body).optJSONArray("items")
        if (items == null || items.length() == 0) return "لا مستودعات مطابقة لـ«$query»."
        return "مستودعات GitHub عن «$query» (الأعلى نجوماً):\n" + (0 until items.length()).joinToString("\n") {
            val o = items.getJSONObject(it)
            "- ${o.optString("full_name")} ★${o.optInt("stargazers_count")} ${o.optString("language")}\n" +
                "  ${o.optString("description")}\n  ${o.optString("html_url")}" }
    }

    suspend fun wikiSummary(title: String, lang: String,
                            viaTor: Boolean = false): String {
        val l = lang.lowercase().ifBlank { "ar" }
        val (code, body) = Http.request(
            "https://$l.wikipedia.org/api/rest_v1/page/summary/${enc(title.replace(' ', '_'))}",
            headers = mapOf("Accept" to "application/json"),
            timeoutMs = if (viaTor) 45000 else 20000, viaTor = viaTor)
        if (code != 200) return "لا ملخص ويكيبيديا ($l) عن «$title» (HTTP $code)."
        val o = JSONObject(body)
        return "${o.optString("title")}\n${o.optString("extract")}\n" +
            "المصدر: ${o.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page")}"
    }
}

/** Analyze a file inside الغراب's computer (path guarded by Computer.resolve rules). */
fun analyzeWorkspaceFile(root: File, path: String): String {
    val f = File(root, path.removePrefix("/")).canonicalFile
    require(f.path.startsWith(root.canonicalFile.path)) { "مسار خارج مساحة العمل" }
    if (!f.isFile) return "لا ملف: $path"
    // Stream: full-file SHA-256 with bounded memory, structure from first 8MB.
    val digest = MessageDigest.getInstance("SHA-256")
    val head = java.io.ByteArrayOutputStream()
    f.inputStream().buffered().use { input ->
        val buffer = ByteArray(1024 * 1024); var read = input.read(buffer)
        while (read > 0) {
            digest.update(buffer, 0, read)
            if (head.size() < 8 * 1024 * 1024)
                head.write(buffer, 0, minOf(read, 8 * 1024 * 1024 - head.size()))
            read = input.read(buffer)
        }
    }
    val fullHash = digest.digest().joinToString("") { "%02x".format(it) }
    return analyzeBytes(f.name, head.toByteArray()) +
        "\nحجم الملف الكامل: ${f.length()} بايت\nSHA-256 للملف كاملاً: $fullHash" +
        if (f.length() > head.size()) "\n[البنية والسلاسل من أول 8MB فقط حفاظاً على الذاكرة]" else ""
}

val PRO_SERVICES_LIST = """
عندي أكثر من 80 أداة حقيقية شغالة أستعملها فعلياً أثناء عملي، مو ديكور:
• بحث عميق: بحث متعدد المصادر، ويب، GitHub مستودعات وكود ومستخدمين وقضايا وإصدارات، Hacker News، arXiv، Crossref، Stack Overflow، ويكيبيديا، أرشيف الإنترنت، سلسلة تحويلات.
• كود: حزم PyPI/npm/Maven/pub/NuGet/RubyGems، تحليل وفهم كود، Regex، JSON، فروق نصوص، cron، ألوان، طوابع زمنية، ترجمة، QR، توليد أسرار وUUID، ترميز وفك Base64/Hex/URL/ROT13/JWT، بصمات MD5/SHA، قوة كلمة سر.
• هندسة عكسية: تحليل ثابت لملفاتك (APK/ELF/PE/DEX/ZIP): بصمات، إنتروبيا، سلاسل نصية، نوع من التوقيع، بنية APK وDEX والمكتبات والشهادات، معمارية ELF وأقسام PE.
• أمن سيبراني دفاعي ومصرّح: DNS، RDAP نطاق وIP، معلومات IP، ترويسات HTTP وتقييم أمانها، شهادة TLS، نطاقات فرعية من شهادات الشفافية، فحص منفذ واحد مصرّح، CVE، فحص بريد وMX.
• حاسوب وGitHub: ملفات وتيرمنال وذاكرة ودروس أخطاء، قراءة وكتابة ورفع وإنشاء مستودعات وفروع بموافقتك أو موافقتك الدائمة.
• وسائط وملفات: صورة وفيديو موثّقا الموضوع بالوسوم يظهران وحدهما، نموذج 3D تفاعلي وملفه، صوت، ملفات، رؤية صور وفيديوهات بوسوم ML Kit على الجهاز وتحليل PDF ومرفقات وروابط، تقسيم وتنزيل ملفات كبيرة، ضغط وفك ZIP.
• VPN/Tor/جدولة: VPN OpenVPN حقيقي ببطاقة دول وشارة وإلغاء وتحقق IP، Tor مدمج داخل التطبيق ببطاقة تحقق وتصفح مشروع، وجدولة مهام بساعة/يوم تنفذ بالتوقيت.
• وسائط موسعة: أكثر من 20 أداة صور وفيديو مجانية/مجانية الحصة بتبديل تلقائي، ورؤية صور حقيقية تعرّف المحتوى والمشاهير الواضحين.
• بناء ومنصات: نظام أندرويد ستوديو يبني مشروع تطبيق وAPK عبر GitHub Actions عند الربط، تنزيل يوتيوب فيديو/صوت، وتصفح محتوى عام في X وفيسبوك وإنستا وتيليغرام وتيك توك دون ربط.
اطلب أي خدمة بصياغتك وأنفذها فعلياً.
""".trimIndent()

/** Procedural 3D mesh generated locally for free: OBJ model + standalone HTML viewer. */
data class Mesh3D(val name: String, val vertices: List<FloatArray>, val faces: List<IntArray>)

fun generateMesh(prompt: String): Mesh3D {
    val p = prompt.lowercase()
    val verts = mutableListOf<FloatArray>(); val faces = mutableListOf<IntArray>()
    fun quad(a: Int, b: Int, c: Int, d: Int) { faces.add(intArrayOf(a, b, c)); faces.add(intArrayOf(a, c, d)) }
    when {
        listOf("كرة", "sphere", "ball", "قمر", "moon", "كوكب", "planet").any { p.contains(it) } -> {
            val rings = 18; val segs = 28
            for (i in 0..rings) {
                val phi = Math.PI * i / rings
                for (j in 0 until segs) {
                    val th = 2 * Math.PI * j / segs
                    verts.add(floatArrayOf(
                        (kotlin.math.sin(phi) * kotlin.math.cos(th)).toFloat(),
                        kotlin.math.cos(phi).toFloat(),
                        (kotlin.math.sin(phi) * kotlin.math.sin(th)).toFloat()))
                }
            }
            for (i in 0 until rings) for (j in 0 until segs) {
                val a = i * segs + j; val b = i * segs + (j + 1) % segs
                quad(a, b, b + segs, a + segs)
            }
            return Mesh3D("sphere", verts, faces)
        }
        listOf("هرم", "pyramid").any { p.contains(it) } -> {
            verts.addAll(listOf(
                floatArrayOf(-1f, -0.7f, -1f), floatArrayOf(1f, -0.7f, -1f),
                floatArrayOf(1f, -0.7f, 1f), floatArrayOf(-1f, -0.7f, 1f),
                floatArrayOf(0f, 1.1f, 0f)))
            faces.addAll(listOf(intArrayOf(0, 1, 4), intArrayOf(1, 2, 4),
                intArrayOf(2, 3, 4), intArrayOf(3, 0, 4), intArrayOf(0, 2, 1), intArrayOf(0, 3, 2)))
            return Mesh3D("pyramid", verts, faces)
        }
        listOf("جبل", "terrain", "أرض", "landscape", "وادي").any { p.contains(it) } -> {
            val n = 28; val rnd = kotlin.random.Random(prompt.hashCode().toLong())
            val heights = Array(n + 1) { FloatArray(n + 1) { rnd.nextFloat() } }
            repeat(3) {
                for (i in 1 until n) for (j in 1 until n)
                    heights[i][j] = (heights[i][j] + heights[i-1][j] + heights[i+1][j] +
                        heights[i][j-1] + heights[i][j+1]) / 5f
            }
            for (i in 0..n) for (j in 0..n)
                verts.add(floatArrayOf(i * 2f / n - 1f, heights[i][j] * 1.1f - 0.5f, j * 2f / n - 1f))
            for (i in 0 until n) for (j in 0 until n) {
                val a = i * (n + 1) + j; quad(a, a + 1, a + n + 2, a + n + 1)
            }
            return Mesh3D("terrain", verts, faces)
        }
        listOf("حلقة", "torus", "دونات", "donut").any { p.contains(it) } -> {
            val rings = 24; val segs = 14; val bigR = 0.72f; val smallR = 0.30f
            for (i in 0 until rings) {
                val u = 2 * Math.PI * i / rings
                for (j in 0 until segs) {
                    val v = 2 * Math.PI * j / segs
                    verts.add(floatArrayOf(
                        ((bigR + smallR * kotlin.math.cos(v)) * kotlin.math.cos(u)).toFloat(),
                        (smallR * kotlin.math.sin(v)).toFloat(),
                        ((bigR + smallR * kotlin.math.cos(v)) * kotlin.math.sin(u)).toFloat()))
                }
            }
            for (i in 0 until rings) for (j in 0 until segs) {
                val a = i * segs + j; val b = ((i + 1) % rings) * segs + j
                val c = ((i + 1) % rings) * segs + (j + 1) % segs; val d = i * segs + (j + 1) % segs
                quad(a, b, c, d)
            }
            return Mesh3D("torus", verts, faces)
        }
        listOf("دجاجة", "chicken", "hen", "ديك", "rooster", "بقرة", "cow", "كلب", "dog",
            "قطة", "cat", "حصان", "horse", "خروف", "sheep", "طائر", "bird", "بطة", "duck")
            .any { p.contains(it) } -> {
            fun ellipsoid(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float) {
                val base = verts.size; val rings = 12; val segs = 18
                for (i in 0..rings) {
                    val phi = Math.PI * i / rings
                    for (j in 0 until segs) {
                        val th = 2 * Math.PI * j / segs
                        verts.add(floatArrayOf(
                            cx + (rx * kotlin.math.sin(phi) * kotlin.math.cos(th)).toFloat(),
                            cy + (ry * kotlin.math.cos(phi)).toFloat(),
                            cz + (rz * kotlin.math.sin(phi) * kotlin.math.sin(th)).toFloat()))
                    }
                }
                for (i in 0 until rings) for (j in 0 until segs) {
                    val a = base + i * segs + j; val b = base + i * segs + (j + 1) % segs
                    quad(a, b, b + segs, a + segs)
                }
            }
            val bird = listOf("دجاجة", "chicken", "hen", "ديك", "rooster", "طائر", "bird", "بطة", "duck")
                .any { p.contains(it) }
            ellipsoid(0f, 0f, 0f, 0.85f, 0.62f, 0.55f)            // body
            ellipsoid(0.78f, 0.52f, 0f, 0.32f, 0.30f, 0.28f)      // head
            ellipsoid(-0.82f, 0.38f, 0f, 0.42f, 0.34f, 0.16f)     // tail
            if (bird) {
                ellipsoid(-0.05f, 0.10f, 0.58f, 0.62f, 0.14f, 0.34f)  // wing R
                ellipsoid(-0.05f, 0.10f, -0.58f, 0.62f, 0.14f, 0.34f) // wing L
                ellipsoid(0.78f, 0.86f, 0f, 0.16f, 0.12f, 0.08f)      // comb
            } else {
                ellipsoid(0.62f, 0.82f, 0.30f, 0.10f, 0.22f, 0.08f)   // ear/horn R
                ellipsoid(0.62f, 0.82f, -0.30f, 0.10f, 0.22f, 0.08f)  // ear/horn L
            }
            // beak / muzzle cone
            val coneBase = verts.size
            verts.addAll(listOf(
                floatArrayOf(1.04f, 0.58f, 0.10f), floatArrayOf(1.04f, 0.58f, -0.10f),
                floatArrayOf(1.04f, 0.40f, 0f), floatArrayOf(1.48f, 0.48f, 0f)))
            faces.addAll(listOf(
                intArrayOf(coneBase, coneBase + 1, coneBase + 3),
                intArrayOf(coneBase + 1, coneBase + 2, coneBase + 3),
                intArrayOf(coneBase + 2, coneBase, coneBase + 3)))
            // legs
            val legXs = if (bird) listOf(0.05f) else listOf(0.5f, -0.5f)
            for (lx in legXs) for (lz in listOf(0.22f, -0.22f))
                ellipsoid(lx, -0.78f, lz, 0.07f, 0.30f, 0.07f)
            val name = when {
                p.contains("دجاجة") || p.contains("chicken") || p.contains("hen") -> "chicken"
                p.contains("بقرة") || p.contains("cow") -> "cow"
                p.contains("كلب") || p.contains("dog") -> "dog"
                p.contains("قطة") || p.contains("cat") -> "cat"
                p.contains("حصان") || p.contains("horse") -> "horse"
                else -> "animal"
            }
            return Mesh3D(name, verts, faces)
        }
        else -> { // crow-like abstract sculpture: body ellipsoid + head + beak + wings, merged mesh
            fun ellipsoid(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float) {
                val base = verts.size; val rings = 12; val segs = 18
                for (i in 0..rings) {
                    val phi = Math.PI * i / rings
                    for (j in 0 until segs) {
                        val th = 2 * Math.PI * j / segs
                        verts.add(floatArrayOf(
                            cx + (rx * kotlin.math.sin(phi) * kotlin.math.cos(th)).toFloat(),
                            cy + (ry * kotlin.math.cos(phi)).toFloat(),
                            cz + (rz * kotlin.math.sin(phi) * kotlin.math.sin(th)).toFloat()))
                    }
                }
                for (i in 0 until rings) for (j in 0 until segs) {
                    val a = base + i * segs + j; val b = base + i * segs + (j + 1) % segs
                    quad(a, b, b + segs, a + segs)
                }
            }
            ellipsoid(0f, 0f, 0f, 0.85f, 0.62f, 0.55f)          // body
            ellipsoid(0.72f, 0.48f, 0f, 0.34f, 0.32f, 0.30f)    // head
            ellipsoid(-0.15f, 0.18f, 0.62f, 0.75f, 0.16f, 0.42f) // wing R
            ellipsoid(-0.15f, 0.18f, -0.62f, 0.75f, 0.16f, 0.42f) // wing L
            val beakBase = verts.size
            verts.addAll(listOf(
                floatArrayOf(1.02f, 0.52f, 0.10f), floatArrayOf(1.02f, 0.52f, -0.10f),
                floatArrayOf(1.02f, 0.36f, 0f), floatArrayOf(1.55f, 0.42f, 0f)))
            faces.addAll(listOf(
                intArrayOf(beakBase, beakBase + 1, beakBase + 3),
                intArrayOf(beakBase + 1, beakBase + 2, beakBase + 3),
                intArrayOf(beakBase + 2, beakBase, beakBase + 3)))
            return Mesh3D("crow-sculpture", verts, faces)
        }
    }
}

fun meshToObj(mesh: Mesh3D, prompt: String): String = buildString {
    append("# 3D model generated locally by الغراب (free, no key)\n# prompt: ")
    append(prompt.replace("\n", " ").take(160)).append("\no ").append(mesh.name).append("\n")
    mesh.vertices.forEach { append("v ${it[0]} ${it[1]} ${it[2]}\n") }
    mesh.faces.forEach { append("f ${it[0] + 1} ${it[1] + 1} ${it[2] + 1}\n") }
}

/** Standalone rotatable 3D viewer (pure canvas, works offline in any browser). */
fun meshViewerHtml(mesh: Mesh3D, prompt: String): String {
    val v = mesh.vertices.joinToString(",") { "[${it[0]},${it[1]},${it[2]}]" }
    val f = mesh.faces.joinToString(",") { "[${it[0]},${it[1]},${it[2]}]" }
    val title = prompt.replace("<", "").replace(">", "").take(80)
    return """<!DOCTYPE html><html lang="ar"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>الغراب 3D — $title</title>
<style>body{margin:0;background:#0b0507;color:#e8e4d8;font-family:sans-serif;text-align:center}
canvas{display:block;margin:auto;touch-action:none}h2{color:#e01b3c}</style></head><body>
<h2>🐦‍⬛ نموذج 3D من الغراب</h2><p>$title — اسحب للتدوير</p>
<canvas id="c" width="720" height="720"></canvas>
<script>
const V=[$v],F=[$f];let ax=0.6,ay=0.8,drag=false,lx=0,ly=0;
const cv=document.getElementById('c'),x=cv.getContext('2d');
function draw(){x.clearRect(0,0,720,720);const ca=Math.cos(ax),sa=Math.sin(ax),cb=Math.cos(ay),sb=Math.sin(ay);
const P=V.map(p=>{let y=p[1]*ca-p[2]*sa,z=p[1]*sa+p[2]*ca;let xx=p[0]*cb+z*sb;z=-p[0]*sb+z*cb;
const s=250/(2.6-z*0.35);return[360+xx*s,360-y*s,z]});
const faces=F.map(f=>[f,(P[f[0]][2]+P[f[1]][2]+P[f[2]][2])/3]).sort((a,b)=>a[1]-b[1]);
for(const[f,z]of faces){const t=Math.max(0,Math.min(1,(z+1.2)/2.4));
x.fillStyle='rgb('+(40+t*170)+','+(8+t*30)+','+(20+t*40)+')';x.strokeStyle='rgba(224,27,60,.35)';
x.beginPath();x.moveTo(P[f[0]][0],P[f[0]][1]);x.lineTo(P[f[1]][0],P[f[1]][1]);
x.lineTo(P[f[2]][0],P[f[2]][1]);x.closePath();x.fill();x.stroke()}}
cv.addEventListener('pointerdown',e=>{drag=true;lx=e.clientX;ly=e.clientY});
addEventListener('pointerup',()=>drag=false);
addEventListener('pointermove',e=>{if(!drag)return;ay+=(e.clientX-lx)*0.01;ax+=(e.clientY-ly)*0.01;lx=e.clientX;ly=e.clientY;draw()});
setInterval(()=>{if(!drag){ay+=0.012;draw()}},40);draw();
</script></body></html>"""
}

/** Local code understanding: language, structure, symbols, rough complexity, smells. */
fun analyzeCode(name: String, code: String): String {
    val lines = code.lines()
    val ext = name.substringAfterLast('.', "").lowercase()
    val lang = when (ext) {
        "kt", "kts" -> "Kotlin"; "java" -> "Java"; "py" -> "Python"; "js", "jsx" -> "JavaScript"
        "ts", "tsx" -> "TypeScript"; "c", "h" -> "C"; "cpp", "cc", "hpp" -> "C++"; "cs" -> "C#"
        "go" -> "Go"; "rs" -> "Rust"; "php" -> "PHP"; "rb" -> "Ruby"; "swift" -> "Swift"
        "html", "htm" -> "HTML"; "css" -> "CSS"; "sh", "bash" -> "Shell"; "sql" -> "SQL"
        "json" -> "JSON"; "xml" -> "XML"; "yml", "yaml" -> "YAML"; "md" -> "Markdown"
        else -> "غير معروف الامتداد"
    }
    fun count(rx: String) = Regex(rx).findAll(code).count()
    val functions = count("""(?m)^\s*(fun|func|def|function|void|int|public|private|protected|suspend fun)\s+\w+\s*\(""") +
        count("""(?m)^\s*\w+\s+\w+\s*\([^)]*\)\s*\{""")
    val classes = count("""(?m)^\s*(class|object|interface|struct|enum|trait)\s+\w+""")
    val imports = lines.count { it.trimStart().startsWith("import ") || it.trimStart().startsWith("#include") ||
        it.trimStart().startsWith("from ") || it.trimStart().startsWith("using ") }
    val branches = count("""\b(if|else if|when|switch|for|while|catch|&&|\|\|)\b""")
    val todos = lines.mapIndexedNotNull { i, l ->
        if (Regex("(?i)TODO|FIXME|XXX|HACK").containsMatchIn(l)) "سطر ${i + 1}: ${l.trim().take(100)}" else null }
    val longLines = lines.count { it.length > 140 }
    val secrets = Regex("""(?i)(api[_-]?key|secret|password|token)\s*[:=]\s*["'][^"']{8,}["']""")
        .findAll(code).count()
    val symbols = Regex("""(?m)^\s*(?:fun|func|def|class|object|interface)\s+(\w+)""")
        .findAll(code).take(30).map { it.groupValues[1] }.toList()
    return buildString {
        append("تحليل كود «$name» ($lang)\n")
        append("الأسطر: ${lines.size}، الأحرف: ${code.length}، الاستيرادات: $imports\n")
        append("دوال/طرق تقريبية: $functions، أصناف/واجهات: $classes، فروع تحكم: $branches\n")
        append("تعقيد تقريبي: ${branches + 1} مساراً (كلما زاد احتاج تقسيماً واختبارات)\n")
        if (symbols.isNotEmpty()) append("رموز رئيسية: ${symbols.joinToString("، ")}\n")
        if (longLines > 0) append("أسطر طويلة جداً (>140): $longLines\n")
        if (secrets > 0) append("⚠️ أسرار محتملة مكتوبة في الكود: $secrets — انقلها لمتغيرات بيئة/خزنة أسرار.\n")
        if (todos.isNotEmpty()) append("TODO/FIXME:\n" + todos.take(12).joinToString("\n") { "- $it" } + "\n")
        append("هذا تحليل بنيوي محلي؛ لفهم دلالي أعمق اسألني عن دالة أو جزء بعينه وسأقرأه كاملاً.")
    }
}

/** Split a large workspace file into numbered parts with a SHA-256 manifest. */
fun splitWorkspaceFile(root: File, path: String, partMb: Int): String {
    val f = File(root, path.removePrefix("/")).canonicalFile
    require(f.path.startsWith(root.canonicalFile.path)) { "مسار خارج مساحة العمل" }
    if (!f.isFile) return "لا ملف: $path"
    val partSize = partMb.coerceIn(1, 100) * 1024 * 1024
    val outDir = File(f.parentFile, f.name + ".parts").apply { mkdirs() }
    val manifest = StringBuilder("ملف: ${f.name}\nالحجم: ${f.length()} بايت\nحجم الجزء: $partSize\n")
    var index = 0
    f.inputStream().buffered().use { input ->
        val buffer = ByteArray(1024 * 1024)
        while (true) {
            val part = File(outDir, "${f.name}.part${"%03d".format(index + 1)}")
            var written = 0L
            part.outputStream().buffered().use { out ->
                while (written < partSize) {
                    val read = input.read(buffer, 0,
                        minOf(buffer.size.toLong(), partSize - written).toInt())
                    if (read <= 0) break
                    out.write(buffer, 0, read); written += read
                }
            }
            if (written == 0L) { part.delete(); break }
            index++
            val digest = MessageDigest.getInstance("SHA-256")
            part.inputStream().buffered().use { s ->
                val b = ByteArray(1024 * 1024); var r = s.read(b)
                while (r > 0) { digest.update(b, 0, r); r = s.read(b) }
            }
            manifest.append("${part.name} $written " +
                digest.digest().joinToString("") { "%02x".format(it) } + "\n")
            if (written < partSize) break
        }
    }
    File(outDir, "manifest.txt").writeText(manifest.toString())
    return "قُسّم ${f.name} إلى $index جزءاً في ${outDir.name}/ مع manifest.txt ببصمات SHA-256 لكل جزء. " +
        "أرسل الأجزاء واحداً واحداً؛ الدمج: cat ${f.name}.part* > ${f.name}"
}
