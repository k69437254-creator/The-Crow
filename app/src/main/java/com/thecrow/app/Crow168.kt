package com.thecrow.app

/**
 * 1.68 — Aram's seven edits:
 * 1. Send button STATIC (no pulsing motion).
 * 2. Desktop professional/luxurious, smaller app icons in a
 *    frosted blood-glass sidebar (CrowDesktop).
 * 3. App name "Crow Agent" (manifest label).
 * 4. His black-crow-on-red picture as the launcher icon
 *    (vector silhouette on blood red, adaptive icon).
 * 5. Long-press on a message = one full second (1000ms).
 * 6. Images/videos full-screen stage like his reference,
 *    keeping our save/share/close functions (Crow168Ui).
 * 7. In-chat images a little smaller (184dp thumb).
 */

const val CROW168_APP_NAME = "Crow Agent"
const val CROW168_LONG_PRESS_MS = 1000L
const val CROW168_SEND_BUTTON_ANIMATED = false
const val CROW168_DESKTOP_TILE_DP = 40
const val CROW168_DESKTOP_GRID_TILE_DP = 46
const val CROW168_IMAGE_THUMB_MAX_DP = 184

/** 1.69 additions: send hidden until typing; luxury composer. */
fun crow169ShowSend(input: String, hasAttachment: Boolean,
                   busy: Boolean): Boolean =
    input.isNotBlank() || hasAttachment || busy

/** 1.70: every occurrence range of the current user's name. */
fun crow169NameRanges(text: String, userName: String): List<IntRange> {
    val name = userName.trim()
    if (name.length < 2 || text.isEmpty()) return emptyList()
    val out = mutableListOf<IntRange>()
    var i = text.indexOf(name)
    while (i >= 0) {
        out += i until i + name.length
        i = text.indexOf(name, i + name.length)
    }
    return out
}
