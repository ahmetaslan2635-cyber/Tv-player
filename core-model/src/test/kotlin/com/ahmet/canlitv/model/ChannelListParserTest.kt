package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelListParserTest {

    private fun list(vararg channels: String) =
        """{"schemaVersion":1,"channels":[${channels.joinToString(",")}]}"""

    private fun channel(id: String = "a", extra: String = "", category: String = "spor") =
        """{"id":"$id","name":"Kanal $id","category":"$category"$extra}"""

    private fun parse(vararg channels: String) = ChannelListParser.parse(list(*channels))

    @Test
    fun readsEveryField() {
        val result = parse(
            channel(
                extra = ""","order":5,"country":"TR","language":"tr","status":"active",
                "logoUrl":"https://example.org/l.png","officialUrl":"https://example.org/",
                "livePageUrl":"https://example.org/canli","youtubeUrl":"https://www.youtube.com/@x",
                "sources":[{"id":"s1","type":"hls","url":"https://example.org/a.m3u8","priority":2,
                "permission":{"status":"allowed","evidenceUrl":"https://example.org/izin","verifiedAt":"2026-12-30"}}]""",
            ),
        )
        val c = result.channels.single()
        assertEquals(listOf("a", "Kanal a", "spor", "TR", "tr"), listOf(c.id, c.name, c.categoryId, c.country, c.language))
        assertEquals(5, c.order)
        assertTrue(c.isActive)
        assertEquals("https://example.org/l.png", c.logoUrl)
        assertEquals("https://example.org/", c.officialUrl)
        assertEquals("https://example.org/canli", c.livePageUrl)
        assertEquals("https://www.youtube.com/@x", c.youtubeUrl)
        assertEquals(SourceType.HLS, c.sources.single().type)
        assertTrue(PlaybackPolicy.isPlayable(c.sources.single()))
        assertTrue(result.warnings.isEmpty())
    }

    @Test
    fun brokenDocumentsAreRejected() {
        listOf(
            "", "{", "[]", "<html></html>", "{}", """{"schemaVersion":1}""",
            """{"schemaVersion":2,"channels":[]}""", """{"schemaVersion":1,"channels":{}}""",
            list("5", """{"id":"x"}"""),
        ).forEach { text ->
            assertThrows(text, InvalidChannelList::class.java) { ChannelListParser.parse(text) }
        }
    }

    @Test
    fun emptyListIsAValidUpdate() {
        assertTrue(parse().channels.isEmpty())
    }

    @Test
    fun badChannelsAreSkippedAndReported() {
        val result = parse(
            channel("ok"),
            """{"name":"kimliksiz","category":"spor"}""",
            """{"id":"adsiz","category":"spor"}""",
            channel("kategori", category = "bilinmeyen"),
            channel("test:hls"),
            "null",
        )
        assertEquals(listOf("ok"), result.channels.map { it.id })
        assertEquals(5, result.warnings.size)
    }

    @Test
    fun duplicateIdKeepsTheFirst() {
        val result = parse(channel("a"), channel("a", category = "haber"))
        assertEquals("spor", result.channels.single().categoryId)
        assertEquals(1, result.warnings.size)
    }

    @Test
    fun invalidOrPlainHttpUrlsAreDropped() {
        val c = parse(
            channel(
                extra = ""","logoUrl":"http://example.org/l.png","officialUrl":"bozuk","livePageUrl":"javascript:alert(1)",
                "youtubeUrl":"https://youtube.example.org/x",
                "sources":[{"id":"s","type":"hls","url":"http://example.org/a.m3u8"},
                {"id":"t","type":"rtmp","url":"https://example.org/a"},{"id":"u","type":"dash"}]""",
            ),
        ).channels.single()
        assertNull(c.logoUrl)
        assertNull(c.officialUrl)
        assertNull(c.livePageUrl)
        assertNull(c.youtubeUrl)
        assertTrue(c.sources.isEmpty())
    }

    @Test
    fun missingOrOddPermissionMeansUnverified() {
        val c = parse(
            channel(
                extra = ""","sources":[{"id":"s","type":"hls","url":"https://example.org/a.m3u8"},
                {"id":"t","type":"dash","url":"https://example.org/a.mpd","permission":{"status":"EVET"}},
                {"id":"u","type":"hls","url":"https://example.org/b.m3u8","permission":{"status":true}}]""",
            ),
        ).channels.single()
        assertEquals(3, c.sources.size)
        assertTrue(c.sources.all { it.permission.status == PermissionStatus.UNVERIFIED })
        assertTrue(PlaybackPolicy.playableSources(c).isEmpty())
    }

    @Test
    fun wrongFieldTypesDoNotCrash() {
        val c = parse(channel(extra = ""","order":"ilk","logoUrl":7,"sources":"yok","country":{}""")).channels.single()
        assertEquals(Int.MAX_VALUE, c.order)
        assertNull(c.logoUrl)
        assertNull(c.country)
    }

    @Test
    fun sortedByOrderAndInactiveHiddenFromCategory() {
        val channels = parse(
            channel("b", ""","order":2"""),
            channel("a", ""","order":1"""),
            channel("kapali", ""","order":0,"status":"inactive""""),
            channel("h", category = "haber"),
        ).channels
        assertEquals(listOf("a", "b"), Categories.channelsIn(channels, "spor").map { it.id })
        assertEquals(listOf("h"), Categories.channelsIn(channels, "haber").map { it.id })
        assertEquals(8, Categories.all.size)
    }
}
