package com.thecrow.app

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Batch 126 desktop apps: twelve real working windows on Crow's computer.
 * Every app reads/writes the actual files, database, schedules, secrets
 * (names only — values are never shown) and network tools already in the
 * app. Nothing here is a decorative icon: each action either does its real
 * job or reports the honest failure. Back/close is handled by the parent.
 */
val CROW126_DESKTOP_APPS: List<DesktopApp> = listOf(
    DesktopApp("codelab", "Code Lab", Icons.Filled.Code, Color(0xFF9BE7C4)),
    DesktopApp("security", "Security Center", Icons.Filled.Security, Color(0xFFE85D5D)),
    DesktopApp("projects", "Project Dashboard", Icons.Filled.Dashboard, Color(0xFFFFC46B)),
    DesktopApp("database", "Database Explorer", Icons.Filled.Storage, Color(0xFF7CE7D4)),
    DesktopApp("media", "Media Studio", Icons.Filled.PhotoLibrary, Color(0xFFB388E0)),
    DesktopApp("notes", "Notes & Docs", Icons.Filled.Description, Color(0xFFD8DCE6)),
    DesktopApp("scheduler", "Task Scheduler", Icons.Filled.Schedule, Color(0xFF5DB9E8)),
    DesktopApp("network", "Network Tools", Icons.Filled.NetworkCheck, Color(0xFF9BE7C4)),
    DesktopApp("vault", "Password Vault", Icons.Filled.VpnKey, Color(0xFFFFC46B)),
    DesktopApp("automation", "Automation Studio", Icons.Filled.SmartToy, Color(0xFF7CE7D4)),
    DesktopApp("learning", "Learning Center", Icons.Filled.School, Color(0xFFB388E0)),
    DesktopApp("screenshots", "Screenshot Manager", Icons.Filled.Image, Color(0xFFE8E4D8))
)

/** Renders one batch-126 app; returns true when [appId] is one of ours. */
@Composable
fun Crow126DesktopApp(store: CrowStore, appId: String, open: (String) -> Unit): Boolean {
    val app = CROW126_DESKTOP_APPS.firstOrNull { it.id == appId } ?: return false
    // 1.78: ordered luxurious crow shell, real functions inside.
    Crow178AppShell(app) {
            key(appId) {
                when (appId) {
                    "codelab" -> C126CodeLab(store)
                    "security" -> C126Security(store)
                    "projects" -> C126Projects(store, open)
                    "database" -> C126Database(store)
                    "media" -> C126Media(store)
                    "notes" -> C126Notes(store)
                    "scheduler" -> C126Scheduler(store)
                    "network" -> C126Network(store)
                    "vault" -> C126Vault(store)
                    "automation" -> C126Automation(store)
                    "learning" -> C126Learning(store, open)
                    "screenshots" -> C126Screenshots(store)
                }
            }
    }
    return true
}

// ---------------------------------------------------------------- helpers

@Composable
private fun c126Field(
    value: String, onChange: (String) -> Unit, label: String,
    modifier: Modifier = Modifier.fillMaxWidth(),
    singleLine: Boolean = true, password: Boolean = false, minLines: Int = 1
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label, color = Dim) },
        modifier = modifier, singleLine = singleLine, minLines = minLines,
        visualTransformation = if (password) PasswordVisualTransformation()
            else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Bone, unfocusedTextColor = Bone,
            focusedBorderColor = Blood, unfocusedBorderColor = Dim,
            cursorColor = Blood, focusedContainerColor = Panel2,
            unfocusedContainerColor = Panel2
        )
    )
}

@Composable
private fun c126Btn(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = Blood, contentColor = Bone,
            disabledContainerColor = Panel2, disabledContentColor = Dim
        ),
        shape = RoundedCornerShape(14.dp)
    ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun c126Ghost(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick, enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, Blood.copy(alpha = 0.65f))
    ) { Text(text, color = Bone, fontSize = 13.sp) }
}

@Composable
private fun c126Out(text: String) {
    if (text.isBlank()) return
    SelectionContainer {
        Text(
            text, color = Bone, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(
                    Color(0xFF241019), Color(0xFF111118))))
                .crow180LuxuryFrame(14)
                .padding(12.dp)
        )
    }
}

@Composable
private fun c126Busy(busy: Boolean, label: String = "جارٍ التنفيذ فعلياً…") {
    if (!busy) return
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(color = Blood, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Dim, fontSize = 12.sp)
    }
}

@Composable
private fun c126Row(title: String, sub: String, selected: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(
                if (selected) Color(0xFF3D0714) else Color(0xFF241019),
                Color(0xFF111118), Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(700f, 300f)))
            .border(1.dp, if (selected) Blood
                else Blood.copy(alpha = 0.35f),
                RoundedCornerShape(14.dp))
            .crow180LuxuryFrame(14)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 10.dp)
    ) {
        Text(title, color = Bone, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (sub.isNotBlank()) Text(sub, color = Dim, fontSize = 11.sp,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

private fun c126Size(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / 1048576.0)
}

private fun c126Date(at: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(at))

/** Sampled decode so galleries never load full-size bitmaps into memory. */
private fun c126Bitmap(file: File, maxDim: Int = 720): Bitmap? = try {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) sample *= 2
    BitmapFactory.decodeFile(file.absolutePath,
        BitmapFactory.Options().apply { inSampleSize = sample })
} catch (e: Throwable) { null }

private suspend fun c126Io(block: suspend () -> String): String =
    withContext(Dispatchers.IO) {
        try { block() } catch (e: Throwable) {
            "تعذّر: ${e.message ?: e.javaClass.simpleName}"
        }
    }

/** Safe relative path inside [base]; null when it tries to escape. */
private fun c126Inside(base: File, rel: String): File? {
    val clean = rel.trim().replace('\\', '/').trimStart('/')
    if (clean.isBlank() || clean.split('/').any { it == ".." }) return null
    val f = File(base, clean)
    return if (f.canonicalPath.startsWith(base.canonicalPath + File.separator)) f else null
}

// ---------------------------------------------------------------- Code Lab

@Composable
private fun C126CodeLab(store: CrowStore) {
    val scope = rememberCoroutineScope()
    val workspace = remember { File(store.computer, "workspace").apply { mkdirs() } }
    var refresh by remember { mutableStateOf(0) }
    val files = remember(refresh) {
        val exts = setOf("py", "js", "lua", "java", "sql", "sh", "kt", "kts",
            "json", "md", "txt", "html", "css", "xml", "yml", "yaml")
        workspace.walkTopDown().maxDepth(4)
            .onEnter { it.name != ".crow-linux" && it.name != "output" }
            .filter { it.isFile && it.extension.lowercase() in exts && it.length() < 400_000 }
            .sortedByDescending { it.lastModified() }.take(60).toList()
    }
    var path by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var cmd by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun rel(f: File) = f.relativeTo(workspace).path.replace('\\', '/')
    fun save(): String {
        val f = c126Inside(workspace, path) ?: return "اختر ملفاً أو أنشئ واحداً أولاً."
        f.parentFile?.mkdirs(); f.writeText(code)
        refresh++
        return "حُفظ فعلياً: workspace/${rel(f)} (${c126Size(f.length())})"
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ملفات workspace (${files.size}) — اضغط ملفاً لتحريره وتشغيله",
                color = Dim, fontSize = 12.sp)
        }
        items(files, key = { it.absolutePath }) { f ->
            c126Row(rel(f), "${c126Size(f.length())} • ${c126Date(f.lastModified())}",
                selected = path == rel(f)) {
                path = rel(f)
                code = try { f.readText().take(120_000) } catch (e: Throwable) { "" }
                out = ""
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                c126Field(newName, { newName = it }, "ملف جديد: app.py / main.js / run.sh",
                    Modifier.weight(1f))
                c126Ghost("إنشاء") {
                    val f = c126Inside(workspace, newName)
                    if (f == null) out = "اسم غير صالح (لا .. ولا مسار مطلق)."
                    else {
                        f.parentFile?.mkdirs()
                        if (!f.exists()) f.writeText(
                            if (f.extension == "py") "print('مرحباً من الغراب')\n" else "")
                        path = rel(f); code = f.readText(); newName = ""; refresh++
                        out = "أُنشئ: workspace/${rel(f)}"
                    }
                }
            }
        }
        item {
            Text(if (path.isBlank()) "لا ملف مفتوح" else "workspace/$path",
                color = Bone, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            c126Field(code, { code = it }, "الكود", singleLine = false, minLines = 10,
                modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp))
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Ghost("حفظ", enabled = path.isNotBlank() && !busy) {
                    out = try { save() } catch (e: Throwable) { "تعذّر الحفظ: ${e.message}" }
                }
                c126Btn("تشغيل فعلي", enabled = path.isNotBlank() && !busy) {
                    val ext = path.substringAfterLast('.', "").lowercase()
                    val lang = mapOf("py" to "python", "js" to "javascript",
                        "lua" to "lua", "java" to "java", "sql" to "sql",
                        "sh" to "shell")[ext]
                    busy = true; out = ""
                    scope.launch {
                        out = try {
                            val saved = withContext(Dispatchers.IO) { save() }
                            if (lang == null)
                                "$saved\nلغة .$ext لا مشغّل مضمّن لها؛ شغّلها بأمر لينكس بالأسفل " +
                                    "(الملف على /root/workspace/$path)."
                            else withContext(Dispatchers.IO) {
                                runCode(store, lang, code, File(path).name) { }
                            }
                        } catch (e: Throwable) {
                            "تعذّر التشغيل: ${e.message ?: e.javaClass.simpleName}"
                        }
                        busy = false; refresh++
                    }
                }
                c126Ghost("تحديث") { refresh++ }
            }
            Spacer(Modifier.height(6.dp)); c126Busy(busy, "الكود يعمل فعلياً داخل التطبيق…")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                c126Field(cmd, { cmd = it }, "أمر لينكس الغراب (مثال: ls /root/workspace)",
                    Modifier.weight(1f))
                c126Ghost("نفّذ", enabled = cmd.isNotBlank() && !busy) {
                    busy = true
                    scope.launch {
                        out = try { CrowLinux.shell(store.appContext, cmd, 120) }
                            catch (e: Throwable) { "تعذّر: ${e.message}" }
                        busy = false; refresh++
                    }
                }
            }
        }
        item { c126Out(out) }
    }
}

// ------------------------------------------------------------ Security Center

@Composable
private fun C126Security(store: CrowStore) {
    val scope = rememberCoroutineScope()
    var domain by remember { mutableStateOf("") }
    var cve by remember { mutableStateOf("") }
    var authorized by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val host = domain.trim().removePrefix("https://").removePrefix("http://")
        .substringBefore('/').substringBefore(':')

    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("فحص دفاعي مصرّح فقط: DNS وTLS وترويسات أمان وRDAP وبحث CVE. " +
                "لا استغلال ولا تجاوز حواجز.", color = Dim, fontSize = 12.sp)
        }
        item { c126Field(domain, { domain = it }, "النطاق الذي تملكه / مصرّح بفحصه") }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(authorized, { authorized = it },
                    colors = CheckboxDefaults.colors(checkedColor = Blood))
                Text("أؤكد أن هذا النطاق لي أو مصرّح لي بفحصه دفاعياً",
                    color = Bone, fontSize = 13.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Btn("فحص شامل", enabled = authorized && host.isNotBlank() && !busy) {
                    busy = true; report = ""
                    scope.launch {
                        val parts = mutableListOf("تقرير أمان $host — ${c126Date(System.currentTimeMillis())}")
                        suspend fun add(title: String, block: suspend () -> String) {
                            parts += "\n== $title ==\n" + try { block() }
                                catch (e: Throwable) { "تعذّر: ${e.message}" }
                            report = parts.joinToString("\n")
                        }
                        add("DNS A") { ProNet.dnsLookup(host, "A") }
                        add("DNS AAAA") { ProNet.dnsLookup(host, "AAAA") }
                        add("DNS MX") { ProNet.dnsLookup(host, "MX") }
                        add("DNS TXT") { ProNet.dnsLookup(host, "TXT") }
                        add("TLS") { ProNet.tlsCheck(host, 443) }
                        add("ترويسات الأمان") { ExtraNet.securityHeaders("https://$host") }
                        add("RDAP / Whois") { ProNet.rdapDomain(host) }
                        busy = false
                    }
                }
                c126Ghost("حفظ التقرير", enabled = report.isNotBlank() && !busy) {
                    scope.launch {
                        report += "\n" + c126Io {
                            val dir = File(store.computer, "workspace/security").apply { mkdirs() }
                            val f = File(dir, "report-${host.ifBlank { "cve" }}-" +
                                "${System.currentTimeMillis()}.md")
                            f.writeText(report)
                            "حُفظ التقرير: workspace/security/${f.name}"
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp)); c126Busy(busy, "الفحص الشبكي جارٍ فعلياً…")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                c126Field(cve, { cve = it }, "بحث CVE (مثال CVE-2021-44228)",
                    Modifier.weight(1f))
                c126Ghost("ابحث", enabled = cve.isNotBlank() && !busy) {
                    busy = true
                    scope.launch {
                        report = try { ProNet.cveLookup(cve) }
                            catch (e: Throwable) { "تعذّر: ${e.message}" }
                        busy = false
                    }
                }
            }
        }
        item { c126Out(report) }
    }
}

// ----------------------------------------------------------- Project Dashboard

@Composable
private fun C126Projects(store: CrowStore, open: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    var github by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val hasToken = remember { store.secrets.has("github_token") }
    val local = remember(refresh) {
        val dir = File(store.computer, "projects").apply { mkdirs() }
        (dir.listFiles()?.filter { it.isDirectory } ?: emptyList())
            .sortedByDescending { it.lastModified() }.map { p ->
                val files = p.walkTopDown().maxDepth(6).filter { it.isFile }.take(2000).toList()
                Triple(p.name, files.size, files.sumOf { it.length() }) to p.lastModified()
            }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("مشاريع كمبيوتر الغراب (${local.size})", color = Bone,
                    fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f))
                c126Ghost("Code Lab") { open("codelab") }
                c126Ghost("تحديث") { refresh++ }
            }
        }
        if (local.isEmpty()) item {
            Text("لا مشاريع بعد في projects/ — أنشئ ملفاتك من Code Lab أو اطلب من الغراب بناء مشروع.",
                color = Dim, fontSize = 12.sp)
        }
        items(local, key = { it.first.first }) { (info, modified) ->
            c126Row(info.first,
                "${info.second} ملف • ${c126Size(info.third)} • آخر تعديل ${c126Date(modified)}") { }
        }
        item {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("GitHub", color = Bone, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                c126Btn(if (hasToken) "جلب المستودعات وCI" else "لا توكن مرتبط",
                    enabled = hasToken && !busy) {
                    busy = true; github = ""
                    scope.launch {
                        github = c126Io {
                            // Token read from the encrypted store, used only as
                            // the Authorization header, never displayed.
                            val gh = GitHub { store.secrets.get("github_token") }
                            kotlinx.coroutines.runBlocking {
                                val (code, body) = gh.apiRaw("GET",
                                    "/user/repos?per_page=30&sort=updated")
                                if (code != 200) "HTTP $code: ${body.take(300)}"
                                else {
                                    val arr = JSONArray(body)
                                    val lines = mutableListOf(
                                        "مستودعاتك (${arr.length()}) وآخر حالة CI:")
                                    for (i in 0 until minOf(arr.length(), 12)) {
                                        val o = arr.getJSONObject(i)
                                        val full = o.optString("full_name")
                                        var ci = "لا تشغيلات CI"
                                        try {
                                            val (c2, b2) = gh.apiRaw("GET",
                                                "/repos/$full/actions/runs?per_page=1")
                                            if (c2 == 200) {
                                                val runs = JSONObject(b2)
                                                    .optJSONArray("workflow_runs")
                                                if (runs != null && runs.length() > 0) {
                                                    val r = runs.getJSONObject(0)
                                                    ci = "CI: ${r.optString("name")} — " +
                                                        "${r.optString("status")}/" +
                                                        r.optString("conclusion")
                                                            .ifBlank { "جارٍ" }
                                                }
                                            } else ci = "CI: HTTP $c2"
                                        } catch (e: Throwable) { ci = "CI: تعذّر (${e.message})" }
                                        lines += "- $full (${o.optString("default_branch")})" +
                                            (if (o.optBoolean("private")) " خاص" else "") +
                                            "\n  $ci"
                                    }
                                    lines.joinToString("\n")
                                }
                            }
                        }
                        busy = false
                    }
                }
            }
            if (!hasToken) Text(
                "اربط GitHub من إعدادات التطبيق (التوكن يُدخله آرام بنفسه ويُحفظ مشفراً) " +
                    "لتظهر مستودعاتك وحالة CI هنا.", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp)); c126Busy(busy, "جارٍ جلب GitHub فعلياً…")
        }
        item { c126Out(github) }
    }
}

// ----------------------------------------------------------- Database Explorer

@Composable
private fun C126Database(store: CrowStore) {
    val scope = rememberCoroutineScope()
    val dbFile = remember {
        File(store.computer, "workspace/.crow-linux/db/crow.db")
            .apply { parentFile?.mkdirs() }
    }
    var refresh by remember { mutableStateOf(0) }
    var sql by remember { mutableStateOf("SELECT name FROM sqlite_master WHERE type='table'") }
    var out by remember { mutableStateOf("") }
    var lastCsv by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    fun query(stmt: String): Pair<String, String> {
        val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        try {
            val s = stmt.trim().trimEnd(';')
            if (s.startsWith("select", true) || s.startsWith("pragma", true) ||
                s.startsWith("with", true)) {
                db.rawQuery(s, null).use { c ->
                    val header = c.columnNames.toList()
                    val rows = mutableListOf<List<String>>()
                    while (c.moveToNext() && rows.size < 200)
                        rows += (0 until c.columnCount).map { c.getString(it) ?: "NULL" }
                    val text = (listOf(header.joinToString(" | ")) +
                        rows.map { it.joinToString(" | ") }).joinToString("\n") +
                        "\n(${rows.size} صف)"
                    val csv = (listOf(header) + rows).joinToString("\n") { r ->
                        r.joinToString(",") { "\"" + it.replace("\"", "\"\"") + "\"" } }
                    return text to csv
                }
            }
            db.execSQL(s)
            return "نُفّذ فعلياً: ${s.take(80)}" to ""
        } finally { db.close() }
    }

    val tables = remember(refresh) {
        try {
            val db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
            try {
                db.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table' " +
                        "AND name NOT LIKE 'sqlite_%' ORDER BY name", null).use { c ->
                    val names = mutableListOf<String>()
                    while (c.moveToNext()) names += c.getString(0)
                    names.map { t ->
                        var count = -1L
                        try {
                            db.rawQuery("SELECT COUNT(*) FROM \"$t\"", null).use { cc ->
                                if (cc.moveToFirst()) count = cc.getLong(0) }
                        } catch (e: Throwable) { }
                        t to count
                    }
                }
            } finally { db.close() }
        } catch (e: Throwable) { emptyList() }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("SQLite حقيقية: workspace/.crow-linux/db/crow.db " +
                "(${c126Size(dbFile.length())}) — نفس قاعدة أمر crow-db في لينكس الغراب.",
                color = Dim, fontSize = 12.sp)
        }
        item {
            Text("الجداول (${tables.size})", color = Bone, fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
        }
        if (tables.isEmpty()) item {
            Text("لا جداول بعد — أنشئ واحداً بالأسفل أو باستعلام CREATE TABLE.",
                color = Dim, fontSize = 12.sp)
        }
        items(tables, key = { it.first }) { (name, count) ->
            c126Row(name, if (count >= 0) "$count صف — اضغط للعرض" else "اضغط للعرض") {
                sql = "SELECT * FROM \"$name\" LIMIT 50"
                busy = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) {
                        try { query(sql) } catch (e: Throwable) {
                            "خطأ SQL: ${e.message}" to "" } }
                    out = r.first; lastCsv = r.second; busy = false
                }
            }
        }
        item {
            c126Field(sql, { sql = it }, "SQL (SELECT / CREATE / INSERT…)",
                singleLine = false, minLines = 2)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Btn("تنفيذ", enabled = sql.isNotBlank() && !busy) {
                    busy = true
                    scope.launch {
                        val r = withContext(Dispatchers.IO) {
                            try { query(sql) } catch (e: Throwable) {
                                "خطأ SQL: ${e.message}" to "" } }
                        out = r.first; lastCsv = r.second; busy = false; refresh++
                    }
                }
                c126Ghost("جدول ملاحظات", enabled = !busy) {
                    busy = true
                    scope.launch {
                        out = c126Io {
                            query("CREATE TABLE IF NOT EXISTS crow_notes(" +
                                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                                "text TEXT, at TEXT DEFAULT CURRENT_TIMESTAMP)").first +
                                "\nالجدول crow_notes جاهز."
                        }
                        busy = false; refresh++
                    }
                }
                c126Ghost("تصدير CSV", enabled = lastCsv.isNotBlank() && !busy) {
                    scope.launch {
                        out += "\n" + c126Io {
                            val dir = File(store.computer, "workspace/output")
                                .apply { mkdirs() }
                            val f = File(dir, "db-export-${System.currentTimeMillis()}.csv")
                            f.writeText(lastCsv)
                            "صُدّر فعلياً: workspace/output/${f.name} (${c126Size(f.length())})"
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp)); c126Busy(busy)
        }
        item { c126Out(out) }
    }
}

// ---------------------------------------------------------------- Media Studio

@Composable
private fun C126Media(store: CrowStore) {
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<File?>(null) }
    val media = remember(refresh) {
        val dir = File(store.computer, "workspace/output").apply { mkdirs() }
        dir.walkTopDown().maxDepth(2)
            .filter { it.isFile && it.extension.lowercase() in
                setOf("png", "jpg", "jpeg", "webp", "gif", "mp4", "mp3", "wav") }
            .sortedByDescending { it.lastModified() }.take(40).toList()
    }
    val preview = remember(selected?.absolutePath, selected?.lastModified()) {
        selected?.takeIf { it.extension.lowercase() in
            setOf("png", "jpg", "jpeg", "webp", "gif") }?.let { c126Bitmap(it, 900) }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            c126Field(prompt, { prompt = it }, "وصف الصورة (عربي أو إنكليزي)",
                singleLine = false, minLines = 2)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Btn("توليد صورة حقيقية", enabled = prompt.isNotBlank() && !busy) {
                    busy = true; out = ""
                    scope.launch {
                        out = try {
                            val created = CrowMedia.createImage(store, prompt)
                            selected = created.file; refresh++
                            "وُلّدت وحُفظت فعلياً: workspace/output/${created.file.name} " +
                                "(${c126Size(created.file.length())})"
                        } catch (e: Throwable) {
                            "تعذّر التوليد بصدق: ${e.message ?: e.javaClass.simpleName}"
                        }
                        busy = false
                    }
                }
                c126Ghost("تحديث") { refresh++ }
            }
            Spacer(Modifier.height(6.dp))
            c126Busy(busy, "التوليد والتحقق من الصورة جارٍ فعلياً…")
        }
        item { c126Out(out) }
        if (preview != null && selected != null) item {
            Column {
                Image(preview.asImageBitmap(), selected!!.name,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Blood.copy(alpha = 0.6f), RoundedCornerShape(12.dp)))
                Spacer(Modifier.height(4.dp))
                Text("${selected!!.name} • ${c126Size(selected!!.length())} • " +
                    c126Date(selected!!.lastModified()), color = Dim, fontSize = 11.sp)
            }
        }
        item {
            Text("آخر وسائط workspace/output (${media.size})", color = Bone,
                fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        if (media.isEmpty()) item {
            Text("لا وسائط بعد — ولّد أول صورة بالأعلى.", color = Dim, fontSize = 12.sp)
        }
        items(media, key = { it.absolutePath }) { f ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val thumb = remember(f.absolutePath, f.lastModified()) {
                    if (f.extension.lowercase() in setOf("png", "jpg", "jpeg", "webp", "gif"))
                        c126Bitmap(f, 160) else null
                }
                if (thumb != null) Image(thumb.asImageBitmap(), f.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(52.dp).clip(RoundedCornerShape(8.dp)))
                else Box(Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))
                    .background(Panel2), contentAlignment = Alignment.Center) {
                    Text(f.extension.uppercase(), color = Dim, fontSize = 10.sp)
                }
                Box(Modifier.weight(1f)) {
                    c126Row(f.name, "${c126Size(f.length())} • ${c126Date(f.lastModified())}",
                        selected = selected?.absolutePath == f.absolutePath) { selected = f }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Notes & Docs

@Composable
private fun C126Notes(store: CrowStore) {
    val dir = remember {
        File(store.computer, "memory/notes").apply { mkdirs() } }
    var refresh by remember { mutableStateOf(0) }
    var search by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }
    val notes = remember(refresh, search) {
        val all = (dir.listFiles()?.filter { it.isFile } ?: emptyList())
            .sortedByDescending { it.lastModified() }
        if (search.isBlank()) all else all.filter { f ->
            f.name.contains(search, true) ||
                try { f.readText().contains(search, true) } catch (e: Throwable) { false }
        }
    }
    fun fileFor(t: String): File? {
        val name = t.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .let { if (it.endsWith(".md") || it.endsWith(".txt")) it else "$it.md" }
        return c126Inside(dir, name)
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("ملاحظات محفوظة فعلياً في memory/notes بكمبيوتر الغراب.",
                color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            c126Field(search, { search = it }, "بحث نصي بالاسم والمحتوى")
        }
        items(notes, key = { it.absolutePath }) { f ->
            c126Row(f.name.removeSuffix(".md"),
                "${c126Size(f.length())} • ${c126Date(f.lastModified())} • " +
                    try { f.readText().replace('\n', ' ').take(80) }
                    catch (e: Throwable) { "" },
                selected = title == f.name.removeSuffix(".md")) {
                title = f.name.removeSuffix(".md")
                body = try { f.readText() } catch (e: Throwable) { "" }
                confirmDelete = false; out = ""
            }
        }
        if (notes.isEmpty()) item {
            Text(if (search.isBlank()) "لا ملاحظات بعد — اكتب أول واحدة بالأسفل."
                else "لا نتائج مطابقة لبحثك.", color = Dim, fontSize = 12.sp)
        }
        item {
            c126Field(title, { title = it; confirmDelete = false }, "عنوان الملاحظة")
            Spacer(Modifier.height(8.dp))
            c126Field(body, { body = it }, "النص", singleLine = false, minLines = 6,
                modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Btn("حفظ", enabled = title.isNotBlank()) {
                    val f = fileFor(title)
                    out = if (f == null) "عنوان غير صالح." else try {
                        f.writeText(body); refresh++
                        "حُفظت فعلياً: memory/notes/${f.name}"
                    } catch (e: Throwable) { "تعذّر الحفظ: ${e.message}" }
                }
                c126Ghost("جديدة") { title = ""; body = ""; out = ""; confirmDelete = false }
                if (!confirmDelete) c126Ghost("حذف", enabled = title.isNotBlank()) {
                    confirmDelete = true
                } else c126Btn("تأكيد الحذف") {
                    val f = fileFor(title)
                    out = if (f != null && f.exists() && f.delete()) {
                        title = ""; body = ""; refresh++; "حُذفت فعلياً."
                    } else "لا ملف مطابق لحذفه."
                    confirmDelete = false
                }
            }
        }
        item { c126Out(out) }
    }
}

// -------------------------------------------------------------- Task Scheduler

@Composable
private fun C126Scheduler(store: CrowStore) {
    var refresh by remember { mutableStateOf(0) }
    var task by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("60") }
    var out by remember { mutableStateOf("") }
    val schedules = remember(refresh) {
        store.loadSchedules().sortedBy { it.atMillis } }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("مهام مجدولة حقيقية: عند الموعد يستيقظ الغراب وينفّذها ويشعرك " +
                "(نفس نظام جدولة المحادثة).", color = Dim, fontSize = 12.sp)
        }
        item {
            Text("القادمة (${schedules.size})", color = Bone, fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
        }
        if (schedules.isEmpty()) item {
            Text("لا مهام مجدولة قادمة.", color = Dim, fontSize = 12.sp)
        }
        items(schedules, key = { it.id }) { s ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    c126Row(s.task, scheduleLabel(s.atMillis)) { }
                }
                c126Ghost("إلغاء") {
                    // Same proven pattern as smart_scheduler cancel: remove,
                    // clear the shared tag, re-queue the rest unchanged.
                    store.removeSchedule(s.id)
                    try {
                        WorkManager.getInstance(store.appContext)
                            .cancelAllWorkByTag("crow_schedule")
                        store.loadSchedules().forEach {
                            enqueueSchedule(store.appContext, it) }
                    } catch (e: Throwable) { }
                    out = "أُلغيت فعلياً: «${s.task}» وبقية المهام أُعيدت جدولتها كما هي."
                    refresh++
                }
            }
        }
        item {
            c126Field(task, { task = it }, "المهمة (مثال: ابحث عن أخبار كذا ولخّصها)",
                singleLine = false, minLines = 2)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                c126Field(minutes, { minutes = it.filter { c -> c.isDigit() } },
                    "بعد كم دقيقة؟", Modifier.weight(1f))
                c126Btn("جدولة", enabled = task.isNotBlank()) {
                    val mins = minutes.toLongOrNull()
                    if (mins == null || mins < 1) out = "أدخل عدد دقائق صحيحاً (1 فأكثر)."
                    else {
                        val s = CrowSchedule(
                            "sched_${System.currentTimeMillis()}",
                            task.trim().take(500),
                            System.currentTimeMillis() + mins * 60_000)
                        store.saveSchedule(s)
                        enqueueSchedule(store.appContext, s)
                        out = "⏰ جُدولت فعلياً: «${s.task}» — ${scheduleLabel(s.atMillis)}"
                        task = ""; refresh++
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("15" to "ربع ساعة", "60" to "ساعة", "1440" to "يوم").forEach { (v, l) ->
                    c126Ghost(l) { minutes = v }
                }
            }
        }
        item { c126Out(out) }
    }
}

// ---------------------------------------------------------------- Network Tools

@Composable
private fun C126Network(store: CrowStore) {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("443") }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val target = host.trim().removePrefix("https://").removePrefix("http://")
        .substringBefore('/').substringBefore(':')
    fun run(block: suspend () -> String) {
        busy = true
        scope.launch {
            out = try { block() } catch (e: Throwable) {
                "تعذّر: ${e.message ?: e.javaClass.simpleName}" }
            busy = false
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("أدوات شبكية دفاعية/تشخيصية على عناوين عامة فقط " +
                "(العناوين الداخلية محظورة).", color = Dim, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            c126Field(host, { host = it }, "نطاق أو IP عام (مثال: example.com)")
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Btn("Ping", enabled = target.isNotBlank() && !busy) {
                    run {
                        withContext(Dispatchers.IO) {
                            if (isPrivateHost(target)) "محظور: عنوان داخلي/خاص."
                            else {
                                val addr = InetAddress.getByName(target)
                                val t0 = System.currentTimeMillis()
                                val reachable = try { addr.isReachable(3000) }
                                    catch (e: Throwable) { false }
                                val ms = System.currentTimeMillis() - t0
                                var tcp = ""
                                if (!reachable) {
                                    val t1 = System.currentTimeMillis()
                                    tcp = try {
                                        Socket().use { s ->
                                            s.connect(InetSocketAddress(addr, 443), 4000) }
                                        "\nTCP 443: يرد خلال " +
                                            "${System.currentTimeMillis() - t1}ms " +
                                            "(ICMP محظور غالباً على أندرويد/الشبكات)."
                                    } catch (e: Throwable) {
                                        "\nTCP 443: لا رد (${e.javaClass.simpleName})." }
                                }
                                "Ping $target → ${addr.hostAddress}\n" +
                                    if (reachable) "يرد ICMP خلال ${ms}ms ✓"
                                    else "لا رد ICMP خلال ${ms}ms.$tcp"
                            }
                        }
                    }
                }
                c126Ghost("DNS", enabled = target.isNotBlank() && !busy) {
                    run {
                        val parts = mutableListOf<String>()
                        for (t in listOf("A", "AAAA", "MX", "NS", "TXT")) {
                            parts += try { ProNet.dnsLookup(target, t) }
                            catch (e: Throwable) { "$t: تعذّر (${e.message})" }
                        }
                        parts.joinToString("\n\n")
                    }
                }
                c126Ghost("Whois/RDAP", enabled = target.isNotBlank() && !busy) {
                    run {
                        if (target.matches(Regex("\\d+\\.\\d+\\.\\d+\\.\\d+")))
                            ExtraNet.rdapIp(target) else ProNet.rdapDomain(target)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                c126Ghost("معلومات IP", enabled = target.isNotBlank() && !busy) {
                    run { ProNet.ipInfo(target) } }
                c126Ghost("IPّي الحالي", enabled = !busy) { run { ProNet.ipInfo("") } }
                c126Field(port, { port = it.filter { c -> c.isDigit() } },
                    "منفذ", Modifier.weight(1f))
                c126Ghost("فحص منفذ", enabled = target.isNotBlank() && !busy) {
                    val p = port.toIntOrNull() ?: 443
                    run { ExtraNet.portCheck(target, p) }
                }
            }
            Spacer(Modifier.height(6.dp)); c126Busy(busy, "الفحص الشبكي جارٍ فعلياً…")
        }
        item { c126Out(out) }
    }
}

// ---------------------------------------------------------------- Password Vault

@Composable
private fun C126Vault(store: CrowStore) {
    // Names index only — values live encrypted in the AndroidKeyStore-backed
    // SecretStore and are NEVER read back or displayed by this app.
    val index = remember {
        File(store.computer, "memory/vault-index.txt").apply { parentFile?.mkdirs() } }
    var refresh by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf("") }
    val names = remember(refresh) {
        if (index.exists()) index.readLines().map { it.trim() }
            .filter { it.isNotBlank() }.distinct().sorted() else emptyList()
    }
    val systemSecrets = remember(refresh) {
        listOf("azure_key" to "مفتاح Azure", "github_token" to "توكن GitHub",
            "media_key" to "مفتاح الوسائط", "agent_email" to "بريد الوكيل",
            "agent_email_pass" to "كلمة سر بريد الوكيل")
            .map { (k, label) -> label to store.secrets.has(k) }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("خزنة مشفرة بمفتاح AndroidKeyStore (AES-GCM). تُعرض الأسماء فقط — " +
                "القيم لا تُقرأ ولا تظهر هنا أبداً.", color = Dim, fontSize = 12.sp)
        }
        item {
            Text("أسرار النظام (${systemSecrets.count { it.second }} محفوظة)",
                color = Bone, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        items(systemSecrets, key = { it.first }) { (label, present) ->
            c126Row(label, if (present) "محفوظ مشفراً ✓ (القيمة مخفية)"
                else "غير مضبوط بعد") { }
        }
        item {
            Text("خزنتي (${names.size})", color = Bone, fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
        }
        if (names.isEmpty()) item {
            Text("لا عناصر بعد — أضف اسماً وقيمة بالأسفل.", color = Dim, fontSize = 12.sp)
        }
        items(names, key = { it }) { n ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    c126Row(n, if (store.secrets.has("vault_$n"))
                        "محفوظ مشفراً ✓ (القيمة مخفية)" else "الاسم بالفهرس والقيمة مفقودة") { }
                }
                if (confirmDelete != n) c126Ghost("حذف") { confirmDelete = n }
                else c126Btn("تأكيد") {
                    store.secrets.put("vault_$n", "") // blank value removes the entry
                    val kept = names.filter { it != n }
                    index.writeText(kept.joinToString("\n") +
                        if (kept.isEmpty()) "" else "\n")
                    confirmDelete = ""; refresh++
                    out = "حُذف «$n» من الخزنة فعلياً."
                }
            }
        }
        item {
            c126Field(name, { name = it }, "اسم العنصر (مثال: حساب الموقع الفلاني)")
            Spacer(Modifier.height(8.dp))
            c126Field(value, { value = it }, "القيمة السرية (لن تظهر بعد الحفظ)",
                password = true)
            Spacer(Modifier.height(8.dp))
            c126Btn("حفظ مشفراً", enabled = name.isNotBlank() && value.isNotBlank()) {
                val n = name.trim().replace(Regex("\\s+"), "_").take(60)
                store.secrets.put("vault_$n", value)
                val all = (names + n).distinct().sorted()
                index.writeText(all.joinToString("\n") + "\n")
                name = ""; value = ""; refresh++
                out = "حُفظ «$n» مشفراً فعلياً. القيمة لا تُعرض هنا أبداً."
            }
        }
        item { c126Out(out) }
    }
}

// ------------------------------------------------------------- Automation Studio

@Composable
private fun C126Automation(store: CrowStore) {
    val scope = rememberCoroutineScope()
    val dir = remember {
        File(store.computer, "workspace/automation").apply { mkdirs() } }
    var refresh by remember { mutableStateOf(0) }
    var name by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf(
        "note: بداية التشغيل\nsh: echo مرحباً من لينكس الغراب && date\n" +
            "write:automation/hello.txt|تم التنفيذ فعلياً") }
    var out by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val workflows = remember(refresh) {
        (dir.listFiles()?.filter { it.extension == "json" } ?: emptyList())
            .sortedByDescending { it.lastModified() }
    }
    fun parseSteps(text: String): JSONArray {
        val arr = JSONArray()
        text.lines().map { it.trim() }.filter { it.isNotBlank() }.forEach { line ->
            when {
                line.startsWith("sh:") -> arr.put(JSONObject()
                    .put("type", "shell").put("command", line.removePrefix("sh:").trim()))
                line.startsWith("write:") -> {
                    val rest = line.removePrefix("write:")
                    arr.put(JSONObject().put("type", "file_write")
                        .put("path", rest.substringBefore('|').trim())
                        .put("content", rest.substringAfter('|', "")))
                }
                else -> arr.put(JSONObject().put("type", "note")
                    .put("text", line.removePrefix("note:").trim()))
            }
        }
        return arr
    }
    fun stepsToText(arr: JSONArray): String = (0 until arr.length()).joinToString("\n") { i ->
        val o = arr.getJSONObject(i)
        when (o.optString("type")) {
            "shell" -> "sh: ${o.optString("command")}"
            "file_write" -> "write:${o.optString("path")}|${o.optString("content")}"
            else -> "note: ${o.optString("text")}"
        }
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Workflows محفوظة JSON في workspace/automation وتُنفّذ خطواتها " +
                "تسلسلياً فعلياً: sh: أمر لينكس، write:مسار|محتوى داخل workspace، note: ملاحظة.",
                color = Dim, fontSize = 12.sp)
        }
        item {
            Text("المحفوظة (${workflows.size})", color = Bone, fontSize = 14.sp,
                fontWeight = FontWeight.Bold)
        }
        items(workflows, key = { it.absolutePath }) { f ->
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) {
                    c126Row(f.nameWithoutExtension,
                        "${c126Size(f.length())} • ${c126Date(f.lastModified())} — اضغط للتحرير") {
                        try {
                            val o = JSONObject(f.readText())
                            name = o.optString("name", f.nameWithoutExtension)
                            stepsText = stepsToText(o.optJSONArray("steps") ?: JSONArray())
                            out = ""
                        } catch (e: Throwable) { out = "تعذّرت قراءة ${f.name}: ${e.message}" }
                    }
                }
                c126Ghost("حذف") {
                    out = if (f.delete()) { refresh++; "حُذف ${f.name} فعلياً." }
                        else "تعذّر حذف ${f.name}."
                }
            }
        }
        item {
            c126Field(name, { name = it }, "اسم الـworkflow")
            Spacer(Modifier.height(8.dp))
            c126Field(stepsText, { stepsText = it }, "الخطوات (سطر لكل خطوة)",
                singleLine = false, minLines = 5,
                modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                c126Ghost("حفظ JSON", enabled = name.isNotBlank() && !busy) {
                    val safe = name.trim().replace(Regex("[^A-Za-z0-9_\\- ]"), "_")
                    val f = c126Inside(dir, "$safe.json")
                    out = if (f == null) "اسم غير صالح." else try {
                        f.writeText(JSONObject().put("name", name.trim())
                            .put("steps", parseSteps(stepsText)).toString(2))
                        refresh++; "حُفظ فعلياً: workspace/automation/${f.name}"
                    } catch (e: Throwable) { "تعذّر الحفظ: ${e.message}" }
                }
                c126Btn("تشغيل تسلسلي", enabled = stepsText.isNotBlank() && !busy) {
                    busy = true; out = ""
                    scope.launch {
                        val steps = parseSteps(stepsText)
                        val log = mutableListOf(
                            "تشغيل «${name.ifBlank { "بدون اسم" }}» — ${steps.length()} خطوة")
                        for (i in 0 until steps.length()) {
                            val o = steps.getJSONObject(i)
                            val result = try {
                                when (o.optString("type")) {
                                    "shell" -> CrowLinux.shell(store.appContext,
                                        o.optString("command"), 90)
                                    "file_write" -> withContext(Dispatchers.IO) {
                                        val ws = File(store.computer, "workspace")
                                        val f = c126Inside(ws, o.optString("path"))
                                            ?: return@withContext "مسار مرفوض (خارج workspace)"
                                        f.parentFile?.mkdirs()
                                        f.writeText(o.optString("content"))
                                        "كُتب workspace/${o.optString("path")} " +
                                            "(${c126Size(f.length())})"
                                    }
                                    else -> o.optString("text")
                                }
                            } catch (e: Throwable) {
                                "فشلت: ${e.message ?: e.javaClass.simpleName}" }
                            log += "\n[${i + 1}/${steps.length()}] " +
                                "${o.optString("type")}: ${result.take(1200)}"
                            out = log.joinToString("\n")
                        }
                        log += "\nانتهى التشغيل ${c126Date(System.currentTimeMillis())}."
                        out = log.joinToString("\n")
                        busy = false
                    }
                }
            }
            Spacer(Modifier.height(6.dp)); c126Busy(busy, "الخطوات تُنفّذ تسلسلياً فعلياً…")
        }
        item { c126Out(out) }
    }
}

// --------------------------------------------------------------- Learning Center

@Composable
private fun C126Learning(store: CrowStore, open: (String) -> Unit) {
    var search by remember { mutableStateOf("") }
    val lessons = remember { store.readLessons() }
    val buildErrors = remember {
        val f = File(store.computer, "memory/build-errors.md")
        if (f.exists()) try { f.readText().takeLast(8000) } catch (e: Throwable) { "" }
        else ""
    }
    val skills = remember { try { store.loadSkills() } catch (e: Throwable) { emptyList() } }
    val resources = listOf(
        "Kotlin — الوثائق الرسمية" to "kotlinlang.org/docs",
        "Android Developers" to "developer.android.com",
        "Jetpack Compose" to "developer.android.com/jetpack/compose",
        "Gradle" to "docs.gradle.org",
        "Python" to "docs.python.org/3",
        "MDN Web Docs" to "developer.mozilla.org"
    )
    fun hit(text: String) = search.isBlank() || text.contains(search, true)
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { c126Field(search, { search = it }, "بحث في الدروس والمهارات") }
        item {
            Text("دروس الغراب من أخطائه (memory/lessons.md)", color = Bone,
                fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            c126Out(when {
                lessons.isBlank() -> "لا دروس مسجلة بعد — تُسجّل تلقائياً عند وقوع خطأ وتعلّم قاعدة منه."
                hit(lessons) -> lessons
                else -> "لا دروس مطابقة لبحثك."
            })
        }
        item {
            Text("أخطاء البناء السابقة (memory/build-errors.md)", color = Bone,
                fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            c126Out(when {
                buildErrors.isBlank() -> "لا سجل أخطاء بناء بعد."
                hit(buildErrors) -> buildErrors
                else -> "لا أخطاء بناء مطابقة لبحثك."
            })
        }
        item {
            Text("مهارات الغراب (${skills.count { it.enabled }} مفعّلة من ${skills.size})",
                color = Bone, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        items(skills.filter { hit(it.name + it.description) }, key = { it.id }) { s ->
            c126Row("${if (s.enabled) "✓" else "✗"} ${s.name}",
                "${s.description}\nمتى تُستعمل: ${s.whenToUse}") { }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("مصادر برمجة رسمية", color = Bone, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                c126Ghost("افتح المتصفح") { open("browser") }
            }
        }
        items(resources, key = { it.second }) { (label, url) ->
            c126Row(label, url) { open("browser") }
        }
    }
}

// ------------------------------------------------------------ Screenshot Manager

@Composable
private fun C126Screenshots(store: CrowStore) {
    var refresh by remember { mutableStateOf(0) }
    // 1.80: search option deleted.
    var selected by remember { mutableStateOf<File?>(null) }
    var confirmDelete by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    val shots = remember(refresh) {
        val dirs = listOf(
            File(store.computer, "workspace/output/screenshots"),
            File(store.computer, "screenshots"))
        dirs.flatMap { d ->
            d.walkTopDown().maxDepth(2)
                .filter { it.isFile && it.extension.lowercase() in
                    setOf("png", "jpg", "jpeg", "webp") }.toList()
        }.distinctBy { it.absolutePath }
            .sortedByDescending { it.lastModified() }.take(80)
    }
    val preview = remember(selected?.absolutePath, selected?.lastModified()) {
        selected?.let { c126Bitmap(it, 900) } }
    LazyColumn(
        Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            // 1.80: no search — luxurious count card + refresh.
            Row(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(
                    Color(0xFF2A0E18), Color(0xFF14141F),
                    Color(0xFF0D0509)),
                    start = Offset(0f, 0f),
                    end = Offset(700f, 300f)))
                .crow180LuxuryFrame(16)
                .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("لقطات الغراب المحفوظة", color = Bone,
                        fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("${shots.size} لقطة في كمبيوتر الغراب",
                        color = Dim, fontSize = 12.sp)
                }
                c126Ghost("تحديث") { refresh++ }
            }
        }
        if (preview != null && selected != null) item {
            Column {
                Image(preview.asImageBitmap(), selected!!.name,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Blood.copy(alpha = 0.6f), RoundedCornerShape(12.dp)))
                Spacer(Modifier.height(4.dp))
                Text("${selected!!.name} • ${c126Size(selected!!.length())} • " +
                    c126Date(selected!!.lastModified()), color = Dim, fontSize = 11.sp)
            }
        }
        if (shots.isEmpty()) item {
            Text("لا لقطات محفوظة بعد — لقطات الغراب من " +
                "المتصفح/الكمبيوتر تظهر هنا.",
                color = Dim, fontSize = 12.sp)
        }
        items(shots, key = { it.absolutePath }) { f ->
            Row(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(
                    Color(0xFF241019), Color(0xFF14141F),
                    Color(0xFF0D0509)),
                    start = Offset(0f, 0f),
                    end = Offset(700f, 300f)))
                .crow180LuxuryFrame(16)
                .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val thumb = remember(f.absolutePath, f.lastModified()) { c126Bitmap(f, 160) }
                if (thumb != null) Image(thumb.asImageBitmap(), f.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(58.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Blood.copy(alpha = 0.55f),
                            RoundedCornerShape(12.dp))
                        .clickable { selected = f })
                Box(Modifier.weight(1f)) {
                    c126Row(f.name,
                        "${c126Size(f.length())} • ${c126Date(f.lastModified())}",
                        selected = selected?.absolutePath == f.absolutePath) { selected = f }
                }
                if (confirmDelete != f.absolutePath)
                    c126Ghost("حذف") { confirmDelete = f.absolutePath }
                else c126Btn("تأكيد") {
                    out = if (f.delete()) {
                        if (selected?.absolutePath == f.absolutePath) selected = null
                        refresh++; "حُذفت ${f.name} فعلياً."
                    } else "تعذّر حذف ${f.name}."
                    confirmDelete = ""
                }
            }
        }
        item { c126Out(out) }
    }
}
