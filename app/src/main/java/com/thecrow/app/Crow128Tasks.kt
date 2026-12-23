package com.thecrow.app

import androidx.compose.runtime.mutableStateOf
import org.json.JSONObject
import java.io.File

/** 1.28 live task registry: ONE durable record per request linking the
 *  existing smart status, LiveWork card, checkpoint/resume and promise
 *  enforcement. A task stays open until its result (or failure + reason)
 *  is actually delivered to Aram — Crow never goes silent after
 *  «سوف أتحقق». Header status is derived from real tool/step events. */
enum class CrowPhase(val label: String) {
    THINKING("يفكّر"), VERIFYING("يتأكد"), CHECKING("يفحص"),
    EXECUTING("ينفّذ"), SEARCHING("يبحث"), READING("يقرأ"),
    WRITING("يكتب"), ANALYZING("يحلّل"), GENERATING("يُولّد"),
    WAITING("ينتظر"), WAITING_NETWORK("ينتظر عودة النت ويستأنف مهمته تلقائياً"),
    DONE("اكتمل"), FAILED("فشل")
}

fun phaseForActivity(key: String): CrowPhase = when (key) {
    "verifying" -> CrowPhase.VERIFYING
    "checking" -> CrowPhase.CHECKING
    "executing" -> CrowPhase.EXECUTING
    "searching" -> CrowPhase.SEARCHING
    "reading" -> CrowPhase.READING
    "writing" -> CrowPhase.WRITING
    "analyzing" -> CrowPhase.ANALYZING
    "generating" -> CrowPhase.GENERATING
    "waiting", "waiting-approval", "waiting-login",
        "waiting-model" -> CrowPhase.WAITING
    "waiting-network" -> CrowPhase.WAITING_NETWORK
    else -> CrowPhase.THINKING
}

/** Phase a promise phrase implies, so «سوف أتحقق» shows يتأكد on top
 *  while Crow is silent in chat, «سأفحص» shows يفحص, etc. */
fun promisePhase(text: String): CrowPhase {
    val t = text.lowercase()
    return when {
        listOf("أتحقق","اتحقق","أتأكد","اتأكد","verify").any { t.contains(it) } ->
            CrowPhase.VERIFYING
        listOf("أفحص","افحص","check").any { t.contains(it) } -> CrowPhase.CHECKING
        listOf("أبحث","ابحث").any { t.contains(it) } -> CrowPhase.SEARCHING
        listOf("أقرأ","اقرأ").any { t.contains(it) } -> CrowPhase.READING
        else -> CrowPhase.EXECUTING
    }
}

fun headerForPhase(phase: CrowPhase?): String =
    if (phase == null || phase == CrowPhase.DONE) "متصل"
    else "الغراب ${phase.label}…"

/** No real progress for this long = stalled: watchdog informs Aram and
 *  keeps the task open instead of silent hanging. */
const val CROW_STALL_MS = 150_000L
fun isStalled(lastProgressAt: Long, now: Long, stallMs: Long = CROW_STALL_MS): Boolean =
    lastProgressAt > 0 && now - lastProgressAt >= stallMs

object CrowTaskState {
    val phase = mutableStateOf<CrowPhase?>(null)
    val header = mutableStateOf("متصل")
    val taskId = mutableStateOf("")
    val detail = mutableStateOf("")
    @Volatile var lastProgressAt: Long = 0
    @Volatile var stallNotifiedFor: Long = 0

    private fun registryFile(store: CrowStore) =
        File(store.computer, "memory/task-registry.jsonl")

    private fun append(store: CrowStore, state: String, note: String) {
        try {
            val f = registryFile(store); f.parentFile?.mkdirs()
            val rec = JSONObject()
                .put("id", taskId.value).put("state", state)
                .put("phase", phase.value?.name ?: "")
                .put("note", redactSecrets(note).take(400))
                .put("at", System.currentTimeMillis())
            f.appendText(rec.toString() + "\n")
            // Keep the registry bounded.
            val lines = f.readLines()
            if (lines.size > 400) f.writeText(lines.takeLast(300).joinToString("\n") + "\n")
        } catch (e: Throwable) { }
    }

    fun start(store: CrowStore, task: String) {
        taskId.value = System.currentTimeMillis().toString()
        phase.value = CrowPhase.THINKING
        header.value = headerForPhase(phase.value)
        detail.value = task.take(200)
        lastProgressAt = System.currentTimeMillis(); stallNotifiedFor = 0
        store.saveOpenTask(taskId.value, task)
        append(store, "open", task)
    }

    fun progress(store: CrowStore, key: String, note: String = "") {
        val p = phaseForActivity(key)
        // Waiting states keep their reason visible in the header.
        phase.value = p
        header.value = when (key) {
            "waiting-approval" -> "الغراب ينتظر موافقتك…"
            "waiting-login" -> "الغراب ينتظر تسجيل دخولك…"
            "waiting-model" ->
                "الغراب يفحص وينتظر اكتمال الرد…"
            else -> headerForPhase(p)
        }
        if (note.isNotBlank()) detail.value = note.take(200)
        lastProgressAt = System.currentTimeMillis()
        if (taskId.value.isNotBlank()) {
            store.touchOpenTask(p.name)
            append(store, "progress", note.ifBlank { key })
        }
    }

    fun complete(store: CrowStore, result: String) {
        phase.value = CrowPhase.DONE; header.value = "متصل"
        lastProgressAt = System.currentTimeMillis()
        append(store, "done", result)
        store.clearOpenTask()
    }

    fun fail(store: CrowStore, reason: String, keepOpen: Boolean = false) {
        phase.value = if (keepOpen) CrowPhase.WAITING_NETWORK else CrowPhase.FAILED
        header.value = if (keepOpen) headerForPhase(CrowPhase.WAITING_NETWORK)
            else "متصل"
        lastProgressAt = System.currentTimeMillis()
        append(store, if (keepOpen) "waiting" else "failed", reason)
        if (!keepOpen) store.clearOpenTask()
    }

    fun idle() {
        phase.value = null; header.value = "متصل"; detail.value = ""
    }
}
