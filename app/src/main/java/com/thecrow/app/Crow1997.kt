package com.thecrow.app

// 1.99.7 (آرام live screenshot): «اجعل الازرار تظهر هنا» —
// live-window control buttons sat ABOVE the window and were
// clipped/hidden behind the pinned bar. They now render
// INSIDE the top of the window on a visible pill, full size,
// never clipped.
const val CROW1997_BATCH = true
const val CROW1997_BUTTONS_INSIDE_TOP = true
const val CROW1997_BUTTON_SIZE_DP = 28
const val CROW1997_BUTTON_ICON_DP = 15
const val CROW1997_BUTTONS_TOP_PADDING_DP = 6
const val CROW1997_BUTTONS_END_PADDING_DP = 8

// 1.99.14 (آرام): «صغرهن شوية وخليهن أعلى المنتصف» —
// smaller pill, top-centre of the live window.
const val CROW19914_BUTTONS_TOP_CENTER = true
fun crow1997ButtonsVisible(insideTop: Boolean,
        sizeDp: Int, iconDp: Int): Boolean =
    insideTop && sizeDp in 26..30 && iconDp in 14..16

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

// 1.99.10 (آرام): Linux screen + Using Linux while writing
// files/code; web page loading fixed; DeepSeek consult at
// the fifth failed build is a FIXED condition, no exception.
const val CROW19910_BATCH = true

/** Writing files/code = Linux terminal surface, always. Pure. */
fun crow19910IsWritingTool(name: String): Boolean {
    val n = name.lowercase()
    return n in setOf("create_file", "file_write",
        "computer_write", "computer_edit", "local_write",
        "external_write", "github_create_or_update_file",
        "github_put_file", "build_android_app",
        "build_from_archive", "run_code", "run_python",
        "crow_code", "analyze_code", "analyze_file") ||
        n.contains("write_file") || n.contains("edit_file")
}

/** Normalise a web address so pages actually load. Pure. */
fun crow19910NormalizeUrl(raw: String): String {
    var u = raw.trim().replace(" ", "%20")
    if (u.isBlank()) return u
    if (u.startsWith("//")) u = "https:" + u
    else if (!u.contains("://") &&
        !u.startsWith("about:") && !u.startsWith("data:"))
        u = "https://" + u
    return u
}

/** One automatic retry for a main-frame load failure. Pure. */
fun crow19910ShouldRetryLoad(errorCode: Int,
        alreadyRetried: Boolean): Boolean =
    !alreadyRetried && errorCode in setOf(-2, -6, -7, -8,
        -11, -14, -15, -16)

/** Fixed condition: seed failed-repair count from the ledger
 *  so a resume/fallback can never reset below the fifth. Pure. */
fun crow19910SeedFailedRepairs(ledger: String,
        repo: String): Int {
    var max = 0
    ledger.lines().forEach { line ->
        try {
            val o = org.json.JSONObject(line)
            if (o.optString("repo") == repo)
                max = maxOf(max, o.optInt("failedRepairs"))
        } catch (e: Throwable) { }
    }
    return max
}
