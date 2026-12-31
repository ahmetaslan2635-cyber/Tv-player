package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLogicTest {

    private val uc = "UCp4N3g1zcvp8WE2qJ_JKqBg"
    private val allowed = Permission(PermissionStatus.ALLOWED, "https://example.org/izin", "2026-12-31")

    private fun source(type: SourceType, url: String, priority: Int = 1, permission: Permission = Permission()) =
        Source("$type$priority", type, url, priority, permission)

    private fun channel(vararg sources: Source) = Channel("c", "Örnek", "ulusal", sources = sources.toList())

    @Test
    fun youtubeReferencesAreReadFromOfficialAddressesOnly() {
        assertEquals(YouTubeRef.LiveChannel(uc), YouTubeRef.parse("https://www.youtube.com/channel/$uc"))
        assertEquals(YouTubeRef.Video("abcDEF12_-3"), YouTubeRef.parse("https://www.youtube.com/watch?v=abcDEF12_-3"))
        assertEquals(YouTubeRef.Video("abcDEF12_-3"), YouTubeRef.parse("https://youtu.be/abcDEF12_-3"))
        assertEquals(YouTubeRef.Video("abcDEF12_-3"), YouTubeRef.parse("https://youtube.com/live/abcDEF12_-3"))
        // Kanal kimliği içermeyen adres gömülemez.
        assertNull(YouTubeRef.parse("https://www.youtube.com/@tv8"))
        assertNull(YouTubeRef.parse("https://kotu.example/channel/$uc"))
        assertNull(YouTubeRef.parse("http://www.youtube.com/channel/$uc"))
        assertNull(YouTubeRef.parse("https://www.youtube.com/channel/UC<script>"))
    }

    @Test
    fun embedAddressUsesTheOfficialPlayer() {
        val live = YouTubeRef.LiveChannel(uc).embedUrl("https://app.example")
        assertTrue(live.startsWith("https://www.youtube.com/embed/live_stream?channel=$uc&"))
        assertTrue("enablejsapi=1" in live && "origin=https://app.example" in live && "playsinline=1" in live)
        assertTrue(YouTubeRef.Video("abcDEF12_-3").embedUrl("https://a").startsWith("https://www.youtube.com/embed/abcDEF12_-3?"))
    }

    @Test
    fun permittedDirectStreamComesFirstThenListedPriority() {
        val options = PlaybackPolicy.options(
            channel(
                source(SourceType.WEB, "https://example.org/canli", 1),
                source(SourceType.YOUTUBE, "https://www.youtube.com/channel/$uc", 2),
                source(SourceType.MP4, "https://example.org/a.mp4", 3, allowed),
            ),
        )
        assertEquals(listOf("Direct", "Web", "YouTube"), options.map { it.javaClass.simpleName })
    }

    @Test
    fun unpermittedDirectStreamsAreNeverAnOption() {
        val channel = channel(
            source(SourceType.HLS, "https://example.org/a.m3u8"),
            source(SourceType.MP4, "https://example.org/a.mp4", 2, allowed.copy(status = PermissionStatus.DENIED)),
        )
        assertEquals(emptyList<PlayOption>(), PlaybackPolicy.options(channel))
        assertTrue("izni" in PlaybackPolicy.unavailableReason(channel))
    }

    @Test
    fun channelAddressesAreUsedWhenNoSourceSaysOtherwise() {
        val both = channel().copy(
            livePageUrl = "https://example.org/canli",
            youtubeUrl = "https://www.youtube.com/channel/$uc",
        )
        assertEquals(
            listOf(PlayOption.YouTube(YouTubeRef.LiveChannel(uc)), PlayOption.Web("https://example.org/canli")),
            PlaybackPolicy.options(both),
        )
        // Listedeki web kaynağı aynı sayfayı ikinci kez eklemez.
        val listed = both.copy(sources = listOf(source(SourceType.WEB, "https://example.org/canli")))
        assertEquals(2, PlaybackPolicy.options(listed).size)
        assertEquals(PlayOption.Web("https://example.org/canli"), PlaybackPolicy.options(listed).first())
    }

    @Test
    fun unavailableChannelsSayWhy() {
        val marked = channel(source(SourceType.UNAVAILABLE, "")).copy(livePageUrl = "https://example.org/canli")
        assertEquals(emptyList<PlayOption>(), PlaybackPolicy.options(marked))
        assertTrue("yayın adresi" in PlaybackPolicy.unavailableReason(channel()).lowercase())
        assertEquals(emptyList<PlayOption>(), PlaybackPolicy.options(channel().copy(isActive = false, livePageUrl = "https://a.org")))
    }

    @Test
    fun errorsHaveTurkishMessagesAndOnlyTransientOnesAreRetried() {
        fun http(code: Int) = PlayError(PlayError.Kind.HTTP, code)
        assertTrue("404" in http(404).message && "bulunamadı" in http(404).message)
        assertTrue("403" in http(403).message && "erişim" in http(403).message.lowercase())
        assertTrue("500" in http(500).message && "sunucu" in http(500).message.lowercase())
        assertFalse(http(404).retryable)
        assertFalse(http(403).retryable)
        assertTrue(http(500).retryable)
        val messages = PlayError.Kind.entries.map { PlayError(it).message }
        assertEquals(messages.size, messages.toSet().size)
        val permanent = listOf(PlayError.Kind.SSL, PlayError.Kind.UNSUPPORTED, PlayError.Kind.INVALID_URL, PlayError.Kind.NOT_EMBEDDABLE)
        permanent.forEach { assertFalse(it.name, PlayError(it).retryable) }
        listOf(PlayError.Kind.NO_INTERNET, PlayError.Kind.TIMEOUT, PlayError.Kind.OFFLINE).forEach {
            assertTrue(it.name, PlayError(it).retryable)
        }
    }

    @Test
    fun zappingWrapsAroundTheList() {
        val list = listOf("a", "b", "c").map { Channel(it, it, "ulusal") }
        assertEquals("b", Channels.neighbor(list, "a", 1)?.id)
        assertEquals("a", Channels.neighbor(list, "c", 1)?.id)
        assertEquals("c", Channels.neighbor(list, "a", -1)?.id)
        assertNull(Channels.neighbor(list.take(1), "a", 1))
        assertNull(Channels.neighbor(list, "yok", 1))
    }

    @Test
    fun qualityCyclesFromAutomaticThroughEveryHeight() {
        val heights = listOf(360, 1080, 720, 720)
        assertEquals(1080, Qualities.next(null, heights))
        assertEquals(720, Qualities.next(1080, heights))
        assertEquals(360, Qualities.next(720, heights))
        assertNull(Qualities.next(360, heights))
        assertNull(Qualities.next(null, listOf(720)))
    }

    @Test
    fun parserReadsEveryListedType() {
        val json = """{"schemaVersion":1,"channels":[{"id":"a","name":"A","category":"ulusal","sources":[
            {"id":"1","type":"mp4","url":"https://example.org/a.mp4"},
            {"id":"2","type":"youtube","url":"https://www.youtube.com/channel/$uc"},
            {"id":"3","type":"web_page","url":"https://example.org/"},
            {"id":"4","type":"web","url":"https://example.org/b"},
            {"id":"5","type":"unavailable"},
            {"id":"6","type":"youtube","url":"https://kotu.example/v"},
            {"id":"7","type":"hls","url":"http://example.org/a.m3u8"}]}]}"""
        assertEquals(
            listOf(SourceType.MP4, SourceType.YOUTUBE, SourceType.WEB, SourceType.WEB, SourceType.UNAVAILABLE),
            ChannelListParser.parse(json).channels.single().sources.map { it.type },
        )
    }
}
