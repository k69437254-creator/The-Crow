package com.thecrow.app

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Color

/**
 * 1.72 — Aram's thirteen edits, general class each:
 * 1. Crow's in-app picture is the launcher icon itself (black crow
 *    silhouette on blood red) in every place it appears.
 * 2. Several images can be sent at once and render in chat as one
 *    Muse-style grouped gallery (grid, tap opens full screen).
 * 3. The composer bar's red line travels around its frame.
 * 4. Long-press a little shorter than one second: 850ms.
 * 5-9, 11-13. Desktop chrome cleaned: no «كمبيوتر الغراب» speech,
 *    no top date/time, no «أصلي»/«ويب» under icons, no side app
 *    rail, no app search, English app names, professional icons,
 *    tidy 4-column grid, Settings lives inside the apps grid.
 * 10. Entering the desktop while Crow is REALLY working on a task
 *    opens on that task's full screen at 75% height; the bottom
 *    bar always stays visible, luxurious.
 */

const val CROW172_LONG_PRESS_MS = 850L
const val CROW172_WINDOW_HEIGHT_FRACTION = 0.75f
const val CROW172_MAX_IMAGES = 10
const val CROW172_DESKTOP_SIDE_RAIL = false
const val CROW172_DESKTOP_TOP_CLOCK = false
const val CROW172_APPS_SEARCH = false
const val CROW172_SETTINGS_IN_APPS = true

/** Settings as a real desktop app in the grid (not a taskbar gear). */
val CROW172_SETTINGS_APP = DesktopApp(
    "settings", "Settings", Icons.Filled.Settings,
    Color(0xFFE85D5D))

/** The desktop catalog: every real app once, English names,
 *  Settings inside the apps, no duplicates. Pure. */
fun crow172Catalog(base: List<DesktopApp>): List<DesktopApp> =
    (base + CROW172_SETTINGS_APP).distinctBy { it.id }

/** Which surface the desktop opens on when entered: Crow's actual
 *  running task screen only while he is really working on it,
 *  otherwise the bare desktop. Pure. */
fun crow172EntrySurface(working: Boolean,
                        activeSurface: String): String =
    if (working && activeSurface.isNotBlank()) activeSurface else ""

/** Gallery layout for grouped images, Muse-style: one wide,
 *  two side by side, three = one wide + two, four+ = 2x2 grid
 *  (extra shown as +N on the last tile). Pure. */
fun crow172GalleryColumns(count: Int): Int = when {
    count <= 1 -> 1
    else -> 2
}

fun crow172GalleryShown(count: Int): Int =
    count.coerceIn(0, 4)

fun crow172GalleryOverflow(count: Int): Int =
    (count - 4).coerceAtLeast(0)

/** All files of a message: grouped attachments first, then the
 *  single legacy file, de-duplicated. Pure. */
fun crow172MessageFiles(m: Msg): List<String> =
    (m.files + listOf(m.file)).filter { it.isNotBlank() }.distinct()

fun crow172MessageMimes(m: Msg): List<String> {
    val files = crow172MessageFiles(m)
    return files.indices.map { i ->
        m.mimes.getOrNull(i)?.takeIf { it.isNotBlank() }
            ?: if (files[i] == m.file) m.mime else "image/jpeg"
    }
}
