package com.thecrow.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfRenderer
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.URLEncoder
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class CreatedMedia(val file: File, val kind: String, val note: String)

/** Free no-key image endpoint (Pollinations Classic, sana model, 768px). */
fun freeImageUrl(prompt: String, seed: Int): String {
    val q = URLEncoder.encode(prompt.ifBlank { "a black crow under a red moon" }, "UTF-8")
        .replace("+", "%20")
    return "https://image.pollinations.ai/prompt/$q?width=768&height=768&seed=$seed&nologo=true&private=true&safe=true"
}

/**
 * Real media creation inside the chat. Image generation uses the free no-key
 * Pollinations service, with an honest local artwork fallback when unreachable.
 * Video is a real MP4 encoded with MediaCodec; audio is real TTS (or a synth
 * fallback); files are written into الغراب's workspace. Nothing is claimed
 * without an actual file.
 */
object CrowMedia {
    private fun outDir(store: CrowStore): File =
        File(store.computer, "workspace/output").apply { mkdirs() }

    private fun unique(store: CrowStore, base: String, ext: String): File =
        File(outDir(store), "${base}_${System.currentTimeMillis()}.$ext")

    // ---------- image ----------
    /**
     * Real generated image only. No caption/name is drawn on it and no
     * service description is attached; if the free service does not answer
     * after retries this throws honestly instead of faking a local drawing.
     */
    suspend fun createImage(store: CrowStore, prompt: String): CreatedMedia {
        val f = fetchGeneratedImage(store, prompt, 768)
            ?: throw IllegalStateException(
                "ما كدرت أولّد صورة مطابقة لطلبك هسه رغم إعادة المحاولة والتحقق. جرّب بعد شوية أو صِفها بصياغة ثانية.")
        return CreatedMedia(f, "image", "")
    }

    /**
     * Verified generation: English prompt pipeline, on-device ML Kit label
     * check against the requested subject, regenerate on mismatch (the old
     * raw-Arabic prompt is what returned a woman for "بقرة"). The service
     * mark strip is cropped off; nothing is delivered unverified when the
     * subject is checkable.
     */
    suspend fun fetchGeneratedImage(store: CrowStore, prompt: String, size: Int): File? {
        val en = englishPrompt(prompt)
        var best: File? = null
        repeat(6) { attempt ->
            try {
                val variant = if (attempt == 0) en else
                    en + ", different composition, subject unmistakably a " +
                        (knownSubjectEn(en) ?: "main subject")
                val bmp = generatedBitmapAttempt(store, variant, size, attempt)
                if (bmp != null) {
                    val cropped = cropMarkStrip(bmp)
                    val labels = labelBitmap(cropped)
                    val f = unique(store, "crow_image", "jpg")
                    withContext(Dispatchers.IO) {
                        f.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    }
                    if (f.length() > 0) {
                        if (labelsMatchSubject(labels, en)) {
                            store.rememberVisual("صورة مولدة", "$prompt — ${labels.take(5).joinToString()}")
                            if (best != null && best != f) best?.delete()
                            return f
                        }
                        if (best == null) best = f else f.delete()
                        store.recordLesson("صورة مولدة لا تطابق الطلب: ${prompt.take(60)}",
                            "الوسوم: ${labels.take(6).joinToString()}",
                            "بدّل مزود التوليد ووصفاً إنجليزياً أدق وتحقق بالوسوم قبل الإرسال")
                    }
                }
                if (attempt < 5) delay(2000)
            } catch (e: Throwable) { if (attempt < 5) delay(3000) }
        }
        // Checkable subject never verified -> honest failure, no wrong image.
        if (knownSubjectEn(en) != null) { best?.delete(); return null }
        return best
    }

    /** Crop the bottom strip where the free service stamps its mark. */
    fun cropMarkStrip(bmp: Bitmap): Bitmap {
        val cut = (bmp.height * 0.08f).toInt().coerceAtLeast(24)
        if (bmp.height - cut < 64) return bmp
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height - cut)
    }

    /** On-device ML Kit image labels (real vision, no key, no hallucination). */
    suspend fun labelBitmap(bmp: Bitmap): List<String> = try {
        val labeler = ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.45f).build())
        val labels = suspendCancellableCoroutine<List<String>> { cont ->
            labeler.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { list ->
                    if (cont.isActive) cont.resume(
                        list.sortedByDescending { it.confidence }
                            .map { "${it.text} ${(it.confidence * 100).toInt()}%" })
                }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }
        try { labeler.close() } catch (e: Throwable) {}
        labels
    } catch (e: Throwable) { emptyList() }

    /** Seeded bloody crow artwork; the prompt shapes colours/splatter and is captioned. */
    fun drawArtwork(prompt: String, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rnd = Random(prompt.hashCode().toLong())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // vertical gradient sky
        for (y in 0 until size step 4) {
            val t = y.toFloat() / size
            p.color = AColor.rgb((11 + 22 * t).toInt(), (5 + 3 * t).toInt(), (7 + 6 * t).toInt())
            c.drawRect(0f, y.toFloat(), size.toFloat(), y + 4f, p)
        }
        // blood moon
        p.color = AColor.rgb(140, 12, 38)
        c.drawCircle(size * 0.72f, size * 0.26f, size * 0.17f, p)
        p.color = AColor.rgb(196, 15, 49)
        c.drawCircle(size * 0.72f, size * 0.26f, size * 0.145f, p)
        // splatter + drips
        repeat(160) {
            p.color = AColor.argb(60 + rnd.nextInt(150), 120 + rnd.nextInt(80), 8, 28)
            c.drawCircle(rnd.nextFloat() * size, rnd.nextFloat() * size, 2f + rnd.nextFloat() * 9f, p)
        }
        repeat(16) {
            val x = rnd.nextFloat() * size; val len = size * (0.05f + rnd.nextFloat() * 0.22f)
            p.color = AColor.argb(170, 142, 12, 38); p.strokeWidth = 3f + rnd.nextFloat() * 4f
            c.drawLine(x, 0f, x, len, p)
            c.drawCircle(x, len, 5f + rnd.nextFloat() * 6f, p)
        }
        drawCrow(c, size * 0.5f, size * 0.52f, size * 0.62f)
        return bmp
    }

    private fun drawCrow(c: Canvas, cx: Float, cy: Float, s: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AColor.rgb(5, 5, 8) }
        val body = Path().apply {
            moveTo(cx - s * 0.34f, cy + s * 0.34f)
            cubicTo(cx - s * 0.44f, cy - s * 0.05f, cx - s * 0.12f, cy - s * 0.38f, cx + s * 0.14f, cy - s * 0.40f)
            cubicTo(cx + s * 0.40f, cy - s * 0.42f, cx + s * 0.48f, cy - s * 0.10f, cx + s * 0.36f, cy + s * 0.16f)
            cubicTo(cx + s * 0.22f, cy + s * 0.44f, cx - s * 0.18f, cy + s * 0.50f, cx - s * 0.34f, cy + s * 0.34f)
            close()
        }
        c.drawPath(body, p)
        c.drawCircle(cx + s * 0.24f, cy - s * 0.34f, s * 0.17f, p) // head
        val beak = Path().apply {
            moveTo(cx + s * 0.36f, cy - s * 0.40f); lineTo(cx + s * 0.62f, cy - s * 0.28f)
            lineTo(cx + s * 0.36f, cy - s * 0.22f); close()
        }
        p.color = AColor.rgb(58, 58, 72); c.drawPath(beak, p)
        // wing
        val wing = Path().apply {
            moveTo(cx - s * 0.20f, cy - s * 0.10f)
            cubicTo(cx + s * 0.05f, cy - s * 0.22f, cx + s * 0.22f, cy + s * 0.05f, cx + s * 0.05f, cy + s * 0.30f)
            cubicTo(cx - s * 0.12f, cy + s * 0.18f, cx - s * 0.22f, cy + s * 0.02f, cx - s * 0.20f, cy - s * 0.10f)
            close()
        }
        p.color = AColor.rgb(18, 18, 28); c.drawPath(wing, p)
        // scar + red eye + blood drop
        p.color = AColor.rgb(196, 15, 49); p.strokeWidth = s * 0.022f
        c.drawLine(cx + s * 0.16f, cy - s * 0.48f, cx + s * 0.30f, cy - s * 0.20f, p)
        p.style = Paint.Style.FILL
        c.drawCircle(cx + s * 0.25f, cy - s * 0.35f, s * 0.032f, p)
        c.drawCircle(cx + s * 0.28f, cy - s * 0.12f, s * 0.026f, p)
    }

    private fun wrap(text: String, width: Int): List<String> {
        val out = mutableListOf<String>(); var line = ""
        for (w in text.split(Regex("\\s+"))) {
            if ((line + " " + w).trim().length > width && line.isNotBlank()) { out.add(line.trim()); line = w }
            else line = (line + " " + w).trim()
        }
        if (line.isNotBlank()) out.add(line)
        return out.ifEmpty { listOf("") }
    }

    // ---------- video (real MP4 from AI-generated frames) ----------
    /**
     * Real video inside the chat: AI-generated keyframes of the requested
     * subject (free no-key service) animated with pan/zoom and crossfades,
     * encoded as MP4. If generation fails this throws honestly — no local
     * crow drawing is passed off as the requested video.
     */
    suspend fun createVideo(store: CrowStore, prompt: String): CreatedMedia {
        val en = englishPrompt(prompt)
        val scenes = listOf(
            "$en, cinematic wide shot, dramatic lighting, motion scene",
            "$en, close-up detail, cinematic, motion scene",
            "$en, different angle, golden hour, cinematic, motion scene")
        val frames = mutableListOf<Bitmap>()
        for (scene in scenes) {
            val f = fetchGeneratedImage(store, scene, 640)
            if (f != null) BitmapFactory.decodeFile(f.absolutePath)?.let { frames.add(it) }
            if (frames.size >= 2 && f == null) break
        }
        if (frames.isEmpty()) throw IllegalStateException(
            "ما كدرت أولّد إطارات فيديو مطابقة لطلبك هسه رغم التحقق وإعادة المحاولة. جرّب بعد شوية.")
        return withContext(Dispatchers.IO) { encodeVideo(store, frames) }
    }

    private fun encodeVideo(store: CrowStore, frames: List<Bitmap>): CreatedMedia {
        val f = unique(store, "crow_video", "mp4")
        val w = 640; val h = 640; val fps = 24; val secondsPerScene = 2
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_500_000)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        val surface = codec.createInputSurface()
        codec.start()
        val muxer = MediaMuxer(f.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var track = -1; var muxerStarted = false
        val info = MediaCodec.BufferInfo()
        fun drain(end: Boolean) {
            while (true) {
                val idx = codec.dequeueOutputBuffer(info, if (end) 10_000 else 0)
                when {
                    idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        track = muxer.addTrack(codec.outputFormat); muxer.start(); muxerStarted = true
                    }
                    idx >= 0 -> {
                        val buf = codec.getOutputBuffer(idx)
                        if (buf != null && muxerStarted && info.size > 0 &&
                            (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                            buf.position(info.offset); buf.limit(info.offset + info.size)
                            muxer.writeSampleData(track, buf, info)
                        }
                        codec.releaseOutputBuffer(idx, false)
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                    }
                    else -> return
                }
            }
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val total = fps * secondsPerScene * frames.size
        val fadeFrames = fps / 2
        for (frame in 0 until total) {
            val scene = minOf(frame / (fps * secondsPerScene), frames.size - 1)
            val local = frame - scene * fps * secondsPerScene
            val t = local.toFloat() / (fps * secondsPerScene)
            val canvas = surface.lockCanvas(null)
            try {
                canvas.drawColor(AColor.BLACK)
                drawKenBurns(canvas, frames[scene], w, h, t, paint, 255)
                // crossfade into the next scene
                if (scene + 1 < frames.size && local >= fps * secondsPerScene - fadeFrames) {
                    val a = ((local - (fps * secondsPerScene - fadeFrames)).toFloat() / fadeFrames * 255).toInt()
                    drawKenBurns(canvas, frames[scene + 1], w, h, 0f, paint, a.coerceIn(0, 255))
                }
            } finally { surface.unlockCanvasAndPost(canvas) }
            drain(false)
            Thread.sleep(1000L / fps / 2)
        }
        codec.signalEndOfInputStream()
        drain(true)
        codec.stop(); codec.release(); surface.release()
        if (muxerStarted) muxer.stop()
        muxer.release()
        if (!f.exists() || f.length() < 1000)
            throw IllegalStateException("تعذّر ترميز الفيديو على هذا الجهاز.")
        return CreatedMedia(f, "video", "")
    }

    private fun drawKenBurns(c: Canvas, bmp: Bitmap, w: Int, h: Int, t: Float,
                             paint: Paint, alpha: Int) {
        val zoom = 1.08f + 0.14f * t
        val scale = maxOf(w.toFloat() / bmp.width, h.toFloat() / bmp.height) * zoom
        val dw = bmp.width * scale; val dh = bmp.height * scale
        val dx = (w - dw) / 2f + (t - 0.5f) * w * 0.05f
        val dy = (h - dh) / 2f
        paint.alpha = alpha
        c.drawBitmap(bmp, null, RectF(dx, dy, dx + dw, dy + dh), paint)
        paint.alpha = 255
    }

    // ---------- audio (real TTS file, synth fallback) ----------
    suspend fun createAudio(store: CrowStore, text: String): CreatedMedia {
        // 1.40: Iraqi voice — dialect-normalized text, ar-IQ voice
        // first, then any Arabic voice, honest fallback after.
        val spoken = crow140IraqiSpeechText(crow150IraqiRephrase(text)).take(600)
        val f = unique(store, "crow_voice", "wav")
        val ok = withTimeoutOrNull(40_000) {
            suspendCancellableCoroutine<Boolean> { cont ->
                var tts: TextToSpeech? = null
                tts = TextToSpeech(store.appContext) { status ->
                    if (status != TextToSpeech.SUCCESS) { if (cont.isActive) cont.resume(false); return@TextToSpeech }
                    var ar = tts?.setLanguage(Locale("ar", "IQ"))
                    if (ar == TextToSpeech.LANG_MISSING_DATA ||
                        ar == TextToSpeech.LANG_NOT_SUPPORTED)
                        ar = tts?.setLanguage(Locale("ar"))
                    if (ar == TextToSpeech.LANG_MISSING_DATA ||
                        ar == TextToSpeech.LANG_NOT_SUPPORTED)
                        tts?.language = Locale.getDefault()
                    tts?.setPitch(0.72f); tts?.setSpeechRate(0.92f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) { tts?.shutdown(); if (cont.isActive) cont.resume(true) }
                        @Deprecated("deprecated") override fun onError(id: String?) {
                            tts?.shutdown(); if (cont.isActive) cont.resume(false)
                        }
                    })
                    val r = tts?.synthesizeToFile(spoken, Bundle(), f, "crow_voice")
                    if (r != TextToSpeech.SUCCESS) { tts?.shutdown(); if (cont.isActive) cont.resume(false) }
                }
                cont.invokeOnCancellation { tts?.shutdown() }
            }
        } ?: false
        if (ok && f.exists() && f.length() > 1000)
            return CreatedMedia(f, "audio", "ملف صوتي حقيقي بصوت الغراب العراقي يقرأ نصّك.")
        // Honest fallback: dark ambient synth WAV generated on-device.
        withContext(Dispatchers.IO) { writeAmbientWav(f, text.hashCode()) }
        return CreatedMedia(f, "audio",
            "تعذّر محرك النطق على جهازك، فصنعت ملفاً صوتياً حقيقياً بديلاً: أجواء دامية مظلمة مولّدة محلياً.")
    }

    private fun writeAmbientWav(f: File, seed: Int) {
        val rate = 22050; val seconds = 6; val n = rate * seconds
        val rnd = Random(seed.toLong())
        val base = 55.0 + rnd.nextInt(30)
        val data = ByteBuffer.allocate(n * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until n) {
            val t = i.toDouble() / rate
            val env = minOf(1.0, t / 0.8) * minOf(1.0, (seconds - t) / 1.2)
            val v = (sin(2 * PI * base * t) * 0.5 + sin(2 * PI * base * 1.5 * t) * 0.28 +
                sin(2 * PI * base * 2.02 * t + sin(t * 2) ) * 0.18) * env
            data.putShort((v * 24000).toInt().toShort())
        }
        RandomAccessFile(f, "rw").use { raf ->
            raf.setLength(0)
            fun str(s: String) = raf.write(s.toByteArray(Charsets.US_ASCII))
            fun int32(v: Int) = raf.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array())
            fun int16(v: Int) = raf.write(ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(v.toShort()).array())
            str("RIFF"); int32(36 + n * 2); str("WAVEfmt "); int32(16); int16(1); int16(1)
            int32(rate); int32(rate * 2); int16(2); int16(16); str("data"); int32(n * 2)
            raf.write(data.array())
        }
    }

    // ---------- 3D (free, generated locally) ----------
    /** Real 3D: OBJ model file + standalone rotatable HTML viewer, both in chat. */
    suspend fun create3D(store: CrowStore, prompt: String): List<CreatedMedia> =
        withContext(Dispatchers.IO) {
            val mesh = generateMesh(prompt)
            val obj = unique(store, "crow_3d", "obj")
            obj.writeText(meshToObj(mesh, prompt), Charsets.UTF_8)
            val viewer = unique(store, "crow_3d_viewer", "html")
            viewer.writeText(meshViewerHtml(mesh, prompt), Charsets.UTF_8)
            listOf(
                CreatedMedia(viewer, "3d", ""),
                CreatedMedia(obj, "file", ""))
        }

    // ---------- files ----------
    fun createFile(store: CrowStore, name: String, content: String): CreatedMedia {
        val safe = name.substringAfterLast('/').substringAfterLast('\\')
            .ifBlank { "crow_file.txt" }.take(80)
        val dir = outDir(store)
        var f = File(dir, safe)
        if (f.exists()) f = File(dir, "${safe.substringBeforeLast('.')}_${System.currentTimeMillis()}" +
            (if ('.' in safe) "." + safe.substringAfterLast('.') else ""))
        f.writeText(content, Charsets.UTF_8)
        return CreatedMedia(f, "file", "أُنشئ الملف فعلياً: ${f.name} (${f.length()} بايت) في مساحة عمل الغراب.")
    }

    // ---------- attachment analysis ----------
    /**
     * Returns context text describing an attachment آرام sent: vision-model
     * analysis when his key supports it, otherwise on-device OCR/metadata,
     * PDF page OCR, or extracted text/code. Limits are stated honestly.
     */
    suspend fun analyzeAttachment(store: CrowStore, file: File, mime: String, question: String): String {
        val name = file.name
        val sizeKb = file.length() / 1024
        return try {
            when {
                mime.startsWith("image/") -> analyzeImage(store, file, question)
                mime.startsWith("video/") -> analyzeVideo(store, file, question)
                mime.startsWith("audio/") -> analyzeAudio(file)
                mime == "application/pdf" || name.endsWith(".pdf", true) -> analyzePdf(store, file)
                isTextLike(name, mime) -> {
                    val text = withContext(Dispatchers.IO) {
                        file.inputStream().bufferedReader(Charsets.UTF_8).use { r ->
                            val buf = CharArray(60_000); val read = r.read(buf)
                            if (read <= 0) "" else String(buf, 0, read)
                        }
                    }
                    "ملف «$name» (${sizeKb}KB، ${text.lines().size} سطراً مقروءاً). محتواه:\n" +
                        text.take(30000) + if (file.length() > 60_000) "\n[قُرئ أول 60KB فقط من ${sizeKb}KB]" else ""
                }
                name.endsWith(".apk", true) || name.endsWith(".zip", true) ||
                    mime.contains("android.package") ||
                    mime.contains("zip") ->
                    // 1.30: large attachments ARE in his computer
                    // (workspace/inbox) and analysed for real.
                    withContext(Dispatchers.IO) {
                        analyzeApkFile(store.appContext, file) }
                else -> "ملف «$name» من نوع $mime بحجم ${sizeKb}KB محفوظ " +
                    "فعلاً بمساحة عملي workspace/inbox/$name؛ حلّله " +
                    "بأدواتك (apk_analyze/terminal/python) ولا تقل إنه " +
                    "غير موجود بحاسوبك."
            }
        } catch (e: Throwable) {
            "تعذّر تحليل «$name»: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    /** Video understanding: metadata + real frames (vision/OCR per frame). */
    private suspend fun analyzeVideo(store: CrowStore, file: File, question: String): String =
        withContext(Dispatchers.IO) {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val durationMs = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                val width = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH) ?: "?"
                val height = retriever.extractMetadata(
                    android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT) ?: "?"
                val sb = StringBuilder(
                    "فيديو «${file.name}» (${file.length() / 1024}KB، ${durationMs / 1000} ثانية، ${width}×$height).\n")
                // 1.45: frame count scales with duration (bounded: memory/
                // time on phone), near-duplicate frames skipped by hash.
                val frameCount = when {
                    durationMs <= 0 -> 1
                    durationMs < 15_000 -> 3
                    durationMs < 60_000 -> 5
                    else -> 8
                }
                val stamps = if (durationMs > 0)
                    (0 until frameCount).map {
                        (durationMs * 1000 * (it + 0.5) / frameCount).toLong()
                    } else listOf(0L)
                var lastHash = 0
                var frameNo = 0
                for (us in stamps) {
                    val bmp = retriever.getFrameAtTime(us,
                        android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                    val small = Bitmap.createScaledBitmap(bmp, 16, 16, true)
                    var hash = 0
                    for (x in 0 until 16) for (y in 0 until 16)
                        hash = hash * 31 + small.getPixel(x, y)
                    small.recycle()
                    if (frameNo > 0 && hash == lastHash) { bmp.recycle(); continue }
                    lastHash = hash
                    frameNo++
                    val tmp = File(file.parentFile, "frame_${System.currentTimeMillis()}_$frameNo.jpg")
                    tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 82, it) }
                    val analysis = try { analyzeImage(store, tmp, question) }
                        catch (e: Throwable) { "تعذّر تحليل الإطار." }
                    tmp.delete(); bmp.recycle()
                    sb.append("\n[إطار $frameNo عند ${us / 1_000_000} ثانية]\n").append(analysis).append("\n")
                }
                if (frameNo == 0) sb.append("تعذّر استخراج إطارات من الفيديو على هذا الجهاز.")
                sb.toString()
            } finally { try { retriever.release() } catch (e: Throwable) {} }
        }

    private fun analyzeAudio(file: File): String {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val title = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_TITLE) ?: ""
            val artist = retriever.extractMetadata(
                android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST) ?: ""
            "ملف صوتي «${file.name}» (${file.length() / 1024}KB، ${durationMs / 1000} ثانية)" +
                (if (title.isNotBlank()) "، العنوان: $title" else "") +
                (if (artist.isNotBlank()) "، الفنان: $artist" else "") +
                ". لا تفريغ صوتي محلي متاح؛ اسألني عن محتواه إن وصفته."
        } catch (e: Throwable) {
            "ملف صوتي «${file.name}» (${file.length() / 1024}KB). تعذّرت قراءة بياناته."
        } finally { try { retriever.release() } catch (e: Throwable) {} }
    }

    private fun isTextLike(name: String, mime: String): Boolean {
        if (mime.startsWith("text/") || mime in listOf("application/json", "application/xml",
                "application/javascript", "application/x-sh")) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("txt","md","kt","kts","java","py","js","ts","tsx","jsx","html","htm","css",
            "json","xml","csv","tsv","yml","yaml","toml","ini","sh","bash","c","cpp","h","cs","go","rs",
            "php","rb","swift","sql","log","gradle","properties","gitignore","env.example")
    }

    /** 1.45 unified image analysis: vision model (proven support) +
     *  Arabic/English OCR + ML Kit labels, sources kept separate with
     *  confidence/limits; no semantic claim when vision is unavailable. */
    suspend fun analyzeImageUnified(store: CrowStore, file: File,
                                    question: String): String {
        val bmp = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            opts.inSampleSize = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 1280)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } ?: return "الصورة «${file.name}» لا تُفكّ على الجهاز (صيغة غير مدعومة أو ملف تالف)."
        try {
            val vision = crow145VisionAnalyze(store, bmp, question)
            val caption = if (vision.text.isBlank()) hordeCaption(bmp) else ""
            val labels = labelBitmap(bmp)
            val ocr = ocrUnified(store, bmp, file)
            val colors = dominantColors(bmp)
            val description = vision.text.ifBlank { caption }
            if (description.isNotBlank())
                store.rememberVisual("صورة أرسلها آرام", description.take(400))
            // 1.63: verify before answering — candidate names and
            // visible context are checked against real sources
            // automatically (description/OCR based; no keyless pixel
            // reverse-image API exists, so never claim pixel match).
            var verifyText = ""
            var verifiedSources = 0
            if (crow163ImageIdentityQuestion(question) &&
                description.isNotBlank()) {
                val queries = crow163ImageQueries(description, labels,
                    ocr, question)
                val results = mutableListOf<String>()
                for (q in queries.take(3)) {
                    val r = try { WebTools.search(q) }
                        catch (e: Throwable) { "" }
                    if (r.isNotBlank() && !r.startsWith("فشل") &&
                        !r.startsWith("لا نتائج")) {
                        verifiedSources++
                        results += "[بحث تحقق: $q]\n" + r.take(1600)
                    }
                }
                if (results.isNotEmpty())
                    verifyText = results.joinToString("\n")
            }
            val confidence163 = crow163ImageConfidence(
                vision.text.isNotBlank(),
                crow163ImageCandidates(description).size,
                verifiedSources)
            return buildString {
                append("صورة «${file.name}» (${bmp.width}×${bmp.height}).\n")
                if (vision.text.isNotBlank())
                    append("[نموذج بصري ${vision.model}] وصف فعلي: ${vision.text}\n")
                else {
                    append("[نموذج بصري] غير متاح: ${vision.diagnostic}\n")
                    if (caption.isNotBlank())
                        append("[تعليق خارجي AI Horde، ثقة محدودة] $caption\n")
                    append("لا فهم دلالي كاملاً هنا؛ الأدلة المحلية أدناه فقط.\n")
                }
                if (labels.isNotEmpty())
                    append("[ML Kit على الجهاز] عناصر: ${labels.joinToString("، ")}.\n")
                append("ألوان غالبة: $colors.\n")
                if (ocr.isNotBlank()) append("[OCR عربي/إنجليزي]\n$ocr")
                else append("[OCR] لا نص واضح مستخرج (قد يكون صغيراً/مائلاً/منخفض الدقة).")
                if (verifyText.isNotBlank())
                    append("\n[تحقق مصادر قبل الجواب]\n$verifyText\n")
                append("\n[$confidence163]")
                append("\n[تعليمات: عرّف المشاهير الواضحين من اليسار " +
                    "لليمين فقط إن اتفق الوصف البصري مع تحقق المصادر، " +
                    "وانتبه للصور المركبة: قميص نادٍ لا يعني اللاعب منه " +
                    "فإن خالف التحقق القميص قل إنها مركبة/معدّلة. عند " +
                    "الشك قل غير مؤكد، لا تخمّن هوية شخص خاص، ولا تخترع " +
                    "ما لا تؤكده الأدلة أعلاه.]")
            }
        } finally { bmp.recycle() }
    }

    private suspend fun analyzeImage(store: CrowStore, file: File, question: String): String =
        analyzeImageUnified(store, file, question)

    /** OCR Arabic+English: Tesseract ara+eng in Linux (installed once,
     *  checked before use) merged with ML Kit Latin; honest empty. */
    suspend fun ocrUnified(store: CrowStore, bmp: Bitmap,
                           source: File? = null): String {
        val mlkit = ocrBitmap(bmp)
        val tess = try {
            val ws = File(store.computer, "workspace").apply { mkdirs() }
            val tmp = if (source != null && source.isFile &&
                source.canonicalPath.startsWith(ws.canonicalPath)) source else {
                val f = File(ws, "ocr145_${System.currentTimeMillis()}.jpg")
                withContext(Dispatchers.IO) {
                    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                }
                f
            }
            val rel = tmp.canonicalPath.removePrefix(ws.canonicalPath + "/")
            val out = ocrArabicReal(store, rel)
            if (tmp != source) tmp.delete()
            out.substringAfter(":\n", "").trim()
                .takeUnless { it.startsWith("OCR عربي") } ?: ""
        } catch (e: Throwable) { "" }
        val parts = listOf(tess, mlkit).filter { it.isNotBlank() }.distinct()
        return parts.joinToString("\n").take(9000)
    }

    private suspend fun analyzePdf(store: CrowStore, file: File): String = withContext(Dispatchers.IO) {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(fd)
        try {
        val pages = renderer.pageCount
        val sb = StringBuilder("PDF «${file.name}» — $pages صفحة. ")
        val limit = minOf(pages, 5)
        for (i in 0 until limit) {
            val page = renderer.openPage(i)
            // Cap render size: a huge page at 2x can OOM and kill the app.
            val scale = minOf(2f, 1600f / maxOf(1, page.width))
            val bmp = Bitmap.createBitmap(
                maxOf(1, (page.width * scale).toInt()),
                maxOf(1, (page.height * scale).toInt()), Bitmap.Config.ARGB_8888)
            bmp.eraseColor(AColor.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            page.close()
            val text = ocrUnified(store, bmp)
            bmp.recycle()
            if (text.isNotBlank()) sb.append("\n--- صفحة ${i + 1} (OCR) ---\n").append(text.take(6000))
        }
        if (pages > limit) sb.append("\n[حُلّلت أول $limit صفحات من $pages]")
        if (sb.length < 80) sb.append("لم يُستخرج نص واضح؛ قد يكون PDF صوراً ممسوحة.")
        sb.toString()
        } finally { try { renderer.close() } catch (e: Throwable) {}
            try { fd.close() } catch (e: Throwable) {} }
    }

    suspend fun ocrBitmap(bmp: Bitmap): String = try {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val result = suspendCancellableCoroutine<String> { cont ->
            recognizer.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { if (cont.isActive) cont.resume(it.text.trim()) }
                .addOnFailureListener { if (cont.isActive) cont.resume("") }
        }
        try { recognizer.close() } catch (e: Throwable) {}
        result
    } catch (e: Throwable) { "" }

    private fun dominantColors(bmp: Bitmap): String {
        val small = Bitmap.createScaledBitmap(bmp, 24, 24, true)
        val counts = mutableMapOf<String, Int>()
        for (x in 0 until 24) for (y in 0 until 24) {
            val px = small.getPixel(x, y)
            val name = when {
                AColor.red(px) > 170 && AColor.green(px) < 90 && AColor.blue(px) < 90 -> "أحمر"
                AColor.red(px) < 45 && AColor.green(px) < 45 && AColor.blue(px) < 45 -> "أسود"
                AColor.red(px) > 200 && AColor.green(px) > 200 && AColor.blue(px) > 200 -> "أبيض"
                AColor.blue(px) > AColor.red(px) + 40 && AColor.blue(px) > AColor.green(px) + 20 -> "أزرق"
                AColor.green(px) > AColor.red(px) + 40 -> "أخضر"
                AColor.red(px) > 170 && AColor.green(px) > 130 && AColor.blue(px) < 90 -> "ذهبي/أصفر"
                else -> "رمادي/مختلط"
            }
            counts[name] = (counts[name] ?: 0) + 1
        }
        return counts.entries.sortedByDescending { it.value }.take(3)
            .joinToString("، ") { "${it.key} ${it.value * 100 / 576}%" }
    }
}
