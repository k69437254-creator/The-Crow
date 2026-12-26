package com.thecrow.app

import android.content.Context
import android.graphics.BitmapFactory
import android.view.Gravity
import android.widget.TextView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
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

/* ---- unified local emoji artwork renderer (1.94) ----
 * آرام asked for the original Apple Color Emoji artwork inside
 * chat/reactions only. Source inspection (2026-12-25):
 * lzcapp/Emoji-PNG (Apple Emoji/PNG, 160x160, extracted from the
 * font, sourced from Keinta15/Magisk-iOS-Emoji) carries NO
 * licence for the artwork; Magisk-iOS-Emoji and
 * PoomSmart/EmojiFonts are MIT for their scripts/module only —
 * neither grants rights to Apple's copyrighted emoji artwork,
 * and EmojiFonts itself requires copying Apple's font from your
 * own macOS/iOS. So Apple artwork is NOT embedded/redistributed
 * here. Instead the renderer is unified and pack-ready: a
 * locally supplied, licensed PNG pack under assets/emoji/
 * (uXXXX.png / uXXXX_YYYY.png naming, full sequence first, then
 * without VS16, then base) is rendered as inline Compose images
 * in chat text, the long-press reaction bar and reaction badges
 * — and nowhere else. With no pack present the bundled open
 * Noto font remains the honest fallback. Unicode is always
 * stored/displayed as the original text; only rendering swaps.
 */

data class CrowEmojiSegment(val text: String, val isEmoji: Boolean)

/** Emoji sequence segmentation: ZWJ chains, skin tones, VS16,
 *  regional-indicator flags, keycaps and family sequences stay
 *  one segment. Pure. */
fun crow194EmojiSegments(text: String): List<CrowEmojiSegment> {
    val out = mutableListOf<CrowEmojiSegment>()
    val plain = StringBuilder()
    fun flush() {
        if (plain.isNotEmpty()) {
            out += CrowEmojiSegment(plain.toString(), false)
            plain.clear() } }
    fun isEmojiBase(cp: Int) =
        cp in 0x1F000..0x1FAFF || cp in 0x2600..0x27BF ||
            cp == 0x2764 || cp == 0x2B50 || cp == 0x203C ||
            cp == 0x2049 || cp == 0x3030 || cp == 0x303D ||
            cp == 0x3297 || cp == 0x3299
    var i = 0
    while (i < text.length) {
        val cp = Character.codePointAt(text, i)
        val next = i + Character.charCount(cp)
        val keycap = (cp in 0x30..0x39 || cp == 0x23 || cp == 0x2A) &&
            next < text.length &&
            (text[next] == '\uFE0F' || text[next] == '\u20E3')
        if (!isEmojiBase(cp) && !keycap) {
            plain.appendCodePoint(cp); i = next; continue }
        flush()
        val seg = StringBuilder()
        var j = i
        while (j < text.length) {
            val c = Character.codePointAt(text, j)
            seg.appendCodePoint(c)
            j += Character.charCount(c)
            // Absorb modifiers / VS16 / keycap / ZWJ + next base,
            // and the second regional indicator of a flag.
            var absorbed = true
            while (absorbed && j < text.length) {
                absorbed = false
                val n = Character.codePointAt(text, j)
                when {
                    n == 0xFE0F || n == 0x20E3 ||
                        n in 0x1F3FB..0x1F3FF -> {
                        seg.appendCodePoint(n)
                        j += Character.charCount(n); absorbed = true }
                    n == 0x200D && j + 1 < text.length -> {
                        seg.appendCodePoint(n); j += 1
                        val b = Character.codePointAt(text, j)
                        seg.appendCodePoint(b)
                        j += Character.charCount(b); absorbed = true }
                    c in 0x1F1E6..0x1F1FF &&
                        n in 0x1F1E6..0x1F1FF &&
                        seg.codePointCount(0, seg.length) == 1 -> {
                        seg.appendCodePoint(n)
                        j += Character.charCount(n); absorbed = true }
                }
            }
            break
        }
        out += CrowEmojiSegment(seg.toString(), true)
        i = j
    }
    flush()
    return out
}

/** Asset file candidates for one emoji sequence, most specific
 *  first. Never assumes a file name equals the Unicode without
 *  trying the documented variants. Pure. */
fun crow194EmojiAssetCandidates(sequence: String): List<String> {
    val cps = mutableListOf<Int>()
    var i = 0
    while (i < sequence.length) {
        val cp = Character.codePointAt(sequence, i)
        cps += cp; i += Character.charCount(cp) }
    fun name(list: List<Int>) = "emoji/u" + list.joinToString("_") {
        it.toString(16).uppercase() } + ".png"
    val out = linkedSetOf<String>()
    out += name(cps)
    val noVs = cps.filter { it != 0xFE0F }
    if (noVs != cps) out += name(noVs)
    if (cps.size > 1) out += name(listOf(cps.first()))
    return out.toList()
}

private val crow194EmojiBitmapCache =
    android.util.LruCache<String, android.graphics.Bitmap>(128)
private val crow194EmojiMissing = mutableSetOf<String>()

/** Decoded local artwork for a sequence, or null (fallback). */
fun crow194EmojiBitmap(ctx: Context,
                       sequence: String): android.graphics.Bitmap? {
    for (path in crow194EmojiAssetCandidates(sequence)) {
        crow194EmojiBitmapCache.get(path)?.let { return it }
        if (path in crow194EmojiMissing) continue
        try {
            ctx.assets.open(path).use { input ->
                val bmp = BitmapFactory.decodeStream(input)
                if (bmp != null) {
                    crow194EmojiBitmapCache.put(path, bmp)
                    return bmp } }
            crow194EmojiMissing += path
        } catch (e: Throwable) { crow194EmojiMissing += path }
    }
    return null
}

/** One emoji (or short run): local artwork image when a licensed
 *  pack provides it, else the bundled open font. Chat only. */
@Composable
fun CrowEmojiText(text: String, sizeSp: Int = 22) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { crow162InitEmoji(ctx) }
    val segments = remember(text) { crow194EmojiSegments(text) }
    val single = segments.singleOrNull { it.isEmoji }
    val bmp = remember(text) {
        single?.let { crow194EmojiBitmap(ctx, it.text) } }
    if (bmp != null) {
        Image(bitmap = bmp.asImageBitmap(), contentDescription = text,
            modifier = Modifier.size(sizeSp.dp),
            contentScale = ContentScale.Fit)
        return
    }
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

/** Plain message paragraph: emoji render as inline local artwork
 *  when a licensed pack provides them (RTL/LTR, wrapping and the
 *  original Unicode preserved); otherwise the bundled open font
 *  paragraph exactly as before. */
@Composable
fun Crow162EmojiParagraph(text: String, color: Color, sizeSp: Int = 15,
                          lineHeightSp: Int = 22, rtl: Boolean = true) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { crow162InitEmoji(ctx) }
    val segments = remember(text) { crow194EmojiSegments(text) }
    val bitmaps = remember(text) {
        segments.filter { it.isEmoji }.associate {
            it.text to crow194EmojiBitmap(ctx, it.text) } }
    if (bitmaps.values.all { it == null }) {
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
            tv.textDirection = if (rtl)
                android.view.View.TEXT_DIRECTION_RTL
                else android.view.View.TEXT_DIRECTION_LTR
            tv.setLineSpacing(0f,
                lineHeightSp.toFloat() / sizeSp.toFloat())
            tv.text = crow162Process(text)
        }, modifier = Modifier.fillMaxWidth())
        return
    }
    val annotated = remember(text) {
        buildAnnotatedString {
            segments.forEach { seg ->
                if (seg.isEmoji && bitmaps[seg.text] != null)
                    appendInlineContent(seg.text, seg.text)
                else append(seg.text) } } }
    val inline = remember(text) {
        bitmaps.filterValues { it != null }.mapValues { (seq, bmp) ->
            InlineTextContent(
                Placeholder(1.15.em, 1.15.em,
                    PlaceholderVerticalAlign.TextCenter)) {
                Image(bitmap = bmp!!.asImageBitmap(),
                    contentDescription = seq,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit) } } }
    CompositionLocalProvider(
        LocalLayoutDirection provides
            if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Text(annotated, inlineContent = inline, color = color,
            fontSize = sizeSp.sp, lineHeight = lineHeightSp.sp,
            modifier = Modifier.fillMaxWidth())
    }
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
        // 1.68: full-screen media stage like Aram's reference —
        // pure black, the image centred with rounded corners,
        // floating circular controls; our own save/share/close
        // functions kept, in crow blood-glass style.
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (bmp != null) Image(bmp.asImageBitmap(), file.name,
                Modifier.fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 84.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(1.dp, Blood.copy(alpha = 0.35f),
                        RoundedCornerShape(26.dp))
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
            Crow168ViewerTopBar(file.name, onDismiss, onSave, onShare)
            if (scale <= 1.01f) Box(
                Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 22.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF17171F).copy(alpha = 0.85f))
                    .border(1.dp, Blood.copy(alpha = 0.40f),
                        RoundedCornerShape(999.dp))
                    .padding(horizontal = 16.dp, vertical = 9.dp)) {
                Text("قرّب بإصبعين أو انقر مرتين للتكبير",
                    color = Bone.copy(alpha = 0.85f), fontSize = 11.5.sp)
            }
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
                         onWrong: () -> Unit,
                         onCopy: () -> Unit, onSelect: () -> Unit,
                         onSaveFile: () -> Unit,
                         onOpenFile: () -> Unit) {
    var more by remember { mutableStateOf(false) }
    // 1.64: non-focusable Popup, NOT a Dialog window — opening the
    // options while Crow works must never steal window focus from
    // his live computer/browser or stop/silence his work. Reply is
    // swipe-left on the bubble; share row removed (آرام's order).
    Popup(alignment = Alignment.Center,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false,
            dismissOnBackPress = true, dismissOnClickOutside = true)) {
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
                        if (!mine) {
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
    // 1.99.58 (آرام screenshot): every settings section is
    // CLOSED on entry; he opens it himself. Never auto-open.
    var expanded by remember(title) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(title) {
        expanded = false }
    // 1.99.58 (آرام): luxurious crow opening effect — the
    // card springs open, blood glow deepens, the arrow
    // turns, a crimson sheen sweeps the header line and
    // the content rises in. Closing folds it back calmly.
    val openProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.82f,
            stiffness = 260f),
        label = "crow19958section")
    // 1.75: even more luxurious — real drawn artwork instead of the
    // emoji glyph, travelling red sheen around the border, deeper
    // blood-glass; «اسمك»/«عقل الغراب» get a hero treatment (bigger
    // artwork medallion, larger title, blood accent). Same
    // sections/fields/functions; appearance only.
    val hero = crow193HeroSection(title)
    // 1.79: static settings card — fixed sheen.
    val sheenPhase = CROW179_STATIC_PHASE
    val radius = RoundedCornerShape(CROW174_CARD_RADIUS_DP.dp)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)
            .animateContentSize(
                animationSpec = spring(dampingRatio = 0.86f,
                    stiffness = 300f))
            .shadow((6f + 9f * openProgress).dp, radius,
                ambientColor = Blood.copy(alpha = 0.40f),
                spotColor = Blood.copy(alpha = 0.40f))
            .clip(radius)
            .background(crow174CardBrush(expanded))
            .border((1f + openProgress).dp,
                Blood.copy(alpha = 0.38f + 0.52f * openProgress),
                radius)
            // 1.93 (item 17): the composer's travelling red line
            // around every settings card frame.
            .then(rememberCrow193TravellingBorder(
                CROW174_CARD_RADIUS_DP))
            // 1.80: even more luxurious — double blood frame.
            .crow180LuxuryFrame(CROW174_CARD_RADIUS_DP)) {
            Row(Modifier.fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically) {
                // 1.80: real picture artwork 100% in a framed
                // medallion — no emoji glyph on this screen.
                // 1.93 (items 1-11): آرام's chosen picture for
                // this slot, redrawn fused into Crow's design.
                if (crow193IconKind(title, emoji) == "github")
                    Crow180ArtMedallion(emoji, if (hero) 64 else 58,
                        if (hero) 52 else 47,
                        crow174RingAlpha(expanded))
                else Crow193IconMedallion(
                    crow193IconKind(title, emoji),
                    if (hero) 64 else 58, if (hero) 52 else 47,
                    crow174RingAlpha(expanded))
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = Bone,
                        fontSize = if (hero) 18.5.sp else 16.5.sp,
                        fontWeight = FontWeight.Bold)
                    run {
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.width(if (hero) 46.dp else 34.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Brush.horizontalGradient(listOf(
                                Color(0xFFFF5C74), Blood,
                                Color.Transparent))))
                    }
                    if (desc.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(desc, color = Dim,
                            fontSize = 12.sp, lineHeight = 16.sp,
                            maxLines = if (expanded) 3 else 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(34.dp).clip(CircleShape)
                    .background(if (expanded) Blood.copy(alpha = 0.28f)
                        else Color(0xFF12060D).copy(alpha = 0.7f))
                    .border(1.dp, Blood.copy(alpha =
                        crow174RingAlpha(expanded)), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.KeyboardArrowDown,
                        if (expanded) "طي القسم" else "فتح القسم",
                        tint = if (expanded) Color(0xFFE8A0B0) else Dim,
                        modifier = Modifier.size(21.dp)
                            .rotate(180f * openProgress)
                            .graphicsLayer {
                                val sc = 1f + 0.18f *
                                    openProgress
                                scaleX = sc; scaleY = sc })
                }
            }
            Box(if (expanded) Modifier.fillMaxWidth()
                    .alpha(0.25f + 0.75f * openProgress)
                    .graphicsLayer {
                        translationY = (1f - openProgress) *
                            26f
                        val sc = 0.985f + 0.015f *
                            openProgress
                        scaleX = sc; scaleY = sc }
                else Modifier.fillMaxWidth().height(0.dp)
                    .clipToBounds().alpha(0f)) {
                Column(Modifier.fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 16.dp)) {
                    HorizontalDivider(
                        color = Blood.copy(alpha = 0.35f),
                        modifier = Modifier.padding(bottom = 14.dp))
                    content()
                }
            }
        }
    }
}
