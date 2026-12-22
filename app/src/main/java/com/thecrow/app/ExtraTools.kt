package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.net.URLEncoder

/**
 * Extra real free tools (batch of 27): deep multi-source search, GitHub public
 * intelligence, certificate transparency, wayback, redirect chains, security
 * header grading, authorized port check, academic/news/code Q&A search,
 * translation, QR generation and local text utilities. Every network tool
 * uses a free no-key public endpoint and refuses private/internal hosts;
 * defensive/authorized use only, no bypassing logins/CAPTCHA/paywalls.
 */
object ExtraNet {
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun ghHeaders(token: String): Map<String, String> {
        val h = mutableMapOf("Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28")
        if (token.isNotBlank()) h["Authorization"] = "Bearer $token"
        return h
    }

    /** Deep search: several legitimate public sources in parallel, deduplicated. */
    suspend fun deepSearch(query: String, token: String,
                           viaTor: Boolean = false): String = coroutineScope {
        // عبر Tor: بلا توكن GitHub حتى لا يُربط الحساب ببحث Tor.
        val jobs = listOf(
            async { runCatching { "【ويب】\n" + WebTools.search(query, viaTor) }.getOrElse { "" } },
            async { runCatching { "【GitHub】\n" + ProNet.githubRepoSearch(query,
                if (viaTor) "" else token, viaTor) }.getOrElse { "" } },
            async { runCatching { "【Hacker News】\n" + hackerNews(query, viaTor) }.getOrElse { "" } },
            async { runCatching { "【Crossref أكاديمي】\n" + crossref(query, viaTor) }.getOrElse { "" } },
            async { runCatching { "【ويكيبيديا】\n" + ProNet.wikiSummary(query, "ar", viaTor) }.getOrElse { "" } }
        )
        val parts = jobs.map { it.await() }.filter { it.isNotBlank() && !it.contains("فشل") }
        if (parts.isEmpty()) "تعذّر البحث العميق عن «$query» من كل المصادر الآن؛ جرّب بعد قليل."
        else "بحث عميق متعدد المصادر عن «$query»:\n\n" + parts.joinToString("\n\n").take(16000)
    }

    suspend fun hackerNews(query: String, viaTor: Boolean = false): String {
        val (code, body) = Http.request(
            "https://hn.algolia.com/api/v1/search?query=${enc(query)}&hitsPerPage=6",
            timeoutMs = if (viaTor) 45000 else 20000, viaTor = viaTor)
        if (code != 200) return "فشل Hacker News (HTTP $code)"
        val hits = JSONObject(body).optJSONArray("hits") ?: return "لا نتائج Hacker News."
        if (hits.length() == 0) return "لا نتائج Hacker News عن «$query»."
        return (0 until hits.length()).joinToString("\n") {
            val o = hits.getJSONObject(it)
            "- ${o.optString("title").ifBlank { o.optString("story_title") }} (${o.optInt("points")} نقطة)\n  " +
                o.optString("url").ifBlank { "https://news.ycombinator.com/item?id=" + o.optString("objectID") }
        }
    }

    suspend fun crossref(query: String, viaTor: Boolean = false): String {
        val (code, body) = Http.request(
            "https://api.crossref.org/works?query=${enc(query)}&rows=5&select=title,DOI,published,container-title",
            timeoutMs = if (viaTor) 45000 else 20000, viaTor = viaTor)
        if (code != 200) return "فشل Crossref (HTTP $code)"
        val items = JSONObject(body).optJSONObject("message")?.optJSONArray("items")
            ?: return "لا نتائج أكاديمية."
        if (items.length() == 0) return "لا نتائج أكاديمية عن «$query»."
        return (0 until items.length()).joinToString("\n") {
            val o = items.getJSONObject(it)
            val title = o.optJSONArray("title")?.optString(0) ?: "بلا عنوان"
            "- $title\n  https://doi.org/${o.optString("DOI")}"
        }
    }

    suspend fun arxiv(query: String): String {
        val (code, body) = Http.request(
            "https://export.arxiv.org/api/query?search_query=all:${enc(query)}&max_results=5",
            timeoutMs = 25000)
        if (code != 200) return "فشل arXiv (HTTP $code) — قد يكون حد معدل مؤقتاً."
        val entries = Regex("(?s)<entry>(.*?)</entry>").findAll(body).take(5).map { m ->
            val e = m.groupValues[1]
            val title = stripHtml(Regex("(?s)<title>(.*?)</title>").find(e)?.groupValues?.get(1) ?: "")
            val id = Regex("<id>(.*?)</id>").find(e)?.groupValues?.get(1)?.trim() ?: ""
            "- $title\n  $id"
        }.toList()
        return if (entries.isEmpty()) "لا أوراق arXiv عن «$query»."
            else "أوراق arXiv عن «$query»:\n" + entries.joinToString("\n")
    }

    suspend fun stackOverflow(query: String): String {
        val (code, body) = Http.request(
            "https://api.stackexchange.com/2.3/search/advanced?order=desc&sort=relevance" +
                "&q=${enc(query)}&site=stackoverflow&pagesize=6", timeoutMs = 20000)
        if (code != 200) return "فشل Stack Overflow (HTTP $code)"
        val items = JSONObject(body).optJSONArray("items") ?: return "لا نتائج."
        if (items.length() == 0) return "لا أسئلة Stack Overflow عن «$query»."
        return (0 until items.length()).joinToString("\n") {
            val o = items.getJSONObject(it)
            "- ${stripHtml(o.optString("title"))} (أجوبة: ${o.optInt("answer_count")}" +
                (if (o.optBoolean("is_answered")) "، محلول ✓" else "") + ")\n  ${o.optString("link")}"
        }
    }

    suspend fun githubCodeSearch(query: String, token: String): String {
        val (code, body) = Http.request(
            "https://api.github.com/search/code?q=${enc(query)}&per_page=8",
            headers = ghHeaders(token), timeoutMs = 25000)
        if (code == 401 || code == 403)
            return "بحث كود GitHub يحتاج ربط حسابك (من الإعدادات ← ربط GitHub)؛ بحث المستودعات العام يعمل دون ربط."
        if (code != 200) return "فشل بحث كود GitHub (HTTP $code): ${body.take(250)}"
        val items = JSONObject(body).optJSONArray("items") ?: return "لا نتائج كود."
        if (items.length() == 0) return "لا نتائج كود عن «$query»."
        return "نتائج كود GitHub عن «$query»:\n" + (0 until items.length()).joinToString("\n") {
            val o = items.getJSONObject(it)
            "- ${o.optJSONObject("repository")?.optString("full_name")}: ${o.optString("path")}\n  ${o.optString("html_url")}"
        }
    }

    suspend fun githubUserInfo(user: String, token: String): String {
        val (code, body) = Http.request("https://api.github.com/users/${enc(user.trim())}",
            headers = ghHeaders(token), timeoutMs = 20000)
        if (code != 200) return "لا مستخدم GitHub بهذا الاسم أو فشل (HTTP $code)."
        val o = JSONObject(body)
        return "GitHub ${o.optString("login")} — ${o.optString("name")}\n" +
            "${o.optString("bio")}\nمستودعات عامة: ${o.optInt("public_repos")}، " +
            "متابِعون: ${o.optInt("followers")}، منذ: ${o.optString("created_at").take(10)}\n${o.optString("html_url")}"
    }

    suspend fun githubRepoInfo(owner: String, repo: String, token: String): String {
        val (code, body) = Http.request("https://api.github.com/repos/${enc(owner)}/${enc(repo)}",
            headers = ghHeaders(token), timeoutMs = 20000)
        if (code != 200) return "لا مستودع $owner/$repo أو فشل (HTTP $code)."
        val o = JSONObject(body)
        return "${o.optString("full_name")} ★${o.optInt("stargazers_count")} " +
            "⑂${o.optInt("forks_count")} ${o.optString("language")}\n${o.optString("description")}\n" +
            "الفرع الافتراضي: ${o.optString("default_branch")}، آخر دفع: ${o.optString("pushed_at").take(10)}، " +
            "قضايا مفتوحة: ${o.optInt("open_issues_count")}\n${o.optString("html_url")}"
    }

    suspend fun githubIssues(owner: String, repo: String, token: String): String {
        val (code, body) = Http.request(
            "https://api.github.com/repos/${enc(owner)}/${enc(repo)}/issues?state=open&per_page=10",
            headers = ghHeaders(token), timeoutMs = 20000)
        if (code != 200) return "فشل جلب قضايا $owner/$repo (HTTP $code)."
        val arr = JSONArray(body)
        if (arr.length() == 0) return "لا قضايا مفتوحة في $owner/$repo."
        return "قضايا مفتوحة في $owner/$repo:\n" + (0 until arr.length()).joinToString("\n") {
            val o = arr.getJSONObject(it)
            "- #${o.optInt("number")} ${o.optString("title")}\n  ${o.optString("html_url")}"
        }
    }

    suspend fun githubReleases(owner: String, repo: String, token: String): String {
        val (code, body) = Http.request(
            "https://api.github.com/repos/${enc(owner)}/${enc(repo)}/releases?per_page=6",
            headers = ghHeaders(token), timeoutMs = 20000)
        if (code != 200) return "فشل جلب إصدارات $owner/$repo (HTTP $code)."
        val arr = JSONArray(body)
        if (arr.length() == 0) return "لا إصدارات منشورة في $owner/$repo."
        return "إصدارات $owner/$repo:\n" + (0 until arr.length()).joinToString("\n") {
            val o = arr.getJSONObject(it)
            "- ${o.optString("tag_name")} ${o.optString("name")} (${o.optString("published_at").take(10)})\n  ${o.optString("html_url")}"
        }
    }

    suspend fun certTransparency(domain: String): String {
        val d = domain.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (d.isBlank() || withContext(Dispatchers.IO) { isPrivateHost(d) })
            return "محظور أو نطاق غير صالح: $domain"
        val (code, body) = Http.request("https://crt.sh/?q=%25.${enc(d)}&output=json", timeoutMs = 30000)
        if (code != 200) return "فشل سجل الشهادات crt.sh (HTTP $code) — جرّب بعد قليل."
        val names = try {
            val arr = JSONArray(body)
            (0 until arr.length()).flatMap {
                arr.getJSONObject(it).optString("name_value").split("\n")
            }.map { it.trim().lowercase() }.filter { it.isNotBlank() && !it.startsWith("*") }
                .distinct().sorted()
        } catch (e: Throwable) { emptyList() }
        if (names.isEmpty()) return "لا شهادات مسجلة لنطاقات فرعية من $d في سجلات الشفافية."
        return "نطاقات فرعية ظاهرة في شهادات $d (${names.size}):\n" +
            names.take(60).joinToString("\n") { "- $it" } +
            if (names.size > 60) "\n…و${names.size - 60} غيرها" else ""
    }

    suspend fun wayback(url: String): String {
        val (code, body) = Http.request(
            "https://archive.org/wayback/available?url=${enc(url.trim())}", timeoutMs = 20000)
        if (code != 200) return "فشل أرشيف الإنترنت (HTTP $code)."
        val snap = JSONObject(body).optJSONObject("archived_snapshots")?.optJSONObject("closest")
            ?: return "لا نسخة مؤرشفة من $url."
        return "أقرب نسخة مؤرشفة من $url:\n${snap.optString("url")}\nبتاريخ: ${snap.optString("timestamp")}"
    }

    suspend fun redirectChain(url: String): String = withContext(Dispatchers.IO) {
        var current = url.trim()
        val hops = mutableListOf<String>()
        repeat(10) {
            val u = try { URL(current) } catch (e: Exception) { return@withContext "رابط غير صالح." }
            if (u.protocol !in listOf("http", "https")) return@withContext "فقط http/https."
            if (isPrivateHost(u.host)) return@withContext "محظور: عنوان داخلي/خاص في السلسلة."
            val conn = u.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 15000; conn.readTimeout = 15000
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TheCrow")
            try {
                val code = conn.responseCode
                hops.add("$code  $current")
                val loc = conn.getHeaderField("Location")
                if (code in 300..399 && !loc.isNullOrBlank()) {
                    current = URL(u, loc).toString()
                } else return@withContext "سلسلة التحويل:\n" + hops.joinToString("\n↓\n")
            } finally { conn.disconnect() }
        }
        "سلسلة تحويل طويلة (10 قفزات فأكثر):\n" + hops.joinToString("\n↓\n")
    }

    suspend fun securityHeaders(url: String): String {
        val raw = ProNet.httpHeaders(url)
        if (!raw.startsWith("HTTP")) return raw
        val lower = raw.lowercase()
        val checks = listOf(
            "strict-transport-security" to "HSTS",
            "content-security-policy" to "CSP",
            "x-frame-options" to "X-Frame-Options",
            "x-content-type-options" to "X-Content-Type-Options",
            "referrer-policy" to "Referrer-Policy",
            "permissions-policy" to "Permissions-Policy"
        )
        val present = checks.filter { lower.contains(it.first) }
        val missing = checks.filter { !lower.contains(it.first) }
        val grade = when (present.size) { 6 -> "A"; 5 -> "B"; 4 -> "C"; 3 -> "D"; else -> "F" }
        return "تقييم ترويسات أمان $url: $grade (${present.size}/6)\n" +
            "موجودة: ${present.joinToString("، ") { it.second }.ifBlank { "لا شيء" }}\n" +
            "ناقصة: ${missing.joinToString("، ") { it.second }.ifBlank { "لا شيء" }}\n\n$raw"
    }

    /** Single TCP connect to a host آرام owns/is authorized to test. */
    suspend fun portCheck(host: String, port: Int): String = withContext(Dispatchers.IO) {
        val h = host.trim().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (h.isBlank() || isPrivateHost(h)) return@withContext "محظور أو مضيف غير صالح: $host"
        val p = if (port in 1..65535) port else return@withContext "منفذ غير صالح: $port"
        val started = System.currentTimeMillis()
        try {
            Socket().use { s ->
                s.connect(InetSocketAddress(h, p), 6000)
                "المنفذ $p على $h مفتوح ✓ (اتصال TCP ناجح خلال ${System.currentTimeMillis() - started}ms). " +
                    "فحص منفذ واحد مصرّح فقط."
            }
        } catch (e: Throwable) {
            "المنفذ $p على $h مغلق أو مفلتر (${e.javaClass.simpleName})."
        }
    }

    suspend fun rdapIp(ip: String): String {
        val target = ip.trim()
        if (target.isBlank() || withContext(Dispatchers.IO) { isPrivateHost(target) })
            return "محظور أو IP غير صالح: $ip"
        val (code, body) = Http.request("https://rdap.org/ip/${enc(target)}",
            headers = mapOf("Accept" to "application/rdap+json"), timeoutMs = 25000)
        if (code != 200) return "فشل RDAP IP (HTTP $code)."
        val o = JSONObject(body)
        return "RDAP $target\nالاسم: ${o.optString("name")}، النطاق: ${o.optString("startAddress")} – " +
            "${o.optString("endAddress")}، البلد: ${o.optString("country")}، الحالة: ${o.optJSONArray("status")}"
    }

    suspend fun emailCheck(email: String): String {
        val e = email.trim()
        val syntax = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$").matches(e)
        if (!syntax) return "صيغة بريد غير صالحة: $email"
        val domain = e.substringAfter('@')
        val mx = runCatching { ProNet.dnsLookup(domain, "MX") }.getOrElse { "تعذّر فحص MX." }
        return "البريد $e: الصيغة صالحة ✓\nسجلات MX لنطاقه:\n$mx"
    }

    suspend fun translate(text: String, pair: String): String {
        val p = pair.ifBlank { "ar|en" }
        val (code, body) = Http.request(
            "https://api.mymemory.translated.net/get?q=${enc(text.take(450))}&langpair=${enc(p)}",
            timeoutMs = 20000)
        if (code != 200) return "فشلت الترجمة المجانية (HTTP $code) — حد معدل مؤقت غالباً، جرّب بعد قليل."
        val o = JSONObject(body)
        val translated = o.optJSONObject("responseData")?.optString("translatedText") ?: ""
        return if (translated.isBlank()) "لا ترجمة متاحة الآن." else translated
    }

    suspend fun qrImage(store: CrowStore, text: String): CreatedMedia {
        val url = "https://api.qrserver.com/v1/create-qr-code/?size=640x640&data=${enc(text)}"
        val (code, data) = Http.bytes(url, 30000)
        val isPng = data.size > 4 && data[0] == 0x89.toByte()
        if (code !in 200..299 || !isPng) throw IllegalStateException("خدمة QR المجانية ما ردّت (HTTP $code)")
        val dir = File(store.computer, "workspace/output").apply { mkdirs() }
        val f = File(dir, "crow_qr_${System.currentTimeMillis()}.png")
        withContext(Dispatchers.IO) { f.writeBytes(data) }
        return CreatedMedia(f, "image", "")
    }

    suspend fun packageInfoExtra(ecosystem: String, name: String): String {
        val eco = ecosystem.lowercase()
        return when (eco) {
            "pub", "dart", "flutter" -> {
                val (code, body) = Http.request("https://pub.dev/api/packages/${enc(name)}", timeoutMs = 20000)
                if (code != 200) "حزمة pub.dev غير موجودة أو فشل (HTTP $code): $name"
                else {
                    val latest = JSONObject(body).optJSONObject("latest")
                    val spec = latest?.optJSONObject("pubspec")
                    "pub.dev $name ${latest?.optString("version")}\n${spec?.optString("description")}\n" +
                        "https://pub.dev/packages/$name"
                }
            }
            "nuget", "dotnet", "csharp" -> {
                val (code, body) = Http.request(
                    "https://api.nuget.org/v3-flatcontainer/${enc(name.lowercase())}/index.json", timeoutMs = 20000)
                if (code != 200) "حزمة NuGet غير موجودة أو فشل (HTTP $code): $name"
                else {
                    val versions = JSONObject(body).optJSONArray("versions")
                    "NuGet $name — أحدث إصدار: ${versions?.optString(versions.length() - 1)}\n" +
                        "https://www.nuget.org/packages/$name"
                }
            }
            "rubygems", "ruby", "gem" -> {
                val (code, body) = Http.request(
                    "https://rubygems.org/api/v1/gems/${enc(name)}.json", timeoutMs = 20000)
                if (code != 200) "حزمة RubyGems غير موجودة أو فشل (HTTP $code): $name"
                else {
                    val o = JSONObject(body)
                    "RubyGems ${o.optString("name")} ${o.optString("version")}\n${o.optString("info")?.take(400)}\n" +
                        o.optString("project_uri")
                }
            }
            else -> ProNet.packageInfo(ecosystem, name)
        }
    }
}

// ---------- local text utilities ----------
fun textDiff(a: String, b: String): String {
    val la = a.lines(); val lb = b.lines()
    val removed = la.filter { it !in lb }
    val added = lb.filter { it !in la }
    if (removed.isEmpty() && added.isEmpty()) return "لا فروق بين النصين (نفس الأسطر)."
    return buildString {
        append("فروق: ${removed.size} سطراً محذوفاً/مختلفاً، ${added.size} سطراً مضافاً/مختلفاً\n")
        removed.take(30).forEach { append("- $it\n") }
        added.take(30).forEach { append("+ $it\n") }
    }.trim()
}

fun passwordStrength(password: String): String {
    var score = 0
    if (password.length >= 8) score++
    if (password.length >= 14) score++
    if (password.any { it.isLowerCase() } && password.any { it.isUpperCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++
    if (password.lowercase() in setOf("password", "12345678", "qwerty", "admin", "letmein")) score = 0
    val label = listOf("ضعيفة جداً", "ضعيفة", "متوسطة", "قوية", "قوية جداً", "ممتازة")[score.coerceIn(0, 5)]
    return "قوة كلمة السر: $label ($score/5)، الطول ${password.length}. " +
        "فحص محلي فقط، لم تُرسل لأي مكان."
}

fun cronExplain(expr: String): String {
    val parts = expr.trim().split(Regex("\\s+"))
    if (parts.size != 5) return "صيغة cron تحتاج 5 حقول: دقيقة ساعة يوم-شهر شهر يوم-أسبوع."
    val names = listOf("الدقيقة", "الساعة", "يوم الشهر", "الشهر", "يوم الأسبوع")
    return "تعبير cron «$expr»:\n" + parts.mapIndexed { i, p ->
        "- ${names[i]}: " + when {
            p == "*" -> "كل قيمة"
            p.startsWith("*/") -> "كل ${p.drop(2)}"
            p.contains('-') -> "من ${p.substringBefore('-')} إلى ${p.substringAfter('-')}"
            p.contains(',') -> "القيم $p"
            else -> "عند $p"
        }
    }.joinToString("\n")
}

fun colorConvert(value: String): String {
    val v = value.trim().removePrefix("#")
    val rgb = when {
        v.length == 6 && v.all { it in "0123456789abcdefABCDEF" } ->
            Triple(v.substring(0, 2).toInt(16), v.substring(2, 4).toInt(16), v.substring(4, 6).toInt(16))
        v.contains(',') -> {
            val p = v.split(',').mapNotNull { it.trim().toIntOrNull() }
            if (p.size == 3) Triple(p[0], p[1], p[2]) else return "صيغة لون غير مفهومة: $value (جرّب #C40F31 أو 196,15,49)"
        }
        else -> return "صيغة لون غير مفهومة: $value (جرّب #C40F31 أو 196,15,49)"
    }
    val (r, g, b) = rgb
    val hex = "#%02X%02X%02X".format(r, g, b)
    val max = maxOf(r, g, b) / 255.0; val min = minOf(r, g, b) / 255.0
    val l = (max + min) / 2
    return "اللون $hex = rgb($r, $g, $b)، إضاءة HSL تقريبية ${"%.0f".format(l * 100)}%"
}

fun timestampConvert(value: String): String {
    val v = value.trim()
    val asLong = v.toLongOrNull()
    return if (asLong != null) {
        val ms = if (asLong > 10_000_000_000L) asLong else asLong * 1000
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", java.util.Locale.US)
        "الطابع $v = ${fmt.format(java.util.Date(ms))}"
    } else {
        val parsed = listOf("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd").firstNotNullOfOrNull { pattern ->
            runCatching {
                java.text.SimpleDateFormat(pattern, java.util.Locale.US).parse(v)?.time
            }.getOrNull()
        } ?: return "تاريخ/طابع غير مفهوم: $value (جرّب 1735689600 أو 2026-01-01 12:00:00)"
        "التاريخ $v = طابع Unix ${parsed / 1000} (ثوانٍ) / $parsed (ميلي ثانية)"
    }
}

fun stringsFromWorkspace(root: File, path: String, minLen: Int): String {
    val f = File(root, path.removePrefix("/")).canonicalFile
    require(f.path.startsWith(root.canonicalFile.path)) { "مسار خارج مساحة العمل" }
    if (!f.isFile) return "لا ملف: $path"
    val head = ByteArray(minOf(f.length(), 16L * 1024 * 1024).toInt())
    f.inputStream().buffered().use { input ->
        var off = 0
        while (off < head.size) {
            val read = input.read(head, off, head.size - off)
            if (read <= 0) break
            off += read
        }
    }
    val strings = extractStrings(head, minLen.coerceIn(3, 32), 200)
    return if (strings.isEmpty()) "لا سلاسل نصية بطول $minLen فأكثر في ${f.name}."
        else "سلاسل ${f.name} (${strings.size}):\n" + strings.joinToString("\n") { "- $it" }
}

fun fileTypeOf(root: File, path: String): String {
    val f = File(root, path.removePrefix("/")).canonicalFile
    require(f.path.startsWith(root.canonicalFile.path)) { "مسار خارج مساحة العمل" }
    if (!f.isFile) return "لا ملف: $path"
    val head = ByteArray(512)
    val read = f.inputStream().use { it.read(head) }
    return "نوع ${f.name} من توقيعه: ${magicType(head.copyOf(maxOf(read, 0)))}\n" +
        "الحجم: ${f.length()} بايت"
}
