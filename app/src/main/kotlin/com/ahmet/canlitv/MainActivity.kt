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
import com.ahmet.canlitv.data.LibraryStore
import com.ahmet.canlitv.data.ListOrigin
import com.ahmet.canlitv.data.RefreshResult
import com.ahmet.canlitv.data.StatusStore
import com.ahmet.canlitv.data.listNotice
import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.Library
import com.ahmet.canlitv.ui.CanliTvApp
import com.ahmet.canlitv.ui.theme.CanliTvTheme
import java.io.File
import kotlin.concurrent.thread

/**
 * Kanal listesinin adresi tek yerde: gradle.properties içindeki `channelListUrl`.
 * APK'daki `channels.json` yalnız hiç liste indirilememişse kullanılan yedektir.
 */
object AppContainer {
    fun channelRepository(context: Context): ChannelRepository =
        CachedChannelRepository(
            cacheFile = File(context.filesDir, "channels.json"),
            download = HttpsDownloader(BuildConfig.CHANNEL_LIST_URL),
            bundled = { context.assets.open("channels.json").use { it.readBytes().decodeToString() } },
        )
}

class MainActivity : ComponentActivity() {
    private lateinit var repository: ChannelRepository
    private var channels by mutableStateOf<List<Channel>>(emptyList())
    private var notice by mutableStateOf<String?>(null)
    private var refreshing = false
    private var origin = ListOrigin.NONE
    private lateinit var libraryStore: LibraryStore
    private var library by mutableStateOf(Library())
    private lateinit var statusStore: StatusStore
    private var statuses by mutableStateOf<Map<String, CheckRecord>>(emptyMap())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = AppContainer.channelRepository(applicationContext)
        repository.load().let {
            channels = it.channels
            origin = it.origin
        }
        libraryStore = LibraryStore(File(filesDir, "kitaplik.txt"))
        library = libraryStore.load()
        statusStore = StatusStore(File(filesDir, "durum.txt"))
        statuses = statusStore.load()
        val version = appVersion()
        setContent {
            CanliTvTheme {
                CanliTvApp(
                    channels = channels,
                    versionName = version,
                    listNotice = notice,
                    onRetry = ::refresh,
                    library = library,
                    onLibrary = { change ->
                        library = library.change()
                        libraryStore.save(library)
                    },
                    statuses = statuses,
                    onStatus = { id, record ->
                        statuses = statuses + (id to record)
                        statusStore.save(statuses)
                    },
                )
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
                // Başarılı sonuçtan sonra ekrandaki liste artık cihazdaki kayıttır.
                if (result !is RefreshResult.Failed) origin = ListOrigin.CACHE
                notice = (result as? RefreshResult.Failed)?.let { listNotice(it, origin) }
            }
        }
    }

    private fun appVersion(): String =
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
}
