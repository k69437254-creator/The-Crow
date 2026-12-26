package com.thecrow.app

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.mutableStateOf
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.URL
import java.util.concurrent.Executors

/** One real WebView shared by the computer card, full computer screen and
 *  login screen: the site Crow is actually on, updating as he navigates.
 *  The mouse target comes from the real element he fills/clicks (JS rect),
 *  never random animation. */
object CrowBrowser {
    val url = mutableStateOf("")
    val title = mutableStateOf("")
    val loading = mutableStateOf(false)
    val mouseX = mutableStateOf(0.5f)
    val mouseY = mutableStateOf(0.18f)
    val mouseLabel = mutableStateOf("")
    val clickPulse = mutableStateOf(0)
    val lastError = mutableStateOf("")
    /** Real page-load progress 0..100 from WebChromeClient. */
    val progress = mutableStateOf(0)
    /** Who drives the live WebView: false = Crow (default, touch blocked by
     *  a transparent layer), true = آرام's own touch after «التحكم». */
    val userControl = mutableStateOf(false)
    /** 1.33: chat popup open — its control/zoom icons live BELOW the
     *  popup outside it (Aram's order), never inside the screen. */
    val popupMode = mutableStateOf(false)

    /** 1.44: the real popup window a page opened (window.open / OAuth /
     *  CAPTCHA / 2FA), distinct from [popupMode] (the chat card). Compose
     *  shows [obtainPopup] in an AndroidView while [popupView] is non-null,
     *  keyed by that value so a replacement popup gets a fresh AndroidView.
     *  Ownership: [closePopup] destroys the WebView; the AndroidView's
     *  onRelease must only unparent it, never destroy it. One popup at a
     *  time — a new window closes and destroys the previous one. */
    val popupView = mutableStateOf<WebView?>(null)
    val popupUrl = mutableStateOf("")
    val popupTitle = mutableStateOf("")
    val popupLoading = mutableStateOf(false)

    /** Same UA for the main WebView and every popup, by construction. */
    private val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    @Volatile private var view: WebView? = null

    /** 1.99.66 private connector environments (آرام fixed
     *  condition): every connector owns its OWN WebView in
     *  its OWN AndroidX WebKit profile — cookies,
     *  localStorage and IndexedDB partitioned per app where
     *  the device WebView supports MULTI_PROFILE — never
     *  the shared web-browser surface. "browser" is Crow's
     *  own browser environment. Honest limit: on a WebView
     *  provider without MULTI_PROFILE the environment is
     *  still its own WebView + host lock, but shares the
     *  default cookie jar; and sessions saved in the old
     *  shared jar do not migrate into a fresh profile, so
     *  a connector may ask for one fresh sign-in. */
    val activeEnvId = mutableStateOf("browser")
    private val envViews = LinkedHashMap<String, WebView>()
    fun multiProfileSupported(): Boolean = try {
        WebViewFeature.isFeatureSupported(
            WebViewFeature.MULTI_PROFILE)
    } catch (e: Throwable) { false }
    private fun profileName(envId: String) =
        "crow_connector_" + envId
    fun cookieManagerFor(envId: String): CookieManager =
        try {
            if (envId != "browser" && multiProfileSupported())
                ProfileStore.getInstance()
                    .getOrCreateProfile(profileName(envId))
                    .cookieManager
            else CookieManager.getInstance()
        } catch (e: Throwable) { CookieManager.getInstance() }
    fun flushCookies(envId: String = activeEnvId.value) {
        try { cookieManagerFor(envId).flush() }
        catch (e: Throwable) { }
    }
    /** Switch the live surface to [envId]'s own environment
     *  (main thread; posts when called off it). */
    fun switchEnv(ctx: Context, envId: String): WebView? {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post {
                switchEnv(ctx, envId) }
            return envViews[envId]
        }
        // 1.99.71 GitHub hard gate at the surface sink:
        // switching INTO the github environment (which
        // re-shows its loaded page) is opening GitHub —
        // only آرام's direct order / app-build order.
        if (envId == "github" &&
            !Crow19966GithubGate.isAllowed())
            return envViews[envId]
        activeEnvId.value = envId
        val wv = obtainEnv(ctx, envId)
        // 1.99.71 heaviness: non-active environments
        // onPause instead of running heavy SPAs in the
        // background against typing; the active one
        // resumes below. Sessions stay alive.
        // (pauseTimers is process-global — never used.)
        envViews.forEach { (id, other) ->
            if (id != envId) try { other.onPause() }
            catch (e: Throwable) { }
        }
        view = wv
        url.value = wv.url.orEmpty()
        title.value = wv.title.orEmpty()
        loading.value = false
        try { wv.onResume(); wv.resumeTimers() }
        catch (e: Throwable) { }
        return wv
    }
    /** End one connector environment for real: destroy its
     *  WebView and clear ITS profile cookies + web storage
     *  (IndexedDB included), other apps untouched. */
    fun clearEnvProfile(envId: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post {
                clearEnvProfile(envId) }
            return
        }
        envViews.remove(envId)?.let { wv ->
            try { wv.stopLoading() } catch (e: Throwable) { }
            try { (wv.parent as? ViewGroup)?.removeView(wv) }
            catch (e: Throwable) { }
            try { wv.destroy() } catch (e: Throwable) { }
            if (view === wv) view = null
        }
        try {
            if (envId != "browser" && multiProfileSupported()) {
                val profile = ProfileStore.getInstance()
                    .getOrCreateProfile(profileName(envId))
                profile.cookieManager.removeAllCookies(null)
                profile.cookieManager.flush()
                profile.webStorage.deleteAllData()
            }
        } catch (e: Throwable) { }
        if (activeEnvId.value == envId) {
            activeEnvId.value = "browser"
            url.value = ""; title.value = ""
            loading.value = false
        }
    }
    private fun trimEnvPool() {
        // Cap live environments (performance): keep browser
        // + active + the most recent few; destroy the rest.
        while (envViews.size > 4) {
            val victim = envViews.keys.firstOrNull {
                it != "browser" && it != activeEnvId.value
            } ?: return
            val wv = envViews.remove(victim) ?: return
            try { (wv.parent as? ViewGroup)?.removeView(wv) }
            catch (e: Throwable) { }
            try { wv.destroy() } catch (e: Throwable) { }
        }
    }
    /** Connector whose own hosts own [url], if any. */
    fun envForUrl(url: String): String? {
        val host = try { URL(url).host.lowercase() }
            catch (e: Throwable) { return null }
        if (host.isBlank()) return null
        return CROW19954_CONNECTORS.firstOrNull { c ->
            c.id != "browser" &&
                (crow19966AllowedHosts(c) -
                    CROW19966_AUTH_HOSTS).any { a ->
                    host == a || host.endsWith("." + a) }
        }?.id
    }
    /** Hard navigation guard: GitHub only through آرام's
     *  gate; a connector environment never leaves its own
     *  hosts. Returns true when navigation is BLOCKED. */
    fun navigationBlocked(envId: String, target: String):
            Boolean {
        if (target.startsWith("about:") ||
            target.startsWith("data:") ||
            target.startsWith("blob:")) return false
        if (crow19966IsGithubUrl(target) &&
            !Crow19966GithubGate.isAllowed()) {
            lastError.value = "GitHub ممنوع الفتح إلا " +
                "بطلب آرام المباشر أو بأمر بناء تطبيق."
            return true
        }
        if (envId != "browser") {
            val c = crow19954Connector(envId)
            if (c != null && !crow19966HostAllowed(c, target)) {
                lastError.value = "بيئة " + c.name +
                    " الخاصة لا تخرج لموقع آخر."
                return true
            }
        }
        return false
    }

    /** The one live WebView if it exists yet (never creates one).
     *  1.35.1: Crow135's send-routing guard reads the element under
     *  a generic click's coordinates through this accessor; reaching
     *  the private [view] directly broke compileDebugKotlin. */
    fun currentView(): WebView? =
        envViews[activeEnvId.value] ?: view

    /** The live popup WebView for Compose to display, or null when no
     *  popup is open. Never creates one; creation is onCreateWindow's job. */
    fun obtainPopup(): WebView? = popupView.value

    /** Close the popup and really free it: stop, blank, unparent, destroy.
     *  Safe to call when no popup is open and from any thread (WebView
     *  work is posted to the main thread when needed). State is cleared
     *  first so Compose drops the AndroidView and no late callback from
     *  the dying popup can resurrect stale url/title/loading. */
    fun closePopup() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { closePopup() }
            return
        }
        val popup = popupView.value
        popupView.value = null
        popupUrl.value = ""
        popupTitle.value = ""
        popupLoading.value = false
        if (popup != null) destroyPopupView(popup)
    }

    /** Low-level teardown of one popup instance. Clients are detached
     *  before loading about:blank so the blank page cannot write back
     *  into popupUrl/popupTitle/popupLoading after they were cleared. */
    private fun destroyPopupView(popup: WebView) {
        try { popup.stopLoading() } catch (_: Throwable) { }
        try {
            popup.webChromeClient = null
            // setWebViewClient is @NonNull, so detach with a plain
            // default client instead of null.
            popup.webViewClient = WebViewClient()
        } catch (_: Throwable) { }
        try { popup.loadUrl("about:blank") } catch (_: Throwable) { }
        try { (popup.parent as? ViewGroup)?.removeView(popup) } catch (_: Throwable) { }
        try { popup.destroy() } catch (_: Throwable) { }
        try { CookieManager.getInstance().flush() } catch (_: Throwable) { }
    }

    /** Real screenshot of what is actually on screen: the popup when one
     *  is displayed, otherwise the main WebView. PixelCopy first (the
     *  WebView's region of its Window — there is no PixelCopy overload
     *  taking a plain View; the Window overload needs API 26+, which is
     *  also this app's minSdk), falling back to drawing the WebView into
     *  a Bitmap. Null when there is no laid-out WebView or capture fails.
     *  Everything runs on the main thread; only the PixelCopy completion
     *  callback lands on its HandlerThread. */
    suspend fun captureBitmap(): Bitmap? = withContext(Dispatchers.Main) {
        val target = popupView.value?.takeIf {
            it.isAttachedToWindow && it.width > 0 && it.height > 0
        } ?: view ?: return@withContext null
        val w = target.width
        val h = target.height
        if (w <= 0 || h <= 0) return@withContext null
        if (Build.VERSION.SDK_INT >= 26 && target.isAttachedToWindow &&
            target.windowToken != null && target.isShown) {
            captureViaPixelCopy(target, w, h)?.let { return@withContext it }
        }
        // Fallback: software draw. Works unattached too as long as the
        // WebView was laid out, but hardware-only content (some video /
        // WebGL surfaces) may come out blank — that is why PixelCopy is
        // tried first whenever a real window is available.
        try {
            target.invalidate()
            delay(50)
            // The popup may have been closed/replaced while waiting;
            // drawing a destroyed WebView is not safe, so bail out.
            if (target !== view && target !== popupView.value) return@withContext null
            if (target.width <= 0 || target.height <= 0) return@withContext null
            val bmp = Bitmap.createBitmap(
                target.width, target.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(0xFF0D0D14.toInt())
            target.draw(canvas)
            bmp
        } catch (_: Throwable) {
            null
        }
    }

    /** PixelCopy of [target]'s rectangle inside its Window. Returns null
     *  (caller falls back to draw) when no Window can be found, the
     *  rectangle is not fully inside the window, the copy errors, or it
     *  does not finish within 2s. Note the copy is of the window region,
     *  so any Compose overlay drawn over the WebView is in the shot. */
    private suspend fun captureViaPixelCopy(target: WebView, w: Int, h: Int): Bitmap? {
        val window = findWindow(target) ?: return null
        val decor = window.decorView
        if (decor.width <= 0 || decor.height <= 0) return null
        val loc = IntArray(2)
        target.getLocationInWindow(loc)
        val rect = Rect(loc[0], loc[1], loc[0] + w, loc[1] + h)
        if (rect.left < 0 || rect.top < 0 ||
            rect.right > decor.width || rect.bottom > decor.height) return null
        val bmp = try {
            Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        } catch (_: Throwable) {
            return null
        }
        val thread = HandlerThread("crow-pixelcopy")
        thread.start()
        val done = CompletableDeferred<Int>()
        try {
            PixelCopy.request(window, rect, bmp,
                PixelCopy.OnPixelCopyFinishedListener { result ->
                    done.complete(result)
                    thread.quitSafely()
                }, Handler(thread.looper))
        } catch (_: Throwable) {
            thread.quitSafely()
            bmp.recycle()
            return null
        }
        val result = withTimeoutOrNull(2000) { done.await() }
        if (result == PixelCopy.SUCCESS) return bmp
        // On timeout the copy may still be writing into bmp, so it must
        // not be recycled here; the listener above still quits the
        // thread when the copy eventually finishes. On a real error
        // result the copy is over and recycling is safe.
        if (result != null) bmp.recycle()
        return null
    }

    /** The Activity Window hosting [target], if any. The WebView itself
     *  is created with the application context, so walk up the parent
     *  chain (the Compose AndroidView container carries the Activity
     *  context) unwrapping ContextWrappers at each level. */
    private fun findWindow(target: View): Window? {
        var v: View? = target
        while (v != null) {
            var ctx: Context? = v.context
            while (ctx != null) {
                if (ctx is Activity) return ctx.window
                ctx = (ctx as? ContextWrapper)?.baseContext
            }
            v = v.parent as? View
        }
        return null
    }

    @Volatile private var retriedLoad19910 = ""
    @Volatile private var pageDone: CompletableDeferred<Boolean>? = null
    @Volatile var onPageFinishedHook: ((String) -> Unit)? = null

    fun obtain(ctx: Context): WebView =
        obtainEnv(ctx, activeEnvId.value)

    fun obtainEnv(ctx: Context, envId: String): WebView {
        envViews[envId]?.let {
            if (envId == activeEnvId.value) view = it
            // 1.99.66 performance: never force layoutParams
            // (a layout pass) when they already fill.
            val lp = it.layoutParams
            if (lp == null ||
                lp.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                lp.height != ViewGroup.LayoutParams.MATCH_PARENT)
                it.layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT)
            return it
        }
        val wv = WebView(ctx.applicationContext)
        // Private profile BEFORE any load/policy, so this
        // connector's session storage is its own.
        try {
            if (envId != "browser" && multiProfileSupported()) {
                ProfileStore.getInstance()
                    .getOrCreateProfile(profileName(envId))
                WebViewCompat.setProfile(wv, profileName(envId))
            }
        } catch (e: Throwable) { }
        applyBrowserPolicy(wv, ctx, envId)
        wv.webChromeClient = object : WebChromeClient() {
            override fun onReceivedTitle(v: WebView?, t: String?) {
                if (envId == activeEnvId.value &&
                    !t.isNullOrBlank()) title.value = t
            }
            override fun onProgressChanged(v: WebView?, newProgress: Int) {
                if (envId != activeEnvId.value) return
                progress.value = newProgress
                loading.value = newProgress in 1..99
                // مزامنة حية: عنوان/رابط الصفحة الحالية لحظة بلحظة،
                // حتى تنقلات SPA التي لا تطلق onPageStarted.
                v?.url?.takeIf { it.isNotBlank() && it != url.value }?.let {
                    url.value = it; LiveWork.browser(it)
                }
                v?.title?.takeIf { it.isNotBlank() }?.let { title.value = it }
            }
            // CAPTCHA/2FA ونوافذ الدخول تظهر لآرام مباشرة داخل الشاشة
            // الحية ليتفاعل معها بنفسه — عرض لا تجاوز أبداً.
            override fun onCreateWindow(v: WebView?, isDialog: Boolean,
                isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean =
                createPopupWindow(v, resultMsg)
        }
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                // 1.99.66: GitHub gate + connector host lock
                // enforced on EVERY navigation, agent click,
                // redirect or آرام's own tap alike; never
                // handed to an external browser either.
                val target = req?.url?.toString().orEmpty()
                if (target.isNotBlank() &&
                    navigationBlocked(envId, target))
                    return true
                if (envId == activeEnvId.value &&
                    target.isNotBlank()) {
                    url.value = target; LiveWork.browser(target)
                }
                return false
            }
            override fun doUpdateVisitedHistory(v: WebView?, u: String?,
                                                isReload: Boolean) {
                if (envId != activeEnvId.value) return
                // تنقلات SPA (تيليغرام/يوتيوب/غيتهاب) تغيّر الرابط دون
                // تحميل صفحة جديدة: الشريط يتبعها فوراً لا يبقى قديماً.
                if (!u.isNullOrBlank() && u != url.value) {
                    url.value = u; LiveWork.browser(u)
                }
                v?.title?.takeIf { it.isNotBlank() }?.let { title.value = it }
            }
            override fun onPageStarted(v: WebView?, u: String?, favicon: Bitmap?) {
                // Server redirects bypass shouldOverride:
                // stop a blocked page the moment it starts.
                if (!u.isNullOrBlank() &&
                    navigationBlocked(envId, u)) {
                    try { v?.stopLoading() }
                    catch (e: Throwable) { }
                    if (envId == activeEnvId.value)
                        loading.value = false
                    return
                }
                if (envId != activeEnvId.value) return
                loading.value = true; progress.value = 5
                if (!u.isNullOrBlank()) { url.value = u; LiveWork.browser(u) }
                moveMouse(0.5f, 0.08f, "شريط العنوان")
            }
            override fun onPageFinished(v: WebView?, u: String?) {
                flushCookies(envId)
                if (envId != activeEnvId.value) return
                loading.value = false; progress.value = 100
                if (!u.isNullOrBlank()) { url.value = u; LiveWork.browser(u) }
                title.value = v?.title ?: title.value
                pageDone?.complete(true)
                if (!u.isNullOrBlank()) onPageFinishedHook?.invoke(u)
            }
            override fun onReceivedError(v: WebView?, req: WebResourceRequest?,
                                         err: WebResourceError?) {
                if (envId != activeEnvId.value) return
                if (req?.isForMainFrame == true) {
                    // 1.99.10: one automatic cache-bypass retry
                    // so a transient/DNS/cache failure does not
                    // leave a dead blank page.
                    val code = err?.errorCode ?: 0
                    val failing = req.url?.toString().orEmpty()
                    if (crow19910ShouldRetryLoad(code,
                            retriedLoad19910 == failing) &&
                        failing.isNotBlank()) {
                        retriedLoad19910 = failing
                        lastError.value = "أعيد تحميل الصفحة…"
                        v?.postDelayed({
                            try {
                                v.settings.cacheMode =
                                    android.webkit.WebSettings
                                        .LOAD_NO_CACHE
                                v.loadUrl(failing)
                                v.settings.cacheMode =
                                    android.webkit.WebSettings
                                        .LOAD_DEFAULT
                            } catch (e: Throwable) { }
                        }, 800)
                    } else {
                        lastError.value =
                            err?.description?.toString()
                                ?: "خطأ تحميل"
                        loading.value = false
                        pageDone?.complete(false)
                    }
                }
            }
        }
        envViews[envId] = wv
        if (envId == activeEnvId.value) view = wv
        trimEnvPool()
        return wv
    }

    fun detach(v: WebView) {
        // Keep the single WebView (and its cookies/session) alive for the
        // next surface; only unparent it, and flush cookies to disk.
        // 1.94 (آرام live): music (Spotify or any desktop web
        // app) keeps playing uninterrupted in the background —
        // mark what was playing, unparent, then resume the
        // WebView and keep the page "visible" so Chromium and
        // the site do not pause playback.
        try { v.evaluateJavascript(crow194MarkMediaJs(), null) }
        catch (_: Throwable) { }
        try { CookieManager.getInstance().flush() } catch (e: Throwable) { }
        (v.parent as? ViewGroup)?.removeView(v)
        keepMediaAlive(v)
    }

    /** Resume media playback after backgrounding/detach. */
    fun keepMediaAlive(v: WebView? = view) {
        val wv = v ?: return
        try { wv.onResume() } catch (_: Throwable) { }
        try { wv.resumeTimers() } catch (_: Throwable) { }
        try {
            wv.evaluateJavascript(crow194KeepMediaJs(), null)
        } catch (_: Throwable) { }
    }

    /** One browser policy for the main WebView and every popup, so a
     *  popup (OAuth/CAPTCHA/2FA) runs with exactly the same JS, DOM
     *  storage, third-party cookies, mixed-content mode and UA as the
     *  page that opened it — sessions started in the popup are the same
     *  cookie jar the main WebView uses. */
    private fun applyBrowserPolicy(wv: WebView, ctx: Context,
            envId: String = "browser") {
        // متصفح كامل بJavaScript حقيقي للمواقع الحديثة: JS + DOM storage
        // + cookies + localStorage + تنزيل ملفات + وسائط دون إيماءة.
        wv.settings.javaScriptEnabled = true
        wv.settings.domStorageEnabled = true
        wv.settings.databaseEnabled = true
        wv.settings.mediaPlaybackRequiresUserGesture = false
        wv.settings.mixedContentMode =
            android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        wv.settings.setSupportZoom(true)
        wv.settings.builtInZoomControls = false
        wv.settings.displayZoomControls = false
        wv.settings.textZoom = 100
        wv.settings.offscreenPreRaster = true
        wv.settings.allowContentAccess = true
        try { wv.settings.safeBrowsingEnabled = true } catch (_: Throwable) {}
        wv.settings.javaScriptCanOpenWindowsAutomatically = true
        wv.settings.setSupportMultipleWindows(true)
        // ملء عرض النافذة فعلاً: viewport بعرض الجهاز لا صفحة مكتبية
        // مصغّرة تترك شريطاً أبيض يقسم الشاشة.
        wv.settings.loadWithOverviewMode = false
        wv.settings.useWideViewPort = false
        wv.setInitialScale(0)
        wv.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT)
        wv.setBackgroundColor(0xFF0D0D14.toInt())
        // Cookies/sessions persist across card, live screen, login screen
        // and popups; nothing here ever clears them.
        wv.settings.cacheMode = android.webkit.WebSettings.LOAD_DEFAULT
        wv.settings.userAgentString = USER_AGENT
        val cookies = cookieManagerFor(envId)
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(wv, true)
        val appCtx = ctx.applicationContext
        wv.setDownloadListener { downloadUrl, _, contentDisposition, mime, _ ->
            // تنزيل حقيقي داخل كمبيوتر الغراب (workspace/downloads).
            try {
                val name = android.webkit.URLUtil.guessFileName(
                    downloadUrl, contentDisposition, mime)
                val req = android.app.DownloadManager.Request(
                    android.net.Uri.parse(downloadUrl))
                req.setNotificationVisibility(
                    android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS, "الغراب/$name")
                (appCtx.getSystemService(Context.DOWNLOAD_SERVICE) as?
                    android.app.DownloadManager)?.enqueue(req)
                lastError.value = "ينزّل $name إلى تنزيلات/الغراب"
            } catch (e: Throwable) {
                lastError.value = "تعذّر بدء التنزيل: ${e.message}"
            }
        }
    }

    /** Real onCreateWindow: build the child WebView, publish it in
     *  [popupView] so Compose actually displays it (previously it was
     *  handed to the transport and never shown, so it leaked invisibly),
     *  then give it to the transport. Any previous popup is destroyed
     *  after the transport is sent — including when the new window was
     *  opened from inside the old popup — so popups never accumulate.
     *  آرام drives it himself: [userControl] goes true as it appears. */
    private fun createPopupWindow(parent: WebView?,
                                  resultMsg: android.os.Message?): Boolean {
        val msg = resultMsg ?: return false
        val transport = msg.obj as? WebView.WebViewTransport ?: return false
        val ctx = parent?.context ?: view?.context ?: return false
        val popup = try { WebView(ctx) } catch (_: Throwable) { return false }
        // Popup (OAuth/CAPTCHA/2FA) lives in the SAME
        // private environment as its parent page.
        try {
            val envId = activeEnvId.value
            if (envId != "browser" && multiProfileSupported()) {
                ProfileStore.getInstance()
                    .getOrCreateProfile(profileName(envId))
                WebViewCompat.setProfile(popup,
                    profileName(envId))
            }
        } catch (e: Throwable) { }
        applyBrowserPolicy(popup, ctx, activeEnvId.value)
        popup.webChromeClient = popupChromeClient()
        popup.webViewClient = popupViewClient()
        val previous = popupView.value
        val prevUrl = popupUrl.value
        val prevTitle = popupTitle.value
        val prevLoading = popupLoading.value
        // Publish before sendToTarget so the popup's first callbacks
        // already pass the identity checks in its clients.
        popupUrl.value = ""
        popupTitle.value = ""
        popupLoading.value = true
        popupView.value = popup
        transport.webView = popup
        try {
            msg.sendToTarget()
        } catch (_: Throwable) {
            // Hand-off failed: restore the previous popup untouched and
            // free the new one instead of leaking it.
            popupView.value = previous
            popupUrl.value = prevUrl
            popupTitle.value = prevTitle
            popupLoading.value = prevLoading
            destroyPopupView(popup)
            return false
        }
        if (previous != null && previous !== popup) destroyPopupView(previous)
        userControl.value = true
        return true
    }

    /** Popup chrome: mirrors url/title/loading into the popup state,
     *  routes nested window.open through the same single-popup path,
     *  and honours window.close() from the page. Callbacks from a
     *  replaced/destroyed popup are ignored by identity check. */
    private fun popupChromeClient(): WebChromeClient = object : WebChromeClient() {
        override fun onReceivedTitle(v: WebView?, t: String?) {
            if (v === popupView.value && !t.isNullOrBlank()) popupTitle.value = t
        }
        override fun onProgressChanged(v: WebView?, newProgress: Int) {
            if (v !== popupView.value) return
            popupLoading.value = newProgress in 1..99
            v?.url?.takeIf { it.isNotBlank() }?.let { popupUrl.value = it }
            v?.title?.takeIf { it.isNotBlank() }?.let { popupTitle.value = it }
        }
        override fun onCreateWindow(v: WebView?, isDialog: Boolean,
            isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean =
            createPopupWindow(v, resultMsg)
        override fun onCloseWindow(window: WebView?) {
            when {
                window == null || window === popupView.value -> closePopup()
                // A stale popup asking to close must not close its
                // replacement; just make sure it is really freed.
                else -> destroyPopupView(window)
            }
        }
    }

    /** Popup navigation: stays inside the popup (never handed to an
     *  external browser) and mirrors url/title/loading live, SPA
     *  navigations included. */
    private fun popupViewClient(): WebViewClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(v: WebView?,
                                              req: WebResourceRequest?): Boolean {
            val target = req?.url?.toString().orEmpty()
            if (target.isNotBlank() &&
                navigationBlocked(activeEnvId.value, target))
                return true
            if (v === popupView.value && target.isNotBlank())
                popupUrl.value = target
            return false
        }
        override fun doUpdateVisitedHistory(v: WebView?, u: String?,
                                            isReload: Boolean) {
            if (v !== popupView.value) return
            if (!u.isNullOrBlank()) popupUrl.value = u
            v?.title?.takeIf { it.isNotBlank() }?.let { popupTitle.value = it }
        }
        override fun onPageStarted(v: WebView?, u: String?, favicon: Bitmap?) {
            if (v !== popupView.value) return
            popupLoading.value = true
            if (!u.isNullOrBlank()) popupUrl.value = u
        }
        override fun onPageFinished(v: WebView?, u: String?) {
            if (v !== popupView.value) return
            popupLoading.value = false
            if (!u.isNullOrBlank()) popupUrl.value = u
            v?.title?.takeIf { it.isNotBlank() }?.let { popupTitle.value = it }
            CookieManager.getInstance().flush()
        }
        override fun onReceivedError(v: WebView?, req: WebResourceRequest?,
                                     err: WebResourceError?) {
            if (v !== popupView.value) return
            if (req?.isForMainFrame == true) {
                lastError.value = err?.description?.toString() ?: "خطأ تحميل"
                popupLoading.value = false
            }
        }
    }

    fun moveMouse(x: Float, y: Float, label: String, click: Boolean = false) {
        // 1.49: no mouse pill after Aram's stop latch.
        if (Crow141Stop.latchedAt > 0) { mouseLabel.value = ""; return }
        mouseX.value = x.coerceIn(0.02f, 0.98f)
        mouseY.value = y.coerceIn(0.02f, 0.98f)
        // 1.46.0 (آرام's upper arrow): the red pill shows exactly
        // what he does now in ONE short word, never a long phrase.
        mouseLabel.value = crow146ShortMouseLabel(label)
        if (click) clickPulse.value++
    }

    fun networkBadge(): String = when {
        TorState.active.value -> "🧅 Tor مدمج مفعّل — خروج ${TorState.exitIp.value}"
        VpnState.activeCountry.value.isNotBlank() -> "🛡️ VPN ${VpnState.activeCountry.value} مفعّل ومتحقق"
        else -> "اتصال مباشر"
    }

    /** Tiny in-screen badge: only shown when VPN/Tor is really active. */
    fun networkBadgeShort(): String = when {
        TorState.active.value -> "🧅 Tor"
        VpnState.activeCountry.value.isNotBlank() -> "🛡️ VPN ${VpnState.activeCountry.value}"
        else -> ""
    }

    fun applyTorProxy(port: Int) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                val config = ProxyConfig.Builder()
                    .addProxyRule("socks5://127.0.0.1:$port")
                    .addDirect()
                    .build()
                ProxyController.getInstance().setProxyOverride(
                    config, Executors.newSingleThreadExecutor()) {}
            }
        } catch (e: Throwable) { /* SOCKS fetch still routes via Tor */ }
    }

    /** Agent-tunnel SOCKS5 for the live WebView only (1.30 VPN). */
    fun applyTunnelProxy(host: String, port: Int) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                val config = ProxyConfig.Builder()
                    .addProxyRule("socks5://$host:$port")
                    .addDirect()
                    .build()
                ProxyController.getInstance().setProxyOverride(
                    config, Executors.newSingleThreadExecutor()) {}
            }
        } catch (e: Throwable) { }
    }

    fun clearProxy() {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
                ProxyController.getInstance().clearProxyOverride(
                    Executors.newSingleThreadExecutor()) {}
            }
        } catch (e: Throwable) { }
    }

    /** 1.58: show a real page in the live window NOW without
     *  blocking the caller on page load — the page loads live in
     *  the window while work (e.g. a build-status API poll)
     *  continues. Same address + reload = real refresh so the
     *  visible status updates; same address without reload is
     *  left alone (no flicker). */
    suspend fun showLive(ctx: Context, target: String,
                         reload: Boolean = false,
                         label: String = "") =
        withContext(Dispatchers.Main) {
            val target = crow19910NormalizeUrl(target)
            if (activeEnvId.value == "browser")
                envForUrl(target)?.let { switchEnv(ctx, it) }
            if (navigationBlocked(activeEnvId.value, target))
                return@withContext
            val wv = obtain(ctx)
            try { wv.onResume(); wv.resumeTimers() }
            catch (e: Throwable) { }
            userControl.value = false
            if (label.isNotBlank()) moveMouse(0.5f, 0.08f, label)
            when {
                wv.url == target && reload -> wv.reload()
                wv.url != target -> {
                    url.value = target
                    LiveWork.browser(target)
                    wv.loadUrl(target)
                }
                else -> LiveWork.browser(target)
            }
        }

    suspend fun open(ctx: Context, target: String): Boolean = withContext(Dispatchers.Main) {
        val target = crow19910NormalizeUrl(target)
        if (activeEnvId.value == "browser")
            envForUrl(target)?.let { switchEnv(ctx, it) }
        if (navigationBlocked(activeEnvId.value, target))
            return@withContext false
        val wv = obtain(ctx)
        try { wv.onResume(); wv.resumeTimers() }
        catch (e: Throwable) { }
        userControl.value = false // Crow drives when he opens a page himself
        url.value = target
        LiveWork.browser(target)
        moveMouse(0.5f, 0.08f, "يفتح ${hostOf(target)}")
        val done = CompletableDeferred<Boolean>()
        pageDone = done
        // Same address again = real reload of the one live WebView, so the
        // card/screen visibly refreshes instead of showing a stale page.
        if (wv.url == target) wv.reload() else wv.loadUrl(target)
        withTimeoutOrNull(45000) { done.await() } ?: false
    }

    private suspend fun js(script: String): String = withContext(Dispatchers.Main) {
        val wv = view ?: return@withContext ""
        val d = CompletableDeferred<String>()
        wv.evaluateJavascript(script) { d.complete(it ?: "null") }
        withTimeoutOrNull(20000) { d.await() } ?: "null"
    }

    private fun unquote(raw: String): String =
        runCatching { JSONObject("{\"v\":$raw}").optString("v") }.getOrElse { raw.trim('"') }

    /** 1.99.60: storage key NAMES of the current origin
     *  only — values are never read, returned or stored.
     *  Proves a signed-in session for services like
     *  Telegram Web whose auth lives in localStorage. */
    suspend fun storageKeyNames(): List<String> {
        val raw = js("(function(){var k=[];try{" +
            "for(var i=0;i<localStorage.length;i++)" +
            "k.push(localStorage.key(i));}catch(e){}" +
            "try{for(var j=0;j<sessionStorage.length;j++)" +
            "k.push(sessionStorage.key(j));}catch(e){}" +
            "return k.join('\\n');})()")
        return unquote(raw).lines()
            .map { it.trim() }.filter { it.isNotBlank() }
    }

    suspend fun extractText(): String {
        val raw = js("(function(){return (document.title||'')+'\\n'+(document.body?document.body.innerText:'');})()")
        return unquote(raw).take(12000)
    }

    /** 1.31 perception: what Crow actually sees in his live browser
     *  (DOM text + interactive elements + login/CAPTCHA/media state).
     *  Internal snapshot for his decision — never sent to Aram. */
    suspend fun perceptionJson(): String {
        val raw = js(PERCEPTION_JS)
        val text = unquote(raw)
        return if (text.startsWith("{")) text else ""
    }

    /** Click a real element by visible text; mouse moves to its real rect. */
    suspend fun clickText(text: String): String {
        val q = JSONObject.quote(text)
        val raw = js(
            "(function(){var els=[].slice.call(document.querySelectorAll('a,button,[role=button],input[type=submit]'));" +
            "var e=els.find(function(x){return (x.innerText||x.value||'').trim().toLowerCase().indexOf($q.toLowerCase())>=0;});" +
            "if(!e)return 'not-found';" +
            "e.scrollIntoView({block:'center'});var r=e.getBoundingClientRect();" +
            "var x=(r.left+r.width/2)/window.innerWidth,y=(r.top+r.height/2)/window.innerHeight;" +
            "setTimeout(function(){e.click();},650);" +
            "return JSON.stringify({x:x,y:y,label:(e.innerText||e.value||'').trim().slice(0,60)});})()")
        val o = runCatching { JSONObject(unquote(raw)) }.getOrNull()
            ?: return "ما لقيت عنصراً فيه «$text» بالصفحة الحالية."
        moveMouse(o.optDouble("x", 0.5).toFloat(), o.optDouble("y", 0.5).toFloat(),
            "يضغط: ${o.optString("label")}", click = true)
        delay(1800)
        return "ضغطت فعلياً على «${o.optString("label")}» والآن على: ${url.value}\n" + extractText().take(6000)
    }

    /** Fill + submit login with Crow's encrypted credentials. Secrets are read
     *  here inside the app only — never returned to the model or logged.
     *  Returns submitted / needs-user (CAPTCHA/OTP) / no-form / no-credentials. */
    suspend fun fillLogin(store: CrowStore): String {
        val email = store.secrets.get("agent_email")
        val pass = store.secrets.get("agent_email_pass")
        if (email.isBlank() || pass.isBlank()) return "no-credentials"
        val jsEmail = JSONObject.quote(email)
        val jsPass = JSONObject.quote(pass)
        val raw = js(
            "(function(){var t=document.body?document.body.innerText.toLowerCase():'';" +
            "var captcha=!!document.querySelector('iframe[src*=captcha i],iframe[src*=recaptcha i],.g-recaptcha,[class*=captcha i]')||t.indexOf('verify you are human')>=0;" +
            "var otp=!!document.querySelector('input[autocomplete=one-time-code],input[name*=otp i]');" +
            "if(captcha||otp)return JSON.stringify({s:'needs-user'});" +
            "function setVal(e,v){if(!e)return null;e.scrollIntoView({block:'center'});e.focus();" +
            "var s=Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype,'value').set;s.call(e,v);" +
            "e.dispatchEvent(new Event('input',{bubbles:true}));e.dispatchEvent(new Event('change',{bubbles:true}));" +
            "var r=e.getBoundingClientRect();return {x:(r.left+r.width/2)/window.innerWidth,y:(r.top+r.height/2)/window.innerHeight};}" +
            "var em=document.querySelector('input[type=email],input[name*=email i],input[id*=email i],input[autocomplete=username],input[name*=user i],input[type=text]');" +
            "var p=document.querySelector('input[type=password]');" +
            "var at=setVal(em,$jsEmail);" +
            "if(p){at=setVal(p,$jsPass);}" +
            "if(!em&&!p)return JSON.stringify({s:'no-form'});" +
            "var b=document.querySelector('button[type=submit],input[type=submit],button:not([type=button])');" +
            "if(p&&p.value&&b){var r=b.getBoundingClientRect();" +
            "at={x:(r.left+r.width/2)/window.innerWidth,y:(r.top+r.height/2)/window.innerHeight};" +
            "setTimeout(function(){b.click();},800);return JSON.stringify({s:'submitted',x:at.x,y:at.y});}" +
            "if(em&&!p&&b){setTimeout(function(){b.click();},800);return JSON.stringify({s:'submitted-step',x:at?at.x:.5,y:at?at.y:.5});}" +
            "return JSON.stringify({s:'filled',x:at?at.x:.5,y:at?at.y:.5});})()")
        val o = runCatching { JSONObject(unquote(raw)) }.getOrNull()
            ?: return "no-form"
        moveMouse(o.optDouble("x", 0.5).toFloat(), o.optDouble("y", 0.5).toFloat(),
            "يسجّل دخوله بنفسه", click = o.optString("s").startsWith("submitted"))
        return o.optString("s", "no-form")
    }

    fun hostOf(u: String): String = try { URL(u).host } catch (e: Throwable) { u.take(40) }
}
