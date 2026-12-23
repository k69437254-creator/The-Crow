package com.thecrow.app

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crow's real desktop: the crow-on-branch wallpaper from Aram's picture,
 * a live top bar (date/time, real VPN/Tor state), desktop icons and a
 * dock. Every app is a real working window — Files manages his actual
 * computer/memory/skills, Browser/Tor/Gmail share the one live WebView
 * with persistent sessions, VPN/Tor activate from their apps, Phone
 * dials his real number, Trash holds deleted files, and tools Crow
 * downloads appear as desktop apps from tools/registry.json.
 * No decorative fake app: anything shown does its real job or says why.
 */
object CrowDesktopState {
    val openApp = mutableStateOf("")
    val showNonce = mutableStateOf(0)
    fun show(app: String) { openApp.value = app; showNonce.value++ }
}

data class DesktopApp(val id: String, val label: String, val icon: ImageVector,
                      val tint: Color)

val DESKTOP_APPS = listOf(
    DesktopApp("home", "Home", Icons.Filled.Home, Color(0xFFD8DCE6)),
    DesktopApp("files", "File Manager", Icons.Filled.Folder, Color(0xFFB9C4D6)),
    DesktopApp("browser", "Web Browser", Icons.Filled.Public, Color(0xFFFF8A3C)),
    DesktopApp("tor", "Tor Browser", Icons.Filled.Radar, Color(0xFFB388E0)),
    DesktopApp("vpn", "VPN Client", Icons.Filled.Shield, Color(0xFF9BE7C4)),
    DesktopApp("gmail", "Gmail", Icons.Filled.Mail, Color(0xFFE85D5D)),
    DesktopApp("github", "GitHub", Icons.Filled.Code, Color(0xFFD8DCE6)),
    DesktopApp("mcp", "MCP", Icons.Filled.Hub, Color(0xFF7CE7D4)),
    DesktopApp("phone", "Phone", Icons.Filled.Phone, Color(0xFF5DB9E8)),
    DesktopApp("trash", "Trash", Icons.Filled.Delete, Color(0xFFB9C4D6)),
    // 1.29 social apps: real working windows, brand-coloured local icons
    // (drawn locally, no copied protected assets), persistent sessions.
    DesktopApp("telegram", "Telegram", Icons.Filled.Send, Color(0xFF2AABEE)),
    DesktopApp("instagram", "Instagram", Icons.Filled.PhotoCamera, Color(0xFFE1306C)),
    DesktopApp("facebook", "Facebook", Icons.Filled.Facebook, Color(0xFF1877F2)),
    DesktopApp("youtube", "YouTube", Icons.Filled.PlayArrow, Color(0xFFFF0033))
)

/** Built-in social desktop apps -> their real web app (session persists). */
val SOCIAL_DESKTOP_URLS = mapOf(
    "telegram" to "https://web.telegram.org/k/",
    "instagram" to "https://www.instagram.com/",
    "facebook" to "https://www.facebook.com/",
    "youtube" to "https://www.youtube.com/"
)

fun desktopClock(now: Long): String =
    SimpleDateFormat("EEE MMM d, h:mm:ss a", Locale.US).format(Date(now))

/** Verification codes + confirm links found in a Gmail page text. */
fun extractMailCodes(text: String): List<String> =
    Regex("\\b\\d{4,8}\\b").findAll(text).map { it.value }
        .distinct().take(6).toList()

fun extractMailLinks(text: String): List<String> =
    Regex("https?://[^\\s<>\"'()\\[\\]]+").findAll(text)
        .map { it.value.trimEnd('.', '،', ')', ']') }
        .distinct().take(6).toList()

/* ---- 1.34 premium desktop chrome (visual only) --------------------
 * Glass gradients, hairline borders and soft shadows drawn locally —
 * no copied assets. Every click target and navigation path below is
 * exactly the one that existed before; only the surfaces changed. */

/** Frosted-glass fill for the top bar, dock and pills. */
private fun glassBrush(): Brush = Brush.verticalGradient(listOf(
    Color.White.copy(alpha = 0.14f),
    Color(0xFF14141F).copy(alpha = 0.72f),
    Color.Black.copy(alpha = 0.78f)))

/** Raised card fill inside app windows (replaces flat Panel2). */
private fun cardBrush(): Brush = Brush.verticalGradient(listOf(
    Color(0xFF242435), Color(0xFF16161F)))

/** Hairline edge that catches light at the top and fades downward. */
private fun glassEdge(): Brush = Brush.verticalGradient(listOf(
    Color.White.copy(alpha = 0.42f),
    Color.White.copy(alpha = 0.10f),
    Color.Black.copy(alpha = 0.35f)))

/** Luxurious app tile: tinted diagonal gradient, top gloss, lit edge. */
@Composable
private fun AppTile(d: DesktopApp, tile: Dp, glyph: Dp) {
    val shape = RoundedCornerShape(tile * 0.30f)
    Box(Modifier.size(tile)
        .shadow(10.dp, shape, clip = false)
        .clip(shape)
        .background(Brush.linearGradient(listOf(
            d.tint.copy(alpha = 0.98f),
            d.tint.copy(alpha = 0.52f),
            Color(0xFF0A0A12).copy(alpha = 0.92f))))
        .border(1.dp, Brush.linearGradient(listOf(
            Color.White.copy(alpha = 0.65f),
            d.tint.copy(alpha = 0.75f),
            Color.Black.copy(alpha = 0.45f))), shape),
        contentAlignment = Alignment.Center) {
        // Gloss sheen across the upper half, under the glyph.
        Box(Modifier.align(Alignment.TopCenter)
            .fillMaxWidth().fillMaxHeight(0.52f)
            .background(Brush.verticalGradient(listOf(
                Color.White.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.02f)))))
        Icon(d.icon, d.label, tint = Color.White,
            modifier = Modifier.size(glyph)
                .shadow(3.dp, CircleShape, clip = false))
    }
}

/** Small frosted pill used in the top bar (Activities, clock, VPN…). */
@Composable
private fun TopBarPill(text: String, color: Color, bold: Boolean = false,
                       modifier: Modifier = Modifier,
                       onClick: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(999.dp)
    Box(modifier.clip(shape).background(glassBrush())
        .border(1.dp, glassEdge(), shape)
        .then(if (onClick != null)
            Modifier.clickable { onClick() } else Modifier)
        .padding(horizontal = 9.dp, vertical = 4.dp)) {
        Text(text, color = color, fontSize = 11.5.sp, maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
    }
}

/** Window traffic-light dot with a gloss highlight. */
@Composable
private fun WindowDot(color: Color, onClick: () -> Unit) {
    Box(Modifier.size(13.dp).shadow(4.dp, CircleShape, clip = false)
        .clip(CircleShape)
        .background(Brush.radialGradient(listOf(
            Color.White.copy(alpha = 0.75f), color,
            color.copy(alpha = 0.72f))))
        .border(0.5.dp, Color.Black.copy(alpha = 0.35f), CircleShape)
        .clickable { onClick() })
}

@Composable
fun CrowDesktopScreen(store: CrowStore, back: () -> Unit,
                      openSettings: () -> Unit = {},
                      userDriven: Boolean = false,
                      popupOnly: Boolean = false) {
    // 1.31 «حاسوبي» full screen: Aram drives the apps himself and
    // signs in himself — touch is his by default there. In the chat
    // popup Crow drives while working; «التحكم» hands touch over.
    LaunchedEffect(userDriven) {
        if (userDriven) CrowBrowser.userControl.value = true
    }
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    // فتح الكمبيوتر يفتح على سطح المكتب الحقيقي نفسه (خلفية الغراب
    // والأيقونات والدوك) لا على آخر تطبيق/صفحة بيضاء؛ تطبيق محدد فقط
    // حين يُطلب صراحة عبر show().
    var app by remember { mutableStateOf("") }
    // 1.34: keep the closing window's app composed through its exit
    // animation instead of flashing the desktop/blank content.
    var lastApp by remember { mutableStateOf("") }
    LaunchedEffect(app) { if (app.isNotBlank()) lastApp = app }
    LaunchedEffect(CrowDesktopState.showNonce.value) {
        if (CrowDesktopState.showNonce.value > 0)
            app = CrowDesktopState.openApp.value
    }
    fun open(id: String) { app = id; CrowDesktopState.openApp.value = id }
    // متابعة حية: يستعمل التيرمنال تظهر شاشة لينكس، يتصفح تظهر
    // شاشة الويب — فقط إن كان آرام على سطح المكتب/التيرمنال/المتصفح،
    // لا خطف من تطبيق آخر يستعمله بنفسه.
    LaunchedEffect(LiveWork.activeSurface.value, LiveWork.working.value) {
        // 1.43: the live window auto-switches with Crow's actual
        // work — terminal shows Linux, conversation/browser shows
        // that page, files/GitHub/Gmail/YouTube their own screen.
        // In «حاسوبي» never hijack an app Aram himself is using.
        val surface = LiveWork.activeSurface.value
        if (LiveWork.working.value && surface.isNotBlank() &&
            (popupOnly || app in listOf("", "terminal", "browser")) &&
            app != surface) open(surface)
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1000) }
    }
    val wallpaper = remember {
        try {
            val b64 = ctx.assets.open("crow_desktop.b64")
                .bufferedReader().readText().replace("\n", "").trim()
            val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Throwable) { null }
    }
    // Downloaded/installed tools appear as real desktop apps.
    val toolApps = remember(app) {
        try {
            val reg = File(store.computer, "tools/registry.json")
            if (!reg.exists()) emptyList()
            else {
                val arr = JSONArray(reg.readText())
                (0 until arr.length()).map {
                    arr.getJSONObject(it).optString("name")
                }.filter { it.isNotBlank() }.distinct().take(6)
            }
        } catch (e: Throwable) { emptyList() }
    }
    // تطبيقات ويب ثبّتها الغراب بطلب آرام (Telegram Web وغيرها).
    val webApps = remember(app) {
        try {
            val reg = File(store.computer, "desktop-web-apps.json")
            if (!reg.exists()) emptyList()
            else {
                val arr = JSONArray(reg.readText())
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    o.optString("id") to o.optString("label")
                }.filter { it.first.isNotBlank() && it.second.isNotBlank() }
            }
        } catch (e: Throwable) { emptyList() }
    }
    // 1.32 (Aram screenshot): the chat popup contains ONLY the screen
    // currently open on Crow's computer — the browser/app he is in,
    // filling the popup. No wallpaper, top bar, icons, dock, or inner
    // window frame behind/around it. «حاسوبي» keeps the full desktop.
    if (popupOnly) {
        val currentApp = popupCurrentApp(app, CrowDesktopState.openApp.value)
        val fullBleed = currentApp in listOf("browser", "youtube", "tor") ||
            currentApp in SOCIAL_DESKTOP_URLS ||
            currentApp.startsWith("web:")
        Box(Modifier.fillMaxSize().clipToBounds()
            .background(Brush.verticalGradient(listOf(
                Color(0xFF191924), Color(0xFF0D0D14))))
            .padding(if (fullBleed) 0.dp else 10.dp)) {
            DesktopAppContent(store, currentApp, toolApps, webApps) { open(it) }
        }
        return
    }
    Box(Modifier.fillMaxSize().clipToBounds().background(Color(0xFF0B0507))) {
        if (wallpaper != null) Image(wallpaper.asImageBitmap(), null,
            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        // Cinematic grade over the crow wallpaper: deepened top and
        // bottom for legible chrome, a blood-red glow low in the frame
        // and a soft vignette — the picture itself is untouched.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            Color.Black.copy(alpha = 0.52f),
            Color.Black.copy(alpha = 0.08f),
            Color.Transparent,
            Color(0xFF2A0208).copy(alpha = 0.38f),
            Color.Black.copy(alpha = 0.62f)))))
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(listOf(
            Color.Transparent,
            Color.Black.copy(alpha = 0.34f)))))
        Column(Modifier.fillMaxSize()) {
            // Frosted-glass top bar: Activities, Applications, live
            // clock pill, real VPN/Tor pills only when actually
            // active, and a glass back button. Same targets as before;
            // the clock pill shrinks first on narrow screens so the
            // back button is never pushed off-screen.
            Column(Modifier.fillMaxWidth()
                .shadow(14.dp, RoundedCornerShape(0.dp), clip = false)
                .background(glassBrush())) {
                Row(Modifier.fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape)
                        .background(Brush.radialGradient(listOf(
                            Color(0xFFFF5C7A), Blood))))
                    Spacer(Modifier.width(5.dp))
                    Text("Activities", color = Color.White, fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        modifier = Modifier.clickable { open("") }
                            .padding(vertical = 4.dp))
                    Spacer(Modifier.width(9.dp))
                    Text("Applications ▾", color = Color(0xFFD8DCE6),
                        fontSize = 11.5.sp, maxLines = 1,
                        modifier = Modifier.clickable { open("apps") }
                            .padding(vertical = 4.dp))
                    Spacer(Modifier.weight(1f))
                    // Seconds dropped in the pill only, so the whole
                    // bar fits a narrow phone without clipping.
                    TopBarPill(desktopClock(now)
                        .replace(Regex(":\\d{2} "), " "),
                        Color.White, bold = true)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(29.dp).clip(CircleShape)
                        .background(glassBrush())
                        .border(1.dp, glassEdge(), CircleShape)
                        .clickable { back() },
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.ArrowBack, "رجوع للمحادثة",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp))
                    }
                }
                // Real Tor/VPN state gets its own slim row, only
                // while actually active — never squeezed or clipped.
                if (TorState.active.value ||
                    VpnState.activeCountry.value.isNotBlank()) {
                    Row(Modifier.fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically) {
                        if (TorState.active.value) {
                            TopBarPill("🧅 Tor", Color(0xFFD9B8F0),
                                bold = true) { open("tor") }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (VpnState.activeCountry.value.isNotBlank())
                            TopBarPill("🛡️ VPN " +
                                VpnState.activeCountry.value,
                                Color(0xFF9BE7C4), bold = true) {
                                open("vpn") }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp)
                    .background(Brush.horizontalGradient(listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = 0.35f),
                        Blood.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.35f),
                        Color.Transparent))))
            }
            Box(Modifier.weight(1f)) {
                // Desktop icons, left column like the picture.
                // 1.29: scrollable column with dock clearance — no app
                // hides behind another icon or behind the dock any more.
                if (app.isBlank()) Column(Modifier.align(Alignment.TopStart)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 10.dp, top = 14.dp, bottom = 98.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DESKTOP_APPS.forEach { d ->
                        DesktopIcon(d, app == d.id) { open(d.id) }
                    }
                    toolApps.forEach { name ->
                        DesktopIcon(DesktopApp("tool:$name", name,
                            Icons.Filled.Extension, Color(0xFFE8B93C)),
                            app == "tool:$name") { open("tool:$name") }
                    }
                    webApps.filter { (_, label) ->
                        DESKTOP_APPS.none { it.label.equals(label, true) }
                    }.forEach { (id, label) ->
                        DesktopIcon(DesktopApp(id, label,
                            Icons.Filled.Language, Color(0xFF7FC8E8)),
                            app == id) { open(id) }
                    }
                }
                // Open window: floating glass frame, gradient title
                // bar with the app's own tile, traffic lights, network
                // badge pill and a round close button. 1.29 sizing
                // (centred, 86% height) and every target unchanged.
                androidx.compose.animation.AnimatedVisibility(app.isNotBlank(),
                    enter = fadeIn(tween(220)) +
                        scaleIn(tween(260), initialScale = 0.94f),
                    exit = fadeOut(tween(160)) +
                        scaleOut(tween(180), targetScale = 0.96f),
                    modifier = Modifier.align(Alignment.Center)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .fillMaxHeight(0.86f)) {
                    val windowApp = app.ifBlank { lastApp }
                    val windowDesktopApp = (DESKTOP_APPS +
                        CROW126_DESKTOP_APPS + CROW127_DESKTOP_APPS)
                        .firstOrNull { it.id == windowApp }
                    val title = windowDesktopApp?.label
                        ?: when {
                            windowApp == "apps" -> "Applications"
                            windowApp == "terminal" -> "Terminal — Linux"
                            windowApp.startsWith("tool:") ->
                                windowApp.removePrefix("tool:")
                            windowApp.startsWith("web:") ->
                                webApps.firstOrNull { it.first == windowApp }
                                    ?.second ?: windowApp
                            else -> windowApp
                        }
                    val titleApp = windowDesktopApp ?: DesktopApp(windowApp,
                        title, when {
                            windowApp == "apps" -> Icons.Filled.Apps
                            windowApp == "terminal" -> Icons.Filled.Terminal
                            windowApp.startsWith("tool:") ->
                                Icons.Filled.Extension
                            else -> Icons.Filled.Language
                        }, Color(0xFFB9C4D6))
                    val windowShape = RoundedCornerShape(22.dp)
                    Column(Modifier.fillMaxSize()
                        .shadow(34.dp, windowShape, clip = false)
                        .clip(windowShape)
                        .background(Brush.verticalGradient(listOf(
                            Color(0xFF1B1B29), Color(0xFF101018),
                            Color(0xFF0B0B11))))
                        .border(1.dp, Brush.verticalGradient(listOf(
                            Color.White.copy(alpha = 0.38f),
                            Blood.copy(alpha = 0.55f),
                            Color.White.copy(alpha = 0.08f))), windowShape)) {
                        Column(Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(
                                Color.White.copy(alpha = 0.10f),
                                Color(0xFF1E1E2E),
                                Color(0xFF14141F))))) {
                            Row(Modifier.fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                listOf(Color(0xFFE01B3C), Color(0xFFE8B93C),
                                    Color(0xFF2ECC71)).forEach { c ->
                                    WindowDot(c) { open("") }
                                    Spacer(Modifier.width(7.dp))
                                }
                                AppTile(titleApp, 27.dp, 15.dp)
                                Spacer(Modifier.width(9.dp))
                                Text(title, color = Bone,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f))
                                val badge = CrowBrowser.networkBadgeShort()
                                if (badge.isNotBlank()) {
                                    TopBarPill(badge, Color(0xFF9BE7C4),
                                        bold = true)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Box(Modifier.size(29.dp).clip(CircleShape)
                                    .background(glassBrush())
                                    .border(1.dp, glassEdge(), CircleShape)
                                    .clickable { open("") },
                                    contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Close, "إغلاق النافذة",
                                        tint = Bone,
                                        modifier = Modifier.size(16.dp))
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp)
                                .background(Brush.horizontalGradient(listOf(
                                    Color.Transparent,
                                    Blood.copy(alpha = 0.65f),
                                    Color.White.copy(alpha = 0.22f),
                                    Color.Transparent))))
                        }
                        Box(Modifier.weight(1f).padding(6.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xFF0E0E15)
                                .copy(alpha = 0.55f))
                            .border(1.dp,
                                Color.White.copy(alpha = 0.06f),
                                RoundedCornerShape(15.dp))
                            .padding(4.dp)) {
                            DesktopAppContent(store, windowApp, toolApps,
                                webApps) { open(it) }
                        }
                    }
                }
            }
            // Polished glass dock, bottom center like the picture.
            // Hidden while a window is open (Aram: nothing behind or
            // below the window). Tile size is derived from the real
            // width so all ten icons always fit — none is ever
            // clipped off a narrow phone screen.
            if (app.isBlank()) BoxWithConstraints(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center) {
                val gap = 6.dp
                // 10 tiles + divider + 10 gaps + row padding.
                val tile = ((maxWidth - 25.dp - gap * 10) / 10)
                    .coerceIn(26.dp, 42.dp)
                val dockShape = RoundedCornerShape(24.dp)
                Row(Modifier.shadow(26.dp, dockShape, clip = false)
                    .clip(dockShape)
                    .background(glassBrush())
                    .border(1.dp, glassEdge(), dockShape)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically) {
                    listOf("browser", "files", "tor", "vpn", "gmail",
                        "github", "phone").forEach { id ->
                        val d = DESKTOP_APPS.first { it.id == id }
                        DockIcon(d, app == id, tile) { open(id) }
                    }
                    DockIcon(DesktopApp("terminal", "Terminal",
                        Icons.Filled.Terminal, Color(0xFF9BE29B)),
                        app == "terminal", tile) { open("terminal") }
                    Box(Modifier.width(1.dp).height(tile)
                        .background(Brush.verticalGradient(listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.35f),
                            Color.Transparent))))
                    DockIcon(DesktopApp("settings", "الإعدادات",
                        Icons.Filled.Settings, Color(0xFFD8DCE6)),
                        false, tile) { openSettings() }
                    DockIcon(DesktopApp("apps", "كل التطبيقات",
                        Icons.Filled.Apps, Color.White),
                        false, tile) { open("apps") }
                }
            }
        }
    }
}

/** The one open app's real content, shared by the full desktop
 *  window and the chat popup (which shows this and nothing else). */
@Composable
private fun DesktopAppContent(store: CrowStore, app: String,
                              toolApps: List<String>,
                              webApps: List<Pair<String, String>>,
                              open: (String) -> Unit) {
    when {
        app == "home" -> DesktopHome(store) { open(it) }
        app == "files" -> DesktopFiles(store)
        app == "browser" -> DesktopBrowser(store, tor = false)
        app == "tor" -> DesktopTor(store) { open("browser") }
        app == "vpn" -> DesktopVpn(store)
        app == "gmail" -> DesktopGmail(store) { open("browser") }
        app == "github" -> DesktopGitHub(store)
        app == "mcp" -> DesktopMcp(store)
        app == "phone" -> DesktopPhone(store)
        app == "trash" -> DesktopTrash(store)
        app == "terminal" -> DesktopTerminal(store)
        app == "apps" -> DesktopAppsGrid(toolApps, webApps) { open(it) }
        app == "youtube" -> DesktopYouTube(store)
        app in SOCIAL_DESKTOP_URLS ->
            DesktopSocialApp(store, SOCIAL_DESKTOP_URLS[app]!!)
        app.startsWith("web:") -> DesktopWebApp(store, app)
        app.startsWith("tool:") ->
            DesktopTool(store, app.removePrefix("tool:"))
        else -> if (!Crow127DesktopApp(store, app) { open(it) })
            Crow126DesktopApp(store, app) { open(it) }
    }
}

@Composable
private fun DesktopIcon(d: DesktopApp, active: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f,
        tween(140), label = "desktopIconPress")
    Column(Modifier.width(70.dp)
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(RoundedCornerShape(16.dp))
        .background(if (active) Brush.verticalGradient(listOf(
            Blood.copy(alpha = 0.42f), Blood.copy(alpha = 0.16f)))
            else Brush.verticalGradient(listOf(
                Color.Transparent, Color.Transparent)))
        .then(if (active) Modifier.border(1.dp,
            Blood.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
            else Modifier)
        .clickable(interactionSource = interaction, indication = null) {
            onClick() }
        .padding(vertical = 6.dp, horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        AppTile(d, 50.dp, 27.dp)
        Spacer(Modifier.height(5.dp))
        // Label on a dark glass chip so it stays legible over any
        // part of the wallpaper; two lines before it ellipsises.
        Box(Modifier.clip(RoundedCornerShape(7.dp))
            .background(Color.Black.copy(alpha = 0.48f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(7.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp)) {
            Text(d.label, color = Color.White, fontSize = 10.sp,
                fontWeight = FontWeight.Medium, maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun DockIcon(d: DesktopApp, active: Boolean, tile: Dp = 34.dp,
                     onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f,
        tween(140), label = "dockIconPress")
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null) {
                onClick() }) {
        AppTile(d, tile, tile * 0.56f)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.width(if (active) 15.dp else 4.dp).height(4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (active) Brush.horizontalGradient(listOf(
                Color(0xFFFF5C7A), Blood))
                else Brush.horizontalGradient(listOf(
                    Color.Transparent, Color.Transparent))))
    }
}

@Composable
private fun DesktopHome(store: CrowStore, open: (String) -> Unit) {
    val memories = remember { store.loadConversationMemory().size }
    val skills = remember { store.loadSkills().count { it.enabled } }
    val files = remember {
        File(store.computer, "workspace").walkTopDown().count { it.isFile }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.fillMaxWidth()
            .shadow(16.dp, RoundedCornerShape(18.dp), clip = false)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF3A0714), Color(0xFF1B1B29),
                Color(0xFF0E0E16))))
            .border(1.dp, Brush.linearGradient(listOf(
                Blood.copy(alpha = 0.65f),
                Color.White.copy(alpha = 0.16f),
                Color.Transparent)), RoundedCornerShape(18.dp))
            .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("كمبيوتر الغراب 🐦‍⬛", color = Bone, fontSize = 21.sp,
                fontWeight = FontWeight.Bold)
            Text("سطح مكتب حقيقي: كل تطبيق هنا يعمل فعلياً — ملفاتي وذكرياتي " +
                "ومهاراتي ومتصفحي وTor وVPN وGmail وهاتفي.",
                color = Color(0xFFC9C2D4), fontSize = 13.sp, lineHeight = 19.sp)
        }
        listOf(
            "🧠 ذكريات المحادثة الدائمة: $memories رسالة" to "files",
            "🩸 مهارات مفعّلة: $skills" to "files",
            "📁 ملفات مساحة العمل: $files" to "files",
            ("🧅 Tor: " + if (TorState.active.value)
                "يستخدمه الوكيل الآن — خروج ${TorState.exitIp.value}"
                else "متوقف — فعّله من تطبيق Tor") to "tor",
            ("🛡️ VPN: " + if (VpnState.activeCountry.value.isNotBlank())
                "يستخدمه الوكيل — ${VpnState.activeCountry.value} (${VpnState.verifiedIp.value})"
                else "متوقف — فعّله من تطبيق VPN") to "vpn",
            ("✉️ Gmail الغراب: " + if (store.secrets.has("agent_email"))
                store.secrets.get("agent_email") else "غير مضبوط بعد") to "gmail",
            ("🐙 GitHub: " + if (store.secrets.has("github_token"))
                "مربوط بتوكن الإعدادات المشفر" else "غير مربوط بعد") to "github",
            ("🔌 MCP: " + CrowMcp.loadServers(store)
                .count { it.enabled } + " خادم مفعّل مربوط دائماً") to "mcp"
        ).forEach { (label, target) ->
            Row(Modifier.fillMaxWidth()
                .shadow(8.dp, RoundedCornerShape(15.dp), clip = false)
                .clip(RoundedCornerShape(15.dp))
                .background(Brush.verticalGradient(listOf(
                    Color(0xFF232333), Color(0xFF15151F))))
                .border(1.dp, glassEdge(), RoundedCornerShape(15.dp))
                .clickable { open(target) }
                .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Bone, fontSize = 13.sp,
                    lineHeight = 18.sp, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(24.dp).clip(CircleShape)
                    .background(Blood.copy(alpha = 0.28f))
                    .border(0.5.dp, Blood.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text("›", color = Bone, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DesktopAppsGrid(toolApps: List<String>,
                            webApps: List<Pair<String, String>> = emptyList(),
                            open: (String) -> Unit) {
    val all = DESKTOP_APPS + CROW126_DESKTOP_APPS + CROW127_DESKTOP_APPS +
        DesktopApp("terminal", "Terminal",
            Icons.Filled.Terminal, Color(0xFF9BE29B)) +
        toolApps.map { DesktopApp("tool:$it", it,
            Icons.Filled.Extension, Color(0xFFE8B93C)) } +
        webApps.map { DesktopApp(it.first, it.second,
            Icons.Filled.Language, Color(0xFF7FC8E8)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        all.chunked(4).forEach { rowApps ->
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowApps.forEach { d ->
                    Column(Modifier.weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { open(d.id) }
                        .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        AppTile(d, 54.dp, 29.dp)
                        Spacer(Modifier.height(6.dp))
                        Text(d.label, color = Bone, fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium, maxLines = 2,
                            textAlign = TextAlign.Center,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(4 - rowApps.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DesktopFiles(store: CrowStore) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var dir by remember { mutableStateOf(File(store.computer, "workspace")) }
    var openFile by remember { mutableStateOf<File?>(null) }
    var note by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val entries = remember(dir, refresh) {
        (dir.listFiles()?.toList() ?: emptyList())
            .sortedWith(compareByDescending<File> { it.isDirectory }
                .thenBy { it.name.lowercase() })
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("workspace", "projects", "memory", "tools", "logs")
                .forEach { d ->
                    FilterChip(selected = dir.name == d, onClick = {
                        dir = File(store.computer, d).apply { mkdirs() }
                        openFile = null
                    }, label = { Text(d, fontSize = 10.sp, maxLines = 1) },
                        modifier = Modifier.weight(1f))
                }
        }
        Text("المسار: " + dir.absolutePath
            .removePrefix(store.computer.path + "/").ifBlank { "/" } +
            " — الذكريات بملف memory/conversation-memory.jsonl والمهارات memory/skills.json",
            color = Dim, fontSize = 11.sp, maxLines = 2)
        if (note.isNotBlank()) Text(note, color = Color(0xFF9BE7C4), fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        val f = openFile
        if (f == null) {
            if (entries.isEmpty()) Text("المجلد فارغ.", color = Dim)
            LazyColumn(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(entries) { e ->
                    Row(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(cardBrush())
                        .border(1.dp, glassEdge(), RoundedCornerShape(13.dp))
                        .clickable {
                        if (e.isDirectory) dir = e else openFile = e
                    }.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(if (e.isDirectory) "📁" else "📄", fontSize = 19.sp)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.name, color = Bone, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (e.isDirectory)
                                "${e.listFiles()?.size ?: 0} عنصر"
                                else "${e.length()} بايت",
                                color = Dim, fontSize = 11.sp)
                        }
                        if (!e.isDirectory) IconButton(onClick = {
                            val trash = File(store.computer, "trash")
                                .apply { mkdirs() }
                            val dest = File(trash, e.name)
                            note = if (e.renameTo(dest))
                                "نُقل ${e.name} إلى Trash" else "تعذّر النقل"
                            refresh++
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Filled.Delete, "نقل إلى Trash",
                                tint = Dim, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
        } else {
            val isText = f.extension.lowercase() in setOf("txt", "md", "py",
                "js", "lua", "java", "sql", "sh", "kt", "json", "jsonl", "csv",
                "html", "xml", "log", "yml", "yaml", "") && f.length() < 2_000_000
            val content = remember(f) {
                if (isText) try { f.readText(Charsets.UTF_8) }
                    catch (e: Throwable) { "تعذّرت القراءة: ${e.message}" } else ""
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { openFile = null }) { Text("رجوع") }
                if (isText) TextButton(onClick = {
                    clipboard.setText(AnnotatedString(content)); note = "اننسخ ✓"
                }) { Text("نسخ") }
                TextButton(onClick = {
                    try {
                        val uri = FileProvider.getUriForFile(ctx,
                            "com.thecrow.app.files", f)
                        ctx.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType(mimeFor(f, "file"))
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            "حفظ / مشاركة ${f.name}"))
                    } catch (e: Throwable) { note = "تعذّر الحفظ: ${e.message}" }
                }) { Text("حفظ / مشاركة") }
            }
            Text("${f.name} — ${f.length()} بايت", color = Bone,
                fontWeight = FontWeight.Bold, maxLines = 1)
            when {
                f.extension.lowercase() in setOf("png", "jpg", "jpeg", "gif", "webp") -> {
                    val bmp = remember(f) {
                        try { BitmapFactory.decodeFile(f.path) }
                        catch (e: Throwable) { null }
                    }
                    if (bmp != null) Image(bmp.asImageBitmap(), f.name,
                        Modifier.fillMaxWidth().weight(1f),
                        contentScale = ContentScale.Fit)
                    else Text("تعذّر عرض الصورة.", color = Dim)
                }
                isText -> SelectionContainer {
                    Text(content, color = Bone, fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                            .verticalScroll(rememberScrollState()))
                }
                else -> Text("ملف ثنائي — احفظه/شاركه أو اطلب من الغراب تحليله.",
                    color = Dim)
            }
        }
    }
}

@Composable
private fun DesktopBrowser(store: CrowStore, tor: Boolean) {
    val ctx = LocalContext.current
    // لا صفحة بيضاء ثابتة أبداً: متصفح فارغ يفتح صفحة حقيقية حية فوراً.
    // بلا شريط عنوان/زر «اذهب» أعلى النافذة (طلب آرام): الصفحة وحدها
    // تملأ النافذة كلها، والتنقل من المحادثة/التحكم اللمسي.
    LaunchedEffect(Unit) {
        if (CrowBrowser.url.value.isBlank() ||
            CrowBrowser.url.value == "about:blank") {
            CrowBrowser.open(ctx, "https://duckduckgo.com/")
        }
    }
    CrowBrowserBox(Modifier.fillMaxSize())
}

@Composable
private fun DesktopTor(store: CrowStore, openBrowser: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🧅 Tor Browser", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text(torStatusLabel(), color = if (TorState.active.value)
            Color(0xFFD9B8F0) else Dim, fontSize = 14.sp)
        Text("Tor مدمج داخل الغراب دون Orbot. لا يُسمّى مفعّلاً إلا بعد " +
            "تحقق IsTor فعلياً، والتصفح المشروع فقط.",
            color = Dim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                busy = true
                scope.launch {
                    status = withContext(Dispatchers.IO) {
                        ensureTorAutonomously(ctx, "من تطبيق Tor Browser") }
                    busy = false
                }
            }, enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF5B2A86))) {
                Text(if (busy) "يفعّل ويتحقق…" else "فعّل Tor")
            }
            OutlinedButton(onClick = { status = EmbeddedTor.stop(ctx) }) {
                Text("إيقاف Tor")
            }
            Button(onClick = openBrowser,
                colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("افتح المتصفح")
            }
        }
        if (status.isNotBlank()) SelectionContainer {
            Text(status, color = Bone, fontSize = 13.sp)
        }
    }
}

@Composable
private fun DesktopVpn(store: CrowStore) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<Pair<String, String>?>(null) }
    fun connect(ar: String, en: String) {
        val prep = android.net.VpnService.prepare(ctx)
        if (prep != null) { pending = ar to en; return }
        scope.launch {
            status = "يفعّل VPN $ar ويبدّل الخوادم حتى يتغير IP فعلياً…"
            status = withContext(Dispatchers.IO) {
                CrowVpnController.connectVerified(ctx, ar, en) }
            if (VpnState.activeCountry.value.isNotBlank())
                store.vpnCountry = ar
        }
    }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { r ->
        val p = pending; pending = null
        if (r.resultCode == android.app.Activity.RESULT_OK && p != null)
            connect(p.first, p.second)
        else if (p != null) status = "ما وافقت على إذن VPN من Android، فما اشتغل."
    }
    LaunchedEffect(pending) {
        pending?.let {
            android.net.VpnService.prepare(ctx)?.let { prep -> launcher.launch(prep) }
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text("🛡️ VPN Client", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text(vpnStatusLabel(), color = if (VpnState.activeCountry.value.isNotBlank())
            Color(0xFF9BE7C4) else Dim, fontSize = 14.sp)
        Text("اختر دولة فيتصل بنفسه ويتحقق من تغيّر IP قبل ادعاء التفعيل. " +
            "إذن Android مرة واحدة إن لزم.", color = Dim, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                status = stopCrowVpn(ctx); store.vpnCountry = ""
            }) { Text("إيقاف VPN") }
            OutlinedButton(onClick = {
                scope.launch { status = withContext(Dispatchers.IO) { vpnCheck() } }
            }) { Text("تحقق IP") }
        }
        if (status.isNotBlank()) SelectionContainer {
            Text(status, color = Bone, fontSize = 12.sp,
                modifier = Modifier.heightIn(max = 110.dp)
                    .verticalScroll(rememberScrollState()))
        }
        LazyColumn(Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(VPN_COUNTRIES) { (ar, en) ->
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(cardBrush())
                    .border(1.dp, glassEdge(), RoundedCornerShape(13.dp))
                    .clickable {
                    if (!CrowVpnController.busy.value) connect(ar, en)
                }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(ar, color = Bone, fontSize = 15.sp,
                        modifier = Modifier.weight(1f))
                    Text(en, color = Dim, fontSize = 11.sp)
                    if (VpnState.activeCountry.value == ar)
                        Text("  ✓ مفعّل", color = Color(0xFF9BE7C4),
                            fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun DesktopGmail(store: CrowStore, openBrowser: () -> Unit) {
    // 1.31 real Gmail: IMAP list/read/search/codes/mark-read/delete +
    // SMTP send + in-app sign-in form Aram fills himself (encrypted),
    // plus a web sign-in window he drives. Not a dressed web page.
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var mails by remember { mutableStateOf<List<NativeMail>>(emptyList()) }
    var status by remember { mutableStateOf("يقرأ بريد الغراب بـIMAP…") }
    var query by remember { mutableStateOf("") }
    var openMail by remember { mutableStateOf<NativeMail?>(null) }
    var showLogin by remember { mutableStateOf(
        !store.secrets.has("agent_email") ||
            !store.secrets.has("gmail_app_password")) }
    var emailField by remember { mutableStateOf(store.secrets.get("agent_email")) }
    var passField by remember { mutableStateOf("") }
    var showCompose by remember { mutableStateOf(false) }
    var toField by remember { mutableStateOf("") }
    var subjectField by remember { mutableStateOf("") }
    var bodyField by remember { mutableStateOf("") }
    fun load(q: String = "") {
        scope.launch {
            status = "يقرأ بريد الغراب بـIMAP…"
            val (list, note) = fetchNativeMail(store, 25, q)
            mails = list; status = note
            if (list.isEmpty() && note.contains("غير مفعّل")) showLogin = true
        }
    }
    LaunchedEffect(Unit) { load() }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(34.dp).clip(RoundedCornerShape(9.dp))
                .background(Color.White), contentAlignment = Alignment.Center) {
                Text("M", color = Color(0xFFEA4335), fontWeight = FontWeight.Bold,
                    fontSize = 20.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text("Gmail", color = Bone, fontSize = 17.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { showCompose = !showCompose }) {
                Text("✉️ إنشاء", color = Bone, fontSize = 12.sp) }
            TextButton(onClick = { showLogin = !showLogin }) {
                Text("تسجيل الدخول", color = Bone, fontSize = 12.sp) }
            IconButton(onClick = { openMail = null; load(query) }) {
                Icon(Icons.Filled.Refresh, "تحديث", tint = Dim)
            }
        }
        if (showLogin) Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(cardBrush())
            .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("سجّل دخول بريد الغراب بنفسك يا آرام: إيميله + كلمة سر " +
                "تطبيق Gmail (App Password من myaccount.google.com/" +
                "apppasswords) — تُحفظ مشفرة على الجهاز فقط.",
                color = Dim, fontSize = 12.sp)
            OutlinedTextField(emailField, { emailField = it },
                label = { Text("إيميل الغراب") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(passField, { passField = it },
                label = { Text("كلمة سر تطبيق Gmail") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (emailField.isNotBlank())
                        store.secrets.put("agent_email", emailField.trim())
                    if (passField.isNotBlank())
                        store.secrets.put("gmail_app_password",
                            passField.replace(" ", ""))
                    passField = ""; showLogin = false
                    status = "حُفظ الدخول مشفراً ✓ يقرأ البريد الآن…"
                    load(query)
                }, colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFEA4335))) {
                    Text("حفظ وتسجيل الدخول", color = Color.White) }
                OutlinedButton(onClick = {
                    // Web sign-in window Aram drives himself; session
                    // persists in Crow's browser. Google may refuse
                    // WebView — then IMAP above is the real path.
                    CrowBrowser.userControl.value = true
                    scope.launch {
                        CrowBrowser.open(ctx,
                            "https://accounts.google.com/signin?service=mail")
                    }
                    openBrowser()
                }) { Text("دخول Google بالويب بنفسي", color = Bone) }
            }
        }
        if (showCompose) Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(cardBrush())
            .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(toField, { toField = it },
                label = { Text("إلى") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(subjectField, { subjectField = it },
                label = { Text("الموضوع") }, singleLine = true,
                modifier = Modifier.fillMaxWidth())
            OutlinedTextField(bodyField, { bodyField = it },
                label = { Text("نص الرسالة") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp))
            Button(onClick = {
                scope.launch {
                    status = "يرسل فعلياً عبر SMTP…"
                    status = sendGmailReal(store, toField.trim(),
                        subjectField, bodyField)
                    if (status.contains("أُرسل")) {
                        showCompose = false
                        toField = ""; subjectField = ""; bodyField = ""
                    }
                }
            }, colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFEA4335))) {
                Text("إرسال فعلي", color = Color.White) }
        }
        OutlinedTextField(query, { query = it },
            placeholder = { Text("بحث في البريد", fontSize = 13.sp) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { openMail = null; load(query) }) {
                    Icon(Icons.Filled.Search, "بحث", tint = Dim)
                }
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        if (status.isNotBlank()) Text(status, color = Dim, fontSize = 11.5.sp,
            modifier = Modifier.padding(bottom = 6.dp))
        val opened = openMail
        if (opened != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { openMail = null }) {
                    Icon(Icons.Filled.ArrowBack, "رجوع للبريد", tint = Bone)
                }
                Text(opened.subject, color = Bone, fontWeight = FontWeight.Bold,
                    fontSize = 14.sp, modifier = Modifier.weight(1f))
            }
            Text("من: ${opened.from}\n${opened.date}", color = Dim,
                fontSize = 11.5.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 6.dp)) {
                opened.codes.forEach { code ->
                    FilterChip(selected = false, onClick = {
                        clipboard.setText(AnnotatedString(code))
                        status = "اننسخ الكود $code ✓"
                    }, label = { Text("نسخ الكود $code", fontSize = 11.sp) })
                }
                TextButton(onClick = {
                    scope.launch {
                        status = gmailFlagAction(store, opened.seq, "seen")
                    }
                }) { Text("تعليم كمقروء", fontSize = 12.sp) }
                TextButton(onClick = {
                    scope.launch {
                        status = gmailFlagAction(store, opened.seq, "delete")
                        openMail = null; load(query)
                    }
                }) { Text("حذف", color = Color(0xFFE8A0B0), fontSize = 12.sp) }
            }
            SelectionContainer {
                Text(opened.body.ifBlank { "(بلا نص مقروء)" },
                    color = Color(0xFFD8D2C8), fontSize = 13.sp,
                    lineHeight = 20.sp,
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(top = 8.dp))
            }
        } else {
            LazyColumn(Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(mails) { mail ->
                    Row(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBrush())
                        .clickable { openMail = mail }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).clip(CircleShape)
                            .background(Blood.copy(alpha = 0.75f)),
                            contentAlignment = Alignment.Center) {
                            Text(mail.from.trim().firstOrNull()?.uppercase() ?: "؟",
                                color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(mail.from.take(60), color = Bone,
                                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(mail.subject, color = Color(0xFFD8D2C8),
                                fontSize = 12.5.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Text(mail.body.replace("\n", " ").take(90),
                                color = Dim, fontSize = 11.5.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        if (mail.codes.isNotEmpty())
                            Text("🔑 ${mail.codes.first()}", color = Color(0xFF9BE7C4),
                                fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopYouTube(store: CrowStore) {
    // 1.31 real YouTube: multi-source search (one source returning 0
    // on Aram's network killed 1.30), thumbnails, inline embed
    // playback in this window with play/pause, downloaded-stream
    // fallback, and a Google sign-in window Aram drives himself.
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf(CrowYouTubeState.query.value) }
    var videos by remember { mutableStateOf<List<NativeVideo>>(emptyList()) }
    var status by remember { mutableStateOf("ابحث عن فيديو أو أغنية…") }
    var playing by remember { mutableStateOf<NativeVideo?>(
        CrowYouTubeState.videoId.value.takeIf { it.isNotBlank() }?.let {
            NativeVideo(it, CrowYouTubeState.title.value.ifBlank { "يوتيوب" },
                "", "https://i.ytimg.com/vi/$it/hqdefault.jpg") }) }
    var streamFile by remember { mutableStateOf<java.io.File?>(null) }
    fun search(q: String) {
        if (q.isBlank()) return
        scope.launch {
            status = "يبحث في YouTube بكل مصادره…"
            videos = searchYouTubeReal(q)
            status = if (videos.isEmpty())
                "ما لقيت نتائج فعلية لـ«$q» بكل المصادر؛ جرّب صياغة ثانية."
            else "${videos.size} نتيجة حقيقية"
        }
    }
    LaunchedEffect(CrowYouTubeState.nonce.value) {
        val id = CrowYouTubeState.videoId.value
        if (id.isNotBlank() && playing?.id != id) {
            playing = NativeVideo(id,
                CrowYouTubeState.title.value.ifBlank { "يوتيوب" }, "",
                "https://i.ytimg.com/vi/$id/hqdefault.jpg")
            streamFile = null
        }
    }
    LaunchedEffect(Unit) {
        if (videos.isEmpty()) search(
            CrowYouTubeState.query.value.ifBlank { "أغاني عراقية" })
    }
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(RoundedCornerShape(9.dp))
                .background(Color(0xFFFF0033)),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, "YouTube", tint = Color.White)
            }
            Spacer(Modifier.width(8.dp))
            Text("YouTube", color = Bone, fontSize = 17.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                CrowBrowser.userControl.value = true
                CrowDesktopState.show("browser")
                scope.launch {
                    CrowBrowser.open(ctx,
                        "https://accounts.google.com/signin?service=youtube")
                }
            }) { Text("تسجيل الدخول بنفسي", color = Bone, fontSize = 12.sp) }
        }
        OutlinedTextField(query, { query = it },
            placeholder = { Text("بحث YouTube", fontSize = 13.sp) },
            singleLine = true,
            trailingIcon = {
                IconButton(onClick = { search(query) }) {
                    Icon(Icons.Filled.Search, "بحث", tint = Dim)
                }
            },
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
        if (status.isNotBlank()) Text(status, color = Dim, fontSize = 11.5.sp,
            modifier = Modifier.padding(bottom = 6.dp))
        val now = playing
        if (now != null) {
            Text("▶ ${now.title}", color = Bone, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, maxLines = 2,
                overflow = TextOverflow.Ellipsis)
            if (now.channel.isNotBlank())
                Text(now.channel, color = Dim, fontSize = 11.5.sp)
            val sf = streamFile
            if (sf != null) {
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { c ->
                        android.widget.VideoView(c).apply {
                            setVideoPath(sf.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                runCatching { mp.setVolume(1f, 1f) }
                                start()
                                CrowPlayback.playing.value = true
                                CrowPlayback.title.value = now.title
                                status = "▶ يشتغل الآن بالبث المنزّل بصوته"
                            }
                            setOnClickListener {
                                if (isPlaying) { pause()
                                    CrowPlayback.playing.value = false }
                                else { start()
                                    CrowPlayback.playing.value = true }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                        .clip(RoundedCornerShape(12.dp)))
            } else {
                // Inline embed stream: real playback inside this window,
                // keeps playing while Aram types in the chat below.
                androidx.compose.ui.viewinterop.AndroidView(
                    factory = { c ->
                        android.webkit.WebView(c).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            setBackgroundColor(android.graphics.Color.BLACK)
                            webChromeClient =
                                android.webkit.WebChromeClient()
                            loadDataWithBaseURL("https://www.youtube.com/",
                                "<html><body style='margin:0;background:#000'>" +
                                "<iframe width='100%' height='100%' " +
                                "src='https://www.youtube.com/embed/${now.id}" +
                                "?autoplay=1&playsinline=1&rel=0' " +
                                "frameborder='0' allow='autoplay; " +
                                "encrypted-media; picture-in-picture' " +
                                "allowfullscreen></iframe></body></html>",
                                "text/html", "UTF-8", null)
                            CrowPlayback.playing.value = true
                            CrowPlayback.title.value = now.title
                            status = "▶ يشتغل الآن داخل نافذة يوتيوب بصوته — " +
                                "إن منع المقطع التضمين اضغط «بث مباشر»"
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(190.dp)
                        .clip(RoundedCornerShape(12.dp)))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(vertical = 8.dp)) {
                Button(onClick = {
                    scope.launch {
                        status = "يجلب البث المباشر للمقطع…"
                        val made = runCatching {
                            youtubeDownload(store,
                                "https://www.youtube.com/watch?v=${now.id}",
                                false)
                        }.getOrNull()
                        if (made != null) streamFile = made.file
                        else status = "تعذّر جلب البث المباشر لهذا المقطع " +
                            "على شبكتك؛ التضمين أعلاه هو البديل الحي."
                    }
                }, colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFF0033))) {
                    Text("بث مباشر", color = Color.White) }
                OutlinedButton(onClick = {
                    playing = null; streamFile = null
                    CrowPlayback.stop()
                }) { Text("إيقاف ورجوع", color = Bone) }
            }
        }
        LazyColumn(Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(videos) { v ->
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp)).background(cardBrush())
                    .clickable {
                        playing = v; streamFile = null
                        CrowYouTubeState.play(v.id, v.title)
                    }
                    .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    var thumb by remember(v.id) {
                        mutableStateOf<android.graphics.Bitmap?>(null) }
                    LaunchedEffect(v.id) {
                        thumb = withContext(Dispatchers.IO) {
                            runCatching {
                                val conn = java.net.URL(v.thumb)
                                    .openConnection()
                                conn.connectTimeout = 10000
                                conn.readTimeout = 15000
                                BitmapFactory.decodeStream(conn.inputStream)
                            }.getOrNull()
                        }
                    }
                    Box(Modifier.size(width = 92.dp, height = 54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF2A0208)),
                        contentAlignment = Alignment.Center) {
                        val bmp = thumb
                        if (bmp != null) Image(bmp.asImageBitmap(), v.title,
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop)
                        Icon(Icons.Filled.PlayCircle, "تشغيل",
                            tint = Color(0xFFFF0033),
                            modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.title, color = Bone, fontSize = 13.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                        Text(v.channel, color = Dim, fontSize = 11.5.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopPhone(store: CrowStore) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var number by remember { mutableStateOf(store.agentPhone) }
    var note by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("📞 Phone", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text("رقم آرام الحقيقي مع رمز الدولة — يستعمله الغراب لتعبئة " +
            "نماذج الدخول/إنشاء الحساب، ورمز التحقق يدخله آرام بنفسه. " +
            "لا أرقام وهمية ولا تجاوز SMS.", color = Dim, fontSize = 12.sp)
        OutlinedTextField(number, { number = it }, Modifier.fillMaxWidth(),
            label = { Text("رقم الهاتف الحقيقي") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                store.agentPhone = number.trim(); note = "حُفظ الرقم ✓"
            }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("حفظ الرقم")
            }
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(number.trim()))
                note = "اننسخ الرقم ✓"
            }) { Text("نسخ") }
            OutlinedButton(onClick = {
                try {
                    ctx.startActivity(Intent(Intent.ACTION_DIAL,
                        Uri.parse("tel:" + number.trim())))
                } catch (e: Throwable) { note = "تعذّر فتح الاتصال: ${e.message}" }
            }) { Text("اتصال") }
        }
        if (note.isNotBlank()) Text(note, color = Color(0xFF9BE7C4), fontSize = 13.sp)
    }
}

@Composable
private fun DesktopTrash(store: CrowStore) {
    var refresh by remember { mutableIntStateOf(0) }
    var note by remember { mutableStateOf("") }
    val trash = File(store.computer, "trash").apply { mkdirs() }
    val entries = remember(refresh) {
        (trash.listFiles()?.toList() ?: emptyList()).sortedBy { it.name }
    }
    Column(Modifier.fillMaxSize()) {
        Text("🗑️ Trash", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        if (note.isNotBlank()) Text(note, color = Color(0xFF9BE7C4), fontSize = 12.sp)
        if (entries.isEmpty()) Text("سلة المهملات فارغة.", color = Dim)
        LazyColumn(Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entries) { e ->
                Row(Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(13.dp))
                    .background(cardBrush())
                    .border(1.dp, glassEdge(), RoundedCornerShape(13.dp))
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("📄", fontSize = 18.sp); Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.name, color = Bone, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text("${e.length()} بايت", color = Dim, fontSize = 11.sp)
                    }
                    TextButton(onClick = {
                        val dest = File(File(store.computer, "workspace")
                            .apply { mkdirs() }, e.name)
                        note = if (e.renameTo(dest))
                            "استُعيد ${e.name} إلى workspace" else "تعذّرت الاستعادة"
                        refresh++
                    }) { Text("استعادة") }
                    TextButton(onClick = {
                        note = if (e.deleteRecursively())
                            "حُذف ${e.name} نهائياً" else "تعذّر الحذف"
                        refresh++
                    }) { Text("حذف نهائي", color = Color(0xFFE8A0B0)) }
                }
            }
        }
    }
}

@Composable
private fun DesktopTerminal(store: CrowStore) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var command by remember { mutableStateOf("") }
    var output by remember { mutableStateOf(LiveWork.terminal.value) }
    // مخرجات الغراب الحية تصل هنا لحظة بلحظة أثناء عمله.
    LaunchedEffect(LiveWork.terminal.value) {
        if (LiveWork.terminal.value.isNotBlank())
            output = LiveWork.terminal.value
    }
    val termScroll = rememberScrollState()
    LaunchedEffect(output) { termScroll.scrollTo(termScroll.maxValue) }
    Column(Modifier.fillMaxSize()) {
        Text("⌨️ Terminal — Linux root@crow", color = Color(0xFF9BE29B),
            fontWeight = FontWeight.Bold, fontSize = 15.sp)
        SelectionContainer {
            Text(output.ifBlank { "أوامر لينكس حقيقية داخل بيئة الغراب (روت وهمي داخلها فقط)." },
                color = Color(0xFF9BE29B), fontSize = 12.sp,
                fontFamily = FontFamily.Monospace, lineHeight = 17.sp,
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.verticalGradient(listOf(
                        Color(0xFF0A120A), Color(0xFF030503))))
                    .border(1.dp, Color(0xFF9BE29B).copy(alpha = 0.30f),
                        RoundedCornerShape(14.dp))
                    .padding(12.dp)
                    .verticalScroll(termScroll))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(command, { command = it }, Modifier.weight(1f),
                placeholder = { Text("root@crow# …", color = Dim) },
                singleLine = true)
            Spacer(Modifier.width(6.dp))
            Button(onClick = {
                scope.launch {
                    output = try { CrowLinux.shell(ctx, command) }
                    catch (e: Throwable) {
                        "تعذّر تنفيذ الأمر: ${e.message ?: e.javaClass.simpleName}" }
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("نفّذ")
            }
        }
    }
}

@Composable
private fun DesktopGitHub(store: CrowStore) {
    val scope = rememberCoroutineScope()
    val github = remember { GitHub { store.secrets.get("github_token") } }
    var token by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(
        if (store.secrets.has("github_token"))
            "GitHub مربوط بتوكن الإعدادات المشفر — التوكن لا يظهر أبداً."
        else "ألصق توكن GitHub هنا أو اربطه من الإعدادات؛ يُحفظ مشفراً ولا يظهر.") }
    var owner by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf("") }
    var path by remember { mutableStateOf("README.md") }
    var branch by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Update from Crow desktop") }
    var newRepo by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    // Sensitive writes wait for Aram's explicit approval dialog.
    var pendingWrite by remember { mutableStateOf<String?>(null) }
    fun run(block: suspend () -> String) {
        busy = true
        scope.launch {
            status = try { withContext(Dispatchers.IO) { block() } }
            catch (e: Throwable) { "تعذّر: ${e.message ?: e.javaClass.simpleName}" }
            busy = false
        }
    }
    fun runWrite(action: String) {
        if (action == "put") run {
            github.putFile(owner.trim(), repo.trim(), path.trim(),
                content, message, branch.trim()) }
        else run { github.createRepo(newRepo.trim(),
            "Created from Crow desktop", false) }
    }
    // Auto-approval on: writes go directly, no allow/deny card at all.
    fun requestWrite(action: String) {
        if (!shouldShowApproval(store.approveAlways)) runWrite(action)
        else pendingWrite = action
    }
    if (pendingWrite != null) {
        val action = pendingWrite!!
        Dialog(onDismissRequest = { pendingWrite = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ApprovalCard(
                    title = if (action == "put") "github_put_file"
                        else "github_create_repo",
                    detail = if (action == "put")
                        "الغراب يريد رفع/تحديث ملف في مستودع $repo على GitHub.\n" +
                        "▸ الإجراء: رفع ملف إلى GitHub\n" +
                        "▸ صاحب المستودع: $owner\n▸ المستودع: $repo\n" +
                        "▸ الملف: $path\n" +
                        (if (branch.isNotBlank()) "▸ الفرع: $branch\n" else "") +
                        "▸ رسالة الكوميت: $message\n" +
                        "▸ المحتوى: ${content.take(400)}"
                    else
                        "الغراب يريد إنشاء مستودع جديد على GitHub.\n" +
                        "▸ الإجراء: إنشاء مستودع GitHub\n" +
                        "▸ المستودع: $newRepo",
                    onAllow = { pendingWrite = null; runWrite(action) },
                    onDeny = { pendingWrite = null })
            }
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🐙 GitHub", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text("يستعمله الغراب حقيقياً بتوكن الإعدادات المشفر دون كشفه أبداً؛ " +
            "القراءة مباشرة، وأي كتابة حساسة بموافقتك الصريحة أولاً.",
            color = Dim, fontSize = 12.sp)
        OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("github_token"))
                "التوكن محفوظ مشفراً — ألصق جديداً للتغيير" else "GitHub token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (token.isNotBlank()) {
                    store.secrets.put("github_token", token.trim()); token = ""
                    status = "حُفظ التوكن مشفراً ✓ — تحقق من الحساب الآن."
                }
            }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("حفظ التوكن مشفراً") }
            OutlinedButton(onClick = { run { github.me() } }, enabled = !busy) {
                Text("تحقق الحساب") }
            OutlinedButton(onClick = { run { github.listRepos() } },
                enabled = !busy) { Text("مستودعاتي") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(owner, { owner = it }, Modifier.weight(1f),
                label = { Text("المالك") }, singleLine = true)
            OutlinedTextField(repo, { repo = it }, Modifier.weight(1f),
                label = { Text("المستودع") }, singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(path, { path = it }, Modifier.weight(2f),
                label = { Text("مسار الملف") }, singleLine = true)
            OutlinedTextField(branch, { branch = it }, Modifier.weight(1f),
                label = { Text("فرع اختياري") }, singleLine = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                busy = true
                scope.launch {
                    content = try { withContext(Dispatchers.IO) {
                        github.getFile(owner.trim(), repo.trim(),
                            path.trim(), branch.trim()) } }
                    catch (e: Throwable) { "تعذّرت القراءة: ${e.message}" }
                    status = "قُرئ $path من $owner/$repo فعلياً."
                    busy = false
                }
            }, enabled = !busy && owner.isNotBlank() && repo.isNotBlank()) {
                Text("اقرأ الملف") }
            OutlinedButton(onClick = {
                run { github.listCommits(owner.trim(), repo.trim(), branch.trim()) }
            }, enabled = !busy && owner.isNotBlank() && repo.isNotBlank()) {
                Text("آخر الكوميتات") }
        }
        OutlinedTextField(content, { content = it },
            Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 220.dp),
            label = { Text("محتوى الملف") })
        OutlinedTextField(message, { message = it }, Modifier.fillMaxWidth(),
            label = { Text("رسالة الكوميت") }, singleLine = true)
        Button(onClick = { requestWrite("put") },
            enabled = !busy && owner.isNotBlank() && repo.isNotBlank() &&
                path.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
            Text(if (busy) "ينفّذ…" else if (store.approveAlways) "ارفع الملف" else "ارفع الملف — بموافقة") }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newRepo, { newRepo = it }, Modifier.weight(1f),
                label = { Text("اسم مستودع جديد") }, singleLine = true)
            OutlinedButton(onClick = { requestWrite("create") },
                enabled = !busy && newRepo.isNotBlank()) {
                Text(if (store.approveAlways) "أنشئ" else "أنشئ — بموافقة") }
        }
        SelectionContainer {
            Text(status, color = Bone, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(cardBrush()).padding(10.dp))
        }
    }
}

@Composable
private fun DesktopMcp(store: CrowStore) {
    val scope = rememberCoroutineScope()
    var servers by remember { mutableStateOf(CrowMcp.loadServers(store)) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(CrowMcp.summary(store)) }
    var busy by remember { mutableStateOf(false) }
    fun refresh() { servers = CrowMcp.loadServers(store) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🔌 MCP Client", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text("عميل MCP حقيقي داخل الغراب: يتصل بخوادم MCP المناسبة ويربطها " +
            "دائماً، يكتشف أدواتها ومواردها، وأدواتها تظهر للغراب مباشرة. " +
            "توكنك مشفر ولا يظهر، والاستدعاء الخارجي بموافقتك، ولا كود " +
            "خارجي مجهول يشتغل تلقائياً.", color = Dim, fontSize = 12.sp)
        servers.forEach { server ->
            val cache = CrowMcp.discoveryCache(store, server)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(cardBrush()).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(server.name + if (server.builtin) " (مدمج)" else "",
                        color = Bone, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(server.url, color = Dim, fontSize = 11.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text((if (store.secrets.has(CrowMcp.tokenKey(server)))
                        "توكن مشفر مضبوط" else "بلا توكن") +
                        if (cache != null) " — ${cache.optJSONArray("tools")?.length() ?: 0} أداة مكتشفة"
                        else " — لم يُكتشف بعد",
                        color = Dim, fontSize = 11.sp)
                }
                Switch(checked = server.enabled, onCheckedChange = { on ->
                    val updated = servers.map {
                        if (it.name == server.name) it.copy(enabled = on) else it }
                    CrowMcp.saveServers(store, updated); refresh()
                })
                TextButton(onClick = {
                    busy = true
                    scope.launch {
                        status = try { CrowMcp.discover(store, server) }
                        catch (e: Throwable) {
                            "تعذّر الاتصال بـ«${server.name}»: ${e.message}" }
                        busy = false; refresh()
                    }
                }, enabled = !busy) { Text("اتصل واكتشف") }
                if (!server.builtin) IconButton(onClick = {
                    CrowMcp.saveServers(store,
                        servers.filter { it.name != server.name })
                    store.secrets.put(CrowMcp.tokenKey(server), "")
                    refresh(); status = CrowMcp.summary(store)
                }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Delete, "حذف الخادم", tint = Dim,
                        modifier = Modifier.size(17.dp))
                }
            }
        }
        Button(onClick = {
            busy = true
            scope.launch {
                status = CrowMcp.discoverAll(store); busy = false; refresh()
            }
        }, enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
            Text(if (busy) "يتصل ويكتشف…" else "اتصل بكل الخوادم المفعّلة واكتشف أدواتها") }
        Text("إضافة خادم MCP خارجي (https عام، بموافقتك):", color = Bone,
            fontWeight = FontWeight.Bold, fontSize = 13.sp)
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
            label = { Text("اسم الخادم") }, singleLine = true)
        OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth(),
            label = { Text("رابط MCP https://…/mcp") }, singleLine = true)
        OutlinedTextField(token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text("توكنك اختيارياً — يُحفظ مشفراً ولا يظهر") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            val problem = CrowMcp.validateUrl(url)
            when {
                name.isBlank() -> status = "اسم الخادم مطلوب."
                problem != null -> status = problem
                servers.any { mcpSlug(it.name) == mcpSlug(name) } ->
                    status = "خادم بهذا الاسم موجود أصلاً."
                else -> {
                    val server = McpServer(name.trim(), url.trim())
                    CrowMcp.saveServers(store, servers + server)
                    if (token.isNotBlank())
                        store.secrets.put(CrowMcp.tokenKey(server), token.trim())
                    token = ""; refresh(); busy = true
                    scope.launch {
                        status = try {
                            "أُضيف وربط دائماً.\n" + CrowMcp.discover(store, server) }
                        catch (e: Throwable) {
                            "أُضيف الخادم لكن تعذّر الاتصال به الآن: ${e.message}" }
                        busy = false; refresh()
                    }
                }
            }
        }, enabled = !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF0E5A4C))) {
            Text("أضف واربط واكتشف") }
        SelectionContainer {
            Text(status, color = Bone, fontSize = 12.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(cardBrush()).padding(10.dp))
        }
    }
}

@Composable
private fun DesktopTool(store: CrowStore, name: String) {
    val detail = remember(name) {
        try {
            val reg = File(store.computer, "tools/registry.json")
            val arr = if (reg.exists()) JSONArray(reg.readText()) else JSONArray()
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .lastOrNull { it.optString("name") == name }
                ?.let { o ->
                    "الأداة: ${o.optString("name")} ${o.optString("version")}\n" +
                    "الحاجة: ${o.optString("need")}\nالمصدر: ${o.optString("source")}\n" +
                    "SHA-256: ${o.optString("sha256")}\nالمسار: ${o.optString("path")}"
                } ?: "لا تفاصيل مسجلة لهذه الأداة."
        } catch (e: Throwable) { "تعذّرت قراءة سجل الأدوات: ${e.message}" }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🧩 $name", color = Bone, fontSize = 19.sp,
            fontWeight = FontWeight.Bold)
        Text("أداة حمّلها الغراب من النت وثبّتها بنظامه بعد موافقتك وتحقق " +
            "بصمتها، وتظهر هنا بسطح مكتبه ويستعملها فعلياً.",
            color = Dim, fontSize = 12.sp)
        SelectionContainer { Text(detail, color = Bone, fontSize = 13.sp) }
    }
}

/** تطبيق ويب مثبّت على سطح المكتب: يعمل بمتصفح الغراب الحي بجلسة محفوظة. */
@Composable
private fun DesktopWebApp(store: CrowStore, id: String) {
    val entry = remember(id) {
        try {
            val reg = File(store.computer, "desktop-web-apps.json")
            val arr = if (reg.exists()) JSONArray(reg.readText()) else JSONArray()
            (0 until arr.length()).map { arr.getJSONObject(it) }
                .firstOrNull { it.optString("id") == id }
        } catch (e: Throwable) { null }
    }
    val url = entry?.optString("url").orEmpty()
    LaunchedEffect(id) {
        if (url.isNotBlank() && CrowBrowser.url.value != url)
            CrowBrowser.open(store.appContext, url)
    }
    if (url.isBlank())
        Text("هذا التطبيق لم يعد مثبّتاً على سطح المكتب.", color = Dim, fontSize = 13.sp)
    else CrowBrowserBox(Modifier.fillMaxSize())
}


/** 1.29 social desktop app: the real site in Crow's live browser with a
 *  persistent session; blocked hosts get autonomous verified VPN first. */
@Composable
private fun DesktopSocialApp(store: CrowStore, url: String) {
    val scope = rememberCoroutineScope()
    var note by remember(url) { mutableStateOf("") }
    LaunchedEffect(url) {
        scope.launch {
            note = ensureVpnForBlockedSite(store, url)
            if (CrowBrowser.url.value != url)
                CrowBrowser.open(store.appContext, url)
        }
    }
    // 1.30: no VPN note banner above the app (Aram's red box).
    CrowBrowserBox(Modifier.fillMaxSize())
}
