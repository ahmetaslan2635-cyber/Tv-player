package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChannelStatusTest {

    private val youtube = Channel("y", "Y", "haber", youtubeUrl = "https://www.youtube.com/channel/UC" + "a".repeat(22))
    private val page = Channel("p", "P", "haber", livePageUrl = "https://example.org/canli")
    private val none = Channel("n", "N", "haber")

    private fun record(channel: Channel, status: ChannelStatus) =
        CheckRecord(status, 1_000, "", ChannelStatuses.key(channel))

    @Test
    fun untriedChannelsAreNeverShownAsVerified() {
        assertEquals(ChannelStatus.UNVERIFIED, ChannelStatuses.of(youtube, null))
        assertEquals(ChannelStatus.EMBED_ONLY, ChannelStatuses.of(page, null))
        assertEquals(ChannelStatus.NO_STREAM_AVAILABLE, ChannelStatuses.of(none, null))
    }

    @Test
    fun aRecordedResultAppliesOnlyWhileTheSourcesAreTheSame() {
        val verified = record(youtube, ChannelStatus.VERIFIED_PLAYABLE)
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, ChannelStatuses.of(youtube, verified))
        val changed = youtube.copy(youtubeUrl = "https://www.youtube.com/channel/UC" + "b".repeat(22))
        assertEquals(ChannelStatus.UNVERIFIED, ChannelStatuses.of(changed, verified))
    }

    @Test
    fun errorsAreClassifiedAndNoInternetSaysNothingAboutTheChannel() {
        fun of(kind: PlayError.Kind, code: Int? = null) = ChannelStatuses.from(PlayError(kind, code))
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, of(PlayError.Kind.NOT_EMBEDDABLE))
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, of(PlayError.Kind.HTTP, 403))
        assertEquals(ChannelStatus.ACCESS_RESTRICTED, of(PlayError.Kind.HTTP, 451))
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, of(PlayError.Kind.HTTP, 500))
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, of(PlayError.Kind.OFFLINE))
        assertNull(of(PlayError.Kind.NO_INTERNET))
    }

    @Test
    fun coloursSayWhetherTheChannelCanBeWatchedHere() {
        assertEquals(StatusTone.GREEN, ChannelStatus.VERIFIED_PLAYABLE.tone)
        assertEquals(StatusTone.YELLOW, ChannelStatus.UNVERIFIED.tone)
        assertEquals(StatusTone.RED, ChannelStatus.TEMPORARILY_OFFLINE.tone)
        assertEquals(StatusTone.RED, ChannelStatus.NO_STREAM_AVAILABLE.tone)
        assertEquals(StatusTone.GREY, ChannelStatus.ACCESS_RESTRICTED.tone)
        assertEquals(StatusTone.GREY, ChannelStatus.EMBED_ONLY.tone)
    }

    @Test
    fun anInconclusiveCheckKeepsWhatRealPlaybackShowed() {
        val played = record(youtube, ChannelStatus.VERIFIED_PLAYABLE)
        val probe = CheckRecord(ChannelStatus.UNVERIFIED, 5_000, "sayfa erişilebilir", played.key)
        val merged = ChannelStatuses.merge(played, probe)
        assertEquals(ChannelStatus.VERIFIED_PLAYABLE, merged.status)
        assertEquals(5_000L, merged.checkedAt)
        val broken = probe.copy(status = ChannelStatus.TEMPORARILY_OFFLINE)
        assertEquals(ChannelStatus.TEMPORARILY_OFFLINE, ChannelStatuses.merge(played, broken).status)
    }

    @Test
    fun aPageOpensByItselfOnlyWhenTheListSaysSo() {
        val json = """{"schemaVersion":1,"channels":[{"id":"t","name":"T","category":"ulusal",
            "livePageUrl":"https://example.org/canli","sources":[{"type":"web_page","openInApp":true,
            "url":"https://example.org/canli"}]}]}"""
        val channel = ChannelListParser.parse(json).channels.single()
        assertEquals(listOf(PlayOption.Web("https://example.org/canli", true)), PlaybackPolicy.options(channel))
        assertEquals(listOf(PlayOption.Web("https://example.org/canli", false)), PlaybackPolicy.options(page))
    }
}
