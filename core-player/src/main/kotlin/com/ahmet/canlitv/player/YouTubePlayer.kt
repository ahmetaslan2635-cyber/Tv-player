package com.ahmet.canlitv.player

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import com.ahmet.canlitv.model.PlayError
import com.ahmet.canlitv.model.YouTubeRef

/**
 * YouTube'un resmî gömülü oynatıcısı (IFrame Player API). Yayın adresi çıkarılmaz, oynatıcının
 * üzerine hiçbir şey çizilmez. Uygulama YouTube kuralı gereği kendini Referer ile tanıtır.
 */
class YouTubePlayer(
    context: Context,
    private val ref: YouTubeRef,
    onState: (PlayerState) -> Unit,
    onTap: () -> Unit = {},
) : WebViewEngine(context, onState, onTap) {

    private val origin = "https://${appContext.packageName}"
    private var muted = false

    @SuppressLint("AddJavascriptInterface")
    override fun configure(view: WebView) {
        // Kumanda tuşları uygulamanın düğmelerinde kalır.
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.webChromeClient = WebChromeClient()
        view.addJavascriptInterface(Bridge(view), "CanliTv")
    }

    override fun load(view: WebView) {
        view.loadDataWithBaseURL(origin, page(), "text/html", "utf-8", null)
    }

    /** Oynatıcıdan YouTube'a veya başka yere geçilmez. */
    override fun blocks(url: Uri): Boolean = true

    override fun play() = run("player.playVideo()")

    override fun pause() = run("player.pauseVideo()")

    override fun goLive() = run("player.seekTo(player.getDuration(),true);player.playVideo()")

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        run(if (muted) "player.mute()" else "player.unMute()")
    }

    private fun run(script: String) {
        webView?.evaluateJavascript("if(window.player&&player.playVideo){$script}", null)
    }

    private fun page() = """<!DOCTYPE html><html><head>
        <meta name="viewport" content="width=device-width,initial-scale=1">
        <meta name="referrer" content="strict-origin-when-cross-origin">
        <style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>
        </head><body>
        <iframe id="p" src="${ref.embedUrl(origin).replace("&", "&amp;")}" allow="autoplay; encrypted-media"
          referrerpolicy="strict-origin-when-cross-origin"></iframe>
        <script>
        var player;
        function onYouTubeIframeAPIReady(){player=new YT.Player('p',{events:{
          onReady:function(e){CanliTv.ready();e.target.playVideo();},
          onStateChange:function(e){CanliTv.state(e.data);},
          onError:function(e){CanliTv.error(e.data);}}});}
        </script>
        <script src="https://www.youtube.com/iframe_api"></script>
        </body></html>"""

    private inner class Bridge(private val owner: WebView) {
        private fun onMain(action: () -> Unit) {
            handler.post { if (webView === owner) action() }
        }

        @JavascriptInterface
        fun ready() = onMain {
            answered()
            if (muted) setMuted(true)
            // Otomatik başlatma engellenirse kullanıcı "Oynat"a basabilsin.
            onState(PlayerState.Paused)
        }

        @JavascriptInterface
        fun state(code: Int) = onMain {
            when (code) {
                1 -> {
                    succeeded()
                    onState(PlayerState.Playing)
                }
                2 -> onState(PlayerState.Paused)
                3 -> onState(PlayerState.Loading)
                0 -> fail(PlayError(PlayError.Kind.OFFLINE))
            }
        }

        @JavascriptInterface
        fun error(code: Int) = onMain {
            fail(
                PlayError(
                    when (code) {
                        2 -> PlayError.Kind.INVALID_URL
                        5 -> PlayError.Kind.UNSUPPORTED
                        100 -> PlayError.Kind.OFFLINE
                        101, 150 -> PlayError.Kind.NOT_EMBEDDABLE
                        else -> PlayError.Kind.OTHER
                    },
                ),
            )
        }
    }
}
