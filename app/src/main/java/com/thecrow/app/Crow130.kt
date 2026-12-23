package com.thecrow.app

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipFile
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * 1.30.0 — Aram's ten live-test fixes, root causes not symptoms:
 *  - VPN no longer uses a system-wide TUN: the old OpenVPN library
 *    ignores per-app routing, so a dead free server blackholed Aram's
 *    whole phone and the agent's own chat. The agent tunnel is now an
 *    in-app SOCKS5 tunnel used ONLY by the agent's browsing/tools and
 *    its WebView; Aram's phone traffic and the agent's brain/chat stay
 *    direct, so a dead tunnel can never cut his connection. Success is
 *    claimed only after measuring a changed IP in the named country
 *    THROUGH the tunnel.
 *  - run_js/js_engine run on J2V8 (real V8, ES2024: classes,
 *    async/await, modules syntax) instead of Rhino.
 *  - the computer card opens only on Aram's explicit request.
 *  - large attachments (APK/ZIP/binary) are analysed for real from
 *    workspace/inbox, with a reverse-engineering tool (manifest,
 *    permissions, DEX strings, stream URLs, certificates).
 *  - Gmail and YouTube are native in-app interfaces (IMAP mail list/
 *    read/search/codes; YouTube search + in-app playback), not web
 *    pages dressed as apps.
 */

// ---------------------------------------------------------- agent tunnel

data class TunnelProxy(val host: String, val port: Int, val countryEn: String)

object AgentTunnel {
    @Volatile var proxy: TunnelProxy? = null
    @Volatile var verifiedIp: String = ""
    @Volatile var verifiedCountry: String = ""

    fun active(): Boolean = proxy != null
    fun javaProxy(): Proxy? = proxy?.let {
        Proxy(Proxy.Type.SOCKS, InetSocketAddress(it.host, it.port))
    }
    fun clear() { proxy = null; verifiedIp = ""; verifiedCountry = "" }
}

/** Hosts that must NEVER go through the free tunnel: the brain/chat
 *  (cutting it was the old VPN's worst failure) and credential flows. */
fun tunnelBypassHost(url: String): Boolean {
    val h = runCatching { URL(url).host.lowercase() }.getOrDefault("")
    return h.contains("cognitiveservices.azure.com") ||
        h.contains("openai.azure.com") || h.contains("api.openai.com") ||
        h.contains("deepseek.com") || h == "imap.gmail.com" ||
        h.contains("accounts.google.com")
}

val COUNTRY_CODES = mapOf(
    "Japan" to "JP", "United States" to "US", "United Kingdom" to "GB",
    "Germany" to "DE", "France" to "FR", "Netherlands" to "NL",
    "Canada" to "CA", "Korea Republic of" to "KR", "Thailand" to "TH",
    "Viet Nam" to "VN", "Indonesia" to "ID", "India" to "IN",
    "Australia" to "AU", "Spain" to "ES", "Italy" to "IT",
    "Sweden" to "SE", "Switzerland" to "CH", "Poland" to "PL",
    "Romania" to "RO", "Turkey" to "TR", "United Arab Emirates" to "AE",
    "Singapore" to "SG", "Malaysia" to "MY", "Russian Federation" to "RU",
    "Austria" to "AT", "Belgium" to "BE", "Czech Republic" to "CZ",
    "Denmark" to "DK", "Finland" to "FI", "Greece" to "GR",
    "Hungary" to "HU", "Ireland" to "IE", "Latvia" to "LV",
    "Lithuania" to "LT", "Luxembourg" to "LU", "Norway" to "NO",
    "Portugal" to "PT", "Slovakia" to "SK", "Ukraine" to "UA",
    "Argentina" to "AR", "Brazil" to "BR", "Chile" to "CL",
    "Mexico" to "MX", "New Zealand" to "NZ", "South Africa" to "ZA",
    "Egypt" to "EG", "Iraq" to "IQ", "Qatar" to "QA", "Kuwait" to "KW",
    "Oman" to "OM", "Jordan" to "JO", "Lebanon" to "LB",
    "Pakistan" to "PK", "Bangladesh" to "BD", "Philippines" to "PH",
    "Cambodia" to "KH", "Mongolia" to "MN", "Kazakhstan" to "KZ")

/** Parse a protocolipport proxy list (pure/testable). */
fun parseProxyList(text: String, countryEn: String): List<TunnelProxy> =
    text.lineSequence().mapNotNull { line ->
        val m = Regex("""(?:socks5://)?(\d{1,3}(?:\.\d{1,3}){3}):(\d{2,5})""")
            .find(line.trim()) ?: return@mapNotNull null
        val port = m.groupValues[2].toIntOrNull() ?: return@mapNotNull null
        if (port !in 1..65535) null
        else TunnelProxy(m.groupValues[1], port, countryEn)
    }.distinctBy { it.host + ":" + it.port }.toList()

suspend fun fetchTunnelCandidates(countryEn: String): List<TunnelProxy> {
    val code = COUNTRY_CODES[countryEn] ?: return emptyList()
    val urls = listOf(
        "https://api.proxyscrape.com/v4/free-proxy-list/get" +
            "?request=display_proxies&protocol=socks5&country=$code" +
            "&proxy_format=protocolipport&format=text",
        "https://cdn.jsdelivr.net/gh/proxyscrape/free-proxy-list@main" +
            "/proxies/countries/${code.lowercase()}/socks5/data.txt")
    for (url in urls) {
        val body = runCatching {
            val (c, b) = Http.requestDirect(url, timeoutMs = 20000)
            if (c in 200..299) b else ""
        }.getOrDefault("")
        val list = parseProxyList(body, countryEn)
        if (list.isNotEmpty()) return list
    }
    return emptyList()
}

/** Measure public IP through one candidate proxy (never direct). */
suspend fun ipThroughProxy(p: TunnelProxy, timeoutMs: Int = 9000): IpInfo? =
    withContext(Dispatchers.IO) {
        val endpoints = listOf(
            "https://ipapi.co/json/" to "ipapi",
            "https://ipwho.is/" to "ipwho")
        for ((url, kind) in endpoints) {
            val info = runCatching {
                val conn = URL(url).openConnection(
                    Proxy(Proxy.Type.SOCKS,
                        InetSocketAddress(p.host, p.port))) as HttpURLConnection
                conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
                conn.setRequestProperty("User-Agent", "TheCrow/1.30")
                val code = conn.responseCode
                val body = if (code in 200..299)
                    conn.inputStream.bufferedReader().use { it.readText() } else ""
                conn.disconnect()
                if (body.isBlank()) null else {
                    val o = JSONObject(body)
                    if (kind == "ipapi") IpInfo(o.optString("ip"),
                        o.optString("country_name"), o.optString("country_code"),
                        o.optString("city"), o.optString("org"))
                    else IpInfo(o.optString("ip"), o.optString("country"),
                        o.optString("country_code"), o.optString("city"),
                        o.optJSONObject("connection")?.optString("isp") ?: "")
                }
            }.getOrNull()
            if (info != null && info.ip.isNotBlank() &&
                info.country.isNotBlank()) return@withContext info
        }
        null
    }

/**
 * Connect the agent-only tunnel: candidates are probed in parallel
 * batches and the first whose measured IP actually changed into the
 * named country wins. Aram's phone and the agent's chat are never
 * routed through it, so failure here cuts nothing.
 */
suspend fun connectAgentTunnel(ctx: Context, countryAr: String,
                               countryEn: String,
                               onStatus: (String) -> Unit = {}): String {
    val before = currentIpInfo() ?: currentIpInfo()
        ?: return "تعذّر قياس IP الحالي، فلا أستطيع إثبات تغيّره؛ " +
            "لم أفعّل شيئاً وهمياً ولم ألمس اتصالك."
    onStatus("IP قبل النفق: ${before.label()}")
    val candidates = fetchTunnelCandidates(countryEn)
    if (candidates.isEmpty())
        return "ما لقيت خوادم نفق مجانية لدولة $countryAr هسه، فما " +
            "فعّلت شيئاً وهمياً واتصالك ما انقطع. جرّب دولة ثانية."
    var tried = 0
    for (batch in candidates.take(40).chunked(8)) {
        val results = coroutineScope {
            batch.map { p -> async(Dispatchers.IO) {
                p to ipThroughProxy(p) } }.awaitAll()
        }
        tried += batch.size
        onStatus("جرّبت $tried خادم نفق $countryAr وأتحقق من IP…")
        val hit = results.firstOrNull { (_, info) ->
            vpnVerified(before, info, countryEn) }
        if (hit != null) {
            val (p, info) = hit
            AgentTunnel.proxy = p
            AgentTunnel.verifiedIp = info!!.ip
            AgentTunnel.verifiedCountry = info.country
            VpnState.activeCountry.value = countryAr
            VpnState.activeCountryEn.value = countryEn
            VpnState.verifiedIp.value = info.ip
            VpnState.serverHost.value = "${p.host}:${p.port}"
            VpnState.status.value = "مفعّل ومتحقق"
            CrowBrowser.applyTunnelProxy(p.host, p.port)
            return "تم تفعيل VPN على $countryAr ✓ نفق داخل الوكيل فقط: " +
                "تصفحي وأدواتي تمرّ عبره، واتصال هاتفك ومحادثتي وياك " +
                "مباشرة ما تنقطع أبداً. والبيانات:" +
                "\nقبل: ${before.label()}\nبعد: ${info.label()}" +
                "\nالخادم: ${p.host}:${p.port}"
        }
    }
    AgentTunnel.clear(); VpnState.clearActive()
    CrowBrowser.clearProxy()
    return "جرّبت $tried خادم نفق $countryAr وما تغيّر IP فعلياً " +
        "للدولة المطلوبة، فما سمّيته مفعّلاً. المهم: اتصالك ونت " +
        "هاتفك ما انقطع لحظة، لأن النفق داخل الوكيل فقط. الخوادم " +
        "المجانية قد تكون محجوبة/مزدحمة على شبكتك؛ جرّب دولة ثانية " +
        "أو Tor المدمج."
}

fun stopAgentTunnel(): String {
    AgentTunnel.clear()
    VpnState.clearActive()
    CrowBrowser.clearProxy()
    return "أُلغي VPN فوراً؛ كان نفقاً داخل الوكيل فقط فاتصالك أصلاً " +
        "ما انقطع، ورجع تصفحي مباشراً."
}

/** Honest tunnel check: measure through the tunnel itself. */
suspend fun tunnelCheck(): String {
    val p = AgentTunnel.proxy
        ?: return "VPN غير مفعّل/غير متحقق.\n" +
            (currentIpInfo()?.label() ?: "تعذّر قياس IP الآن.")
    val info = ipThroughProxy(p)
    if (info == null || info.ip != AgentTunnel.verifiedIp) {
        val country = VpnState.activeCountry.value
        stopAgentTunnel()
        return "سقط نفق VPN ($country) أو تغيّر دون تحقق، فأوقفته " +
            "وأسقطت الشارة. اتصالك ما تأثر أبداً لأنه داخل الوكيل فقط."
    }
    return "VPN مفعّل ومتحقق (${VpnState.activeCountry.value}) " +
        "داخل الوكيل فقط\n${info.label()}"
}

// ---------------------------------------------------------- explicit computer

/** The computer card opens ONLY when Aram explicitly asks for the
 *  computer/browser/site/login — never because the agent browsed. */
fun explicitComputerRequest(text: String): Boolean {
    val t = text.lowercase()
    return listOf("كمبيوترك", "حاسوبك", "سطح مكتب", "استعرض شاشة",
        "افتح المتصفح", "افتح موقع", "ادخل موقع", "سجل دخول",
        "تسجيل دخول", "افتح تيليغرام", "افتح انستا", "افتح فيسبوك",
        "افتح يوتيوب", "افتح جيميل", "افتح gmail", "show your computer",
        "open your computer", "open the browser").any { t.contains(it) } ||
        (extractUrl(text) != null &&
            listOf("افتح", "ادخل", "تصفح", "open").any { t.contains(it) })
}

// ---------------------------------------------------------- J2V8 engine

/**
 * Real V8 (J2V8) for run_js/js_engine/run_js_v8: ES2024 classes,
 * async/await and modern syntax Rhino could not run. Console output
 * is captured; a watchdog terminates runaway scripts.
 */
suspend fun runJsV8(code: String, timeoutSec: Int): String {
    if (code.isBlank()) return "أرسل كود JavaScript لأشغّله فعلياً بمحرك V8."
    val timeout = timeoutSec.coerceIn(1, 60)
    return withContext(Dispatchers.IO) {
        val logs = mutableListOf<String>()
        var runtime: com.eclipsesource.v8.V8? = null
        try {
            val v8 = com.eclipsesource.v8.V8.createV8Runtime()
            runtime = v8
            val console = com.eclipsesource.v8.V8Object(v8)
            for (level in listOf("log", "error", "warn", "info")) {
                console.registerJavaMethod(
                    com.eclipsesource.v8.JavaVoidCallback { _, params ->
                        val parts = mutableListOf<String>()
                        for (i in 0 until params.length())
                            parts += params.get(i)?.toString() ?: "undefined"
                        synchronized(logs) {
                            logs += (if (level == "log") "" else "[$level] ") +
                                parts.joinToString(" ")
                        }
                    }, level)
            }
            v8.add("console", console)
            console.release()
            val watchdog = Thread {
                try {
                    Thread.sleep(timeout * 1000L)
                    runCatching { v8.terminateExecution() }
                } catch (_: InterruptedException) { }
            }.apply { isDaemon = true; start() }
            val result = try {
                v8.executeScript(code, "crow130.js", 0)
            } finally { watchdog.interrupt() }
            val tail = when (result) {
                null -> null
                is com.eclipsesource.v8.V8Object -> {
                    val s = result.toString(); result.release(); s
                }
                else -> result.toString()
            }
            "شغّلت JavaScript فعلياً بمحرك V8 (J2V8، ES2024: classes/" +
                "async-await/modules) بمهلة $timeout ثانية.\nالمخرجات:\n" +
                (synchronized(logs) { logs.toList() } +
                    listOfNotNull(tail)).joinToString("\n")
                    .ifBlank { "(بلا مخرجات)" }.take(8000)
        } catch (e: Throwable) {
            "خطأ/إيقاف JavaScript (V8): ${e.message ?: e.javaClass.simpleName}" +
                if (logs.isNotEmpty()) "\nمخرجات قبل الخطأ:\n" +
                    logs.joinToString("\n").take(4000) else ""
        } finally {
            runCatching { runtime?.release() }
        }
    }
}

// ---------------------------------------------------------- APK reverse

/** Printable strings from a binary blob (DEX/resources), bounded. */
fun crowExtractStrings(bytes: ByteArray, minLen: Int = 6,
                   maxCount: Int = 4000): List<String> {
    val out = LinkedHashSet<String>()
    val sb = StringBuilder()
    fun flush() {
        if (sb.length >= minLen) out += sb.toString()
        sb.setLength(0)
    }
    for (b in bytes) {
        val c = b.toInt() and 0xFF
        if (c in 32..126) sb.append(c.toChar()) else flush()
        if (out.size >= maxCount) break
    }
    flush()
    return out.toList()
}

val STREAM_URL_RE = Regex(
    """https?://[^\s"'<>\\]+?\.(?:m3u8|mpd|mp4|ts|mp3|aac)(?:\?[^\s"'<>\\]*)?""",
    RegexOption.IGNORE_CASE)
val ANY_URL_RE = Regex("""https?://[A-Za-z0-9._~:/?#\[\]@!$&'()*+,;=%-]+""")

/**
 * Reverse-engineering analysis of an APK/ZIP the way APKTool/MT
 * Manager surface it: package, permissions, components, DEX count,
 * strings, stream/API URLs, signing certificate fingerprint.
 * Authorized/defensive analysis only: no DRM/protection bypass and
 * no re-signing with a developer's original key.
 */
fun analyzeApkFile(ctx: Context, file: File): String {
    if (!file.exists()) return "الملف غير موجود فعلاً: ${file.name}"
    val sb = StringBuilder()
    sb.append("تحليل هندسة عكسية فعلي لـ«${file.name}» " +
        "(${file.length() / 1024}KB، مساره بمساحة عملي: " +
        "workspace/inbox/${file.name}).\n")
    // Package metadata via Android itself.
    try {
        val pm = ctx.packageManager
        val flags = PackageManager.GET_PERMISSIONS or
            PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
            PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or
            (if (Build.VERSION.SDK_INT >= 28)
                PackageManager.GET_SIGNING_CERTIFICATES
            else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES)
        val info = pm.getPackageArchiveInfo(file.absolutePath, flags)
        if (info != null) {
            sb.append("الحزمة: ${info.packageName}\n")
            sb.append("الإصدار: ${info.versionName} " +
                "(code ${info.longVersionCode})\n")
            val perms = info.requestedPermissions?.toList().orEmpty()
            sb.append("الصلاحيات (${perms.size}): " +
                perms.joinToString("، ") { it.removePrefix("android.permission.") }
                    .take(1200) + "\n")
            sb.append("المكونات: أنشطة ${info.activities?.size ?: 0}، " +
                "خدمات ${info.services?.size ?: 0}، " +
                "مستقبلات ${info.receivers?.size ?: 0}، " +
                "مزودون ${info.providers?.size ?: 0}\n")
            val certs = if (Build.VERSION.SDK_INT >= 28)
                info.signingInfo?.apkContentsSigners?.map { it.toByteArray() }
            else @Suppress("DEPRECATION")
                info.signatures?.map { it.toByteArray() }
            certs?.firstOrNull()?.let { der ->
                val sha = MessageDigest.getInstance("SHA-256").digest(der)
                    .joinToString(":") { "%02X".format(it) }
                sb.append("بصمة شهادة التوقيع SHA-256: $sha\n")
            }
        } else sb.append("Android لم يتعرّف عليه كحزمة APK صالحة؛ " +
            "أحلّله كأرشيف ZIP.\n")
    } catch (e: Throwable) {
        sb.append("تعذّرت بيانات الحزمة: ${e.message}\n")
    }
    // Archive contents + DEX strings + URLs.
    try {
        ZipFile(file).use { zip ->
            val entries = zip.entries().toList()
            val dex = entries.filter {
                it.name.matches(Regex("classes\\d*\\.dex")) }
            val native = entries.filter { it.name.endsWith(".so") }
            sb.append("محتويات الأرشيف: ${entries.size} ملفاً، " +
                "DEX ‏${dex.size} (${dex.sumOf { it.size } / 1024}KB)، " +
                "مكتبات أصلية ${native.size}، " +
                "AndroidManifest ${if (entries.any { it.name == "AndroidManifest.xml" }) "موجود" else "غائب"}، " +
                "resources.arsc ${if (entries.any { it.name == "resources.arsc" }) "موجود" else "غائب"}.\n")
            val strings = LinkedHashSet<String>()
            for (e in dex.take(6)) {
                zip.getInputStream(e).use { input ->
                    val bytes = input.readBytes()
                    strings += crowExtractStrings(bytes, 6, 6000)
                }
                if (strings.size > 20000) break
            }
            // resources.arsc strings often carry endpoints too.
            entries.firstOrNull { it.name == "resources.arsc" }?.let { e ->
                if (e.size in 1..30_000_000) zip.getInputStream(e).use {
                    strings += crowExtractStrings(it.readBytes(), 6, 4000) }
            }
            val all = strings.joinToString("\n")
            val streams = STREAM_URL_RE.findAll(all).map { it.value }
                .distinct().take(60).toList()
            val urls = ANY_URL_RE.findAll(all).map { it.value.trimEnd('.', ',') }
                .filter { it.length in 12..220 }
                .distinct().take(80).toList()
            sb.append("سلاسل مستخرجة من DEX/الموارد: ${strings.size}.\n")
            if (streams.isNotEmpty())
                sb.append("روابط بث مباشرة وجدتها فعلاً (${streams.size}):\n" +
                    streams.joinToString("\n") { "- $it" } + "\n")
            else sb.append("لا روابط بث مباشرة (m3u8/mpd/mp4) كنص صريح " +
                "بالسلاسل؛ قد تُبنى وقت التشغيل أو تأتي من API.\n")
            if (urls.isNotEmpty())
                sb.append("روابط/نطاقات API وجدتها (${urls.size}):\n" +
                    urls.joinToString("\n") { "- $it" } + "\n")
            val interesting = strings.filter { s ->
                listOf("api", "token", "stream", "live", "channel",
                    "m3u8", "hls", "dash").any { s.contains(it, true) } &&
                    s.length in 8..160
            }.take(40)
            if (interesting.isNotEmpty())
                sb.append("سلاسل لافتة:\n" +
                    interesting.joinToString("\n") { "- $it" } + "\n")
        }
    } catch (e: Throwable) {
        sb.append("تعذّر فتحه كأرشيف: ${e.message ?: e.javaClass.simpleName}\n")
    }
    sb.append("حدّي الصادق: تحليل مصرّح/دفاعي لملف أرسلته أنت؛ لا " +
        "تجاوز حماية/DRM ولا إعادة توقيع بمفتاح مطوّر أصلي.")
    return sb.toString().take(14000)
}

// ---------------------------------------------------------- Gmail native

data class NativeMail(val seq: Int, val from: String, val subject: String,
                      val date: String, val body: String, val codes: List<String>)

private fun decodeMimeHeader(s: String): String {
    val re = Regex("""=\?([^?]+)\?([BbQq])\?([^?]*)\?=""")
    return re.replace(s) { m ->
        runCatching {
            val bytes = if (m.groupValues[2].equals("B", true))
                android.util.Base64.decode(m.groupValues[3],
                    android.util.Base64.DEFAULT)
            else m.groupValues[3].replace('_', ' ').toByteArray()
            String(bytes, charset(m.groupValues[1]))
        }.getOrDefault(m.value)
    }
}

/** Native Gmail data over IMAP (app password from encrypted settings). */
suspend fun fetchNativeMail(store: CrowStore, limit: Int = 25,
                            query: String = ""): Pair<List<NativeMail>, String> =
    withContext(Dispatchers.IO) {
        val email = store.secrets.get("agent_email").trim()
        val pass = store.secrets.get("gmail_app_password").trim()
        if (email.isBlank() || pass.isBlank())
            return@withContext emptyList<NativeMail>() to
                "بريد الغراب غير مفعّل بعد: الناقص " +
                listOfNotNull(
                    if (email.isBlank()) "إيميل الغراب" else null,
                    if (pass.isBlank()) "كلمة سر تطبيق Gmail" else null)
                    .joinToString(" و") +
                ". خطوتك: myaccount.google.com/apppasswords أنشئ App " +
                "Password باسم The Crow وضعها بإعدادات الغراب " +
                "(مشفرة، لا ترسلها بالمحادثة)، وبعدها أقرأ بريدي فعلياً."
        var socket: SSLSocket? = null
        try {
            val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
            socket = factory.createSocket("imap.gmail.com", 993) as SSLSocket
            socket.soTimeout = 45_000; socket.startHandshake()
            val reader = BufferedReader(InputStreamReader(
                socket.inputStream, Charsets.ISO_8859_1))
            val writer = OutputStreamWriter(socket.outputStream,
                Charsets.ISO_8859_1)
            var tag = 0
            fun command(cmd: String): Pair<Boolean, String> {
                tag++; val t = "c$tag"
                writer.write("$t $cmd\r\n"); writer.flush()
                val sb = StringBuilder()
                while (true) {
                    val line = reader.readLine() ?: break
                    sb.append(line).append('\n')
                    val lit = Regex("""\{(\d+)\}\s*$""").find(line)
                    if (lit != null) {
                        var rem = lit.groupValues[1].toInt()
                        val buf = CharArray(8192)
                        while (rem > 0) {
                            val n = reader.read(buf, 0, minOf(buf.size, rem))
                            if (n <= 0) break
                            sb.append(buf, 0, n); rem -= n
                        }
                        sb.append('\n'); continue
                    }
                    if (line.startsWith("$t OK")) return true to sb.toString()
                    if (line.startsWith("$t NO") || line.startsWith("$t BAD"))
                        return false to sb.toString()
                }
                return false to sb.toString()
            }
            fun quote(s: String) = "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"") + "\""
            reader.readLine()
            val (loginOk, loginRaw) = command(
                "LOGIN ${quote(email)} ${quote(pass)}")
            if (!loginOk) return@withContext emptyList<NativeMail>() to
                "رفض Gmail دخول IMAP: كلمة سر التطبيق غالباً غير " +
                "صحيحة/ملغاة. أنشئ واحدة جديدة وضعها بالإعدادات. " +
                "(${loginRaw.lineSequence().lastOrNull { it.isNotBlank() }?.take(140)})"
            val (selOk, selRaw) = command("SELECT INBOX")
            if (!selOk) return@withContext emptyList<NativeMail>() to
                "سجّلت الدخول لكن تعذّر فتح INBOX."
            val exists = Regex("""\* (\d+) EXISTS""").find(selRaw)
                ?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val seqs: List<Int> = if (query.isBlank()) {
                val from = maxOf(1, exists - limit + 1)
                if (exists == 0) emptyList() else (from..exists).toList()
            } else {
                val (ok, raw) = command("SEARCH TEXT ${quote(query)}")
                if (!ok) emptyList() else Regex("""\* SEARCH([0-9 ]*)""")
                    .find(raw)?.groupValues?.get(1)?.trim()
                    ?.split(Regex("""\s+"""))?.mapNotNull { it.toIntOrNull() }
                    ?.takeLast(limit).orEmpty()
            }
            if (seqs.isEmpty()) {
                runCatching { command("LOGOUT") }
                return@withContext emptyList<NativeMail>() to
                    if (query.isBlank()) "INBOX فارغ ($exists رسالة)."
                    else "بحثت فعلياً عن «$query»: لا نتائج."
            }
            val (ok, raw) = command("FETCH ${seqs.joinToString(",")} " +
                "(BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE)] " +
                "BODY.PEEK[TEXT]<0.12000>)")
            runCatching { command("LOGOUT") }
            if (!ok) return@withContext emptyList<NativeMail>() to
                "تعذّرت قراءة الرسائل من Gmail."
            val parts = Regex("""(?m)^\* (\d+) FETCH""").findAll(raw).toList()
            val mails = parts.mapIndexed { idx, m ->
                val start = m.range.first
                val end = if (idx + 1 < parts.size) parts[idx + 1].range.first
                    else raw.length
                val block = raw.substring(start, end)
                fun header(name: String): String {
                    val unfolded = block.replace(Regex("""\r?\n[ \t]+"""), " ")
                    return decodeMimeHeader(Regex("""(?im)^$name:\s*(.+)$""")
                        .find(unfolded)?.groupValues?.get(1)?.trim().orEmpty())
                }
                val textStart = block.indexOf("BODY[TEXT]")
                val bodyRaw = if (textStart >= 0) {
                    val after = block.substring(textStart)
                    val nl = after.indexOf('\n')
                    if (nl >= 0) after.substring(nl + 1) else ""
                } else ""
                val body = bodyRaw
                    .replace(Regex("""(?is)<style.*?</style>"""), " ")
                    .replace(Regex("""(?is)<[^>]+>"""), " ")
                    .replace("&nbsp;", " ").replace("&amp;", "&")
                    .replace(Regex("""[ \t]+"""), " ")
                    .replace(Regex("""\n{3,}"""), "\n\n").trim()
                val codes = Regex("""\b\d{4,8}\b""").findAll(
                    header("Subject") + "\n" + body).map { it.value }
                    .distinct().filter { c ->
                        val hay = (header("Subject") + body).lowercase()
                        val i = hay.indexOf(c)
                        val ctx = hay.substring(maxOf(0, i - 90),
                            minOf(hay.length, i + 90))
                        listOf("code", "otp", "verif", "confirm", "كود",
                            "رمز", "تحقق", "تأكيد").any { ctx.contains(it) }
                    }.take(4).toList()
                NativeMail(m.groupValues[1].toInt(), header("From"),
                    header("Subject").ifBlank { "(بلا موضوع)" },
                    header("Date"), body.take(6000), codes)
            }.reversed()
            mails to "INBOX فيه $exists رسالة؛ أعرض أحدث ${mails.size}."
        } catch (e: Throwable) {
            emptyList<NativeMail>() to
                "تعذّر اتصال IMAP: ${e.message ?: e.javaClass.simpleName}"
        } finally { runCatching { socket?.close() } }
    }

// ---------------------------------------------------------- YouTube native

data class NativeVideo(val id: String, val title: String,
                       val channel: String, val thumb: String)

/** Native YouTube search data (InnerTube web client, no key). */
suspend fun searchNativeVideos(query: String): List<NativeVideo> {
    val body = JSONObject()
        .put("context", JSONObject().put("client", JSONObject()
            .put("clientName", "WEB").put("clientVersion", "2.20241201.00.00")
            .put("hl", "ar").put("gl", "IQ")))
        .put("query", query).toString()
    val (code, text) = runCatching {
        Http.request("https://www.youtube.com/youtubei/v1/search",
            method = "POST", body = body,
            headers = mapOf("Content-Type" to "application/json"),
            timeoutMs = 30000)
    }.getOrDefault(0 to "")
    if (code !in 200..299 || text.isBlank()) return emptyList()
    val out = mutableListOf<NativeVideo>()
    fun walk(o: Any?) {
        if (out.size >= 20) return
        when (o) {
            is JSONObject -> {
                val vr = o.optJSONObject("videoRenderer")
                if (vr != null) {
                    val id = vr.optString("videoId")
                    val title = vr.optJSONObject("title")
                        ?.optJSONArray("runs")?.optJSONObject(0)
                        ?.optString("text").orEmpty()
                    val channel = vr.optJSONObject("ownerText")
                        ?.optJSONArray("runs")?.optJSONObject(0)
                        ?.optString("text").orEmpty()
                    val thumb = vr.optJSONObject("thumbnail")
                        ?.optJSONArray("thumbnails")?.let { arr ->
                            if (arr.length() > 0)
                                arr.optJSONObject(arr.length() - 1)
                                    ?.optString("url") else null
                        }.orEmpty()
                    if (id.isNotBlank() && title.isNotBlank() &&
                        out.none { it.id == id })
                        out += NativeVideo(id, title, channel, thumb)
                }
                o.keys().forEach { walk(o.opt(it)) }
            }
            is JSONArray -> for (i in 0 until o.length()) walk(o.opt(i))
        }
    }
    runCatching { walk(JSONObject(text)) }
    return out
}

// ---------------------------------------------------------- 1.30 tools

fun crow130Tools(all: JSONArray) {
    fun s(desc: String) = JSONObject().put("type", "string")
        .put("description", desc)
    fun tool(name: String, desc: String, props: JSONObject,
             required: List<String>) = JSONObject()
        .put("type", "function").put("function", JSONObject()
            .put("name", name).put("description", desc)
            .put("parameters", JSONObject().put("type", "object")
                .put("properties", props)
                .put("required", JSONArray(required))))
    all.put(tool("run_js_v8",
        "محرك JavaScript الحقيقي V8 (J2V8، ES2024 classes/async-await/" +
        "modules) داخل التطبيق لكود مستقل خارج الصفحات؛ run_js و" +
        "js_engine يعملان به نفسه لا Rhino. بموافقة آرام",
        JSONObject().put("code", s("كود JavaScript")),
        listOf("code")))
    all.put(tool("apk_analyze",
        "هندسة عكسية وفحص تطبيق APK/ZIP بمساحة عملك (مثل APKTool/MT " +
        "Manager): حزمة وصلاحيات ومكونات وDEX وسلاسل وروابط بث/API " +
        "وبصمة شهادة. تحليل مصرّح/دفاعي لملف أرسله آرام؛ لا تجاوز " +
        "حماية/DRM ولا إعادة توقيع بمفتاح مطوّر أصلي",
        JSONObject().put("path", s("مسار الملف بمساحة العمل، مثال " +
            "workspace/inbox/app.apk أو اسم الملف فقط")),
        listOf("path")))
}

val CROW130_SENSITIVE = setOf("run_js_v8")

suspend fun crow130Tool(store: CrowStore, name: String, a: JSONObject): String? =
    when (name) {
        "run_js_v8" -> runJsV8(a.optString("code"),
            a.optDouble("timeout", 15.0).toInt())
        "apk_analyze" -> {
            val raw = a.optString("path").trim()
            val candidates = listOf(
                File(store.computer, raw),
                File(store.computer, "workspace/inbox/$raw"),
                File(raw))
            val file = candidates.firstOrNull { it.exists() && it.isFile }
                ?: File(store.computer, "workspace/inbox").listFiles()
                    ?.filter { it.isFile }
                    ?.maxByOrNull { it.lastModified() }
            if (file == null)
                "ما لقيت ملفاً بمساحة عملي لتحليله؛ أرسل الملف بالمرفقات " +
                "وأحلّله فعلاً من workspace/inbox."
            else withContext(Dispatchers.IO) {
                analyzeApkFile(store.appContext, file) }
        }
        else -> null
    }

fun crow130PromptNote(): String = """
قواعد 1.30 الملزمة (إصلاحات آرام الحية):
- VPN عندك نفق داخل الوكيل فقط: تصفحك وأدواتك ومتصفحك تمرّ عبره، واتصال هاتف آرام ومحادثتك وياه مباشرة لا تنقطع أبداً. لا تقل إن VPN يقطع النت، ولا تدّعِ تفعيله إلا بـIP متغير مقاس بدولة مطلوبة. بيانات الدخول وكلمات السر لا تمرّ عبر نفق مجاني أبداً.
- محرك JavaScript المستقل عندك V8 حقيقي (J2V8، ES2024) عبر run_js/js_engine/run_js_v8، ومتصفحك الحي Chromium V8 للصفحات. Rhino انتهى؛ لا تقل إن JS قديم أو غير موجود.
- لا تفتح الكمبيوتر أو بطاقته أو صفحة موقع دون طلب آرام الصريح؛ اعمل بالخلفية وابلغه بالنتيجة نصاً. فتح صفحة API keys وهو يطلب تجربة VPN خطأ لا يتكرر.
- مرفق آرام محفوظ فعلاً بمساحة عملك workspace/inbox مهما كبر؛ حلّله بأدواتك (APK/ZIP بـapk_analyze) ولا تقل إنه غير موجود بحاسوبك ولا تطلب إعادة إرساله إلا بفشل حقيقي تسمّي سببه.
- شاشتك منقسمة: حين يطلب آرام فتح الكمبيوتر/يوتيوب/موقع يفتح أعلى الشاشة (نحو 35%) والمحادثة أسفلها (65%) تعملان معاً، بمقبض سحب وتكبير مؤقت وإغلاق بيده وحده؛ الصفحة والصوت/الفيديو يستمران أثناء كتابته. لا تغلقها أنت.
- Gmail تطبيق بريد أصلي عندك بـIMAP (قائمة وقراءة وبحث وأكواد)، وYouTube تطبيق أصلي بحثاً وتشغيلاً؛ لا تصفهما كمتصفح ويب.
""".trimIndent()
