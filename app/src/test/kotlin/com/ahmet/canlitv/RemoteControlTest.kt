package com.ahmet.canlitv

import androidx.activity.ComponentActivity
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.PlayTarget
import com.ahmet.canlitv.model.PlaybackPolicy
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-television-xhdpi")
class RemoteControlTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val channel = Channel(
        id = "ornek", name = "Örnek Kanal", categoryId = "ulusal",
        livePageUrl = "https://example.org/canli", youtubeUrl = "https://www.youtube.com/@ornek",
    )

    private fun start() = compose.setContent {
        CanliTvTheme { CanliTvApp(channels = listOf(channel), versionName = "t", listNotice = null, onRetry = {}) }
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    /** Geri tuşunu Android'de Activity işler; Compose'a tuş göndermek aynı yolu izlemez. */
    private fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun card(text: String) = compose.onNode(hasText(text) and hasClickAction())

    @Test
    fun okOpensChannelAndBackReturnsToTheSameCard() {
        start()
        compose.waitForIdle()
        card("Ulusal").assertIsFocused()

        press(Key.DirectionDown)
        card("Örnek Kanal").assertIsFocused()

        press(Key.DirectionCenter)
        card("YouTube'da aç").assertIsFocused()
        compose.onNodeWithText("Resmî sayfayı tarayıcıda aç").assertExists()

        back()
        card("Örnek Kanal").assertIsFocused()
    }

    @Test
    fun categoryScreenOpensFromRemoteAndListsItsChannels() {
        start()
        compose.waitForIdle()
        press(Key.DirectionCenter)
        card("Örnek Kanal").assertIsFocused()
        back()
        card("Ulusal").assertIsFocused()
    }

    @Test
    fun hlsAndDashSamplesStillResolveToThePlayer() {
        TestSamples.player.take(2).forEach { assertTrue(PlaybackPolicy.resolve(it) is PlayTarget.Stream) }
    }
}
