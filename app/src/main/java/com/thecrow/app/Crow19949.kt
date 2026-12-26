package com.thecrow.app

// 1.99.49 (آرام live 07:22): he asked «راسلت راعيك؟»
// and the crow denied it; then he wrote «راعي الغراب»
// and a new work plan opened. Roots: the consult ledger
// existed but no deterministic path answered from it,
// and a bare guardian mention fell into app-order/plan
// routing from recent build context. Fix: a question
// about messaging the guardian is answered from the
// real consult ledger/chat, and mentioning «راعي
// الغراب» is talk — never execution, never a plan.

const val CROW19949_BATCH = true

private fun crow19949Norm(text: String): String =
    crow162Normalize(text)

fun crow19949MentionsGuardian(text: String): Boolean {
    val t = crow19949Norm(text)
    return listOf("راعي الغراب", "راعيك", "الراعي",
        "crow guardian", "قوه الغراب", "قوة الغراب")
        .any { t.contains(crow19949Norm(it)) }
}

/** Explicit app creation mentioning the guardian is
 *  still an app order, never hijacked as talk. Pure. */
fun crow19949ExplicitAppCreation(text: String): Boolean {
    val t = crow19949Norm(text)
    val verb = listOf("ابني", "اصنع", "صنع", "سوي",
        "انشئ", "صمم", "برمج", "create", "build", "make")
        .any { t.contains(crow19949Norm(it)) }
    val noun = listOf("تطبيق", "برنامج", "مشروع", "app")
        .any { t.contains(crow19949Norm(it)) }
    return verb && noun
}

/** «راسلت راعيك؟» — a question about the consult. Pure. */
fun crow19949IsGuardianQuestion(text: String): Boolean {
    if (!crow19949MentionsGuardian(text)) return false
    if (crow19949ExplicitAppCreation(text)) return false
    val t = crow19949Norm(text)
    return listOf("راسلت", "راسلته", "استشرت", "كلمت",
        "حچيت", "حكيت", "سولفت", "دزيت", "ارسلت",
        "أرسلت", "جاوبك", "رد عليك", "شنو قال",
        "شقال", "هل ", "؟", "?")
        .any { t.contains(crow19949Norm(it)) }
}

/** Bare «راعي الغراب» mention: talk, no plan. An
 *  explicit order to message him is not hijacked. Pure. */
fun crow19949IsGuardianMention(text: String): Boolean {
    if (!crow19949MentionsGuardian(text) ||
            crow19949ExplicitAppCreation(text)) return false
    val t = crow19949Norm(text)
    val order = listOf("راسله", "راسل راعي", "دز لراعي",
        "استشر راعي", "كلم راعي", "message the guardian",
        "consult the guardian")
        .any { t.contains(crow19949Norm(it)) }
    return !order || crow19949IsGuardianQuestion(text)
}

/** Answer from the REAL consult ledger + chat — never
 *  denial or claim without its evidence. */
fun crow19949GuardianAnswer(store: CrowStore): String {
    val messages = crow19915LoadMessages(store, 200)
    val guardianReplies = messages.count {
        it.role == "guardian" }
    val crowSent = messages.count { it.role == "crow" }
    val summary = crow19915ConsultSummary(store)
    return when {
        guardianReplies > 0 ->
            "إي، راسلت راعي الغراب فعلاً ورد عليّ " +
                "$guardianReplies مرة، ومحادثتنا الحقيقية " +
                "مسجلة وتشوفها من تضغط Crow Guardian. " +
                summary
        crowSent > 0 ->
            "إي، دزيت لراعي الغراب $crowSent رسالة " +
                "حقيقية مسجلة، بس بعد ما وصلني رد منه. " +
                summary
        else ->
            "لا، بعد ما راسلت راعي الغراب — سجل " +
                "الاستشارة الحقيقي فارغ، وما أدّعي " +
                "مراسلة ما صارت. يراسله النظام وحده " +
                "من يعجز إصلاح البناء من المحاولة الثانية."
    }
}

fun crow19949PromptNote(): String =
    "\nقاعدة 1.99.49 الملزمة من آرام: سؤال عن مراسلة " +
    "راعي الغراب يُجاب من سجل الاستشارة الحقيقي، لا " +
    "إنكار ولا ادعاء بلا سجل. وذكر «راعي الغراب» كلام " +
    "لا تنفيذ ولا خطة عمل. مدمج حتمياً.\n"
