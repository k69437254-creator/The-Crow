package com.thecrow.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.system.Os
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/**
 * كمبيوتر الغراب بنظام لينكس حقيقي (userspace): Alpine Linux داخل التطبيق
 * عبر proot (ptrace) مع روت وهمي uid=0 داخل بيئته فقط — apk والتثبيت
 * والملفات تعمل كروت داخل النظام، لكنه ليس روت جهاز آرام ولا يصل
 * لتطبيقاته أو أقسام النظام. روت الجهاز الحقيقي مستحيل دون تجذير الجهاز
 * نفسه، ولا نحاول ذلك. لا Docker هنا ولا ادعاء به.
 *
 * إصلاح جذري لرسالة «بيئة لينكس لم تُثبّت بعد» رغم وجود الأصول:
 * 1) status() نفسها تثبّت ذاتياً (كانت تكتفي بالإبلاغ «غير مثبّت»).
 * 2) الاستخراج يتم في مجلد staging ويُتحقق من الملفات الجوهرية قبل كتابة
 *    علامة التثبيت؛ الفشل لا يمسّ rootfs قائماً ولا يترك نصف تثبيت.
 * 3) الروابط الصلبة (hardlinks) وpax/longname تُستخرج فعلاً (كانت تُهمل)،
 *    والروابط الرمزية تُفسَّر بمعنى الضيف دون اتباعها على المضيف،
 *    والأذونات تُحفظ كما في الأرشيف.
 * 4) الإصلاح/الترقية يدمج فوق rootfs القائم ويحفظ /root و/home
 *    و/usr/local وإعدادات apk والمستخدمين — لا حذف شامل بعد اليوم.
 * 5) البيانات الدائمة (قواعد SQLite ومجلد الويب) تعيش في
 *    workspace/.crow-linux مربوطة على /root/workspace، فتنجو من أي
 *    إصلاح للـrootfs ومن تحديث التطبيق (تضيع فقط بمسح بيانات التطبيق).
 */
const val CROW_LINUX_VERSION = "alpine-3.25.1+proot-5.1.107.105+crow2"
const val CROW_WEB_DEFAULT_PORT = 8765

fun linuxHonestyNote(): String =
    "روت وهمي (fake root) داخل نظام لينكس الغراب فقط: uid=0 وapk والتثبيت " +
    "تعمل كاملة داخل بيئته، لكنه ليس روت جهاز آرام الحقيقي ولا يصل " +
    "لتطبيقاته أو ملفات نظامه؛ روت الجهاز مستحيل دون تجذير الجهاز نفسه. " +
    "لا Docker داخل الغراب."

fun linuxArchForAbi(abi: String): String? = when (abi) {
    "arm64-v8a" -> "aarch64"
    "x86_64" -> "x86_64"
    else -> null
}

/** اسم إدخال tar آمن للاستخراج داخل rootfs: لا مطلق ولا صعود للأعلى. */
fun tarEntrySafe(name: String): Boolean {
    if (name.contains('\\') || name.contains('\u0000')) return false
    if (name.startsWith("/")) return false
    val n = name.removePrefix("./").trim('/')
    if (n.isBlank()) return true
    return n.split('/').none { it == ".." || it.isEmpty() }
}

/** مسارات جوهرية يجب وجودها (lstat، لا اتباع روابط الضيف) قبل ادعاء التثبيت. */
fun linuxRequiredPaths(arch: String): List<String> = listOf(
    "bin/busybox", "bin/sh", "sbin/apk", "etc/alpine-release",
    "etc/apk/repositories", "lib/ld-musl-$arch.so.1", "usr/bin/env")

fun shellQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

fun validDbName(name: String): Boolean =
    name.length in 1..64 && !name.contains("..") &&
        name.all { it.isLetterOrDigit() || it in "_.-" }

/**
 * أوامر خدمة الغراب كأمر linux_shell مستقل: crow-web start|stop|status،
 * crow-db "SQL"، crow-browse URL. يعيد (الأمر، الوسيط) أو null لأمر عادي.
 * الأوامر المركبة (&&/||/سطر جديد) تمر للينكس نفسه حيث توجد سكربتات بنفس
 * الأسماء في /usr/local/bin.
 */
fun parseCrowServiceCommand(command: String): Pair<String, String>? {
    val c = command.trim()
    if (c.contains('\n') || c.contains("&&") || c.contains("||")) return null
    Regex("^crow-web\\s+(start|stop|status)(?:\\s+(\\d{2,5}))?$")
        .matchEntire(c)?.let {
            return "crow-web" to (it.groupValues[1] +
                if (it.groupValues[2].isNotBlank()) " " + it.groupValues[2] else "")
        }
    Regex("^crow-browse\\s+(\\S+)$").matchEntire(c)?.let {
        return "crow-browse" to it.groupValues[1].trim('\'', '"')
    }
    if (c.startsWith("crow-db ")) {
        var sql = c.removePrefix("crow-db ").trim()
        if (sql.length >= 2 &&
            ((sql.first() == '"' && sql.last() == '"') ||
                (sql.first() == '\'' && sql.last() == '\'')))
            sql = sql.substring(1, sql.length - 1)
                .replace("\\\"", "\"").replace("\\'", "'")
        if (sql.isNotBlank()) return "crow-db" to sql
    }
    return null
}

/** حلّ مسار طلب ويب داخل مجلد الجذر فقط؛ null عند أي محاولة خروج. */
fun resolveWebFile(root: File, rawPath: String): File? {
    val decoded = percentDecode(rawPath.substringBefore('?')
        .substringBefore('#')) ?: return null
    if (decoded.contains('\u0000') || decoded.contains('\\')) return null
    val parts = ArrayDeque<String>()
    for (seg in decoded.split('/')) {
        when {
            seg.isEmpty() || seg == "." -> Unit
            seg == ".." -> if (parts.isEmpty()) return null else parts.removeLast()
            else -> parts.addLast(seg)
        }
    }
    var target = root
    for (p in parts) target = File(target, p)
    if (target.isDirectory) target = File(target, "index.html")
    val rootCanon = root.canonicalPath
    val canon = target.canonicalPath
    return if (canon == rootCanon || canon.startsWith(rootCanon + File.separator))
        target else null
}

private fun percentDecode(s: String): String? {
    val bytes = java.io.ByteArrayOutputStream()
    var i = 0
    while (i < s.length) {
        val ch = s[i]
        if (ch == '%') {
            if (i + 2 >= s.length) return null
            val hex = s.substring(i + 1, i + 3).toIntOrNull(16) ?: return null
            bytes.write(hex); i += 3
        } else {
            bytes.write(ch.toString().toByteArray(Charsets.UTF_8)); i++
        }
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}

/** سكربتات /usr/local/bin داخل لينكس: متصفح نصي وقاعدة وسيرفر وحالة. */
fun crowLinuxScripts(): Map<String, String> = mapOf(
    "crow-browse" to """
        #!/bin/sh
        # متصفح نصي داخل لينكس: curl إن وجد، وإلا wget (busybox)، وإلا تثبيت
        # curl الخفيف بـapk مرة واحدة. لا يدّعي متصفحاً رسومياً.
        url="${'$'}1"
        [ -z "${'$'}url" ] && { echo "usage: crow-browse URL" >&2; exit 2; }
        UA="Mozilla/5.0 (X11; Linux) TheCrow-Linux"
        if command -v curl >/dev/null 2>&1; then
          exec curl -L --max-time 45 -A "${'$'}UA" -sS "${'$'}url"
        fi
        if command -v wget >/dev/null 2>&1; then
          wget -q -T 45 -U "${'$'}UA" -O - "${'$'}url" && exit 0
          echo "wget لم يجلب الرابط (قد لا يدعم HTTPS هنا)؛ أجرّب curl عبر apk…" >&2
        fi
        if command -v apk >/dev/null 2>&1; then
          apk add --no-cache curl >&2 && exec curl -L --max-time 45 -A "${'$'}UA" -sS "${'$'}url"
        fi
        echo "تعذّر التصفح داخل لينكس: لا curl عامل ولا wget ولا شبكة لتثبيت curl." >&2
        exit 1
    """.trimIndent() + "\n",
    "crow-db" to """
        #!/bin/sh
        # قاعدة SQLite محلية دائمة: crow-db "SQL" [dbname]
        sql="${'$'}1"; dbname="${'$'}{2:-crow.db}"
        data="${'$'}{CROW_LINUX_DATA:-/root/workspace/.crow-linux}"
        mkdir -p "${'$'}data/db"
        if ! command -v sqlite3 >/dev/null 2>&1; then
          echo "sqlite3 غير مثبّت بعد؛ أثبّته بـapk (يحتاج إنترنت مرة واحدة)…" >&2
          apk add --no-cache sqlite >&2 || {
            echo "تعذّر تثبيت sqlite3 دون إنترنت؛ أمر crow-db المستقل في linux_shell يستعمل محرك SQLite داخل التطبيق على نفس الملف." >&2
            exit 1; }
        fi
        exec sqlite3 -header -column "${'$'}data/db/${'$'}dbname" "${'$'}sql"
    """.trimIndent() + "\n",
    "crow-web" to """
        #!/bin/sh
        # سيرفر الويب الداخلي يعمل داخل عملية التطبيق (127.0.0.1 فقط) ما دام
        # التطبيق يعمل، ويقدّم /root/workspace/.crow-linux/www.
        data="${'$'}{CROW_LINUX_DATA:-/root/workspace/.crow-linux}"
        port=8765
        [ -f "${'$'}data/web.port" ] && port="${'$'}(cat "${'$'}data/web.port")"
        case "${'$'}1" in
          status|"")
            if wget -q -T 5 -O - "http://127.0.0.1:${'$'}port/__crow_health" 2>/dev/null; then
              echo "crow-web يعمل على http://127.0.0.1:${'$'}port/ (داخلي فقط)"
            else
              echo "crow-web لا يرد على 127.0.0.1:${'$'}port — شغّله بأمر linux_shell مستقل: crow-web start"
            fi ;;
          start|stop)
            echo "التحكم بالسيرفر من التطبيق: نفّذ أمر linux_shell مستقلاً تماماً: crow-web ${'$'}1" ;;
          *) echo "usage: crow-web start|stop|status" >&2; exit 2 ;;
        esac
    """.trimIndent() + "\n",
    "crow-info" to """
        #!/bin/sh
        id; uname -srm; cat /etc/alpine-release 2>/dev/null
        apk --version 2>/dev/null || echo "apk: غير موجود"
        for t in wget curl sqlite3 python3 git; do
          p="${'$'}(command -v "${'$'}t" 2>/dev/null)"
          [ -n "${'$'}p" ] && echo "${'$'}t: ${'$'}p" || echo "${'$'}t: غير مثبّت بعد (apk add ${'$'}t)"
        done
        echo "بيانات دائمة: /root/workspace/.crow-linux/{db,www}"
        ls -la /root/workspace/.crow-linux/db 2>/dev/null
    """.trimIndent() + "\n")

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
    private fun computer(ctx: Context) =
        File(ctx.filesDir, "crow-computer").apply { mkdirs() }
    /** بيانات دائمة تنجو من إصلاح rootfs: داخل workspace المربوطة. */
    fun dataDir(ctx: Context): File =
        File(computer(ctx), "workspace/.crow-linux").apply { mkdirs() }
    fun wwwDir(ctx: Context): File = File(dataDir(ctx), "www").apply { mkdirs() }
    fun dbDir(ctx: Context): File = File(dataDir(ctx), "db").apply { mkdirs() }

    fun arch(): String? =
        Build.SUPPORTED_ABIS.firstNotNullOfOrNull { linuxArchForAbi(it) }

    private fun lstatMode(f: File): Int? = try {
        Os.lstat(f.absolutePath).st_mode
    } catch (_: Throwable) { null }
    private fun existsNoFollow(f: File): Boolean = lstatMode(f) != null
    private fun isSymlink(f: File): Boolean =
        (lstatMode(f) ?: 0) and 0xF000 == 0xA000
    private fun isDirNoFollow(f: File): Boolean =
        (lstatMode(f) ?: 0) and 0xF000 == 0x4000

    fun isInstalled(ctx: Context): Boolean {
        val a = arch() ?: return false
        if (marker(ctx).takeIf { it.isFile }?.readText()?.trim() !=
            CROW_LINUX_VERSION) return false
        val root = rootfs(ctx)
        return linuxRequiredPaths(a).all { existsNoFollow(File(root, it)) } &&
            isElf(File(root, "bin/busybox")) && isElf(File(root, "sbin/apk"))
    }

    private fun isElf(f: File): Boolean = try {
        if (!f.isFile || f.length() < 4096) false else
            f.inputStream().use { s ->
                val b = ByteArray(4); s.read(b) == 4 &&
                    b[0] == 0x7F.toByte() && b[1] == 'E'.code.toByte() &&
                    b[2] == 'L'.code.toByte() && b[3] == 'F'.code.toByte()
            }
    } catch (_: Throwable) { false }

    /**
     * يثبّت/يصلح Alpine ذاتياً من الـasset المدمج عند أول استعمال أو فحص.
     * استخراج في staging + تحقق + دمج حافظ للبيانات؛ يعيد وصفاً صادقاً.
     */
    @Synchronized
    fun ensureInstalled(ctx: Context): String {
        val arch = arch() ?: return "معمارية الجهاز غير مدعومة للينكس: " +
            Build.SUPPORTED_ABIS.joinToString()
        val proot = File(nativeDir(ctx), "libproot.so")
        val loader = File(nativeDir(ctx), "libprootloader.so")
        if (!proot.isFile || proot.length() < 5000 ||
            !loader.isFile || loader.length() < 1000)
            return "محرك proot/loader ناقص من حزمة التطبيق " +
                "(libproot.so=${proot.length()}، libprootloader.so=" +
                "${loader.length()} بايت في ${nativeDir(ctx)})؛ " +
                "هذه مشكلة بناء APK لا إعداد، ويلزم نسخة مبنية كاملة."
        ensureDataDirs(ctx)
        if (isInstalled(ctx)) {
            configureRootfs(ctx, arch)
            autoStartWeb(ctx)
            return "لينكس جاهز ($CROW_LINUX_VERSION)"
        }
        // AAPT قد يحذف امتداد .gz عند الحزم فيصير الأصل
        // alpine-aarch64.tar بينما الكود يبحث .tar.gz — سبب تعطّل
        // لينكس عند آرام. نقبل الاسمين وأي alpine-<arch>.* موجود.
        val assetNames = try { ctx.assets.list("")?.toList().orEmpty() }
            catch (_: Throwable) { emptyList() }
        val asset = listOf("alpine-$arch.tar.gz", "alpine-$arch.tar")
            .firstOrNull { it in assetNames }
            ?: assetNames.firstOrNull { it.startsWith("alpine-$arch") }
            ?: "alpine-$arch.tar.gz"
        val staging = File(linuxDir(ctx), "rootfs.staging")
        deleteTreeNoFollow(staging)
        staging.mkdirs()
        val count = try {
            ctx.assets.open(asset).use { extractTarGz(it, staging) }
        } catch (e: Throwable) {
            deleteTreeNoFollow(staging)
            val have = try {
                ctx.assets.list("")?.joinToString().orEmpty()
            } catch (_: Throwable) { "" }
            return "تعذّر تثبيت لينكس من أصل $asset: " +
                "${e.message ?: e.javaClass.simpleName}. " +
                "الأصول الموجودة فعلاً في APK: ${have.ifBlank { "لا شيء" }}. " +
                "لم ألمس أي rootfs قائم ولم أكتب علامة تثبيت كاذبة."
        }
        val missing = linuxRequiredPaths(arch)
            .filter { !existsNoFollow(File(staging, it)) }
        if (count < 100 || missing.isNotEmpty() ||
            !isElf(File(staging, "bin/busybox")) ||
            !isElf(File(staging, "sbin/apk"))) {
            deleteTreeNoFollow(staging)
            return "أصل $asset استُخرج ناقصاً ($count إدخالاً، مفقود: " +
                "${missing.joinToString().ifBlank { "busybox/apk غير سليم" }})؛ " +
                "رفضت كتابة علامة تثبيت، وrootfs القائم لم يُمسّ."
        }
        val root = rootfs(ctx)
        val meaningful = existsNoFollow(File(root, "bin/busybox")) ||
            File(root, "etc/alpine-release").isFile ||
            (File(root, "root").list()?.isNotEmpty() == true) ||
            (File(root, "usr/local").list()?.isNotEmpty() == true)
        try {
            if (meaningful) {
                mergeTree(staging, root) // إصلاح حافظ: لا حذف لبيانات قائمة
                deleteTreeNoFollow(staging)
            } else {
                deleteTreeNoFollow(root)
                if (!staging.renameTo(root)) {
                    mergeTree(staging, root); deleteTreeNoFollow(staging)
                }
            }
        } catch (e: Throwable) {
            deleteTreeNoFollow(staging)
            return "تعذّر إكمال تثبيت لينكس أثناء الدمج: " +
                (e.message ?: e.javaClass.simpleName)
        }
        configureRootfs(ctx, arch)
        if (!linuxRequiredPaths(arch).all { existsNoFollow(File(root, it)) })
            return "ثُبّتت ملفات Alpine لكن التحقق النهائي وجد نقصاً؛ " +
                "لم أكتب علامة التثبيت، وأعد المحاولة بـlinux_status."
        val tmpMarker = File(linuxDir(ctx), ".installed.tmp")
        tmpMarker.writeText(CROW_LINUX_VERSION)
        if (!tmpMarker.renameTo(marker(ctx))) {
            marker(ctx).writeText(CROW_LINUX_VERSION); tmpMarker.delete()
        }
        autoStartWeb(ctx)
        return "ثُبّت/أُصلح لينكس Alpine 3.25.1 ($arch) ذاتياً من الحزمة " +
            "بـ$count إدخالاً (روابط وأذونات محفوظة، بياناتك الدائمة في " +
            "/root/workspace/.crow-linux). " + linuxHonestyNote()
    }

    private fun ensureDataDirs(ctx: Context) {
        val www = wwwDir(ctx); dbDir(ctx)
        File(dataDir(ctx), "logs").mkdirs()
        val index = File(www, "index.html")
        if (!index.exists()) index.writeText(
            "<!doctype html><html lang=\"ar\" dir=\"rtl\"><head>" +
            "<meta charset=\"utf-8\"><title>الغراب — سيرفر داخلي</title>" +
            "</head><body><h1>🐦‍⬛ سيرفر الغراب الداخلي يعمل</h1>" +
            "<p>هذا الملف في workspace/.crow-linux/www داخل التطبيق؛ " +
            "عدّله أو أضف ملفاتك وستُقدَّم على 127.0.0.1 فقط ما دام " +
            "التطبيق يعمل.</p></body></html>\n")
        val readme = File(dataDir(ctx), "README.txt")
        if (!readme.exists()) readme.writeText(
            "بيانات لينكس الغراب الدائمة: db/ قواعد SQLite، www/ ملفات " +
            "السيرفر الداخلي، logs/ سجلات. تنجو من إصلاح rootfs وتحديث " +
            "التطبيق؛ تضيع بمسح بيانات التطبيق أو حذفه.\n")
    }

    /** إعدادات/روابط/أذونات/سكربتات تُصلَح عند كل فحص دون مساس ببياناتك. */
    private fun configureRootfs(ctx: Context, arch: String) {
        val root = rootfs(ctx)
        fun guest(path: String) = File(root, path)
        listOf("root/workspace", "root/projects", "tmp", "var/cache/apk",
            "usr/local/bin", "etc/apk").forEach { guest(it).mkdirs() }
        try { Os.chmod(guest("tmp").absolutePath, 1023) } catch (_: Throwable) {}
        val resolv = guest("etc/resolv.conf")
        if (!resolv.isFile || !resolv.readText().contains("nameserver"))
            resolv.writeText("nameserver 1.1.1.1\nnameserver 8.8.8.8\n")
        val hosts = guest("etc/hosts")
        if (!hosts.isFile || !hosts.readText().contains("localhost"))
            hosts.writeText("127.0.0.1 localhost crow\n::1 localhost\n")
        if (!guest("etc/hostname").isFile) guest("etc/hostname").writeText("crow\n")
        // apk جاهز فعلاً: مستودعات main+community للإصدار نفسه + معمارية.
        val repos = guest("etc/apk/repositories")
        val repoLines = if (repos.isFile) repos.readLines()
            .map { it.trim() }.filter { it.isNotBlank() } else emptyList()
        val wanted = listOf(
            "https://dl-cdn.alpinelinux.org/alpine/v3.25/main",
            "https://dl-cdn.alpinelinux.org/alpine/v3.25/community")
        val merged = (repoLines + wanted.filter { w ->
            repoLines.none { it.removeSuffix("/") == w } }).distinct()
        repos.writeText(merged.joinToString("\n") + "\n")
        guest("etc/apk/arch").writeText(arch + "\n")
        // روابط جوهرية إن فقدت، وأذونات تنفيذ للنواة.
        fun ensureLink(path: String, target: String) {
            val f = guest(path)
            if (!existsNoFollow(f)) {
                f.parentFile?.mkdirs()
                try { Os.symlink(target, f.absolutePath) } catch (_: Throwable) {}
            }
        }
        ensureLink("bin/sh", "busybox")
        ensureLink("usr/bin/env", "../../bin/busybox")
        ensureLink("etc/mtab", "/proc/mounts")
        listOf("bin/busybox", "sbin/apk").forEach {
            try { Os.chmod(guest(it).absolutePath, 0x1ED) } catch (_: Throwable) {}
        }
        val profile = guest("root/.profile")
        if (!profile.isFile) profile.writeText(
            "export PS1='root@crow:\\w# '\nexport HOME=/root\n" +
            "export CROW_LINUX_DATA=/root/workspace/.crow-linux\n" +
            "echo \"Alpine Linux — fake root (uid=0) inside The Crow only\"\n")
        crowLinuxScripts().forEach { (name, body) ->
            val f = guest("usr/local/bin/$name")
            if (isSymlink(f)) f.delete()
            f.writeText(body)
            try { Os.chmod(f.absolutePath, 0x1ED) } catch (_: Throwable) {}
        }
    }

    /** حالة حية: تثبّت ذاتياً عند الفحص ثم تتحقق بأمر فعلي داخل لينكس. */
    suspend fun status(ctx: Context): String = withContext(Dispatchers.IO) {
        LiveWork.linuxActive.value = true
        LiveWork.computerActive.value = true
        val install = ensureInstalled(ctx)
        if (!isInstalled(ctx)) return@withContext install + "\n" +
            linuxHonestyNote()
        val live = shellInternal(ctx,
            "id; uname -srm; echo Alpine \$(cat /etc/alpine-release); " +
            "apk --version; crow-info", 90)
        buildString {
            append("نظام كمبيوتر الغراب: Alpine Linux 3.25.1 userspace عبر ")
            append("proot (معمارية ${arch()}) — $install\n")
            append("فحص حي داخل لينكس:\n$live\n")
            append(webServerStatus(ctx)).append("\n")
            append("قواعد SQLite الدائمة: ")
            append(dbDir(ctx).listFiles()?.joinToString {
                "${it.name} (${it.length()} بايت)" }?.ifBlank { null }
                ?: "لا قاعدة بعد — crow-db \"CREATE TABLE t(x)\" ينشئ crow.db")
            append("\nأوامر جاهزة عبر linux_shell: crow-web start|stop|status، ")
            append("crow-db \"SELECT ...\"، crow-browse URL (curl/wget نصي)، ")
            append("apk add <حزمة> (يحتاج إنترنت)، crow-info.\n")
            append("تخزين دائم: /root/workspace و/root/projects و")
            append("/root/workspace/.crow-linux/{db,www}؛ إصلاح rootfs لا يمسّها.\n")
            append(linuxHonestyNote())
        }
    }

    /** أمر shell داخل لينكس كروت وهمي؛ مهلة وإلغاء فوري مع زر الإيقاف. */
    suspend fun shell(ctx: Context, command: String,
                      timeoutSec: Int = 180): String =
        withContext(Dispatchers.IO) {
            // 1.98: badge at the source — every Linux path
            // (shell, crow-web/db/browse, tools, desktop)
            // shows Using Linux + Using Computer under his name.
            LiveWork.linuxActive.value = true
            LiveWork.computerActive.value = true
            parseCrowServiceCommand(command)?.let { (cmd, arg) ->
                return@withContext when (cmd) {
                    "crow-web" -> {
                        val parts = arg.split(" ")
                        when (parts[0]) {
                            "start" -> startWebServer(ctx,
                                parts.getOrNull(1)?.toIntOrNull()
                                    ?: CROW_WEB_DEFAULT_PORT)
                            "stop" -> stopWebServer(ctx)
                            else -> webServerStatus(ctx)
                        }
                    }
                    "crow-db" -> sqlite(ctx, arg)
                    "crow-browse" -> browse(ctx, arg)
                    else -> shellInternal(ctx, command, timeoutSec)
                }
            }
            shellInternal(ctx, command, timeoutSec)
        }

    private suspend fun shellInternal(ctx: Context, command: String,
                              timeoutSec: Int): String {
        val blocked = listOf(":(){", "mkfs", "shutdown", "reboot",
            "rm -rf / ", "rm -rf /*", "> /dev/sd")
        LiveWork.term("[linux root] $command")
        if (blocked.any { command.contains(it) })
            return "أمر مدمّر محظور حتى داخل لينكس الغراب."
        val install = ensureInstalled(ctx)
        if (!isInstalled(ctx)) return install
        val workspace = File(computer(ctx), "workspace").apply { mkdirs() }
        val projects = File(computer(ctx), "projects").apply { mkdirs() }
        val tmp = File(linuxDir(ctx), "tmp").apply { mkdirs() }
        val outFile = File(computer(ctx),
            "logs/linux_out_${System.nanoTime()}.txt")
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
                    environment()["CROW_LINUX_DATA"] =
                        "/root/workspace/.crow-linux"
                    environment()["PATH"] =
                        "/usr/local/sbin:/usr/local/bin:/usr/sbin:" +
                        "/usr/bin:/sbin:/bin"
                    // Tor مفعّل ومتحقق: أدوات لينكس التي تحترم البروكسي
                    // (curl/wget وغيرها) تمر عبره؛ لا ادعاء لما لا يحترمه.
                    if (TorState.active.value) {
                        val proxy = "socks5h://127.0.0.1:" +
                            (TorState.socksPort.value.takeIf { it > 0 } ?: 9050)
                        environment()["all_proxy"] = proxy
                        environment()["ALL_PROXY"] = proxy
                        environment()["CROW_TOR_ACTIVE"] = "1"
                    }
                }.start()
        } catch (e: Throwable) {
            outFile.delete()
            return "تعذّر تشغيل لينكس: " +
                (e.message ?: e.javaClass.simpleName)
        }
        Crow149Processes.register(proc)
        val deadline = System.currentTimeMillis() +
            timeoutSec.coerceIn(10, 900) * 1000L
        var finished = false
        try {
            while (System.currentTimeMillis() < deadline) {
                // إلغاء المهمة (زر الإيقاف) يقتل proot وtracees فوراً.
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                // 1.49: latched stop kills this process even if the
                // calling coroutine was never cancelled.
                if (Crow141Stop.latchedAt > 0) {
                    proc.destroyForcibly()
                    throw kotlinx.coroutines.CancellationException(
                        "أوقف آرام كل شيء")
                }
                if (proc.waitFor(300, TimeUnit.MILLISECONDS)) {
                    finished = true; break
                }
                // بث حي: آرام يرى مخرجات لينكس وهي تخرج لحظة بلحظة.
                try {
                    if (outFile.isFile && outFile.length() > 0)
                        LiveWork.streamOutput(
                            outFile.readText(Charsets.UTF_8).takeLast(6000))
                } catch (_: Throwable) { }
            }
        } catch (e: Throwable) {
            proc.destroyForcibly()
            Crow149Processes.unregister(proc)
            outFile.delete()
            throw e
        }
        Crow149Processes.unregister(proc)
        if (!finished) {
            proc.destroyForcibly()
            outFile.delete()
            return "انتهت مهلة لينكس (${timeoutSec} ثانية) وأُوقف الأمر."
        }
        val out = try {
            outFile.readText(Charsets.UTF_8).take(16000)
        } catch (_: Throwable) { "" }
        // 1.53: fast commands finish before the first stream poll;
        // their real output must still land on the live terminal.
        if (out.isNotBlank())
            LiveWork.streamOutput(out.takeLast(6000))
        outFile.delete()
        return "exit=${proc.exitValue()} [Alpine Linux, fake root uid=0]\n$out"
    }

    /** تثبيت حزم apk بأسماء مدققة؛ يحتاج إنترنت، وفشله يُقال كما هو. */
    suspend fun apkAdd(ctx: Context, packages: List<String>): String =
        withContext(Dispatchers.IO) {
            val valid = packages.map { it.trim().lowercase() }
                .filter { it.matches(Regex("[a-z0-9][a-z0-9+_.-]*")) }
            if (valid.isEmpty()) return@withContext "لا أسماء حزم صالحة."
            shellInternal(ctx,
                "apk add --no-cache " + valid.joinToString(" "), 600)
        }

    /**
     * متصفح نصي داخل لينكس فعلاً (curl/wget عبر crow-browse)؛ يعيد نص
     * الصفحة منزوع الوسوم. ليس متصفحاً رسومياً ولا ينفّذ JavaScript.
     */
    suspend fun browse(ctx: Context, url: String): String =
        withContext(Dispatchers.IO) {
            val u = try { URL(url) } catch (_: Throwable) {
                return@withContext "رابط غير صالح."
            }
            if (u.protocol !in listOf("http", "https"))
                return@withContext "فقط http/https في متصفح لينكس النصي."
            val result = shellInternal(ctx,
                "crow-browse " + shellQuote(url), 240)
            val body = result.substringAfter("\n", "")
            if (!result.startsWith("exit=0"))
                "تعذّر الجلب داخل لينكس من $url:\n${body.take(2000)}"
            else "داخل لينكس (curl/wget نصي، بلا JavaScript) — المصدر: $url\n\n" +
                stripHtml(body).take(12000)
        }

    private val dbLock = Any()

    /**
     * SQLite محلية حقيقية على ملف دائم في .crow-linux/db (نفس الملف الذي
     * يقرأه sqlite3 داخل لينكس). SELECT يعيد صفوفاً، وغيره ينفّذ ويبلّغ.
     */
    fun sqlite(ctx: Context, sql: String, dbName: String = "crow.db"): String {
        val name = if (dbName.endsWith(".db")) dbName else "$dbName.db"
        if (!validDbName(name)) return "اسم قاعدة غير صالح: $dbName"
        val trimmed = sql.trim().trimEnd(';')
        if (trimmed.isBlank()) return "SQL فارغ."
        ensureDataDirs(ctx)
        val file = File(dbDir(ctx), name)
        synchronized(dbLock) {
            var db: SQLiteDatabase? = null
            return try {
                db = SQLiteDatabase.openOrCreateDatabase(file, null)
                db.execSQL("CREATE TABLE IF NOT EXISTS crow_meta(" +
                    "key TEXT PRIMARY KEY, value TEXT)")
                db.execSQL("INSERT OR IGNORE INTO crow_meta VALUES" +
                    "('created_by','The Crow Linux')")
                val head = trimmed.lowercase()
                if (head.startsWith("select") || head.startsWith("pragma") ||
                    head.startsWith("with") || head.startsWith("explain") ||
                    head.contains(" returning ")) {
                    db.rawQuery(trimmed, null).use { cur ->
                        val sb = StringBuilder()
                        sb.append(cur.columnNames.joinToString(" | "))
                            .append("\n")
                        var rows = 0
                        while (cur.moveToNext() && rows < 200) {
                            sb.append((0 until cur.columnCount).joinToString(" | ") { i ->
                                when (cur.getType(i)) {
                                    android.database.Cursor.FIELD_TYPE_BLOB ->
                                        "<blob ${cur.getBlob(i)?.size ?: 0} بايت>"
                                    android.database.Cursor.FIELD_TYPE_NULL -> "NULL"
                                    else -> cur.getString(i)?.take(500) ?: "NULL"
                                }
                            }).append("\n"); rows++
                        }
                        sb.append("($rows صفاً من $name الدائمة في " +
                            ".crow-linux/db)")
                        sb.toString()
                    }
                } else {
                    val changed = try {
                        db.compileStatement(trimmed).executeUpdateDelete()
                    } catch (_: Throwable) { db.execSQL(trimmed); -1 }
                    "نُفّذ SQL على $name الدائمة" +
                        if (changed >= 0) " ($changed صفاً متأثراً)." else "."
                }
            } catch (e: Throwable) {
                "خطأ SQLite على $name: ${e.message ?: e.javaClass.simpleName}"
            } finally { try { db?.close() } catch (_: Throwable) {} }
        }
    }

    // ---------- سيرفر ويب داخلي داخل التطبيق (127.0.0.1 فقط) ----------
    @Volatile private var webSocket: ServerSocket? = null
    @Volatile private var webPort: Int = 0
    @Volatile private var webThread: Thread? = null
    private val webPool = Executors.newCachedThreadPool { r ->
        Thread(r, "crow-web-client").apply { isDaemon = true }
    }

    private fun webEnabledFlag(ctx: Context) =
        File(linuxDir(ctx), "webserver.enabled")

    private fun autoStartWeb(ctx: Context) {
        val flag = webEnabledFlag(ctx)
        if (flag.isFile && flag.readText().trim() == "0") return
        if (webSocket == null) startWebServer(ctx, CROW_WEB_DEFAULT_PORT)
    }

    /**
     * سيرفر HTTP حقيقي داخل عملية التطبيق يقدّم www الدائمة على
     * 127.0.0.1 فقط (لا انكشاف للشبكة)، يعمل ما دام التطبيق يعمل،
     * ويُتحقق منه بطلب فعلي قبل ادعاء أنه يعمل.
     */
    @Synchronized
    fun startWebServer(ctx: Context, port: Int = CROW_WEB_DEFAULT_PORT): String {
        ensureDataDirs(ctx)
        webSocket?.let {
            return "سيرفر الغراب الداخلي يعمل أصلاً على " +
                "http://127.0.0.1:$webPort/ (داخلي فقط، يقدّم " +
                ".crow-linux/www ما دام التطبيق يعمل)."
        }
        var lastError = ""
        val candidates = if (port == CROW_WEB_DEFAULT_PORT)
            (port..port + 10).toList() else listOf(port)
        for (candidate in candidates) {
            try {
                val server = ServerSocket(candidate, 50,
                    InetAddress.getByName("127.0.0.1"))
                webSocket = server; webPort = candidate
                val root = wwwDir(ctx)
                val log = File(dataDir(ctx), "logs/web.log")
                webThread = Thread({
                    while (!server.isClosed) {
                        try {
                            val client = server.accept()
                            webPool.execute { serveWebClient(client, root, log) }
                        } catch (_: Throwable) { break }
                    }
                }, "crow-web").apply { isDaemon = true; start() }
                File(dataDir(ctx), "web.port").writeText(candidate.toString())
                webEnabledFlag(ctx).writeText("1")
                val health = webHealth(candidate)
                if (health.contains("crow-web-ok"))
                    return "شغّلت سيرفر ويب داخلياً حقيقياً داخل التطبيق على " +
                        "http://127.0.0.1:$candidate/ (127.0.0.1 فقط، لا " +
                        "ينكشف للشبكة)، يقدّم .crow-linux/www ويعمل ما دام " +
                        "التطبيق يعمل. تحققت بطلب فعلي: ${health.trim()}"
                stopWebServerInternal()
                lastError = "بدأ المنفذ $candidate ولم يرد على فحص الصحة"
            } catch (e: Throwable) {
                lastError = e.message ?: e.javaClass.simpleName
            }
        }
        return "تعذّر تشغيل السيرفر الداخلي: $lastError"
    }

    private fun webHealth(port: Int): String = try {
        Socket().use { s ->
            s.connect(java.net.InetSocketAddress("127.0.0.1", port), 3000)
            s.soTimeout = 3000
            s.getOutputStream().write(
                ("GET /__crow_health HTTP/1.1\r\nHost: 127.0.0.1\r\n" +
                    "Connection: close\r\n\r\n").toByteArray())
            BufferedReader(InputStreamReader(s.getInputStream()))
                .readText().take(500)
        }
    } catch (e: Throwable) { "health-failed: ${e.message}" }

    fun webServerStatus(ctx: Context): String {
        val server = webSocket
        if (server == null || server.isClosed)
            return "سيرفر الويب الداخلي: متوقف (crow-web start يشغّله على " +
                "127.0.0.1:$CROW_WEB_DEFAULT_PORT ويقدّم .crow-linux/www)."
        val health = webHealth(webPort)
        return if (health.contains("crow-web-ok"))
            "سيرفر الويب الداخلي: يعمل ومتحقق على http://127.0.0.1:$webPort/ " +
                "(داخلي فقط، ما دام التطبيق يعمل)."
        else "سيرفر الويب الداخلي: المنفذ $webPort مفتوح لكن فحص الصحة " +
            "فشل (${health.take(120)})؛ أعد crow-web stop ثم start."
    }

    @Synchronized
    fun stopWebServer(ctx: Context): String {
        webEnabledFlag(ctx).writeText("0")
        return if (stopWebServerInternal())
            "أوقفت سيرفر الويب الداخلي فوراً؛ ملفات www الدائمة باقية."
        else "سيرفر الويب الداخلي متوقف أصلاً."
    }

    private fun stopWebServerInternal(): Boolean {
        val server = webSocket ?: return false
        webSocket = null; webPort = 0
        try { server.close() } catch (_: Throwable) {}
        webThread = null
        return true
    }

    private fun serveWebClient(client: Socket, root: File, log: File) {
        try {
            client.soTimeout = 15000
            val reader = BufferedReader(InputStreamReader(
                client.getInputStream(), Charsets.ISO_8859_1))
            val requestLine = reader.readLine() ?: return
            var headerLines = 0
            while (headerLines++ < 100) {
                val line = reader.readLine() ?: break
                if (line.isBlank()) break
            }
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0).orEmpty()
            val path = parts.getOrNull(1).orEmpty()
            val out = client.getOutputStream()
            fun respond(code: Int, type: String, body: ByteArray) {
                val head = "HTTP/1.1 $code ${if (code == 200) "OK" else "Error"}\r\n" +
                    "Content-Type: $type\r\nContent-Length: ${body.size}\r\n" +
                    "Cache-Control: no-store\r\nConnection: close\r\n" +
                    "Server: TheCrow-Internal\r\n\r\n"
                out.write(head.toByteArray(Charsets.ISO_8859_1))
                if (method != "HEAD") out.write(body)
                out.flush()
                try {
                    log.appendText("$method $path -> $code ${body.size}\n")
                } catch (_: Throwable) {}
            }
            when {
                method !in listOf("GET", "HEAD") ->
                    respond(405, "text/plain; charset=utf-8",
                        "GET/HEAD only".toByteArray())
                path == "/__crow_health" ->
                    respond(200, "text/plain; charset=utf-8",
                        "crow-web-ok".toByteArray())
                else -> {
                    val file = resolveWebFile(root, path)
                    if (file == null || !file.isFile)
                        respond(404, "text/plain; charset=utf-8",
                            "404 — لا ملف بهذا المسار في www".toByteArray())
                    else {
                        val head = "HTTP/1.1 200 OK\r\n" +
                            "Content-Type: ${webContentType(file.name)}\r\n" +
                            "Content-Length: ${file.length()}\r\n" +
                            "Cache-Control: no-store\r\n" +
                            "Connection: close\r\n" +
                            "Server: TheCrow-Internal\r\n\r\n"
                        out.write(head.toByteArray(Charsets.ISO_8859_1))
                        if (method != "HEAD")
                            file.inputStream().use { it.copyTo(out) }
                        out.flush()
                        try { log.appendText(
                            "$method $path -> 200 ${file.length()}\n") }
                        catch (_: Throwable) {}
                    }
                }
            }
        } catch (_: Throwable) {
        } finally { try { client.close() } catch (_: Throwable) {} }
    }

    private fun webContentType(name: String): String =
        when (name.substringAfterLast('.', "").lowercase()) {
            "html", "htm" -> "text/html; charset=utf-8"
            "css" -> "text/css; charset=utf-8"
            "js" -> "text/javascript; charset=utf-8"
            "json" -> "application/json; charset=utf-8"
            "txt", "md" -> "text/plain; charset=utf-8"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "webp" -> "image/webp"
            else -> "application/octet-stream"
        }

    // ---------- استخراج tar آمن وكامل ----------
    private fun deleteTreeNoFollow(f: File) {
        if (!existsNoFollow(f)) return
        if (isDirNoFollow(f))
            f.listFiles()?.forEach { deleteTreeNoFollow(it) }
        f.delete()
    }

    /** دمج staging فوق rootfs قائم مع حفظ بيانات المستخدم وإعداداته. */
    private fun mergeTree(src: File, dest: File, rel: String = "") {
        val preservePrefixes = listOf("root/", "home/", "usr/local/",
            "var/www/", "srv/", "opt/")
        val preserveFiles = setOf("etc/apk/repositories", "etc/resolv.conf",
            "etc/hosts", "etc/hostname", "etc/passwd", "etc/group",
            "etc/shadow")
        src.listFiles()?.sortedBy { it.name }?.forEach { child ->
            val childRel = if (rel.isEmpty()) child.name else "$rel/${child.name}"
            val target = File(dest, child.name)
            val preserved = existsNoFollow(target) &&
                (preserveFiles.contains(childRel) ||
                    preservePrefixes.any { childRel.startsWith(it) ||
                        childRel + "/" == it })
            if (preserved && !isDirNoFollow(child)) return@forEach
            when {
                isSymlink(child) -> {
                    if (preserved) return@forEach
                    deleteTreeNoFollow(target)
                    target.parentFile?.mkdirs()
                    try {
                        Os.symlink(Os.readlink(child.absolutePath),
                            target.absolutePath)
                    } catch (_: Throwable) {}
                }
                isDirNoFollow(child) -> {
                    if (existsNoFollow(target) && !isDirNoFollow(target))
                        deleteTreeNoFollow(target)
                    target.mkdirs()
                    mergeTree(child, target, childRel)
                    val mode = (lstatMode(child) ?: 0x1ED) and 0xFFF
                    try {
                        Os.chmod(target.absolutePath,
                            if (mode == 0) 0x1ED else mode)
                    } catch (_: Throwable) {}
                }
                else -> {
                    if (preserved) return@forEach
                    deleteTreeNoFollow(target)
                    target.parentFile?.mkdirs()
                    child.inputStream().use { input ->
                        target.outputStream().use { input.copyTo(it) }
                    }
                    val mode = (lstatMode(child) ?: 0x1A4) and 0xFFF
                    try {
                        Os.chmod(target.absolutePath,
                            if (mode == 0) 0x1A4 else mode)
                    } catch (_: Throwable) {}
                }
            }
        }
    }

    /**
     * حلّ مسار بمعنى الضيف داخل dest: الروابط المطلقة تُفسَّر من جذر
     * الضيف لا من مضيف Android، والخروج فوق الجذر مرفوض.
     */
    private fun resolveGuest(dest: File, guestPath: String): File? {
        val pending = ArrayDeque<String>()
        guestPath.split('/').filter { it.isNotEmpty() && it != "." }
            .forEach { pending.addLast(it) }
        var current = dest
        var expansions = 0
        while (pending.isNotEmpty()) {
            val comp = pending.removeFirst()
            if (comp == "..") {
                if (current.absolutePath == dest.absolutePath) return null
                current = current.parentFile ?: return null
                continue
            }
            val candidate = File(current, comp)
            if (isSymlink(candidate)) {
                if (++expansions > 40) return null
                val target = try {
                    Os.readlink(candidate.absolutePath)
                } catch (_: Throwable) { return null }
                val targetParts = target.split('/')
                    .filter { it.isNotEmpty() && it != "." }
                if (target.startsWith("/")) current = dest
                // رابط نسبي: يبدأ من مجلد الرابط نفسه (current الحالي)
                for (p in targetParts.asReversed()) pending.addFirst(p)
            } else current = candidate
        }
        return current
    }

    /**
     * استخراج ustar/pax/GNU آمن: ملفات ومجلدات وروابط رمزية وصلبة،
     * أذونات محفوظة، لا اتباع لروابط المضيف، أجهزة/fifo تُتخطى
     * (proot يربط /dev الحقيقي).
     */
    private fun extractTarGz(input: InputStream, dest: File): Int {
        var count = 0
        var longName: String? = null
        var longLink: String? = null
        var paxPath: String? = null
        var paxLink: String? = null
        val dirModes = mutableListOf<Pair<File, Int>>()
        GZIPInputStream(input.buffered()).use { gz ->
            val header = ByteArray(512)
            while (true) {
                if (!readFully(gz, header)) break
                if (header.all { it == 0.toByte() }) break
                verifyTarChecksum(header)
                fun field(off: Int, len: Int) =
                    String(header, off, len, Charsets.UTF_8)
                        .trim('\u0000', ' ')
                val size = tarSize(header)
                val mode = field(100, 8).toIntOrNull(8) ?: 0x1A4
                val type = header[156].toInt().toChar()
                var name = field(0, 100)
                val prefix = field(345, 155)
                if (prefix.isNotBlank()) name = "$prefix/$name"
                name = paxPath ?: longName ?: name
                val link = paxLink ?: longLink ?: field(157, 100)
                longName = null; longLink = null; paxPath = null; paxLink = null
                val blocks = ((size + 511) / 512) * 512
                when (type) {
                    'L' -> longName = readTarText(gz, size, blocks)
                    'K' -> longLink = readTarText(gz, size, blocks)
                    'x', 'g' -> {
                        val text = readTarText(gz, size, blocks)
                        parsePax(text).let { (p, l) ->
                            if (type == 'x') { paxPath = p; paxLink = l }
                        }
                    }
                    else -> {
                        if (!tarEntrySafe(name)) {
                            skipFully(gz, blocks)
                        } else when (type) {
                            '5' -> {
                                val target = resolveGuest(dest, name)
                                if (target != null) {
                                    if (existsNoFollow(target) &&
                                        !isDirNoFollow(target))
                                        deleteTreeNoFollow(target)
                                    target.mkdirs()
                                    dirModes += target to mode
                                    count++
                                }
                                skipFully(gz, blocks)
                            }
                            '2' -> { // symlink: هدفه بمعنى الضيف كما هو
                                val parent = resolveGuest(dest,
                                    name.substringBeforeLast('/', ""))
                                if (parent != null && link.isNotBlank()) {
                                    parent.mkdirs()
                                    val target = File(parent,
                                        name.substringAfterLast('/'))
                                    deleteTreeNoFollow(target)
                                    try {
                                        Os.symlink(link, target.absolutePath)
                                        count++
                                    } catch (_: Throwable) {}
                                }
                                skipFully(gz, blocks)
                            }
                            '1' -> { // hardlink: كان يُهمل فينكسر busybox
                                val parent = resolveGuest(dest,
                                    name.substringBeforeLast('/', ""))
                                val source = if (tarEntrySafe(link))
                                    resolveGuest(dest, link) else null
                                if (parent != null && source != null &&
                                    source.isFile) {
                                    parent.mkdirs()
                                    val target = File(parent,
                                        name.substringAfterLast('/'))
                                    deleteTreeNoFollow(target)
                                    try {
                                        Os.link(source.absolutePath,
                                            target.absolutePath)
                                    } catch (_: Throwable) {
                                        source.inputStream().use { i ->
                                            target.outputStream().use { o ->
                                                i.copyTo(o) } }
                                    }
                                    try {
                                        Os.chmod(target.absolutePath,
                                            mode and 0xFFF)
                                    } catch (_: Throwable) {}
                                    count++
                                }
                                skipFully(gz, blocks)
                            }
                            '0', '\u0000', '7' -> {
                                val parent = resolveGuest(dest,
                                    name.substringBeforeLast('/', ""))
                                if (parent == null) {
                                    skipFully(gz, blocks)
                                } else {
                                    parent.mkdirs()
                                    val target = File(parent,
                                        name.substringAfterLast('/'))
                                    // لا كتابة عبر رابط رمزي أبداً
                                    deleteTreeNoFollow(target)
                                    target.outputStream().buffered()
                                        .use { out ->
                                            var left = size
                                            val buf = ByteArray(64 * 1024)
                                            while (left > 0) {
                                                val n = gz.read(buf, 0,
                                                    minOf(buf.size.toLong(),
                                                        left).toInt())
                                                if (n < 0) throw IOException(
                                                    "أرشيف Alpine مقطوع عند $name")
                                                out.write(buf, 0, n); left -= n
                                            }
                                        }
                                    skipFully(gz, blocks - size)
                                    try {
                                        Os.chmod(target.absolutePath,
                                            (mode and 0xFFF)
                                                .takeIf { it != 0 } ?: 0x1A4)
                                    } catch (_: Throwable) {}
                                    count++
                                }
                            }
                            else -> skipFully(gz, blocks) // أجهزة/fifo
                        }
                    }
                }
            }
        }
        // أذونات المجلدات أخيراً (الأعمق أولاً) حتى لا تمنع الكتابة.
        dirModes.sortedByDescending { it.first.absolutePath.length }
            .forEach { (dir, mode) ->
                try {
                    Os.chmod(dir.absolutePath,
                        (mode and 0xFFF).takeIf { it != 0 } ?: 0x1ED)
                } catch (_: Throwable) {}
            }
        return count
    }

    private fun tarSize(header: ByteArray): Long {
        if (header[124].toInt() and 0x80 != 0) { // base-256
            var size = (header[124].toInt() and 0x7F).toLong()
            for (i in 125 until 136)
                size = (size shl 8) or (header[i].toInt() and 0xFF).toLong()
            return size
        }
        val text = String(header, 124, 12, Charsets.UTF_8)
            .trim('\u0000', ' ')
        return text.toLongOrNull(8) ?: 0L
    }

    private fun verifyTarChecksum(header: ByteArray) {
        val stored = String(header, 148, 8, Charsets.UTF_8)
            .trim('\u0000', ' ').toIntOrNull(8) ?: return
        var unsigned = 0; var signed = 0
        for (i in header.indices) {
            val b = if (i in 148..155) 32 else header[i].toInt()
            unsigned += b and 0xFF; signed += b
        }
        if (stored != unsigned && stored != signed)
            throw IOException("بصمة إدخال tar غير صالحة؛ الأرشيف تالف")
    }

    private fun parsePax(text: String): Pair<String?, String?> {
        var path: String? = null; var link: String? = null
        var i = 0
        while (i < text.length) {
            val space = text.indexOf(' ', i)
            if (space < 0) break
            val len = text.substring(i, space).toIntOrNull() ?: break
            if (len <= 0 || i + len > text.length) break
            val record = text.substring(space + 1, i + len).trimEnd('\n')
            val eq = record.indexOf('=')
            if (eq > 0) {
                val key = record.substring(0, eq)
                val value = record.substring(eq + 1)
                if (key == "path") path = value
                if (key == "linkpath") link = value
            }
            i += len
        }
        return path to link
    }

    private fun readTarText(gz: InputStream, size: Long, blocks: Long): String {
        if (size > 4_000_000) { skipFully(gz, blocks); return "" }
        val data = ByteArray(size.toInt())
        readFully(gz, data)
        skipFully(gz, blocks - size)
        return String(data, Charsets.UTF_8).trim('\u0000')
    }

    private fun readFully(input: InputStream, buf: ByteArray): Boolean {
        var off = 0
        while (off < buf.size) {
            val n = input.read(buf, off, buf.size - off)
            if (n < 0) return off == buf.size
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
