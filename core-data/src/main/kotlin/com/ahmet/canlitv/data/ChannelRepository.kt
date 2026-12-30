package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelListParser
import java.io.File

sealed class RefreshResult {
    data class Updated(val channels: List<Channel>) : RefreshResult()
    object Unchanged : RefreshResult()
    data class Failed(val reason: String) : RefreshResult()
}

interface ChannelRepository {
    /** Son başarılı liste; yoksa boş. Ağa çıkmaz. */
    fun cached(): List<Channel>

    /** Uzaktaki listeyi dener. Ağa çıkar; ana iş parçacığında çağrılmaz. Hata atmaz. */
    fun refresh(): RefreshResult
}

/** Yalnız geçerli bir liste inince önbellek dosyasını değiştirir. */
class CachedChannelRepository(
    private val cacheFile: File,
    private val download: () -> String,
) : ChannelRepository {

    override fun cached(): List<Channel> =
        try {
            ChannelListParser.parse(cacheFile.readText()).channels
        } catch (e: Exception) {
            emptyList()
        }

    override fun refresh(): RefreshResult =
        try {
            val text = download()
            val channels = ChannelListParser.parse(text).channels
            val old = runCatching { cacheFile.readText() }.getOrNull()
            if (text == old) {
                RefreshResult.Unchanged
            } else {
                // Yazılamasa da indirilen liste bu açılışta kullanılır.
                runCatching { save(text) }
                RefreshResult.Updated(channels)
            }
        } catch (e: Exception) {
            RefreshResult.Failed(e.message ?: e.javaClass.simpleName)
        }

    /** Yarım yazılmış dosya kalmasın diye önce geçici dosyaya yazılır. */
    private fun save(text: String) {
        cacheFile.parentFile?.mkdirs()
        val temp = File(cacheFile.path + ".tmp")
        temp.writeText(text)
        if (!temp.renameTo(cacheFile)) {
            cacheFile.writeText(text)
            temp.delete()
        }
    }
}
