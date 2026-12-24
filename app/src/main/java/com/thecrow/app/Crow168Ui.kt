package com.thecrow.app

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.io.File

/**
 * 1.68 full-screen media stage (Aram's reference): pure black,
 * media centred with rounded corners, floating circular controls
 * — share pill, save, close — in crow blood-glass style, keeping
 * exactly our existing functions.
 */
@Composable
fun Crow168ViewerTopBar(name: String, onDismiss: () -> Unit,
                        onSave: () -> Unit, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        // Share pill (like the reference), our share function.
        Row(Modifier.clip(RoundedCornerShape(999.dp))
            .background(Color(0xFF17171F).copy(alpha = 0.88f))
            .border(1.dp, Blood.copy(alpha = 0.45f),
                RoundedCornerShape(999.dp))
            .clickable { onShare() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Share, "مشاركة", tint = Bone,
                modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
            Text("مشاركة", color = Bone, fontSize = 13.sp,
                fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(42.dp).clip(CircleShape)
            .background(Color(0xFF17171F).copy(alpha = 0.88f))
            .border(1.dp, Blood.copy(alpha = 0.45f), CircleShape)
            .clickable { onSave() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Download, "حفظ بالمعرض", tint = Bone,
                modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.weight(1f))
        Text(name, color = Bone.copy(alpha = 0.65f), fontSize = 11.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
                .padding(horizontal = 8.dp))
        Box(Modifier.size(42.dp).clip(CircleShape)
            .background(Color(0xFF17171F).copy(alpha = 0.88f))
            .border(1.dp, Blood.copy(alpha = 0.45f), CircleShape)
            .clickable { onDismiss() },
            contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, "إغلاق", tint = Bone,
                modifier = Modifier.size(20.dp))
        }
    }
}

/** Full-screen video stage, same style; tap toggles play/pause. */
@Composable
fun Crow168VideoViewer(file: File, onDismiss: () -> Unit,
                       onSave: () -> Unit, onShare: () -> Unit) {
    BackHandler { onDismiss() }
    Dialog(onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false)) {
        var playing by remember(file.absolutePath) {
            mutableStateOf(true) }
        var player by remember { mutableStateOf<VideoView?>(null) }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AndroidView(factory = { c ->
                VideoView(c).apply {
                    player = this
                    setVideoPath(file.absolutePath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = true
                        try { mp.setVolume(1f, 1f) } catch (e: Throwable) {}
                        start()
                    }
                    setOnClickListener {
                        if (isPlaying) { pause(); playing = false }
                        else { start(); playing = true }
                    }
                }
            }, modifier = Modifier.fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 84.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(1.dp, Blood.copy(alpha = 0.35f),
                    RoundedCornerShape(26.dp)))
            Crow168ViewerTopBar(file.name, onDismiss, onSave, onShare)
            Box(Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 22.dp).size(56.dp).clip(CircleShape)
                .background(Blood.copy(alpha = 0.92f))
                .border(1.dp, Color.White.copy(alpha = 0.35f),
                    CircleShape)
                .clickable {
                    val p = player
                    if (p != null) {
                        if (p.isPlaying) { p.pause(); playing = false }
                        else { p.start(); playing = true }
                    }
                }, contentAlignment = Alignment.Center) {
                Icon(if (playing) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                    if (playing) "إيقاف" else "تشغيل",
                    tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/** Save a video to the gallery as a video (not as an image). */
fun crow168SaveVideo(ctx: Context, f: File) {
    try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= 29)
                put(MediaStore.Video.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_MOVIES + "/Crow Agent")
        }
        val uri = ctx.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: return
        ctx.contentResolver.openOutputStream(uri)?.use { out ->
            f.inputStream().use { it.copyTo(out) }
        }
    } catch (e: Throwable) { logHandledError(ctx, "save-video", e) }
}
