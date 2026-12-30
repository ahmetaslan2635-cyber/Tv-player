package com.ahmet.canlitv.ui

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.net.http.SslError
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

private fun openInBrowser(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
    true
} catch (e: ActivityNotFoundException) {
    false
}

/** Açıklama, isteğe bağlı tarayıcı düğmesi ve geri dönüş. */
@Composable
fun NoticeScreen(
    title: String,
    body: String,
    url: String? = null,
    youtubeUrl: String? = null,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    var browserMissing by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onExit)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(96.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(body, style = MaterialTheme.typography.bodyLarge)
        if (url != null) Text(url, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (browserMissing) {
            Text(
                "Bu televizyonda adresi açabilecek bir uygulama bulunamadı. Adresi telefonunuzdan açabilirsiniz.",
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            // Odak ilk düğmededir.
            val first = Modifier.focusRequester(focus)
            if (youtubeUrl != null) {
                Button(onClick = { browserMissing = !openInBrowser(context, youtubeUrl) }, modifier = first) {
                    Text("YouTube'da aç")
                }
            }
            if (url != null) {
                Button(
                    onClick = { browserMissing = !openInBrowser(context, url) },
                    modifier = if (youtubeUrl == null) first else Modifier,
                ) { Text("Resmî sayfayı tarayıcıda aç") }
            }
            Button(onClick = onExit, modifier = if (url == null && youtubeUrl == null) first else Modifier) {
                Text("Geri")
            }
        }
    }
}

/** Uygulama içinde açılmasına izin verilen resmî sayfa. Sayfaya müdahale edilmez. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebPageScreen(name: String, url: String, onExit: () -> Unit) {
    val context = LocalContext.current
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    val webView = remember {
        // Bazı televizyonlarda WebView bileşeni eksik veya bozuktur.
        runCatching {
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        request.isForMainFrame &&
                            (request.url.scheme != "https" || request.url.host != Uri.parse(url).host)

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, e: WebResourceError) {
                        if (request.isForMainFrame) error = "Sayfa yüklenemedi: ${e.description}"
                    }

                    override fun onReceivedHttpError(
                        view: WebView,
                        request: WebResourceRequest,
                        response: WebResourceResponse,
                    ) {
                        if (request.isForMainFrame) error = "Sayfa sunucusu hata verdi (${response.statusCode})."
                    }

                    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, e: SslError) {
                        handler.cancel()
                        error = "Sayfanın güvenlik sertifikası doğrulanamadı."
                    }

                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        error = "Sayfa görüntüleyici beklenmedik şekilde kapandı."
                        return true
                    }
                }
                loadUrl(url)
            }
        }.getOrNull()
    }

    DisposableEffect(webView) {
        onDispose {
            webView?.stopLoading()
            webView?.destroy()
        }
    }

    val message = if (webView == null) "Bu televizyonda sayfa görüntüleyici (WebView) çalışmıyor." else error
    if (webView == null || message != null) {
        NoticeScreen("$name açılamadı", message.orEmpty(), url, onExit = onExit)
        return
    }

    BackHandler(onBack = onExit)
    LaunchedEffect(Unit) {
        withFrameNanos { }
        webView.requestFocus()
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.padding(horizontal = 48.dp, vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Button(onClick = onExit, modifier = Modifier.focusRequester(focus)) { Text("Geri") }
            Text(name, style = MaterialTheme.typography.titleLarge)
        }
        AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
    }
}
