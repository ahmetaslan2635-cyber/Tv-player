package com.ahmet.canlitv

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ahmet.canlitv.data.CachedChannelRepository
import com.ahmet.canlitv.data.ChannelRepository
import com.ahmet.canlitv.data.HttpsDownloader
import com.ahmet.canlitv.data.RefreshResult
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme
import java.io.File
import kotlin.concurrent.thread

/** Kanal listesi APK içinde değildir; depodaki dosya değişince uygulama kendiliğinden alır. */
private const val LIST_URL =
    "https://raw.githubusercontent.com/ahmetaslan2635-cyber/tv-player/main/channels/channels.json"

/** Elle bağımlılık enjeksiyonu. */
object AppContainer {
    fun channelRepository(context: Context): ChannelRepository =
        CachedChannelRepository(File(context.filesDir, "channels.json"), HttpsDownloader(LIST_URL))
}

class MainActivity : ComponentActivity() {
    private lateinit var repository: ChannelRepository
    private var channels by mutableStateOf<List<Channel>>(emptyList())
    private var notice by mutableStateOf<String?>(null)
    private var refreshing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = AppContainer.channelRepository(applicationContext)
        channels = repository.cached()
        val version = appVersion()
        setContent {
            CanliTvTheme {
                CanliTvApp(channels = channels, versionName = version, listNotice = notice, onRetry = ::refresh)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        refresh()
    }

    private fun refresh() {
        if (refreshing) return
        refreshing = true
        if (channels.isEmpty()) notice = "Kanal listesi indiriliyor…"
        thread {
            val result = repository.refresh()
            runOnUiThread {
                refreshing = false
                if (result is RefreshResult.Updated) channels = result.channels
                notice = when {
                    result !is RefreshResult.Failed -> null
                    channels.isEmpty() -> "Kanal listesi alınamadı. İnternet bağlantınızı kontrol edin. (${result.reason})"
                    else -> "Kanal listesi güncellenemedi; kayıtlı liste gösteriliyor."
                }
            }
        }
    }

    private fun appVersion(): String =
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}
