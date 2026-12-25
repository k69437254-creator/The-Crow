package com.thecrow.app

// 1.99.21 (آرام): when the crow sends the problem to the
// guardian it STOPS working, the header shows exactly
// «يجري محادثة مع الراعي», and only when the guardian's
// answer arrives does it resume — applying that very answer
// verbatim as the new commit. The consult is awaited
// sequentially inside the repair loop, so no other repair
// work runs while waiting; the waiting flag makes the pause
// explicit and checkable.

const val CROW19921_BATCH = true

fun crow19921GuardianHeader(): String =
    "يجري محادثة مع الراعي"

object Crow19921GuardianWait {
    @Volatile var waiting: Boolean = false
        private set

    fun begin() {
        waiting = true
        // 1.99.26: observable for the green neural pulse.
        Crow19926GuardianState.waiting.value = true
        CrowTaskState.header.value =
            crow19921GuardianHeader()
    }

    fun end() {
        waiting = false
        Crow19926GuardianState.waiting.value = false
        if (LiveWork.working.value &&
                !LiveWork.stopped.value)
            CrowTaskState.header.value = "ينفّذ…"
    }
}

fun crow19921PromptNote(): String =
    "\nقاعدة 1.99.21 الملزمة من آرام: حين ترسل المشكلة " +
    "لراعي الغراب تتوقف عن العمل تماماً ويظهر بالأعلى " +
    "«يجري محادثة مع الراعي»، وحين يصلك جوابه تكمل شغلك " +
    "مطبّقاً نفس جوابه بحذافيره ككوميت جديد بنفس " +
    "المستودع. مدمج حتمياً في حلقة الإصلاح.\n"
