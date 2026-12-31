package com.ahmet.canlitv

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.Library
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

fun testChannel(id: String, name: String, category: String = "ulusal") = Channel(
    id = id, name = name, categoryId = category, youtubeUrl = "https://www.youtube.com/@$id",
)

val ornek = testChannel("ornek", "Örnek Kanal")
val ikinci = testChannel("ikinci", "İkinci Kanal")

/** Uygulamayı gerçek durum değişiklikleriyle kurar. */
class AppHarness(
    private val compose: AppRule,
    channels: List<Channel> = listOf(ornek),
    initial: Library = Library(),
) {
    var library by mutableStateOf(initial)
    var channels by mutableStateOf(channels)

    fun start() {
        compose.setContent {
            CanliTvTheme {
                CanliTvApp(
                    channels = this.channels, versionName = "t", listNotice = null, onRetry = {},
                    library = library, onLibrary = { library = library.it() },
                )
            }
        }
        compose.waitForIdle()
    }

    /** Aynı ad birkaç bölümde görünebilir; [index] yukarıdan aşağı sıradır. */
    fun node(text: String, index: Int = 0) = compose.onAllNodes(hasText(text) and hasClickAction())[index]

    fun back() {
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }
}
