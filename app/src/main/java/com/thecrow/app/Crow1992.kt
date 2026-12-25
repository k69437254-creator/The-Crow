package com.thecrow.app

// 1.99.2 (آرام live screenshot): Somnia build ended failure
// after 8 self-repair attempts and the pinned plan stopped at
// stage 5. Root caps: attempt < 12, a finite 12-strategy list,
// break on empty patch, break after one push retry. Repair now
// has NO attempt ceiling: strategies cycle escalating forever
// (fresh log patch with each new log, proven templates, rich
// workspace, rerun-failed always yields a real change), push
// failures retry with backoff, and the only exits are literal
// build success or آرام's own stop latch. Same repo throughout.

const val CROW1992_BATCH = true

/** Strategy for repair attempt n (1-based), defined for every
 *  n without bound: the escalating ladder cycles, so attempt
 *  9, 13, 50, 500 all keep repairing instead of stopping.
 *  Pure. */
fun crow1992RepairStrategy(attempt: Int): String {
    val ladder = crow198RepairStrategies()
    val idx = ((attempt - 1).coerceAtLeast(0)) % ladder.size
    return ladder[idx]
}

/** Keep repairing while the build has not literally succeeded
 *  and آرام has not latched stop — at any attempt count.
 *  Pure. */
fun crow1992ShouldKeepRepairing(conclusion: String,
        stopLatched: Boolean): Boolean =
    conclusion != "success" && !stopLatched

fun crow1992PromptNote(): String =
    "\nقاعدة 1.99.2 الملزمة من آرام: إصلاح بناء التطبيق " +
    "المولّد لا يتوقف بعد أي عدد محاولات — لا بعد 2 ولا 8 " +
    "ولا 12 ولا غيرها. يستمر متصاعداً بنفس المستودع: رقعة " +
    "من سجل CI الجديد، قوالب مثبتة، مساحة غنية، إعادة " +
    "تشغيل المهام الفاشلة، ثم يدور السلّم من جديد حتى " +
    "ينجح البناء حرفياً ويسلّم APK. الخروج الوحيد نجاح " +
    "مثبت أو أمر توقف صريح من آرام.\n"
