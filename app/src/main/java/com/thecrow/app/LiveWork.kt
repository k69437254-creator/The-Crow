package com.thecrow.app

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf

/** Live work surface: every real step Crow takes on his computer is mirrored
 *  here the moment it happens — tool, file, code and terminal output. */
data class LiveStep(val time: Long, val title: String, val detail: String, val kind: String)

object LiveWork {
    val steps = mutableStateListOf<LiveStep>()
    val working = mutableStateOf(false)
    val currentTitle = mutableStateOf("")
    val currentCode = mutableStateOf("")
    val currentFile = mutableStateOf("")
    val terminal = mutableStateOf("")
    val browserUrl = mutableStateOf("")
    val stopped = mutableStateOf(false)
    /** True while a real Linux (Alpine/proot) command is the live activity,
     *  so the computer card/screen shows the terminal strip. */
    val linuxActive = mutableStateOf(false)
    /** 1.98: computer actually in use (surface/desktop/Linux). */
    val computerActive = mutableStateOf(false)
    val lastCommand = mutableStateOf("")
    /** الشاشة الحية الحالية: "terminal" حين يستعمل التيرمنال/لينكس،
     *  "browser" حين يتصفح الويب — البطاقة وسطح المكتب يتبعانها. */
    val activeSurface = mutableStateOf("")
    private var termBase = ""

    fun start(task: String) {
        steps.clear(); working.value = true
        currentTitle.value = "يبدأ العمل"; currentCode.value = ""
        currentFile.value = ""; terminal.value = ""; browserUrl.value = ""
        stopped.value = false
        // 1.98 (آرام live): «من يستخدم لينكس مجاي يظهر فوگ
        // يوسنغ لينكس» — start() cleared the badge at every
        // message while the Linux session stayed open. The
        // session badge now survives task starts; stop() and
        // an explicit Linux stop clear it.
        lastCommand.value = ""
        activeSurface.value = ""; termBase = ""
        log("بدأ المهمة", task.take(300), "task")
    }
    fun log(title: String, detail: String = "", kind: String = "step") {
        // 1.49: after Aram's stop, late tool logs from the dead
        // epoch must not resurrect activity/header. The stop's
        // own "done" log is the only one allowed through.
        if (stopped.value && kind != "done") return
        steps.add(LiveStep(System.currentTimeMillis(), title, detail.take(4000), kind))
        if (steps.size > 200) steps.removeAt(0)
        currentTitle.value = title
        // 1.99: real steps stream into the terminal window
        // while it is the live surface, so the computer shows
        // his actual GitHub/build work, never a stale page.
        if (working.value && activeSurface.value == "terminal" &&
            kind in setOf("step", "tool", "code", "file")) {
            val line = "▸ $title" +
                if (detail.isNotBlank())
                    " — " + detail.lineSequence().first()
                        .take(160) else ""
            terminal.value = (terminal.value + "\n" + line)
                .takeLast(20000)
            termBase = terminal.value
        }
    }
    fun tool(name: String, detail: String) = log("يستعمل أداة: $name", detail, "tool")
    fun code(file: String, code: String) {
        currentFile.value = file; currentCode.value = code.take(20000)
        log("يكتب كوداً: $file", code.lineSequence().take(6).joinToString("\n"), "code")
    }
    fun file(path: String, preview: String = "") {
        currentFile.value = path
        if (preview.isNotBlank()) currentCode.value = preview.take(20000)
        log("ملف: $path", preview.take(500), "file")
    }
    fun term(command: String, output: String = "") {
        // Real Linux commands arrive as "[linux root] <cmd>" from CrowLinux.
        val isLinux = command.startsWith("[linux")
        if (isLinux) { linuxActive.value = true; computerActive.value = true }
        activeSurface.value = "terminal"
        lastCommand.value = command.removePrefix("[linux root] ").trim()
        terminal.value = (terminal.value + "\n$ $command" +
            if (output.isNotBlank()) "\n$output" else "").takeLast(20000)
        termBase = terminal.value
        log(if (isLinux) "لينكس يعمل" else "تيرمنال",
            "$ $command" + if (output.isNotBlank()) "\n${output.take(800)}" else "", "terminal")
    }
    /** 1.53: a real activity/result line for terminal-surface work
     *  that is not a shell command (code writing, builds, GitHub
     *  API…) — the terminal window must show the actual work live,
     *  never sit static and empty while Crow works. */
    fun termActivity(line: String) {
        if (stopped.value || line.isBlank()) return
        if (line.contains("linux", true) ||
            line.contains("لينكس")) linuxActive.value = true
        computerActive.value = true
        activeSurface.value = "terminal"
        terminal.value = (terminal.value + "\n" + line).takeLast(20000)
        termBase = terminal.value
    }
    /** مخرجات لينكس حية أثناء تنفيذ الأمر (تُبث من ملف المخرجات). */
    fun streamOutput(text: String) {
        if (stopped.value || text.isBlank()) return
        linuxActive.value = true; computerActive.value = true
        activeSurface.value = "terminal"
        terminal.value = (termBase + "\n" + text.trim()).takeLast(20000)
    }
    fun browser(url: String, via: String = "") {
        if (stopped.value) return
        computerActive.value = true
        activeSurface.value = "browser"
        // onPageStarted + onPageFinished fire for the same URL: update the
        // live address every time, but log the step only once per address.
        val same = browserUrl.value == url &&
            steps.lastOrNull()?.let { it.kind == "browser" && it.detail == url } == true
        browserUrl.value = url
        if (!same) log("يتصفح فعلياً" + if (via.isNotBlank()) " عبر $via" else "", url, "browser")
    }
    fun stop() {
        stopped.value = true; working.value = false; linuxActive.value = false; computerActive.value = false
        activeSurface.value = ""; currentTitle.value = ""
        log("أوقف آرام المهمة", "أُلغي العمل الجاري فوراً بأمان", "done")
    }
    fun done(summary: String) {
        // 1.94 (آرام live): «مو المفروض يظهر قرب اسمه Use
        // لينكس؟» — the Using Linux badge vanished the moment a
        // command finished while the Linux session/window was
        // still open in front of him. It now stays while the
        // Linux session is the live surface; start()/stop()
        // clear it. Same for the VPN/Tor badges (their own
        // verified state), all rendered under his name.
        working.value = false
        // Computer badge ends with the work; the Linux session
        // badge stays while its session/window is open (1.94).
        if (activeSurface.value.isBlank())
            computerActive.value = false
        log("انتهى", summary.take(300), "done")
    }
}
