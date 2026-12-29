package com.ahmet.canlitv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.ahmet.canlitv.data.ChannelRepository
import com.ahmet.canlitv.data.EmptyChannelRepository
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme

/** Elle bağımlılık enjeksiyonu. */
object AppContainer {
    val channelRepository: ChannelRepository = EmptyChannelRepository()
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val channels = AppContainer.channelRepository.channels()
        setContent {
            CanliTvTheme {
                CanliTvApp(channels = channels, versionName = appVersion())
            }
        }
    }

    private fun appVersion(): String =
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}
