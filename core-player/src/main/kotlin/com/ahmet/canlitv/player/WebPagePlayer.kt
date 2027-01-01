package com.ahmet.canlitv.player

import android.content.Context
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout

/** Yayıncının resmî sayfasını olduğu gibi gösterir; sayfaya kod eklenmez, yayın adresi aranmaz. */
class WebPagePlayer(
    context: Context,
    private val url: String,
    onState: (PlayerState) -> Unit,
    onTap: () -> Unit = {},
) : WebViewEngine(context, onState, onTap) {

    override val canPause = false
    override val canMute = false
    override val timeoutMs = 45_000L

    private var fullscreen: View? = null
    private var fullscreenDone: WebChromeClient.CustomViewCallback? = null

    override fun configure(view: WebView) {
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.webChromeClient = object : WebChromeClient() {
            // Sayfadaki videonun kendi tam ekran düğmesi çalışsın.
            override fun onShowCustomView(custom: View, callback: CustomViewCallback) {
                exitFullscreen()
                fullscreen = custom
                fullscreenDone = callback
                container?.addView(custom, FrameLayout.LayoutParams(MATCH, MATCH))
            }

            override fun onHideCustomView() = exitFullscreen()
        }
    }

    override fun load(view: WebView) {
        view.loadUrl(url)
    }

    override fun blocks(url: Uri): Boolean = url.scheme != "https" || url.host != Uri.parse(this.url).host

    override fun pageFinished() {
        succeeded()
        onState(PlayerState.Page)
    }

    override fun goLive() = retry()

    override fun release() {
        exitFullscreen()
        super.release()
    }

    /** Sayfanın tam ekranı açıksa kapatır. */
    fun exitFullscreen() {
        val custom = fullscreen ?: return
        fullscreen = null
        container?.removeView(custom)
        fullscreenDone?.onCustomViewHidden()
        fullscreenDone = null
    }

    val isFullscreen: Boolean get() = fullscreen != null

    /** Kumanda tuşlarını sayfaya verir veya geri alır. */
    fun setBrowsing(browsing: Boolean) {
        container?.descendantFocusability =
            if (browsing) ViewGroup.FOCUS_AFTER_DESCENDANTS else ViewGroup.FOCUS_BLOCK_DESCENDANTS
        webView?.apply {
            isFocusable = browsing
            isFocusableInTouchMode = browsing
            if (browsing) requestFocus() else clearFocus()
        }
    }
}
