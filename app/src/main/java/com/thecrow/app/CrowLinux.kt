package com.thecrow.app

import android.content.Context
import android.os.Build
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * كمبيوتر الغراب بنظام لينكس حقيقي (userspace): Alpine Linux داخل التطبيق
 * عبر proot (ptrace) مع روت وهمي uid=0 داخل بيئته فقط — apk والتثبيت
 * والملفات تعمل كروت داخل النظام، لكنه ليس روت جهاز آرام ولا يصل
 * لتطبيقاته أو أقسام النظام. روت الجهاز الحقيقي مستحيل دون تجذير الجهاز
 * نفسه، ولا نحاول ذلك.
 *
 * proot وloader ومكتباته تُجلب وقت البناء من مستودع Termux الرسمي
 * ببصمات SHA-256 مثبتة وتُحزم jniLibs (المكان الوحيد القابل للتنفيذ
 * مع targetSdk حديث)، وAlpine minirootfs الرسمي يُحزم asset ببصمة مثبتة.
 */
const val CROW_LINUX_VERSION = "alpine-3.25.1+proot-5.1.107.105"

fun linuxHonestyNote(): String =
    "روت وهمي (fake root) داخل نظام لينكس الغراب فقط: uid=0 وapk والتثبيت " +
    "تعمل كاملة داخل بيئته، لكنه ليس روت جهاز آرام الحقيقي ولا يصل " +
    "لتطبيقاته أو ملفات نظامه؛ روت الجهاز مستحيل دون تجذير الجهاز نفسه."

fun linuxArchForAbi(abi: String): String? = when (abi) {
    "arm64-v8a" -> "aarch64"
    "x86_64" -> "x86_64"
    else -> null
}

/** اسم إدخال tar آمن للاستخراج داخل rootfs: لا مطلق ولا صعود للأعلى. */
fun tarEntrySafe(name: String): Boolean {
    val n = name.removePrefix("./").trim('/')
    if (n.isBlank()) return true
    if (name.startsWith("/") || name.contains('\\')) return false
    return n.split('/').none { it == ".." }
}

fun prootArgs(proot: String, rootfs: String, workspace: String,
              projects: String, command: String): List<String> = listOf(
    proot, "--kill-on-exit", "--link2symlink", "-0",
    "--kernel-release=6.6.0-crow",
    "-r", rootfs,
    "-b", "/dev", "-b", "/proc", "-b", "/sys",
    "-b", "$workspace:/root/workspace",
    "-b", "$projects:/root/projects",
    "-w", "/root",
    "/usr/bin/env", "-u", "LD_LIBRARY_PATH", "-u", "PROOT_LOADER",
    "-u", "PROOT_TMP_DIR",
    "/bin/sh", "-lc", command)

object CrowLinux {
    private fun linuxDir(ctx: Context) =
        File(ctx.filesDir, "crow-computer/linux").apply { mkdirs() }
    private fun rootfs(ctx: Context) = File(linuxDir(ctx), "rootfs")
    private fun marker(ctx: Context) = File(linuxDir(ctx), ".installed")
    private fun nativeDir(ctx: Context) = File(ctx.applicationInfo.nativeLibraryDir)
    fun arch(): String? =
        Build.SUPPORTED_ABIS.firstNotNullOfOrNull { linuxArchForAbi(it) }
    fun isInstalled(ctx: Context): Boolean =
        marker(ctx).takeIf { it.isFile }?.readText()?.trim() == CROW_LINUX_VERSION &&
            File(rootfs(ctx), "bin/busybox").exists()

    /** يثبّت Alpine أول مرة من الـasset المدمج؛ يعيد وصفاً صادقاً للحالة. */
    @Synchronized
    fun ensureInstalled(ctx: Context): String {
        if (isInstalled(ctx)) return "لينكس جاهز ($CROW_LINUX_VERSION)"
        val arch = arch() ?: return "معمارية الجهاز غير مدعومة للينكس: " +
            Build.SUPPORTED_ABIS.joinToString()
        val proot = File(nativeDir(ctx), "libproot.so")
        if (!proot.exists())
            return "محرك proot غير موجود في حزمة التطبيق (libproot.so)؛ " +
                "أعد تثبيت النسخة الجديدة كاملة."
        val asset = "alpine-$arch.tar.gz"
        val root = rootfs(ctx)
        if (root.exists()) root.deleteRecursively()
        root.mkdirs()
        val count = try {
            ctx.assets.open(asset).use { extractTarGz(it, root) }
        } catch (e: Throwable) {
            return "تعذّر تثبيت لينكس من $asset: ${e.message ?: e.javaClass.simpleName}"
        }
        // إعدادات أساسية: DNS وhosts ومساحات مربوطة وملف تعريف الروت.
        File(root, "etc/resolv.conf").writeText(
            "nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
        File(root, "etc/hosts").writeText(
            "127.0.0.1 localhost crow\n::1 localhost\n")
        File(root, "etc/hostname").writeText("crow\n")
        listOf("root/workspace", "root/projects", "tmp").forEach {
            File(root, it).mkdirs() }
        try { Os.chmod(File(root, "tmp").absolutePath, 0x1FF) } catch (_: Throwable) {}
        File(root, "root/.profile").writeText(
            "export PS1='root@crow:\\w# '\nexport HOME=/root\n" +
            "echo \"Alpine Linux — fake root (uid=0) inside The Crow only\"\n")
        marker(ctx).writeText(CROW_LINUX_VERSION)
        return "ثُبّت لينكس Alpine 3.25.1 ($arch) بـ$count إدخالاً؛ " +
            linuxHonestyNote()
    }

    suspend fun status(ctx: Context): String = withContext(Dispatchers.IO) {
        val arch = arch() ?: "غير مدعومة"
        val proot = File(nativeDir(ctx), "libproot.so")
        val base = StringBuilder()
        base.append("نظام كمبيوتر الغراب: Alpine Linux 3.25.1 userspace عبر " +
            "proot 5.1.107.105 (معمارية $arch)\n")
        base.append("محرك proot: " +
            if (proot.exists()) "موجود (${proot.length()} بايت)" else "مفقود من الحزمة")
        base.append("\n")
        if (!isInstalled(ctx)) {
            base.append("الحالة: غير مثبّت بعد؛ يُثبّت تلقائياً من الحزمة " +
                "عند أول linux_shell دون إنترنت.\n")
        } else {
            val rel = File(rootfs(ctx), "etc/alpine-release")
                .takeIf { it.isFile }?.readText()?.trim().orEmpty()
            base.append("الحالة: مثبّت (Alpine $rel)، مساحة العمل مربوطة " +
                "على /root/workspace والمشاريع على /root/projects، " +
                "وapk يعمل لتثبيت أي حزمة.\n")
            base.append("فحص حي: ").append(
                shell(ctx, "id; uname -srm; cat /etc/alpine-release", 60)
                    .lineSequence().take(6).joinToString(" | "))
            base.append("\n")
        }
        base.append(linuxHonestyNote())
        base.toString()
    }

    /** أمر shell داخل لينكس كروت وهمي؛ مهلة وإلغاء فوري مع زر الإيقاف. */
    suspend fun shell(ctx: Context, command: String,
                      timeoutSec: Int = 180): String =
        withContext(Dispatchers.IO) {
            val blocked = listOf(":(){", "mkfs", "shutdown", "reboot",
                "rm -rf / ", "rm -rf /*", "> /dev/sd")
            LiveWork.term("[linux root] $command")
            if (blocked.any { command.contains(it) })
                return@withContext "أمر مدمّر محظور حتى داخل لينكس الغراب."
            val install = ensureInstalled(ctx)
            if (!isInstalled(ctx)) return@withContext install
            val computer = File(ctx.filesDir, "crow-computer")
            val workspace = File(computer, "workspace").apply { mkdirs() }
            val projects = File(computer, "projects").apply { mkdirs() }
            val tmp = File(linuxDir(ctx), "tmp").apply { mkdirs() }
            val outFile = File(computer, "logs/linux_out.txt")
                .apply { parentFile?.mkdirs() }
            val args = prootArgs(
                File(nativeDir(ctx), "libproot.so").absolutePath,
                rootfs(ctx).absolutePath, workspace.absolutePath,
                projects.absolutePath, command)
            val proc = try {
                ProcessBuilder(args)
                    .directory(workspace)
                    .redirectErrorStream(true).redirectOutput(outFile)
                    .apply {
                        environment()["PROOT_LOADER"] =
                            File(nativeDir(ctx), "libprootloader.so").absolutePath
                        environment()["PROOT_TMP_DIR"] = tmp.absolutePath
                        environment()["LD_LIBRARY_PATH"] =
                            nativeDir(ctx).absolutePath
                        environment()["HOME"] = "/root"
                        environment()["USER"] = "root"
                        environment()["LOGNAME"] = "root"
                        environment()["SHELL"] = "/bin/sh"
                        environment()["TERM"] = "xterm-256color"
                        environment()["LANG"] = "C.UTF-8"
                        environment()["PATH"] =
                            "/usr/local/sbin:/usr/local/bin:/usr/sbin:" +
                            "/usr/bin:/sbin:/bin"
                    }.start()
            } catch (e: Throwable) {
                return@withContext "تعذّر تشغيل لينكس: " +
                    (e.message ?: e.javaClass.simpleName)
            }
            val deadline = System.currentTimeMillis() +
                timeoutSec.coerceIn(10, 900) * 1000L
            var finished = false
            try {
                while (System.currentTimeMillis() < deadline) {
                    kotlinx.coroutines.currentCoroutineContext().ensureActive()
                    if (proc.waitFor(400, TimeUnit.MILLISECONDS)) {
                        finished = true; break
                    }
                }
            } catch (e: Throwable) {
                proc.destroyForcibly()
                throw e
            }
            if (!finished) {
                proc.destroyForcibly()
                return@withContext "انتهت مهلة لينكس (${timeoutSec} ثانية) " +
                    "وأُوقف الأمر."
            }
            val out = try {
                outFile.readText(Charsets.UTF_8).take(16000)
            } catch (_: Throwable) { "" }
            "exit=${proc.exitValue()} [Alpine Linux, fake root uid=0]\n$out"
        }

    /** استخراج ustar آمن: ملفات ومجلدات وروابط رمزية فقط. */
    private fun extractTarGz(input: InputStream, dest: File): Int {
        val destCanon = dest.canonicalPath
        var count = 0
        var longName: String? = null
        GZIPInputStream(input.buffered()).use { gz ->
            val header = ByteArray(512)
            while (true) {
                if (!readFully(gz, header)) break
                if (header.all { it == 0.toByte() }) break
                fun field(off: Int, len: Int) =
                    String(header, off, len, Charsets.UTF_8)
                        .trim('\u0000', ' ')
                val size = field(124, 12).toLongOrNull(8) ?: 0L
                val mode = field(100, 8).toIntOrNull(8) ?: 0x1A4
                val type = header[156].toInt().toChar()
                var name = field(0, 100)
                val prefix = field(345, 155)
                if (prefix.isNotBlank()) name = "$prefix/$name"
                name = longName ?: name
                longName = null
                val link = field(157, 100)
                val blocks = ((size + 511) / 512).toInt()
                when {
                    type == 'L' -> { // GNU longname
                        val data = ByteArray(size.toInt())
                        readFully(gz, data)
                        longName = String(data, Charsets.UTF_8)
                            .trim('\u0000')
                        skipFully(gz, blocks * 512L - size)
                    }
                    type == 'x' || type == 'g' -> // pax: تجاهل بأمان
                        skipFully(gz, blocks * 512L)
                    !tarEntrySafe(name) -> skipFully(gz, blocks * 512L)
                    type == '5' -> {
                        File(dest, name).mkdirs()
                        skipFully(gz, blocks * 512L); count++
                    }
                    type == '2' -> { // symlink (هدفه بمعنى الضيف)
                        val target = File(dest, name)
                        target.parentFile?.mkdirs()
                        if (target.exists() || isSymlink(target))
                            target.delete()
                        try { Os.symlink(link, target.absolutePath) }
                        catch (_: Throwable) {}
                        skipFully(gz, blocks * 512L); count++
                    }
                    type == '0' || type == '\u0000' -> {
                        val target = File(dest, name)
                        target.parentFile?.mkdirs()
                        val parentCanon = target.parentFile
                            ?.canonicalPath ?: destCanon
                        if (!parentCanon.startsWith(destCanon)) {
                            skipFully(gz, blocks * 512L)
                        } else {
                            target.outputStream().buffered().use { out ->
                                var left = size
                                val buf = ByteArray(64 * 1024)
                                while (left > 0) {
                                    val n = gz.read(buf, 0,
                                        minOf(buf.size.toLong(), left).toInt())
                                    if (n < 0) break
                                    out.write(buf, 0, n); left -= n
                                }
                            }
                            skipFully(gz, blocks * 512L - size)
                            try {
                                Os.chmod(target.absolutePath,
                                    if (mode and 0x49 != 0) 0x1ED else 0x1A4)
                            } catch (_: Throwable) {}
                            count++
                        }
                    }
                    else -> skipFully(gz, blocks * 512L)
                }
            }
        }
        return count
    }

    private fun isSymlink(f: File): Boolean = try {
        Os.lstat(f.absolutePath); f.canonicalPath != f.absolutePath
    } catch (_: Throwable) { false }

    private fun readFully(input: InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n < 0) return off > 0
            off += n
        }
        return true
    }

    private fun skipFully(input: InputStream, bytes: Long) {
        var left = bytes
        val buf = ByteArray(8192)
        while (left > 0) {
            val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (n < 0) return
            left -= n
        }
    }
}
