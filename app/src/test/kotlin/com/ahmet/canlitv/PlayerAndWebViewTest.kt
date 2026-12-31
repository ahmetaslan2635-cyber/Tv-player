package com.ahmet.canlitv

import android.app.Application
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.ahmet.canlitv.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Oynatıcı ekranının davranışı denenir; gerçek video oynatma DENENMEZ. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h3000dp-port-xhdpi")
class PlayerAndWebViewTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun AppHarness.tap(text: String) {
        node(text).performTouchInput { click() }
        compose.waitForIdle()
    }

    private fun open(vararg channels: Channel): AppHarness {
        val app = AppHarness(compose, channels.toList()).apply { start() }
        app.tap(channels.first().name)
        return app
    }

    private fun loaded(view: WebView) = shadowOf(view).lastLoadedDataWithBaseURL

    private fun script(view: WebView) = shadowOf(view).lastEvaluatedJavascript

    private val withPage = ornek.copy(livePageUrl = "https://example.org/canli")

    @Test
    fun youtubeChannelPlaysInsideTheAppWithAnIdentifiedOfficialEmbed() {
        val app = open(ornek)
        val view = compose.webViews().single()
        assertEquals("https://com.ahmet.canlitv", loaded(view).baseUrl)
        assertTrue("youtube.com/embed/live_stream?channel=${youtubeId("ornek")}" in loaded(view).data)
        assertNull(shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity)

        compose.youtubeEvent("state", 1)
        assertEquals(listOf("ornek"), app.library.recents)
        app.tap("Duraklat")
        assertTrue("pauseVideo" in script(view))
        app.tap("Canlıya dön")
        assertTrue("seekTo" in script(view))
    }

    @Test
    fun zappingClosesTheOldPlayerAndKeepsSoundMuted() {
        val app = open(ornek, ikinci)
        val first = compose.webViews().single()
        app.tap("Sesi kapat")
        assertTrue("player.mute()" in script(first))

        app.tap("Sonraki kanal")
        val second = compose.webViews().single()
        assertNotSame(first, second)
        assertTrue(shadowOf(first).wasDestroyCalled())
        assertTrue(youtubeId("ikinci") in loaded(second).data)
        compose.youtubeEvent("ready")
        assertTrue("player.mute()" in script(second))
        app.node("Sesi aç").assertExists()

        app.tap("Önceki kanal")
        assertTrue(shadowOf(second).wasDestroyCalled())
        app.tap("Çıkış")
        assertTrue(compose.webViews().isEmpty())
    }

    @Test
    fun goingToTheBackgroundStopsThePlayer() {
        open(ornek)
        val first = compose.webViews().single()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertTrue(shadowOf(first).wasDestroyCalled())
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitForIdle()
        assertNotSame(first, compose.webViews().single())
    }

    @Test
    fun refusedEmbedIsExplainedAndTheOfficialPageOpensInside() {
        val app = open(withPage)
        compose.youtubeEvent("error", 150)
        compose.onNodeWithText("izin vermiyor", substring = true).assertExists()
        assertTrue(compose.webViews().isEmpty())
        assertEquals(emptyList<String>(), app.library.recents)

        app.tap("Resmî sayfayı aç")
        val page = compose.webViews().single()
        assertEquals("https://example.org/canli", shadowOf(page).lastLoadedUrl)
        compose.runOnUiThread { shadowOf(page).webViewClient.onPageFinished(page, "https://example.org/canli") }
        compose.waitForIdle()
        assertEquals(listOf("ornek"), app.library.recents)
        compose.onNodeWithText("doğrudan yayın değil", substring = true).assertExists()
        app.node("Sayfada gezin").assertExists()
    }

    @Test
    fun channelWithoutAnAddressSaysSoAndStartsNothing() {
        val app = open(Channel("bos", "Boş Kanal", "ulusal"))
        compose.onNodeWithText("geçerli bir yayın adresi yok", substring = true).assertExists()
        assertTrue(compose.webViews().isEmpty())
        app.node("Yeniden bağlan").assertDoesNotExist()
        app.tap("Çıkış")
        app.node("Boş Kanal").assertExists()
    }

    @Test
    fun hlsSampleOpensThePlayerAndExitReturns() {
        val app = AppHarness(compose).apply { start() }
        app.tap("HLS denemesi")
        app.node("Yeniden bağlan").assertExists()
        app.node("Tam ekran").assertExists()
        app.tap("Çıkış")
        app.node("HLS denemesi").assertExists()
        assertEquals(emptyList<String>(), app.library.recents)
    }
}
