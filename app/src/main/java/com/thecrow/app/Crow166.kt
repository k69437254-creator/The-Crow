package com.thecrow.app

/**
 * 1.66 — آرام's two additions during the 1.65 execution:
 *
 * 1. A sent image is SMALL inside the chat (a thumbnail bubble,
 *    not near-full-screen as in his screenshot) and natural
 *    full-size when opened (the existing fit viewer).
 * 2. Any image/video/file he sends goes EMPTY — no automatic
 *    words he did not write («حلّل هذا المرفق» was invented by
 *    the app). The only caption is exactly what he typed; the
 *    attachment is still analysed internally as before.
 */

/** In-chat image thumbnail width cap (dp): small, WhatsApp-like. */
const val CROW166_IMAGE_THUMB_MAX_DP = 184

/** Bubble width cap for an image message (thumb + padding). */
const val CROW166_IMAGE_BUBBLE_MAX_DP = 196

/** Thumbnail aspect kept readable for very tall/wide images. */
fun crow166ThumbAspect(width: Int, height: Int): Float =
    (width.toFloat() / maxOf(1, height)).coerceIn(0.55f, 1.9f)

/**
 * The visible caption of a sent attachment: exactly what آرام
 * typed, nothing invented. Blank stays blank for image, video
 * and file alike. Pure.
 */
fun crow166AttachmentCaption(typedText: String): String =
    typedText.trim()
