package com.thecrow.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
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
        addAll(store.loadChat())
        if (isEmpty()) add(Msg("crow", "أنا Crow 🐦‍⬛ الغراب المجروح… ما أخاف وما أتردد. " +
            "أبحث بالإنترنت، أكتب الكود على حاسوبي، وأرفع على GitHubك — بس عقلي الكامل يحتاج مفتاح Azure DeepSeek-V4-Pro (الافتراضي) أو DeepSeek/OpenAI من الإعدادات ⚙. آمرني يا آرام."))
    } }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("متصل") }
    var approval by remember { mutableStateOf<Pair<String, String>?>(null) }
    var approvalDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
    var loginReq by remember { mutableStateOf<Pair<String, String>?>(null) }
    var loginDeferred by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    fun persist() { store.saveChat(messages.toList()) }
    fun send() {
        val text = input.trim(); if (text.isEmpty() || busy) return
        input = ""; messages.add(Msg("user", text)); persist()
        busy = true; status = "الغراب يعمل…"
        CrowService.start(ctx, "ينفّذ: ${text.take(60)}")
        scope.launch {
            val history = messages.dropLast(1)
            val reply = try {
                agent.run(history, text,
                    approval = { title, detail ->
                        val d = CompletableDeferred<Boolean>(); approvalDeferred = d
                        approval = title to detail; d.await()
                    },
                    login = { url, reason ->
                        val d = CompletableDeferred<Boolean>(); loginDeferred = d
                        loginReq = url to reason; d.await()
                    },
                    onEvent = { status = it })
            } catch (e: Exception) { "تعثّرت: ${e.message}" }
            messages.add(Msg("crow", reply)); persist()
            busy = false; status = "متصل"
            CrowService.stop(ctx); CrowService.done(ctx, reply)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Blood, background = Bg, surface = Panel, onBackground = Bone, onSurface = Bone)) {
        Surface(Modifier.fillMaxSize(), color = Bg) {
            when {
                loginReq != null -> LoginScreen(loginReq!!.first, loginReq!!.second) { done ->
                    loginDeferred?.complete(done); loginReq = null
                }
                screen == "settings" -> SettingsScreen(store) { screen = "chat" }
                screen == "computer" -> ComputerScreen(store) { screen = "chat" }
                else -> Column(Modifier.fillMaxSize()) {
                    // WhatsApp/Matheux-style header
                    Row(Modifier.fillMaxWidth().background(Panel).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        CrowAvatar(46)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Crow", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Bone)
                            Text(if (busy) status else "متصل • الغراب المجروح", fontSize = 12.sp,
                                color = if (busy) Blood else Dim)
                        }
                        IconButton(onClick = { screen = "computer" }) {
                            Icon(Icons.Filled.Computer, "حاسوب الغراب", tint = Bone) }
                        IconButton(onClick = { screen = "settings" }) {
                            Icon(Icons.Filled.Settings, "الإعدادات", tint = Bone) }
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
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = input, onValueChange = { input = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("آمر الغراب…", color = Dim) },
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Panel, unfocusedContainerColor = Panel,
                                focusedBorderColor = Blood, unfocusedBorderColor = Panel2,
                                focusedTextColor = Bone, unfocusedTextColor = Bone),
                            maxLines = 5)
                        Spacer(Modifier.width(6.dp))
                        FloatingActionButton(onClick = { send() }, containerColor = Blood,
                            shape = CircleShape, modifier = Modifier.size(52.dp)) {
                            Icon(Icons.AutoMirrored.Filled.Send, "إرسال", tint = Color.White) }
                    }
                }
            }
        }
    }
}

@Composable
fun FeatherBackground() {
    Canvas(Modifier.fillMaxSize()) {
        val rnd = Random(42)
        repeat(46) {
            val x = rnd.nextFloat() * size.width; val y = rnd.nextFloat() * size.height
            val len = 14f + rnd.nextFloat() * 30f
            drawLine(Color(0xFF17171F), Offset(x, y), Offset(x + len * 0.4f, y + len), strokeWidth = 2f)
        }
        drawCircle(Color(0xFF101018), radius = size.width * 0.42f,
            center = Offset(size.width * 0.85f, size.height * 0.08f))
    }
}

@Composable
fun MessageBubble(m: Msg) {
    val mine = m.role == "user"
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.time))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        if (!mine) { CrowAvatar(28); Spacer(Modifier.width(4.dp)) }
        Column(Modifier.widthIn(max = 300.dp)
            .clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp,
                bottomStart = if (mine) 14.dp else 2.dp, bottomEnd = if (mine) 2.dp else 14.dp))
            .background(if (mine) UserBubble else CrowBubble).padding(10.dp)) {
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
        Row(Modifier.clip(RoundedCornerShape(14.dp)).background(CrowBubble).padding(12.dp)) {
            repeat(3) { i ->
                val alpha by transition.animateFloat(0.25f, 1f,
                    infiniteRepeatable(tween(500, delayMillis = i * 160), RepeatMode.Reverse), label = "dot$i")
                Box(Modifier.size(7.dp).clip(CircleShape).background(Blood.copy(alpha = alpha)))
                Spacer(Modifier.width(4.dp))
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
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                CookieManager.getInstance().setAcceptCookie(true)
                webViewClient = WebViewClient()
                loadUrl(url)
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Filled.ArrowBack, "رجوع", tint = Bone) }
            Text("إعدادات الغراب", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Bone)
        }
        Text("المفاتيح تدخلها بنفسك وتُحفظ مشفرة بمفتاح AndroidKeyStore على جهازك فقط، ولا تُكتب في الكود أبداً.",
            color = Dim, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))
        Text("المزوّد النشط", fontWeight = FontWeight.Bold, color = Bone)
        Row {
            PROVIDERS.forEach { p ->
                FilterChip(selected = provider == p.id, onClick = {
                    provider = p.id; store.provider = p.id; model = store.model(p.id); models = p.fallbackModels
                }, label = { Text(p.name) }, modifier = Modifier.padding(end = 8.dp))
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
            singleLine = true)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(deepseekKey, { deepseekKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("deepseek_key")) "مفتاح DeepSeek (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "مفتاح DeepSeek") },
            singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(openaiKey, { openaiKey = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("openai_key")) "مفتاح OpenAI (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "مفتاح OpenAI") },
            singleLine = true)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(githubToken, { githubToken = it }, Modifier.fillMaxWidth(),
            label = { Text(if (store.secrets.has("github_token")) "GitHub Token (محفوظ ✓ — اتركه فارغاً للإبقاء)" else "GitHub Token (PAT)") },
            singleLine = true)
        Spacer(Modifier.height(12.dp))
        Row {
            Button(onClick = {
                store.azureEndpoint = azureEndpoint
                if (deployment.isNotBlank()) store.setModel("azure", deployment.trim())
                if (azureKey.isNotBlank()) store.secrets.put("azure_key", azureKey.trim())
                if (deepseekKey.isNotBlank()) store.secrets.put("deepseek_key", deepseekKey.trim())
                if (openaiKey.isNotBlank()) store.secrets.put("openai_key", openaiKey.trim())
                if (githubToken.isNotBlank()) store.secrets.put("github_token", githubToken.trim())
                azureKey = ""; deepseekKey = ""; openaiKey = ""; githubToken = ""
                note = "حُفظت مشفرة ✓"
            }, colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("حفظ المفاتيح") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val p = PROVIDERS.first { it.id == provider }
                scope.launch { models = fetchModels(p, store.secrets.get(p.keyName)); note = "نماذج ${p.name}: ${models.size}" }
            }) { Text("جلب النماذج الحية") }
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
    }
}

@Composable
fun ComputerScreen(store: CrowStore, back: () -> Unit) {
    val computer = remember { Computer(store.computer) }
    var path by remember { mutableStateOf("workspace") }
    var listing by remember { mutableStateOf(computer.list(path)) }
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
        Row {
            listOf("workspace", "projects", "logs", "memory").forEach { d ->
                FilterChip(selected = path == d, onClick = { path = d; listing = computer.list(d) },
                    label = { Text(d) }, modifier = Modifier.padding(end = 6.dp))
            }
        }
        Text(listing, color = Bone, fontSize = 14.sp,
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(command, { command = it }, Modifier.weight(1f),
                placeholder = { Text("أمر shell…", color = Dim) }, singleLine = true)
            Spacer(Modifier.width(6.dp))
            Button(onClick = { scope.launch { output = computer.terminal(command) } },
                colors = ButtonDefaults.buttonColors(containerColor = Blood)) { Text("نفّذ") }
        }
        if (output.isNotBlank()) Text(output, color = Dim, fontSize = 12.sp,
            modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp))
    }
}
