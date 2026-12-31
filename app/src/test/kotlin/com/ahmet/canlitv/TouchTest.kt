package com.ahmet.canlitv

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performTouchInput
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Parmakla dokunma. `performClick` yerine gerçek dokunma olayı gönderilir. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w960dp-h540dp-land-xhdpi")
class TouchTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val channel = Channel(
        id = "ornek", name = "Örnek Kanal", categoryId = "ulusal",
        youtubeUrl = "https://www.youtube.com/@ornek",
    )

    private fun tap(text: String) {
        compose.onNode(hasText(text) and hasClickAction()).performTouchInput { click() }
        compose.waitForIdle()
    }

    @Test
    fun tappingCategoryAndChannelOpensThem() {
        compose.setContent {
            CanliTvTheme { CanliTvApp(channels = listOf(channel), versionName = "t", listNotice = null, onRetry = {}) }
        }
        tap("Ulusal")
        tap("Örnek Kanal")
        compose.onNode(hasText("YouTube'da aç")).assertExists()
    }
}
