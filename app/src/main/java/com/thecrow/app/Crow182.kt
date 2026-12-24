package com.thecrow.app

/**
 * 1.82 (آرام's screenshot + addition during execution):
 *
 * 1. «شاشة لينكس يجب ان تكون مكتملة في المستطيل وليس بهذه
 *    الحلقات المتداخلة» — the live Linux/terminal screen fills
 *    its rectangle completely, with no nested rings around it:
 *    no popup padding ring, no luxurious app frame, no clipped
 *    terminal card and no inner output box. General principle:
 *    every live surface in the chat popup fills the rectangle
 *    edge to edge the same way. The full «حاسوبي» desktop keeps
 *    its framed luxurious windows exactly as they were.
 *
 * 2. «ارجع تأثيره المتحرك القديم لانه ثابت حاليا» — the composer
 *    bar gets its old moving effect back: the red line travels
 *    around the bar's frame with the same transparency and
 *    contrast as 1.72. This supersedes the 1.79 freeze for this
 *    bar alone; every other screen stays static.
 *
 * 3. «اجعل حاسوبي والاعدادات بالانجليزي» — the two header bars
 *    read «My Computer» and «Settings» in English.
 *
 * Appearance only: every function, value, datum, key and
 * conversation stays exactly as it was.
 */

/** Live surfaces fill the popup rectangle: zero padding ring. */
fun crow182LiveSurfacePaddingDp(appId: String): Int = 0

/** No app frame wraps a live surface inside the rectangle. */
fun crow182LiveSurfaceUsesAppFrame(appId: String): Boolean = false

/** The live terminal has no nested frames inside the rectangle. */
const val CROW182_TERMINAL_NESTED_FRAMES = 0

/** The composer bar's red line travels around its frame again. */
const val CROW182_COMPOSER_MOTION = true

/** One full travel of the composer's red line around the frame. */
const val CROW182_COMPOSER_SWEEP_MS = 3200

/** Every other decorative motion stays frozen as in 1.79. */
const val CROW182_OTHER_DECORATIVE_MOTION = CROW179_DECORATIVE_MOTION

/** Header bar labels in English, as آرام asked. */
const val CROW182_COMPUTER_BAR = "My Computer"
const val CROW182_SETTINGS_BAR = "Settings"
