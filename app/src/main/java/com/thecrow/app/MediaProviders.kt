package com.thecrow.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import kotlin.random.Random

private fun bmpFrom(data: ByteArray): Bitmap? =
    if (data.size > 5000) BitmapFactory.decodeByteArray(data, 0, data.size) else null

private suspend fun bmpFromUrl(url: String, headers: Map<String, String> = emptyMap()): Bitmap? {
    val (code, data) = if (headers.isEmpty()) Http.bytes(url, 120000)
        else Http.bytesAuth(url, headers, 120000)
    return if (code in 200..299) bmpFrom(data) else null
}

private fun imageUrlFromJson(body: String): Pair<String, String> {
    val o = runCatching { JSONObject(body) }.getOrNull() ?: return "" to ""
    val data = o.optJSONArray("data")?.optJSONObject(0)
    val images = o.optJSONArray("images")?.optJSONObject(0)
    val url = data?.optString("url").orEmpty().ifBlank { images?.optString("url").orEmpty() }
        .ifBlank { o.optString("url") }
    val b64 = data?.optString("b64_json").orEmpty()
        .ifBlank { o.optJSONObject("result")?.optString("image").orEmpty() }
    return url to b64
}

/** Keyed free-tier image providers آرام can enable with one optional key. */
suspend fun keyedImageBitmap(store: CrowStore, prompt: String, size: Int): Bitmap? {
    val key = store.secrets.get("media_key")
    if (key.isBlank()) return null
    val provider = store.mediaProvider.ifBlank { "pollinations" }
    return try {
        when {
            provider.startsWith("pollinations") -> {
                val q = URLEncoder.encode(prompt, "UTF-8").replace("+", "%20")
                bmpFromUrl("https://gen.pollinations.ai/image/$q?model=flux&width=$size&height=$size&seed=${Random.nextInt(1, 999999)}",
                    mapOf("Authorization" to "Bearer $key"))
            }
            provider.startsWith("huggingface") -> {
                val (code, data) = Http.requestBytes(
                    "https://router.huggingface.co/hf-inference/models/black-forest-labs/FLUX.1-schnell",
                    JSONObject().put("inputs", prompt).toString(),
                    mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"), 180000)
                if (code in 200..299) bmpFrom(data) else null
            }
            provider.startsWith("fal") -> {
                val (code, body) = Http.request("https://fal.run/fal-ai/flux/schnell", "POST",
                    JSONObject().put("prompt", prompt).put("image_size", "square_hd").toString(),
                    mapOf("Authorization" to "Key $key", "Content-Type" to "application/json"), 180000)
                if (code !in 200..299) null else bmpFromUrl(imageUrlFromJson(body).first)
            }
            provider.startsWith("cloudflare") -> {
                val account = provider.substringAfter(":", "").trim()
                if (account.isBlank()) null else {
                    val (code, body) = Http.request(
                        "https://api.cloudflare.com/client/v4/accounts/$account/ai/run/@cf/black-forest-labs/flux-1-schnell",
                        "POST", JSONObject().put("prompt", prompt).put("steps", 4).toString(),
                        mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"), 180000)
                    if (code !in 200..299) null else {
                        val b64 = imageUrlFromJson(body).second
                        if (b64.isBlank()) null else bmpFrom(Base64.decode(b64, Base64.DEFAULT))
                    }
                }
            }
            else -> {
                val (endpoint, model) = when {
                    provider.startsWith("zhipu") ->
                        "https://open.bigmodel.cn/api/paas/v4/images/generations" to "cogview-3-flash"
                    provider.startsWith("siliconflow") ->
                        "https://api.siliconflow.cn/v1/images/generations" to "black-forest-labs/FLUX.1-schnell"
                    provider.startsWith("modelscope") ->
                        "https://api-inference.modelscope.cn/v1/images/generations" to "Qwen/Qwen-Image"
                    provider.startsWith("agnes") ->
                        "https://apihub.agnes-ai.com/v1/images/generations" to "agnes-image-2.1-flash"
                    provider.startsWith("together") ->
                        "https://api.together.xyz/v1/images/generations" to "black-forest-labs/FLUX.1-schnell-Free"
                    else -> return null
                }
                val payload = JSONObject().put("model", model).put("prompt", prompt)
                    .put("size", "${size}x$size").put("n", 1)
                val (code, body) = Http.request(endpoint, "POST", payload.toString(),
                    mapOf("Authorization" to "Bearer $key", "Content-Type" to "application/json"), 180000)
                if (code !in 200..299) null else {
                    val (url, b64) = imageUrlFromJson(body)
                    when {
                        url.isNotBlank() -> bmpFromUrl(url)
                        b64.isNotBlank() -> bmpFrom(Base64.decode(b64, Base64.DEFAULT))
                        else -> null
                    }
                }
            }
        }
    } catch (e: Throwable) { null }
}

suspend fun pollinationsLegacyBitmap(prompt: String, size: Int): Bitmap? = try {
    val q = URLEncoder.encode(prompt, "UTF-8").replace("+", "%20")
    bmpFromUrl("https://image.pollinations.ai/prompt/$q?width=$size&height=$size" +
        "&seed=${Random.nextInt(1, 999999)}&nologo=true&private=true&safe=true")
} catch (e: Throwable) { null }

/** Public Hugging Face FLUX Space (Gradio call API), no key. */
suspend fun hfSpaceBitmap(prompt: String, size: Int): Bitmap? = try {
    val base = "https://black-forest-labs-flux-1-schnell.hf.space/gradio_api/call/infer"
    val payload = JSONObject().put("data", JSONArray()
        .put(prompt).put(0).put(true).put(size).put(size).put(4))
    val (code, body) = Http.request(base, "POST", payload.toString(),
        mapOf("Content-Type" to "application/json"), 60000)
    val eventId = if (code in 200..299)
        runCatching { JSONObject(body).optString("event_id") }.getOrDefault("") else ""
    if (eventId.isBlank()) null else {
        val (c2, stream) = Http.request("$base/$eventId", timeoutMs = 180000)
        val url = Regex("https://[^\"\\\\ ]+\\.(?:png|jpg|jpeg|webp)[^\"\\\\ ]*")
            .find(stream)?.value?.replace("\\/", "/") ?: ""
        if (c2 in 200..299 && url.isNotBlank()) bmpFromUrl(url) else null
    }
} catch (e: Throwable) { null }

/** AI Horde anonymous generation. Queue can be long; bounded wait, last resort. */
suspend fun aiHordeBitmap(prompt: String): Bitmap? = try {
    val headers = mapOf("apikey" to "0000000000",
        "Client-Agent" to "TheCrow:1.22:aram", "Content-Type" to "application/json")
    val payload = JSONObject().put("prompt", prompt)
        .put("params", JSONObject().put("width", 512).put("height", 512)
            .put("steps", 20).put("n", 1))
        .put("nsfw", false).put("censor_nsfw", true).put("r2", true)
    val (code, body) = Http.request("https://aihorde.net/api/v2/generate/async",
        "POST", payload.toString(), headers, 60000)
    val id = if (code in 200..299)
        runCatching { JSONObject(body).optString("id") }.getOrDefault("") else ""
    if (id.isBlank()) null else {
        var result: Bitmap? = null
        var waited = 0
        while (waited < 150_000 && result == null) {
            delay(10_000); waited += 10_000
            val (c2, status) = Http.request(
                "https://aihorde.net/api/v2/generate/status/$id", headers = headers, timeoutMs = 30000)
            if (c2 !in 200..299) break
            val o = runCatching { JSONObject(status) }.getOrNull() ?: break
            if (o.optBoolean("faulted")) break
            if (o.optBoolean("done")) {
                val img = o.optJSONArray("generations")?.optJSONObject(0)?.optString("img").orEmpty()
                result = when {
                    img.startsWith("http") -> bmpFromUrl(img)
                    img.length > 1000 -> bmpFrom(Base64.decode(img, Base64.DEFAULT))
                    else -> null
                }
            }
            // Anonymous queue measured >900 places: don't block the chat forever.
            if (o.optInt("queue_position", 0) > 400 && waited >= 30_000) break
        }
        result
    }
} catch (e: Throwable) { null }

/** Automatic failover across providers; attempt selects the next service. */
suspend fun generatedBitmapAttempt(store: CrowStore, prompt: String, size: Int, attempt: Int): Bitmap? =
    when (attempt) {
        0 -> keyedImageBitmap(store, prompt, size) ?: pollinationsLegacyBitmap(prompt, size)
        1 -> hfSpaceBitmap(prompt, size)
        2 -> pollinationsLegacyBitmap(prompt, size)
        3 -> aiHordeBitmap(prompt)
        4 -> keyedImageBitmap(store, prompt, size)
        else -> pollinationsLegacyBitmap(prompt, size)
    }

// ---------- real vision ----------
private fun jpegBase64(bmp: Bitmap): String {
    val scaled = if (maxOf(bmp.width, bmp.height) > 1024) {
        val r = 1024f / maxOf(bmp.width, bmp.height)
        Bitmap.createScaledBitmap(bmp, (bmp.width * r).toInt().coerceAtLeast(1),
            (bmp.height * r).toInt().coerceAtLeast(1), true)
    } else bmp
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

/** 1.45 structured vision result: text only on proven success, otherwise
 *  a classified, secret-free diagnostic (never silent failure). */
data class Crow145VisionResult(
    val text: String, val provider: String, val model: String,
    val httpCode: Int, val error: Crow145VisionError, val diagnostic: String)

/** Vision config: dedicated endpoint/model/key when آرام set them in
 *  Settings, else the brain's — with support proven by test, not assumed. */
fun crow145VisionConfig(store: CrowStore): Triple<String, String, String> {
    val endpoint = store.visionEndpoint.ifBlank { store.azureEndpoint }.trim()
    val model = store.visionModel.ifBlank { store.azureModel }.trim()
    val key = store.secrets.get("vision_key").ifBlank { store.secrets.get("azure_key") }
    return Triple(endpoint, model, key)
}

/** Ask the configured vision model to actually look at the image. */
suspend fun crow145VisionAnalyze(store: CrowStore, bmp: Bitmap,
                                 question: String): Crow145VisionResult {
    val (endpoint, model, key) = crow145VisionConfig(store)
    val provider = if (store.visionEndpoint.isNotBlank() ||
        store.visionModel.isNotBlank()) "نموذج رؤية مخصص" else "عقل الغراب (Azure)"
    if (key.isBlank() || endpoint.isBlank() || model.isBlank()) {
        val e = Crow145VisionError.NOT_CONFIGURED
        return Crow145VisionResult("", provider, model, 0, e,
            crow145VisionDiagnostic(provider, model, 0, e))
    }
    if (bmp.width <= 0 || bmp.height <= 0) {
        val e = Crow145VisionError.PARSE
        return Crow145VisionResult("", provider, model, 0, e,
            crow145VisionDiagnostic(provider, model, 0, e) + " (صورة فارغة الأبعاد)")
    }
    return try {
        val content = JSONArray()
            .put(JSONObject().put("type", "text").put("text",
                "انظر للصورة فعلياً وصفها بدقة بالعربية العراقية بأقسام: " +
                "١) الأشخاص من اليسار لليمين: إن كان مشهوراً عالمياً واضحاً " +
                "اذكر اسمه المرشح وثقتك به (عالية/متوسطة/منخفضة) وملامحه " +
                "وملابسه، وإن لم تتأكد قل غير مؤكد ولا تخمّن شخصاً خاصاً. " +
                "٢) الملابس والشعارات والأندية/العلامات الظاهرة حرفياً. " +
                "٣) تناقضات محتملة: هل الصورة مركبة أو معدّلة؟ قميص نادٍ " +
                "لا يعني أن اللاعب منه. ٤) الأشياء والمكان والنصوص الظاهرة. " +
                "ميّز الحقيقة المرئية من الاستنتاج. " +
                "سؤال آرام: ${question.ifBlank { "شنو هاي الصورة؟" }}"))
            .put(JSONObject().put("type", "image_url").put("image_url", JSONObject()
                .put("url", "data:image/jpeg;base64," + jpegBase64(bmp))))
        val body = JSONObject().put("model", model)
            .put("messages", JSONArray().put(JSONObject().put("role", "user")
                .put("content", content)))
            .put("temperature", 0.2)
        val (code, resp) = Http.request(chatUrlFor(endpoint), "POST", body.toString(),
            mapOf("api-key" to key, "Authorization" to "Bearer $key",
                "Content-Type" to "application/json"), 90000)
        if (code in 200..299) {
            val text = parseAssistantText(resp).orEmpty()
            if (text.isNotBlank()) {
                store.visionSupport = "supported"
                Crow145VisionResult(text, provider, model, code,
                    Crow145VisionError.NONE, "")
            } else {
                val e = Crow145VisionError.PARSE
                Crow145VisionResult("", provider, model, code, e,
                    crow145VisionDiagnostic(provider, model, code, e))
            }
        } else {
            val e = crow145ClassifyVisionError(code, resp)
            if (e == Crow145VisionError.UNSUPPORTED_IMAGE)
                store.visionSupport = "unsupported"
            Crow145VisionResult("", provider, model, code, e,
                crow145VisionDiagnostic(provider, model, code, e))
        }
    } catch (e: Throwable) {
        val err = Crow145VisionError.NETWORK
        Crow145VisionResult("", provider, model, 0, err,
            crow145VisionDiagnostic(provider, model, 0, err) +
                " (${e.javaClass.simpleName})")
    }
}

/** Back-compat wrapper: text on success, diagnostic otherwise (not silent). */
suspend fun azureVision(store: CrowStore, bmp: Bitmap, question: String): String {
    val r = crow145VisionAnalyze(store, bmp, question)
    return r.text.ifBlank { r.diagnostic }
}

/** Real compatibility test with a tiny generated image (Settings button).
 *  Proves image support of the actual deployment; no key = honest note. */
suspend fun crow145VisionTest(store: CrowStore): String {
    val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(android.graphics.Color.rgb(180, 20, 40))
    val r = crow145VisionAnalyze(store, bmp,
        "ما لون هذه الصورة؟ جاوب بكلمة واحدة.")
    bmp.recycle()
    return if (r.text.isNotBlank())
        "✓ نموذج الرؤية (${r.model}) يدعم الصور فعلياً: جاوب «${r.text.take(80)}»"
    else "✗ لم يثبت دعم الصور: ${r.diagnostic}. " +
        "أضف نموذج رؤية مخصصاً بالإعدادات أو اعتمد OCR/الوسوم المحلية بحدودها."
}

/** AI Horde image caption (alchemy interrogation), anonymous key. */
suspend fun hordeCaption(bmp: Bitmap): String = try {
    val headers = mapOf("apikey" to "0000000000",
        "Client-Agent" to "TheCrow:1.22:aram", "Content-Type" to "application/json")
    val payload = JSONObject().put("source_image", jpegBase64(bmp))
        .put("forms", JSONArray().put(JSONObject().put("name", "caption")))
    val (code, body) = Http.request("https://aihorde.net/api/v2/interrogate/async",
        "POST", payload.toString(), headers, 60000)
    val id = if (code in 200..299)
        runCatching { JSONObject(body).optString("id") }.getOrDefault("") else ""
    if (id.isBlank()) "" else {
        var caption = ""; var waited = 0
        while (waited < 90_000 && caption.isBlank()) {
            delay(6_000); waited += 6_000
            val (c2, status) = Http.request(
                "https://aihorde.net/api/v2/interrogate/status/$id", headers = headers, timeoutMs = 30000)
            if (c2 !in 200..299) break
            val o = runCatching { JSONObject(status) }.getOrNull() ?: break
            if (o.optString("state") == "done") {
                val forms = o.optJSONArray("forms")
                if (forms != null) for (i in 0 until forms.length()) {
                    val f = forms.optJSONObject(i) ?: continue
                    val result = f.optJSONObject("result")
                    caption = result?.optString("caption").orEmpty()
                        .ifBlank { f.optString("result") }
                    if (caption.isNotBlank()) break
                }
            }
            if (o.optString("state") == "faulted") break
        }
        caption
    }
} catch (e: Throwable) { "" }
