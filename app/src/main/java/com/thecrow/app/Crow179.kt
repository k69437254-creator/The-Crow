package com.thecrow.app

/**
 * 1.79 (آرام's batch): the screen was moving — make it static.
 * The capabilities list was moving too — make it static, and its
 * title becomes «نظام الغراب». Every autonomous decorative motion
 * (travelling sheens, pulsing rings, breathing scales, drifting
 * sparks/embers/fog, swinging gauge needle, falling typing drops,
 * staggered entrances) is frozen at one fixed luxurious frame on
 * every surface: main screen, capabilities list, settings, desktop
 * and computer apps. Nothing the user drives changed: press
 * effects, scrolling, opening/closing, live work content and all
 * functions stay exactly as they were.
 */

/** Capabilities / system list title, exactly as آرام named it. */
const val CROW179_CAPS_TITLE = CROW180_CAPS_TITLE

/** One fixed frame for every formerly travelling sheen/glow. */
const val CROW179_STATIC_PHASE = 0.35f

/** Decorative motion is off: screens are static. */
const val CROW179_DECORATIVE_MOTION = false

/** Entrance delay is zero: rows/tiles appear already in place. */
fun crow179EntranceDelayMs(index: Int): Long = 0L
