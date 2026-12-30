package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelListParser
import com.ahmet.canlitv.model.InvalidChannelList
import java.io.File

enum class FailureKind { NOT_FOUND, SERVER, NETWORK, BAD_FORMAT }

enum class ListOrigin { CACHE, BUNDLED, NONE }

data class LoadedList(val channels: List<Channel>, val origin: ListOrigin)

sealed class RefreshResult {
    data class Updated(val channels: List<Channel>) : RefreshResult()
    object Unchanged : RefreshResult()
    data class Failed(val kind: FailureKind, val detail: String) : RefreshResult()
}

interface ChannelRepository {
    /** Son başarılı liste; o yoksa APK ile gelen yedek. Ağa çıkmaz. */
    fun load(): LoadedList

    /** Uzaktaki listeyi dener. Ağa çıkar; ana iş parçacığında çağrılmaz. Hata atmaz. */
    fun refresh(): RefreshResult
}

/** Yalnız geçerli ve dolu bir liste inince önbellek dosyasını değiştirir. */
class CachedChannelRepository(
    private val cacheFile: File,
    private val download: () -> String,
    /** Yalnız henüz hiç liste indirilememişse okunur; önbelleğe yazılmaz. */
    private val bundled: () -> String? = { null },
) : ChannelRepository {

    override fun load(): LoadedList {
        read { cacheFile.readText() }?.let { return LoadedList(it, ListOrigin.CACHE) }
        read(bundled)?.let { return LoadedList(it, ListOrigin.BUNDLED) }
        return LoadedList(emptyList(), ListOrigin.NONE)
    }

    private fun read(text: () -> String?): List<Channel>? =
        try {
            text()?.let { ChannelListParser.parse(it).channels }?.takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            null
        }

    override fun refresh(): RefreshResult =
        try {
            val text = download()
            val channels = ChannelListParser.parse(text).channels
            if (channels.isEmpty()) throw InvalidChannelList("Listede kanal yok")
            val old = runCatching { cacheFile.readText() }.getOrNull()
            if (text == old) {
                RefreshResult.Unchanged
            } else {
                // Yazılamasa da indirilen liste bu açılışta kullanılır.
                runCatching { save(text) }
                RefreshResult.Updated(channels)
            }
        } catch (e: Exception) {
            val kind = when {
                e is InvalidChannelList || e is TooLargeException -> FailureKind.BAD_FORMAT
                e is HttpStatusException && e.code == 404 -> FailureKind.NOT_FOUND
                e is HttpStatusException -> FailureKind.SERVER
                else -> FailureKind.NETWORK
            }
            RefreshResult.Failed(kind, e.message ?: e.javaClass.simpleName)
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
