package com.ahmet.canlitv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.performTouchInput
import com.ahmet.canlitv.ui.SEARCH_FIELD
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Parmakla kullanım, dik telefon ekranı. `performClick` yerine gerçek dokunma olayı gönderilir. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h850dp-port-xhdpi")
class TouchTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun AppHarness.tap(text: String, index: Int = 0) {
        node(text, index).performTouchInput { click() }
        compose.waitForIdle()
    }

    private fun tapStar(description: String) {
        compose.onNodeWithContentDescription(description).performTouchInput { click() }
        compose.waitForIdle()
    }

    @Test
    fun tappingCategoryAndChannelOpensThemAndBackReturns() {
        val app = AppHarness(compose).apply { start() }
        app.tap("Ulusal")
        app.tap("Örnek Kanal")
        app.node("Çıkış").assertIsDisplayed()
        app.back()
        app.node("Örnek Kanal").assertIsDisplayed()
        app.back()
        app.node("Ulusal").assertIsDisplayed()
    }

    @Test
    fun starAndLongPressToggleFavoritesWithoutOpening() {
        val app = AppHarness(compose).apply { start() }
        app.tap("Ulusal")
        tapStar("Örnek Kanal favorilere ekle")
        assertEquals(listOf("ornek"), app.library.favorites)
        compose.onNodeWithText("Çıkış").assertDoesNotExist()

        app.tap("Favoriler")
        app.node("Örnek Kanal").assertIsDisplayed()
        app.node("Örnek Kanal").performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), app.library.favorites)
        compose.onNodeWithText("Henüz favori kanalınız yok", substring = true).assertIsDisplayed()
    }

    @Test
    fun onlyActuallyOpenedChannelsEnterTheHistoryAndItCanBeCleared() {
        val app = AppHarness(compose, listOf(ornek, ikinci)).apply { start() }
        app.tap("Ulusal")
        app.tap("Örnek Kanal")
        // Görüntü başlamadan geçmişe yazılmaz.
        assertEquals(emptyList<String>(), app.library.recents)
        compose.youtubeEvent("state", 1)
        // İlk Geri kontrolleri gizler, ikincisi kanal listesine döner.
        app.back()
        app.back()
        app.tap("İkinci Kanal")
        compose.youtubeEvent("state", 1)
        app.back()
        app.back()
        assertEquals(listOf("ikinci", "ornek"), app.library.recents)

        app.back()
        compose.onNodeWithText("Geçmişi temizle").performScrollTo().performTouchInput { click() }
        compose.waitForIdle()
        assertEquals(emptyList<String>(), app.library.recents)
    }

    @Test
    fun searchAndCategoryFilterByTouch() {
        val app = AppHarness(compose, listOf(ornek, ikinci)).apply { start() }
        app.tap("Kanal Ara")
        compose.onNodeWithTag(SEARCH_FIELD).performTextInput("İKİNCİ")
        compose.waitForIdle()
        app.node("İkinci Kanal").assertIsDisplayed()
        compose.onNodeWithText("Örnek Kanal").assertDoesNotExist()
        app.node("Haber").performScrollTo()
        app.tap("Haber")
        compose.onNodeWithText("Sonuç bulunamadı", substring = true).assertIsDisplayed()
    }

    @Test
    fun favoritesFollowTheChannelIdWhenTheListChanges() {
        val app = AppHarness(compose).apply { start() }
        app.tap("Ulusal")
        tapStar("Örnek Kanal favorilere ekle")
        app.tap("Favoriler")
        app.channels = listOf(testChannel("ornek", "Yeni Adlı Kanal"))
        compose.waitForIdle()
        app.node("Yeni Adlı Kanal").assertIsDisplayed()
    }

    @Test
    fun swipingScrollsTheHomeScreen() {
        val app = AppHarness(compose).apply { start() }
        fun top() = app.node("Ulusal").fetchSemanticsNode().positionInRoot.y
        val before = top()
        compose.onRoot().performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.5f) }
        compose.waitForIdle()
        assertTrue(top() < before)
    }
}
