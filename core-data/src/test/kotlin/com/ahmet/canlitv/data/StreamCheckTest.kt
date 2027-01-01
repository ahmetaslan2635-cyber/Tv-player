package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.Permission
import com.ahmet.canlitv.model.PermissionStatus
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.util.concurrent.atomic.AtomicInteger

class StreamCheckTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val allowed = Permission(PermissionStatus.ALLOWED, "https://example.org/izin", "2027-01-01")

    private fun direct(type: SourceType, url: String) =
        Channel("d", "D", "haber", sources = listOf(Source("s", type, url, 1, allowed)))

    private val youtube = Channel("v", "V", "haber", youtubeUrl = "https://www.youtube.com/watch?v=abcdefghijk")
    private val page = Channel("p", "P", "haber", livePageUrl = "https://example.org/canli")

    private fun check(channel: Channel, vararg pages: Pair<String, Fetched>) =
        StreamCheck({ url, _ -> pages.toMap()[url] ?: throw IOException("yok") }, { 7L }).check(channel)

    private fun ok(text: String) = Fetched(200, text.toByteArray())

    private val transportStream = Fetched(200, ByteArray(188) { if (it == 0) 0x47 else 0 })

    @Test
    fun hlsIsVerifiedOnlyWhenAVideoSegmentArrives() {
        val channel = direct(SourceType.HLS, "https://example.org/a/master.m3u8")
        val master = "https://example.org/a/master.m3u8" to ok("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nlow/index.m3u8\n")
        val media = "https://example.org/a/low/index.m3u8" to ok("#EXTM3U\n#EXTINF:6,\n1.ts\n")
        val good = check(channel, master, media, "https://example.org/a/low/1.ts" to transportStream)
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, good.status)
        assertEquals(7L, good.checkedAt)
        val html = check(channel, master, media, "https://example.org/a/low/1.ts" to ok("<html>Hoş geldiniz</html>"))
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, html.status)
    }

    @Test
    fun a200ThatIsNotAStreamIsNotVerified() {
        val url = "https://example.org/x.m3u8"
        val result = check(direct(SourceType.HLS, url), url to ok("<html>merhaba</html>"))
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, result.status)
    }

    @Test
    fun mp4NeedsItsFileSignature() {
        val url = "https://example.org/x.mp4"
        val bytes = byteArrayOf(0, 0, 0, 24) + "ftypisom".toByteArray()
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, check(direct(SourceType.MP4, url), url to Fetched(206, bytes)).status)
    }

    @Test
    fun refusalsAreAccessRestrictions() {
        val url = "https://example.org/x.m3u8"
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, check(direct(SourceType.HLS, url), url to Fetched(403, ByteArray(0))).status)
    }

    @Test
    fun anOpenPageOrEmbeddableVideoIsNotProofOfPlayback() {
        assertEquals(ChannelStatus.EMBED_ONLY, check(page, "https://example.org/canli" to ok("<html/>")).status)
        val oembed = "https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=abcdefghijk"
        assertEquals(ChannelStatus.UNVERIFIED, check(youtube, oembed to ok("{}")).status)
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, check(youtube, oembed to Fetched(401, ByteArray(0))).status)
    }

    @Test
    fun aNetworkFailureIsReportedWithItsReason() {
        val result = check(page)
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, result.status)
        assertTrue(result.detail.isNotBlank())
    }

    @Test
    fun checksRunInTheBackgroundWithLimitedConcurrency() {
        val running = AtomicInteger()
        val peak = AtomicInteger()
        val checker = StreamCheck({ _, _ ->
            peak.accumulateAndGet(running.incrementAndGet(), ::maxOf)
            Thread.sleep(30)
            running.decrementAndGet()
            Fetched(200, ByteArray(0))
        }, { 0L })
        val done = java.util.Collections.synchronizedList(mutableListOf<String>())
        val channels = (1..12).map { page.copy(id = "c$it") }
        val run = CheckRun(checker, 3)
        run.start(channels) { channel, _ -> done += channel.id }
        run.await()
        assertEquals(12, done.size)
        assertTrue("en fazla 3 olmalı: ${peak.get()}", peak.get() in 2..3)
    }

    @Test
    fun resultsSurviveARestart() {
        val file = folder.newFile("durum.txt")
        val record = CheckRecord(ChannelStatus.ACCESS_RESTRICTED, 42, "satır\tve\nsekme", "anahtar")
        StatusStore(file).save(mapOf("atv" to record))
        assertEquals(mapOf("atv" to record.copy(detail = "satır ve sekme")), StatusStore(file).load())
        file.writeText("bozuk satır")
        assertTrue(StatusStore(file).load().isEmpty())
    }
}
