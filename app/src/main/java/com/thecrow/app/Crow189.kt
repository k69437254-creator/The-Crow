package com.thecrow.app

// 1.89: Aram live — «هاي الرسالة مو اني دزيتها». The auto-resume
// turn used to be injected through the composer as a fake USER
// bubble («أكمل مهمتي السابقة من حيث توقفت…») and persisted in
// chat history as if Aram had sent it. Internal system turns now
// run hidden: the same text reaches the agent, checkpoint and
// task state exactly as before, but no user bubble is shown or
// saved, and old fake bubbles already in chat.json are filtered
// on load. General rule for every self-system turn, not only
// resume: it must never impersonate Aram on screen.
const val CROW189_HIDE_INTERNAL_SYSTEM = true

/** The internal resume instruction, unchanged in meaning. */
fun crow189ResumeText(saved: String, stall: Boolean): String =
    if (stall)
        "أكمل مهمتي السابقة من حيث توقفت " +
            "حتى النتيجة دون إعادة من الصفر: $saved"
    else
        "أكمل مهمتي السابقة من حيث توقفت دون إعادة من الصفر: $saved"

/** True for a self-system instruction text (any resume variant). */
fun crow189IsInternalSystemText(text: String): Boolean {
    val t = text.trim()
    return t.startsWith("أكمل مهمتي السابقة من حيث توقفت")
}

/** A persisted message is visible unless it is a fake user bubble
 *  the system sent to itself before 1.89. */
fun crow189VisibleOnLoad(role: String, text: String): Boolean =
    !(CROW189_HIDE_INTERNAL_SYSTEM && role == "user" &&
        crow189IsInternalSystemText(text)) &&
    // 1.99: old visible internal-resume narration bubbles
    // («توقفت لحظة وسط مهمتك…») are hidden on load too.
    !(role == "crow" && crow199IsHiddenResume(text))

/** Whether a turn shows a user bubble: Aram's own turns yes,
 *  internal system turns never. */
fun crow189ShowsUserBubble(internalSystem: Boolean): Boolean =
    !internalSystem
