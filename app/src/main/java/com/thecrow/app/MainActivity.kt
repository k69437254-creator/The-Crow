package com.thecrow.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.SolidColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import android.widget.VideoView
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Environment
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

private val Bg = Color(0xFF070708)
internal val Panel = Color(0xFF111118)
internal val Panel2 = Color(0xFF1A1A26)
internal val Blood = Color(0xFFC40F31)
// 1.99.66 performance: composer sweep stops built once,
// never rebuilt/sorted from scratch every frame.
internal val CROW19966_COMPOSER_STOPS = listOf(
    0f to Blood.copy(alpha = 0.30f),
    0.18f to Color(0xFFFF1F3D).copy(alpha = 0.95f),
    0.32f to Color.White.copy(alpha = 0.20f),
    0.50f to Blood.copy(alpha = 0.35f),
    0.68f to Color(0xFFFF5C7A).copy(alpha = 0.85f),
    0.82f to Blood.copy(alpha = 0.30f),
    1f to Blood.copy(alpha = 0.30f))
internal val Bone = Color(0xFFE8E4D8)
internal val Dim = Color(0xFF9A94A8)
private val UserBubble = Color(0xFF2A0E18)
private val CrowBubble = Color(0xFF171722)

/** حالة تشغيل حقيقية من المشغّل نفسه: لا ادعاء تشغيل بلا عرض فعلي. */
object CrowPlayback {
    val playing = mutableStateOf(false)
    val title = mutableStateOf("")
    val stopNonce = mutableStateOf(0)
    fun stop() { stopNonce.value++; playing.value = false }
}

class MainActivity : ComponentActivity() {
    override fun onPause() {
        super.onPause()
        // 1.94: background music never interrupts (Spotify etc.)
        CrowBrowser.keepMediaAlive()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrowWindow.activity = java.lang.ref.WeakReference(this)
        crow162InitEmoji(this) // 1.62 bundled open emoji font
        setContent { CrowApp() }
    }
}

@Composable
fun CrowAvatar(size: Int = 44) {
    // 1.72: Crow's picture everywhere IS the launcher icon —
    // black crow silhouette in profile on blood red (Aram's
    // picture), same shapes as ic_crow_foreground/background.
    Canvas(Modifier.size(size.dp).clip(CircleShape)) {
        val w = this.size.width; val h = this.size.height
        drawRect(Color(0xFF9E020D))
        val shade = Path().apply {
            moveTo(0f, h * 0.72f)
            cubicTo(w * 0.31f, h * 0.61f, w * 0.69f, h * 0.61f,
                w, h * 0.72f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(shade, Color(0xFF7E010A))
        val body = Path().apply {
            moveTo(w * 0.27f, h * 0.33f)
            lineTo(w * 0.42f, h * 0.26f)
            cubicTo(w * 0.44f, h * 0.19f, w * 0.53f, h * 0.16f,
                w * 0.59f, h * 0.19f)
            cubicTo(w * 0.69f, h * 0.22f, w * 0.75f, h * 0.32f,
                w * 0.74f, h * 0.44f)
            cubicTo(w * 0.73f, h * 0.52f, w * 0.69f, h * 0.58f,
                w * 0.64f, h * 0.63f)
            lineTo(w * 0.35f, h * 0.82f)
            lineTo(w * 0.42f, h * 0.69f)
            lineTo(w * 0.31f, h * 0.77f)
            lineTo(w * 0.40f, h * 0.61f)
            cubicTo(w * 0.34f, h * 0.54f, w * 0.34f, h * 0.44f,
                w * 0.38f, h * 0.39f)
            lineTo(w * 0.29f, h * 0.38f)
            close()
        }
        drawPath(body, Color(0xFF050505))
        val wing = Path().apply {
            moveTo(w * 0.46f, h * 0.39f)
            cubicTo(w * 0.54f, h * 0.35f, w * 0.63f, h * 0.37f,
                w * 0.67f, h * 0.44f)
            cubicTo(w * 0.65f, h * 0.52f, w * 0.58f, h * 0.57f,
                w * 0.51f, h * 0.58f)
            cubicTo(w * 0.46f, h * 0.53f, w * 0.45f, h * 0.45f,
                w * 0.46f, h * 0.39f)
            close()
        }
        drawPath(wing, Color(0xFF161616))
        drawLine(Color(0xFF050505), Offset(w * 0.53f, h * 0.63f),
            Offset(w * 0.50f, h * 0.78f), strokeWidth = w * 0.028f)
        drawLine(Color(0xFF050505), Offset(w * 0.61f, h * 0.61f),
            Offset(w * 0.63f, h * 0.76f), strokeWidth = w * 0.028f)
        drawLine(Color(0xFF050505), Offset(w * 0.50f, h * 0.78f),
            Offset(w * 0.44f, h * 0.81f), strokeWidth = w * 0.022f)
        drawLine(Color(0xFF050505), Offset(w * 0.50f, h * 0.78f),
            Offset(w * 0.51f, h * 0.82f), strokeWidth = w * 0.022f)
        drawLine(Color(0xFF050505), Offset(w * 0.50f, h * 0.78f),
            Offset(w * 0.57f, h * 0.81f), strokeWidth = w * 0.022f)
        drawLine(Color(0xFF050505), Offset(w * 0.63f, h * 0.76f),
            Offset(w * 0.57f, h * 0.79f), strokeWidth = w * 0.022f)
        drawLine(Color(0xFF050505), Offset(w * 0.63f, h * 0.76f),
            Offset(w * 0.63f, h * 0.80f), strokeWidth = w * 0.022f)
        drawLine(Color(0xFF050505), Offset(w * 0.63f, h * 0.76f),
            Offset(w * 0.69f, h * 0.78f), strokeWidth = w * 0.022f)
    }
}

@Composable
fun CrowApp() {
    val ctx = LocalContext.current
    val store = remember { CrowStore(ctx) }
    LaunchedEffect(Unit) { scheduleProactive(ctx); scheduleCrow134PendingWatch(ctx); crow140ScheduleBackground(ctx)
        // 1.90: always-on background at his explicit order.
        CrowWorkService.start(ctx); crow190ScheduleWatchdog(ctx)
        val bgPrefs = ctx.getSharedPreferences("crow190", android.content.Context.MODE_PRIVATE)
        if (crow190ShouldAskBatteryExemption(crow190IsIgnoringBattery(ctx),
                bgPrefs.getBoolean("battery_asked", false))) {
            bgPrefs.edit().putBoolean("battery_asked", true).apply()
            try { ctx.startActivity(android.content.Intent(
                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                android.net.Uri.parse("package:" + ctx.packageName))) }
            catch (e: Throwable) { logHandledError(ctx, "crow190-battery", e) }
        } }
    val agent = remember { CrowAgent(store) }
    // Application-level scope: work survives leaving the chat/screen.
    val scope = remember { kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.Main) }
    // نطاق واجهة بساعة إطارات Compose: تمرير القائمة منه فقط، فلا
    // MonotonicFrameClock أبداً (النطاق المخصص أعلاه بلا ساعة إطارات).
    val uiScope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("chat") }
    // 1.63: ask the user's own name on first open (once), so Crow
    // calls every person by their name, not آرام for everyone.
    var askName by remember { mutableStateOf(store.userName.isBlank()) }
    var nameInput by remember { mutableStateOf("") }
    if (askName) {
        // 1.65: luxurious dark/blood name card in Crow's identity,
        // never the plain white dialog.
        Dialog(onDismissRequest = { }) {
            Column(Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(
                    Color(0xFF1E0A12), Color(0xFF14141C),
                    Color(0xFF0B0B10))))
                .border(1.dp, Blood.copy(alpha = 0.55f),
                    RoundedCornerShape(28.dp))
                .padding(22.dp)) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(horizontalAlignment =
                        Alignment.CenterHorizontally) {
                        CrowAvatar(72)
                        Spacer(Modifier.height(12.dp))
                        Text("شنو اسمك؟", color = Bone,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text("حتى أناديك باسمك دائماً. تكدر " +
                            "تغيّره بعدين من الإعدادات.",
                            color = Dim, fontSize = 13.5.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp)
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(nameInput,
                            { nameInput = it },
                            Modifier.fillMaxWidth(),
                            label = { Text("اسمك") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Bone,
                                unfocusedTextColor = Bone,
                                focusedBorderColor = Blood,
                                unfocusedBorderColor =
                                    Blood.copy(alpha = 0.45f),
                                focusedLabelColor =
                                    Color(0xFFFF5C7A),
                                unfocusedLabelColor = Dim,
                                cursorColor = Blood,
                                focusedContainerColor = Panel2,
                                unfocusedContainerColor = Panel2))
                        Spacer(Modifier.height(18.dp))
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp)) {
                            Button(onClick = {
                                store.userName = "صديقي"
                                askName = false
                            }, modifier = Modifier.weight(1f)
                                .height(54.dp),
                                shape = RoundedCornerShape(27.dp),
                                colors = ButtonDefaults
                                    .buttonColors(containerColor =
                                        Color(0xFF2A2A32)),
                                border = BorderStroke(1.dp,
                                    Blood.copy(alpha = 0.7f))) {
                                Text("تخطي",
                                    color = Color(0xFFFF5C7A),
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold)
                            }
                            Button(onClick = {
                                val n = crow163CleanUserName(
                                    nameInput)
                                if (n.isNotBlank()) {
                                    store.userName = n
                                    askName = false
                                }
                            }, modifier = Modifier.weight(1f)
                                .height(54.dp),
                                shape = RoundedCornerShape(27.dp),
                                colors = ButtonDefaults
                                    .buttonColors(
                                        containerColor = Blood)) {
                                Text("حفظ", color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
    val messages = remember { mutableStateListOf<Msg>().apply {
        // 1.89: fake user bubbles the system sent itself
        // (auto-resume) never show again; work path unchanged.
        addAll(store.loadChat().filter { m ->
            crow189VisibleOnLoad(m.role, m.text) }.map { m ->
            if (m.role == "crow" && (m.text.contains("المجروح") || m.text.contains("Aram Aoyal")))
                m.copy(text = CROW_WELCOME) else m
        })
        if (isEmpty()) add(Msg("crow", CROW_WELCOME))
    } }
    var input by remember { mutableStateOf("") }
    // 1.99.66: measured composer-overlay height; the
    // message list pads exactly this + 8dp (was a fixed
    // 118dp leaving a big dead gap above the composer).
    var composerHeightDp1966 by remember {
        mutableStateOf(64) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("متصل") }
    // 1.73: real connectivity for Online/Offline in the header.
    var online173 by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            online173 = try {
                val cm = ctx.getSystemService(
                    android.content.Context.CONNECTIVITY_SERVICE)
                    as? android.net.ConnectivityManager
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasCapability(
                    android.net.NetworkCapabilities
                        .NET_CAPABILITY_INTERNET) == true
            } catch (e: Throwable) { false }
            kotlinx.coroutines.delay(3000)
        }
    }
    val activities = remember { mutableStateListOf<String>() }
    val lastActivityKey1971 = remember {
        object { var key: String = "" } }
    fun setActivity(key: String) {
        // 1.99.71: same activity repeated never rewrites
        // the task file / re-reads the task log.
        if (key == lastActivityKey1971.key &&
            status == CrowTaskState.header.value) return
        lastActivityKey1971.key = key
        // 1.28: header shows the CURRENT real activity only (derived
        // from the actual tool/step), linked to the one open task.
        activities.clear(); activities.add(key)
        CrowTaskState.progress(store, key)
        status = CrowTaskState.header.value
    }
    var approval by remember { mutableStateOf<Pair<String, String>?>(null) }
    var approvalDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var loginReq by remember { mutableStateOf<Pair<String, String>?>(null) }
    var loginDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var crashLog by remember { mutableStateOf(readCrashLog(ctx)) }
    var replyTo by remember { mutableStateOf<Msg?>(null) }
    var showVpn by remember { mutableStateOf(false) }
    var showTor by remember { mutableStateOf(false) }
    var showCaps by remember { mutableStateOf(false) }
    var showConnectorsPanel by remember {
        mutableStateOf(false) }
    // Connectors chat flow: «الموصلات» asked which one —
    // the next bare connector name enters it.
    var awaitingConnectorChoice by remember {
        mutableStateOf(false) }
    // Back from connector linking returns to the expanded
    // Connectors settings section with the chosen app.
    var connectorReturnId by remember { mutableStateOf("") }
    var settingsExpandConnectors by remember {
        mutableStateOf(false) }
    var lastComputerTask by remember { mutableStateOf(false) }
    // 1.31 popup computer (Aram's correction of 1.30 split): a small
    // floating window at the TOP of the main chat (~40%), chat stays
    // full-size underneath — never halves. Appears on his explicit
    // request or while Crow actually uses the computer for his task;
    // closes on «اغلقه»/✕. «حاسوبي» is a separate full screen.
    var splitOpen by remember { mutableStateOf(false) }
    var splitFraction by remember { mutableStateOf(0.45f) }
    var splitMax by remember { mutableStateOf("none") } // none|computer
    fun openSplit() {
        splitOpen = true; splitMax = "none"; screen = "chat"
        CrowPresence.popupOpen.value = true
    }
    fun closePopup() {
        splitOpen = false; splitMax = "none"
        CrowPresence.close()
    }
    // Agent actually using the computer (tool execution) or a play
    // request shows the popup; «اغلقه» from anywhere closes it.
    LaunchedEffect(CrowPresence.openNonce.value) {
        if (CrowPresence.openNonce.value > 0 && screen == "chat")
            splitOpen = true
    }
    LaunchedEffect(CrowPresence.closeNonce.value) {
        if (CrowPresence.closeNonce.value > 0) splitOpen = false
    }
    var workJob by remember { mutableStateOf<Job?>(null) }
    var pendingVpn by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingVpnSite by remember { mutableStateOf("") }
    var vpnPermLauncherRef by remember {
        mutableStateOf<androidx.activity.result.ActivityResultLauncher<Intent>?>(null) }
    // 1.99.63: coalesce persists — one debounced save of
    // the latest snapshot, never a full-chat save queued
    // per call while آرام sends (send hang root).
    // 1.99.71 heaviness root: a plain var inside the
    // composition is recreated on every recomposition,
    // so cancel() never cancelled the previous save and
    // full-chat saves piled up on IO while typing/sending.
    val persistJobRef = remember {
        object { var job: Job? = null } }
    fun persist() {
        val snapshot = messages.toList()
        persistJobRef.job?.cancel()
        persistJobRef.job =
            CrowBackground.scope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(250)
            store.saveChat(snapshot)
        }
    }
    // 1.96 pinned work plan (آرام voice spec): each finished
    // step replies to the pinned plan message itself with ✓,
    // its evidence and what remains; the pinned message text
    // updates in place. Tap on the pinned bar jumps to it.
    var planJump196 by remember { mutableStateOf(0) }
    // 1.99.5: × on the pinned bar unpins that plan (persisted
    // per plan id); the message stays, the plan keeps tracking.
    var unpinnedPlanId1995 by remember {
        mutableStateOf(store.plan196UnpinnedId) }
    LaunchedEffect(Unit) {
        crow19957Restore(store)
        Crow196PlanBridge.listener = { plan, newly ->
            CrowBackground.scope.launch(Dispatchers.Main) {
                val i = messages.indexOfFirst {
                    it.planId == plan.id }
                val planText = crow196PlanText(plan)
                if (i >= 0) messages[i] =
                    messages[i].copy(text = planText)
                newly.forEach { step ->
                    messages.add(Msg("crow",
                        crow196StepReply(plan, step),
                        quote = planText.take(600),
                        quoteRole = "crow"))
                }
                persist()
            }
        }
        // 1.99.9: real build-step progress messages restored.
        Crow1999Progress.listener = { line ->
            CrowBackground.scope.launch(Dispatchers.Main) {
                if (!crow141StopLatched(store) &&
                    crow1999ProgressIsNew(line,
                        messages.filter { it.role == "crow" }
                            .map { it.text })) {
                    messages.add(Msg("crow",
                        crow1999ProgressMessage(line)))
                    persist()
                }
            }
        }
        Crow196PlanBridge.failListener = { plan, reason ->
            CrowBackground.scope.launch(Dispatchers.Main) {
                val i = messages.indexOfFirst {
                    it.planId == plan.id }
                val planText = crow196PlanText(plan)
                if (i >= 0) messages[i] =
                    messages[i].copy(text = planText)
                messages.add(Msg("crow",
                    "تعثّرت إحدى مراحل المشروع: " +
                        reason.take(300) +
                        "\n" + crow199RemainingText(
                            plan.remaining()) + ".",
                    quote = planText.take(600),
                    quoteRole = "crow"))
                persist()
            }
        }
    }
    fun connectVpn(countryAr: String, countryEn: String,
                   openAfter: String = "") {
        if (CrowVpnController.busy.value) {
            val wait = "اتصال VPN جارٍ الآن يا آرام؛ أنتظر نتيجته وأرد عليك بها، أو قلّي «ألغي VPN»."
            if (messages.lastOrNull()?.text != wait) {
                messages.add(Msg("crow", wait)); persist()
            }
            return
        }
        val prep = android.net.VpnService.prepare(ctx)
        if (prep != null) {
            pendingVpn = countryAr to countryEn
            pendingVpnSite = openAfter
            messages.add(Msg("crow", "وافق على إذن VPN من Android مرة واحدة، وبعدها أكمل الاتصال بـ$countryAr بنفسي وأتحقق من IP."))
            persist()
            vpnPermLauncherRef?.launch(prep)
            return
        }
        scope.launch {
            val startMsg = "أفعّل VPN $countryAr بنفسي الآن دون بطاقة، وأبدّل الخوادم حتى يتغير IP فعلياً وأرد عليك بالنتيجة…"
            if (messages.lastOrNull()?.text != startMsg) messages.add(Msg("crow", startMsg))
            persist()
            val result = try {
                withContext(Dispatchers.IO) {
                    CrowVpnController.connectVerified(ctx, countryAr, countryEn)
                }
            } catch (e: Throwable) {
                stopCrowVpn(ctx)
                "تعثّر تفعيل VPN $countryAr (${e.message ?: e.javaClass.simpleName}) فأوقفته ورجع اتصالك طبيعياً، ولم أسمّه مفعّلاً."
            }
            if (VpnState.activeCountry.value.isNotBlank()) store.vpnCountry = countryAr
            else store.vpnCountry = ""
            // لا سكوت أبداً: النتيجة رسالة دائماً نجاحاً أو فشلاً،
            // ودون تكرار نفس الرسالة مرتين.
            if (messages.lastOrNull()?.text != result)
                messages.add(Msg("crow", result))
            persist()
            // موقع محظور طلبه آرام (تيليغرام مثلاً): يُفتح فوراً بعد
            // تحقق VPN على كمبيوتر الغراب.
            if (openAfter.isNotBlank() &&
                VpnState.activeCountry.value.isNotBlank()) {
                CrowBrowser.open(ctx, openAfter)
                CrowDesktopState.show("browser"); openSplit()
                messages.add(Msg("crow",
                    "فتحت لك الموقع بعد تفعيل VPN المتحقق: $openAfter"))
                persist()
            }
        }
    }
    vpnPermLauncherRef = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        val p = pendingVpn; pendingVpn = null
        if (result.resultCode == android.app.Activity.RESULT_OK && p != null)
            connectVpn(p.first, p.second, pendingVpnSite)
        else if (p != null) {
            messages.add(Msg("crow", "ما وافقت على إذن VPN من Android، فما اشتغل. وافق مرة واحدة وأكمل بنفسي."))
            persist()
        }
    }
    LaunchedEffect(CrowVpnController.eventNonce.value) {
        if (CrowVpnController.eventNonce.value >
                CrowVpnController.handledEventNonce &&
            CrowVpnController.event.value.isNotBlank()) {
            CrowVpnController.handledEventNonce =
                CrowVpnController.eventNonce.value
            store.vpnCountry = ""
            messages.add(Msg("crow", CrowVpnController.event.value)); persist()
        }
    }
    LaunchedEffect(CrowVpnController.requestNonce.value) {
        if (CrowVpnController.requestNonce.value >
                CrowVpnController.handledRequestNonce) {
            CrowVpnController.handledRequestNonce =
                CrowVpnController.requestNonce.value
            CrowVpnController.requestedCountry.value?.let { connectVpn(it.first, it.second) }
        }
    }
    fun stopWork() {
        // 1.41 root: latch FIRST (durable), then cancel — the dying
        // loop's last session save can no longer resurrect a resume
        // checkpoint, and no later turn/proactive/resume path can
        // reopen what Aram stopped. Popup closes, header idle.
        crow141LatchStop(store, "أوقف آرام المهمة بنفسه")
        // 1.99.71: stop closes the GitHub gate always,
        // not only when its session was the active one.
        Crow19966GithubGate.clear()
        Crow154Inbox.clear()
        // 1.99.23/65: plan bar AND plan bubbles die with
        // the stop; connector session ends, window closes.
        messages.removeAll { it.kind == "plan196" || it.pinned }
        crow19957Exit(store, silent = true)
        splitOpen = false
        // 1.47: stop parks the tracked plan stopped too — it
        // never auto-resumes behind آرام's back.
        crow147LoadPlan(store)?.let {
            it.status = "stopped"; crow147SavePlan(store, it) }
        workJob?.cancel(); workJob = null
        approvalDeferred?.complete(false); approval = null
        loginDeferred?.complete(false); loginReq = null
        LiveWork.stop()
        CrowBrowser.userControl.value = false
        CrowBrowser.mouseLabel.value = ""
        closePopup()
        busy = false; activities.clear(); status = "متصل"
        CrowTaskState.fail(store, "أوقف آرام المهمة بنفسه")
        CrowTaskState.idle()
        store.pendingTask = ""; store.clearCheckpoint()
        CrowWorkService.stop(ctx)
        // 1.49: claim stopped ONLY after verifying the real UI
        // state (Aram screenshot: claim sent, window/header/mouse
        // still running). Force once more, then honest either way.
        if (!crow149StopVerified(busy, CrowPresence.popupOpen.value,
                splitOpen, CrowTaskState.header.value,
                crow141StopLatched(store))) {
            closePopup(); busy = false; activities.clear()
            CrowTaskState.idle(); status = "متصل"
            CrowBrowser.mouseLabel.value = ""
        }
        val verified = crow149StopVerified(busy,
            CrowPresence.popupOpen.value, splitOpen,
            CrowTaskState.header.value, crow141StopLatched(store))
        val stopMsg149 = if (verified) crow141StoppedReply()
            else "حاولت أوقف كل شيء يا آرام وبعد أكو شي ظاهر؛ " +
                "أغلق النافذة بـ✕ وأصلحها، ما أدّعي إيقاف ما تحقق."
        if (!crow149IsDuplicateReply(stopMsg149,
                messages.filter { it.role == "crow" }.map { it.text }))
            messages.add(Msg("crow", stopMsg149))
        persist()
    }
    // No programmatic card opening: VPN/Tor interfaces open ONLY on
    // Aram's explicit «فعّل VPN»/«فعّل Tor» in chat (see send()).

    // 1.72: several images (or files) pending at once, sent as
    // one grouped message like Aram's Muse chat.
    var pendingAttachments by remember {
        mutableStateOf<List<Pair<File, String>>>(emptyList()) }
    val pendingFile: File? =
        pendingAttachments.firstOrNull()?.first
    val pendingMime: String =
        pendingAttachments.firstOrNull()?.second ?: ""
    // One copy-in path for every picked item; each + menu option opens
    // only its own place (camera / photos only / videos only / files).
    fun handlePicked(uri: Uri?) {
        if (uri != null) scope.launch(Dispatchers.IO) {
            try {
                var name = "attachment"; var size = -1L
                ctx.contentResolver.query(uri, null, null, null, null)?.use { cur ->
                    if (cur.moveToFirst()) {
                        val ni = cur.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val si = cur.getColumnIndex(OpenableColumns.SIZE)
                        if (ni >= 0) name = cur.getString(ni) ?: name
                        if (si >= 0) size = cur.getLong(si)
                    }
                }
                val mime = ctx.contentResolver.getType(uri) ?: "application/octet-stream"
                if (size > 200L * 1024 * 1024) {
                    withContext(Dispatchers.Main) { status = "المرفق أكبر من 200MB" }
                    return@launch
                }
                val inbox = File(store.computer, "workspace/inbox").apply { mkdirs() }
                val dest = File(inbox, "${System.currentTimeMillis()}_" +
                    name.replace(Regex("[^A-Za-z0-9._\\-]"), "_").take(70))
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { input.copyTo(it) }
                }
                if (dest.length() > 200L * 1024 * 1024) { dest.delete()
                    withContext(Dispatchers.Main) { status = "المرفق أكبر من 200MB" }; return@launch }
                withContext(Dispatchers.Main) {
                    pendingAttachments = (pendingAttachments +
                        (dest to mime)).take(CROW172_MAX_IMAGES) }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) { status = "تعذّر إرفاق الملف" }
            }
        }
    }
    val filesPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { handlePicked(it) }
    val photosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(
            CROW172_MAX_IMAGES)) { uris ->
        uris.forEach { handlePicked(it) } }
    val videosPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(
            CROW172_MAX_IMAGES)) { uris ->
        uris.forEach { handlePicked(it) } }
    var cameraFile by remember { mutableStateOf<File?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()) { ok ->
        val f = cameraFile; cameraFile = null
        if (ok && f != null && f.exists() && f.length() > 0) {
            pendingAttachments = pendingAttachments +
                (f to "image/jpeg")
        } else try { f?.delete() } catch (e: Throwable) { }
    }
    fun launchCamera() {
        try {
            val inbox = File(store.computer, "workspace/inbox")
                .apply { mkdirs() }
            val dest = File(inbox, "${System.currentTimeMillis()}_camera.jpg")
            cameraFile = dest
            cameraLauncher.launch(FileProvider.getUriForFile(
                ctx, "com.thecrow.app.files", dest))
        } catch (e: Throwable) { status = "تعذّر فتح الكاميرا" }
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) try {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        } catch (e: Throwable) { logHandledError(ctx, "notif-permission", e) }
    }

    // 1.89: internalSystem turns (auto-resume and any self-system
    // instruction) run exactly as before inside the agent, but
    // never show or persist a fake user bubble as if آرام sent it.
    fun send(internalSystem: Boolean = false) {
        val text = input.trim()
        // 1.99.71 (آرام: تعطيل فتح GitHub نهائياً إلا
        // بطلب مباشر أو ابني تطبيق): the GitHub gate is
        // scoped to THIS turn — a stale allowance from an
        // earlier build/direct order never opens GitHub
        // again on a messaging/continue/talk turn. Only
        // an internal continuation of that same build
        // keeps it.
        if (!crow19971GithubGateForTurn(text,
                internalSystem,
                Crow19966GithubGate.allowedReason))
            Crow19966GithubGate.clear()
        // 1.99.63: clear the composer at once — routing
        // checks below never leave آرام staring at his
        // unsent text (send hang feel).
        if (text.isNotEmpty()) input = ""
        val atts = pendingAttachments
        val att = atts.firstOrNull()?.first
        val attMime = atts.firstOrNull()?.second ?: ""
        // 1.62: the exact message آرام replied to travels with his
        // sent bubble (quote) and into the agent prompt, busy or not.
        val replyTarget = replyTo; replyTo = null
        fun userMsg(t: String, kind: String = "text",
                    file: String = "", mime: String = "",
                    files: List<String> = emptyList(),
                    mimes: List<String> = emptyList()) = Msg("user", t,
            kind = kind, file = file, mime = mime,
            files = files, mimes = mimes,
            quote = replyTarget?.let { crow162QuoteText(it).take(600) } ?: "",
            quoteRole = replyTarget?.role ?: "")
        fun addUser(m: Msg) {
            if (crow189ShowsUserBubble(internalSystem)) {
                messages.add(m); persist() } }
        // Enter a linked connector session live (shared by
        // the use-order, the «الموصلات» flow and the panel).
        fun enterConnector(c: Crow19954Connector) {
            awaitingConnectorChoice = false
            // Direct user entry is one of only two ways
            // GitHub may open (آرام fixed rule).
            if (c.id == "github")
                Crow19966GithubGate.allow("direct-order")
            val entered = crow19957Enter(store, c)
            // Its OWN private environment + window identity,
            // never the shared web browser.
            CrowBrowser.switchEnv(ctx, c.id)
            CrowPresence.show("connector:" + c.id,
                byAgentUse = true)
            CrowPresence.liveLabel.value = crow157Isolate(
                "Using " + c.name)
            splitOpen = true
            scope.launch { CrowBrowser.open(ctx, c.homeUrl) }
            messages.add(Msg("crow", entered)); persist()
        }
        // 1.99.62 (آرام): an app-build order auto-connects
        // the GitHub connector right after the plan is
        // posted and says so explicitly in a message below
        // it; Using GitHub shows while building.
        fun autoConnectGithubForBuild() {
            // Only ever called for a true app-build order:
            // the second of آرام's two GitHub cases.
            Crow19966GithubGate.allow("app-build-order")
            val gh = crow19954Connector("github") ?: return
            if (crow19954IsConnected(store, gh)) {
                crow19957Enter(store, gh)
                CrowBrowser.switchEnv(ctx, "github")
                LiveWork.currentUsing.value = "Using GitHub"
                CrowPresence.show("connector:github",
                    byAgentUse = true)
                CrowPresence.liveLabel.value =
                    crow157Isolate("Using GitHub")
                // 1.99.67: auto-connect never loads/opens
                // the GitHub page itself; the Using GitHub
                // badge tap (or build monitoring through
                // the gate) is what shows it.
                messages.add(Msg("crow",
                    "شغّلت موصّل " + crow157Isolate("GitHub") +
                    " تلقائياً يا آرام واتصلت به، وأبني " +
                    "تطبيقك داخله الآن وتظهر شارة " +
                    crow157Isolate("Using GitHub") + "."))
            } else {
                messages.add(Msg("crow",
                    "موصّل " + crow157Isolate("GitHub") +
                    " غير مربوط بعد يا آرام، فما أقدر " +
                    "أتصل به تلقائياً؛ اربطه من الإعدادات > " +
                    crow157Isolate("Connectors") +
                    " وسجّل دخولك بنفسك مرة واحدة، وبعدها " +
                    "يتصل وحده مع كل بناء. أكمل طلبك بما " +
                    "هو متاح الآن وأرجع بالدليل."))
            }
            persist()
        }
        // 1.99.57/58: connector EXIT order is FIRST in
        // send() — before credentials, close, stop latch,
        // progress, busy side-chat and app-order routing —
        // so leaving a session can never be swallowed.
        if (!internalSystem && text.isNotEmpty() &&
                crow141IsStopRequest(text)) {
            input = ""; awaitingConnectorChoice = false
            addUser(userMsg(text)); persist()
            stopWork(); return
        }
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                crow19963ExitIntent(text)) {
            input = ""; awaitingConnectorChoice = false
            addUser(userMsg(text)); persist()
            messages.add(Msg("crow", crow19957Exit(store)))
            persist(); return
        }
        // 1.99.62 addition (آرام video): «توقف» stops
        // EVERYTHING at once — before connectors word,
        // credentials, busy side-chat and any plan routing;
        // repeated stop never reopens anything.
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                crow141IsStopRequest(text)) {
            input = ""
            addUser(userMsg(text)); persist()
            stopWork(); return
        }
        // 1.99.62 addition: questions/ordinary talk are
        // answered as talk at once — never a new work plan,
        // never swallowed by a running task. Connector
        // command questions get the deterministic list.
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                crow19962IsQuestionTalk(text) &&
                (Crow19957Session.isActive() ||
                    "موصل" in text || "اوامر" in text ||
                    "تنفذ" in text)) {
            input = ""
            addUser(userMsg(text)); persist()
            messages.add(Msg("crow",
                crow19962ConnectorCommandsAnswer(
                    Crow19957Session.activeName.value)))
            persist(); return
        }
        // Delete pinned plan messages + plan bar state,
        // deterministically; the plan never reopens.
        if (!internalSystem && att == null &&
                text.isNotEmpty()) {
            val pinnedContext = messages.any {
                it.pinned || it.kind == "plan196" } ||
                store.plan196 != null ||
                replyTarget?.pinned == true ||
                messages.takeLast(8).any {
                    "مثبت" in it.text }
            if (crow19958IsDeletePinned(text,
                    pinnedContext)) {
                input = ""
                addUser(userMsg(text)); persist()
                val oldPlanId = store.plan196?.id ?: ""
                val removed = messages.count {
                    it.pinned || it.kind == "plan196" ||
                        (oldPlanId.isNotBlank() &&
                            it.planId == oldPlanId) }
                messages.removeAll {
                    it.pinned || it.kind == "plan196" ||
                        (oldPlanId.isNotBlank() &&
                            it.planId == oldPlanId) }
                store.plan196 = null
                if (oldPlanId.isNotBlank()) {
                    unpinnedPlanId1995 = oldPlanId
                    store.plan196UnpinnedId = oldPlanId
                }
                messages.add(Msg("crow",
                    if (removed > 0 || oldPlanId.isNotBlank())
                        "حذفت الرسائل المثبتة يا آرام ✓ " +
                        "وشلت شريط الخطة المثبتة نهائياً، " +
                        "وما راح ترجع تنفتح."
                    else "ما عندي رسائل مثبتة هسه يا آرام؛ " +
                        "الشريط المثبت فارغ أصلاً."))
                persist(); return
            }
        }
        // «الموصلات» — luxury panel/card of the enabled/
        // linked connectors + which one to use; the next
        // bare connector name enters it. Before app-order.
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                crow19958IsConnectorsWord(text)) {
            input = ""
            addUser(userMsg(text)); persist()
            val linked = crow19957LinkedConnectors(store)
            awaitingConnectorChoice = linked.isNotEmpty()
            showConnectorsPanel = true
            messages.add(Msg("crow",
                if (linked.isEmpty())
                    "✦ الموصلات\nما عندك موصّل مربوط بعد " +
                    "يا آرام — اربط واحداً من الإعدادات > " +
                    crow157Isolate("Connectors") +
                    " وسجّل دخولك بنفسك مرة واحدة، " +
                    "وبعدها أستعمله فوراً."
                else "✦ الموصلات المربوطة\n" +
                    linked.joinToString("\n") { c ->
                        val acc = crow19958AccountName(
                            store, c)
                        "• " + crow157Isolate(c.name) +
                            (if (acc.isNotBlank()) " — " +
                                crow157Isolate(acc)
                            else " ✓") } +
                    "\nأي موصّل تريد أستعمل يا آرام؟ " +
                    "اكتب اسمه وحده أو اضغطه بالخانة."))
            persist(); return
        }
        // Answer to the connectors question: a bare linked
        // connector name activates/enters it at once.
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                awaitingConnectorChoice) {
            val bare = crow19958BareConnector(text,
                CROW19954_CONNECTORS)
            if (bare != null) {
                input = ""
                addUser(userMsg(text)); persist()
                showConnectorsPanel = false
                if (crow19954IsConnected(store, bare))
                    enterConnector(bare)
                else messages.add(Msg("crow",
                    crow157Isolate(bare.name) +
                    " غير مربوط بعد يا آرام — اربطه من " +
                    "الإعدادات > " +
                    crow157Isolate("Connectors") +
                    " وسجّل دخولك بنفسك مرة واحدة، أو " +
                    "اكتب اسم موصّل مربوط ثاني."))
                persist(); return
            }
            // Any other next message cancels the question
            // and flows on normally — never trapped.
            awaitingConnectorChoice = false
        }
        // 1.34: new agent email/password from chat updates the
        // encrypted settings itself; values never reach history,
        // memory, logs or the model — only the sanitized text does.
        if (att == null && text.isNotEmpty()) {
            crow134ApplyCredentialUpdate(store, text)?.let { r ->
                input = ""
                addUser(userMsg( r.sanitizedText)); persist()
                messages.add(Msg("crow", r.confirmation)); persist()
                return
            }
        }
        // 1.34: «اغلقه» works even while Crow is busy — it must never
        // queue behind a running task or be answered by the model.
        if (att == null && text.isNotEmpty() && isComputerCloseRequest(text)) {
            input = ""
            addUser(userMsg( text)); persist()
            closePopup()
            val verifiedClosed = !splitOpen && !CrowPresence.popupOpen.value
            messages.add(Msg("crow", if (verifiedClosed)
                "أغلقت نافذة الكمبيوتر يا آرام، وتأكدت إنها انغلقت فعلاً."
                else "حاولت أغلق النافذة بس بعدها ظاهرة يا آرام؛ اضغط ✕ جواها وأصلحها."))
            persist(); return
        }
        // 1.41: «توقف» / «لا تراسل احد» in any phrasing stops
        // everything at once, busy or not — Aram's live case: the
        // first stop set busy=false, so «لا تراسل احد» entered as a
        // new turn and routing reopened DeepSeek. Stop is handled
        // here, latched, and never reaches the model or the loop.
        if (att == null && text.isNotEmpty() &&
            crow141IsStopRequest(text)) {
            input = ""
            addUser(userMsg( text)); persist()
            stopWork(); return
        }
        // 1.44: progress question («اين وصلت بعملك») is answered
        // from live state at once — busy or not — and NEVER read
        // as «أوقف» (Aram live: it stopped his whole build).
        if (att == null && text.isNotEmpty() &&
            crow144ProgressQuestion(text)) {
            input = ""
            addUser(userMsg( text)); persist()
            val lastStep = LiveWork.steps.lastOrNull()
            val plan147 = crow147PlanSummary(store)
            val pinned19955 = store.plan196
            val where = when {
                pinned19955 != null ->
                    "هدفك المثبت يا آرام: «" +
                    pinned19955.goal.take(160) + "» — " +
                    pinned19955.appName + "، أنجزت " +
                    pinned19955.done.size + " من " +
                    CROW196_PLAN_STEPS.size + " مراحل (" +
                    pinned19955.status + ")" +
                    (pinned19955.repo.takeIf { it.isNotBlank() }
                        ?.let { "، المستودع $it" } ?: "") +
                    ". أكمل وأرجع بالدليل."
                plan147.isNotBlank() ->
                    "بعدني على خطتك المتتبعة يا آرام وما وقفت: " +
                    plan147 + ". أكمل بالتسلسل وأرجع بالدليل."
                busy -> "بعدني شغال على مهمتك يا آرام وما " +
                    "وقفت: ${CrowTaskState.header.value}" +
                    (lastStep?.let {
                        " — آخر خطوة: ${it.title}" } ?: "") +
                    ". أكمل وأرجع لك بالنتيجة والدليل."
                store.openTaskText.isNotBlank() ->
                    "مهمتك مفتوحة عندي: «" +
                    store.openTaskText.take(160) +
                    "» وآخر حالة: ${CrowTaskState.header.value}. " +
                    "قل «واصل» وأكملها فوراً."
                else -> "ما عندي مهمة جارية هسه يا آرام؛ " +
                    "آخر حالة: ${CrowTaskState.header.value}. " +
                    "اطلب وأنفّذ فوراً."
            }
            messages.add(Msg("crow", where)); persist()
            return
        }
        // 1.99.57: connector use-order / outside-request
        // refusal (exit already handled FIRST above).
        if (!internalSystem && att == null &&
                text.isNotEmpty()) {
            val useConn = crow19957UseOrder(text)
            if (useConn != null) {
                input = ""
                addUser(userMsg(text)); persist()
                if (!crow19954IsConnected(store, useConn)) {
                    messages.add(Msg("crow",
                        useConn.name + " غير مربوط بعد يا " +
                        "آرام — اربطه من الإعدادات > موصلات " +
                        "التطبيقات وسجّل دخولك بنفسك مرة " +
                        "واحدة، وبعدها أستعمله فوراً."))
                } else enterConnector(useConn)
                persist(); return
            }
            if (Crow19957Session.isActive() &&
                crow19957OutsideRequest(text,
                    Crow19957Session.activeId.value)) {
                input = ""
                addUser(userMsg(text)); persist()
                messages.add(Msg("crow", crow19957Refusal(
                    Crow19957Session.activeName.value)))
                persist(); return
            }
        }
        // In-session message: the live computer screen
        // shows on EVERY turn inside a connector session,
        // titled with the real app name.
        if (!internalSystem && att == null &&
                text.isNotEmpty() &&
                Crow19957Session.isActive()) {
            CrowPresence.show("connector:" +
                Crow19957Session.activeId.value,
                byAgentUse = false)
            CrowPresence.liveLabel.value = crow157Isolate(
                "Using " + Crow19957Session.activeName.value)
            // 1.99.65: window opens on badge tap / explicit
            // show only, never over every chat turn.
        }
        // 1.54: Aram messages Crow WHILE he works — answered at
        // once from his actual live state, task never stopped or
        // corrupted; a new instruction joins the running task.
        if (busy && att == null && text.isNotEmpty()) {
            input = ""
            addUser(userMsg( text)); persist()
            // 1.96: an app order while busy joins the running
            // task deterministically — no model questions.
            // 1.99.66: messaging/connector orders outrank
            // app-build even while busy («راسل @ro_gy» inside
            // Telegram opened a Nova plan + Using GitHub).
            if (!crow19963MessagingIntent(text) &&
                !crow19971ContinueConversationIntent(text) &&
                !crow19971BareContinue(text) &&
                crow19957UseOrder(text) == null &&
                crow187IsAppOrder(text, messages.takeLast(8)
                    .joinToString("\n") { it.text })) {
                // 1.99.55 root fix: a NEW app order while busy
                // cancels the old plan/goal/job outright and
                // starts alone — never queued into the old
                // task (Velora/Echo 0/5 root).
                Crow149Epoch.bump()
                workJob?.cancel(); workJob = null
                busy = false; activities.clear()
                crow19946CancelOldPlanForNewOrder(store, text)
                val uBusy = crow187Understand(text, "")
                val planBusy = Crow196Plan(
                    id = "plan-" + System.currentTimeMillis(),
                    goal = text,
                    appName = crow19946CanonicalName(text,
                        uBusy.appName),
                    generation = System.currentTimeMillis())
                store.plan196 = planBusy
                messages.removeAll {
                    it.kind == "plan196" || it.pinned }
                messages.add(Msg("crow",
                    crow196PlanText(planBusy),
                    kind = "plan196", pinned = true,
                    planId = planBusy.id))
                messages.add(Msg("crow",
                    "ألغيت الخطة القديمة يا آرام وبدأت طلبك " +
                    "الجديد وحده دون أسئلة؛ أرجع لك بالدليل."))
                persist()
                autoConnectGithubForBuild()
                scope.launch {
                    kotlinx.coroutines.delay(400)
                    input = text
                    send(internalSystem = true)
                }
                return
            }
            // 1.99.65: a messaging order while busy EXECUTES
            // (cancels the running job and runs the social
            // loop), never answered as side-talk.
            if (crow19963MessagingIntent(text)) {
                Crow149Epoch.bump()
                workJob?.cancel(); workJob = null
                busy = false; activities.clear()
                scope.launch {
                    kotlinx.coroutines.delay(300)
                    input = text
                    send(internalSystem = true)
                }
                return
            }
            // 1.99.55: guardian/idea/work questions while busy
            // are answered deterministically from the ledger
            // and pinned goal, never by the model.
            val deterministicBusy = when {
                crow19949IsGuardianMention(text) ->
                    crow19949GuardianAnswer(store)
                crow19950IsIdeaQuestion(text) ->
                    crow19950IdeaAnswer(store)
                crow19951IsWorkQuestion(text) ->
                    crow19951WorkAnswer(store)
                else -> null }
            if (deterministicBusy != null) {
                messages.add(Msg("crow", deterministicBusy))
                persist(); return
            }
            // 1.99.70 (آرام: لازم يفهم الأوامر كلها
            // وينفذ كلشي أرسله له): an explicit order /
            // correction while busy EXECUTES, joining the
            // running task — never side-talk claiming
            // completion («لازم تنتظر 30 ثانية» was
            // answered «انتظرت» with nothing executed).
            if (crow19970IsExplicitOrder(text)) {
                Crow149Epoch.bump()
                workJob?.cancel(); workJob = null
                busy = false; activities.clear()
                val original1970 = store.openTaskText
                    .trim()
                val combined1970 =
                    if (original1970.isNotBlank() &&
                        original1970 != text)
                        "تصحيح/أمر إضافي من آرام أثناء " +
                            "الشغل نفّذه الآن: " + text +
                            "\nالمهمة الأصلية: " +
                            original1970
                    else text
                scope.launch {
                    kotlinx.coroutines.delay(300)
                    input = combined1970
                    send(internalSystem = true)
                }
                return
            }
            scope.launch {
                val answer = try {
                    withContext(Dispatchers.IO) { agent.sideChat(
                        crow162ReplyPrompt(replyTarget, text)) }
                } catch (e: Throwable) {
                    crow154SideFallback(crow154LiveSnapshot(
                        CrowTaskState.header.value,
                        LiveWork.currentTitle.value,
                        LiveWork.steps.map { it.title },
                        LiveWork.terminal.value,
                        crow147PlanSummary(store)),
                        crow154SideKind(text))
                }
                messages.add(Msg("crow", answer)); persist()
            }
            return
        }
        // 1.99.70: an attachment order while busy is
        // never swallowed — it executes joining the
        // running task (attachments stay pending for
        // the internal resend).
        if (busy && att != null) {
            addUser(userMsg(text, kind = "attachment",
                file = att.absolutePath, mime = attMime,
                files = atts.map { it.first.absolutePath },
                mimes = atts.map { it.second }))
            persist()
            Crow149Epoch.bump()
            workJob?.cancel(); workJob = null
            busy = false; activities.clear()
            scope.launch {
                kotlinx.coroutines.delay(300)
                input = text
                send(internalSystem = true)
            }
            return
        }
        if ((text.isEmpty() && att == null) || busy) {
            replyTo = replyTarget; return }
        // 1.49: a new message does NOT by itself reopen the
        // computer after a stop. Only Aram's new explicit order
        // clears the latch + window suppression; ordinary talk
        // after «توقف» is answered in words, window stays shut.
        if (crow141StopLatched(store)) {
            if (crow149MayResume(text, messages.takeLast(8)
                    .joinToString("\n") { it.text }, att != null)) {
                crow141ClearStopLatch(store)
                CrowPresence.allowAgentShow()
            }
        } else CrowPresence.allowAgentShow()
        input = ""; pendingAttachments = emptyList()
        // 1.29: screenshot gate resets every turn; only an explicit
        // request in THIS message may send one.
        ScreenshotGate.beginTurn(text)
        lastComputerTask = explicitComputerRequest(text)
        replyTo = null
        val replyPrompt = crow162ReplyPrompt(replyTarget, text)
        // «أوقف الأغنية/الفيديو» يوقف المشغّل فعلاً فوراً.
        if (att == null && isPlaybackStopRequest(text)) {
            addUser(userMsg( text)); persist()
            CrowPlayback.stop()
            messages.add(Msg("crow", "أوقفت التشغيل يا آرام ⏸"))
            persist(); return
        }
        // Explicit open («افتح كمبيوترك/يوتيوب/جيميل») shows the popup
        // at once; a play request shows YouTube while it resolves.
        if (att == null && isYoutubePlayRequest(text)) {
            crow141ClearStopLatch(store)
            CrowPresence.show("youtube", byAgentUse = false)
        } else if (att == null && explicitComputerRequest(text)) {
            crow141ClearStopLatch(store)
            val app = computerAppForRequest(text) ?: ""
            CrowPresence.show(app, byAgentUse = false)
            val onlyOpen = text.length <= 45 && listOf("شغل", "شغّل",
                "ابحث", "سجل", "ادخل", "نزّل", "حمل").none {
                text.lowercase().contains(it) }
            if (onlyOpen) {
                addUser(userMsg( text)); persist()
                messages.add(Msg("crow",
                    "فتحت لك الكمبيوتر بالنافذة المنبثقة بالأعلى يا آرام — " +
                    "المحادثة باقية جواه، وقلّي «اغلقه» وأغلقه."))
                persist(); return
            }
        }
        // سكرين دقيق بطلب آرام: يُلتقط فوراً ويُرسل صورة حقيقية.
        // 1.34: a screenshot OF a named external place goes to the
        // agent: it opens that place, verifies the page matches the
        // request, then screenshots — never our chat instead.
        val shotTarget = if (att == null &&
            !screenshotNamesExternalPlace(text))
            isScreenshotRequest(text) else null
        if (shotTarget != null) {
            addUser(userMsg( text)); persist()
            scope.launch {
                val result = try {
                    crow126Tool(store, "screenshot",
                        org.json.JSONObject().put("target", shotTarget),
                        { _, _ -> true }) { media ->
                        messages.add(Msg("crow", media.note,
                            file = media.file.absolutePath,
                            mime = mimeFor(media.file.name)))
                    } ?: "تعذّر السكرين."
                } catch (e: Throwable) {
                    "تعذّر السكرين: ${e.message ?: e.javaClass.simpleName}"
                }
                messages.add(Msg("crow", result)); persist()
            }
            return
        }
        // Real local systems first. VPN card ONLY on explicit «فعّل VPN»;
        // mentioning VPN goes to the agent normally.
        val low = text.lowercase()
        val vpnIntent = if (att == null) parseVpnIntent(text) else null
        if (vpnIntent != null) {
            addUser(userMsg( text)); persist()
            when (vpnIntent.action) {
                "stop" -> { messages.add(Msg("crow", stopCrowVpn(ctx))); store.vpnCountry = "" }
                "check" -> scope.launch {
                    messages.add(Msg("crow", "🛡️ تحقق VPN\n" + withContext(Dispatchers.IO) { vpnCheck() })); persist()
                }
                else -> if (vpnIntent.countryAr.isNotBlank())
                    connectVpn(vpnIntent.countryAr, vpnIntent.countryEn,
                        blockedSiteUrl(text))
                else showVpn = true
            }
            persist(); return
        }
        // Tor interface ONLY on explicit «فعّل Tor»; mentioning Tor/tor in
        // speech goes to the agent normally and opens nothing.
        val torIntent = if (att == null) parseTorIntent(text) else null
        val onionUrl = if (att == null) extractUrl(text) else null
        if (torIntent != null || (onionUrl != null && onionUrl.contains(".onion") &&
                listOf("افتح", "اجلب", "تصفح", "fetch").any { low.contains(it) })) {
            addUser(userMsg( text)); persist()
            when {
                onionUrl != null && listOf("افتح", "اجلب", "تصفح", "fetch")
                    .any { low.contains(it) } -> scope.launch {
                    messages.add(Msg("crow", withContext(Dispatchers.IO) {
                        torFetch(onionUrl, ctx) })); persist()
                }
                torIntent?.action == "stop" ->
                    messages.add(Msg("crow", EmbeddedTor.stop(ctx)))
                torIntent?.action == "check" -> scope.launch {
                    messages.add(Msg("crow", withContext(Dispatchers.IO) {
                        ensureTorAutonomously(ctx, "للتحقق") })); persist()
                }
                else -> showTor = true // «فعّل Tor» الصريح وحده يفتح الواجهة
            }
            persist(); return
        }
        // «استعرض شاشة كمبيوترك» = الشاشة المفتوحة حالياً فقط بالنافذة
        // المنبثقة (1.32)، لا سطح المكتب كله ولا جدول نصي/لقطة قديمة.
        if (att == null && isDesktopShowRequest(text)) {
            addUser(userMsg( text)); persist()
            openSplit()
            messages.add(Msg("crow",
                "هذه الشاشة المفتوحة بكمبيوتري هسه قدامك يا آرام بالنافذة المنبثقة، وقلّي «اغلقه» وأغلقها."))
            persist(); return
        }
        // Capabilities / system-status showcase: a real luxury card with
        // tool icons and live enabled state, not a text list from the model.
        if (att == null && text.length <= 70 && listOf(
                "قدراتك", "شنو تقدر", "ماذا تستطيع", "حالة النظام", "حالة الغراب",
                "أدواتك المفعلة", "الادوات المفعلة", "استعرض قدرات", "عرض القدرات",
                "شنو عندك أدوات", "system status", "your capabilities"
            ).any { low.contains(it) }) {
            addUser(userMsg( text)); persist(); showCaps = true; return
        }
        if (att == null) parseSchedule(text)?.let { sched ->
            if (listOf("جدول", "جدولة", "ذكرني", "ذكّرني", "تذكير").any { low.contains(it) } ||
                Regex("الساعة\\s*\\d").containsMatchIn(text)) {
                addUser(userMsg( text))
                store.saveSchedule(sched); enqueueSchedule(ctx, sched)
                messages.add(Msg("crow",
                    "⏰ بطاقة جدولة\nالمهمة: ${sched.task}\nالموعد: ${scheduleLabel(sched.atMillis)}\n" +
                    "حُفظت بذاكرتي وجُدولت فعلياً؛ أنفذها بالتوقيت وأشعرك بالنتيجة.",
                    kind = "schedule"))
                persist(); return
            }
        }
        // 1.66: an attachment goes empty unless آرام typed words
        // himself — no invented caption; analysis stays internal.
        addUser(userMsg( crow166AttachmentCaption(text),
            kind = if (att == null) "text" else "attachment",
            file = att?.absolutePath ?: "", mime = attMime,
            files = atts.map { it.first.absolutePath },
            mimes = atts.map { it.second })); persist()
        // 1.96: an app order posts the numbered luxury work
        // plan PINNED in the chat (Telegram-style) before work
        // starts; steps check off on real evidence only.
        if (att == null && !internalSystem &&
            !crow19963MessagingIntent(text) &&
            !crow19971ContinueConversationIntent(text) &&
            !crow19971BareContinue(text) &&
            crow19957UseOrder(text) == null &&
            crow187IsAppOrder(text, messages.takeLast(8)
                .joinToString("\n") { it.text })) {
            // 1.99.47: new app order cancels the old pinned
            // plan + goal; the new goal starts alone.
            crow19946CancelOldPlanForNewOrder(store, text)
            val u196 = crow187Understand(text, messages.takeLast(8)
                .joinToString("\n") { it.text })
            val plan196 = Crow196Plan(
                id = "plan-" + System.currentTimeMillis(),
                goal = text,
                appName = crow19946CanonicalName(text,
                    u196.appName),
                generation = System.currentTimeMillis())
            store.plan196 = plan196
            messages.removeAll {
                it.kind == "plan196" || it.pinned }
            messages.add(Msg("crow", crow196PlanText(plan196),
                kind = "plan196", pinned = true,
                planId = plan196.id))
            persist()
            autoConnectGithubForBuild()
        }
        busy = true; activities.clear(); LiveWork.start(text)
        CrowTaskState.start(store, text)
        // 1.49: direct ordinary talk shows «يكتب» from the first
        // moment, never «يفكّر»; thinking only for real work.
        setActivity(if (crow149DirectAnswer(text,
                messages.takeLast(8).joinToString("\n") { it.text },
                att != null)) "writing" else "thinking")
        CrowBrowser.userControl.value = false // Crow drives his computer by default
        store.pendingTask = text; store.saveCheckpoint(text, 0)
        store.recentRequests = (text + "\n" + store.recentRequests).take(2000); scheduleProactive(ctx)
        CrowWorkService.start(ctx, working = true)
        val turnEpoch149 = Crow149Epoch.current
        workJob = CrowBackground.scope.launch {
            var reply = "تعثّرت لحظة. أعد الإرسال يا سيدي."
            val codeFiles = mutableListOf<CreatedMedia>()
            try {
                val history = if (internalSystem) messages.toList()
                    else messages.dropLast(1)
                reply = withContext(Dispatchers.IO) {
                    agent.run(history, replyPrompt,
                        approval = { title, detail ->
                            // Auto-approval on: act directly, card never
                            // shows — except a 1.65 gate card, which
                            // always shows so آرام decides the gate.
                            if (!crow165IsGateCardTitle(title) &&
                                !shouldShowApproval(store.approveAlways)) true
                            else withContext(Dispatchers.Main) {
                                setActivity("waiting-approval")
                                CrowNotify.done(ctx, "قرار يحتاج موافقتك: $title")
                                val d = CompletableDeferred<Boolean>(); approvalDeferred = d
                                approval = title to detail; d.await() } },
                        login = { url, reason -> withContext(Dispatchers.Main) {
                            setActivity("waiting-login")
                            val d = CompletableDeferred<Boolean>(); loginDeferred = d
                            loginReq = url to reason; d.await() } },
                        onEvent = { ev -> CrowBackground.scope.launch(Dispatchers.Main) {
                            // 1.49: dead-epoch events never resurrect
                            // the busy header after Aram's stop.
                            if (Crow149Epoch.isCurrent(turnEpoch149) &&
                                !crow141StopLatched(store))
                                setActivity(ev) } },
                        attachment = att, attachmentMime = attMime,
                        attachments = atts,
                        onReaction = { emoji -> if (!internalSystem)
                            CrowBackground.scope.launch(Dispatchers.Main) {
                            val i = messages.indexOfLast { it.role == "user" }
                            if (i >= 0) { messages[i] = messages[i].copy(reaction = emoji); persist() }
                        } },
                        // 1.56: continuous real progress messages
                        // while executing — accomplished / problem /
                        // how he will solve it, never repeated.
                        onProgress = { note ->
                            CrowBackground.scope.launch(Dispatchers.Main) {
                                if (Crow149Epoch.isCurrent(turnEpoch149) &&
                                    !crow141StopLatched(store) &&
                                    crow156ShouldSend(note,
                                        messages.filter {
                                            it.role == "crow" }
                                            .map { it.text })) {
                                    messages.add(Msg("crow", note))
                                    persist()
                                }
                            }
                        },
                        countReaction = !internalSystem,
                        onAttachment = { made ->
                            // 1.29 choke point: a screenshot reaches chat
                            // ONLY on Aram's explicit request this turn.
                            if ((made.note.contains("لقطة") ||
                                    made.note.contains("سكرين") ||
                                    made.file.path.contains("screenshots")) &&
                                !ScreenshotGate.maySend()) {
                                LiveWork.log("حُجبت لقطة تلقائية",
                                    "السكرينات بطلب آرام الصريح فقط", "step")
                            } else
                            // Code/tool files arrive AFTER Crow's message.
                            if (made.kind == "file" && made.file.extension.lowercase() in
                                setOf("py","js","lua","java","sql","sh","kt","rb","php","c","cpp","go","rs","html","json","csv","txt","md","zip","apk","part001"))
                                synchronized(codeFiles) { codeFiles += made }
                            else CrowBackground.scope.launch(Dispatchers.Main) {
                                messages.add(Msg("crow", made.note, kind = made.kind,
                                    file = made.file.absolutePath,
                                    mime = mimeFor(made.file, made.kind))); persist()
                            }
                        })
                }
            } catch (e: CancellationException) {
                reply = ""
            } catch (e: Throwable) {
                reply = "تعثّرت: ${e.message ?: e.javaClass.simpleName}. أعد الإرسال يا سيدي."
            } finally {
                if (!LiveWork.stopped.value &&
                    Crow149Epoch.isCurrent(turnEpoch149)) {
                // Long replies arrive as several messages; media-only replies
                // (blank) add no text bubble at all.
                // 1.49: never repeat the same message (stopped
                // reply arrived three times in Aram's screenshot).
                splitReply(reply).forEach { part ->
                    if (!crow149IsDuplicateReply(part,
                            messages.filter { it.role == "crow" }
                                .map { it.text }))
                        messages.add(Msg("crow", part)) }
                CrowBackground.scope.launch(Dispatchers.IO) {
                    crow127LearnFromConversation(store, text, reply) }
                synchronized(codeFiles) { codeFiles.forEach { made ->
                    messages.add(Msg("crow", made.note, kind = made.kind,
                        file = made.file.absolutePath, mime = mimeFor(made.file, made.kind)))
                } }
                persist()
                busy = false; activities.clear(); LiveWork.done(reply.take(200))
                // 1.43: actual work ended — close the live window
                // the agent opened (Aram's own window / playing
                // media stays). «اغلقه» still latches until new work.
                crow143WorkEnded(CrowPlayback.playing.value,
                    Crow19957Session.isActive())
                if (!CrowPresence.popupOpen.value) splitOpen = false
                store.pendingTask = ""
                // Task registry closes ONLY when a result/failure was
                // actually delivered; auto-resume keeps it open waiting.
                val willResume = reply.contains("سأستأنفها تلقائياً")
                val failed = reply.startsWith("تعثّر") || reply.startsWith("تعذّر")
                when {
                    willResume -> CrowTaskState.fail(store, reply.take(300), keepOpen = true)
                    failed -> CrowTaskState.fail(store, reply.take(300))
                    else -> CrowTaskState.complete(store, reply.take(300))
                }
                status = CrowTaskState.header.value
                // Keep checkpoint only when reply says it will auto-resume.
                if (!willResume) store.clearCheckpoint()
                CrowNotify.done(ctx, reply.ifBlank { "وصلتك نتيجة مهمتك يا سيدي 🐦‍⬛" })
                }
                CrowWorkService.stop(ctx)
            }
        }
    }

    // 1.60 stall self-resume: a dead/stalled busy turn resumes
    // itself from its checkpoint — notify-only was not enough
    // (Aram live: «ليش توقف؟» then «متصل» mid-task). Never after
    // his stop latch; at most once per 5 minutes.
    var lastSelfResume160 by remember { mutableStateOf(0L) }
    LaunchedEffect(busy) {
        while (busy) {
            kotlinx.coroutines.delay(20_000)
            if (busy && crow160ShouldSelfResume(busy,
                    workJob?.isActive == true,
                    CrowTaskState.lastProgressAt,
                    System.currentTimeMillis(), lastSelfResume160,
                    crow141StopLatched(store))) {
                val saved160 = listOf(store.openTaskText,
                    store.checkpointTask, store.pendingTask)
                    .firstOrNull { it.isNotBlank() } ?: ""
                if (saved160.isNotBlank()) {
                    lastSelfResume160 = System.currentTimeMillis()
                    workJob?.cancel(); workJob = null
                    busy = false; activities.clear()
                    // 1.99: internal resume stays hidden —
                    // no visible bubble (آرام live).
                    input = crow189ResumeText(saved160, stall = true)
                    send(internalSystem = true)
                }
            }
        }
    }

    // 1.28 stall watchdog: a task with no real progress informs Aram
    // once per stall and stays open — never silent hanging.
    LaunchedEffect(busy) {
        while (busy) {
            kotlinx.coroutines.delay(15_000)
            if (busy && isStalled(CrowTaskState.lastProgressAt,
                    System.currentTimeMillis()) &&
                CrowTaskState.stallNotifiedFor != CrowTaskState.lastProgressAt) {
                CrowTaskState.stallNotifiedFor = CrowTaskState.lastProgressAt
                val note = "مهمتك ما زالت مفتوحة عندي يا آرام وما نسيتها؛ " +
                    "آخر خطوة: ${CrowTaskState.header.value.removePrefix("الغراب ")} " +
                    "وأكمل الفحص/التنفيذ وأرجع لك بالنتيجة، أو قلّي «أوقف»."
                // 1.42 anti-repetition: same stall wording is
                // never repeated — silence unless genuinely new.
                if (crow142ShouldSendStatus(note,
                        messages.filter { it.role != "user" }
                            .map { it.text })) {
                    // 1.99: he stays working permanently;
                    // stall narration is internal, no bubble.
                    LiveWork.log("المهمة جارية", note, "step")
                }
            }
        }
    }

    // 1.94 (item 4): a build checkpointed on a DNS/network
    // failure resumes itself the moment connectivity returns,
    // without آرام re-asking and without a ZIP substitute.
    var lastBuildResume194 by remember { mutableStateOf(0L) }
    LaunchedEffect(online173, busy) {
        val pending194 = store.checkpointTask
        if (crow194ShouldResumeBuild(online173, pending194, busy,
                crow141StopLatched(store), store.checkpointAt,
                lastBuildResume194) &&
            pending194.contains("build_android_app")) {
            lastBuildResume194 = store.checkpointAt
            store.clearCheckpoint()
            // 1.99: hidden internal resume, no bubble.
            input = crow189ResumeText(pending194, stall = false)
            send(internalSystem = true)
        }
    }

    // Auto-resume a checkpointed task after net drop / process death:
    // saved state + chat history carry it forward, not from zero.
    LaunchedEffect(Unit) {
        // 1.41: a latched stop is never auto-resumed on relaunch.
        if (crow141StopLatched(store)) {
            store.clearCheckpoint(); store.pendingTask = ""
            store.clearOpenTask()
        }
        val saved = if (crow141StopLatched(store)) ""
            else store.checkpointTask.ifBlank { store.openTaskText }
        val age = System.currentTimeMillis() -
            maxOf(store.checkpointAt, store.openTaskProgressAt)
        if (saved.isNotBlank() && age in 1..(24 * 60 * 60 * 1000L) && !busy) {
            store.clearCheckpoint()
            // 1.99: hidden internal resume, no fake bubble.
            CrowNotify.done(ctx, "استأنفت مهمتك المحفوظة تلقائياً يا آرام.")
            input = crow189ResumeText(saved, stall = false)
            send(internalSystem = true)
        } else if (saved.isNotBlank() && age > 24 * 60 * 60 * 1000L) {
            store.clearCheckpoint()
        }
    }

    // Phone back button: leave sub-screens to chat, never exit suddenly.
    BackHandler(enabled = loginReq != null) {
        loginDeferred?.complete(false); loginReq = null
    }
    BackHandler(enabled = loginReq == null && screen != "chat") {
        if (screen == "computer" &&
                connectorReturnId.isNotBlank()) {
            // Back during connector linking returns to
            // Connectors (expanded, chosen app), not chat.
            settingsExpandConnectors = true
            screen = "settings"
        } else {
            if (screen == "settings") {
                settingsExpandConnectors = false
                connectorReturnId = ""
            }
            screen = "chat"
        }
    }

    // 1.74: full crow color scheme + rounded shapes so settings
    // fields/buttons/switches match the luxury blood-glass cards
    // (white text on blood buttons, blood focus rings, soft fields).
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Blood, onPrimary = Color.White,
        primaryContainer = Color(0xFF2A0E18),
        onPrimaryContainer = Bone,
        secondary = Color(0xFFE8A0B0), onSecondary = Color(0xFF2A0E18),
        background = Bg, surface = Panel,
        surfaceVariant = Panel2, onSurfaceVariant = Dim,
        onBackground = Bone, onSurface = Bone,
        outline = Color(0xFF5E2436), outlineVariant = Color(0xFF3A1220)),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(24.dp))) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
          // 1.51: Aram's keyboard stays fixed — track its real
          // visibility so agent work never hides/moves/steals it.
          val imeBottom151 = WindowInsets.ime
              .getBottom(LocalDensity.current)
          SideEffect {
              Crow151Keyboard.userKeyboardVisible = imeBottom151 > 0 }
          // 1.99.63: adjustResize already resizes for the
          // keyboard; imePadding subtracted it twice and
          // collapsed the column (composer rode to top).
          Box(Modifier.fillMaxSize().systemBarsPadding()) {
            when {
                loginReq != null -> LoginScreen(store, loginReq!!.first, loginReq!!.second) { done ->
                    loginDeferred?.complete(done); loginReq = null
                }
                screen == CROW19926_GUARDIAN_SCREEN ->
                    Crow19926GuardianScreen(store) {
                        screen = "chat" }
                screen == "settings" -> SettingsScreen(store,
                    { settingsExpandConnectors = false
                      connectorReturnId = ""
                      screen = "chat" },
                    expandConnectors =
                        settingsExpandConnectors,
                    returnConnectorId = connectorReturnId)
                    { url ->
                    connectorReturnId =
                        crow19958ConnectorForUrl(url)?.id
                            ?: ""
                    settingsExpandConnectors =
                        connectorReturnId.isNotBlank()
                    // Connector tap: its own private real
                    // environment window, titled with the
                    // app's real name (never a generic web
                    // browser), official sign-in page,
                    // user-driven, saved session.
                    CrowBrowser.userControl.value = true
                    if (connectorReturnId == "github")
                        Crow19966GithubGate.allow(
                            "direct-order")
                    if (connectorReturnId.isNotBlank())
                        CrowBrowser.switchEnv(
                            store.appContext,
                            connectorReturnId)
                    CrowDesktopState.show(
                        if (connectorReturnId.isNotBlank())
                            "connector:" + connectorReturnId
                        else "browser")
                    screen = "computer"
                    kotlinx.coroutines.CoroutineScope(
                        kotlinx.coroutines.Dispatchers.Main)
                        .launch {
                            CrowBrowser.showLive(
                                store.appContext, url,
                                label = "تسجيل دخولك بنفسك")
                            CrowBrowser.userControl.value = true
                        }
                }
                screen == "computer" -> {
                    Crow19954AutoLinkPoll(store) { }
                    ComputerScreen(store,
                    { if (connectorReturnId.isNotBlank()) {
                          settingsExpandConnectors = true
                          screen = "settings"
                      } else screen = "chat" },
                    userDriven = true) {
                    settingsExpandConnectors = false
                    connectorReturnId = ""
                    screen = "settings" }
                }
                screen == "live" -> LiveWorkScreen({ screen = "chat" }) {
                    CrowDesktopState.show("browser"); openSplit()
                }
                else -> Box(Modifier.fillMaxSize()) {
                    // 1.94 (item 2): backdrop flows behind the
                    // composer — no black band at the bottom.
                    FeatherBackground()
                    Column(Modifier.fillMaxSize()) {
                    // WhatsApp/Matheux-style header
                    // Two-row header: buttons get their own full-width row so
                    // they can never be clipped off a phone screen (RTL/font scale).
                    Column(Modifier.fillMaxWidth().zIndex(2f).clipToBounds()
                        .background(Panel).padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CrowAvatar(46)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(CROW173_APP_NAME, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Bone)
                                }
                                val headerLine173 = crow173HeaderLine(
                                    CrowTaskState.header.value, busy,
                                    online173)
                                Row(verticalAlignment =
                                    Alignment.CenterVertically) {
                                    if (!busy &&
                                        CrowTaskState.header.value ==
                                            "متصل") {
                                        Box(Modifier.size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (online173)
                                                Color(0xFF2ECC71)
                                                else Color(0xFFE01B3C)))
                                        Spacer(Modifier.width(5.dp))
                                    }
                                    // 1.77: busy state word with no
                                    // three dots, in luxury crow
                                    // shimmer; idle stays Online/
                                    // Offline exactly as before.
                                    // 1.99.30 (آرام): guardian
                                    // conversation in green
                                    // neural effect, directly
                                    // under Crow Agent.
                                    if (headerLine173 ==
                                            crow19921GuardianHeader())
                                        Crow19930GuardianStatusWord(
                                            headerLine173, 12)
                                    else if (busy) Crow177StatusWord(
                                        headerLine173, 12)
                                    else Text(headerLine173,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (online173)
                                            Color(0xFF2ECC71)
                                        else Color(0xFFE01B3C),
                                        maxLines = 1)
                                }
                            // Explicit top banner: «الوكيل يستخدم Tor/VPN» only
                            // on verified connection; «يفعّل…» while trying.
                            // 1.40 item 8: badges once, under his name,
                            // «الغراب يستعمل Tor/VPN/لينكس», never repeated
                            // beside the name.
                            // 1.99.4 (آرام live): Using badges
                            // only during actual use — hidden
                            // the moment work stops/ends, even
                            // if a surface/session/tunnel state
                            // lingers behind it.
                            // Connector Using badge only
                            // during actual work — inside
                            // the same busy/working gate,
                            // never for an idle session.
                            // 1.99.62: badges derive from
                            // the tool running NOW — Using
                            // GitHub while building, Using
                            // Computer while searching the
                            // web, Using Linux only on the
                            // real Linux screen, Using
                            // <app> inside its connector.
                            val netLabels =
                                crow19962BadgeLabels(
                                LiveWork.currentUsing.value,
                                TorState.active.value,
                                TorState.status.value,
                                VpnState.activeCountry.value,
                                VpnState.status.value,
                                busy || LiveWork.working.value,
                                LiveWork.stopped.value)
                            if (netLabels.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Row(Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    netLabels.forEach { label ->
                                        // 1.85: English badge in a small
                                        // luxurious crow mould.
                                        val accent185 = when {
                                            label.contains("Tor") ->
                                                Color(0xFFB07BD9)
                                            label.contains("لينكس") ->
                                                Color(0xFF2ECC71)
                                            label.contains("كمبيوتر") ->
                                                Color(0xFF5DB9E8)
                                            else -> Color(0xFFFF5C74) }
                                        Row(Modifier
                                            .clickable {
                                                // 1.99: tap a Using
                                                // badge = show the
                                                // exact current
                                                // screen; tap again
                                                // = hide, not close.
                                                val app199 =
                                                    if (label.startsWith("Using ") &&
                                                        label != "Using Linux" &&
                                                        label != "Using Computer")
                                                        "browser"
                                                    else crow199BadgeApp(
                                                        label,
                                                        LiveWork
                                                            .activeSurface
                                                            .value,
                                                        CrowPresence
                                                            .popupApp
                                                            .value,
                                                        CrowDesktopState
                                                            .openApp
                                                            .value)
                                                if (crow199BadgeToggle(
                                                        splitOpen,
                                                        CrowPresence
                                                            .popupApp
                                                            .value,
                                                        app199) ==
                                                    "hide") {
                                                    splitOpen = false
                                                    CrowPresence
                                                        .hideByBadge()
                                                } else {
                                                    CrowPresence
                                                        .showByBadge(
                                                            app199)
                                                    splitOpen = true
                                                }
                                            }
                                            .shadow(6.dp,
                                                RoundedCornerShape(999.dp),
                                                ambientColor = Blood
                                                    .copy(alpha = 0.55f),
                                                spotColor = Blood
                                                    .copy(alpha = 0.55f))
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(Brush.linearGradient(
                                                listOf(Color(0xFF3A0A18),
                                                    Color(0xFF12060B),
                                                    Color(0xFF2A0E18))))
                                            .border(1.dp, Brush.linearGradient(
                                                listOf(Blood,
                                                    accent185,
                                                    Color(0xFF8F0A24))),
                                                RoundedCornerShape(999.dp))
                                            .padding(horizontal = 9.dp,
                                                vertical = 3.dp),
                                            verticalAlignment =
                                                Alignment.CenterVertically) {
                                            Box(Modifier.size(6.dp)
                                                .clip(CircleShape)
                                                .background(Brush
                                                    .radialGradient(listOf(
                                                        Color(0xFFFFD9E0),
                                                        accent185,
                                                        Color(0xFF5E0A1C)))))
                                            Spacer(Modifier.width(5.dp))
                                            Text(crow157Isolate(
                                                crow185EnglishBadge(label)),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFFD9E0),
                                                maxLines = 1)
                                        }
                                    }
                                }
                            }
                            }
                            // 1.77: professional capabilities /
                            // system-status emblem (live gauge),
                            // fitting its function, crow style.
                            // 1.99.26: green neural pulse
                            // while the guardian talks, unread
                            // badge for his replies.
                            LaunchedEffect(Unit) {
                                Crow19926GuardianState
                                    .refresh(store)
                                while (true) {
                                    // 1.99.71: badge poll
                                    // 15s, not 3s full-file
                                    // reads on the main thread.
                                    kotlinx.coroutines
                                        .delay(15000)
                                    Crow19926GuardianState
                                        .refresh(store)
                                }
                            }
                            Crow188NeuronBrainButton(
                                onClick = { showCaps = true },
                                guardianActive =
                                    Crow19926GuardianState
                                        .waiting.value,
                                guardianUnread =
                                    Crow19926GuardianState
                                        .unread.value)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            // 1.78: luxurious crow bars with rich
                            // press effects (spring, glow, sheen).
                            Crow178LuxuryBar(CROW182_SETTINGS_BAR,
                                Icons.Filled.Settings, primary = true,
                                modifier = Modifier.weight(1f)) {
                                settingsExpandConnectors = false
                                connectorReturnId = ""
                                screen = "settings" }
                            Crow178LuxuryBar(CROW182_COMPUTER_BAR,
                                Icons.Filled.Computer, primary = false,
                                modifier = Modifier.weight(1f)) {
                                CrowDesktopState.show("")
                                CrowBrowser.userControl.value = true
                                screen = "computer" }
                        }
                    }
                    // 1.96 Telegram-style pinned bar: the work
                    // plan stays visible under the header; tap
                    // jumps to its pinned message in the chat.
                    store.plan196?.takeIf {
                        crow1995PinnedBarVisible(it.id,
                            unpinnedPlanId1995) }?.let { plan196 ->
                        Crow196PinnedBar(plan196,
                            onJump = { planJump196++ },
                            onUnpin = {
                                unpinnedPlanId1995 = plan196.id
                                store.plan196UnpinnedId =
                                    plan196.id
                                for (i in messages.indices)
                                    if (messages[i].planId ==
                                        plan196.id)
                                        messages[i] =
                                            messages[i].copy(
                                                pinned = false)
                                persist()
                            })
                    }
                    if (crashLog.isNotBlank()) {
                        Card(Modifier.fillMaxWidth().padding(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFF2A0E18)),
                            shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("🩸 سجل خطأ محلي (لم يُغلق التطبيق عليك)",
                                    fontWeight = FontWeight.Bold, color = Bone)
                                Text(crashLog.take(700), color = Dim, fontSize = 11.sp,
                                    modifier = Modifier.heightIn(max = 140.dp)
                                        .verticalScroll(rememberScrollState()))
                                Row {
                                    TextButton(onClick = { clearCrashLog(ctx); crashLog = "" }) {
                                        Text("إخفاء ومسح السجل", color = Color(0xFFE8A0B0)) }
                                    TextButton(onClick = { screen = "settings" }) {
                                        Text("فتح الإعدادات", color = Dim) }
                                }
                            }
                        }
                    }
                    // 1.30: computer card ONLY on Aram's explicit
                    // request; background browsing never opens it.
                    if (busy && lastComputerTask && !splitOpen)
                        LiveWorkCard { screen = "live" }
                    Box(Modifier.weight(1f)) {
                        val listState = rememberLazyListState()
                        // Reading old messages must never be yanked away by a
                        // new one: auto-scroll only while آرام is already at
                        // the bottom (or sent the message himself); otherwise
                        // count the unseen ones for the little blue arrow.
                        var unseen by remember { mutableStateOf(0) }
                        var stickToBottom by remember { mutableStateOf(true) }
                        var prevCount by remember { mutableStateOf(messages.size) }
                        val atBottom by remember { derivedStateOf {
                            val info = listState.layoutInfo
                            val total = info.totalItemsCount
                            if (total == 0) true else {
                                val last = info.visibleItemsInfo.lastOrNull()
                                last != null && last.index >= total - 1 &&
                                    last.offset + last.size <=
                                        info.viewportEndOffset + 36
                            }
                        } }
                        LaunchedEffect(Unit) {
                            if (messages.isNotEmpty())
                                listState.scrollToItem(messages.size - 1)
                        }
                        LaunchedEffect(planJump196) {
                            if (planJump196 > 0) {
                                val idx = messages.indexOfLast {
                                    it.pinned }
                                if (idx >= 0)
                                    listState.animateScrollToItem(idx)
                            }
                        }
                        LaunchedEffect(atBottom) {
                            if (atBottom) {
                                unseen = 0
                                if (listState.isScrollInProgress)
                                    stickToBottom = true
                            } else if (listState.isScrollInProgress)
                                stickToBottom = false
                        }
                        // Once آرام's own drag/fling settles, where it
                        // landed decides stickiness; the programmatic
                        // glide down never counts as him scrolling away.
                        val dragged by listState.interactionSource
                            .collectIsDraggedAsState()
                        var userScrolling by remember { mutableStateOf(false) }
                        LaunchedEffect(dragged) {
                            if (dragged) userScrolling = true
                        }
                        LaunchedEffect(listState.isScrollInProgress) {
                            if (!listState.isScrollInProgress && userScrolling) {
                                stickToBottom = atBottom
                                userScrolling = false
                            }
                        }
                        LaunchedEffect(messages.size) {
                            if (messages.size > prevCount) {
                                val mine = messages.lastOrNull()?.role == "user"
                                if (mine || stickToBottom) {
                                    unseen = 0; stickToBottom = true
                                    listState.scrollToItem(messages.size - 1)
                                } else unseen += messages.size - prevCount
                            }
                            prevCount = messages.size
                        }
                        LaunchedEffect(busy) {
                            if (busy && stickToBottom && messages.isNotEmpty())
                                listState.scrollToItem(messages.size)
                        }
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(
                                top = 10.dp,
                                bottom = crow19966ListBottomPaddingDp(
                                    composerHeightDp1966).dp)) {
                            items(messages.size,
                                key = { i -> messages[i].time
                                    .toString() + ":" + i }) { i ->
                                val m = messages[i]
                                MessageBubble(m, userName = store.userName,
                                onOpenLink = { url ->
                                    // 1.99.71: آرام's own tap on
                                    // a GitHub link IS his direct
                                    // order; agent paths stay gated.
                                    if (crow19966IsGithubUrl(url))
                                        Crow19966GithubGate.allow(
                                            "direct-order")
                                    // Link cards open inside Crow's own
                                    // computer/browser, never external.
                                    scope.launch {
                                        if (url.contains(".onion") &&
                                            !TorState.active.value) {
                                            val note = withContext(Dispatchers.IO) {
                                                ensureTorAutonomously(ctx,
                                                    "لفتح رابط onion") }
                                            if (!TorState.active.value) {
                                                messages.add(Msg("crow", note))
                                                persist(); return@launch
                                            }
                                        }
                                        CrowBrowser.userControl.value = true
                                        CrowPresence.show("browser",
                                            byAgentUse = false)
                                        CrowBrowser.open(ctx, url)
                                    }
                                },
                                onReply = { replyTo = m },
                                onReact = { emoji ->
                                    val i = messages.indexOf(m)
                                    if (i >= 0) { messages[i] = messages[i].copy(reaction = emoji); persist() }
                                },
                                onWrong = {
                                    // 1.42 «غلط»: instant lesson +
                                    // golden case + metric.
                                    val note = crow142WrongFeedback(
                                        store, m.text)
                                    val i = messages.indexOf(m)
                                    if (i >= 0) messages[i] =
                                        messages[i].copy(reaction = "❌")
                                    messages.add(Msg("crow", note))
                                    persist()
                                }) }
                            if (busy) item { TypingBubble(status) }
                        }
                        // 1.67: cinematic blood-vignette flash while
                        // the down button glides to the last message.
                        var glideFlash by remember {
                            mutableStateOf(false) }
                        LaunchedEffect(glideFlash) {
                            if (glideFlash) {
                                kotlinx.coroutines.delay(980)
                                glideFlash = false
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = glideFlash,
                            enter = fadeIn(tween(180)),
                            exit = fadeOut(tween(650))) {
                            Box(Modifier.fillMaxSize().background(
                                Brush.radialGradient(listOf(
                                    Color.Transparent,
                                    Blood.copy(alpha = 0.20f),
                                    Color(0xFF2A020C)
                                        .copy(alpha = 0.45f)))))
                        }
                        NewMessagesButton(
                            visible = !atBottom &&
                                !(stickToBottom && unseen == 0),
                            unseen = unseen,
                            modifier = Modifier.align(Alignment.BottomCenter)
                                .padding(bottom = 12.dp)) {
                            unseen = 0; stickToBottom = true
                            glideFlash = true
                            uiScope.launch {
                                val total = messages.size +
                                    (if (busy) 1 else 0)
                                if (total > 0)
                                    listState.animateScrollToItem(
                                        total - 1)
                            }
                        }
                        // Popup computer ~45%; 1.49: zoom/control/
                        // close tiny icons ABOVE the window (Aram
                        // red circle), outside it — never below.
                        // Drag the icon row to resize; ✕ closes.
                        if (splitOpen) BoxWithConstraints(
                            Modifier.align(Alignment.TopCenter)
                                .fillMaxWidth().padding(horizontal = 8.dp)
                                .padding(top = CROW1998_WINDOW_TOP_GAP_DP.dp)) {
                            DisposableEffect(Unit) {
                                CrowBrowser.popupMode.value = true
                                onDispose {
                                    CrowBrowser.popupMode.value = false
                                }
                            }
                            val popupHeight = if (splitMax == "computer")
                                maxHeight * 0.96f
                            else maxHeight * splitFraction
                            // 1.99.62 (آرام): window options
                            // show only on tap, fade after
                            // 5 seconds, and so on.
                            var controlsTappedAt by remember {
                                mutableStateOf(0L) }
                            var controlsNow by remember {
                                mutableStateOf(
                                    System.currentTimeMillis()) }
                            LaunchedEffect(controlsTappedAt) {
                                if (controlsTappedAt > 0) {
                                    controlsNow =
                                        System.currentTimeMillis()
                                    kotlinx.coroutines.delay(
                                        CROW19962_CONTROLS_MS)
                                    controlsNow =
                                        System.currentTimeMillis()
                                }
                            }
                            Column(Modifier.fillMaxWidth()) {
                                Box(Modifier.fillMaxWidth()
                                    .height(popupHeight)
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val ev =
                                                    awaitPointerEvent(
                                                        androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                                // Down transition
                                                // only: moves must
                                                // not recompose the
                                                // controls mid-press.
                                                if (ev.changes.any {
                                                        it.pressed &&
                                                        !it.previousPressed }) {
                                                    // 1.99.68: tap and
                                                    // clock move
                                                    // together, so a
                                                    // press on a
                                                    // control never
                                                    // hides it
                                                    // mid-press.
                                                    val tapNow =
                                                        System.currentTimeMillis()
                                                    controlsTappedAt =
                                                        tapNow
                                                    controlsNow = tapNow
                                                }
                                            }
                                        }
                                    }
                                    .shadow(18.dp, RoundedCornerShape(20.dp))
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color(0xFF0D0D14))
                                    .border(1.dp, Blood.copy(alpha = 0.75f),
                                        RoundedCornerShape(20.dp))
                                    .clipToBounds()) {
                                    // Only the currently open computer
                                    // screen, never the desktop.
                                    ComputerScreen(store, { closePopup() },
                                        popupOnly = true) {
                                        screen = "settings" }
                                // 1.99.7 (آرام: «اجعل الازرار تظهر
                                // هنا»): controls INSIDE the top of
                                // the window on a visible pill —
                                // full size, never clipped above it.
                                Box(Modifier
                                    .align(Alignment.TopCenter)
                                    .zIndex(3f)) {
                                // 1.99.68: real fade in/out;
                                // the row stays composed and
                                // tappable while visible.
                                androidx.compose.animation.AnimatedVisibility(
                                    visible = crow19962ControlsVisible(
                                        controlsTappedAt,
                                        controlsNow),
                                    enter = fadeIn(tween(180)),
                                    exit = fadeOut(tween(450))) {
                                Row(Modifier
                                    .padding(top = CROW1997_BUTTONS_TOP_PADDING_DP.dp,
                                        end = CROW1997_BUTTONS_END_PADDING_DP.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFF14060B)
                                        .copy(alpha = 0.92f))
                                    .border(1.dp, Blood.copy(alpha = 0.8f),
                                        RoundedCornerShape(18.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures { change, drag ->
                                            change.consume()
                                            splitMax = "none"
                                            splitFraction = (splitFraction +
                                                drag / 1600f)
                                                .coerceIn(0.25f, 0.70f)
                                        }
                                    },
                                    verticalAlignment =
                                        Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        splitMax = if (splitMax == "computer")
                                            "none" else "computer" },
                                        modifier = Modifier.size(CROW1997_BUTTON_SIZE_DP.dp)) {
                                        Icon(if (splitMax == "computer")
                                            Icons.Filled.FullscreenExit
                                            else Icons.Filled.Fullscreen,
                                            "تكبير الكمبيوتر",
                                            tint = Bone,
                                            modifier = Modifier.size(CROW1997_BUTTON_ICON_DP.dp)) }
                                    IconButton(onClick = {
                                        CrowBrowser.userControl.value =
                                            !CrowBrowser.userControl.value },
                                        modifier = Modifier.size(CROW1997_BUTTON_SIZE_DP.dp)) {
                                        Icon(Icons.Filled.TouchApp,
                                            "التحكم اللمسي",
                                            tint = if (CrowBrowser
                                                .userControl.value) Blood
                                                else Bone,
                                            modifier = Modifier.size(CROW1997_BUTTON_ICON_DP.dp)) }
                                    IconButton(onClick = { closePopup() },
                                        modifier = Modifier.size(CROW1997_BUTTON_SIZE_DP.dp)) {
                                        Icon(Icons.Filled.Close,
                                            "إغلاق الكمبيوتر",
                                            tint = Color(0xFFE8A0B0),
                                            modifier = Modifier.size(CROW1997_BUTTON_ICON_DP.dp)) }
                                }
                                }
                                }
                                // 1.43 live label below/outside the
                                // screen: where Crow is right now and
                                // what he is writing, switching with
                                // his actual work.
                                if (CrowPresence.liveLabel.value
                                        .isNotBlank())
                                    Text(CrowPresence.liveLabel.value,
                                        color = Color(0xFFE8A0B0),
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = androidx.compose.ui
                                            .text.style.TextOverflow
                                            .Ellipsis,
                                        modifier = Modifier
                                            .padding(top = 3.dp,
                                                start = 6.dp, end = 6.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Color(0xFF1A0D12)
                                                .copy(alpha = 0.85f))
                                            .padding(horizontal = 8.dp,
                                                vertical = 3.dp))
                            }
                        }
                    }
                    }
                    }
                    // 1.99.64 (آرام live): composer anchored
                    // to the BOTTOM of the chat box itself,
                    // outside the header/messages column, so
                    // no measurement collapse can ride it up
                    // under Settings / My Computer again.
                    val density1966 = LocalDensity.current
                    Column(Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onSizeChanged { sz ->
                            val h = with(density1966) {
                                sz.height.toDp().value.toInt() }
                            if (h > 0 &&
                                h != composerHeightDp1966)
                                composerHeightDp1966 = h
                        }) {
                    approval?.let { (title, detail) ->
                        ApprovalCard(title, detail,
                            onAllow = {
                                // 1.65 gate card: the press sends its
                                // answer message into the chat itself.
                                if (crow165IsGateCardTitle(title)) {
                                    val msg165 = crow165GateAnswerMessage(
                                        detail, true)
                                    if (msg165.isNotBlank()) {
                                        messages.add(Msg("user", msg165))
                                        persist()
                                    }
                                }
                                approvalDeferred?.complete(true); approval = null },
                            onDeny = {
                                if (crow165IsGateCardTitle(title)) {
                                    val msg165 = crow165GateAnswerMessage(
                                        detail, false)
                                    if (msg165.isNotBlank()) {
                                        messages.add(Msg("user", msg165))
                                        persist()
                                    }
                                }
                                approvalDeferred?.complete(false); approval = null })
                    }
                    if (pendingAttachments.isNotEmpty()) {
                        Row(Modifier.fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Panel2)
                            .border(1.dp, Blood.copy(alpha = 0.35f),
                                RoundedCornerShape(14.dp))
                            .horizontalScroll(rememberScrollState())
                            .padding(8.dp),
                            horizontalArrangement =
                                Arrangement.spacedBy(8.dp),
                            verticalAlignment =
                                Alignment.CenterVertically) {
                            pendingAttachments.forEach { (pf, pm) ->
                                Box {
                                    if (pm.startsWith("image/")) {
                                        val bmp = remember(
                                            pf.absolutePath) {
                                            try { BitmapFactory.decodeFile(
                                                pf.absolutePath,
                                                BitmapFactory.Options()
                                                    .apply {
                                                        inSampleSize = 8 })
                                            } catch (e: Throwable) { null }
                                        }
                                        if (bmp != null) Image(
                                            bmp.asImageBitmap(),
                                            "معاينة المرفق",
                                            Modifier.size(54.dp)
                                                .clip(RoundedCornerShape(
                                                    10.dp)),
                                            contentScale =
                                                ContentScale.Crop)
                                    } else Box(Modifier.size(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFF1C1C28)),
                                        contentAlignment =
                                            Alignment.Center) {
                                        Icon(Icons.Filled.AttachFile,
                                            pf.name, tint = Bone)
                                    }
                                    IconButton(onClick = {
                                        pendingAttachments =
                                            pendingAttachments.filterNot {
                                                it.first == pf }
                                    }, modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black
                                            .copy(alpha = 0.65f))) {
                                        Icon(Icons.Filled.Close,
                                            "إزالة المرفق",
                                            tint = Color.White,
                                            modifier = Modifier
                                                .size(13.dp))
                                    }
                                }
                            }
                            Text("${pendingAttachments.size} مرفق",
                                color = Dim, fontSize = 12.sp)
                        }
                    }
                    replyTo?.let { rt ->
                        Crow162QuoteBar(rt) { replyTo = null }
                    }
                    // 1.69 luxurious crow composer bar; 1.72 its
                    // red line travels around the frame, same
                    // transparency/contrast, professional sweep.
                    // 1.82: Aram asked for the composer's old
                    // moving effect back — the red line travels
                    // around the frame again, same transparency/
                    // contrast. This bar alone moves; every other
                    // screen stays static as in 1.79.
                    val composerTransition182 =
                        rememberInfiniteTransition(
                            label = "composerSweep182")
                    val composerPhase172 by
                        composerTransition182.animateFloat(
                            initialValue = 0f, targetValue = 1f,
                            animationSpec = infiniteRepeatable(
                                tween(CROW182_COMPOSER_SWEEP_MS,
                                    easing = LinearEasing),
                                RepeatMode.Restart),
                            label = "composerPhase182")
                    Row(Modifier.fillMaxWidth().padding(horizontal = CROW194_COMPOSER_OUTER_H_DP.dp, vertical = CROW194_COMPOSER_OUTER_V_DP.dp)
                        .shadow(14.dp, RoundedCornerShape(28.dp),
                            clip = false)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(
                            Color(0xFF2A0712), Color(0xFF14060C),
                            Color(0xFF0D0D16))))
                        .drawWithContent {
                            drawContent()
                            val stops = CROW19966_COMPOSER_STOPS
                            val shifted = stops.map { (pos, c) ->
                                ((pos + composerPhase172) % 1f) to c
                            }.sortedBy { it.first }
                            drawRoundRect(
                                brush = Brush.sweepGradient(
                                    colorStops = shifted
                                        .toTypedArray(),
                                    center = center),
                                cornerRadius = androidx.compose.ui
                                    .geometry.CornerRadius(
                                        28.dp.toPx(), 28.dp.toPx()),
                                style = Stroke(width = 1.6.dp.toPx()))
                        }
                        .padding(CROW194_COMPOSER_INNER_DP.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        // The old attach button is gone: a + inside the
                        // message pill (like آرام's picture) opens the
                        // camera / photos / videos / files menu, and each
                        // option goes only to its own place.
                        var attachMenu by remember { mutableStateOf(false) }
                        var connectorMenu by remember {
                            mutableStateOf(false) }
                        OutlinedTextField(value = input, onValueChange = { input = it },
                            modifier = Modifier.weight(1f).heightIn(min = CROW194_COMPOSER_FIELD_MIN_DP.dp),
                            placeholder = { Text("مراسلة", color = Dim) },
                            trailingIcon = {
                                Box {
                                    IconButton(onClick = { attachMenu = true },
                                        modifier = Modifier.size(40.dp)) {
                                        Icon(Icons.Filled.Add, "إضافة مرفق",
                                            tint = Bone,
                                            modifier = Modifier.size(28.dp))
                                    }
                                    DropdownMenu(expanded = attachMenu,
                                        onDismissRequest = { attachMenu = false },
                                        modifier = Modifier.width(252.dp),
                                        shape = RoundedCornerShape(28.dp),
                                        containerColor = Color(0xFF2C2C30)) {
                                        CompositionLocalProvider(
                                            LocalLayoutDirection provides
                                                LayoutDirection.Rtl) {
                                            Column(Modifier
                                                .padding(vertical = 8.dp)) {
                                                AttachMenuRow(
                                                    Icons.Outlined.PhotoCamera,
                                                    "الكاميرا") {
                                                    attachMenu = false
                                                    launchCamera()
                                                }
                                                AttachMenuRow(
                                                    Icons.Outlined.Image,
                                                    "الصور") {
                                                    attachMenu = false
                                                    photosPicker.launch(
                                                        PickVisualMediaRequest(
                                                            ActivityResultContracts
                                                                .PickVisualMedia
                                                                .ImageOnly))
                                                }
                                                AttachMenuRow(
                                                    Icons.Outlined
                                                        .PlayCircleOutline,
                                                    "مقاطع الفيديو") {
                                                    attachMenu = false
                                                    videosPicker.launch(
                                                        PickVisualMediaRequest(
                                                            ActivityResultContracts
                                                                .PickVisualMedia
                                                                .VideoOnly))
                                                }
                                                AttachMenuRow(
                                                    Icons.Outlined.AttachFile,
                                                    "الملفات") {
                                                    attachMenu = false
                                                    filesPicker.launch(
                                                        attachMimeTypes("files"))
                                                }
                                                // 1.99.60: + ->
                                                // «الموصلات» opens
                                                // the real
                                                // connectors panel
                                                // with every app
                                                // actually linked.
                                                AttachMenuRow(
                                                    Icons.Outlined
                                                        .AttachFile,
                                                    "الموصلات") {
                                                    attachMenu = false
                                                    connectorMenu =
                                                        false
                                                    showConnectorsPanel =
                                                        true
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color(0xFF0B0509),
                                unfocusedContainerColor = Color(0xFF0B0509),
                                focusedBorderColor = Blood,
                                unfocusedBorderColor =
                                    Blood.copy(alpha = 0.30f),
                                focusedTextColor = Bone,
                                unfocusedTextColor = Bone,
                                cursorColor = Color(0xFFFF5C7A)),
                            maxLines = 5)
                        // 1.68: the send button is STATIC — Aram
                        // disliked its pulsing motion, so no scale
                        // animation at all, busy or idle.
                        // 1.54: while busy with an empty input the
                        // button is stop; the moment Aram types, it
                        // becomes send again — he can message Crow
                        // mid-work without stopping the task.
                        val sideSend = busy && input.isNotBlank()
                        // 1.69: send is HIDDEN until Aram writes a
                        // message (or attaches a file); while busy
                        // with empty input it stays as the stop
                        // button so he can always stop the work.
                        val showSend = input.isNotBlank() ||
                            pendingAttachments.isNotEmpty() || busy
                        if (showSend) {
                        Spacer(Modifier.width(6.dp))
                        FloatingActionButton(
                            onClick = { if (busy && !sideSend)
                                stopWork() else send() },
                            containerColor = if (busy && !sideSend)
                                Color(0xFF2A0E18) else Blood,
                            shape = CircleShape,
                            modifier = Modifier.size(CROW194_SEND_BUTTON_DP.dp)
                                .border(1.dp, Blood, CircleShape)) {
                            if (busy && !sideSend)
                                Icon(Icons.Filled.Stop, "إيقاف المهمة",
                                    tint = Color(0xFFFF5C7A),
                                    modifier = Modifier.size(23.dp))
                            else Icon(Icons.AutoMirrored.Filled.Send,
                                if (sideSend) "راسله أثناء العمل"
                                else "إرسال", tint = Color.White)
                        }
                        }
                    }
                    if (showVpn) VpnCard(store, onConnect = { ar, en -> showVpn = false; connectVpn(ar, en) }) { showVpn = false }
                    if (showTor) TorCard(onResult = { result ->
                        messages.add(Msg("crow", result)); persist()
                    }) { showTor = false }
                    if (showConnectorsPanel)
                        Crow19960ConnectorsPanel(store,
                            onEnter = { c ->
                                showConnectorsPanel = false
                                awaitingConnectorChoice = false
                                if (c.id == "github")
                                    Crow19966GithubGate.allow(
                                        "direct-order")
                                val entered =
                                    crow19957Enter(store, c)
                                CrowBrowser.switchEnv(ctx, c.id)
                                CrowPresence.show(
                                    "connector:" + c.id,
                                    byAgentUse = true)
                                CrowPresence.liveLabel.value =
                                    crow157Isolate(
                                        "Using " + c.name)
                                splitOpen = true
                                scope.launch {
                                    CrowBrowser.open(ctx,
                                        c.homeUrl) }
                                messages.add(
                                    Msg("crow", entered))
                                persist()
                            }) {
                            showConnectorsPanel = false }
                    if (showCaps) CapabilitiesCard(store, busy,
                        onGuardian = {
                            showCaps = false
                            screen =
                                CROW19926_GUARDIAN_SCREEN }) {
                        showCaps = false }
                    }
                }
            }
          }
        }
    }
}

@Composable
fun FeatherBackground() {
    // Aram's crow artwork (black crow, wings spread over fog) as the chat
    // backdrop, professionally darkened with a crimson-black gradient so
    // messages stay perfectly readable and the horror identity remains.
    // Stored as base64 asset (snapshot-safe) and decoded once.
    val ctx = LocalContext.current
    val bitmap = remember {
        try {
            val b64 = ctx.assets.open("crow_background.b64")
                .bufferedReader().readText().replace("\n", "").trim()
            val bytes = android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Throwable) { null }
    }
    Box(Modifier.fillMaxSize().clipToBounds()
        .background(Brush.verticalGradient(listOf(
            Color(0xFF0B0507), Color(0xFF16060B), Color(0xFF070708))))) {
        if (bitmap != null) {
            Image(bitmap.asImageBitmap(), contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize())
        }
        // Darkening + crimson gradient: crow silhouette stays visible in
        // the fog while bubble text keeps full contrast.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
            Color(0xFF050203).copy(alpha = 0.82f),
            Color(0xFF12040A).copy(alpha = 0.66f),
            Color(0xFF050203).copy(alpha = 0.88f)))))
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color(0xFF3D0714).copy(alpha = 0.55f),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.04f))
            val rnd = Random(42)
            repeat(50) { // subtle splatter over the artwork
                val x = rnd.nextFloat() * size.width
                val y = rnd.nextFloat() * size.height
                drawCircle(Color(0xFF5E0A1C)
                    .copy(alpha = 0.10f + rnd.nextFloat() * 0.20f),
                    radius = 1.5f + rnd.nextFloat() * 4f, center = Offset(x, y))
            }
            repeat(8) { // faint blood drips from the top
                val x = rnd.nextFloat() * size.width
                val len = 30f + rnd.nextFloat() * 120f
                drawLine(Color(0xFF7A0D24).copy(alpha = 0.35f),
                    Offset(x, 0f), Offset(x, len),
                    strokeWidth = 2f + rnd.nextFloat() * 2f)
                drawCircle(Color(0xFF8E0C26).copy(alpha = 0.45f),
                    radius = 3f + rnd.nextFloat() * 3f, center = Offset(x, len))
            }
        }
    }
}

/**
 * 1.67: bloody-red down button in Crow's identity — radial blood
 * gradient, glowing pulsing ring, dark badge — only while آرام is
 * scrolled away from the newest messages; its badge counts what
 * arrived meanwhile, and a tap glides cinematically down to the
 * last message (animated scroll + blood-vignette flash above).
 */
@Composable
fun NewMessagesButton(visible: Boolean, unseen: Int,
                      modifier: Modifier = Modifier, onClick: () -> Unit) {
    AnimatedVisibility(visible = visible, modifier = modifier,
        enter = fadeIn(tween(260)) +
            scaleIn(initialScale = 0.55f,
                animationSpec = tween(340,
                    easing = FastOutSlowInEasing)) +
            slideInVertically(initialOffsetY = { it / 2 },
                animationSpec = tween(340,
                    easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(220)) +
            scaleOut(targetScale = 0.55f,
                animationSpec = tween(260))) {
        // 1.79: static down button — fixed ring, no breathing.
        val ring = 0.8f
        val breathe = 1f
        Box(contentAlignment = Alignment.TopEnd) {
            Box(Modifier.size(52.dp).scale(breathe)
                .shadow(14.dp, CircleShape,
                    ambientColor = Blood, spotColor = Blood)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFFF2A4D), Color(0xFFC40F31),
                    Color(0xFF5E0A1C))))
                .border(1.5.dp,
                    Color(0xFFFF5C7A).copy(alpha = ring),
                    CircleShape),
                contentAlignment = Alignment.Center) {
                IconButton(onClick = onClick,
                    modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Filled.KeyboardArrowDown,
                        if (unseen > 0) "رسائل حديثة — انزل للأسفل"
                        else "انزل لآخر المحادثة",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp))
                }
            }
            if (unseen > 0) Box(Modifier.offset(x = 7.dp, y = (-7).dp)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF14040A))
                .border(1.dp, Color(0xFFFF2A4D), CircleShape)
                .padding(horizontal = 6.dp, vertical = 1.dp)) {
                Text(if (unseen > 9) "9+" else "$unseen",
                    color = Color(0xFFFF8FA3), fontSize = 10.sp,
                    fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** One row of the + attach menu: outline icon, then its Arabic label. */
@Composable
fun AttachMenuRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }
        .padding(horizontal = 22.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 17.sp)
    }
}

/**
 * Approval request exactly in the Muse style آرام sent, in Crow's own
 * dark/blood identity: a «الغراب — بحاجة إلى موافقة» pill over the card,
 * the service icon beside the allow question, a precise description of
 * what the agent will do, a details box (action/account/repository/file/
 * content rows), then a full-width «السماح» pill and «رفض» below it.
 * Shown only while auto-approval is off (see shouldShowApproval).
 */
@Composable
fun ApprovalCard(title: String, detail: String,
                 onAllow: () -> Unit, onDeny: () -> Unit) {
    val view = remember(title, detail) { approvalView(title, detail) }
    Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 16.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(
                Color(0xFF1E0A12), Color(0xFF14141C))))
            .border(1.dp, Blood.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
            .padding(top = 36.dp, start = 18.dp, end = 18.dp, bottom = 18.dp)) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (view.service == "GitHub")
                                Color.White else Panel2)
                            .border(1.dp, Blood.copy(alpha = 0.45f),
                                RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center) {
                            when (view.service) {
                                "GitHub" -> Crow175ArtImage("🐙", 42)
                                "MCP" -> Text("🔌", fontSize = 28.sp)
                                "Linux" -> Text("🐧", fontSize = 28.sp)
                                "موقع" -> Text("🌐", fontSize = 28.sp)
                                "كمبيوتر الغراب" -> Text("💻", fontSize = 28.sp)
                                else -> CrowAvatar(46)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(view.question, color = Bone, fontSize = 19.sp,
                            fontWeight = FontWeight.Bold, lineHeight = 27.sp,
                            modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(view.description, color = Color(0xFFD8D2C8),
                        fontSize = 15.sp, lineHeight = 23.sp)
                    Spacer(Modifier.height(16.dp))
                    Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF26262E))
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)) {
                        view.rows.forEach { (label, value) ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(label, color = Dim, fontSize = 13.sp,
                                    modifier = Modifier.weight(0.40f))
                                Text(bidiIsolate(value), color = Bone,
                                    fontSize = 13.5.sp, lineHeight = 19.sp,
                                    modifier = Modifier.weight(0.60f)
                                        .heightIn(max = 150.dp)
                                        .verticalScroll(rememberScrollState()))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = Color(0xFF33333D))
            Spacer(Modifier.height(16.dp))
            // 1.30: allow AND deny side by side, always both visible
            // (deny used to sit below the fold, so Aram saw only allow).
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onDeny,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2A2A32)),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp, Blood.copy(alpha = 0.7f))) {
                    Text("رفض", color = Color(0xFFFF5C7A), fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                }
                Button(onClick = onAllow,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                    Text("السماح", color = Color.White, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(Modifier.align(Alignment.TopCenter).offset(y = (-15).dp)
            .clip(RoundedCornerShape(24.dp)).background(Color(0xFF26262E))
            .border(1.dp, Blood.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            CrowAvatar(30)
            Spacer(Modifier.width(8.dp))
            Column {
                Text("الغراب", color = Bone, fontSize = 14.sp,
                    fontWeight = FontWeight.Bold)
                Text("بحاجة إلى موافقة", color = Color(0xFFFF5C7A),
                    fontSize = 12.sp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageBubble(m: Msg, userName: String = "",
                  onReply: () -> Unit = {}, onReact: (String) -> Unit = {},
                  onOpenLink: (String) -> Unit = {},
                  onWrong: () -> Unit = {}) {
    val mine = m.role == "user"
    var shown by remember(m.time, m.text) { mutableStateOf(false) }
    LaunchedEffect(m.time, m.text) { shown = true }
    val enter by animateFloatAsState(if (shown) 1f else 0f, tween(320), label = "enter")
    val time = crow193MessageTime(m.time)
    val mediaOnly = m.file.isNotBlank() && m.text.isBlank()
    val clipboard = LocalClipboardManager.current
    val ctx = LocalContext.current
    var menu by remember(m.time) { mutableStateOf(false) }
    var selecting by remember(m.time) { mutableStateOf(false) }
    // 1.64: long-press options open only after a full 3 seconds
    // (آرام's explicit timing), for the bubble and its attachment.
    val baseVc164 = LocalViewConfiguration.current
    val vc164 = remember(baseVc164) {
        object : ViewConfiguration by baseVc164 {
            override val longPressTimeoutMillis: Long
                get() = CROW164_LONG_PRESS_MS
        }
    }
    // 1.64: reply is swipe-the-message-left (no reply row in the
    // options), with a blood-red crow reply badge revealed behind.
    var swipeDp164 by remember(m.time) { mutableStateOf(0f) }
    val density164 = LocalDensity.current
    Row(Modifier.fillMaxWidth().scale(0.92f + 0.08f * enter),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (!mine) { CrowAvatar(28); Spacer(Modifier.width(4.dp)) }
        Box(Modifier.padding(bottom = if (m.reaction.isNotBlank()) 12.dp else 0.dp)
            .pointerInput(m.time) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (crow164SwipeTriggers(swipeDp164)) onReply()
                        swipeDp164 = 0f
                    },
                    onDragCancel = { swipeDp164 = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        swipeDp164 = crow164SwipeOffsetDp(swipeDp164 +
                            dragAmount / density164.density)
                    })
            }) {
        if (swipeDp164 < 0f) {
            val prog164 = crow164SwipeProgress(swipeDp164)
            Box(Modifier.align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size((30 + 14 * prog164).dp)
                .alpha(0.35f + 0.65f * prog164)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(
                    Color(0xFFE01B3C), Color(0xFF5E0A1C))))
                .border(1.dp, Blood.copy(alpha = 0.8f), CircleShape),
                contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Reply, "رد على الرسالة",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp))
            }
        }
        val gallery172 = crow172MessageFiles(m).size > 1 &&
            crow172MessageMimes(m).all { it.startsWith("image/") }
        val isImage = gallery172 ||
            (m.mime.startsWith("image/") && m.file.isNotBlank())
        CompositionLocalProvider(LocalViewConfiguration provides vc164) {
        Column((Modifier.offset(x = swipeDp164.dp)) then
            (if (isImage) Modifier.widthIn(min = 56.dp,
                max = if (gallery172) 300.dp
                    else CROW166_IMAGE_BUBBLE_MAX_DP.dp)
                .wrapContentWidth()
            else Modifier.widthIn(min = 56.dp,
                max = if (m.file.isNotBlank()) 348.dp else 320.dp)
                    .wrapContentWidth())
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp,
                bottomStart = if (mine) 14.dp else 2.dp, bottomEnd = if (mine) 2.dp else 14.dp))
            .background(if (mine) Brush.horizontalGradient(listOf(Color(0xFF3D0A18), UserBubble)) else Brush.horizontalGradient(listOf(CrowBubble, Color(0xFF1E0A12)))).then(crow194StaticBubbleBorder(14))
            .combinedClickable(onClick = {}, onLongClick = { menu = true })
            .padding(if (mediaOnly) 4.dp else 10.dp)) {
            if (menu) Crow162LongPressMenu(
                mine = mine, hasText = m.text.isNotBlank(),
                hasFile = m.file.isNotBlank(),
                currentReaction = m.reaction,
                onDismiss = { menu = false },
                onReact = { e -> onReact(e) },
                onWrong = { onWrong() },
                onCopy = { clipboard.setText(AnnotatedString(if (mine) m.text else crow193CleanAgentText(m.text))) },
                onSelect = { selecting = true },
                onSaveFile = { saveFileToDownloads(ctx, File(m.file), m.mime) },
                onOpenFile = { openFile(ctx, File(m.file), m.mime) })
            // 1.64: non-focusable popup like the options menu —
            // never steals window focus from Crow's running work.
            if (selecting) Popup(alignment = Alignment.Center,
                onDismissRequest = { selecting = false },
                properties = PopupProperties(focusable = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true)) {
                Column(Modifier.fillMaxWidth(0.92f).clip(RoundedCornerShape(16.dp))
                    .background(Panel).padding(16.dp)) {
                    Text("تحديد النص", fontWeight = FontWeight.Bold, color = Bone)
                    Spacer(Modifier.height(8.dp))
                    var field by remember(m.time) {
                        mutableStateOf(TextFieldValue(m.text,
                            selection = TextRange(0, m.text.length))) }
                    BasicTextField(value = field, onValueChange = { field = it },
                        readOnly = true,
                        textStyle = androidx.compose.ui.text.TextStyle(color = Bone, fontSize = 15.sp),
                        cursorBrush = SolidColor(Blood),
                        modifier = Modifier.heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()))
                    TextButton(onClick = { selecting = false },
                        modifier = Modifier.align(Alignment.End)) { Text("إغلاق") }
                }
            }
            Crow162QuoteInBubble(m.quote, m.quoteRole)
            if (gallery172) Crow172Gallery(m) { menu = true }
            else if (m.file.isNotBlank())
                AttachmentView(m) { menu = true }
            if (m.kind == "plan196") Crow196PlanCard(m)
            else if (m.text.isNotBlank()) RichText(if (mine) m.text else crow193CleanAgentText(m.text), onOpenLink,
                if (mine) "" else userName)
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(if (mine) "$time ✓✓" else time, color = Dim, fontSize = 10.sp)
            }
        }
        }
        if (m.reaction.isNotBlank()) {
            // تفاعل بأسلوب آيفون: شارة دائرية تتداخل مع زاوية الفقاعة
            // بأقصى اليسار. الرسم والخط من نظام الهاتف الحر، لا أصول
            // Apple محمية منسوخة.
            val pop by animateFloatAsState(1f, tween(280), label = "reactionPop")
            // 1.95 (item 5, آرام's video): badge travels WITH
            // its message while swiping, never fixed in place.
            Box(Modifier.align(Alignment.BottomStart)
                .offset(x = crow195ReactionOffsetDp(swipeDp164).dp,
                    y = 10.dp).zIndex(2f).scale(pop)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFF26262E))
                .border(1.5.dp, Color(0xFF0B0507), CircleShape)
                .padding(horizontal = 7.dp, vertical = 3.dp)) {
                CrowEmojiText(m.reaction, 17)
            }
        }
        }
    }
}

/**
 * Inline rendering inside the agent's own words: links are embedded in the
 * sentence itself — blue, underlined, tappable, opening inside Crow's
 * computer exactly like the link cards below (which stay untouched) —
 * alongside **bold** and `code` spans, all bidi-isolated.
 */
fun inlineAnnotated(text: String, onOpenLink: (String) -> Unit = {},
                    userName: String = ""):
        AnnotatedString = buildAnnotatedString {
            appendInline(text, onOpenLink, userName) }

private fun AnnotatedString.Builder.appendInline(
        text: String, onOpenLink: (String) -> Unit,
        userName: String = "") {
    var last = 0
    for (link in inlineLinks(text)) {
        appendInlinePlain(text.substring(last, link.start), onOpenLink, userName)
        withLink(LinkAnnotation.Clickable(
            tag = link.url,
            styles = TextLinkStyles(
                style = SpanStyle(color = Color(0xFF4DA3FF),
                    textDecoration = TextDecoration.Underline),
                pressedStyle = SpanStyle(color = Color(0xFF8FC2FF),
                    textDecoration = TextDecoration.Underline,
                    background = Color(0xFF0A84FF).copy(alpha = 0.18f))),
            linkInteractionListener = { onOpenLink(link.url) })) {
            append(bidiIsolate(link.label))
        }
        last = link.end
    }
    appendInlinePlain(text.substring(last), onOpenLink, userName)
}

// 1.70: the current user's name, when Crow writes it, in sharp
// red bold — any user name, every occurrence in his messages.
private fun AnnotatedString.Builder.appendNameHighlighted(
        text: String, userName: String) {
    // 1.87: file names Crow writes in green bold; the current
    // user's name stays sharp red bold (1.70). File ranges win
    // overlaps so a path is never split by the name colour.
    val fileRanges = crow187FileNameRanges(text)
    val nameRanges = crow169NameRanges(text, userName)
        .filter { n -> fileRanges.none { f ->
            n.first <= f.last && f.first <= n.last } }
    val ranges = (fileRanges.map { it to true } +
        nameRanges.map { it to false })
        .sortedBy { it.first.first }
    if (ranges.isEmpty()) { append(bidiIsolate(text)); return }
    var last = 0
    for ((r, isFile) in ranges) {
        if (r.first < last) continue
        if (r.first > last) append(bidiIsolate(
            text.substring(last, r.first)))
        withStyle(SpanStyle(
            color = if (isFile) Color(0xFF2EE66B)
                else Color(0xFFFF1F3D),
            fontWeight = FontWeight.Bold,
            fontFamily = if (isFile) FontFamily.Monospace
                else null)) {
            append(bidiIsolate(text.substring(r.first, r.last + 1)))
        }
        last = r.last + 1
    }
    if (last < text.length) append(bidiIsolate(text.substring(last)))
}

private fun AnnotatedString.Builder.appendInlinePlain(
        text: String, onOpenLink: (String) -> Unit,
        userName: String = "") {
    val pattern = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`")
    var last = 0
    for (m in pattern.findAll(text)) {
        appendNameHighlighted(stripInline(
            text.substring(last, m.range.first)).replace("**", ""),
            userName)
        if (m.groupValues[1].isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold,
                color = Color(0xFFFFD9E0))) {
                appendInline(m.groupValues[1], onOpenLink, userName)
            }
        } else {
            withStyle(SpanStyle(fontFamily = FontFamily.Monospace,
                color = Color(0xFF9BE7C4),
                background = Color(0xFF0D1F16))) { append(m.groupValues[2]) }
        }
        last = m.range.last + 1
    }
    appendNameHighlighted(stripInline(text.substring(last))
        .replace("**", ""), userName)
}

/**
 * Luxury message rendering: headings, bullets, tables, quotes, copyable code
 * cards and tappable link cards. Arabic text is RTL (caption on the right);
 * English runs are bidi-isolated so mixed sentences stay readable.
 */
@Composable
fun RichText(raw: String, onOpenLink: (String) -> Unit = {},
             userName: String = "") {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    // 1.99.71 heaviness root (typing): every keystroke
    // recomposed the root and re-parsed EVERY visible
    // bubble (blocks + links + annotated text). Parse
    // once per message text; typing then skips bubbles.
    val blocks1971 = remember(raw) { parseBlocks(raw) }
    val links1971 = remember(raw) { extractLinks(raw) }
    val rtl = remember(raw) { isArabicDominant(raw) }
    CompositionLocalProvider(
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            blocks1971.forEach { block ->
                when (block) {
                    is Block.Heading -> Text(inlineAnnotated(block.text, onOpenLink, userName), color = Color(0xFFE01B3C),
                        fontSize = when (block.level) { 1 -> 19.sp; 2 -> 17.sp; else -> 15.sp },
                        fontWeight = FontWeight.Bold, lineHeight = 23.sp,
                        textAlign = TextAlign.Start)
                    is Block.Para -> if (crow162HasEmoji(block.text) &&
                        crow169NameRanges(block.text, userName).isEmpty() &&
                        !block.text.contains("**") && !block.text.contains("`") &&
                        !block.text.contains("http"))
                        Crow162EmojiParagraph(block.text, Bone, 15, 22, rtl)
                    else Text(inlineAnnotated(block.text, onOpenLink, userName), color = Bone,
                        fontSize = 15.sp, lineHeight = 22.sp,
                        textAlign = TextAlign.Start)
                    is Block.Bullet -> Row {
                        if (block.ordered) Text("${block.index}.",
                            color = Blood, fontSize = 13.sp)
                        else CrowEmojiText("🩸", 12)
                        Spacer(Modifier.width(6.dp))
                        Text(inlineAnnotated(block.text, onOpenLink, userName), color = Bone, fontSize = 15.sp,
                            lineHeight = 22.sp, textAlign = TextAlign.Start)
                    }
                    is Block.Quote -> Row(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp)).background(Color(0xFF1E0A12))
                        .padding(8.dp)) {
                        Text(inlineAnnotated(block.text, onOpenLink, userName), color = Dim, fontSize = 14.sp,
                            lineHeight = 20.sp, textAlign = TextAlign.Start)
                    }
                    is Block.Divider -> HorizontalDivider(color = Color(0xFF3A1220))
                    is Block.Code -> Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp)).background(Color(0xFF0A0A10))
                        .border(1.dp, Color(0xFF2A2A3A), RoundedCornerShape(10.dp))) {
                        Row(Modifier.fillMaxWidth().background(Color(0xFF14141F))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(block.lang.ifBlank { "code" }, color = Dim, fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                clipboard.setText(AnnotatedString(block.code))
                            }, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                                Icon(Icons.Filled.ContentCopy, "نسخ الكود",
                                    tint = Color(0xFFE8A0B0), modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("نسخ", color = Color(0xFFE8A0B0), fontSize = 12.sp)
                            }
                        }
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(block.code, color = Color(0xFFD6E4D0), fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace, lineHeight = 18.sp,
                                modifier = Modifier.fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()).padding(10.dp))
                        }
                    }
                    is Block.Table -> Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFF3A1220), RoundedCornerShape(10.dp))) {
                        Row(Modifier.fillMaxWidth().background(Color(0xFF2A0E18))
                            .padding(horizontal = 8.dp, vertical = 6.dp)) {
                            block.header.forEach { cell ->
                                Text(inlineAnnotated(cell, onOpenLink, userName), color = Color(0xFFFFD9E0),
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                            }
                        }
                        block.rows.forEachIndexed { ri, row ->
                            Row(Modifier.fillMaxWidth()
                                .background(if (ri % 2 == 0) Color.Transparent else Color(0xFF140810))
                                .padding(horizontal = 8.dp, vertical = 5.dp)) {
                                block.header.indices.forEach { ci ->
                                    Text(inlineAnnotated(row.getOrElse(ci) { "" }, onOpenLink, userName), color = Bone,
                                        fontSize = 13.sp, lineHeight = 18.sp,
                                        modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                                }
                            }
                        }
                    }
                }
            }
            // Luxury link cards: short elegant title, one-line address,
            // tap opens inside Crow's computer/browser, copy keeps full URL.
            links1971.take(4).forEach { link ->
                val accent = if (link.isOnion) Color(0xFFB388E0)
                    else Color(0xFFE8A0B0)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(
                        if (link.isOnion) Color(0xFF1E0F2A) else Color(0xFF1A0A12),
                        Color(0xFF101018))))
                    .border(1.dp,
                        if (link.isOnion) Color(0xFF7D4698) else Color(0xFF6E2438),
                        RoundedCornerShape(14.dp))
                    .clickable { onOpenLink(link.url) }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape)
                        .background(if (link.isOnion) Color(0xFF2A1440)
                            else Color(0xFF2A0E18))
                        .border(1.dp, accent.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center) {
                        if (link.isOnion) Text("🧅", fontSize = 16.sp)
                        else Icon(Icons.Filled.Link, "رابط", tint = accent,
                            modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text(bidiIsolate(link.title), color = Bone,
                            fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        CompositionLocalProvider(
                            LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Text(link.address, color = accent, fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (link.isOnion)
                                "اضغط للدخول عبر Tor داخل كمبيوتر الغراب"
                            else "اضغط للدخول داخل كمبيوتر الغراب",
                            color = Dim, fontSize = 10.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(link.url))
                    }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ContentCopy, "نسخ الرابط الكامل",
                            tint = Dim, modifier = Modifier.size(16.dp))
                    }
                    Icon(Icons.Filled.OpenInNew, "فتح داخل كمبيوتر الغراب",
                        tint = accent, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
fun TypingBubble(statusText: String = "يكتب") {
    // 1.84: previous effect back — blood drops fall beside the word.
    val transition = rememberInfiniteTransition(label = "crow184drops")
    val dropPhase by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(CROW184_DROP_MS, easing = LinearEasing),
            RepeatMode.Restart), label = "drops")
    Row(verticalAlignment = Alignment.CenterVertically) {
        CrowAvatar(28); Spacer(Modifier.width(4.dp))
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(CrowBubble)
            .border(1.dp, Blood.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                repeat(CROW184_DROP_COUNT) { i ->
                    val progress = crow184DropProgress(dropPhase, i)
                    val drop = crow184DropStretchDp(progress)
                    val alpha = crow184DropAlpha(progress)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE01B3C).copy(alpha = alpha)))
                        Spacer(Modifier.height(drop.dp))
                        Box(Modifier.size(5.dp).clip(CircleShape).background(Blood.copy(alpha = alpha)))
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Crow177StatusWord(statusText, 13)
            }
        }
    }
}

@Composable
fun LoginScreen(store: CrowStore, url: String, reason: String, onDone: (Boolean) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var currentUrl by remember { mutableStateOf(url) }
    var blocked by remember { mutableStateOf(false) }
    var needsUser by remember { mutableStateOf(false) }
    var autoSubmitted by remember { mutableStateOf(false) }
    var attempts by remember { mutableStateOf(0) }
    DisposableEffect(url) {
        CrowBrowser.onPageFinishedHook = { pageUrl ->
            currentUrl = pageUrl
            if (pageUrl.contains("disallowed_useragent") ||
                pageUrl.contains("signin/rejected")) blocked = true
            scope.launch {
                kotlinx.coroutines.delay(600)
                when (CrowBrowser.fillLogin(store)) {
                    "needs-user" -> needsUser = true
                    "submitted", "submitted-step" -> autoSubmitted = true
                    "no-form" -> if (autoSubmitted) {
                        // 1.45: disappearance of the form is not proof;
                        // verify authenticated state from the page itself.
                        val st = crow145WaitAuthenticated(store, 20000)
                        if (crow145ClassifyPage(st, submitted = true) ==
                            Crow145PageState.AUTHENTICATED) {
                            CookieManager.getInstance().flush(); onDone(true)
                        } else needsUser = true
                    } else if (++attempts >= 3) blocked = true
                    "no-credentials" -> blocked = true
                }
            }
        }
        scope.launch { CrowBrowser.open(ctx, url) }
        onDispose { CrowBrowser.onPageFinishedHook = null }
    }
    // Login lives in a normal computer-card-sized panel over the chat
    // backdrop — never a full-screen white page.
    LaunchedEffect(url) {
        // 1.45: SPA transitions may never fire onPageFinished; poll the
        // unified page state at a bounded cadence while waiting.
        while (true) {
            kotlinx.coroutines.delay(3000)
            val st = runCatching { powerPageState(store) }.getOrNull()
                ?: continue
            when (crow145ClassifyPage(st, submitted = autoSubmitted)) {
                Crow145PageState.AUTHENTICATED -> if (autoSubmitted || needsUser) {
                    CookieManager.getInstance().flush(); onDone(true); return@LaunchedEffect
                }
                Crow145PageState.CAPTCHA_OR_2FA,
                Crow145PageState.OTP -> needsUser = true
                Crow145PageState.WEBVIEW_BLOCKED -> blocked = true
                else -> { }
            }
        }
    }
    LaunchedEffect(needsUser, blocked) {
        // CAPTCHA / extra verification is آرام's own step: hand him touch.
        if (needsUser || blocked) CrowBrowser.userControl.value = true
    }
    DisposableEffect(Unit) { onDispose { CrowBrowser.userControl.value = false } }
    Box(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter) {
        Column(Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(Panel)
            .border(1.dp, Blood.copy(alpha = 0.65f), RoundedCornerShape(20.dp))
            .padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("الغراب يسجّل دخوله بنفسه", fontWeight = FontWeight.Bold, color = Bone)
                    Text(reason + " — يملأ ويرسل تلقائياً بإيميله المشفر؛ تدخّلك فقط عند CAPTCHA/تحقق إضافي.",
                        color = Dim, fontSize = 12.sp)
                    Text(CrowBrowser.networkBadge(), color = Color(0xFF9BE7C4), fontSize = 11.sp)
                    Text(CrowBrowser.url.value.ifBlank { url }, color = Dim, fontSize = 10.sp,
                        maxLines = 1, fontFamily = FontFamily.Monospace)
                }
                TextButton(onClick = { onDone(false) }) { Text("إلغاء", color = Dim) }
            }
            if (needsUser) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp)).background(Color(0xFF2A0E18)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("الموقع طلب CAPTCHA أو تحققاً إضافياً — أكمله أنت هنا يا آرام، ولا أتجاوزه. بعدها أتابع وحدي.",
                    color = Color(0xFFE8A0B0), fontSize = 12.sp, modifier = Modifier.weight(1f))
            }
            if (blocked) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp)).background(Panel2).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("تعذّر إكمال الدخول تلقائياً هنا (رفض WebView أو لا نموذج دخول أو بيانات ناقصة بالإعدادات). " +
                    "افتحه بمتصفحك العادي أو أكمل إيميل الغراب بالإعدادات.",
                    color = Color(0xFFE8A0B0), fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(currentUrl))) }
                    catch (e: Throwable) { }
                }) { Text("فتح بالمتصفح") }
            }
            Spacer(Modifier.height(8.dp))
            CrowBrowserBox(Modifier.fillMaxWidth().height(340.dp))
            Spacer(Modifier.height(10.dp))
            Button(onClick = {
                scope.launch {
                    // «أكملت» starts verification; only proven
                    // AUTHENTICATED state completes the login.
                    val st = crow145WaitAuthenticated(store, 30000)
                    if (crow145ClassifyPage(st, submitted = true) ==
                        Crow145PageState.AUTHENTICATED) {
                        CookieManager.getInstance().flush(); onDone(true)
                    } else needsUser = true
                }
            }, modifier = Modifier.align(Alignment.End),
                colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("أكملت الدخول") }
        }
    }
}

@Composable
fun SettingsScreen(store: CrowStore, back: () -> Unit,
        expandConnectors: Boolean = false,
        returnConnectorId: String = "",
        onOpenConnector: (String) -> Unit = {}) {
    // Application-level scope: work survives leaving the chat/screen.
    val scope = remember { kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.Main) }
    var userName by remember { mutableStateOf(store.userName) }
    var azureEndpoint by remember { mutableStateOf(store.azureEndpoint) }
    var model by remember { mutableStateOf(store.azureModel) }
    var azureKey by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    // 1.93 (items 12-14): every result appears inside its own
    // slot, never in a banner at the list bottom.
    var notes193 by remember {
        mutableStateOf<Map<String, String>>(emptyMap()) }
    fun note193(slot: String, msg: String) {
        notes193 = notes193 + (slot to msg) }
    val crash = remember { readCrashLog(store.appContext) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 48.dp)) {
        // 1.74: luxury crow hero header (avatar, title, lock line).
        Crow174SettingsHero(back)
        Spacer(Modifier.height(16.dp))
        if (expandConnectors) {
            // Return from connector linking: Connectors
            // section expanded at once, chosen app first
            // and highlighted — never back to chat/closed.
            val chosen = crow19954Connector(
                returnConnectorId)
            val ordered = listOfNotNull(chosen) +
                CROW19954_CONNECTORS.filter {
                    it.id != returnConnectorId }
            Crow195LuxuryPanel(
                crow157Isolate(CROW19958_CONNECTORS_TITLE),
                if (chosen != null) crow157Isolate(
                    chosen.name) else "",
                true) {
                Text(crow157Isolate(
                    CROW19958_CONNECTORS_DESC),
                    color = Dim, fontSize = 12.sp,
                    lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                ordered.forEach { c ->
                    val connected =
                        crow19954IsConnected(store, c)
                    val account =
                        crow19958AccountName(store, c)
                    Row(Modifier.fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (c.id ==
                                returnConnectorId)
                            Blood.copy(alpha = 0.28f)
                            else Panel2)
                        .border(1.dp, if (c.id ==
                                returnConnectorId) Blood
                            else Blood.copy(alpha = 0.35f),
                            RoundedCornerShape(16.dp))
                        .clickable {
                            onOpenConnector(
                                if (connected) c.homeUrl
                                else c.loginUrl) }
                        .padding(horizontal = 14.dp,
                            vertical = 11.dp),
                        verticalAlignment =
                            Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(crow157Isolate(c.name),
                                color = Bone,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold)
                            Text(crow157Isolate(when {
                                connected &&
                                    account.isNotBlank() ->
                                    "مربوط ✓ — " + account
                                connected -> "مربوط ✓"
                                else -> "غير مربوط" }),
                                color = Dim, fontSize = 12.sp)
                        }
                        Text("›", color = Color(0xFFE8A0B0),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Crow162SettingsSection("👤", "Identity",
            crow194SettingsDescription("Identity")) {
        // 1.96 item 5: luxurious Identity card.
        Crow195LuxuryPanel("هويتك عند الغراب",
            if (store.userName.isNotBlank()) "محفوظة" else "غير محفوظة",
            store.userName.isNotBlank()) {
        OutlinedTextField(userName, { userName = it },
            Modifier.fillMaxWidth(),
            label = { Text("اسمك") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            store.userName = userName
            userName = store.userName
            note193("identity", "حُفظ الاسم بنجاح ✓ سيخاطبك الغراب باسم: " +
                crow163DisplayName(store.userName))
        }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Blood)) { Text("حفظ الاسم") }
        }
        Crow193InlineNote(notes193["identity"].orEmpty())
        }
        Crow162SettingsSection("🧠", "Crow Mind",
            crow194SettingsDescription("Crow Mind"),
            ) {
        // 1.96 item 5: luxurious Crow Mind card.
        Crow195LuxuryPanel("عقل الغراب",
            if (store.secrets.has("azure_key")) "مختوم ومشفر" else "غير مكتمل",
            store.secrets.has("azure_key")) {
        OutlinedTextField(azureEndpoint, { azureEndpoint = it }, Modifier.fillMaxWidth(),
            label = { Text("نقطة النهاية (Endpoint)") },
            placeholder = { Text("الرابط الكامل لنقطة النهاية", color = Dim) },
            singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(azureKey, { azureKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("azure_key"))
                "مفتاح API (محفوظ — يُترك فارغاً للإبقاء عليه)" else "مفتاح API") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(model, { model = it }, Modifier.fillMaxWidth(),
            label = { Text("اسم النموذج") }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            try {
                store.azureEndpoint = azureEndpoint.trim().replace(Regex("\\s+"), "")
                store.azureModel = model
                if (azureKey.isNotBlank()) store.secrets.put("azure_key", azureKey.trim())
                azureKey = ""
                note193("mind", "حُفظ عقل الغراب مشفراً ✓")
            } catch (e: Throwable) {
                logHandledError(store.appContext, "settings-save", e)
                note193("mind", "تعذّر الحفظ: ${e.message ?: e.javaClass.simpleName}. يُرجى المحاولة مجدداً.")
            }
        }, modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("حفظ") }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
            scope.launch {
                note193("mind", "جارٍ اختبار عقل الغراب…")
                note193("mind", testConnection("azure", azureEndpoint,
                    azureKey.ifBlank { store.secrets.get("azure_key") }, model))
            }
        }) { Text("اختبار الاتصال") }
        }
        Crow193InlineNote(notes193["mind"].orEmpty())
        }
        Crow162SettingsSection("🩸", CROW19915_POWER_TITLE,
            crow194SettingsDescription(CROW19915_POWER_TITLE)) {
        // 1.99.15 (آرام): backup brain key only — the system
        // auto-detects its provider/model by really connecting.
        var powerKey by remember { mutableStateOf("") }
        var powerStatus by remember {
            mutableStateOf(store.crowPowerVerified) }
        var powerBusy by remember { mutableStateOf(false) }
        Crow195LuxuryPanel("قوة الغراب الاحتياطية",
            when {
                store.crowPowerVerified.startsWith("تم التحقق") ->
                    "متصلة ✓"
                store.secrets.has("crow_power_key") -> "محفوظة"
                else -> "غير مربوطة" },
            store.crowPowerVerified.startsWith("تم التحقق")) {
        Text("عقل احتياطي وظيفته الوحيدة إصلاح فشل البناء " +
            "حين يعجز الغراب بعد استشارة DeepSeek. يُوضع " +
            "المفتاح وحده — Gemini المجاني من Google AI " +
            "Studio أو أي نموذج متوافق مع OpenAI — فيتصل " +
            "النظام به تلقائياً ويتأكد من مزوده ونموذجه. " +
            "يُحفظ مشفراً ولا يظهر مطلقاً.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(powerKey, { powerKey = it },
            Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("crow_power_key"))
                "مفتاح قوة الغراب (محفوظ — فارغ للإبقاء والتحقق)"
                else "مفتاح قوة الغراب") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        Crow195LuxuryButton(
            if (powerBusy) "جارٍ الاتصال والتحقق…"
            else "حفظ والتحقق التلقائي",
            Modifier.fillMaxWidth(), enabled = !powerBusy) {
            val candidate = powerKey.ifBlank {
                store.secrets.get("crow_power_key") }
            if (candidate.isBlank()) {
                powerStatus = "إتصال فاشل (المفتاح فارغ)"
            } else {
                powerBusy = true
                powerStatus = "جارٍ الاتصال بالمفتاح والتحقق " +
                    "من مزوده ونموذجه…"
                scope.launch {
                    val v = crow19915VerifyKey(candidate)
                    if (v.ok) {
                        if (powerKey.isNotBlank())
                            store.secrets.put("crow_power_key",
                                powerKey.trim())
                        store.crowPowerProvider = v.label
                        store.crowPowerBase = v.base
                        store.crowPowerModel = v.model
                        store.crowPowerVerified = v.message
                    } else {
                        store.crowPowerVerified = v.message
                    }
                    powerKey = ""
                    powerStatus = v.message
                    powerBusy = false
                }
            }
        }
        if (powerStatus.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(powerStatus,
                color = if (powerStatus.startsWith("تم التحقق"))
                    Color(0xFF2ECC71)
                    else if (powerStatus.startsWith("إتصال فاشل"))
                    Color(0xFFFF4D5E) else Dim,
                fontSize = 13.sp, fontWeight = FontWeight.Bold,
                lineHeight = 19.sp)
        }
        if (store.crowPowerProvider.isNotBlank() &&
            store.crowPowerModel.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("المزود المكتشف: ${store.crowPowerProvider} — " +
                "النموذج: ${store.crowPowerModel}",
                color = Dim, fontSize = 12.sp)
        }
        }
        Spacer(Modifier.height(4.dp))
        // 1.99.20 (آرام): the guardian conversation never
        // shows in Settings — only tapping Crow Guardian
        // opens it.
        Crow193InlineNote(notes193["power"].orEmpty())
        }
        // 1.99.62 (آرام): Connectors fourth.
        // 1.99.54: old Social Tokens slot replaced entirely
        // by app connectors, same 🔗 icon + section design.
        if (!expandConnectors) {
            Crow19954ConnectorsSection(store,
                onOpenConnector) {
                note193("connectors", it) }
            Crow193InlineNote(
                notes193["connectors"].orEmpty())
        }
        Crow162SettingsSection("👁️", "Vision",
            crow194SettingsDescription("Vision")) {
        // 1.96 item 5: luxurious Vision card.
        Crow195LuxuryPanel("رؤية الغراب",
            when (store.visionSupport) {
                "supported" -> "مدعومة ✓"
                "unsupported" -> "غير مدعومة"
                else -> "لم تُختبر بعد" },
            store.visionSupport == "supported") {
        Text("الرؤية قدرة مستقلة عن نموذج النص: إن كان النموذج يدعم الصور فتُترك فارغة، " +
            "وإلا تُدخل نقطة نهاية نموذج الرؤية واسمه ومفتاحه هنا. تُحفظ مشفرة، " +
            "ويتحقق اختبار الرؤية من التوافق بصورة صغيرة دون افتراض.",
            color = Dim, fontSize = 12.sp)
        var visionEndpoint by remember { mutableStateOf(store.visionEndpoint) }
        var visionModel by remember { mutableStateOf(store.visionModel) }
        var visionKey by remember { mutableStateOf("") }
        OutlinedTextField(visionEndpoint, { visionEndpoint = it },
            Modifier.fillMaxWidth(),
            label = { Text("نقطة نهاية الرؤية (فارغ = عقل الغراب)") },
            singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(visionModel, { visionModel = it },
            Modifier.fillMaxWidth(),
            label = { Text("اسم نموذج الرؤية (فارغ = نموذج العقل)") },
            singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(visionKey, { visionKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("vision_key"))
                "مفتاح الرؤية (محفوظ ✓ — فارغ للإبقاء)" else "مفتاح الرؤية (اختياري)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Row(Modifier.padding(top = 8.dp)) {
            Button(onClick = {
                store.visionEndpoint = visionEndpoint.trim().replace(Regex("\\s+"), "")
                store.visionModel = visionModel
                if (visionKey.isNotBlank()) store.secrets.put("vision_key", visionKey.trim())
                visionKey = ""; store.visionSupport = ""
                note193("vision", "حُفظ نموذج الرؤية مشفراً ✓")
            }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("حفظ الرؤية") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                scope.launch {
                    note193("vision", "جارٍ اختبار توافق الرؤية فعلياً…")
                    note193("vision", crow145VisionTest(store))
                }
            }) { Text("اختبار الرؤية") }
        }
        }
        Crow193InlineNote(notes193["vision"].orEmpty())
        }
        Crow162SettingsSection("🐙", "GitHub Link",
            crow194SettingsDescription("GitHub Link")) {
        GithubConnectCard(store) { note193("github", it) }
        Crow193InlineNote(notes193["github"].orEmpty())
        }
        Crow162SettingsSection("🛡️", "Consent",
            crow194SettingsDescription("Consent")) {
        // 1.95 item 3: luxurious consent card, animated switches.
        var approveAlways by remember { mutableStateOf(store.approveAlways) }
        Crow195ConsentRow("الموافقة التلقائية",
            "عند التفعيل ينفّذ الغراب الإجراءات الحساسة مباشرة دون بطاقة موافقة؛ وعند التعطيل تظهر البطاقة بجميع تفاصيل الإجراء والمحتوى والملفات قبل التنفيذ.",
            approveAlways) {
            approveAlways = it; store.approveAlways = it
            note193("consent", if (it) "الموافقة التلقائية مفعّلة ✓" else "الموافقة التلقائية معطّلة — تظهر بطاقة الموافقة عند كل إجراء حساس")
        }
        var proactive by remember { mutableStateOf(store.proactive) }
        Crow195ConsentRow("وعي الغراب ومبادرته",
            "يبادر بالمراسلة عند بقاء مهمة معلّقة، ويقترح أفكاراً مستمدة من الطلبات الأخيرة عبر إشعارات مدروسة (ثماني مرات يومياً كحد أقصى، مع سكون من الحادية عشرة ليلاً حتى الثامنة صباحاً).",
            proactive) {
            proactive = it; store.proactive = it
            note193("consent", if (it) "وعي الغراب ومبادرته مفعّلة ✓" else "وعي الغراب ومبادرته معطّلة")
            if (it) scheduleProactive(store.appContext)
        }
        Crow193InlineNote(notes193["consent"].orEmpty())
        }
        Crow162SettingsSection("📱", "Agent Phone",
            crow194SettingsDescription("Agent Phone")) {
        // 1.95 item 2: luxurious phone card.
        var agentPhone by remember { mutableStateOf(store.agentPhone) }
        Crow195LuxuryPanel("رقم هاتف الوكيل",
            if (store.agentPhone.isNotBlank()) "محفوظ" else "غير محفوظ",
            store.agentPhone.isNotBlank()) {
        Text("الرقم الحقيقي مع رمز الدولة (مثال: +964...). يُحفظ على الجهاز ويُستخدم لتعبئة نماذج تسجيل الدخول وإنشاء الحساب، ويُدخل رمز التحقق يدوياً. لا تُستخدم أرقام وهمية ولا يُتجاوز تحقق الرسائل النصية.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(agentPhone, { agentPhone = it }, Modifier.fillMaxWidth(),
            label = { Text("رقم الهاتف مع رمز الدولة") },
            placeholder = { Text("+9647xxxxxxxxx", color = Dim) }, singleLine = true)
        Spacer(Modifier.height(12.dp))
        Crow195LuxuryButton("حفظ الرقم", Modifier.fillMaxWidth()) {
            store.agentPhone = agentPhone
            note193("phone", "حُفظ رقم الهاتف ✓") }
        }
        Crow193InlineNote(notes193["phone"].orEmpty())
        }
        Crow162SettingsSection("✉️", "Crow Mail",
            crow194SettingsDescription("Crow Mail")) {
        // 1.95 item 1: luxurious mail card, two sealed panels.
        var agentEmail by remember { mutableStateOf(store.secrets.get("agent_email")) }
        var agentEmailPass by remember { mutableStateOf("") }
        Crow195LuxuryPanel("بريد الغراب الخاص",
            if (store.secrets.has("agent_email_pass")) "مختوم ومشفر" else "غير مكتمل",
            store.secrets.has("agent_email_pass")) {
        Text("بريد Google مخصص للغراب. تُحفظ كلمة السر مشفرة عبر AndroidKeyStore ولا تظهر مطلقاً، ويستخدمه الغراب لتسجيل الدخول إلى المواقع؛ وعند طلب تحقق إضافي أو CAPTCHA تظهر نافذة لإكماله يدوياً دون تجاوز.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(agentEmail, { agentEmail = it }, Modifier.fillMaxWidth(),
            label = { Text("بريد الغراب") },
            placeholder = { Text("crow.agent@gmail.com", color = Dim) }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(agentEmailPass, { agentEmailPass = it }, Modifier.fillMaxWidth(),
            label = { Text("كلمة سر البريد") },
            placeholder = { Text(
                if (store.secrets.has("agent_email_pass")) "كلمة السر محفوظة مشفرة — تُدخل جديدة للتغيير"
                else "كلمة سر الإيميل", color = Dim) },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        Crow195LuxuryButton("حفظ الإيميل", Modifier.fillMaxWidth()) {
            store.secrets.put("agent_email", agentEmail.trim())
            if (agentEmailPass.isNotBlank()) store.secrets.put("agent_email_pass", agentEmailPass)
            agentEmailPass = ""; note193("mail", "حُفظ إيميل الغراب مشفراً ✓") }
        }
        var gmailAppPass by remember { mutableStateOf("") }
        Crow195LuxuryPanel("كلمة سر تطبيق Gmail",
            if (store.secrets.has("gmail_app_password")) "مختومة ومشفرة" else "غير محفوظة",
            store.secrets.has("gmail_app_password")) {
        Text("لقراءة الرسائل والأكواد مباشرة. لا يقبل Google كلمة السر الاعتيادية عبر IMAP. من حساب الغراب: يُفعّل التحقق بخطوتين ثم تُنشأ كلمة سر تطبيق وتُلصق هنا؛ تُحفظ مشفرة ولا تظهر مطلقاً، وبها يقرأ الغراب رسائله ورموز التأكيد مباشرة دون متصفح.",
            color = Dim, fontSize = 12.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(gmailAppPass, { gmailAppPass = it }, Modifier.fillMaxWidth(),
            label = { Text("كلمة سر التطبيق") },
            placeholder = { Text(
                if (store.secrets.has("gmail_app_password")) "محفوظة مشفرة — تُدخل جديدة للتغيير"
                else "App Password من حساب الغراب", color = Dim) },
            singleLine = true,
            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        Crow195LuxuryButton("حفظ كلمة سر التطبيق", Modifier.fillMaxWidth()) {
            if (gmailAppPass.isNotBlank())
                store.secrets.put("gmail_app_password", gmailAppPass.replace(" ", ""))
            gmailAppPass = ""; note193("mail", "حُفظت كلمة سر تطبيق Gmail مشفرة ✓") }
        }
        Crow193InlineNote(notes193["mail"].orEmpty())
        }
        Crow162SettingsSection("📁", "Device Files",
            crow194SettingsDescription("Device Files")) {
        // 1.96 item 5: luxurious Device Files card.
        Crow195LuxuryPanel("ملفات الجهاز",
            if (store.secrets.has("device_tree_uri")) "مجلد ممنوح" else "لا مجلد ممنوح",
            store.secrets.has("device_tree_uri")) {
        Text("يُختار مجلد واحد من الجهاز يُمنح الغراب صلاحية قراءته (صور ومستندات ومشاريع)؛ ولا يصل إلى أي شيء خارجه، ويمكن إلغاء المنح من إعدادات أندرويد.",
            color = Dim, fontSize = 12.sp)
        val ctxSettings = LocalContext.current
        val treeLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                try {
                    ctxSettings.contentResolver.takePersistableUriPermission(uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                } catch (_: Throwable) { }
                store.secrets.put("device_tree_uri", uri.toString())
                note193("files", "مُنح مجلد الجهاز للغراب ✓")
            }
        }
        Button(onClick = { treeLauncher.launch(null) },
            colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.padding(top = 8.dp)) {
            Text(if (store.secrets.has("device_tree_uri"))
                "تغيير مجلد الجهاز الممنوح" else "اختيار مجلد من الجهاز") }
        }
        Crow193InlineNote(notes193["files"].orEmpty())
        }
        Crow162SettingsSection("🔑", "Model Keys",
            crow194SettingsDescription("Model Keys")) {
        // 1.96 item 5: luxurious Model Keys card.
        Crow195LuxuryPanel("مفاتيح النماذج",
            "مختومة ومشفرة", true) {
        Text("تُلصق مفاتيح DeepSeek أو Gemini أو Qwen أو OpenAI هنا عند توفرها؛ تُحفظ مشفرة ولا تظهر مطلقاً، وبها يستشير الغراب النموذج مباشرة دون تصفح. يُترك غير المتوفر فارغاً، ودونها تتم الاستشارة عبر صفحات النماذج.",
            color = Dim, fontSize = 12.sp)
        var dsKey by remember { mutableStateOf("") }
        var gmKey by remember { mutableStateOf("") }
        var qwKey by remember { mutableStateOf("") }
        var oaKey by remember { mutableStateOf("") }
        listOf(
            Triple("DeepSeek API key", dsKey, { v: String -> dsKey = v }),
            Triple("Gemini API key", gmKey, { v: String -> gmKey = v }),
            Triple("Qwen API key", qwKey, { v: String -> qwKey = v }),
            Triple("OpenAI API key", oaKey, { v: String -> oaKey = v })
        ).forEach { (label, value, set) ->
            OutlinedTextField(value, set, Modifier.fillMaxWidth(),
                label = { Text(label + " (فارغ للإبقاء)") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation())
        }
        Button(onClick = {
            if (dsKey.isNotBlank()) store.secrets.put("model_api_key_deepseek", dsKey.trim())
            if (gmKey.isNotBlank()) store.secrets.put("model_api_key_gemini", gmKey.trim())
            if (qwKey.isNotBlank()) store.secrets.put("model_api_key_qwen", qwKey.trim())
            if (oaKey.isNotBlank()) store.secrets.put("model_api_key_openai", oaKey.trim())
            dsKey = ""; gmKey = ""; qwKey = ""; oaKey = ""
            note193("keys", "حُفظت مفاتيح API النماذج مشفرة ✓")
        }, colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.padding(top = 8.dp)) { Text("حفظ مفاتيح النماذج") }
        }
        Crow193InlineNote(notes193["keys"].orEmpty())
        }
        Crow162SettingsSection("🎨", "Media Key",
            crow194SettingsDescription("Media Key")) {
        // 1.96 item 5: luxurious Media Key card.
        Crow195LuxuryPanel("مفتاح الوسائط",
            if (store.secrets.has("media_key")) "مختوم ومشفر" else "المجاني يعمل",
            store.secrets.has("media_key")) {
        Text("تتوفر أكثر من عشرين أداة للصور والفيديو بتبديل تلقائي. دون مفتاح يُستخدم المجاني المتاح، " +
            "وعند إضافة مفتاح مجاني واحد (pollinations أو zhipu أو siliconflow أو together أو fal أو huggingface أو cloudflare:account) " +
            "تصبح الصور أسرع وأكثر استقراراً. يُحفظ المفتاح مشفراً.", color = Dim, fontSize = 12.sp)
        var mediaProvider by remember { mutableStateOf(store.mediaProvider) }
        var mediaKey by remember { mutableStateOf("") }
        OutlinedTextField(mediaProvider, { mediaProvider = it }, Modifier.fillMaxWidth(),
            label = { Text("المزود: pollinations / zhipu / siliconflow / together / fal / huggingface") },
            singleLine = true)
        OutlinedTextField(mediaKey, { mediaKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("media_key"))
                "مفتاح الوسائط (محفوظ ✓ — فارغ للإبقاء)" else "مفتاح الوسائط المجاني") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Button(onClick = {
            store.mediaProvider = mediaProvider
            if (mediaKey.isNotBlank()) store.secrets.put("media_key", mediaKey.trim())
            mediaKey = ""; note193("media", "حُفظ مفتاح الوسائط مشفراً ✓")
        }, colors = ButtonDefaults.buttonColors(containerColor = Blood),
            modifier = Modifier.padding(top = 8.dp)) { Text("حفظ مفتاح الوسائط") }
        }
        Crow193InlineNote(notes193["media"].orEmpty())
        }
        if (crash.isNotBlank()) {
            Crow162SettingsSection("🐛", "Local Log",
                crow194SettingsDescription("Local Log")) {
            Text(crash.take(1000), color = Dim, fontSize = 11.sp)
            }
        }
        Crow162SettingsSection("🩸", "Crow Skills",
            crow194SettingsDescription("Crow Skills")) {
        // 1.96 item 5: luxurious Crow Skills card.
        Crow195LuxuryPanel("مهارات الغراب", "قابلة للتعديل", true) {
        SkillsSection(store)
        }
        }
    }
}


/**
 * Direct GitHub connect window, Muse-style: OAuth device flow with a code
 * آرام approves in his own GitHub session — no token to paste. GitHub
 * requires an OAuth app client_id; آرام creates it once (one guided step,
 * saved forever), after that connecting is one tap + code approval.
 * A manual token stays as a collapsed fallback.
 */
@Composable
fun GithubConnectCard(store: CrowStore, onNote: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var clientId by remember { mutableStateOf(store.githubClientId) }
    var userCode by remember { mutableStateOf("") }
    var verifyUrl by remember { mutableStateOf("") }
    var connecting by remember { mutableStateOf(false) }
    var login by remember { mutableStateOf(store.githubLogin) }
    var manualToken by remember { mutableStateOf("") }
    var savingToken by remember { mutableStateOf(false) }
    // 1.99.58 (آرام): the connector account is the real one
    // shown here; the manual-token fallback is disabled
    // while a connector account is linked, and only when
    // no connector is linked may a token be added — then
    // it is the real account.
    val connectorLinked = crow19958GithubConnectorLinked(store)
    // On disconnect the parked settings-token flag is
    // cleared, so the token alternative is usable again.
    LaunchedEffect(connectorLinked) {
        if (!connectorLinked)
            crow19958ClearGithubDisabled(store) }
    val connectorAccount = crow19958AccountName(store,
        crow19954Connector("github")!!)
    val clipboard = LocalClipboardManager.current
    // 1.95 item 4: luxurious GitHub card frame.
    Card(Modifier.fillMaxWidth()
        .shadow(10.dp, RoundedCornerShape(20.dp),
            ambientColor = Blood.copy(alpha = 0.4f),
            spotColor = Blood.copy(alpha = 0.4f))
        .border(1.dp, Brush.linearGradient(listOf(
            Color(0xFFFF5C74).copy(alpha = 0.7f),
            Blood.copy(alpha = 0.4f), Color(0xFF3D0A18))),
            RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = Panel2),
        shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Crow180ArtMedallion("🐙", 46, 36, 0.85f)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(crow157Isolate("ربط GitHub"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Bone)
                    Text(crow157Isolate(when {
                        connectorLinked &&
                            connectorAccount.isNotBlank() ->
                            "مرتبط من الموصلات بحساب " +
                                connectorAccount + " ✓"
                        connectorLinked ->
                            "مرتبط من الموصلات ✓ — حساب " +
                                "الموصلات هو الأساسي"
                        login.isNotBlank() ->
                            "مرتبط بحساب $login ✓"
                        else ->
                            "ربط الحساب مباشرة لتمكين الغراب من الكتابة في المستودعات والرفع إليها."
                        }), color = Dim, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (connectorLinked) {
                // Connector account is the real one: the
                // WHOLE alternative (Client ID / device
                // flow / manual token / token test) is
                // hidden while it is linked.
                Text(crow157Isolate(
                    "حساب الموصلات هو الأساسي" +
                    (if (connectorAccount.isNotBlank())
                        ": " + connectorAccount else "")) +
                    " — خيارات الربط البديلة معطّلة " +
                    "ومخفية ما دام مربوطاً من " +
                    crow157Isolate("Connectors") + ".",
                    color = Dim, fontSize = 12.sp,
                    lineHeight = 18.sp)
            } else if (login.isNotBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Crow195LuxuryButton("اختبار الاتصال",
                        Modifier.weight(1f)) {
                        scope.launch {
                            onNote("جارٍ اختبار GitHub…")
                            onNote(testConnection("github", "",
                                store.secrets.get("github_token"), ""))
                        } }
                    Crow195GhostButton("فصل الحساب",
                        Modifier.weight(1f)) {
                        store.secrets.put("github_token", "")
                        crow19958ClearGithubDisabled(store)
                        store.githubLogin = ""
                        login = ""; onNote("تم فصل GitHub.") }
                }
            } else if (userCode.isNotBlank()) {
                Text("تُفتح صفحة GitHub ويُدخل هذا الرمز للموافقة:", color = Bone, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                Text(userCode, color = Color(0xFFE01B3C), fontSize = 30.sp,
                    fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                        .clickable { clipboard.setText(AnnotatedString(userCode)) }
                        .clip(RoundedCornerShape(12.dp)).background(Color(0xFF0A0A10))
                        .padding(horizontal = 18.dp, vertical = 10.dp))
                Text("يُضغط الرمز لنسخه", color = Dim, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(verifyUrl))) }
                    catch (e: Throwable) { /* ignore */ }
                }, modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                    Text("فتح GitHub للموافقة") }
                if (connecting) Text("بانتظار الموافقة على GitHub…", color = Dim,
                    fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            } else {
                if (clientId.isBlank()) {
                    Text("خطوة واحدة في المرة الأولى فقط: إنشاء تطبيق ربط بسيط في حساب GitHub " +
                        "(New OAuth App، بأي اسم، وHomepage بأي رابط)، ثم نسخ Client ID ولصقه هنا. " +
                        "يُحفظ بصورة دائمة، وبعدها يتم الربط بضغطة واحدة ورمز موافقة، دون أي رمز وصول.",
                        color = Dim, fontSize = 12.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        try { ctx.startActivity(Intent(Intent.ACTION_VIEW,
                            Uri.parse("https://github.com/settings/applications/new"))) }
                        catch (e: Throwable) { /* ignore */ }
                    }, modifier = Modifier.fillMaxWidth()) { Text("فتح صفحة إنشاء تطبيق الربط") }
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(clientId, { clientId = it }, Modifier.fillMaxWidth(),
                    label = { Text("Client ID (مرة واحدة)") }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    store.githubClientId = clientId.trim()
                    connecting = true
                    scope.launch {
                        val started = githubDeviceStart(clientId.trim())
                        if (started == null) {
                            connecting = false
                            onNote("تعذّر بدء ربط GitHub: يُتحقق من Client ID ومن الشبكة.")
                        } else {
                            userCode = started.first; verifyUrl = started.second
                            val token = githubDevicePoll(clientId.trim(), started.third)
                            connecting = false
                            if (token.isBlank()) {
                                userCode = ""
                                onNote("لم تكتمل الموافقة على GitHub؛ يُرجى المحاولة مجدداً.")
                            } else {
                                store.secrets.put("github_token", token)
                                val who = testConnection("github", "", token, "")
                                login = who.substringAfter("الحساب: ").trim()
                                store.githubLogin = login
                                userCode = ""
                                onNote("ارتبط GitHub بحساب $login ✓")
                            }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth(), enabled = !connecting,
                    colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                    Text(if (connecting) "جارٍ الاتصال…" else "ربط الحساب على GitHub") }
            }
            // 1.99.58 (آرام): fallback token — disabled while
            // a connector account is linked; otherwise the
            // user may add a token and it is the real
            // account. Encrypted, never shown after saving.
            if (crow19958FallbackEnabled(connectorLinked)) {
            Spacer(Modifier.height(14.dp))
                Text("البديل: إن لم تربط حساباً من " +
                    "الموصلات تستطيع إضافة توكن هنا " +
                    "ويكون هو الحساب الحقيقي. يُحفظ " +
                    "مشفراً ولا يظهر بعد الحفظ.",
                    color = Dim, fontSize = 12.sp,
                    lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(manualToken,
                    { manualToken = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("توكن GitHub (بديل)") },
                    singleLine = true,
                    visualTransformation =
                        PasswordVisualTransformation())
                Spacer(Modifier.height(8.dp))
                Crow195LuxuryButton(
                    if (savingToken) "جارٍ التحقق…"
                    else "حفظ التوكن والتحقق",
                    Modifier.fillMaxWidth()) {
                    val tok = manualToken.trim()
                    if (tok.isBlank()) {
                        onNote("أدخل التوكن أولاً.")
                    } else if (!savingToken) {
                        savingToken = true
                        scope.launch {
                            val who = testConnection(
                                "github", "", tok, "")
                            savingToken = false
                            if (who.contains("متصل")) {
                                store.secrets.put(
                                    "github_token", tok)
                                login = who.substringAfter(
                                    "الحساب: ").trim()
                                store.githubLogin = login
                                manualToken = ""
                                onNote("ارتبط GitHub " +
                                    "بحساب $login ✓ " +
                                    "التوكن مشفر ولا يظهر.")
                            } else onNote(who)
                        }
                    }
                }
            }
        }
    }
}

/** Start GitHub OAuth device flow; returns user_code, verification_uri, device_code. */
suspend fun githubDeviceStart(clientId: String): Triple<String, String, String>? {
    if (clientId.isBlank()) return null
    return try {
        val (code, body) = Http.request("https://github.com/login/device/code", "POST",
            "client_id=" + java.net.URLEncoder.encode(clientId, "UTF-8") + "&scope=repo%20workflow",
            mapOf("Accept" to "application/json",
                "Content-Type" to "application/x-www-form-urlencoded"), 25000)
        if (code !in 200..299) return null
        val o = org.json.JSONObject(body)
        val user = o.optString("user_code"); val uri = o.optString("verification_uri")
        val device = o.optString("device_code")
        if (user.isBlank() || device.isBlank()) null
        else Triple(user, uri.ifBlank { "https://github.com/login/device" }, device)
    } catch (e: Throwable) { null }
}

/** Poll GitHub until آرام approves the device code (max ~5 minutes). */
suspend fun githubDevicePoll(clientId: String, deviceCode: String): String {
    repeat(60) {
        kotlinx.coroutines.delay(5000)
        try {
            val (code, body) = Http.request("https://github.com/login/oauth/access_token", "POST",
                "client_id=" + java.net.URLEncoder.encode(clientId, "UTF-8") +
                    "&device_code=" + java.net.URLEncoder.encode(deviceCode, "UTF-8") +
                    "&grant_type=urn:ietf:params:oauth:grant-type:device_code",
                mapOf("Accept" to "application/json",
                    "Content-Type" to "application/x-www-form-urlencoded"), 25000)
            if (code in 200..299) {
                val o = org.json.JSONObject(body)
                val token = o.optString("access_token")
                if (token.isNotBlank()) return token
                if (o.optString("error") == "access_denied" ||
                    o.optString("error") == "expired_token") return ""
            }
        } catch (e: Throwable) { /* keep polling */ }
    }
    return ""
}

@Composable
fun SkillsSection(store: CrowStore) {
    // 1.62: names only first — tap a skill to see/edit it; install and
    // add live behind their own rows. Every old function stays.
    val skills = remember { mutableStateListOf<CrowSkill>().apply { addAll(store.loadSkills()) } }
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var whenToUse by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var openId by remember { mutableStateOf<String?>(null) }
    var showInstall by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    val scope = remember { kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + Dispatchers.Main) }
    var skillUrl by remember { mutableStateOf("") }
    var pendingSkill by remember { mutableStateOf<Pair<CrowSkill, String>?>(null) }
    fun persist() { store.saveSkills(skills.toList()) }
    fun clearForm() { editingId = null; name = ""; desc = ""; instructions = ""; whenToUse = "" }
    // 1.91: one save path, rendered in place for edits.
    fun saveSkillForm() {
        if (name.isBlank() || instructions.isBlank()) {
            note = "الاسم والتعليمات مطلوبان."
        } else if (editingId == null) {
            skills.add(CrowSkill("skill_${System.currentTimeMillis()}",
                name.trim(), desc.trim(), instructions.trim(),
                whenToUse.trim(), true))
            persist(); note = "أُضيفت مهارة «${name.trim()}» ومفعّلة ✓"
            clearForm(); showForm = false
        } else {
            val i = skills.indexOfFirst { it.id == editingId }
            if (i >= 0) skills[i] = skills[i].copy(name = name.trim(),
                description = desc.trim(),
                instructions = instructions.trim(),
                whenToUse = whenToUse.trim())
            persist(); note = "حُفظ تعديل المهارة ✓"
            clearForm(); showForm = false
        }
    }
    Text("تدخل المهارة المفعّلة في موجّه الوكيل فعلياً وتُطبق تعليماتها عند مطابقة الطلب. المهارات الجاهزة قابلة للتعديل والحذف.",
        color = Dim, fontSize = 12.sp)
    Spacer(Modifier.height(10.dp))
    skills.forEach { skill ->
        val open = openId == skill.id
        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp)
            .border(1.dp, if (open) Blood.copy(alpha = 0.6f)
                else Color(0xFF2A2A3A), RoundedCornerShape(14.dp)),
            colors = CardDefaults.cardColors(containerColor = Panel2),
            shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth()
                    .clickable { openId = if (open) null else skill.id }
                    .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape)
                        .background(if (skill.enabled) Color(0xFF2ECC71)
                            else Color(0xFF4A4A5E)))
                    Spacer(Modifier.width(10.dp))
                    Text(skill.name, color = Bone,
                        fontWeight = FontWeight.Bold, fontSize = 15.sp,
                        modifier = Modifier.weight(1f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Filled.KeyboardArrowDown,
                        if (open) "طي المهارة" else "عرض المهارة",
                        tint = Dim, modifier = Modifier.size(22.dp)
                            .rotate(if (open) 180f else 0f))
                }
                if (open) Column(Modifier.padding(bottom = 10.dp)) {
                    if (skill.description.isNotBlank())
                        Text(skill.description, color = Dim, fontSize = 13.sp)
                    if (skill.whenToUse.isNotBlank())
                        Text("تُستعمل: ${skill.whenToUse}", color = Dim,
                            fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0D0D14))
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)) {
                        Text(skill.instructions, color = Bone,
                            fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (skill.enabled) "مفعّلة" else "معطّلة",
                            color = if (skill.enabled) Color(0xFF9BE7C4)
                                else Dim, fontSize = 13.sp,
                            modifier = Modifier.weight(1f))
                        Switch(checked = skill.enabled, onCheckedChange = { on ->
                            val i = skills.indexOfFirst { it.id == skill.id }
                            if (i >= 0) { skills[i] = skill.copy(enabled = on); persist() }
                        })
                    }
                    Row {
                        TextButton(onClick = {
                            if (editingId == skill.id) {
                                clearForm(); showForm = false
                            } else {
                                editingId = skill.id; name = skill.name
                                desc = skill.description
                                instructions = skill.instructions
                                whenToUse = skill.whenToUse
                                showForm = false
                            }
                        }) { Text(if (editingId == skill.id) "إغلاق التعديل"
                            else "تعديل", color = Color(0xFFE8A0B0)) }
                        TextButton(onClick = {
                            skills.removeAll { it.id == skill.id }; persist()
                            if (editingId == skill.id) { clearForm(); showForm = false }
                            if (openId == skill.id) openId = null
                            note = "حُذفت مهارة «${skill.name}»"
                        }) { Text("حذف", color = Dim) }
                    }
                    // 1.91: edit in the same slot, not list bottom.
                    if (crow191EditInThisSlot(openId, editingId, skill.id))
                        Crow191SkillForm(
                            editing = true,
                            name = name, onName = { name = it },
                            desc = desc, onDesc = { desc = it },
                            instructions = instructions,
                            onInstructions = { instructions = it },
                            whenToUse = whenToUse,
                            onWhenToUse = { whenToUse = it },
                            onSave = { saveSkillForm() },
                            onCancel = { clearForm(); showForm = false })
                }
            }
        }
    }
    // Install from a GitHub link, behind its own row.
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(Panel2).border(1.dp, Color(0xFF2A2A3A),
            RoundedCornerShape(14.dp))
        .clickable { showInstall = !showInstall }
        .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Download, "تثبيت مهارة من رابط",
            tint = Color(0xFFE8A0B0), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("تثبيت مهارة من رابط GitHub", color = Bone,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Icon(Icons.Filled.KeyboardArrowDown, "فتح التثبيت", tint = Dim,
            modifier = Modifier.size(22.dp)
                .rotate(if (showInstall) 180f else 0f))
    }
    if (showInstall) Column(Modifier.padding(top = 8.dp)) {
        Text("يُلصق رابط مستودع أو ملف SKILL.md؛ يُقرأ ويُعرض للمراجعة، ولا يُثبّت ولا يُشغّل أي كود خارجي إلا بعد الموافقة.",
            color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(skillUrl, { skillUrl = it }, Modifier.fillMaxWidth(),
            label = { Text("رابط GitHub للمهارة") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            note = "جارٍ قراءة المهارة من GitHub…"
            scope.launch {
                val fetched = try { fetchSkillFromGitHub(store, skillUrl.trim()) } catch (e: Throwable) { null }
                if (fetched == null) note = "تعذّرت قراءة المهارة من الرابط؛ يُتحقق منه أو يُضاف رمز GitHub للمستودعات الخاصة."
                else { pendingSkill = fetched; note = "" }
            }
        }) { Text("قراءة المهارة") }
        pendingSkill?.let { (skill, source) ->
            Card(Modifier.fillMaxWidth().padding(top = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Panel2),
                shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Text("🩸 تثبيت مهارة: ${skill.name}", color = Bone, fontWeight = FontWeight.Bold)
                    Text(skill.description, color = Dim, fontSize = 13.sp)
                    Text("المصدر: $source", color = Dim, fontSize = 12.sp)
                    Row {
                        Button(onClick = {
                            val i = skills.indexOfFirst { it.id == skill.id }
                            if (i >= 0) skills[i] = skill else skills.add(skill)
                            persist(); pendingSkill = null; skillUrl = ""
                            note = "ثُبّتت مهارة «${skill.name}» ومفعّلة ✓"
                        }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("الموافقة والتثبيت") }
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = { pendingSkill = null }) { Text("رفض", color = Dim) }
                    }
                }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    // Add a new skill, behind its own row (edit opens the same form).
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(Panel2).border(1.dp, Color(0xFF2A2A3A),
            RoundedCornerShape(14.dp))
        .clickable {
            if (showForm && editingId == null) showForm = false
            else { clearForm(); showForm = true }
        }
        .padding(horizontal = 12.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Add, "مهارة جديدة",
            tint = Color(0xFFE8A0B0), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text("مهارة جديدة", color = Bone, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f))
        Icon(Icons.Filled.KeyboardArrowDown, "فتح الإضافة", tint = Dim,
            modifier = Modifier.size(22.dp)
                .rotate(if (showForm && editingId == null) 180f else 0f))
    }
    // 1.91: bottom form adds a NEW skill only; edits live in
    // their own slot above.
    if (crow191BottomFormIsNewOnly(showForm, editingId))
        Crow191SkillForm(
            editing = false,
            name = name, onName = { name = it },
            desc = desc, onDesc = { desc = it },
            instructions = instructions,
            onInstructions = { instructions = it },
            whenToUse = whenToUse,
            onWhenToUse = { whenToUse = it },
            onSave = { saveSkillForm() },
            onCancel = { clearForm(); showForm = false })
    Crow193InlineNote(note)
}

@Composable
fun ComputerScreen(store: CrowStore, back: () -> Unit,
                   userDriven: Boolean = false,
                   popupOnly: Boolean = false,
                   openSettings: () -> Unit = {}) {
    // Aram's desktop: real interactive computer screen (CrowDesktop.kt) —
    // Home/File Manager/Web Browser/Tor Browser/VPN Client/Gmail/Phone/
    // Trash, dock, live clock, downloaded tools as desktop apps.
    // userDriven=true in «حاسوبي» full screen: Aram controls/signs in.
    CrowDesktopScreen(store, back, openSettings, userDriven, popupOnly)
}


fun mimeFor(f: File, kind: String): String = when (f.extension.lowercase()) {
    "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "mp4" -> "video/mp4"
    "wav" -> "audio/wav"; "mp3" -> "audio/mpeg"; "html" -> "text/html"
    "csv" -> "text/csv"; "json" -> "application/json"; "md", "txt", "py", "kt" -> "text/plain"
    else -> when (kind) { "image" -> "image/png"; "video" -> "video/mp4"; "audio" -> "audio/wav"
        else -> "application/octet-stream" }
}

/**
 * Media inside the chat with no open/share buttons: an image opens full
 * screen on tap (and can be saved there), a video plays inline, a 3D model
 * is an interactive viewer you rotate by hand, and a file opens on tap.
 */
/** 1.72 grouped images in chat, Muse-style: one bubble,
 *  tidy grid, tap any tile for the full-screen viewer. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Crow172Gallery(m: Msg, onLongPress: () -> Unit = {}) {
    val ctx = LocalContext.current
    val files = crow172MessageFiles(m)
    val shown = files.take(crow172GalleryShown(files.size))
    val overflow = crow172GalleryOverflow(files.size)
    var viewer by remember { mutableStateOf<File?>(null) }
    Column(Modifier.padding(bottom = if (m.text.isBlank()) 0.dp
        else 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) {
        shown.chunked(crow172GalleryColumns(files.size))
            .forEachIndexed { rowIdx, rowFiles ->
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                rowFiles.forEachIndexed { colIdx, path ->
                    val f = File(path)
                    val bmp = remember(path) {
                        try {
                            val o = BitmapFactory.Options()
                                .apply { inJustDecodeBounds = true }
                            BitmapFactory.decodeFile(path, o)
                            o.inSampleSize = maxOf(1,
                                maxOf(o.outWidth, o.outHeight) / 720)
                            o.inJustDecodeBounds = false
                            BitmapFactory.decodeFile(path, o)
                        } catch (e: Throwable) { null }
                    }
                    Box(Modifier.weight(1f).aspectRatio(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF14141C))
                        .combinedClickable(
                            onClick = { viewer = f },
                            onLongClick = onLongPress)) {
                        if (bmp != null) Image(bmp.asImageBitmap(),
                            f.name, Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop)
                        val isLast = rowIdx * 2 + colIdx ==
                            shown.lastIndex
                        if (isLast && overflow > 0) Box(
                            Modifier.fillMaxSize()
                                .background(Color.Black
                                    .copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center) {
                            Text("+$overflow", color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (rowFiles.size == 1 && files.size > 1)
                    Spacer(Modifier.weight(1f))
            }
        }
    }
    viewer?.let { f ->
        Crow162ImageViewer(f, onDismiss = { viewer = null },
            onSave = { saveImageToGallery(ctx, f) },
            onShare = { shareMsg(ctx, m.copy(file = f.absolutePath)) })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AttachmentView(m: Msg, onLongPress: () -> Unit = {}) {
    val ctx = LocalContext.current
    val f = remember(m.file) { File(m.file) }
    if (!f.exists()) {
        Text("📎 ملف لم يعد موجوداً على الجهاز", color = Dim, fontSize = 12.sp)
        return
    }
    var fullImage by remember { mutableStateOf(false) }
    Column(Modifier.padding(bottom = if (m.text.isBlank()) 0.dp else 6.dp)) {
      // Exactly ONE small luxury download button per file, overlaid on the
      // card itself — no duplicate buttons inside audio/file rows.
      Box(Modifier.fillMaxWidth()) {
        when {
            m.kind == "3d" || (m.mime == "text/html" && f.name.contains("3d")) -> Column {
                AndroidView(factory = { c ->
                    WebView(c).apply {
                        settings.javaScriptEnabled = true
                        settings.allowFileAccess = true
                        settings.domStorageEnabled = true
                        setBackgroundColor(android.graphics.Color.parseColor("#0B0507"))
                        val html = try { f.readText(Charsets.UTF_8) } catch (e: Throwable) { "" }
                        loadDataWithBaseURL("https://crow.local/", html,
                            "text/html", "UTF-8", null)
                    }
                }, modifier = Modifier.fillMaxWidth().height(300.dp)
                    .clip(RoundedCornerShape(12.dp)))
                Text("🩸 اسحب لتدوير النموذج", color = Dim, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
            }
            m.mime.startsWith("image/") -> {
                val bmp = remember(m.file) {
                    try {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(m.file, opts)
                        opts.inSampleSize = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 1080)
                        opts.inJustDecodeBounds = false
                        BitmapFactory.decodeFile(m.file, opts)
                    } catch (e: Throwable) { null }
                }
                if (bmp != null) Image(bmp.asImageBitmap(), f.name,
                    Modifier.widthIn(max =
                        CROW166_IMAGE_THUMB_MAX_DP.dp)
                        .fillMaxWidth()
                        .aspectRatio(crow166ThumbAspect(
                            bmp.width, bmp.height))
                        .clip(RoundedCornerShape(18.dp))
                        .combinedClickable(onClick = { fullImage = true },
                            onLongClick = onLongPress),
                    contentScale = ContentScale.Crop)
                if (fullImage) Crow162ImageViewer(f,
                    onDismiss = { fullImage = false },
                    onSave = { saveImageToGallery(ctx, f) },
                    onShare = { shareMsg(ctx, m) })
            }
            m.mime.startsWith("video/") -> {
                var fullVideo by remember { mutableStateOf(false) }
                var player by remember { mutableStateOf<VideoView?>(null) }
                var playingNow by remember { mutableStateOf(false) }
                LaunchedEffect(CrowPlayback.stopNonce.value) {
                    if (CrowPlayback.stopNonce.value > 0) {
                        player?.pause(); playingNow = false
                        CrowPlayback.playing.value = false
                    }
                }
                Column {
                    AndroidView(factory = { c ->
                        VideoView(c).apply {
                            player = this
                            setVideoPath(f.absolutePath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                // صوت كامل: أغنية بلا صوت ليست تشغيلاً.
                                try { mp.setVolume(1f, 1f) } catch (e: Throwable) {}
                                start()
                            }
                            setOnInfoListener { _, what, _ ->
                                if (what == android.media.MediaPlayer
                                        .MEDIA_INFO_VIDEO_RENDERING_START) {
                                    playingNow = true
                                    CrowPlayback.playing.value = true
                                    CrowPlayback.title.value = f.name
                                }
                                false
                            }
                            setOnErrorListener { _, _, _ ->
                                playingNow = false
                                CrowPlayback.playing.value = false
                                true
                            }
                            setOnClickListener {
                                if (isPlaying) { pause(); playingNow = false
                                    CrowPlayback.playing.value = false }
                                else { start(); playingNow = true
                                    CrowPlayback.playing.value = true }
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth().height(300.dp)
                        .clip(RoundedCornerShape(12.dp)))
                    if (fullVideo) Crow168VideoViewer(f,
                        onDismiss = { fullVideo = false },
                        onSave = { crow168SaveVideo(ctx, f) },
                        onShare = { shareMsg(ctx, m) })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (playingNow) "▶ يشتغل الآن بصوته — اضغط عليه للإيقاف، أو قل «أوقف الأغنية»"
                        else "⏸ متوقف — اضغط عليه للتشغيل",
                        color = if (playingNow) Color(0xFF9BE7C4) else Dim,
                        fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 4.dp)
                            .weight(1f))
                    IconButton(onClick = { fullVideo = true }) {
                        Icon(Icons.Filled.Fullscreen,
                            "عرض الفيديو ملء الشاشة", tint = Blood)
                    }
                    }
                }
            }
            m.mime.startsWith("audio/") -> {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Panel2).clickable { openFile(ctx, f, m.mime) }
                    .padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 52.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PlayCircle, "تشغيل الصوت", tint = Blood,
                        modifier = Modifier.size(34.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("رسالة صوتية من الغراب (${f.length() / 1024}KB)", color = Bone,
                        fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    }
            }
            else -> FileCard(m, f)
        }
        // 1.30: no big red download button over sent media (Aram's
        // order); saving stays in the long-press menu.
      }
    }
}

/**
 * File card exactly in the reference style آرام sent: a dark card, the
 * file's own text previewed on a black panel at the top, and below it a
 * blue file icon with «ملف <name>», its size and type (2.3kB · YML), and a
 * three-dot menu. Tapping the card opens the file; the menu opens,
 * downloads to the phone, shares, or copies the name. Binary files keep
 * the same footer without a text preview.
 */
@Composable
fun FileCard(m: Msg, f: File) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var menu by remember(m.file) { mutableStateOf(false) }
    val preview = remember(m.file, f.length(), f.lastModified()) {
        if (!isTextPreviewable(f.name, m.mime)) "" else try {
            val buf = ByteArray(8192)
            val read = f.inputStream().use { it.read(buf) }
            if (read <= 0) "" else filePreviewText(
                String(buf, 0, read, Charsets.UTF_8)
                    .replace("\uFFFD", ""))
        } catch (e: Throwable) { "" }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(Color(0xFF1C1C20))
        .border(1.dp, Color(0xFF33333D), RoundedCornerShape(18.dp))
        .clickable { openFile(ctx, f, m.mime) }
        .padding(6.dp)) {
        if (preview.isNotBlank()) {
            CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Ltr) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color.Black)
                    .padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Text(preview, color = Color(0xFFE6E6EA), fontSize = 12.5.sp,
                        lineHeight = 17.sp, fontFamily = FontFamily.Monospace,
                        maxLines = 11, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl) {
            Row(Modifier.fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).clip(RoundedCornerShape(11.dp))
                    .background(Brush.verticalGradient(listOf(
                        Color(0xFF2E9BFF), Color(0xFF0066D6)))),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Description, "ملف", tint = Color.White,
                        modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("ملف ${f.name}", color = Color.White, fontSize = 15.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                    Text("${formatFileSize(f.length())} · " +
                        fileTypeLabel(f.name, m.mime),
                        color = Color(0xFF9A9AA5), fontSize = 12.sp, maxLines = 1)
                }
                Box {
                    IconButton(onClick = { menu = true },
                        modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.MoreHoriz, "خيارات الملف",
                            tint = Color(0xFFC9C9D1),
                            modifier = Modifier.size(24.dp))
                    }
                    DropdownMenu(expanded = menu,
                        onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("فتح الملف") },
                            onClick = { menu = false; openFile(ctx, f, m.mime) })
                        DropdownMenuItem(text = { Text("تنزيل على الهاتف") },
                            onClick = { menu = false
                                saveFileToDownloads(ctx, f, m.mime) })
                        DropdownMenuItem(text = { Text("مشاركة الملف") },
                            onClick = { menu = false; shareMsg(ctx, m) })
                        DropdownMenuItem(text = { Text("نسخ اسم الملف") },
                            onClick = { menu = false
                                clipboard.setText(AnnotatedString(f.name)) })
                    }
                }
            }
        }
    }
}

fun openFile(ctx: android.content.Context, f: File, mime: String) {
    try {
        val uri = FileProvider.getUriForFile(ctx, "com.thecrow.app.files", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    } catch (e: Throwable) { /* no viewer installed */ }
}

/** Save a chat image into the phone gallery (MediaStore, no permission needed). */
fun saveImageToGallery(ctx: android.content.Context, f: File) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Images.Media.MIME_TYPE,
                if (f.extension.lowercase() == "png") "image/png" else "image/jpeg")
            if (Build.VERSION.SDK_INT >= 29)
                put(MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/الغراب")
        }
        val uri = ctx.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            f.inputStream().use { it.copyTo(out) }
        }
    } catch (e: Throwable) { logHandledError(ctx, "save-image", e) }
}

@Composable
fun CrowBrowserBox(modifier: Modifier = Modifier, showControl: Boolean = true,
                    onTap: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val userControl = CrowBrowser.userControl.value
    // 1.29 live scene: while Crow works, redraw the real WebView every
    // 120ms so Aram watches navigation/typing/clicks as they happen,
    // not a stale frame. Stops when idle (battery).
    // 1.99.66 performance: no 120ms invalidate loop and
    // no forced requestLayout per recomposition — the
    // WebView redraws itself; forcing it hung typing,
    // sending and opening in-app apps.
    Box(modifier.clip(RoundedCornerShape(12.dp)).background(Panel2)) {
        // 1.53: DuckDuckGo / blank pages NEVER appear in the live
        // window (Aram's order) — only Linux, the computer and the
        // sites he actually enters. Until a real page exists, the
        // live activity feed shows his actual work instead.
        if (!crow153RealPage(CrowBrowser.url.value,
                CrowBrowser.loading.value) &&
            CrowBrowser.popupView.value == null) {
            Column(Modifier.fillMaxSize().padding(12.dp)
                .verticalScroll(rememberScrollState())) {
                Text(crow153FeedText(LiveWork.terminal.value,
                        LiveWork.working.value,
                        LiveWork.currentTitle.value,
                        LiveWork.steps.map { it.title }),
                    color = Color(0xFF9BE29B), fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 17.sp)
            }
            return@Box
        }
        // The ONE real shared WebView: same page/cookies in card, live
        // screen and login card, renewing as Crow (or آرام) navigates.
        AndroidView(factory = { CrowBrowser.obtain(ctx) },
            update = { wv ->
                val lp = wv.layoutParams
                if (lp == null ||
                    lp.width != android.view.ViewGroup
                        .LayoutParams.MATCH_PARENT ||
                    lp.height != android.view.ViewGroup
                        .LayoutParams.MATCH_PARENT)
                    wv.layoutParams =
                        android.widget.FrameLayout.LayoutParams(
                            android.view.ViewGroup.LayoutParams
                                .MATCH_PARENT,
                            android.view.ViewGroup.LayoutParams
                                .MATCH_PARENT)
            },
            onRelease = { CrowBrowser.detach(it) },
            modifier = Modifier.fillMaxSize())
        // 1.45: real popup window (OAuth/CAPTCHA/2FA) shown and
        // interactable above the main page, with its own title/close.
        val popup = CrowBrowser.popupView.value
        if (popup != null) {
            Column(Modifier.fillMaxSize().background(Panel)
                .border(1.dp, Blood.copy(alpha = 0.7f), RoundedCornerShape(12.dp))) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(CrowBrowser.popupTitle.value.ifBlank { "نافذة منبثقة" },
                        color = Bone, fontSize = 12.sp, maxLines = 1,
                        modifier = Modifier.weight(1f))
                    if (CrowBrowser.popupLoading.value)
                        Text("يُحمّل…", color = Dim, fontSize = 11.sp)
                    TextButton(onClick = { CrowBrowser.closePopup() }) {
                        Text("إغلاق", color = Dim) }
                }
                androidx.compose.runtime.key(popup) {
                    AndroidView(factory = { popup },
                        update = { wv ->
                            wv.layoutParams = android.widget.FrameLayout.LayoutParams(
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                                android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                        },
                        onRelease = { wv ->
                            (wv.parent as? android.view.ViewGroup)?.removeView(wv)
                        },
                        modifier = Modifier.fillMaxSize())
                }
            }
        }
        // Default: Crow drives — a transparent layer swallows آرام's touch
        // so the page never jumps under the agent. In the small card a tap
        // instead opens the full live screen. «التحكم» hands touch over.
        if (!userControl) {
            if (onTap != null) Box(Modifier.fillMaxSize().clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null) { onTap() })
            else Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent().changes.forEach { it.consume() }
                }
            })
        }
        // Real mouse: glides smoothly to the actual element Crow fills/clicks.
        val mx by animateFloatAsState(CrowBrowser.mouseX.value,
            tween(850, easing = FastOutSlowInEasing), label = "mouseX")
        val my by animateFloatAsState(CrowBrowser.mouseY.value,
            tween(850, easing = FastOutSlowInEasing), label = "mouseY")
        val pulse by animateFloatAsState(
            if (CrowBrowser.clickPulse.value % 2 == 0) 1f else 1.45f,
            tween(260), label = "clickPulse")
        // 1.85: luxurious bloody trail behind the moving
        // mouse, fading away (آرام).
        val trail185 = remember {
            mutableStateListOf<Triple<Float, Float, Long>>() }
        var trailTick185 by remember { mutableStateOf(0L) }
        LaunchedEffect(mx, my) {
            val now = System.currentTimeMillis()
            val last = trail185.lastOrNull()
            if (last == null ||
                kotlin.math.abs(last.first - mx) > 0.004f ||
                kotlin.math.abs(last.second - my) > 0.004f) {
                trail185.add(Triple(mx, my, now))
                while (trail185.size > CROW185_TRAIL_DROPS)
                    trail185.removeAt(0)
            }
        }
        // 1.99.66: trail clock runs only while drops
        // exist — never a forever 50ms loop.
        LaunchedEffect(trail185.isNotEmpty()) {
            while (trail185.isNotEmpty()) {
                kotlinx.coroutines.delay(50)
                val now = System.currentTimeMillis()
                trail185.removeAll {
                    now - it.third > CROW185_TRAIL_MS }
                trailTick185 = now
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val trailNow185 = trailTick185
            Canvas(Modifier.fillMaxSize()) {
                trail185.forEach { (tx, ty, born) ->
                    val age = ((trailNow185 - born).toFloat() /
                        CROW185_TRAIL_MS).coerceIn(0f, 1f)
                    val alpha = crow185TrailAlpha(age)
                    if (alpha > 0.01f) {
                        val r = crow185TrailRadiusDp(age) *
                            density
                        drawCircle(
                            Brush.radialGradient(listOf(
                                Color(0xFFFF5C74)
                                    .copy(alpha = alpha),
                                Blood.copy(alpha = alpha * 0.8f),
                                Color(0xFF5E0A1C)
                                    .copy(alpha = 0f)),
                                center = Offset(size.width * tx,
                                    size.height * ty),
                                radius = r * 2.2f),
                            radius = r * 2.2f,
                            center = Offset(size.width * tx,
                                size.height * ty))
                        drawCircle(Color(0xFFE01B3C)
                            .copy(alpha = alpha),
                            radius = r * 0.55f,
                            center = Offset(size.width * tx,
                                size.height * ty))
                    }
                }
            }
            Column(Modifier.offset(x = maxWidth * mx, y = maxHeight * my)) {
                Text("➤", color = Blood, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.rotate(35f).scale(pulse)
                        .background(Color.White.copy(alpha = 0.78f), CircleShape)
                        .padding(2.dp))
                val label = if (userControl) "تحكم آرام" else CrowBrowser.mouseLabel.value
                if (label.isNotBlank())
                    Text(label, color = Color.White, fontSize = 10.sp, maxLines = 1,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp))
                            .background(Blood.copy(alpha = 0.92f))
                            .padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
        // VPN/Tor badge inside the screen itself, only when really active.
        val badge = CrowBrowser.networkBadgeShort()
        if (badge.isNotBlank()) Text(badge, color = Color(0xFF9BE7C4), fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xCC0A1410))
                .border(1.dp, Color(0xFF2E7D4F), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp))
        if (CrowBrowser.loading.value) {
            val pct = CrowBrowser.progress.value
            if (pct in 1..99) LinearProgressIndicator(
                progress = { pct / 100f },
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                color = Blood, trackColor = Color(0xFF2A0E18))
            else LinearProgressIndicator(
                Modifier.fillMaxWidth().align(Alignment.TopCenter), color = Blood)
            Text(if (pct in 1..99) "يُحمّل… $pct%" else "يُحمّل…",
                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                    .clip(RoundedCornerShape(8.dp)).background(Blood.copy(alpha = 0.9f))
                    .padding(horizontal = 6.dp, vertical = 2.dp))
        }
        // Tiny «التحكم» toggle at the bottom of the computer screen.
        if (showControl && !CrowBrowser.popupMode.value) Row(
            Modifier.align(Alignment.BottomEnd).padding(6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (userControl) Blood else Color(0xCC111118))
                .border(1.dp, Blood.copy(alpha = 0.8f), RoundedCornerShape(10.dp))
                .clickable { CrowBrowser.userControl.value = !userControl }
                .padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.TouchApp, "التحكم اللمسي",
                tint = Color.White, modifier = Modifier.size(12.dp))
            Spacer(Modifier.width(3.dp))
            Text(if (userControl) "تحكمك ✓" else "التحكم",
                color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun LiveWorkCard(onOpen: () -> Unit) {
    // Real computer at the very top: the actual site Crow is on, live.
    Card(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
        .clickable { onOpen() },
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0D0D14)),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Blood.copy(alpha = 0.65f))) {
        Column {
            Row(Modifier.fillMaxWidth().background(Color(0xFF171722))
                .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                listOf(Color(0xFFE01B3C), Color(0xFFE8B93C), Color(0xFF2ECC71)).forEach { c ->
                    Box(Modifier.size(10.dp).clip(CircleShape).background(c))
                    Spacer(Modifier.width(6.dp))
                }
                Row(Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF0A0A10)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, "اتصال آمن", tint = Color(0xFF9BE7C4),
                        modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(5.dp))
                    Column {
                        // شريط العنوان يتبع الموقع الحالي لحظة بلحظة:
                        // عنوان الصفحة ورابطها الحاليان لا السابقان.
                        if (CrowBrowser.title.value.isNotBlank() &&
                            CrowBrowser.url.value.isNotBlank())
                            Text(CrowBrowser.title.value, color = Bone,
                                fontSize = 11.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1)
                        Text(CrowBrowser.url.value.ifBlank {
                            "crow://computer/" + LiveWork.currentFile.value.ifBlank { "workspace" } },
                            color = Dim, fontSize = 11.sp, maxLines = 1,
                            fontFamily = FontFamily.Monospace)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text("💻 الغراب يستعمل الكمبيوتر", color = Bone, fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1)
            }
            Row(Modifier.fillMaxWidth().background(Color(0xFF12060B))
                .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(CrowBrowser.networkBadge(), color = Color(0xFF9BE7C4),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(LiveWork.currentTitle.value.ifBlank { "يعمل الآن…" },
                    color = Dim, fontSize = 11.sp, maxLines = 1)
            }
            // الشاشة تتبع نشاطه: تيرمنال/لينكس = شاشة لينكس حية،
            // تصفح = شاشة الويب الطبيعية الحية.
            if (LiveWork.activeSurface.value != "terminal" &&
                (LiveWork.browserUrl.value.isNotBlank() ||
                 CrowBrowser.url.value.isNotBlank())) {
                CrowBrowserBox(Modifier.fillMaxWidth().height(190.dp).padding(6.dp),
                    showControl = false, onTap = onOpen)
            } else if (LiveWork.terminal.value.isBlank()) {
                Column(Modifier.fillMaxWidth().height(118.dp)
                    .background(Brush.verticalGradient(listOf(Color(0xFF12060B), Color(0xFF0A0A10))))
                    .padding(12.dp)) {
                    Text(LiveWork.currentTitle.value.ifBlank { "يعمل الآن…" },
                        color = Color(0xFFFFD9E0), fontWeight = FontWeight.Bold, fontSize = 14.sp,
                        maxLines = 1)
                    Spacer(Modifier.height(4.dp))
                    LiveWork.steps.takeLast(3).forEach { step ->
                        Text("▸ ${step.title}", color = Dim, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            // Real Linux terminal inside the card while it works (and after,
            // until the next task): actual commands + latest output lines.
            if (LiveWork.terminal.value.isNotBlank()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)
                    .padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF050505))
                    .border(1.dp, Color(0xFF1E3A24), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Terminal, "تيرمنال لينكس",
                            tint = Color(0xFF9BE29B), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(if (LiveWork.linuxActive.value) "🐧 لينكس يعمل الآن"
                                else "⌨️ التيرمنال",
                            color = Color(0xFF9BE29B), fontSize = 11.sp,
                            fontWeight = FontWeight.Bold)
                        if (LiveWork.lastCommand.value.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text("$ " + LiveWork.lastCommand.value, color = Dim,
                                fontSize = 10.sp, maxLines = 1,
                                fontFamily = FontFamily.Monospace)
                        }
                    }
                    Text(LiveWork.terminal.value.trim().lines()
                            .takeLast(if (LiveWork.activeSurface.value == "terminal") 9 else 4)
                            .joinToString("\n"),
                        color = Color(0xFF9BE29B), fontSize = 11.sp,
                        maxLines = if (LiveWork.activeSurface.value == "terminal") 9 else 4,
                        fontFamily = FontFamily.Monospace, lineHeight = 15.sp)
                }
            }
        }
    }
}

@Composable
fun LiveWorkScreen(back: () -> Unit, openDesktop: () -> Unit = {}) {
    val listState = rememberLazyListState()
    LaunchedEffect(LiveWork.steps.size) {
        if (LiveWork.steps.isNotEmpty()) listState.scrollToItem(LiveWork.steps.size - 1)
    }
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Filled.ArrowBack, "رجوع", tint = Bone) }
            Column(Modifier.weight(1f)) {
                Text("💻 الغراب يستعمل الكمبيوتر", fontSize = 18.sp,
                    fontWeight = FontWeight.Bold, color = Bone)
                Text(if (LiveWork.working.value) "يعمل الآن: ${LiveWork.currentTitle.value}"
                    else "انتهى العمل — هذا ما فعله خطوة بخطوة",
                    color = if (LiveWork.working.value) Blood else Dim, fontSize = 13.sp)
            }
            TextButton(onClick = openDesktop) { Text("🖥️ سطح المكتب") }
        }
        Text(CrowBrowser.networkBadge(), color = Color(0xFF9BE7C4),
            fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (CrowBrowser.url.value.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            if (CrowBrowser.title.value.isNotBlank())
                Text(CrowBrowser.title.value, color = Bone, fontSize = 13.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1)
            Text(CrowBrowser.url.value, color = Dim, fontSize = 11.sp, maxLines = 1,
                fontFamily = FontFamily.Monospace)
            CrowBrowserBox(Modifier.fillMaxWidth().height(
                if (LiveWork.activeSurface.value == "terminal") 170.dp else 320.dp))
            Text(if (CrowBrowser.userControl.value)
                    "أنت تتحكم باللمس الآن — اضغط «تحكمك ✓» لإرجاع القيادة للغراب. جلستك وكوكيزك محفوظة."
                else "الغراب يقود المتصفح — زر «التحكم» الصغير أسفل الشاشة يسلّمك اللمس متى أردت.",
                color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (LiveWork.currentCode.value.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text("📄 ${LiveWork.currentFile.value}", color = Color(0xFFE8A0B0),
                fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Card(Modifier.fillMaxWidth().heightIn(max = 220.dp),
                colors = CardDefaults.cardColors(containerColor = Panel),
                shape = RoundedCornerShape(12.dp)) {
                SelectionContainer {
                    Text(LiveWork.currentCode.value, color = Bone, fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp)
                            .verticalScroll(rememberScrollState()))
                }
            }
        }
        if (LiveWork.terminal.value.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Terminal, "تيرمنال لينكس", tint = Color(0xFF9BE29B),
                    modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text(if (LiveWork.linuxActive.value) "🐧 لينكس يعمل الآن — أوامر حقيقية"
                        else "⌨️ التيرمنال",
                    color = Color(0xFF9BE29B), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            val termScroll = rememberScrollState()
            LaunchedEffect(LiveWork.terminal.value) {
                termScroll.scrollTo(termScroll.maxValue)
            }
            Card(Modifier.fillMaxWidth().heightIn(max =
                    if (LiveWork.activeSurface.value == "terminal") 340.dp else 190.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF050505)),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3A24))) {
                SelectionContainer {
                    Text(LiveWork.terminal.value.trim(), color = Color(0xFF9BE29B), fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace, lineHeight = 17.sp,
                        modifier = Modifier.padding(10.dp).verticalScroll(termScroll))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("الخطوات لحظة بلحظة", fontWeight = FontWeight.Bold, color = Bone)
        LazyColumn(state = listState, modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 8.dp)) {
            items(LiveWork.steps) { step ->
                Card(Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Panel),
                    shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(10.dp)) {
                        Text(when (step.kind) {
                            "tool" -> "✅ "; "code" -> "✍️ "; "file" -> "📄 "
                            "terminal" -> "⌨️ "; "result" -> "✓ "; "done" -> "🏁 "
                            else -> "• " } + step.title,
                            color = Bone, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        if (step.detail.isNotBlank()) SelectionContainer {
                            Text(step.detail, color = Dim, fontSize = 12.sp, maxLines = 8)
                        }
                    }
                }
            }
        }
    }
}

fun shareMsg(ctx: android.content.Context, m: Msg) {
    try {
        val intent = if (m.file.isNotBlank() && File(m.file).exists()) {
            val uri = FileProvider.getUriForFile(ctx, "com.thecrow.app.files", File(m.file))
            Intent(Intent.ACTION_SEND).setType(m.mime.ifBlank { "*/*" })
                .putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_TEXT, m.text)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } else Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, m.text)
        ctx.startActivity(Intent.createChooser(intent, "مشاركة"))
    } catch (e: Throwable) { }
}

/** Save any chat file into Downloads/الغراب via MediaStore. */
fun saveFileToDownloads(ctx: android.content.Context, f: File, mime: String) {
    try {
        if (mime.startsWith("image/")) { saveImageToGallery(ctx, f); return }
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, f.name)
            put(MediaStore.Downloads.MIME_TYPE, mime.ifBlank { "application/octet-stream" })
            if (Build.VERSION.SDK_INT >= 29)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/الغراب")
        }
        val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            f.inputStream().use { it.copyTo(out) }
        }
    } catch (e: Throwable) { logHandledError(ctx, "save-file", e) }
}

/** Luxury real-VPN card: countries or typed country. Selection is visual,
 *  buttons disable while connecting, badge only after verified IP change. */
@Composable
fun VpnCard(store: CrowStore, onConnect: (String, String) -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var custom by remember { mutableStateOf("") }
    var ownConfig by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(CrowVpnController.selectedCountry.value) }
    val busy = CrowVpnController.busy.value
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 720.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Panel).border(1.dp, Blood.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
            .padding(16.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🛡️", fontSize = 28.sp); Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("VPN الغراب الحقيقي", fontSize = 19.sp,
                        fontWeight = FontWeight.Bold, color = Bone)
                    Text("اختر دولة وأتصل بنفسي وأبدّل الخوادم حتى يتغير IP فعلياً؛ الشارة تظهر بعد التحقق فقط.",
                        color = Dim, fontSize = 12.sp)
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "إغلاق", tint = Dim) }
            }
            if (busy) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth(), color = Blood)
                Text("يتصل بـ$selected ويتحقق من IP…", color = Color(0xFFE8A0B0), fontSize = 13.sp)
            }
            if (VpnState.activeCountry.value.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF0D2A18)).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("مفعّل ومتحقق: ${VpnState.activeCountry.value}",
                        color = Color(0xFF9BE7C4), fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        status = stopCrowVpn(ctx); store.vpnCountry = ""
                    }) { Text("إلغاء VPN", color = Color(0xFFE8A0B0)) }
                }
            }
            Spacer(Modifier.height(10.dp))
            VPN_COUNTRIES.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { (ar, en) ->
                        val isSel = selected == ar
                        Button(onClick = { selected = ar; onConnect(ar, en) },
                            enabled = !busy,
                            modifier = Modifier.weight(1f).height(46.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSel) Blood else Panel2,
                                contentColor = if (isSel) Color.White else Bone,
                                disabledContainerColor = Panel2,
                                disabledContentColor = Dim),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isSel) Blood else Color(0xFF3A3A4A)),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)) {
                            Text((if (isSel) "✓ " else "") + ar, fontSize = 13.sp, maxLines = 1)
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(6.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(custom, { custom = it }, Modifier.weight(1f),
                    label = { Text("أو اكتب الدولة") }, singleLine = true)
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    val pair = vpnCountryPair(custom)
                    val en = pair?.second ?: vpnCountryEn(custom)
                    if (en != null) { selected = pair?.first ?: custom; onConnect(selected, en) }
                }, enabled = !busy && custom.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("اتصال") }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(ownConfig, { ownConfig = it }, Modifier.fillMaxWidth()
                .heightIn(min = 70.dp, max = 130.dp),
                label = { Text("إعداد OpenVPN خاص بك (.ovpn) — اختياري") })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = {
                    scope.launch {
                        status = "أتحقق…\n" + withContext(Dispatchers.IO) { vpnCheck() }
                    }
                }) { Text("تحقق من IP والدولة") }
                Button(onClick = {
                    if (!ownConfig.contains("remote")) {
                        status = "الصق إعداد .ovpn كاملاً فيه سطر remote."
                    } else {
                        val prep = android.net.VpnService.prepare(ctx)
                        if (prep != null) status = "وافق على إذن VPN من Android ثم أعد الضغط."
                        else {
                            scope.launch {
                                val before = withContext(Dispatchers.IO) { currentIpInfo() }
                                status = startCrowVpn(ctx, "خادمي",
                                    normaliseVpnConfig(ownConfig), verified = false)
                                var after: IpInfo? = null
                                repeat(8) {
                                    kotlinx.coroutines.delay(3000)
                                    after = withContext(Dispatchers.IO) { currentIpInfo() }
                                }
                                if (vpnVerified(before, after, "")) {
                                    VpnState.activeCountry.value = "خادمي"
                                    store.vpnCountry = "خادمي"
                                    status = "VPN خادمك مفعّل ومتحقق ✓\nقبل: ${before?.label()}\nبعد: ${after?.label()}"
                                } else {
                                    stopCrowVpn(ctx)
                                    status = "إعدادك لم يغيّر IP فعلياً فأوقفته ولم أسمّه مفعّلاً. بعد: ${after?.label()}"
                                }
                            }
                        }
                    }
                }, enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                    Text("تشغيل إعدادي") }
            }
            if (status.isNotBlank()) Text(status, color = Color(0xFFE8A0B0), fontSize = 13.sp,
                modifier = Modifier.padding(top = 8.dp))
            Text("صدقاً: الخوادم المجانية العامة قد تبطئ أو تتوقف أو تُحجب على شبكتك؛ أبدّل بينها وأتحقق من IP، ولا شارة دون تغيّر فعلي.",
                color = Dim, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Compact embedded-Tor card: tor-android inside The Crow, no Orbot.
 *  Auto-hides shortly after a verified connection. */
@Composable
fun TorCard(onResult: (String) -> Unit = {}, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("أشغّل Tor المدمج وأتحقق فعلياً…") }
    var checking by remember { mutableStateOf(true) }
    fun check() {
        checking = true
        status = "أشغّل Tor داخل الغراب وأتحقق عبر check.torproject.org…"
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { torCheck(ctx) }
            } catch (e: Throwable) {
                "تعثّر تفعيل Tor (${e.message ?: e.javaClass.simpleName})؛ لم أدّعِ اتصالاً غير متحقق."
            }
            status = result
            checking = false
            // الوكيل يرد دائماً تفعّل أم لا، والبطاقة تختفي بعد الاكتمال.
            onResult(if (TorState.active.value)
                "تم تفعيل Tor ✓ تحقق فعلياً، IP الخروج ${TorState.exitIp.value}. الوكيل يستخدم Tor الآن."
                else "Tor ما تفعّل يا آرام: $result")
            kotlinx.coroutines.delay(1400)
            onClose()
        }
    }
    LaunchedEffect(Unit) {
        if (TorState.active.value) {
            checking = false
            status = "✓ Tor متصل ومثبت" +
                if (TorState.exitIp.value.isNotBlank()) " — خروج ${TorState.exitIp.value}" else ""
        } else check()
    }
    // Short card, gone by itself once THIS opening connects (icon stays
    // beside the name). If آرام opened it while already connected — e.g.
    // to stop Tor — it stays until he closes it.
    val wasActiveAtOpen = remember { TorState.active.value }
    LaunchedEffect(checking, TorState.active.value) {
        if (!wasActiveAtOpen && !checking && TorState.active.value) {
            kotlinx.coroutines.delay(1600); onClose()
        }
    }
    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Panel).border(1.dp, Color(0xFF7D4698), RoundedCornerShape(18.dp))
            .padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🧅", fontSize = 24.sp); Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text("Tor المدمج", fontSize = 17.sp,
                        fontWeight = FontWeight.Bold, color = Bone)
                    Text("داخل الغراب نفسه، دون Orbot — تصفح مشروع فقط.",
                        color = Dim, fontSize = 11.sp)
                }
                IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Filled.Close, "إغلاق", tint = Dim, modifier = Modifier.size(18.dp)) }
            }
            Spacer(Modifier.height(8.dp))
            Text(if (TorState.active.value) "✓ متصل ومثبت" else "حالة Tor",
                color = if (TorState.active.value) Color(0xFF9BE7C4) else Color(0xFFE8A0B0),
                fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(status, color = Bone, fontSize = 12.sp, maxLines = 3)
            if (checking) LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(top = 8.dp), color = Color(0xFF7D4698))
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { check() }, enabled = !checking, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7D4698)),
                    contentPadding = PaddingValues(vertical = 6.dp)) {
                    Text("تحقق من جديد", fontSize = 13.sp) }
                OutlinedButton(onClick = { status = EmbeddedTor.stop(ctx) },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 6.dp)) {
                    Text("إيقاف Tor", fontSize = 13.sp) }
            }
        }
    }
}

/** Luxury capabilities / system-status showcase: tool icons, what is really
 *  enabled right now (VPN/Tor/Linux/GitHub), and Crow's own email/phone from
 *  Settings. The password value is never read or shown here. */
@Composable
fun CapabilitiesCard(store: CrowStore, busy: Boolean,
        onGuardian: () -> Unit = {}, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val email = remember { store.secrets.get("agent_email") }
    val skills = remember { store.loadSkills() }
    val linuxInstalled = remember { CrowLinux.isInstalled(ctx) }
    val vpnConnecting = CrowVpnController.busy.value ||
        VpnState.status.value.startsWith("يتصل")
    val vpnOn = VpnState.activeCountry.value.isNotBlank() ||
        store.vpnCountry.isNotBlank() || vpnConnecting
    val torOn = TorState.active.value
    // 1.99.20 (آرام): conversation hidden until Crow
    // Guardian itself is tapped, then it opens.
    // 1.99.58: refresh the unopened-replies badge on his
    // picture in this Crow System list.
    LaunchedEffect(Unit) {
        Crow19926GuardianState.refresh(store) }

    Dialog(onDismissRequest = onClose) {
        Column(Modifier.fillMaxWidth().heightIn(max = 680.dp)
            .shadow(18.dp, RoundedCornerShape(24.dp),
                ambientColor = Blood.copy(alpha = 0.55f),
                spotColor = Blood.copy(alpha = 0.55f))
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(
                Color(0xFF1C0A12), Color(0xFF111118), Color(0xFF0D0509)),
                start = Offset(0f, 0f), end = Offset(800f, 1200f)))
            .border(1.dp, Blood.copy(alpha = 0.75f),
                RoundedCornerShape(24.dp))
            .verticalScroll(rememberScrollState()).padding(16.dp)) {
            // 1.75: lavish animated showcase — hero with pulsing rings
            // and drifting blood sparks, staggered glowing rows/tiles.
            // Same real states/values; appearance only.
            // 1.80: only the title «Crow System» — talk under
            // it deleted, busy or not.
            // 1.99.26 (آرام): tapping Crow Guardian opens
            // his conversation as its own full section;
            // phone back returns to the main section.
            Crow175CapsHero(busy, "", onClose,
                onTap = onGuardian)
            Spacer(Modifier.height(16.dp))
            Crow175CapSectionTitle("الأدوات المفعّلة الآن")
            Spacer(Modifier.height(9.dp))
            Crow175CapRow(Icons.Filled.Shield, "VPN",
                when {
                    VpnState.activeCountry.value.isNotBlank() ->
                        "مفعّل ومتحقق — ${VpnState.activeCountry.value}" +
                            if (VpnState.verifiedIp.value.isNotBlank())
                                " (${VpnState.verifiedIp.value})" else ""
                    vpnConnecting -> "يفعّل الآن ويتحقق من IP…"
                    store.vpnCountry.isNotBlank() ->
                        "مفعّل — ${store.vpnCountry} (آخر تحقق محفوظ)"
                    else -> "غير مفعّل"
                }, vpnOn, 0)
            Crow175CapRow(Icons.Filled.Language, "Tor المدمج",
                if (torOn) "متصل ومثبت" +
                    if (TorState.exitIp.value.isNotBlank()) " — خروج ${TorState.exitIp.value}" else ""
                else "غير مفعّل", torOn, 1)
            Crow175CapRow(Icons.Filled.Terminal, "لينكس (Alpine + proot)",
                when {
                    LiveWork.linuxActive.value -> "يعمل الآن: $ ${LiveWork.lastCommand.value}"
                    linuxInstalled -> "مثبّت وجاهز (روت وهمي داخل الغراب فقط)"
                    else -> "يُثبّت تلقائياً عند أول أمر"
                }, linuxInstalled || LiveWork.linuxActive.value, 2)
            Crow175CapRow(Icons.Filled.Computer, "المتصفح الحي",
                crow199LiveBrowserDetail(busy,
                    LiveWork.activeSurface.value,
                    CrowPresence.liveLabel.value,
                    LiveWork.currentTitle.value,
                    CrowBrowser.url.value),
                busy || CrowBrowser.url.value.isNotBlank(), 3)
            Crow175CapRow(Icons.Filled.Code, "GitHub",
                if (store.githubLogin.isNotBlank()) "مرتبط بحساب ${store.githubLogin}"
                else "غير مرتبط بعد (من الإعدادات)", store.githubLogin.isNotBlank(), 4)
            Crow175CapRow(Icons.Filled.Build, "المهارات",
                "${skills.count { it.enabled }} مفعّلة من ${skills.size}",
                skills.any { it.enabled }, 5)
            Spacer(Modifier.height(14.dp))
            Crow175CapSectionTitle(CROW180_IDENTITY_TITLE)
            Spacer(Modifier.height(9.dp))
            Crow175CapRow(Icons.Filled.Email, "إيميل الوكيل",
                email.ifBlank { "غير مضاف بالإعدادات بعد" }, email.isNotBlank(), 6)
            Crow175CapRow(Icons.Filled.Phone, "رقم الوكيل",
                store.agentPhone.ifBlank { "غير مضاف بالإعدادات بعد" },
                store.agentPhone.isNotBlank(), 7)
            Crow175CapRow(Icons.Filled.Lock, "كلمة السر",
                if (store.secrets.has("agent_email_pass"))
                    "محفوظة مشفرة ✓ (لا تُعرض أبداً)" else "غير محفوظة",
                store.secrets.has("agent_email_pass"), 8)
            Crow175CapRow(Icons.Filled.Psychology, "العقل",
                store.azureModel + if (store.azureEndpoint.isNotBlank()) " — مربوط" else " — أكمل الإعدادات",
                store.azureEndpoint.isNotBlank(), 9)
            Spacer(Modifier.height(14.dp))
            Crow175CapSectionTitle(CROW180_CAPS_SECTION)
            Spacer(Modifier.height(9.dp))
            val caps = listOf(
                Icons.Filled.Search to "بحث عميق بالويب",
                Icons.Filled.Language to "تصفح حي وماوس حقيقي",
                Icons.Filled.Terminal to "لينكس وتثبيت أدوات",
                Icons.Filled.Code to "برمجة ورفع GitHub",
                Icons.Filled.Shield to "VPN مع تحقق العنوان",
                Icons.Filled.Public to "متصفح Tor المدمج",
                Icons.Filled.Image to "توليد صور",
                Icons.Filled.Movie to "توليد فيديو",
                Icons.Filled.Mic to "صوت ورسائل صوتية",
                Icons.Filled.ViewInAr to "نماذج ثلاثية الأبعاد",
                Icons.Filled.Folder to "ملفات وتحليل مرفقات",
                Icons.Filled.Security to "فحص أمني مصرّح",
                Icons.Filled.Schedule to "جدولة وتذكير وتنفيذ",
                Icons.Filled.Psychology to "ذاكرة وتعلّم من الأخطاء",
                Icons.Filled.AutoAwesome to "مهارات تُثبّت من GitHub"
            )
            caps.chunked(3).forEachIndexed { rowIndex, row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    row.forEachIndexed { colIndex, (icon, label) ->
                        Crow175CapTile(icon, label,
                            10 + rowIndex * 3 + colIndex,
                            Modifier.weight(1f))
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** موقع محظور ذكره آرام مع طلب VPN (تيليغرام وغيره) ليُفتح بعد التحقق. */
fun blockedSiteUrl(text: String): String {
    val t = text.lowercase()
    val sites = listOf(
        listOf("telegram", "تيليغرام", "تليجرام", "تلغرام") to "https://web.telegram.org/k/",
        listOf("whatsapp", "واتساب") to "https://web.whatsapp.com/",
        listOf("discord", "ديسكورد") to "https://discord.com/app",
        listOf("youtube", "يوتيوب") to "https://www.youtube.com/",
        listOf("x.com", "تويتر", "twitter") to "https://x.com/",
        listOf("instagram", "انستغرام") to "https://www.instagram.com/",
        listOf("facebook", "فيسبوك") to "https://www.facebook.com/",
        listOf("tiktok", "تيك توك") to "https://www.tiktok.com/")
    return sites.firstOrNull { (keys, _) -> keys.any { t.contains(it) } }
        ?.second ?: extractUrl(text).orEmpty()
}
