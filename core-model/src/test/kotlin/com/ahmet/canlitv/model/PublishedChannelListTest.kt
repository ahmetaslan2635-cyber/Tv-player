package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Depodaki `channels/channels.json` yayımlanmadan önce denetlenir. */
class PublishedChannelListTest {

    private val result by lazy {
        val file = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "channels/channels.json") }
            .first { it.isFile }
        ChannelListParser.parse(file.readText())
    }

    @Test
    fun noRecordIsSkipped() {
        assertEquals(emptyList<String>(), result.warnings)
    }

    @Test
    fun requestedChannelsArePresent() {
        val required = listOf(
            "a-spor", "ht-spor", "trt-spor", "trt-spor-yildiz", "trt-muzik", "powerturk-tv", "dream-turk",
            "number1-tv", "ntv", "haberturk", "bloomberg-ht", "trt-haber", "24-tv", "tvnet", "cnn-turk",
            "a-haber", "kanal-d", "show-tv", "atv", "now", "star-tv", "tv8", "trt-1", "trt-belgesel", "trt-cocuk",
        )
        assertEquals(emptyList<String>(), required - result.channels.map { it.id }.toSet())
    }

    @Test
    fun everyCategoryHasChannelsAndEveryChannelCanBeOpened() {
        Categories.all.forEach { assertTrue(it.id, Categories.channelsIn(result.channels, it.id).isNotEmpty()) }
        result.channels.forEach { assertTrue(it.id, PlaybackPolicy.resolve(it) != PlayTarget.Blocked) }
    }

    /** Yazılı izin bulunana kadar hiçbir gerçek kanal uygulama içinde oynatılmaz. */
    @Test
    fun nothingIsMarkedAllowed() {
        assertTrue(result.channels.flatMap { it.sources }.none { it.permission.status == PermissionStatus.ALLOWED })
    }
}
