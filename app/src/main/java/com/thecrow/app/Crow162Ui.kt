package com.thecrow.app

import android.content.Context
import android.graphics.BitmapFactory
import android.view.Gravity
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.emoji2.bundled.BundledEmojiCompatConfig
import androidx.emoji2.text.EmojiCompat
import java.io.File

/**
 * 1.62 UI batch (items 3-8): Muse-style chat images, long-press menu,
 * reply quotes, luxury collapsible settings and bundled open emoji.
 *
 * Emoji honesty: Apple's emoji artwork is copyrighted and is NOT copied
 * here. The bundled open Noto Color Emoji font (via emoji2-bundled,
 * replace-all) gives the same glossy, full-colour look on every phone
 * regardless of the device vendor font. It is applied to reactions, the
 * reaction bar, settings headers and plain message paragraphs that
 * contain emoji; rich paragraphs with links/bold/code keep the Compose
 * renderer (and therefore the system emoji font) so links stay tappable.
 */

@Volatile private var crow162EmojiReady = false

fun crow162InitEmoji(ctx: Context) {
    if (crow162EmojiReady) return
    try {
        val config = BundledEmojiCompatConfig(ctx.applicationContext)
            .setReplaceAll(true)
        EmojiCompat.init(config)
        crow162EmojiReady = true
    } catch (e: Throwable) { /* system emoji remain the fallback */ }
}

private fun crow162Process(text: String): CharSequence = try {
    if (crow162EmojiReady) EmojiCompat.get().process(text) ?: text else text
} catch (e: Throwable) { text }

fun crow162HasEmoji(text: String): Boolean {
    var i = 0
    while (i < text.length) {
        val cp = Character.codePointAt(text, i)
        if (cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF ||
            cp == 0x2764 || cp == 0x2B50 || cp == 0x203C || cp == 0x2049)
            return true
        i += Character.charCount(cp)
    }
    return false
}

/** One emoji (or short emoji run) rendered with the bundled open font. */
@Composable
fun CrowEmojiText(text: String, sizeSp: Int = 22) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { crow162InitEmoji(ctx) }
    AndroidView(factory = { c ->
        TextView(c).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
        }
    }, update = { tv ->
        tv.textSize = sizeSp.toFloat()
        tv.text = crow162Process(text)
    }, modifier = Modifier.wrapContentSize())
}

/** Plain message paragraph containing emoji, bundled-font rendered. */
@Composable
fun Crow162EmojiParagraph(text: String, color: Color, sizeSp: Int = 15,
                          lineHeightSp: Int = 22, rtl: Boolean = true) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { crow162InitEmoji(ctx) }
    AndroidView(factory = { c ->
        TextView(c).apply {
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            layoutParams = android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }, update = { tv ->
        tv.textSize = sizeSp.toFloat()
        tv.setTextColor(android.graphics.Color.argb(
            (color.alpha * 255).toInt(), (color.red * 255).toInt(),
            (color.green * 255).toInt(), (color.blue * 255).toInt()))
        tv.gravity = if (rtl) Gravity.START or Gravity.RIGHT
            else Gravity.START or Gravity.LEFT
        tv.textDirection = if (rtl) android.view.View.TEXT_DIRECTION_RTL
            else android.view.View.TEXT_DIRECTION_LTR
        tv.setLineSpacing(0f, lineHeightSp.toFloat() / sizeSp.toFloat())
        tv.text = crow162Process(text)
    }, modifier = Modifier.fillMaxWidth())
}

/* ---------------- reply quotes (item 8) ---------------- */

/** Display text for a quoted message, honest for media/file messages. */
fun crow162QuoteText(m: Msg): String = when {
    m.text.isNotBlank() -> m.text.trim()
    m.mime.startsWith("image/") -> "📷 صورة"
    m.mime.startsWith("video/") -> "🎬 فيديو"
    m.mime.startsWith("audio/") -> "🎙 رسالة صوتية"
    m.file.isNotBlank() -> "📎 ${File(m.file).name}"
    else -> "رسالة"
}

fun crow162QuoteAuthor(role: String): String =
    if (role == "user") "رسالتك" else "الغراب"

/** Explicit instruction so the agent answers THAT message, not the last. */
fun crow162ReplyPrompt(replyTo: Msg?, userText: String): String {
    if (replyTo == null) return userText
    val who = if (replyTo.role == "user") "رسالة سابقة من آرام نفسه"
        else "رسالتك السابقة أنت يا غراب"
    return "[آرام يردّ الآن على $who تحديداً، وهذا نصّها: " +
        "«${crow162QuoteText(replyTo).take(600)}» — " +
        "جاوب على هذه الرسالة بالذات واربط جوابك بها، " +
        "ولا تتعامل مع كلامه كأنه موضوع جديد منفصل]\n" + userText
}

@Composable
private fun Crow162QuoteBody(quote: String, quoteRole: String,
                             compact: Boolean) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
        .background(Color(0xFF0D0D14).copy(alpha = 0.72f))
        .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(3.dp).height(if (compact) 30.dp else 38.dp)
            .clip(RoundedCornerShape(2.dp)).background(Blood))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(crow162QuoteAuthor(quoteRole), color = Color(0xFFE8A0B0),
                fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(quote, color = Dim, fontSize = 12.5.sp, lineHeight = 17.sp,
                maxLines = if (compact) 2 else 3,
                overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Quote shown inside the sent bubble, Muse-style. */
@Composable
fun Crow162QuoteInBubble(quote: String, quoteRole: String) {
    if (quote.isBlank()) return
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column {
            Crow162QuoteBody(quote, quoteRole, compact = false)
            Spacer(Modifier.height(6.dp))
        }
    }
}

/** Luxury quote bar above the composer, with cancel. */
@Composable
fun Crow162QuoteBar(replyTo: Msg, onCancel: () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp,
                bottomStart = 6.dp, bottomEnd = 6.dp))
            .background(Color(0xFF1C1C26))
            .border(1.dp, Color(0xFF3A1220),
                RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp,
                    bottomStart = 6.dp, bottomEnd = 6.dp))
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Reply, "الرد على رسالة",
                tint = Color(0xFFE8A0B0), modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f)) {
                Crow162QuoteBody(crow162QuoteText(replyTo), replyTo.role,
                    compact = true)
            }
            if (replyTo.mime.startsWith("image/") &&
                replyTo.file.isNotBlank()) {
                val bmp = remember(replyTo.file) {
                    try { BitmapFactory.decodeFile(replyTo.file,
                        BitmapFactory.Options().apply { inSampleSize = 16 }) }
                    catch (e: Throwable) { null }
                }
                if (bmp != null) {
                    Spacer(Modifier.width(8.dp))
                    Image(bmp.asImageBitmap(), "الصورة المقتبسة",
                        Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop)
                }
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, "إلغاء الرد", tint = Dim,
                    modifier = Modifier.size(20.dp))
            }
        }
    }
}

/* ---------------- full-screen image viewer (item 3) ---------------- */

@Composable
fun Crow162ImageViewer(file: File, onDismiss: () -> Unit,
                       onSave: () -> Unit, onShare: () -> Unit) {
    BackHandler { onDismiss() }
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false)) {
        var scale by remember(file.absolutePath) { mutableFloatStateOf(1f) }
        var offset by remember(file.absolutePath) {
            mutableStateOf(Offset.Zero) }
        val state = rememberTransformableState { zoom, pan, _ ->
            scale = (scale * zoom).coerceIn(1f, 5f)
            offset = if (scale <= 1.01f) Offset.Zero else offset + pan
        }
        val bmp = remember(file.absolutePath) {
            try {
                val opts = BitmapFactory.Options()
                    .apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                opts.inSampleSize = maxOf(1,
                    maxOf(opts.outWidth, opts.outHeight) / 2048)
                opts.inJustDecodeBounds = false
                BitmapFactory.decodeFile(file.absolutePath, opts)
            } catch (e: Throwable) { null }
        }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (bmp != null) Image(bmp.asImageBitmap(), file.name,
                Modifier.fillMaxSize()
                    .pointerInput(file.absolutePath) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1.01f) {
                                scale = 1f; offset = Offset.Zero
                            } else scale = 2.5f
                        })
                    }
                    .transformable(state)
                    .graphicsLayer(scaleX = scale, scaleY = scale,
                        translationX = offset.x, translationY = offset.y),
                contentScale = ContentScale.Fit)
            else Text("تعذّر فتح الصورة", color = Bone,
                modifier = Modifier.align(Alignment.Center))
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 6.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, "إغلاق الصورة", tint = Color.White)
                }
                Text(file.name, color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onSave) {
                    Icon(Icons.Filled.Download, "حفظ بالمعرض",
                        tint = Color.White)
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, "مشاركة الصورة",
                        tint = Color.White)
                }
            }
            if (scale <= 1.01f) Text("قرّب بإصبعين أو انقر مرتين للتكبير",
                color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 18.dp))
        }
    }
}

/* ---------------- long-press menu (item 6) ---------------- */

@Composable
private fun Crow162MenuRow(icon: ImageVector, label: String,
                           danger: Boolean = false,
                           onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }
        .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, label,
            tint = if (danger) Color(0xFFFF6B81) else Color(0xFFE8E4D8),
            modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = if (danger) Color(0xFFFF6B81)
            else Color(0xFFE8E4D8), fontSize = 16.sp,
            modifier = Modifier.weight(1f))
    }
}

@Composable
fun Crow162LongPressMenu(mine: Boolean, hasText: Boolean,
                         hasFile: Boolean, currentReaction: String,
                         onDismiss: () -> Unit,
                         onReact: (String) -> Unit,
                         onReply: () -> Unit, onWrong: () -> Unit,
                         onCopy: () -> Unit, onSelect: () -> Unit,
                         onShare: () -> Unit, onSaveFile: () -> Unit,
                         onOpenFile: () -> Unit,
                         onShareFile: () -> Unit) {
    var more by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(
            LocalLayoutDirection provides LayoutDirection.Rtl) {
            Box(Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable { onDismiss() },
                contentAlignment = Alignment.Center) {
                Column(Modifier.widthIn(max = 340.dp)
                    .fillMaxWidth(0.88f)
                    .clickable(enabled = false) {},
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    // Circular dark reaction pill, Muse-style.
                    Row(Modifier.clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF2C2C30))
                        .border(1.dp, Color(0xFF3D3D44),
                            RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        listOf("👍", "❤️", "😂", "😮", "😢", "🙏")
                            .forEach { e ->
                                Box(Modifier.size(44.dp)
                                    .clip(CircleShape)
                                    .background(if (e == currentReaction)
                                        Color(0xFF45454E)
                                        else Color.Transparent)
                                    .clickable { onReact(e); onDismiss() },
                                    contentAlignment = Alignment.Center) {
                                    CrowEmojiText(e, 26)
                                }
                            }
                        Box(Modifier.size(44.dp).clip(CircleShape)
                            .background(Color(0xFF3A3A42))
                            .clickable { more = !more },
                            contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Add, "تفاعلات أكثر",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp))
                        }
                    }
                    if (more) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF2C2C30))
                            .border(1.dp, Color(0xFF3D3D44),
                                RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement =
                                Arrangement.spacedBy(2.dp)) {
                            listOf("🔥", "🩸", "👏", "🎉", "😍", "🤔")
                                .forEach { e ->
                                    Box(Modifier.size(44.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (e == currentReaction)
                                                Color(0xFF45454E)
                                            else Color.Transparent)
                                        .clickable {
                                            onReact(e); onDismiss() },
                                        contentAlignment =
                                            Alignment.Center) {
                                        CrowEmojiText(e, 26)
                                    }
                                }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF2C2C30))
                        .border(1.dp, Color(0xFF3D3D44),
                            RoundedCornerShape(24.dp))
                        .padding(vertical = 6.dp)) {
                        Crow162MenuRow(Icons.Filled.Reply, "رد") {
                            onDismiss(); onReply() }
                        if (!mine) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.ThumbDown, "غلط",
                                danger = true) { onDismiss(); onWrong() }
                        }
                        if (hasText) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.ContentCopy,
                                "نسخ") { onDismiss(); onCopy() }
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.SelectAll,
                                "تحديد") { onDismiss(); onSelect() }
                        }
                        HorizontalDivider(
                            color = Color.White.copy(alpha = 0.07f),
                            modifier = Modifier.padding(horizontal = 18.dp))
                        Crow162MenuRow(Icons.Filled.Share, "مشاركة") {
                            onDismiss(); onShare() }
                        if (hasFile) {
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.Download,
                                "حفظ الملف") { onDismiss(); onSaveFile() }
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.FolderOpen,
                                "فتح الملف") { onDismiss(); onOpenFile() }
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.07f),
                                modifier = Modifier.padding(
                                    horizontal = 18.dp))
                            Crow162MenuRow(Icons.Filled.Share,
                                "مشاركة الملف") {
                                onDismiss(); onShareFile() }
                        }
                    }
                }
            }
        }
    }
}

/* ---------------- luxury settings section (item 4) ---------------- */

/**
 * Collapsible settings card. Content stays composed while collapsed
 * (clipped to zero height) so half-typed fields and remember-state
 * inside a section are never lost by folding it.
 */
@Composable
fun Crow162SettingsSection(emoji: String, title: String, desc: String,
                           initiallyExpanded: Boolean = false,
                           content: @Composable ColumnScope.() -> Unit) {
    var expanded by remember(title) { mutableStateOf(initiallyExpanded) }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .animateContentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(Panel)
            .border(1.dp, Color(0xFF3A1220), RoundedCornerShape(20.dp))) {
            Row(Modifier.fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape)
                    .background(Color(0xFF2A0E18))
                    .border(1.dp, Blood.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    CrowEmojiText(emoji, 21)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Bone, fontSize = 16.sp,
                        fontWeight = FontWeight.Bold)
                    if (desc.isNotBlank()) Text(desc, color = Dim,
                        fontSize = 12.sp, lineHeight = 16.sp,
                        maxLines = if (expanded) 3 else 2,
                        overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Filled.KeyboardArrowDown,
                    if (expanded) "طي القسم" else "فتح القسم", tint = Dim,
                    modifier = Modifier.size(24.dp)
                        .rotate(if (expanded) 180f else 0f))
            }
            Box(if (expanded) Modifier.fillMaxWidth()
                else Modifier.fillMaxWidth().height(0.dp)
                    .clipToBounds().alpha(0f)) {
                Column(Modifier.fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 16.dp),
                    content = content)
            }
        }
    }
}
