package com.ahmet.canlitv

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.ahmet.canlitv.data.Fetched
import com.ahmet.canlitv.data.StreamCheck
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.Library
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme
import org.robolectric.Shadows.shadowOf

typealias AppRule = AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>, ComponentActivity>

/** Yalnız YouTube canlı yayını olan kanal; kimlik her kanal için farklıdır. */
fun testChannel(id: String, name: String, category: String = "ulusal") = Channel(
    id = id, name = name, categoryId = category, youtubeUrl = "https://www.youtube.com/channel/${youtubeId(id)}",
)

fun youtubeId(id: String) = "UC" + id.padEnd(22, 'x').take(22)

val ornek = testChannel("ornek", "Örnek Kanal")
val ikinci = testChannel("ikinci", "İkinci Kanal")

/** Uygulamayı gerçek durum değişiklikleriyle kurar. */
class AppHarness(
    private val compose: AppRule,
    channels: List<Channel> = listOf(ornek),
    initial: Library = Library(),
    private val check: StreamCheck = StreamCheck({ _, _ -> Fetched(200, ByteArray(0)) }),
) {
    var statuses by mutableStateOf<Map<String, CheckRecord>>(emptyMap())
    var library by mutableStateOf(initial)
    var channels by mutableStateOf(channels)

    fun start() {
        compose.setContent {
            CanliTvTheme {
                CanliTvApp(
                    channels = this.channels, versionName = "t", listNotice = null, onRetry = {},
                    library = library, onLibrary = { library = library.it() },
                    statuses = statuses, onStatus = { id, record -> statuses = statuses + (id to record) },
                    check = check,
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

fun findWebViews(view: View): List<WebView> = when (view) {
    is WebView -> listOf(view)
    is ViewGroup -> (0 until view.childCount).flatMap { findWebViews(view.getChildAt(it)) }
    else -> emptyList()
}

fun AppRule.webViews(): List<WebView> = findWebViews(activity.window.decorView)

/** YouTube oynatıcısının sayfadan uygulamaya gönderdiği olayı taklit eder. */
fun AppRule.youtubeEvent(name: String, code: Int? = null) {
    val view = webViews().single()
    runOnUiThread {
        val bridge = shadowOf(view).getJavascriptInterface("CanliTv")
        val method = bridge.javaClass.methods.single { it.name == name }.apply { isAccessible = true }
        if (code == null) method.invoke(bridge) else method.invoke(bridge, code)
        shadowOf(Looper.getMainLooper()).idle()
    }
    waitForIdle()
}
