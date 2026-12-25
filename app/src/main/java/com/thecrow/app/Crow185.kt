package com.thecrow.app

/**
 * 1.85 (آرام's batch, four items):
 * 1+3) «الكتابة هنا يجب ان تظهر بالعربية بنفس التصميم لكن
 * بدون النقاط» + «يجب ان يظهر النص عربيا مع تأثير بصري
 * فخم دامي بدون نقاط» — the status word in the bubble and
 * the header is Arabic again, same design, NO dots,
 * superseding the 1.84 English+dotting rule, with the
 * luxurious bloody effect (travelling shimmer, glow,
 * breathing, falling drops) kept.
 * 2) «يجب ان يظهر هنا يستعمل لينكس / يستعمل تور / يستعمل
 * vpn لكن بالانجليزي وبقالب فخم صغير وجميل متناسق مع
 * الغراب» — the using-Linux/Tor/VPN badge in English in a
 * small luxurious crow-consistent mould.
 * 4) «اجعل للماوس تأثير بصري فخم ودامي أثناء تحركه
 * (يتلاشى)» — the mouse leaves a luxurious bloody trail
 * that fades away as it moves.
 */

/** Status word: Arabic, no dots (pure, testable). */
fun crow185ArabicStatus(text: String): String =
    crow177StatusWordArabic(text)

/** Badge label in English (pure, testable). */
fun crow185EnglishBadge(label: String): String {
    val t = label.trim()
    return when {
        t.contains("لينكس") -> "Using Linux"
        t.contains("كمبيوتر") -> "Using Computer"
        t.contains("Tor") && t.contains("يفعّل") ->
            "Activating Tor"
        t.contains("Tor") -> "Using Tor"
        t.contains("VPN") && t.contains("يفعّل") ->
            "Activating VPN"
        t.contains("VPN") -> {
            val country = t.substringAfter("—", "").trim()
            if (country.isBlank()) "Using VPN"
            else "Using VPN — $country"
        }
        else -> t
    }
}

/** Mouse trail: how many fading blood drops trail behind. */
const val CROW185_TRAIL_DROPS = 18

/** Trail life: a drop fades out over this long. */
const val CROW185_TRAIL_MS = 650L

/** Trail alpha by age fraction 0..1: bright then vanishing. */
fun crow185TrailAlpha(ageFraction: Float): Float {
    val a = ageFraction.coerceIn(0f, 1f)
    return (1f - a) * (1f - a) * 0.85f
}

/** Trail drop radius (dp) shrinks as it fades. */
fun crow185TrailRadiusDp(ageFraction: Float): Float =
    7f - ageFraction.coerceIn(0f, 1f) * 5f
