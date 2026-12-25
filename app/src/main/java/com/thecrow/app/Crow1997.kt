package com.thecrow.app

// 1.99.7 (آرام live screenshot): «اجعل الازرار تظهر هنا» —
// live-window control buttons sat ABOVE the window and were
// clipped/hidden behind the pinned bar. They now render
// INSIDE the top of the window on a visible pill, full size,
// never clipped.
const val CROW1997_BATCH = true
const val CROW1997_BUTTONS_INSIDE_TOP = true
const val CROW1997_BUTTON_SIZE_DP = 34
const val CROW1997_BUTTON_ICON_DP = 18
const val CROW1997_BUTTONS_TOP_PADDING_DP = 6
const val CROW1997_BUTTONS_END_PADDING_DP = 8

fun crow1997ButtonsVisible(insideTop: Boolean,
        sizeDp: Int, iconDp: Int): Boolean =
    insideTop && sizeDp >= 32 && iconDp >= 16

// 1.99.8 (آرام): live window higher, adjacent to the pinned
// bar, with a clear professional gap — not a small one.
const val CROW1998_WINDOW_TOP_GAP_DP = 16
fun crow1998GapProfessional(gapDp: Int): Boolean =
    gapDp in 12..24

// 1.99.9 (آرام): «سابقا كان الغراب يرسل رسائل ما اكمله في
// البناء تماما كما الصورة الثانية لكن حالياً لا يرسل» —
// build progress messages stopped because the long build
// tool emits nothing until its round ends. Real completed
// build steps now emit «تقدّم الشغل» at once, evidence only.
object Crow1999Progress {
    @Volatile var listener: ((String) -> Unit)? = null
    fun emit(line: String) {
        val clean = redactSecrets(line).trim()
        if (clean.isNotBlank()) listener?.invoke(clean)
    }
}
fun crow1999ProgressMessage(line: String): String =
    "✅ تقدّم الشغل يا آرام:\n" + line.trim()
fun crow1999ProgressIsNew(line: String,
        previous: List<String>): Boolean =
    previous.none { it.contains(line.trim()) }
