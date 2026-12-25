package com.thecrow.app

// 1.99.17 (آرام): «من المحاولة 2 فما فوق يعني كل ما يفشل
// يرجع يراسل، المحاولة 10 يراسل ديب سيك». Crow Power is
// messaged at failed repair attempt 2 and again on EVERY
// later failure with the new diagnosis; DeepSeek joins at
// attempt 10 (superseding the old fifth-repair condition) and
// on every later failure too. At 10+ BOTH are messaged —
// neither is skipped because the other yielded a patch.

const val CROW19917_BATCH = true

/** Who gets messaged for this failed repair, in order. Pure. */
fun crow19917ConsultPlan(failedRepairs: Int,
        conclusion: String, stopLatched: Boolean): List<String> {
    val plan = mutableListOf<String>()
    if (crow19915ShouldConsultGuardian(failedRepairs,
            conclusion, stopLatched)) plan.add("guardian")
    if (crow1993ShouldConsultDeepSeek(failedRepairs,
            conclusion, stopLatched)) plan.add("deepseek")
    return plan
}

fun crow19917PromptNote(): String =
    "\nقاعدة 1.99.17 الملزمة من آرام (تحدّث ما قبلها): " +
    "تراسل قوة الغراب عند فشل محاولة الإصلاح رقم 2 وكل " +
    "ما يفشل بعدها ترجع تراسلها من جديد بالتشخيص الجديد، " +
    "وعند المحاولة 10 تراسل DeepSeek أيضاً وكل فشل لاحق. " +
    "هذا مدمج حتمياً في حلقة الإصلاح ومحادثاته مسجلة " +
    "وظاهرة؛ لا تدّعِ مراسلة أيٍّ منهما دون سجلها.\n"
