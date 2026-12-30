package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPolicyTest {

    private val allowed = Permission(PermissionStatus.ALLOWED, "https://example.org/izin", "2026-12-28")

    private fun source(
        id: String = "s",
        priority: Int = 1,
        url: String = "https://example.org/a.m3u8",
        permission: Permission = allowed,
    ) = Source(id, SourceType.HLS, url, priority, permission)

    private fun channel(vararg sources: Source, active: Boolean = true) =
        Channel("c", "Örnek", "haber", active, sources.toList())

    @Test
    fun allowedSourceWithEvidenceIsPlayable() {
        assertTrue(PlaybackPolicy.isPlayable(source()))
    }

    @Test
    fun unverifiedIsTheDefaultAndIsNotPlayable() {
        assertFalse(PlaybackPolicy.isPlayable(source(permission = Permission())))
    }

    @Test
    fun deniedIsNotPlayable() {
        val denied = allowed.copy(status = PermissionStatus.DENIED)
        assertFalse(PlaybackPolicy.isPlayable(source(permission = denied)))
    }

    @Test
    fun allowedWithoutEvidenceIsNotPlayable() {
        assertFalse(PlaybackPolicy.isPlayable(source(permission = allowed.copy(evidenceUrl = null))))
        assertFalse(PlaybackPolicy.isPlayable(source(permission = allowed.copy(evidenceUrl = " "))))
        assertFalse(PlaybackPolicy.isPlayable(source(permission = allowed.copy(verifiedAt = null))))
    }

    @Test
    fun plainHttpIsNotPlayable() {
        assertFalse(PlaybackPolicy.isPlayable(source(url = "http://example.org/a.m3u8")))
    }

    @Test
    fun sourcesAreFilteredThenOrderedByPriority() {
        val result = PlaybackPolicy.playableSources(
            channel(
                source(id = "ikinci", priority = 2),
                source(id = "izinsiz", priority = 0, permission = Permission()),
                source(id = "birinci", priority = 1),
            ),
        )
        assertEquals(listOf("birinci", "ikinci"), result.map { it.id })
    }

    @Test
    fun inactiveChannelHasNoPlayableSources() {
        assertTrue(PlaybackPolicy.playableSources(channel(source(), active = false)).isEmpty())
    }

    @Test
    fun invalidEvidenceIsNotPlayable() {
        listOf("kanit", "http://example.org/izin", "https://", "https:// bos").forEach {
            assertFalse(it, PlaybackPolicy.isPlayable(source(permission = allowed.copy(evidenceUrl = it))))
        }
        listOf("dün", "28.12.2026", "2026-13-01", "2026-12-00", "").forEach {
            assertFalse(it, PlaybackPolicy.isPlayable(source(permission = allowed.copy(verifiedAt = it))))
        }
    }

    @Test
    fun urlWithoutHostIsNotPlayable() {
        assertFalse(PlaybackPolicy.isPlayable(source(url = "https://")))
    }

    @Test
    fun permittedStreamWins() {
        val target = PlaybackPolicy.resolve(channel(source()).copy(livePageUrl = "https://example.org/canli"))
        assertTrue(target is PlayTarget.Stream)
    }

    @Test
    fun permittedWebPageOpensInApp() {
        val page = source().copy(type = SourceType.WEB_PAGE, url = "https://example.org/canli")
        assertEquals(PlayTarget.InAppPage("https://example.org/canli"), PlaybackPolicy.resolve(channel(page)))
    }

    @Test
    fun unverifiedSourceWithOfficialPageGoesToBrowser() {
        val target = PlaybackPolicy.resolve(
            channel(source(permission = Permission())).copy(livePageUrl = "https://example.org/canli"),
        )
        assertEquals(PlayTarget.ExternalPage("https://example.org/canli"), target)
    }

    @Test
    fun nothingPermittedIsBlocked() {
        val unverified = channel(source(permission = Permission()))
        assertEquals(PlayTarget.Blocked, PlaybackPolicy.resolve(unverified))
        assertEquals(PlayTarget.Blocked, PlaybackPolicy.resolve(unverified.copy(livePageUrl = "http://example.org")))
        assertEquals(PlayTarget.Blocked, PlaybackPolicy.resolve(channel(source(), active = false)))
    }

    @Test
    fun youtubeIsNotPlayedYet() {
        assertEquals(PlayTarget.Blocked, PlaybackPolicy.resolve(channel(source().copy(type = SourceType.YOUTUBE))))
    }

    @Test
    fun officialPageAndYoutubeAreOfferedOutsideTheApp() {
        val both = channel().copy(livePageUrl = "https://example.org/canli", youtubeUrl = "https://www.youtube.com/@x")
        assertEquals(
            PlayTarget.ExternalPage("https://example.org/canli", "https://www.youtube.com/@x"),
            PlaybackPolicy.resolve(both),
        )
        assertEquals(
            PlayTarget.ExternalPage(null, "https://www.youtube.com/@x"),
            PlaybackPolicy.resolve(both.copy(livePageUrl = null)),
        )
    }
}
