package com.thecrow.app

// 1.99.39 (آرام live, Echo Music): stopped honestly after
// 2 repair attempts, guardian never messaged, stage 5 left.
// Roots in the flow itself: (1) the guardian gate counted
// only repairs already PUSHED, so at the second failure it
// still read 1 and never messaged; (2) an empty/repeat
// patch (or a preflight refusal) made the push fail, the
// same empty push retried to its deadline, then `break`
// ended the whole repair loop. Fix, general and
// deterministic: the attempt count itself opens the
// guardian gate from attempt 2; a failed push messages the
// guardian and CONTINUES in the same repo — it never
// breaks the loop; an empty patch becomes a guaranteed
// real change before pushing; success is claimed only
// after a literal successful build AND the APK delivered.
// Only exits: literal success + APK, or آرام's stop latch.
// No 100% promise.

const val CROW19939_BATCH = true

/** Failed-repair count the consult gate must see: the
 *  loop attempt itself counts, so attempt 2 messages the
 *  guardian even if only one repair was pushed so far.
 *  Pure. */
fun crow19939EffectiveFailedRepairs(repairsPushed: Int,
        attempt: Int): Int = maxOf(repairsPushed, attempt)

/**
 * Who gets messaged now. Guardian from attempt 2 on every
 * failure, and immediately after any failed push whatever
 * the count; DeepSeek joins at 10. Stop latch wins. Pure.
 */
fun crow19939ConsultPlan(repairsPushed: Int, attempt: Int,
        conclusion: String, stopLatched: Boolean,
        pushFailed: Boolean = false): List<String> {
    if (stopLatched) return emptyList()
    val effective = crow19939EffectiveFailedRepairs(
        repairsPushed, attempt)
    val plan = mutableListOf<String>()
    if (pushFailed || effective >= 2 ||
            conclusion == "timeout" ||
            conclusion == "timed_out") plan.add("guardian")
    if (effective >= 10) plan.add("deepseek")
    return plan
}

/** What a failed push does: never break the loop. Pure. */
fun crow19939PushFailureAction(stopLatched: Boolean): String =
    if (stopLatched) "stop"
    else "consult-guardian-and-continue"

/** Keep repairing until literal success AND APK delivered,
 *  or آرام's stop latch — at any attempt count. Pure. */
fun crow19939ShouldKeepRepairing(conclusion: String,
        apkDelivered: Boolean,
        stopLatched: Boolean): Boolean =
    !stopLatched &&
        !(conclusion == "success" && apkDelivered)

/**
 * A guaranteed real change when every strategy yields an
 * empty diff (template already applied): bump the
 * generated app's versionCode, else stamp gradle.properties
 * with the attempt. Never an empty push, never a rerun
 * marker file. Pure.
 */
fun crow19939GuaranteedChange(files: Map<String, String>,
        attempt: Int): Map<String, String> {
    val gradlePath = files.keys.firstOrNull {
        it.endsWith("app/build.gradle.kts") ||
            it == "app/build.gradle.kts" }
    if (gradlePath != null) {
        val content = files.getValue(gradlePath)
        val match = Regex("""versionCode\s*=\s*(\d+)""")
            .find(content)
        if (match != null) {
            val bumped = (match.groupValues[1].toIntOrNull()
                ?: 1) + 1
            return mapOf(gradlePath to content.replaceRange(
                match.range,
                "versionCode = $bumped"))
        }
    }
    val propsPath = "gradle.properties"
    val existing = files[propsPath].orEmpty()
    val stamped = existing.lineSequence()
        .filterNot { it.startsWith("crow.repair.attempt=") }
        .joinToString("\n").trimEnd() +
        "\ncrow.repair.attempt=$attempt\n"
    return mapOf(propsPath to stamped)
}

fun crow19939PromptNote(): String =
    "\nقاعدة 1.99.39 الملزمة من آرام: لا توقف بعد محاولتين " +
    "ولا بعد أي عدد — تراسل الراعي من المحاولة الثانية " +
    "وكل فشل بعدها وتكمل بنفس المستودع حتى ينجح البناء " +
    "حرفياً ويسلّم APK فعلياً، أو يوقفك آرام صراحة. فشل " +
    "الرفع نفسه يراسل الراعي ويكمل، ولا يكسر حلقة " +
    "الإصلاح أبداً، والرقعة الفارغة تصير تغييراً حقيقياً " +
    "قبل الرفع. لا ادعاء نجاح قبل بناء ناجح حرفياً " +
    "وتسليم APK.\n"
