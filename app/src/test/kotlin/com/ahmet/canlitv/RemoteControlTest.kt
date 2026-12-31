package com.ahmet.canlitv

import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.test.platform.app.InstrumentationRegistry
import com.ahmet.canlitv.model.Library
import com.ahmet.canlitv.ui.SEARCH_FIELD
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Yalnız kumanda tuşlarıyla kullanım (gerçek TV değil, emülasyon). */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class RemoteControlTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun television() = InstrumentationRegistry.getInstrumentation().setInTouchMode(false)

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun holdOk() {
        compose.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(1_200)
            keyUp(Key.DirectionCenter)
        }
        compose.waitForIdle()
    }

    @Test
    fun okOpensChannelAndBackReturnsToTheSameCard() {
        val app = AppHarness(compose).apply { start() }
        app.node("Ulusal").assertIsFocused()
        press(Key.DirectionDown)
        app.node("Örnek Kanal").assertIsFocused()
        press(Key.DirectionCenter)
        app.node("Duraklat").assertIsFocused()
        app.back()
        app.node("Örnek Kanal").assertIsFocused()
    }

    @Test
    fun categoryScreenOpensAndBackReturnsToTheCategory() {
        val app = AppHarness(compose).apply { start() }
        press(Key.DirectionCenter)
        app.node("Örnek Kanal").assertIsFocused()
        app.back()
        app.node("Ulusal").assertIsFocused()
    }

    @Test
    fun holdingOkAddsAndRemovesFavoriteWithoutOpeningTheChannel() {
        val app = AppHarness(compose).apply { start() }
        press(Key.DirectionDown)
        holdOk()
        assertEquals(listOf("ornek"), app.library.favorites)
        app.node("Örnek Kanal", 1).assertIsFocused()
        compose.onNodeWithText("Çıkış").assertDoesNotExist()
        holdOk()
        assertEquals(emptyList<String>(), app.library.favorites)
        app.node("Örnek Kanal").assertIsFocused()
    }

    @Test
    fun removingTheFocusedFavoriteMovesFocusToTheNextOne() {
        val app = AppHarness(compose, listOf(ornek, ikinci), Library(favorites = listOf("ornek", "ikinci")))
        app.start()
        app.node("Örnek Kanal").assertIsFocused()
        holdOk()
        assertEquals(listOf("ikinci"), app.library.favorites)
        app.node("İkinci Kanal").assertIsFocused()
    }

    @Test
    fun emptyFavoritesScreenKeepsFocusInTheMenu() {
        val app = AppHarness(compose).apply { start() }
        app.back()
        app.node("Ana Sayfa").assertIsFocused()
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        app.node("Favoriler").assertIsFocused()
        press(Key.DirectionDown)
        app.node("Kanal Ara").assertIsFocused()
    }

    @Test
    fun searchIsUsableWithTheRemoteOnly() {
        val app = AppHarness(compose, listOf(ornek, ikinci)).apply { start() }
        app.back()
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag(SEARCH_FIELD).assertIsFocused()

        // Kutudan sola: menüye çıkılabilir, odak takılmaz. Sağa: içeriğe dönülür.
        press(Key.DirectionLeft)
        compose.onNodeWithTag(SEARCH_FIELD).assertIsNotFocused()
        val menu = listOf("Ana Sayfa", "Favoriler", "Kanal Ara", "Ayarlar")
        fun focusedInMenu() =
            menu.count { app.node(it).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true }
        assertEquals(1, focusedInMenu())
        press(Key.DirectionRight)
        assertEquals(0, focusedInMenu())

        compose.onNodeWithTag(SEARCH_FIELD).performTextInput("ornek")
        compose.waitForIdle()
        compose.onNodeWithText("İkinci Kanal").assertDoesNotExist()
        press(Key.DirectionDown)
        app.node("Tümü").assertIsFocused()
        // Kategori değişince odak filtrede kalır.
        press(Key.DirectionRight)
        press(Key.DirectionCenter)
        app.node("Ulusal").assertIsFocused()
        press(Key.DirectionDown)
        app.node("Örnek Kanal").assertIsFocused()

        press(Key.DirectionCenter)
        app.back()
        app.node("Örnek Kanal").assertIsFocused()
    }

    private fun focused(app: AppHarness, labels: List<String>): String? = labels.firstOrNull {
        compose.onAllNodes(hasText(it) and hasClickAction()).fetchSemanticsNodes()
            .any { node -> node.config.getOrNull(SemanticsProperties.Focused) == true }
    }

    @Test
    fun everyPlayerButtonIsReachableWithTheRemote() {
        val app = AppHarness(compose, listOf(ornek, ikinci)).apply { start() }
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        val labels = listOf(
            "Duraklat", "Yeniden bağlan", "Önceki kanal", "Sonraki kanal", "Sesi kapat",
            "Canlıya dön", "Tam ekran", "Çıkış",
        )
        val seen = mutableSetOf<String>()
        fun sweep(key: Key) = repeat(labels.size) {
            focused(app, labels)?.let(seen::add)
            press(key)
        }
        sweep(Key.DirectionRight)
        press(Key.DirectionDown)
        sweep(Key.DirectionLeft)
        sweep(Key.DirectionRight)
        press(Key.DirectionUp)
        sweep(Key.DirectionLeft)
        sweep(Key.DirectionRight)
        assertEquals(emptyList<String>(), labels - seen)
    }

    @Test
    fun channelKeysZapAndBackReturnsToTheList() {
        val app = AppHarness(compose, listOf(ornek, ikinci)).apply { start() }
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        press(Key.ChannelUp)
        compose.onNodeWithText("İkinci Kanal").assertExists()
        compose.onNodeWithText("Örnek Kanal").assertDoesNotExist()
        press(Key.ChannelDown)
        compose.onNodeWithText("Örnek Kanal").assertExists()
        app.back()
        app.node("Örnek Kanal").assertIsFocused()
    }
}
