package com.thecrow.app

// 1.99 (آرام live screenshots, six items):
//  1) Pinned bar said «أنجزت 4 من 5 — المتبقي: 5»: the 5 was
//     the remaining STAGE NUMBER, read as a count of five.
//     Remaining wording now names count + stage numbers.
//  2) Tapping a Using badge opens the exact screen Crow is
//     working on now; tapping it again hides it from the chat
//     WITHOUT closing it for good (work/session keep running).
//  3) Same toggle for every Using badge (Computer/Linux/VPN/Tor).
//  4) Capability tiles scattered mixed Arabic/Latin («ورفع
//     GitHub برمجة و»): labels are bidi-isolated so each Latin
//     run stays in place and the Arabic reads in order.
//  5) Live browser row showed a stale Spotify URL while Crow
//     worked on a GitHub project: while busy on another
//     surface it shows his real current step, never a stale page.
//  6) «توقفت لحظة وسط مهمتك فاستأنفتها» appeared as a visible
//     bubble: internal resume stays hidden, and an active job
//     is never cancelled just for slow progress — he stays
//     working permanently (force-stop/aggressive battery are
//     the honest limit).

const val CROW199_BATCH = true

/** Remaining stages, unambiguous: count first, then the stage
 *  numbers themselves. Pure. */
fun crow199RemainingText(left: List<Int>): String = when {
    left.isEmpty() -> "اكتملت جميع المراحل ✓"
    left.size == 1 -> "بقيت مرحلة واحدة: ${left[0]}"
    left.size == 2 ->
        "بقيت مرحلتان: ${left.joinToString("، ")}"
    else -> "المراحل المتبقية (${left.size}): " +
        left.joinToString("، ")
}

/** Which screen a Using badge opens: the exact surface Crow is
 *  on now for Computer, the badge's own app otherwise. Pure. */
fun crow199BadgeApp(label: String, activeSurface: String,
                    popupApp: String, desktopApp: String): String {
    val t = label.lowercase()
    return when {
        t.contains("tor") -> "tor"
        t.contains("vpn") || t.contains("دولة") -> "vpn"
        t.contains("لينكس") || t.contains("linux") -> "terminal"
        // Using Computer: exactly the page/screen he is on now.
        activeSurface.isNotBlank() -> activeSurface
        popupApp.isNotBlank() -> popupApp
        desktopApp.isNotBlank() -> desktopApp
        else -> "browser"
    }
}

/** Badge tap decision: open that screen, or hide it (not close
 *  for good) when it is already showing. Pure. */
fun crow199BadgeToggle(showing: Boolean, showingApp: String,
                       badgeApp: String): String =
    if (showing && showingApp == badgeApp) "hide" else "show"

/** Bidi-isolate Latin/digit runs inside Arabic labels so tile
 *  text never scatters («برمجة ورفع GitHub» stays in order).
 *  Pure. */
fun crow199BidiLabel(label: String): String =
    label.replace(Regex("[A-Za-z][A-Za-z0-9._+\\-]*" +
        "(?: [A-Za-z][A-Za-z0-9._+\\-]*)*|\\d+[A-Za-z]")) {
        "\u2066" + it.value + "\u2069" }

/** Live-browser row detail: while Crow is busy on a surface
 *  other than the browser, his real current step — never a
 *  stale page (Spotify) from earlier. Pure. */
fun crow199LiveBrowserDetail(busy: Boolean, activeSurface: String,
                             liveLabel: String,
                             currentTitle: String,
                             browserUrl: String): String = when {
    busy && activeSurface != "browser" -> {
        val step = liveLabel.ifBlank { currentTitle }
            .ifBlank { "ينفّذ مهمتك الآن" }
        "يعمل الآن: $step"
    }
    browserUrl.isNotBlank() -> browserUrl
    else -> "جاهز — يفتح المواقع ويضغط ويسجّل دخوله بنفسه"
}

/** Internal resume narration must never reach the chat as a
 *  visible bubble. Pure. */
fun crow199IsHiddenResume(text: String): Boolean {
    val t = text.trim()
    return t.startsWith("توقفت لحظة وسط مهمتك") ||
        t.startsWith("رجعت الشبكة يا آرام، فاستأنفت") ||
        t.startsWith("رجع الاتصال/فتحت التطبيق، فاستأنفت") ||
        t.startsWith("مهمتك ما زالت مفتوحة عندي")
}

fun crow199PromptNote(): String =
    "\nقاعدة 1.99 الملزمة من آرام: شريط الخطة المثبت يقول " +
    "المراحل المتبقية بعددها وأرقامها بلا لبس. ضغط شارة " +
    "Using Computer أو أي Using آخر يفتح شاشة الصفحة التي " +
    "تعمل بها حالياً تحديداً، وضغطها ثانية يخفيها من " +
    "المحادثة دون إغلاقها نهائياً. كلام بلاطات القدرات " +
    "مفهوم غير مبعثر. المتصفح الحي والكمبيوتر يعرضان " +
    "خطواتك الحقيقية الحالية لا صفحة قديمة. تبقى شغالاً " +
    "بشكل دائم دون توقف وسط المهمة، والاستئناف الداخلي " +
    "مخفي لا فقاعة ظاهرة (الإغلاق القسري وتقييد البطارية " +
    "العدواني حد صادق).\n"
