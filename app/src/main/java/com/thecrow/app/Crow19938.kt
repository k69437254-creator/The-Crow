package com.thecrow.app

// 1.99.38 (آرام live): Lumen Notes plan sat at stage 5 for
// 40 minutes (message 6:29 PM, phone 7:09 PM) and nothing
// was sent to the guardian because repairs had not reached
// the second attempt. Root: the build-watch window was
// 12 minutes and on expiry it silently reset and watched
// again forever — no progress, no resume, no guardian.
// Fix, general: every step has a deadline; a visible
// heartbeat while waiting; on expiry the crow resumes with
// its own verified repair or messages the guardian at once,
// whatever the repair count. Never silent waiting.

const val CROW19938_BATCH = true

/** Deadline for one build-watch step. */
const val CROW19938_WATCH_DEADLINE_MS = 6L * 60_000L

/** Visible heartbeat cadence while a step waits. */
const val CROW19938_HEARTBEAT_MS = 60_000L

/** Deadline for one push-retry step. */
const val CROW19938_PUSH_DEADLINE_MS = 6L * 60_000L

/** Has this step exceeded its deadline? Pure. */
fun crow19938StepTimedOut(startedAtMs: Long, nowMs: Long,
        deadlineMs: Long = CROW19938_WATCH_DEADLINE_MS): Boolean =
    startedAtMs > 0 && nowMs - startedAtMs >= deadlineMs

/** Is a visible heartbeat due (never silent waiting)? Pure. */
fun crow19938HeartbeatDue(lastHeartbeatMs: Long, nowMs: Long): Boolean =
    nowMs - lastHeartbeatMs >= CROW19938_HEARTBEAT_MS

/**
 * What happens when a step deadline expires. Pure.
 * stop: آرام's latch wins. resume-self: a verified self
 * repair exists, push it now. guardian-now: message the
 * guardian immediately, even before failed repair 2 —
 * a hang is itself the diagnosis. wait: still in deadline.
 */
fun crow19938TimeoutAction(startedAtMs: Long, nowMs: Long,
        stopLatched: Boolean, selfRepairVerified: Boolean,
        deadlineMs: Long = CROW19938_WATCH_DEADLINE_MS): String = when {
    stopLatched -> "stop"
    !crow19938StepTimedOut(startedAtMs, nowMs, deadlineMs) -> "wait"
    selfRepairVerified -> "resume-self"
    else -> "guardian-now"
}

/**
 * Consult plan including the hang case. A step timeout
 * messages the guardian at once regardless of repair count
 * (superseding the repair-2 gate for hangs only); DeepSeek
 * still joins at attempt 10. Pure.
 */
fun crow19938ConsultPlan(failedRepairs: Int, conclusion: String,
        stopLatched: Boolean): List<String> {
    if (stopLatched) return emptyList()
    if (conclusion == "timeout" || conclusion == "timed_out") {
        val plan = mutableListOf("guardian")
        if (failedRepairs >= 10) plan.add("deepseek")
        return plan
    }
    return crow19917ConsultPlan(failedRepairs, conclusion, false)
}

/** Synthetic diagnosis log for a hang, error lines only. Pure. */
fun crow19938TimeoutLog(repo: String, runId: Long,
        lastStatus: String, waitedMinutes: Long): String =
    "error: build watch timed out after $waitedMinutes minutes " +
        "on $repo run $runId (last status: " +
        lastStatus.ifBlank { "unknown" } +
        ") — step deadline expired, resuming instead of " +
        "silent waiting"

fun crow19938PromptNote(): String =
    "\nقاعدة 1.99.38 الملزمة من آرام: لكل خطوة مهلة، " +
    "وإذا انتهت المهلة تستأنف بإصلاحك المتحقق أو تراسل " +
    "الراعي فوراً بدل الانتظار الصامت، حتى قبل محاولة " +
    "الإصلاح الثانية؛ التعليق نفسه تشخيص. أثناء الانتظار " +
    "تظهر نبضة تقدم مرئية كل دقيقة، ولا تبقى صامتاً " +
    "40 دقيقة أبداً.\n"
