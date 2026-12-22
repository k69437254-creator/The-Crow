package com.thecrow.app

import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.io.File
import java.security.MessageDigest

/** Embedded CPython 3.12 (Chaquopy): Crow really runs Python on the phone. */
object PyRunner {
    @Volatile private var started = false
    @Synchronized fun ensure(ctx: android.content.Context) {
        if (!started && !Python.isStarted()) Python.start(AndroidPlatform(ctx))
        started = true
    }
}

fun runPython(store: CrowStore, code: String, filename: String,
              onAttachment: (CreatedMedia) -> Unit): String {
    if (code.isBlank()) return "أرسل كود Python لأشغّله فعلياً."
    val work = File(store.computer, "workspace/python").apply { mkdirs() }
    val outDir = File(work, "output").apply { mkdirs() }
    val name = filename.ifBlank { "crow_script.py" }
        .replace(Regex("[^A-Za-z0-9._-]"), "_").let { if (it.endsWith(".py")) it else "$it.py" }
    val script = File(work, name); script.writeText(code)
    val before = (work.walkTopDown().filter { it.isFile }
        .associate { it.absolutePath to it.lastModified() })
    PyRunner.ensure(store.appContext)
    val py = Python.getInstance()
    val runner = """
import io, os, sys, traceback
os.chdir(${pyStr(work.absolutePath)})
sys.path.insert(0, ${pyStr(work.absolutePath)})
import glob
for _p in glob.glob(${pyStr(File(store.computer, "tools/python").absolutePath)} + '/*'):
    sys.path.insert(0, _p)
buf = io.StringIO(); old_out, old_err = sys.stdout, sys.stderr
sys.stdout = buf; sys.stderr = buf
code = open(${pyStr(script.absolutePath)}, encoding='utf-8').read()
try:
    exec(compile(code, ${pyStr(name)}, 'exec'), {'__name__': '__main__', '__file__': ${pyStr(script.absolutePath)}})
    status = 'OK'
except SystemExit as e:
    status = 'exit ' + str(e.code)
except BaseException:
    traceback.print_exc(); status = 'ERROR'
finally:
    sys.stdout = old_out; sys.stderr = old_err
result = status + '\n' + buf.getvalue()
""".trimIndent()
    val holder = arrayOfNulls<String>(1); val err = arrayOfNulls<Throwable>(1)
    val t = Thread {
        try {
            val builtins = py.getModule("builtins")
            val globals = builtins.callAttr("dict")
            builtins.callAttr("exec", runner, globals)
            holder[0] = globals.callAttr("get", "result")?.toString() ?: "OK\n"
        } catch (e: Throwable) { err[0] = e }
    }
    t.isDaemon = true; t.start(); t.join(120_000)
    if (t.isAlive) return "Python يعمل لكن تجاوز 120 ثانية فأوقفت انتظاره؛ راجع الحلقات أو قسّم العمل. السكربت محفوظ: workspace/python/$name"
    err[0]?.let { return "فشل تشغيل Python: ${it.message ?: it.javaClass.simpleName}. السكربت محفوظ: workspace/python/$name" }
    val output = holder[0].orEmpty()
    // Send the actual produced files themselves, not only a summary.
    val produced = work.walkTopDown().filter { it.isFile && it != script }
        .filter { before[it.absolutePath] != it.lastModified() }
        .sortedBy { it.lastModified() }.take(10).toList()
    produced.forEach { f ->
        onAttachment(CreatedMedia(f, kindFor(f.name), "ملف ناتج من تشغيل Python: ${f.name}"))
    }
    // The script itself is delivered too, so آرام gets the real file.
    onAttachment(CreatedMedia(script, "file", "سكربت Python الذي شغّلته فعلياً: $name"))
    val statusLine = output.lineSequence().firstOrNull().orEmpty()
    val body = output.substringAfter('\n', "").trim().take(6000)
    return buildString {
        append("شغّلت Python 3.12 فعلياً داخل التطبيق ($statusLine).")
        if (body.isNotBlank()) append("\nالمخرجات:\n$body")
        if (produced.isNotEmpty())
            append("\nأرسلت الملفات الناتجة نفسها في المحادثة: " +
                produced.joinToString("، ") { "${it.name} (${it.length()} بايت)" })
        append("\nوأرسلت ملف السكربت $name نفسه.")
    }
}

private fun pyStr(s: String): String =
    "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'"

fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "gif" -> "image/gif"
    "mp4" -> "video/mp4"; "mp3" -> "audio/mpeg"; "wav" -> "audio/wav"; "m4a" -> "audio/mp4"
    "pdf" -> "application/pdf"; "zip" -> "application/zip"; "apk" -> "application/vnd.android.package-archive"
    "json" -> "application/json"; "csv" -> "text/csv"; "html" -> "text/html"
    "py" -> "text/x-python"; "txt", "md", "log" -> "text/plain"
    else -> "application/octet-stream"
}

/** Large files are delivered in chat: whole when reasonable, else numbered
 *  parts sent one after another with a SHA-256 manifest for reassembly. */
fun sendLargeFile(store: CrowStore, path: String, partMb: Int,
                  onAttachment: (CreatedMedia) -> Unit): String {
    val f = File(store.computer, path.removePrefix("/"))
    val root = store.computer.canonicalFile
    if (!f.canonicalFile.path.startsWith(root.path)) return "المسار خارج حاسوبي."
    if (!f.isFile) return "الملف غير موجود: $path"
    val partSize = partMb.coerceIn(1, 25) * 1024 * 1024
    if (f.length() <= partSize) {
        onAttachment(CreatedMedia(f, kindFor(f.name), "ملف كامل: ${f.name}"))
        return "أرسلت الملف كاملاً في المحادثة: ${f.name} (${f.length()} بايت)."
    }
    val dir = File(store.computer, "output/parts-${f.nameWithoutExtension}-${System.currentTimeMillis()}")
        .apply { mkdirs() }
    val parts = mutableListOf<File>(); val manifest = StringBuilder()
    manifest.append("ملف: ${f.name}\nالحجم: ${f.length()} بايت\nSHA-256 الكلي: ${sha256(f)}\nالأجزاء:\n")
    f.inputStream().buffered().use { input ->
        var i = 1
        while (true) {
            val part = File(dir, "${f.name}.part%03d".format(i))
            var written = 0L
            part.outputStream().buffered().use { out ->
                val buf = ByteArray(256 * 1024)
                while (written < partSize) {
                    val n = input.read(buf, 0, minOf(buf.size.toLong(), partSize - written).toInt())
                    if (n < 0) break
                    out.write(buf, 0, n); written += n
                }
            }
            if (written == 0L) { part.delete(); break }
            parts += part
            manifest.append("${part.name}  $written بايت  SHA-256: ${sha256(part)}\n")
            i++
        }
    }
    manifest.append("\nإعادة التجميع: cat ${f.name}.part* > ${f.name}")
    val mf = File(dir, "${f.name}.manifest.txt"); mf.writeText(manifest.toString())
    parts.forEach { onAttachment(CreatedMedia(it, "file", "جزء من ${f.name}: ${it.name}")) }
    onAttachment(CreatedMedia(mf, "file", "بيان أجزاء ${f.name} وبصماتها"))
    return "أرسلت ${f.name} (${f.length()} بايت) في ${parts.size} جزءاً مرقماً متتالياً في المحادثة مع manifest ببصمات SHA-256 وطريقة إعادة التجميع."
}

private fun sha256(f: File): String {
    val d = MessageDigest.getInstance("SHA-256")
    f.inputStream().buffered().use { input ->
        val buf = ByteArray(256 * 1024)
        while (true) { val n = input.read(buf); if (n < 0) break; d.update(buf, 0, n) }
    }
    return d.digest().joinToString("") { "%02x".format(it) }
}
