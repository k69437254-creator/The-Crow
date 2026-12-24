package com.thecrow.app

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object Http {
    suspend fun request(url: String, method: String = "GET", body: String? = null,
                        headers: Map<String, String> = emptyMap(), timeoutMs: Int = 30000,
                        viaTor: Boolean = false): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            // Tor عند طلب صريح ومتحقق؛ وإلا نفق الوكيل (VPN داخل
            // الوكيل فقط) إن كان مفعّلاً ومتحققاً، باستثناء العقل/
            // المحادثة وبيانات الدخول فتبقى مباشرة ولا تنقطع أبداً.
            val tunnel = AgentTunnel.javaProxy()
            val conn = (when {
                viaTor && TorState.active.value ->
                    URL(url).openConnection(torProxy())
                tunnel != null && !tunnelBypassHost(url) ->
                    URL(url).openConnection(tunnel)
                else -> URL(url).openConnection()
            }) as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TheCrow/1.4")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
            conn.disconnect()
            code to text
        }

    /** Always direct (proxy-list fetch, IP measurement): never tunnelled. */
    suspend fun requestDirect(url: String, timeoutMs: Int = 20000):
        Pair<Int, String> = withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection(java.net.Proxy.NO_PROXY)
                as HttpURLConnection
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 TheCrow/1.30")
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream
                else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() } ?: ""
            conn.disconnect(); code to text
        }

    suspend fun bytesAuth(url: String, headers: Map<String, String>,
                          timeoutMs: Int = 180000): Pair<Int, ByteArray> =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "TheCrow/1.7")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val data = stream?.use { it.readBytes() } ?: ByteArray(0)
            conn.disconnect()
            code to data
        }

    suspend fun requestBytes(url: String, body: String, headers: Map<String, String>,
                             timeoutMs: Int = 180000): Pair<Int, ByteArray> =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"; conn.doOutput = true
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val data = stream?.use { it.readBytes() } ?: ByteArray(0)
            conn.disconnect(); code to data
        }

    /** Binary download (images/media); returns status code to raw bytes. */
    suspend fun bytes(url: String, timeoutMs: Int = 90000): Pair<Int, ByteArray> =
        withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = timeoutMs; conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) TheCrow/1.4")
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val data = stream?.use { it.readBytes() } ?: ByteArray(0)
            conn.disconnect()
            code to data
        }
}

fun isPrivateHost(host: String): Boolean {
    val h = host.lowercase()
    if (h == "localhost" || h.endsWith(".local") || h.endsWith(".internal")) return true
    return try {
        InetAddress.getAllByName(host).any { it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress }
    } catch (e: Exception) { true }
}

fun stripHtml(html: String): String = html
    .replace(Regex("(?is)<script.*?</script>|<style.*?</style>|<noscript.*?</noscript>"), " ")
    .replace(Regex("(?s)<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&#39;", "'")
    .replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n").trim()

object WebTools {
    suspend fun search(query: String, viaTor: Boolean = false): String {
        val q = URLEncoder.encode(query, "UTF-8")
        val timeout = if (viaTor) 60000 else 30000
        // DuckDuckGo HTML first, Bing fallback. No key needed.
        try {
            val (code, html) = Http.request("https://html.duckduckgo.com/html/?q=$q",
                timeoutMs = timeout, viaTor = viaTor)
            if (code == 200) {
                val links = Regex("""<a[^>]+class="result__a"[^>]+href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
                    .findAll(html).take(8).map { m ->
                        var href = m.groupValues[1].replace("&amp;", "&")
                        Regex("uddg=([^&]+)").find(href)?.let { href = java.net.URLDecoder.decode(it.groupValues[1], "UTF-8") }
                        "- ${stripHtml(m.groupValues[2])}\n  $href"
                    }.toList()
                if (links.isNotEmpty()) return "نتائج بحث عن «$query»:\n" + links.joinToString("\n")
            }
        } catch (e: Exception) { /* fall through */ }
        val (code, html) = Http.request("https://www.bing.com/search?q=$q",
            timeoutMs = timeout, viaTor = viaTor)
        if (code != 200) return "فشل البحث (HTTP $code). جرّب صياغة أخرى."
        val items = Regex("""<li class="b_algo".*?<h2[^>]*><a[^>]+href="([^"]+)"[^>]*>(.*?)</a>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(html).take(8).map { "- ${stripHtml(it.groupValues[2])}\n  ${it.groupValues[1]}" }.toList()
        return if (items.isEmpty()) "لا نتائج واضحة عن «$query»." else "نتائج بحث عن «$query»:\n" + items.joinToString("\n")
    }

    suspend fun fetch(url: String, viaTor: Boolean = false): String {
        val u = try { URL(url) } catch (e: Exception) { return "رابط غير صالح." }
        if (u.protocol !in listOf("http", "https")) return "فقط http/https."
        if (viaTor && !isTorUrlAllowed(url))
            return "رابط غير مسموح عبر Tor: فقط النطاقات العامة المشروعة و.onion، لا شبكة محلية/خاصة."
        if (!viaTor && withContext(Dispatchers.IO) { isPrivateHost(u.host) })
            return "محظور: عنوان داخلي/خاص."
        val (code, body) = Http.request(url,
            timeoutMs = if (viaTor) 60000 else 30000, viaTor = viaTor)
        val lower = body.lowercase()
        if (lower.contains("captcha") || lower.contains("are you a robot") || code == 401 || code == 403)
            return "الصفحة محمية بتسجيل دخول/CAPTCHA/حاجز (HTTP $code). لا أتجاوز الحواجز؛ افتحها بنافذة تسجيل الدخول وسجّل بنفسك إن لزم.\nالمصدر: $url"
        if (code !in 200..299) return "HTTP $code من $url"
        return "المصدر: $url\n\n" + stripHtml(body).take(12000)
    }
}

/** الغراب's computer: a real persistent workspace inside Android app sandbox. */
class Computer(private val root: File) {
    private fun resolve(path: String): File {
        val f = File(root, path.removePrefix("/")).canonicalFile
        require(f.path.startsWith(root.canonicalFile.path)) { "مسار خارج مساحة العمل" }
        return f
    }
    fun list(path: String): String {
        val dir = resolve(path.ifBlank { "workspace" })
        if (!dir.exists()) return "لا يوجد: $path"
        val entries = dir.listFiles()?.sortedBy { it.name }?.map {
            (if (it.isDirectory) "📁 " else "📄 ") + it.name + if (it.isFile) " (${it.length()} B)" else ""
        } ?: emptyList()
        return if (entries.isEmpty()) "(فارغ) $path" else entries.joinToString("\n")
    }
    fun read(path: String): String {
        LiveWork.log("يقرأ ملفاً", path, "file")
        val f = resolve(path)
        if (!f.isFile) return "لا ملف: $path"
        if (f.length() > 512_000) return "الملف كبير (${f.length()} B)؛ اقرأ جزءاً بالتيرمنال."
        return f.readText(Charsets.UTF_8).take(20000)
    }
    fun write(path: String, content: String): String {
        LiveWork.code(path, content)
        val f = resolve(path); f.parentFile?.mkdirs()
        f.writeText(content, Charsets.UTF_8)
        return "كُتب ${f.length()} بايت إلى $path"
    }
    fun delete(path: String): String {
        val f = resolve(path)
        return if (f.exists() && f.deleteRecursively()) "حُذف $path" else "تعذّر حذف $path"
    }
    suspend fun terminal(command: String): String = withContext(Dispatchers.IO) {
        val blocked = listOf("rm -rf /", "mkfs", "shutdown", "reboot", ":(){", "dd if=", "> /dev/")
        LiveWork.term(command)
        if (blocked.any { command.contains(it) }) return@withContext "أمر مدمّر محظور."
        val work = File(root, "workspace").apply { mkdirs() }
        // Redirect to a file: reading after waitFor deadlocks on large output.
        val outFile = File(root, "logs/terminal_out.txt").apply { parentFile?.mkdirs() }
        val proc = try {
            ProcessBuilder("/system/bin/sh", "-c", command)
                .directory(work).redirectErrorStream(true).redirectOutput(outFile)
                .apply { environment()["HOME"] = root.absolutePath; environment()["CROW_COMPUTER"] = root.absolutePath }
                .start()
        } catch (e: Throwable) {
            return@withContext "تعذّر تشغيل التيرمنال: ${e.message ?: e.javaClass.simpleName}"
        }
        Crow149Processes.register(proc)
        var finished = false
        try {
            val deadline149 = System.currentTimeMillis() + 120_000L
            while (System.currentTimeMillis() < deadline149) {
                kotlinx.coroutines.currentCoroutineContext()
                    .ensureActive()
                if (Crow141Stop.latchedAt > 0) {
                    proc.destroyForcibly()
                    throw kotlinx.coroutines.CancellationException(
                        "أوقف آرام كل شيء")
                }
                if (proc.waitFor(300, TimeUnit.MILLISECONDS)) {
                    finished = true; break
                }
                // 1.53: stream output live, moment by moment —
                // the terminal screen must move while he works.
                try {
                    if (outFile.isFile && outFile.length() > 0)
                        LiveWork.streamOutput(
                            outFile.readText(Charsets.UTF_8).takeLast(6000))
                } catch (_: Throwable) { }
            }
        } finally { Crow149Processes.unregister(proc) }
        if (!finished) { proc.destroyForcibly(); return@withContext "انتهت المهلة (120 ثانية) وأُوقف الأمر." }
        val out = try { outFile.readText(Charsets.UTF_8).take(12000) } catch (e: Throwable) { "" }
        // 1.53: even a fast command's real output lands on the
        // live terminal (it never streamed if it ended <300ms).
        if (out.isNotBlank()) LiveWork.streamOutput(out.takeLast(6000))
        "exit=${proc.exitValue()}\n$out"
    }
}

/** Real GitHub REST with a token the owner enters himself (encrypted on device). */
class GitHub(private val token: () -> String) {
    private suspend fun api(method: String, path: String, body: JSONObject? = null): Pair<Int, String> {
        val t = token()
        if (t.isBlank()) return 0 to "لا يوجد GitHub token. أضفه من الإعدادات (يسجّله آرام بنفسه)."
        return Http.request("https://api.github.com$path", method, body?.toString(), mapOf(
            "Authorization" to "Bearer $t", "Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28", "Content-Type" to "application/json"))
    }
    suspend fun apiRaw(method: String, path: String, body: JSONObject? = null): Pair<Int, String> =
        api(method, path, body)
    suspend fun login(): String? {
        val (c, b) = api("GET", "/user")
        return if (c == 200) JSONObject(b).optString("login").ifBlank { null } else null
    }
    suspend fun me(): String { val (c, b) = api("GET", "/user")
        return if (c == 200) "الحساب: " + JSONObject(b).optString("login") else "HTTP $c: ${b.take(300)}" }
    suspend fun listRepos(): String { val (c, b) = api("GET", "/user/repos?per_page=50&sort=updated")
        if (c != 200) return "HTTP $c: ${b.take(300)}"
        val arr = JSONArray(b); return (0 until arr.length()).joinToString("\n") {
            val o = arr.getJSONObject(it); "- ${o.optString("full_name")} (${o.optString("default_branch")}) ${o.optString("description")}" } }
    suspend fun getFile(owner: String, repo: String, path: String, ref: String): String {
        val (c, b) = api("GET", "/repos/$owner/$repo/contents/$path" + if (ref.isNotBlank()) "?ref=$ref" else "")
        if (c != 200) return "HTTP $c: ${b.take(300)}"
        val o = JSONObject(b)
        val content = String(Base64.decode(o.optString("content").replace("\n", ""), Base64.DEFAULT), Charsets.UTF_8)
        return content.take(20000)
    }
    suspend fun putFile(owner: String, repo: String, path: String, content: String, message: String, branch: String): String {
        var sha: String? = null
        val (gc, gb) = api("GET", "/repos/$owner/$repo/contents/$path" + if (branch.isNotBlank()) "?ref=$branch" else "")
        if (gc == 200) sha = JSONObject(gb).optString("sha").ifBlank { null }
        val body = JSONObject().put("message", message)
            .put("content", Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP))
        if (sha != null) body.put("sha", sha)
        if (branch.isNotBlank()) body.put("branch", branch)
        val (c, b) = api("PUT", "/repos/$owner/$repo/contents/$path", body)
        return if (c in 200..201) "رُفع $path إلى $owner/$repo — commit: " +
            JSONObject(b).optJSONObject("commit")?.optString("html_url") else "HTTP $c: ${b.take(400)}"
    }
    suspend fun createRepo(name: String, description: String, privateRepo: Boolean): String {
        val (c, b) = api("POST", "/user/repos", JSONObject().put("name", name)
            .put("description", description).put("private", privateRepo).put("auto_init", true))
        return if (c == 201) "أُنشئ المستودع: " + JSONObject(b).optString("html_url") else "HTTP $c: ${b.take(400)}"
    }
    suspend fun createBranch(owner: String, repo: String, branch: String, from: String): String {
        val (c, b) = api("GET", "/repos/$owner/$repo/git/ref/heads/$from")
        if (c != 200) return "HTTP $c: ${b.take(300)}"
        val sha = JSONObject(b).optJSONObject("object")?.optString("sha") ?: return "لا SHA للفرع $from"
        val (c2, b2) = api("POST", "/repos/$owner/$repo/git/refs",
            JSONObject().put("ref", "refs/heads/$branch").put("sha", sha))
        return if (c2 == 201) "أُنشئ الفرع $branch من $from" else "HTTP $c2: ${b2.take(400)}"
    }
    suspend fun listCommits(owner: String, repo: String, branch: String): String {
        val (c, b) = api("GET", "/repos/$owner/$repo/commits?per_page=10" + if (branch.isNotBlank()) "&sha=$branch" else "")
        if (c != 200) return "HTTP $c: ${b.take(300)}"
        val arr = JSONArray(b); return (0 until arr.length()).joinToString("\n") {
            val o = arr.getJSONObject(it)
            "- ${o.optString("sha").take(7)} ${o.optJSONObject("commit")?.optString("message")?.lineSequence()?.firstOrNull()}" }
    }
}
