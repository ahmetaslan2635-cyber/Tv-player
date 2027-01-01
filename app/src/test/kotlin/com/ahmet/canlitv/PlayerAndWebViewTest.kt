package com.ahmet.canlitv

import android.app.Application
import android.net.Uri
import android.os.Looper
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import com.ahmet.canlitv.data.Fetched
import com.ahmet.canlitv.data.StreamCheck
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType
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
import java.time.Duration
import java.util.concurrent.CountDownLatch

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

    private fun loaded(view: WebView) = shadowOf(view).lastLoadDataWithBaseURL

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

        app.tap("Resmî yayın sayfasını aç")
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
        app.tap("Kanal listesine dön")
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

    private fun waitForRetry() {
        compose.runOnUiThread { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(3)) }
        compose.waitForIdle()
    }

    @Test
    fun aFailingEmbedIsRetriedOnlyTwice() {
        open(ornek)
        repeat(3) {
            // Oynatıcı her seferinde hazır olup sonra hata veriyor.
            compose.youtubeEvent("ready")
            compose.youtubeEvent("error", 100)
            waitForRetry()
        }
        compose.onNodeWithText("çevrimdışı", substring = true).assertExists()
        assertTrue(compose.webViews().isEmpty())
    }

    @Test
    fun aPageServerErrorIsNeitherRetriedForeverNorRecorded() {
        val url = "https://example.org/canli"
        val app = open(Channel("sayfa", "Sayfa Kanalı", "ulusal", livePageUrl = url))
        app.tap("Resmî yayın sayfasını aç")
        repeat(3) {
            val view = compose.webViews().single()
            compose.runOnUiThread {
                val client = shadowOf(view).webViewClient
                client.onReceivedHttpError(view, mainFrame(url), serverError())
                // WebView hata sayfasını da "bitti" diye bildirir.
                client.onPageFinished(view, url)
            }
            waitForRetry()
        }
        compose.onNodeWithText("(500)", substring = true).assertExists()
        assertTrue(compose.webViews().isEmpty())
        assertEquals(emptyList<String>(), app.library.recents)
    }

    @Test
    fun aPageOnlyChannelOpensNothingUntilTheUserChoosesThePage() {
        val app = open(Channel("sayfa", "Sayfa Kanalı", "ulusal", livePageUrl = "https://example.org/canli"))
        assertTrue(compose.webViews().isEmpty())
        assertNull(shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity)
        compose.onNodeWithText("yayıncının resmî sayfasından", substring = true).assertExists()
        app.node("Kanal listesine dön").assertExists()
        app.node("Tekrar dene").assertDoesNotExist()
        app.tap("Resmî yayın sayfasını aç")
        assertEquals("https://example.org/canli", shadowOf(compose.webViews().single()).lastLoadedUrl)
    }

    @Test
    fun aPageTheListMarksStillOpensAtOnce() {
        val url = "https://www.tabii.com/tr/watch/live/trt1"
        val source = Source("s", SourceType.WEB, url, 1, openInApp = true)
        open(Channel("trt", "TRT 1", "ulusal", sources = listOf(source)))
        assertEquals(url, shadowOf(compose.webViews().single()).lastLoadedUrl)
    }

    private val videoThenChannel = ornek.copy(
        sources = listOf(
            Source("v", SourceType.YOUTUBE, "https://www.youtube.com/watch?v=abcdefghijk", 1),
            Source("c", SourceType.YOUTUBE, "https://www.youtube.com/channel/${youtubeId("ornek")}", 2),
        ),
        livePageUrl = "https://example.org/canli",
    )

    @Test
    fun aRefusedVideoFallsBackToTheChannelStreamThenExplainsItself() {
        val app = open(videoThenChannel)
        assertTrue("embed/abcdefghijk" in loaded(compose.webViews().single()).data)
        compose.youtubeEvent("error", 150)
        assertTrue("live_stream" in loaded(compose.webViews().single()).data)
        compose.youtubeEvent("error", 150)
        assertTrue(compose.webViews().isEmpty())
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, app.statuses["ornek"]?.status)

        app.tap("Tekrar dene")
        assertTrue("embed/abcdefghijk" in loaded(compose.webViews().single()).data)
        app.tap("Çıkış")
    }

    @Test
    fun onlyRealPlaybackMarksTheChannelAsWorking() {
        val app = open(ornek)
        compose.youtubeEvent("ready")
        assertNull(app.statuses["ornek"])
        compose.youtubeEvent("state", 1)
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, app.statuses["ornek"]?.status)
        app.tap("Çıkış")
        app.node("● Çalışıyor").assertExists()
    }

    @Test
    fun diagnosticsChecksEveryChannelAndBackReturnsToSettings() {
        val page = Channel("sayfa", "Sayfa Kanalı", "ulusal", livePageUrl = "https://example.org/canli")
        val check = StreamCheck({ _, _ -> Fetched(403, ByteArray(0)) }, { 0L })
        val app = AppHarness(compose, listOf(ornek, page), check = check).apply { start() }
        app.tap("Ayarlar")
        app.tap("Yayın Tanılama")
        app.tap("Tüm kanalları denetle")
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            app.statuses.size == 2
        }
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, app.statuses["sayfa"]?.status)
        compose.onNodeWithText("Sayfa Kanalı — Erişim kısıtlı").assertExists()
        app.back()
        app.node("Yayın Tanılama").assertExists()
    }

    @Test
    fun aLateCheckResultDoesNotEraseWhatWasWatchedMeanwhile() {
        val gate = CountDownLatch(1)
        val check = StreamCheck({ _, _ ->
            gate.await()
            Fetched(200, ByteArray(0))
        }, { 5L })
        // Video kimlikli kaynak: denetim sunucuya sorar, yani bekletilebilir.
        val video = ornek.copy(youtubeUrl = "https://www.youtube.com/watch?v=abcdefghijk")
        val app = AppHarness(compose, listOf(video), check = check).apply { start() }
        app.tap("Ayarlar")
        app.tap("Yayın Tanılama")
        app.tap("Denetle: ${ornek.name}")
        app.tap("Ana Sayfa")
        app.tap(ornek.name)
        compose.youtubeEvent("state", 1)
        app.tap("Çıkış")

        gate.countDown()
        compose.waitUntil(5_000) {
            shadowOf(Looper.getMainLooper()).idle()
            app.statuses["ornek"]?.checkedAt == 5L
        }
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, app.statuses["ornek"]?.status)
    }

    private fun serverError() = WebResourceResponse("text/html", "utf-8", 500, "Hata", emptyMap(), null)

    private fun mainFrame(url: String) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = true
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders() = emptyMap<String, String>()
    }
}
