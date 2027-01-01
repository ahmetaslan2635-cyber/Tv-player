package com.ahmet.canlitv.player

import android.annotation.SuppressLint
import android.content.Context
import android.net.http.SslError
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import com.ahmet.canlitv.model.PlayError

/**
 * WebView kullanan oynatıcıların ortak yanı: kurma/yok etme, sayfa hataları, sınırlı yeniden deneme.
 * WebView yok edildiğinde sesi de kesilir.
 */
abstract class WebViewEngine internal constructor(
    context: Context,
    protected val onState: (PlayerState) -> Unit,
    /** Parmakla görüntüye dokunulunca; dokunuş sayfaya da gider. */
    private val onTap: () -> Unit,
) : PlaybackEngine {

    protected val appContext: Context = context.applicationContext
    protected val handler = Handler(Looper.getMainLooper())
    protected var webView: WebView? = null
    protected var container: FrameLayout? = null
    private var viewContext: Context = context
    private var started = false
    private var failed = false
    private var errorPending = false
    private var retries = 0

    protected open val timeoutMs = 20_000L
    private val timeout = Runnable { fail(PlayError(PlayError.Kind.TIMEOUT)) }

    override fun createView(context: Context): View = FrameLayout(context).also {
        viewContext = context
        container = it
        it.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        if (started) attach()
    }

    override fun start() {
        if (started) return
        started = true
        retries = 0
        if (container != null) attach()
    }

    override fun retry() {
        retries = 0
        started = true
        if (container != null) attach()
    }

    override fun release() {
        started = false
        detach()
    }

    /** Sayfayı yeni kurulan [view] içine yükler. */
    protected abstract fun load(view: WebView)

    /** Türüne özgü WebView ayarları. */
    protected abstract fun configure(view: WebView)

    /** Ana çerçevede [url] adresine gidilmesi engellensin mi. */
    protected abstract fun blocks(url: android.net.Uri): Boolean

    protected open fun pageFinished() {}

    @SuppressLint("SetJavaScriptEnabled", "ClickableViewAccessibility")
    private fun attach() {
        val parent = container ?: return
        detach()
        failed = false
        errorPending = false
        onState(PlayerState.Loading)
        if (!isOnline(appContext)) {
            fail(PlayError(PlayError.Kind.NO_INTERNET))
            return
        }
        // Bazı televizyonlarda WebView bileşeni eksik veya bozuktur.
        val view = runCatching {
            WebView(viewContext).also { view ->
                view.settings.javaScriptEnabled = true
                view.settings.domStorageEnabled = true
                view.settings.allowFileAccess = false
                view.settings.allowContentAccess = false
                view.settings.mediaPlaybackRequiresUserGesture = false
                view.settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                view.webViewClient = client()
                view.setBackgroundColor(android.graphics.Color.BLACK)
                view.setOnTouchListener { _, event ->
                    if (event.action == MotionEvent.ACTION_UP) onTap()
                    false
                }
                configure(view)
            }
        }.getOrNull()
        if (view == null) {
            fail(PlayError(PlayError.Kind.UNSUPPORTED))
            return
        }
        webView = view
        parent.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        handler.postDelayed(timeout, timeoutMs)
        load(view)
    }

    private fun detach() {
        handler.removeCallbacksAndMessages(null)
        val view = webView ?: return
        webView = null
        container?.removeAllViews()
        view.stopLoading()
        view.destroy()
    }

    /** Yanıt geldi; zaman aşımı iptal. Tek başına başarı sayılmaz. */
    protected fun answered() {
        handler.removeCallbacks(timeout)
    }

    /** Gerçekten açıldı; yeniden deneme hakkı yenilenir. */
    protected fun succeeded() {
        answered()
        retries = 0
    }

    protected fun fail(error: PlayError) {
        // Ayrılan görünümden geç gelen olaylar ve ikinci hata yok sayılır.
        if (!started || failed) return
        failed = true
        detach()
        if (error.retryable && retries < MAX_RETRIES) {
            retries++
            onState(PlayerState.Loading)
            handler.postDelayed({ if (started) attach() }, RETRY_DELAY_MS)
        } else {
            onState(PlayerState.Failed(error))
        }
    }

    private fun client() = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
            request.isForMainFrame && blocks(request.url)

        override fun onPageFinished(view: WebView, url: String) {
            if (view === webView && !failed && !errorPending) pageFinished()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (view === webView && request.isForMainFrame) post(PlayError(kindOf(error.errorCode)))
        }

        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
            if (view === webView && request.isForMainFrame) post(PlayError(PlayError.Kind.HTTP, response.statusCode))
        }

        override fun onReceivedSslError(view: WebView, ssl: SslErrorHandler, error: SslError) {
            ssl.cancel()
            if (view === webView && error.url == view.url) post(PlayError(PlayError.Kind.SSL))
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            if (view === webView) post(PlayError(PlayError.Kind.OTHER))
            return true
        }
    }

    /** WebView kendi geri çağrısı içinde yok edilmesin. */
    private fun post(error: PlayError) {
        // WebView hata sayfasını da "yüklendi" diye bildirir; o bildirim başarı sayılmaz.
        errorPending = true
        val source = webView
        handler.post { if (webView === source) fail(error) }
    }

    private fun kindOf(code: Int): PlayError.Kind = when (code) {
        WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT, WebViewClient.ERROR_IO ->
            if (isOnline(appContext)) PlayError.Kind.UNREACHABLE else PlayError.Kind.NO_INTERNET
        WebViewClient.ERROR_TIMEOUT -> PlayError.Kind.TIMEOUT
        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE -> PlayError.Kind.SSL
        WebViewClient.ERROR_BAD_URL, WebViewClient.ERROR_UNSUPPORTED_SCHEME -> PlayError.Kind.INVALID_URL
        else -> PlayError.Kind.OTHER
    }

    protected companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    }
}
