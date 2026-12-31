package com.ahmet.canlitv

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.Permission
import com.ahmet.canlitv.model.PermissionStatus
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Oynatıcı ve WebView ekranlarının açıldığı denenir; video oynatma DENENMEZ. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h3000dp-port-xhdpi")
class PlayerAndWebViewTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun AppHarness.tap(text: String) {
        node(text).performTouchInput { click() }
        compose.waitForIdle()
    }

    private fun findWebView(view: View): WebView? = when (view) {
        is WebView -> view
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { findWebView(view.getChildAt(it)) }
        else -> null
    }

    @Test
    fun hlsSampleOpensThePlayerAndBackReturns() {
        val app = AppHarness(compose).apply { start() }
        app.tap("HLS denemesi")
        app.node("Geri").assertExists()
        app.node("Yeniden dene").assertExists()
        app.tap("Geri")
        app.node("HLS denemesi").assertExists()
        assertEquals(emptyList<String>(), app.library.recents)
    }

    @Test
    fun permittedWebPageLoadsAndIsRecordedWhenFinished() {
        val url = "https://example.org/canli"
        val permission = Permission(PermissionStatus.ALLOWED, "https://example.org/izin", "2026-12-31")
        val page = Channel(
            "sayfa", "Sayfa Kanalı", "ulusal",
            sources = listOf(Source("s", SourceType.WEB_PAGE, url, 1, permission)),
        )
        val app = AppHarness(compose, listOf(page)).apply { start() }
        app.tap("Sayfa Kanalı")

        val webView = findWebView(compose.activity.window.decorView)
        assertNotNull(webView)
        assertEquals(url, shadowOf(webView).lastLoadedUrl)
        compose.runOnUiThread { shadowOf(webView).webViewClient.onPageFinished(webView, url) }
        compose.waitForIdle()
        assertEquals(listOf("sayfa"), app.library.recents)
    }
}
