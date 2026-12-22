package com.thecrow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Real MCP (Model Context Protocol) client inside Crow.
 *
 * Transport: Streamable HTTP, JSON-RPC 2.0 — initialize handshake
 * (protocol 2025-03-26), notifications/initialized, tools/list,
 * resources/list, prompts/list, tools/call, resources/read. Plain JSON
 * and SSE (text/event-stream) responses are both parsed, and the
 * Mcp-Session-Id header is captured and replayed.
 *
 * Servers live in computer/mcp/servers.json; auth tokens are Aram's own,
 * stored encrypted in CrowStore secrets (mcp_token_<slug>) and never
 * shown. Discovery results are cached in computer/mcp/discovery-*.json
 * and their tools are injected into the agent as mcp__<server>__<tool>
 * so Crow can call them directly. External servers and every MCP tool
 * call require Aram's approval in the agent; no unknown external code
 * is ever downloaded or run — MCP here is remote tool invocation only.
 * Only public https endpoints are accepted.
 */
data class McpServer(val name: String, val url: String,
                     val enabled: Boolean = true, val builtin: Boolean = false)

fun mcpSlug(name: String): String =
    name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
        .ifBlank { "server" }

fun mcpDynamicName(server: String, tool: String): String =
    "mcp__${mcpSlug(server)}__" +
        tool.replace(Regex("[^A-Za-z0-9_]+"), "_").trim('_')

/** Parse a JSON-RPC response body: plain JSON or SSE data: lines. */
fun parseMcpResponse(body: String, id: Int): JSONObject? {
    val trimmed = body.trim()
    if (trimmed.startsWith("{")) {
        return try { JSONObject(trimmed) } catch (e: Throwable) { null }
    }
    var fallback: JSONObject? = null
    for (line in body.lineSequence()) {
        val t = line.trim()
        if (!t.startsWith("data:")) continue
        val payload = t.removePrefix("data:").trim()
        if (!payload.startsWith("{")) continue
        val obj = try { JSONObject(payload) } catch (e: Throwable) { continue }
        if (obj.optInt("id", -1) == id) return obj
        if (obj.has("result") || obj.has("error")) fallback = obj
    }
    return fallback
}

fun mcpServersToJson(servers: List<McpServer>): String {
    val arr = JSONArray()
    servers.forEach { arr.put(JSONObject().put("name", it.name)
        .put("url", it.url).put("enabled", it.enabled)
        .put("builtin", it.builtin)) }
    return arr.toString()
}

fun mcpServersFromJson(text: String): List<McpServer> = try {
    val arr = JSONArray(text)
    (0 until arr.length()).map {
        val o = arr.getJSONObject(it)
        McpServer(o.optString("name"), o.optString("url"),
            o.optBoolean("enabled", true), o.optBoolean("builtin", false))
    }.filter { it.name.isNotBlank() && it.url.isNotBlank() }
} catch (e: Throwable) { emptyList() }

object CrowMcp {
    val DEFAULT_SERVERS = listOf(
        // Verified live 2026-12-23: initialize returns DeepWiki 4.0.2,
        // protocol 2025-03-26, tools/resources/prompts capabilities.
        McpServer("DeepWiki", "https://mcp.deepwiki.com/mcp",
            enabled = true, builtin = true))

    private fun dir(store: CrowStore): File =
        File(store.computer, "mcp").apply { mkdirs() }

    fun loadServers(store: CrowStore): List<McpServer> {
        val f = File(dir(store), "servers.json")
        if (!f.exists()) {
            saveServers(store, DEFAULT_SERVERS)
            return DEFAULT_SERVERS
        }
        val loaded = mcpServersFromJson(
            try { f.readText() } catch (e: Throwable) { "[]" })
        return loaded.ifEmpty { DEFAULT_SERVERS }
    }

    fun saveServers(store: CrowStore, servers: List<McpServer>) {
        try { File(dir(store), "servers.json")
            .writeText(mcpServersToJson(servers)) } catch (e: Throwable) { }
    }

    fun tokenKey(server: McpServer) = "mcp_token_${mcpSlug(server.name)}"

    fun validateUrl(url: String): String? {
        val u = try { URL(url.trim()) } catch (e: Throwable) {
            return "رابط MCP غير صالح." }
        if (u.protocol != "https")
            return "خوادم MCP الخارجية https فقط."
        if (isPrivateHost(u.host))
            return "لا أتصل بخادم MCP على شبكة خاصة/محلية."
        return null
    }

    private class Client(private val server: McpServer,
                         private val token: String) {
        private var sessionId = ""
        private var nextId = 0
        var protocolVersion = "2025-03-26"
        var serverInfo = ""

        private suspend fun post(payload: JSONObject): Pair<Int, String> =
            withContext(Dispatchers.IO) {
                val conn = URL(server.url).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.connectTimeout = 30000; conn.readTimeout = 60000
                conn.instanceFollowRedirects = true
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("Accept",
                    "application/json, text/event-stream")
                conn.setRequestProperty("User-Agent", "TheCrow-MCP/1.25")
                if (token.isNotBlank())
                    conn.setRequestProperty("Authorization", "Bearer $token")
                if (sessionId.isNotBlank())
                    conn.setRequestProperty("Mcp-Session-Id", sessionId)
                conn.setRequestProperty("MCP-Protocol-Version", protocolVersion)
                conn.doOutput = true
                conn.outputStream.use {
                    it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.getHeaderField("Mcp-Session-Id")?.let {
                    if (it.isNotBlank()) sessionId = it }
                val stream = if (code in 200..399) conn.inputStream
                    else conn.errorStream
                val text = stream?.bufferedReader(Charsets.UTF_8)?.use {
                    val sb = StringBuilder()
                    val buf = CharArray(8192)
                    while (true) {
                        val n = it.read(buf); if (n < 0) break
                        sb.append(buf, 0, n)
                        if (sb.length > 2_000_000) break
                    }
                    sb.toString()
                } ?: ""
                conn.disconnect()
                code to text
            }

        suspend fun rpc(method: String, params: JSONObject): JSONObject {
            val id = ++nextId
            val (code, body) = post(JSONObject().put("jsonrpc", "2.0")
                .put("id", id).put("method", method).put("params", params))
            val obj = parseMcpResponse(body, id)
                ?: throw IllegalStateException(
                    "MCP $method: HTTP $code — ${body.take(300)}")
            obj.optJSONObject("error")?.let {
                throw IllegalStateException("MCP $method خطأ " +
                    "${it.optInt("code")}: ${it.optString("message")}") }
            return obj.optJSONObject("result") ?: JSONObject()
        }

        suspend fun notify(method: String) {
            try { post(JSONObject().put("jsonrpc", "2.0")
                .put("method", method).put("params", JSONObject())) }
            catch (e: Throwable) { /* notification is best-effort */ }
        }

        suspend fun initialize() {
            val result = rpc("initialize", JSONObject()
                .put("protocolVersion", protocolVersion)
                .put("capabilities", JSONObject())
                .put("clientInfo", JSONObject().put("name", "TheCrow")
                    .put("version", "1.25.0")))
            protocolVersion = result.optString("protocolVersion",
                protocolVersion).ifBlank { protocolVersion }
            val info = result.optJSONObject("serverInfo")
            serverInfo = listOf(info?.optString("name").orEmpty(),
                info?.optString("version").orEmpty())
                .filter { it.isNotBlank() }.joinToString(" ")
            notify("notifications/initialized")
        }
    }

    private fun client(store: CrowStore, server: McpServer): Client {
        validateUrl(server.url)?.let { throw IllegalStateException(it) }
        return Client(server, store.secrets.get(tokenKey(server)))
    }

    /** Connect + discover tools/resources/prompts, cache the result. */
    suspend fun discover(store: CrowStore, server: McpServer): String {
        val c = client(store, server)
        c.initialize()
        val tools = try { c.rpc("tools/list", JSONObject())
            .optJSONArray("tools") ?: JSONArray() }
            catch (e: Throwable) { JSONArray() }
        val resources = try { c.rpc("resources/list", JSONObject())
            .optJSONArray("resources") ?: JSONArray() }
            catch (e: Throwable) { JSONArray() }
        val prompts = try { c.rpc("prompts/list", JSONObject())
            .optJSONArray("prompts") ?: JSONArray() }
            catch (e: Throwable) { JSONArray() }
        val cache = JSONObject().put("server", server.name)
            .put("url", server.url).put("serverInfo", c.serverInfo)
            .put("protocolVersion", c.protocolVersion)
            .put("at", System.currentTimeMillis())
            .put("tools", tools).put("resources", resources)
            .put("prompts", prompts)
        try { File(dir(store), "discovery-${mcpSlug(server.name)}.json")
            .writeText(cache.toString()) } catch (e: Throwable) { }
        return buildString {
            append("اتصلت فعلياً بخادم MCP «${server.name}»")
            if (c.serverInfo.isNotBlank()) append(" (${c.serverInfo})")
            append(" بروتوكول ${c.protocolVersion}.\n")
            append("أدواته (${tools.length()}):\n")
            for (i in 0 until tools.length()) {
                val t = tools.getJSONObject(i)
                append("- ${mcpDynamicName(server.name, t.optString("name"))}: ")
                append(t.optString("description").take(200)).append("\n")
            }
            if (resources.length() > 0) {
                append("موارده (${resources.length()}):\n")
                for (i in 0 until minOf(resources.length(), 20)) {
                    val r = resources.getJSONObject(i)
                    append("- ${r.optString("uri")} ${r.optString("name")}\n")
                }
            }
            if (prompts.length() > 0)
                append("قوالبه (prompts): ${prompts.length()}\n")
        }.trim()
    }

    fun discoveryCache(store: CrowStore, server: McpServer): JSONObject? =
        try {
            val f = File(dir(store), "discovery-${mcpSlug(server.name)}.json")
            if (f.exists()) JSONObject(f.readText()) else null
        } catch (e: Throwable) { null }

    fun cacheStale(store: CrowStore): Boolean =
        loadServers(store).filter { it.enabled }.any { server ->
            val at = discoveryCache(store, server)?.optLong("at", 0L) ?: 0L
            System.currentTimeMillis() - at > 24 * 60 * 60 * 1000L
        }

    /** Auto-connect every enabled server; failures reported honestly. */
    suspend fun discoverAll(store: CrowStore): String {
        val enabled = loadServers(store).filter { it.enabled }
        if (enabled.isEmpty()) return "لا خوادم MCP مفعّلة."
        val parts = mutableListOf<String>()
        for (server in enabled) {
            parts += try { discover(store, server) }
            catch (e: Throwable) {
                "تعذّر الاتصال بخادم MCP «${server.name}» (${server.url}): " +
                    (e.message ?: e.javaClass.simpleName) }
        }
        return parts.joinToString("\n\n")
    }

    /** Discovered tools as agent tool definitions (mcp__server__tool). */
    fun dynamicTools(store: CrowStore): JSONArray {
        val out = JSONArray()
        loadServers(store).filter { it.enabled }.forEach { server ->
            val tools = discoveryCache(store, server)
                ?.optJSONArray("tools") ?: return@forEach
            for (i in 0 until tools.length()) {
                val t = tools.getJSONObject(i)
                val schema = t.optJSONObject("inputSchema")
                    ?: JSONObject().put("type", "object")
                if (!schema.has("type")) schema.put("type", "object")
                out.put(JSONObject().put("type", "function").put("function",
                    JSONObject()
                        .put("name", mcpDynamicName(server.name,
                            t.optString("name")))
                        .put("description", "[MCP ${server.name}] " +
                            t.optString("description").take(500) +
                            " (استدعاء خارجي بموافقة آرام)")
                        .put("parameters", schema)))
            }
        }
        return out
    }

    fun summary(store: CrowStore): String {
        val servers = loadServers(store)
        return buildString {
            append("خوادم MCP عند الغراب (${servers.size}):\n")
            servers.forEach { server ->
                val cache = discoveryCache(store, server)
                append("- ${server.name} — ${server.url} — ")
                append(if (server.enabled) "مفعّل" else "معطّل")
                append(if (store.secrets.has(tokenKey(server)))
                    " — توكن مشفر مضبوط" else " — بلا توكن")
                if (cache != null) append(" — اكتُشفت " +
                    "${cache.optJSONArray("tools")?.length() ?: 0} أداة و" +
                    "${cache.optJSONArray("resources")?.length() ?: 0} مورد")
                append("\n")
            }
        }.trim()
    }

    suspend fun callTool(store: CrowStore, serverName: String,
                         toolName: String, args: JSONObject): String {
        val server = loadServers(store).firstOrNull {
            it.name.equals(serverName, true) ||
                mcpSlug(it.name) == mcpSlug(serverName) }
            ?: return "لا خادم MCP باسم «$serverName». ${summary(store)}"
        if (!server.enabled) return "خادم MCP «${server.name}» معطّل."
        val c = client(store, server)
        c.initialize()
        val result = c.rpc("tools/call", JSONObject()
            .put("name", toolName).put("arguments", args))
        return formatResult(server, toolName, result)
    }

    suspend fun readResource(store: CrowStore, serverName: String,
                             uri: String): String {
        val server = loadServers(store).firstOrNull {
            it.name.equals(serverName, true) ||
                mcpSlug(it.name) == mcpSlug(serverName) }
            ?: return "لا خادم MCP باسم «$serverName»."
        if (!server.enabled) return "خادم MCP «${server.name}» معطّل."
        val c = client(store, server)
        c.initialize()
        val result = c.rpc("resources/read",
            JSONObject().put("uri", uri))
        val contents = result.optJSONArray("contents") ?: JSONArray()
        return buildString {
            append("مورد MCP من «${server.name}»: $uri\n")
            for (i in 0 until contents.length()) {
                val item = contents.getJSONObject(i)
                append(item.optString("text").take(12000)).append("\n")
            }
        }.trim()
    }

    private fun formatResult(server: McpServer, toolName: String,
                             result: JSONObject): String {
        val content = result.optJSONArray("content") ?: JSONArray()
        val parts = mutableListOf<String>()
        for (i in 0 until content.length()) {
            val item = content.getJSONObject(i)
            when (item.optString("type")) {
                "text" -> parts += item.optString("text")
                "resource" -> parts += item.optJSONObject("resource")
                    ?.optString("text").orEmpty()
                else -> parts += "[${item.optString("type")} من MCP]"
            }
        }
        result.optJSONObject("structuredContent")?.let {
            parts += it.toString() }
        val head = if (result.optBoolean("isError"))
            "أداة MCP «$toolName» من «${server.name}» رجعت خطأ:\n"
        else "نتيجة أداة MCP «$toolName» من «${server.name}»:\n"
        return head + parts.filter { it.isNotBlank() }
            .joinToString("\n").take(16000)
            .ifBlank { "(لا محتوى نصي في النتيجة)" }
    }
}
