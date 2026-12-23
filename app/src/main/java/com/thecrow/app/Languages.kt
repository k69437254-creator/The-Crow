package com.thecrow.app

import android.database.sqlite.SQLiteDatabase
import bsh.Interpreter
import org.mozilla.javascript.Context
import org.mozilla.javascript.ScriptableObject
import kotlinx.coroutines.runBlocking
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaValue
import org.luaj.vm2.lib.OneArgFunction
import org.luaj.vm2.lib.jse.JsePlatform
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream

/** Real embedded runtimes: Python 3.12, JavaScript (QuickJS), Lua, Java
 *  (BeanShell), SQL (SQLite) and shell — Crow runs code, never excuses. */
fun kindFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "png", "jpg", "jpeg", "gif", "webp" -> "image"
    "mp4", "webm", "mkv" -> "video"
    "mp3", "wav", "m4a", "ogg" -> "audio"
    "obj" -> "3d"
    else -> "file"
}

suspend fun runCode(store: CrowStore, language: String, code: String, filename: String,
            onAttachment: (CreatedMedia) -> Unit): String {
    val lang = language.lowercase().trim()
    if (code.isBlank()) return "أرسل الكود لأشغّله فعلياً."
    if (lang in listOf("python", "py")) return runPython(store, code, filename, onAttachment)
    if (lang in listOf("kotlin", "kt", "go", "golang", "rust", "rs"))
        return runCompiledInLinux(store, lang, code, filename, onAttachment)
    val ext = when (lang) {
        "javascript", "js", "node" -> "js"; "lua" -> "lua"
        "java" -> "java"; "sql", "sqlite" -> "sql"; "shell", "sh", "bash" -> "sh"
        else -> return "اللغات المشغّلة فعلياً داخل التطبيق: Python وJavaScript وLua وJava وSQL وShell. " +
            "لغة $language أكتب ملفها وأرسله، وأشغّلها عبر GitHub Actions إن طلبت بناءً/تشغيلاً بعيداً. " +
            "المشغّلة فعلياً: Python/JavaScript/Lua/Java/SQL/Shell وKotlin/Go/Rust داخل لينكس الغراب."
    }
    val work = File(store.computer, "workspace/code").apply { mkdirs() }
    val name = filename.ifBlank { "crow_code.$ext" }
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .let { if (it.endsWith(".$ext")) it else "$it.$ext" }
    val file = File(work, name); file.writeText(code)
    val before = work.walkTopDown().filter { it.isFile }
        .associate { it.absolutePath to it.lastModified() }
    val result = try {
        when (ext) {
            "js" -> {
                val cx = Context.enter()
                try {
                    cx.optimizationLevel = -1
                    val scope = cx.initStandardObjects()
                    val logs = mutableListOf<String>()
                    val console = cx.newObject(scope)
                    ScriptableObject.putProperty(console, "log",
                        object : org.mozilla.javascript.BaseFunction() {
                            override fun call(c: Context, sc: org.mozilla.javascript.Scriptable,
                                              thisObj: org.mozilla.javascript.Scriptable,
                                              args: Array<Any>): Any {
                                logs += args.joinToString(" ") { Context.toString(it) }
                                return org.mozilla.javascript.Undefined.instance
                            }
                        })
                    ScriptableObject.putProperty(scope, "console", console)
                    val value = cx.evaluateString(scope, code, name, 1, null)
                    (logs + listOfNotNull(
                        if (value is org.mozilla.javascript.Undefined) null
                        else Context.toString(value)))
                        .joinToString("\n").ifBlank { "(بلا مخرجات)" }
                } finally { Context.exit() }
            }
            "lua" -> {
                val globals: Globals = JsePlatform.standardGlobals()
                val logs = mutableListOf<String>()
                globals.set("print", object : OneArgFunction() {
                    override fun call(arg: LuaValue): LuaValue {
                        logs += arg.tojstring(); return LuaValue.NIL
                    }
                })
                val chunk = globals.load(code, name)
                val value = chunk.call()
                (logs + listOfNotNull(value.takeIf { !it.isnil() }?.tojstring()))
                    .joinToString("\n").ifBlank { "(بلا مخرجات)" }
            }
            "java" -> {
                val buf = ByteArrayOutputStream()
                val interp = Interpreter()
                interp.setOut(PrintStream(buf, true, "UTF-8"))
                interp.setErr(PrintStream(buf, true, "UTF-8"))
                val value = interp.eval(code)
                (buf.toString("UTF-8").trim() + "\n" + (value?.toString() ?: ""))
                    .trim().ifBlank { "(بلا مخرجات)" }
            }
            "sql" -> {
                val db = SQLiteDatabase.openOrCreateDatabase(File(work, "crow.db"), null)
                try {
                    val out = mutableListOf<String>()
                    code.split(';').map { it.trim() }.filter { it.isNotEmpty() }.forEach { stmt ->
                        if (stmt.startsWith("select", true) || stmt.startsWith("pragma", true)) {
                            db.rawQuery(stmt, null).use { c ->
                                out += c.columnNames.joinToString(" | ")
                                while (c.moveToNext())
                                    out += (0 until c.columnCount).joinToString(" | ") { c.getString(it) ?: "NULL" }
                            }
                        } else { db.execSQL(stmt); out += "OK: ${stmt.take(60)}" }
                    }
                    out.joinToString("\n")
                } finally { db.close() }
            }
            else -> Computer(store.computer).terminal("sh ${file.absolutePath}")
        }
    } catch (e: Throwable) {
        "خطأ تشغيل $language: ${e.message ?: e.javaClass.simpleName}"
    }
    work.walkTopDown().filter { it.isFile && it != file }
        .filter { before[it.absolutePath] != it.lastModified() }
        .sortedBy { it.lastModified() }.take(10)
        .forEach { onAttachment(CreatedMedia(it, kindFor(it.name), "ملف ناتج من تشغيل $language: ${it.name}")) }
    // The code/tool file itself is delivered after Crow's message (the UI
    // buffers code files and appends them after the reply text).
    onAttachment(CreatedMedia(file, "file", "ملف كود $language الذي شغّلته فعلياً: $name"))
    return "شغّلت $language فعلياً داخل التطبيق.\nالمخرجات:\n${result.take(6000)}\nوأرسلت ملف الكود $name نفسه بعد رسالتي."
}

/** Kotlin/Go/Rust حقيقياً داخل لينكس الغراب (apk عند الحاجة، بموافقة run_code). */
suspend fun runCompiledInLinux(store: CrowStore, lang: String, code: String,
                               filename: String,
                               onAttachment: (CreatedMedia) -> Unit): String {
    val ext = when (lang) { "kotlin", "kt" -> "kt"; "go", "golang" -> "go"; else -> "rs" }
    val work = File(store.computer, "workspace/code").apply { mkdirs() }
    val name = filename.ifBlank { "crow_code.$ext" }
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .let { if (it.endsWith(".$ext")) it else "$it.$ext" }
    val file = File(work, name); file.writeText(code)
    onAttachment(CreatedMedia(file, "file", "ملف الكود: $name"))
    val cmd = when (ext) {
        "kt" -> "cd /root/workspace/code && " +
            "(command -v kotlinc >/dev/null || apk add --no-cache kotlin openjdk17-jdk) && " +
            "kotlinc $name -include-runtime -d crow_code.jar && java -jar crow_code.jar"
        "go" -> "cd /root/workspace/code && " +
            "(command -v go >/dev/null || apk add --no-cache go) && go run $name"
        else -> "cd /root/workspace/code && " +
            "(command -v rustc >/dev/null || apk add --no-cache rust cargo) && " +
            "rustc -O $name -o crow_code_bin && ./crow_code_bin"
    }
    val out = CrowLinux.shell(store.appContext, cmd, 600)
    return "تشغيل $lang داخل لينكس الغراب فعلياً:\n" + out.take(8000)
}
