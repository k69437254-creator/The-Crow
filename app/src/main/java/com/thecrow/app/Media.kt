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
    return "https://image.pollinations.ai/prompt/$q?width=768&height=768&seed=$seed&nologo=true"
}

/**
 * Real media creation inside the chat. Image generation uses the owner's OpenAI
 * key when present; otherwise the free no-key Pollinations service is the
 * default, with an honest local artwork fallback when it is unreachable.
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
    suspend fun createImage(store: CrowStore, prompt: String): CreatedMedia {
        val key = store.secrets.get("openai_key")
        if (key.isNotBlank()) {
            for (model in listOf("gpt-image-1", "dall-e-3")) {
                try {
                    val body = JSONObject().put("model", model).put("prompt", prompt)
                        .put("size", "1024x1024").put("n", 1)
                    if (model == "dall-e-3") body.put("response_format", "b64_json")
                    val (code, resp) = Http.request("https://api.openai.com/v1/images/generations",
                        "POST", body.toString(),
                        mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"), 90000)
                    if (code in 200..299) {
                        val b64 = JSONObject(resp).optJSONArray("data")?.optJSONObject(0)
                            ?.optString("b64_json").orEmpty()
                        if (b64.isNotBlank()) {
                            val f = unique(store, "crow_image", "png")
                            withContext(Dispatchers.IO) {
                                f.writeBytes(Base64.decode(b64, Base64.DEFAULT))
                            }
                            if (f.length() > 0) return CreatedMedia(f, "image",
                                "صورة مولّدة فعلياً عبر OpenAI ($model) من وصفك.")
                        }
                    }
                } catch (e: Throwable) { /* fall through to free service */ }
            }
        }
        // Free no-key generation (default when no OpenAI key): Pollinations.
        // Anonymous tier is rate-limited per IP, so one delayed retry on 429.
        repeat(2) { attempt ->
            try {
                val (code, data) = Http.bytes(freeImageUrl(prompt, Random.nextInt(1, 1_000_000)), 120000)
                val isJpeg = data.size > 3 && data[0] == 0xFF.toByte() && data[1] == 0xD8.toByte()
                val isPng = data.size > 4 && data[0] == 0x89.toByte() && data[1] == 0x50.toByte()
                if (code in 200..299 && (isJpeg || isPng) &&
                    BitmapFactory.decodeByteArray(data, 0, data.size) != null) {
                    val f = unique(store, "crow_image", if (isPng) "png" else "jpg")
                    withContext(Dispatchers.IO) { f.writeBytes(data) }
                    if (f.length() > 0) return CreatedMedia(f, "image",
                        "صورة مولّدة فعلياً بالذكاء الاصطناعي عبر خدمة Pollinations المجانية " +
                        "(نموذج sana، 768×768، دون مفتاح) من وصفك. جودتها رهن الخدمة المجانية، " +
                        "وحدّها صورة كل بضع عشرات الثوانٍ.")
                }
                if (code == 429 && attempt == 0) delay(20000)
            } catch (e: Throwable) { /* fall through to local artwork */ }
        }
        val f = unique(store, "crow_art", "png")
        withContext(Dispatchers.IO) { drawArtwork(prompt, 1024).compress(Bitmap.CompressFormat.PNG, 100, FileOutputStream(f)) }
        return CreatedMedia(f, "image",
            "خدمة الصور المجانية ما ردّت هسه، فرسمت لك هذه الصورة محلياً على جهازك " +
            "(فن دامي بأسلوب الغراب). جرّب بعد شوية وأولّدها لك بالذكاء الاصطناعي مجاناً.")
    }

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
        // caption
        p.color = AColor.rgb(232, 228, 216); p.textSize = size * 0.038f; p.textAlign = Paint.Align.CENTER
        val lines = wrap(prompt.take(140), 34).take(3)
        lines.forEachIndexed { i, line -> c.drawText(line, size / 2f, size * 0.90f + i * size * 0.05f, p) }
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

    // ---------- video (real MP4 via MediaCodec) ----------
    suspend fun createVideo(store: CrowStore, prompt: String): CreatedMedia = withContext(Dispatchers.IO) {
        val f = unique(store, "crow_video", "mp4")
        val w = 640; val h = 640; val fps = 24; val seconds = 5
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, 2_000_000)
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
        val rnd = Random(prompt.hashCode().toLong())
        val drops = List(26) { Triple(rnd.nextFloat(), rnd.nextFloat(), 0.10f + rnd.nextFloat() * 0.25f) }
        val total = fps * seconds
        for (frame in 0 until total) {
            val t = frame.toFloat() / total
            val canvas = surface.lockCanvas(null)
            try { drawVideoFrame(canvas, w, h, t, prompt, drops) } finally { surface.unlockCanvasAndPost(canvas) }
            drain(false)
            Thread.sleep(1000L / fps / 2)
        }
        codec.signalEndOfInputStream()
        drain(true)
        codec.stop(); codec.release(); surface.release()
        if (muxerStarted) muxer.stop()
        muxer.release()
        CreatedMedia(f, "video",
            "فيديو MP4 حقيقي (${seconds} ثوانٍ) صُنع على جهازك من وصفك: مشهد دامي متحرك بنصّك. " +
            "للتوليد السينمائي بالذكاء الاصطناعي يحتاج مزود فيديو بمفتاحك؛ هذا تجميع محلي فعلي لا ادعاء.")
    }

    private fun drawVideoFrame(c: Canvas, w: Int, h: Int, t: Float, prompt: String,
                               drops: List<Triple<Float, Float, Float>>) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (y in 0 until h step 4) {
            val k = y.toFloat() / h
            p.color = AColor.rgb((11 + 26 * k).toInt(), 5, (7 + 8 * k).toInt())
            c.drawRect(0f, y.toFloat(), w.toFloat(), y + 4f, p)
        }
        // rising blood moon
        val moonY = h * (0.42f - 0.18f * t)
        p.color = AColor.rgb(196, 15, 49)
        c.drawCircle(w * 0.72f, moonY, w * 0.15f, p)
        // falling blood drops
        drops.forEach { (x, phase, speed) ->
            val y = ((phase + t * speed * 4f) % 1f) * h
            p.color = AColor.argb(200, 180, 12, 40)
            c.drawCircle(x * w, y, 4f, p)
            c.drawLine(x * w, y - 16f, x * w, y, p.apply { strokeWidth = 2.5f })
        }
        // crow gliding across
        val cx = w * (0.18f + 0.55f * t)
        val cy = h * (0.58f + 0.05f * sin(t * PI * 4).toFloat())
        drawCrow(c, cx, cy, w * 0.52f)
        // caption fading in
        p.color = AColor.argb((255 * minOf(1f, t * 3f)).toInt(), 232, 228, 216)
        p.textSize = w * 0.042f; p.textAlign = Paint.Align.CENTER
        wrap(prompt.take(120), 30).take(3).forEachIndexed { i, line ->
            c.drawText(line, w / 2f, h * 0.88f + i * w * 0.055f, p)
        }
    }

    // ---------- audio (real TTS file, synth fallback) ----------
    suspend fun createAudio(store: CrowStore, text: String): CreatedMedia {
        val spoken = text.take(600)
        val f = unique(store, "crow_voice", "wav")
        val ok = withTimeoutOrNull(40_000) {
            suspendCancellableCoroutine<Boolean> { cont ->
                var tts: TextToSpeech? = null
                tts = TextToSpeech(store.appContext) { status ->
                    if (status != TextToSpeech.SUCCESS) { if (cont.isActive) cont.resume(false); return@TextToSpeech }
                    val ar = tts?.setLanguage(Locale("ar"))
                    if (ar == TextToSpeech.LANG_MISSING_DATA || ar == TextToSpeech.LANG_NOT_SUPPORTED)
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
            return CreatedMedia(f, "audio", "ملف صوتي حقيقي بصوت الغراب يقرأ نصّك.")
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
                CreatedMedia(viewer, "file",
                    "نموذج 3D حقيقي (${mesh.name}: ${mesh.vertices.size} رأساً و${mesh.faces.size} وجهاً) " +
                    "مولّد محلياً مجاناً دون مفتاح. افتح هذا العارض ودوّره بيدك."),
                CreatedMedia(obj, "file",
                    "ملف النموذج OBJ للتنزيل والاستعمال في Blender وغيره: ${obj.name} (${obj.length()} بايت)."))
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
                mime == "application/pdf" || name.endsWith(".pdf", true) -> analyzePdf(file)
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
                else -> "ملف «$name» من نوع $mime بحجم ${sizeKb}KB. لا أستطيع قراءة محتواه الثنائي مباشرة؛ " +
                    "أرسله نصاً/كوداً/PDF/صورة لأحلله، أو اطلب فتحه بالتيرمنال."
            }
        } catch (e: Throwable) {
            "تعذّر تحليل «$name»: ${e.message ?: e.javaClass.simpleName}"
        }
    }

    private fun isTextLike(name: String, mime: String): Boolean {
        if (mime.startsWith("text/") || mime in listOf("application/json", "application/xml",
                "application/javascript", "application/x-sh")) return true
        val ext = name.substringAfterLast('.', "").lowercase()
        return ext in setOf("txt","md","kt","kts","java","py","js","ts","tsx","jsx","html","htm","css",
            "json","xml","csv","tsv","yml","yaml","toml","ini","sh","bash","c","cpp","h","cs","go","rs",
            "php","rb","swift","sql","log","gradle","properties","gitignore","env.example")
    }

    private suspend fun analyzeImage(store: CrowStore, file: File, question: String): String {
        val bmp = withContext(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            opts.inSampleSize = maxOf(1, maxOf(opts.outWidth, opts.outHeight) / 1024)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } ?: return "الصورة «${file.name}» لا تُفكّ على الجهاز."
        // Vision model first when a key exists (OpenAI / Azure chat endpoint).
        val provider = PROVIDERS.first { it.id == store.provider }
        val key = store.secrets.get(provider.keyName)
        if (key.isNotBlank() && provider.id != "deepseek") {
            try {
                val jpeg = java.io.ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, 82, jpeg)
                val dataUri = "data:image/jpeg;base64," +
                    Base64.encodeToString(jpeg.toByteArray(), Base64.NO_WRAP)
                val base = if (provider.id == "azure") store.azureEndpoint.trimEnd('/') else provider.base
                if (base.isNotBlank()) {
                    val url = if (base.endsWith("/chat/completions")) base else "$base/chat/completions"
                    val content = JSONArray()
                        .put(JSONObject().put("type", "text").put("text",
                            "حلّل هذه الصورة بدقة بالعربية: ماذا فيها، النصوص الظاهرة، والأخطاء أو المطلوب إن وجد. سؤال صاحبها: $question"))
                        .put(JSONObject().put("type", "image_url")
                            .put("image_url", JSONObject().put("url", dataUri)))
                    val body = JSONObject().put("model", store.model(provider.id))
                        .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", content)))
                        .put("max_tokens", 900)
                    val headers = if (provider.id == "azure")
                        mapOf("api-key" to key, "Authorization" to "Bearer $key", "Content-Type" to "application/json")
                    else mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json")
                    val (code, resp) = Http.request(url, "POST", body.toString(), headers, 60000)
                    if (code in 200..299) {
                        parseAssistantText(resp)?.let {
                            return "تحليل الصورة «${file.name}» (${bmp.width}×${bmp.height}) بنموذج الرؤية:\n$it"
                        }
                    }
                }
            } catch (e: Throwable) { /* fall through to on-device */ }
        }
        val ocr = ocrBitmap(bmp)
        val colors = dominantColors(bmp)
        return buildString {
            append("صورة «${file.name}» (${bmp.width}×${bmp.height}). ")
            append("تحليل محلي على الجهاز (نموذج الرؤية غير متاح بمفتاحك الحالي): ألوان غالبة $colors. ")
            if (ocr.isNotBlank()) append("نص مستخرج OCR (لاتيني أساساً، العربي قد يكون ضعيفاً):\n$ocr")
            else append("لم يُستخرج نص واضح منها. أضف مفتاح OpenAI أو Azure يدعم الرؤية من الإعدادات لتحليل بصري كامل.")
        }
    }

    private suspend fun analyzePdf(file: File): String = withContext(Dispatchers.IO) {
        val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        val renderer = PdfRenderer(fd)
        try {
        val pages = renderer.pageCount
        val sb = StringBuilder("PDF «${file.name}» — $pages صفحة. ")
        val limit = minOf(pages, 3)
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
            val text = ocrBitmap(bmp)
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
