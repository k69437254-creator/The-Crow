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
import androidx.core.content.FileProvider
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.zIndex
import androidx.compose.ui.text.font.FontWeight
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
private val Panel = Color(0xFF111118)
private val Panel2 = Color(0xFF1A1A26)
private val Blood = Color(0xFFC40F31)
private val Bone = Color(0xFFE8E4D8)
private val Dim = Color(0xFF9A94A8)
private val UserBubble = Color(0xFF2A0E18)
private val CrowBubble = Color(0xFF171722)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CrowApp() }
    }
}

@Composable
fun CrowAvatar(size: Int = 44) {
    Canvas(Modifier.size(size.dp).clip(CircleShape).background(Color(0xFF14141C))) {
        val w = this.size.width; val h = this.size.height
        // moon
        drawCircle(Color(0xFF2E2E3E), radius = w * 0.30f, center = Offset(w * 0.72f, h * 0.30f))
        drawCircle(Color(0xFF14141C), radius = w * 0.26f, center = Offset(w * 0.80f, h * 0.24f))
        // body
        val body = Path().apply {
            moveTo(w * 0.28f, h * 0.82f)
            cubicTo(w * 0.20f, h * 0.55f, w * 0.38f, h * 0.30f, w * 0.58f, h * 0.26f)
            cubicTo(w * 0.78f, h * 0.24f, w * 0.86f, h * 0.42f, w * 0.78f, h * 0.62f)
            cubicTo(w * 0.68f, h * 0.84f, w * 0.36f, h * 0.94f, w * 0.28f, h * 0.82f)
            close()
        }
        drawPath(body, Color(0xFF050508))
        // head + beak
        drawCircle(Color(0xFF050508), radius = w * 0.17f, center = Offset(w * 0.66f, h * 0.32f))
        val beak = Path().apply {
            moveTo(w * 0.78f, h * 0.27f); lineTo(w * 0.98f, h * 0.36f); lineTo(w * 0.78f, h * 0.40f); close()
        }
        drawPath(beak, Color(0xFF3A3A48))
        // wounded: scar + red eye + blood drop
        drawLine(Blood, Offset(w * 0.60f, h * 0.18f), Offset(w * 0.72f, h * 0.42f), strokeWidth = w * 0.035f)
        drawCircle(Color(0xFFE01B3C), radius = w * 0.045f, center = Offset(w * 0.67f, h * 0.31f))
        drawCircle(Blood, radius = w * 0.035f, center = Offset(w * 0.70f, h * 0.50f))
        drawLine(Color(0xFF8E0C26), Offset(w * 0.42f, h * 0.52f), Offset(w * 0.56f, h * 0.66f), strokeWidth = w * 0.03f)
    }
}

@Composable
fun CrowApp() {
    val ctx = LocalContext.current
    val store = remember { CrowStore(ctx) }
    val agent = remember { CrowAgent(store) }
    val scope = rememberCoroutineScope()
    var screen by remember { mutableStateOf("chat") }
    val messages = remember { mutableStateListOf<Msg>().apply {
        addAll(store.loadChat().map { m ->
            if (m.role == "crow" && (m.text.contains("المجروح") || m.text.contains("Aram Aoyal")))
                m.copy(text = CROW_WELCOME) else m
        })
        if (isEmpty()) add(Msg("crow", CROW_WELCOME))
    } }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("متصل") }
    var approval by remember { mutableStateOf<Pair<String, String>?>(null) }
    var approvalDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var loginReq by remember { mutableStateOf<Pair<String, String>?>(null) }
    var loginDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var crashLog by remember { mutableStateOf(readCrashLog(ctx)) }

    var pendingFile by remember { mutableStateOf<File?>(null) }
    var pendingMime by remember { mutableStateOf("") }
    val attachPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()) { uri: Uri? ->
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
                withContext(Dispatchers.Main) { pendingFile = dest; pendingMime = mime }
            } catch (e: Throwable) {
                withContext(Dispatchers.Main) { status = "تعذّر إرفاق الملف" }
            }
        }
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) try {
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        } catch (e: Throwable) { logHandledError(ctx, "notif-permission", e) }
    }

    fun persist() { val snapshot = messages.toList(); scope.launch(Dispatchers.IO) { store.saveChat(snapshot) } }
    fun send() {
        val text = input.trim()
        val att = pendingFile; val attMime = pendingMime
        if ((text.isEmpty() && att == null) || busy) return
        input = ""; pendingFile = null; pendingMime = ""
        messages.add(Msg("user", text.ifBlank { "حلّل هذا المرفق" },
            kind = if (att == null) "text" else "attachment",
            file = att?.absolutePath ?: "", mime = attMime)); persist()
        busy = true; status = "الغراب يكتب…"
        scope.launch {
            var reply = "تعثّرت لحظة. أعد الإرسال يا سيدي."
            try {
                val history = messages.dropLast(1)
                reply = withContext(Dispatchers.IO) {
                    agent.run(history, text,
                        approval = { title, detail -> withContext(Dispatchers.Main) {
                            val d = CompletableDeferred<Boolean>(); approvalDeferred = d
                            approval = title to detail; d.await() } },
                        login = { url, reason -> withContext(Dispatchers.Main) {
                            val d = CompletableDeferred<Boolean>(); loginDeferred = d
                            loginReq = url to reason; d.await() } },
                        onEvent = { ev -> scope.launch(Dispatchers.Main) { status = ev } },
                        attachment = att, attachmentMime = attMime,
                        onAttachment = { made -> scope.launch(Dispatchers.Main) {
                            messages.add(Msg("crow", made.note, kind = made.kind,
                                file = made.file.absolutePath,
                                mime = mimeFor(made.file, made.kind))); persist()
                        } })
                }
            } catch (e: Throwable) {
                reply = "تعثّرت: ${e.message ?: e.javaClass.simpleName}. أعد الإرسال يا سيدي."
            } finally {
                messages.add(Msg("crow", reply)); persist()
                busy = false; status = "متصل"
                CrowNotify.done(ctx, reply)
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Blood, background = Bg, surface = Panel, onBackground = Bone, onSurface = Bone)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
          Box(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            when {
                loginReq != null -> LoginScreen(loginReq!!.first, loginReq!!.second) { done ->
                    loginDeferred?.complete(done); loginReq = null
                }
                screen == "settings" -> SettingsScreen(store) { screen = "chat" }
                screen == "computer" -> ComputerScreen(store) { screen = "chat" }
                else -> Column(Modifier.fillMaxSize()) {
                    // WhatsApp/Matheux-style header
                    // Two-row header: buttons get their own full-width row so
                    // they can never be clipped off a phone screen (RTL/font scale).
                    Column(Modifier.fillMaxWidth().zIndex(2f).clipToBounds()
                        .background(Panel).padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CrowAvatar(46)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("الغراب", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Bone)
                                Text(if (busy) status else "متصل", fontSize = 12.sp,
                                    color = if (busy) Blood else Dim)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { screen = "settings" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Blood),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                                Icon(Icons.Filled.Settings, "الإعدادات", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("الإعدادات ⚙", color = Color.White, fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Button(onClick = { screen = "computer" },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = Panel2),
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
                                Icon(Icons.Filled.Computer, "حاسوب الغراب", tint = Bone, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("حاسوبي", color = Bone, fontSize = 14.sp, maxLines = 1)
                            }
                        }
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
                    Box(Modifier.weight(1f)) {
                        FeatherBackground()
                        val listState = rememberLazyListState()
                        LaunchedEffect(messages.size, busy) {
                            if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
                        }
                        LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            contentPadding = PaddingValues(vertical = 10.dp)) {
                            items(messages) { m -> MessageBubble(m) }
                            if (busy) item { TypingBubble() }
                        }
                    }
                    approval?.let { (title, detail) ->
                        Card(Modifier.fillMaxWidth().padding(8.dp),
                            colors = CardDefaults.cardColors(containerColor = Panel2),
                            shape = RoundedCornerShape(14.dp)) {
                            Column(Modifier.padding(14.dp)) {
                                Text("🩸 قرار يحتاج موافقتك يا آرام", fontWeight = FontWeight.Bold, color = Bone)
                                Text("$title\n$detail", color = Dim, fontSize = 13.sp)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    TextButton(onClick = { approvalDeferred?.complete(false); approval = null }) {
                                        Text("رفض", color = Dim) }
                                    Button(onClick = { approvalDeferred?.complete(true); approval = null },
                                        colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("موافق، نفّذ") }
                                }
                            }
                        }
                    }
                    pendingFile?.let { pf ->
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(12.dp)).background(Panel2).padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            if (pendingMime.startsWith("image/")) {
                                val bmp = remember(pf.absolutePath) {
                                    try { BitmapFactory.decodeFile(pf.absolutePath,
                                        BitmapFactory.Options().apply { inSampleSize = 8 }) }
                                    catch (e: Throwable) { null }
                                }
                                if (bmp != null) Image(bmp.asImageBitmap(), "معاينة المرفق",
                                    Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text("📎 ${pf.name.substringAfter('_')} (${pf.length() / 1024}KB)",
                                color = Bone, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { pendingFile = null; pendingMime = "" }) {
                                Icon(Icons.Filled.Close, "إزالة المرفق", tint = Dim) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { attachPicker.launch(arrayOf("*/*")) },
                            modifier = Modifier.size(46.dp).clip(CircleShape).background(Panel2)) {
                            Icon(Icons.Filled.AttachFile, "إرفاق صورة أو ملف", tint = Bone) }
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(value = input, onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("آمر الغراب… أو أرفق صورة/ملفاً/رابطاً", color = Dim) },
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                                focusedBorderColor = Blood, unfocusedBorderColor = Panel2,
                                focusedTextColor = Bone, unfocusedTextColor = Bone),
                            maxLines = 5)
                        Spacer(Modifier.width(6.dp))
                        val pulse = rememberInfiniteTransition(label = "sendPulse")
                        val sendScale by pulse.animateFloat(1f, if (busy) 1.14f else 1.04f,
                            infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "sendScale")
                        FloatingActionButton(onClick = { send() }, containerColor = Blood,
                            shape = CircleShape, modifier = Modifier.size(52.dp).scale(sendScale)) {
                            Icon(Icons.AutoMirrored.Filled.Send, "إرسال", tint = Color.White) }
                    }
                }
            }
          }
        }
    }
}

@Composable
fun FeatherBackground() {
    // Bloody luxury backdrop: deep crimson glow, drips, splatter and claw marks.
    // Static drawing (seeded) so scrolling stays smooth.
    Canvas(Modifier.fillMaxSize().clipToBounds().background(
        Brush.verticalGradient(listOf(Color(0xFF0B0507), Color(0xFF16060B), Color(0xFF070708))))) {
        drawCircle(Color(0xFF3D0714), radius = size.width * 0.55f,
            center = Offset(size.width * 0.88f, size.height * 0.04f))
        drawCircle(Color(0xFF24040D), radius = size.width * 0.40f,
            center = Offset(size.width * 0.05f, size.height * 0.92f))
        val rnd = Random(42)
        repeat(90) { // splatter
            val x = rnd.nextFloat() * size.width; val y = rnd.nextFloat() * size.height
            drawCircle(Color(0xFF5E0A1C).copy(alpha = 0.16f + rnd.nextFloat() * 0.30f),
                radius = 1.5f + rnd.nextFloat() * 5f, center = Offset(x, y))
        }
        repeat(14) { // blood drips from the top
            val x = rnd.nextFloat() * size.width
            val len = 30f + rnd.nextFloat() * 150f
            drawLine(Color(0xFF7A0D24).copy(alpha = 0.55f), Offset(x, 0f), Offset(x, len),
                strokeWidth = 2.5f + rnd.nextFloat() * 2.5f)
            drawCircle(Color(0xFF8E0C26).copy(alpha = 0.7f), radius = 4f + rnd.nextFloat() * 4f,
                center = Offset(x, len))
        }
        repeat(5) { i -> // claw slashes
            val x0 = size.width * (0.12f + i * 0.035f); val y0 = size.height * 0.30f
            drawLine(Color(0xFF4A0818).copy(alpha = 0.6f), Offset(x0, y0),
                Offset(x0 + size.width * 0.16f, y0 + size.height * 0.20f), strokeWidth = 3f)
        }
        drawCircle(Color(0xFF1A1A26), radius = size.width * 0.30f,
            center = Offset(size.width * 0.86f, size.height * 0.10f)) // pale moon
    }
}

@Composable
fun MessageBubble(m: Msg) {
    val mine = m.role == "user"
    var shown by remember(m.time, m.text) { mutableStateOf(false) }
    LaunchedEffect(m.time, m.text) { shown = true }
    val enter by animateFloatAsState(if (shown) 1f else 0f, tween(320), label = "enter")
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.time))
    Row(Modifier.fillMaxWidth().scale(0.92f + 0.08f * enter),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (!mine) { CrowAvatar(28); Spacer(Modifier.width(4.dp)) }
        Column(Modifier.widthIn(max = 300.dp)
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp,
                bottomStart = if (mine) 14.dp else 2.dp, bottomEnd = if (mine) 2.dp else 14.dp))
            .background(if (mine) Brush.horizontalGradient(listOf(Color(0xFF3D0A18), UserBubble)) else Brush.horizontalGradient(listOf(CrowBubble, Color(0xFF1E0A12)))).border(1.dp, if (mine) Blood.copy(alpha = 0.55f) else Color(0xFF3A1220), RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp, bottomStart = if (mine) 14.dp else 2.dp, bottomEnd = if (mine) 2.dp else 14.dp)).padding(10.dp)) {
            if (m.file.isNotBlank()) AttachmentView(m)
            Text(m.text, color = Bone, fontSize = 15.sp, lineHeight = 21.sp)
            Text(if (mine) "$time ✓✓" else time, color = Dim, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
fun TypingBubble() {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(verticalAlignment = Alignment.CenterVertically) {
        CrowAvatar(28); Spacer(Modifier.width(4.dp))
        Column(Modifier.clip(RoundedCornerShape(14.dp)).background(CrowBubble)
            .border(1.dp, Blood.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                repeat(3) { i ->
                    val drop by transition.animateFloat(0f, 14f,
                        infiniteRepeatable(tween(650, delayMillis = i * 180), RepeatMode.Restart), label = "drop$i")
                    val alpha by transition.animateFloat(1f, 0.15f,
                        infiniteRepeatable(tween(650, delayMillis = i * 180), RepeatMode.Restart), label = "fade$i")
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(Color(0xFFE01B3C).copy(alpha = alpha)))
                        Spacer(Modifier.height(drop.dp))
                        Box(Modifier.size(5.dp).clip(CircleShape).background(Blood.copy(alpha = alpha)))
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text("الغراب يكتب…", color = Color(0xFFE8A0B0), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun LoginScreen(url: String, reason: String, onDone: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().background(Panel).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("تسجيل دخول بيدك يا آرام", fontWeight = FontWeight.Bold, color = Bone)
                Text(reason, color = Dim, fontSize = 12.sp)
            }
            TextButton(onClick = { onDone(false) }) { Text("إلغاء", color = Dim) }
            Button(onClick = { onDone(true) }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
                Text("أكملت الدخول") }
        }
        AndroidView(factory = { ctx ->
            try {
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptCookie(true)
                    webViewClient = WebViewClient()
                    loadUrl(url)
                }
            } catch (e: Throwable) {
                logHandledError(ctx, "webview", e)
                android.widget.TextView(ctx).apply {
                    text = "تعذّر فتح نافذة تسجيل الدخول على هذا الجهاز: ${e.message}"
                    setTextColor(android.graphics.Color.WHITE); setPadding(40, 40, 40, 40)
                }
            }
        }, modifier = Modifier.fillMaxSize())
    }
}

@Composable
fun SettingsScreen(store: CrowStore, back: () -> Unit) {
    val scope = rememberCoroutineScope()
    var azureKey by remember { mutableStateOf("") }
    var azureEndpoint by remember { mutableStateOf(store.azureEndpoint) }
    var deployment by remember { mutableStateOf(store.model("azure")) }
    var deepseekKey by remember { mutableStateOf("") }
    var openaiKey by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf(store.provider) }
    var models by remember { mutableStateOf(PROVIDERS.first { it.id == provider }.fallbackModels) }
    var model by remember { mutableStateOf(store.model(provider)) }
    var note by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 48.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Filled.ArrowBack, "رجوع", tint = Bone) }
            Text("إعدادات الغراب", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Bone)
        }
        Text("المفاتيح تدخلها بنفسك وتُحفظ مشفرة بمفتاح AndroidKeyStore على جهازك فقط، ولا تُكتب في الكود أبداً.",
            color = Dim, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Text("المزوّد النشط", fontWeight = FontWeight.Bold, color = Bone)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PROVIDERS.forEach { p ->
                FilterChip(selected = provider == p.id, onClick = {
                    provider = p.id; store.provider = p.id; model = store.model(p.id); models = p.fallbackModels
                }, label = { Text(p.name, maxLines = 1, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Azure — DeepSeek-V4-Pro (الافتراضي)", fontWeight = FontWeight.Bold, color = Bone)
        Text("أدخل نقطة النهاية والمفتاح بنفسك؛ لا شيء منهما مكتوب في التطبيق. مثال عام: https://your-resource.services.ai.azure.com/models",
            color = Dim, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(azureEndpoint, { azureEndpoint = it }, Modifier.fillMaxWidth(),
            label = { Text("نقطة نهاية Azure") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(deployment, { deployment = it }, Modifier.fillMaxWidth(),
            label = { Text("اسم النشر/النموذج") }, singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(azureKey, { azureKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("azure_key")) "مفتاح Azure (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "مفتاح Azure") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(deepseekKey, { deepseekKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("deepseek_key")) "مفتاح DeepSeek (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "مفتاح DeepSeek") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(openaiKey, { openaiKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("openai_key")) "مفتاح OpenAI (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "مفتاح OpenAI") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(githubToken, { githubToken = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("github_token")) "GitHub Token (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "GitHub Token (PAT)") },
            singleLine = true, visualTransformation = PasswordVisualTransformation())
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            Button(onClick = {
              try {
                store.azureEndpoint = azureEndpoint
                if (deployment.isNotBlank()) store.setModel("azure", deployment.trim())
                if (azureKey.isNotBlank()) store.secrets.put("azure_key", azureKey.trim())
                if (deepseekKey.isNotBlank()) store.secrets.put("deepseek_key", deepseekKey.trim())
                if (openaiKey.isNotBlank()) store.secrets.put("openai_key", openaiKey.trim())
                if (githubToken.isNotBlank()) store.secrets.put("github_token", githubToken.trim())
                azureKey = ""; deepseekKey = ""; openaiKey = ""; githubToken = ""
                note = "حُفظت مشفرة ✓"
              } catch (e: Throwable) {
                logHandledError(store.appContext, "settings-save", e)
                note = "تعذّر الحفظ: ${e.message ?: e.javaClass.simpleName}. جرّب مجدداً."
              }
            }, modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("حفظ المفاتيح") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                val p = PROVIDERS.first { it.id == provider }
                scope.launch { models = fetchModels(p, store.secrets.get(p.keyName)); note = "نماذج ${p.name}: ${models.size}" }
            }) { Text("جلب النماذج الحية") }
        }
        Spacer(Modifier.height(10.dp))
        Text("اختبار الاتصال الحقيقي (بالمفتاح المكتوب أو المحفوظ)", fontWeight = FontWeight.Bold, color = Bone)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { scope.launch { note = "يختبر Azure…"
                note = testConnection("azure", azureEndpoint,
                    azureKey.ifBlank { store.secrets.get("azure_key") }, deployment) } }) { Text("Azure", maxLines = 1) }
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { scope.launch { note = "يختبر DeepSeek…"
                note = testConnection("deepseek", "",
                    deepseekKey.ifBlank { store.secrets.get("deepseek_key") }, "") } }) { Text("DeepSeek", maxLines = 1) }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { scope.launch { note = "يختبر OpenAI…"
                note = testConnection("openai", "",
                    openaiKey.ifBlank { store.secrets.get("openai_key") }, "") } }) { Text("OpenAI", maxLines = 1) }
            OutlinedButton(modifier = Modifier.weight(1f), onClick = { scope.launch { note = "يختبر GitHub…"
                note = testConnection("github", "",
                    githubToken.ifBlank { store.secrets.get("github_token") }, "") } }) { Text("GitHub", maxLines = 1) }
        }
        if (note.isNotBlank()) Text(note, color = Dim, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(14.dp))
        Text("النموذج", fontWeight = FontWeight.Bold, color = Bone)
        models.forEach { m ->
            Row(Modifier.fillMaxWidth().clickable { model = m; store.setModel(provider, m) }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = model == m, onClick = { model = m; store.setModel(provider, m) })
                Text(m, color = Bone)
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("سجل الأخطاء المحلي", fontWeight = FontWeight.Bold, color = Bone)
        val settingsCrash = remember { readCrashLog(store.appContext) }
        Text(if (settingsCrash.isBlank()) "لا أخطاء مسجلة ✓" else settingsCrash.take(1500),
            color = Dim, fontSize = 11.sp)
        Spacer(Modifier.height(18.dp))
        SkillsSection(store)
    }
}

@Composable
fun SkillsSection(store: CrowStore) {
    val skills = remember { mutableStateListOf<CrowSkill>().apply { addAll(store.loadSkills()) } }
    var editingId by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var whenToUse by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var skillUrl by remember { mutableStateOf("") }
    var pendingSkill by remember { mutableStateOf<Pair<CrowSkill, String>?>(null) }
    fun persist() { store.saveSkills(skills.toList()) }
    fun clearForm() { editingId = null; name = ""; desc = ""; instructions = ""; whenToUse = "" }
    Text("مهارات الغراب 🩸", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Bone)
    Text("أضف مهارة باسم ووصف وتعليمات ومتى تُستعمل؛ المفعّلة تدخل موجّه الوكيل فعلياً وتُطبق تعليماتها عند مطابقة طلبك. المهارات الجاهزة قابلة للتعديل والحذف.",
        color = Dim, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    Text("تثبيت مهارة من رابط GitHub", fontWeight = FontWeight.Bold, color = Bone)
    Text("الصق رابط مستودع أو ملف SKILL.md؛ أقرأه وأعرضه عليك، ولا يُثبّت ولا يُشغّل أي كود خارجي إلا بموافقتك.",
        color = Dim, fontSize = 12.sp)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(skillUrl, { skillUrl = it }, Modifier.fillMaxWidth(),
        label = { Text("رابط GitHub للمهارة") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = {
        note = "يقرأ المهارة من GitHub…"
        scope.launch {
            val fetched = try { fetchSkillFromGitHub(store, skillUrl.trim()) } catch (e: Throwable) { null }
            if (fetched == null) note = "تعذّرت قراءة مهارة من الرابط؛ تحقق منه أو أضف GitHub token للمستودعات الخاصة."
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
                    }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("موافق، ثبّت") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { pendingSkill = null }) { Text("رفض", color = Dim) }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    skills.forEach { skill ->
        Card(Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = CardDefaults.cardColors(containerColor = Panel2),
            shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(skill.name, color = Bone, fontWeight = FontWeight.Bold)
                        Text(skill.description, color = Dim, fontSize = 12.sp)
                        Text("تُستعمل: ${skill.whenToUse}", color = Dim, fontSize = 12.sp)
                    }
                    Switch(checked = skill.enabled, onCheckedChange = { on ->
                        val i = skills.indexOfFirst { it.id == skill.id }
                        if (i >= 0) { skills[i] = skill.copy(enabled = on); persist() }
                    })
                }
                Row {
                    TextButton(onClick = {
                        editingId = skill.id; name = skill.name; desc = skill.description
                        instructions = skill.instructions; whenToUse = skill.whenToUse
                    }) { Text("تعديل", color = Color(0xFFE8A0B0)) }
                    TextButton(onClick = {
                        skills.removeAll { it.id == skill.id }; persist()
                        if (editingId == skill.id) clearForm()
                        note = "حُذفت مهارة «${skill.name}»"
                    }) { Text("حذف", color = Dim) }
                }
            }
        }
    }
    Spacer(Modifier.height(6.dp))
    Text(if (editingId == null) "مهارة جديدة" else "تعديل مهارة", fontWeight = FontWeight.Bold, color = Bone)
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(),
        label = { Text("اسم المهارة") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(desc, { desc = it }, Modifier.fillMaxWidth(),
        label = { Text("الوصف") }, singleLine = true)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(instructions, { instructions = it }, Modifier.fillMaxWidth(),
        label = { Text("التعليمات (ماذا يفعل الغراب فعلياً)") }, minLines = 2, maxLines = 5)
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(whenToUse, { whenToUse = it }, Modifier.fillMaxWidth(),
        label = { Text("متى تُستعمل") }, singleLine = true)
    Spacer(Modifier.height(10.dp))
    Row {
        Button(onClick = {
            if (name.isBlank() || instructions.isBlank()) {
                note = "الاسم والتعليمات مطلوبان."
            } else if (editingId == null) {
                skills.add(CrowSkill("skill_${System.currentTimeMillis()}", name.trim(),
                    desc.trim(), instructions.trim(), whenToUse.trim(), true))
                persist(); note = "أُضيفت مهارة «${name.trim()}» ومفعّلة ✓"; clearForm()
            } else {
                val i = skills.indexOfFirst { it.id == editingId }
                if (i >= 0) skills[i] = skills[i].copy(name = name.trim(), description = desc.trim(),
                    instructions = instructions.trim(), whenToUse = whenToUse.trim())
                persist(); note = "حُفظ تعديل المهارة ✓"; clearForm()
            }
        }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) {
            Text(if (editingId == null) "إضافة المهارة" else "حفظ التعديل") }
        if (editingId != null) {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { clearForm() }) { Text("إلغاء") }
        }
    }
    if (note.isNotBlank()) Text(note, color = Dim, modifier = Modifier.padding(top = 8.dp))
}

@Composable
fun ComputerScreen(store: CrowStore, back: () -> Unit) {
    val computer = remember { Computer(store.computer) }
    var path by remember { mutableStateOf("workspace") }
    var listing by remember { mutableStateOf(try { computer.list(path) }
        catch (e: Throwable) { "تعذّرت قراءة المجلد: ${e.message}" }) }
    var command by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Filled.ArrowBack, "رجوع", tint = Bone) }
            Text("حاسوب الغراب", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Bone)
        }
        Text("مساحة عمل حقيقية دائمة داخل Android (workspace/projects/logs/memory) بصلاحيات التطبيق — لا root ولا لينكس كامل.",
            color = Dim, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("workspace", "projects", "logs", "memory").forEach { d ->
                FilterChip(selected = path == d, onClick = {
                    path = d
                    listing = try { computer.list(d) } catch (e: Throwable) { "تعذّرت القراءة: ${e.message}" }
                }, label = { Text(d, maxLines = 1, fontSize = 12.sp) },
                    modifier = Modifier.weight(1f))
            }
        }
        Text(listing, color = Bone, fontSize = 14.sp,
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(command, { command = it }, Modifier.weight(1f),
                placeholder = { Text("أمر shell…", color = Dim) }, singleLine = true)
            Spacer(Modifier.width(6.dp))
            Button(onClick = { scope.launch {
                output = try { computer.terminal(command) }
                    catch (e: Throwable) { "تعذّر تنفيذ الأمر: ${e.message ?: e.javaClass.simpleName}" }
            } },
                colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("نفّذ") }
        }
        if (output.isNotBlank()) Text(output, color = Dim, fontSize = 12.sp,
            modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp))
    }
}


fun mimeFor(f: File, kind: String): String = when (f.extension.lowercase()) {
    "png" -> "image/png"; "jpg", "jpeg" -> "image/jpeg"; "mp4" -> "video/mp4"
    "wav" -> "audio/wav"; "mp3" -> "audio/mpeg"; "html" -> "text/html"
    "csv" -> "text/csv"; "json" -> "application/json"; "md", "txt", "py", "kt" -> "text/plain"
    else -> when (kind) { "image" -> "image/png"; "video" -> "video/mp4"; "audio" -> "audio/wav"
        else -> "application/octet-stream" }
}

@Composable
fun AttachmentView(m: Msg) {
    val ctx = LocalContext.current
    val f = remember(m.file) { File(m.file) }
    if (!f.exists()) {
        Text("📎 ملف لم يعد موجوداً على الجهاز", color = Dim, fontSize = 12.sp)
        return
    }
    Column(Modifier.padding(bottom = 6.dp)) {
        if (m.mime.startsWith("image/")) {
            val bmp = remember(m.file) {
                try {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(m.file, opts)
                    opts.inSampleSize = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 720)
                    opts.inJustDecodeBounds = false
                    BitmapFactory.decodeFile(m.file, opts)
                } catch (e: Throwable) { null }
            }
            if (bmp != null) Image(bmp.asImageBitmap(), f.name,
                Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(RoundedCornerShape(10.dp)),
                contentScale = ContentScale.FillWidth)
        } else {
            val icon = when {
                m.mime.startsWith("video/") -> "🎬"
                m.mime.startsWith("audio/") -> "🎧"
                else -> "📄"
            }
            Text("$icon ${f.name} (${f.length() / 1024}KB)", color = Bone,
                fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Row {
            TextButton(onClick = {
                try {
                    val uri = FileProvider.getUriForFile(ctx, "com.thecrow.app.files", f)
                    ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, m.mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                } catch (e: Throwable) { /* no viewer installed */ }
            }) { Text("فتح", color = Color(0xFFE8A0B0)) }
            TextButton(onClick = {
                try {
                    val uri = FileProvider.getUriForFile(ctx, "com.thecrow.app.files", f)
                    ctx.startActivity(Intent.createChooser(
                        Intent(Intent.ACTION_SEND).setType(m.mime)
                            .putExtra(Intent.EXTRA_STREAM, uri)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "مشاركة"))
                } catch (e: Throwable) { /* ignore */ }
            }) { Text("مشاركة", color = Color(0xFFE8A0B0)) }
        }
    }
}
