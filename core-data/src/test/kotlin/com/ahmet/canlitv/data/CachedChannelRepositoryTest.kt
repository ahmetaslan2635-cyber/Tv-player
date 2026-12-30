package com.ahmet.canlitv.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException

class CachedChannelRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun json(vararg ids: String) = ids.joinToString(",", """{"schemaVersion":1,"channels":[""", "]}") {
        """{"id":"$it","name":"$it","category":"spor"}"""
    }

    private val file get() = File(folder.root, "channels.json")

    private fun repository(download: () -> String) = CachedChannelRepository(file, download)

    private fun ids(repository: ChannelRepository) = repository.load().channels.map { it.id }

    @Test
    fun firstRunIsEmptyThenFilled() {
        val repository = repository { json("a") }
        assertTrue(repository.load().channels.isEmpty())
        val result = repository.refresh() as RefreshResult.Updated
        assertEquals(listOf("a"), result.channels.map { it.id })
        assertEquals(listOf("a"), ids(repository))
    }

    @Test
    fun sameContentIsUnchanged() {
        val repository = repository { json("a") }
        repository.refresh()
        assertEquals(RefreshResult.Unchanged, repository.refresh())
    }

    @Test
    fun offlineStartUsesLastGoodList() {
        repository { json("a") }.refresh()
        val offline = repository { throw IOException("internet yok") }
        assertTrue(offline.refresh() is RefreshResult.Failed)
        assertEquals(listOf("a"), ids(offline))
    }

    @Test
    fun brokenDownloadKeepsCache() {
        repository { json("a") }.refresh()
        val broken = repository { "<html>404</html>" }
        assertTrue(broken.refresh() is RefreshResult.Failed)
        assertEquals(listOf("a"), ids(broken))
    }

    @Test
    fun newListReplacesCache() {
        repository { json("a") }.refresh()
        val next = repository { json("b") }
        assertTrue(next.refresh() is RefreshResult.Updated)
        assertEquals(listOf("b"), ids(next))
    }

    @Test
    fun corruptCacheIsIgnoredAndRepaired() {
        file.writeText("{yarim")
        val repository = repository { json("a") }
        assertTrue(repository.load().channels.isEmpty())
        repository.refresh()
        assertEquals(listOf("a"), ids(repository))
    }

    @Test
    fun unwritableCacheStillDeliversChannels() {
        val impossible = File(folder.newFile("dosya"), "alt/channels.json")
        assertTrue(CachedChannelRepository(impossible, { json("a") }).refresh() is RefreshResult.Updated)
    }

    @Test
    fun downloaderAcceptsOnlyHttps() {
        assertThrows(IllegalArgumentException::class.java) { HttpsDownloader("http://example.org/a.json") }
    }

    @Test
    fun oversizedDownloadIsRejected() {
        assertEquals("abc", readLimited(ByteArrayInputStream("abc".toByteArray()), 3).decodeToString())
        assertThrows(IOException::class.java) { readLimited(ByteArrayInputStream("abcd".toByteArray()), 3) }
    }

    private fun failureOf(download: () -> String) = (repository(download).refresh() as RefreshResult.Failed).kind

    @Test
    fun failuresAreToldApart() {
        assertEquals(FailureKind.NOT_FOUND, failureOf { throw HttpStatusException(404) })
        assertEquals(FailureKind.SERVER, failureOf { throw HttpStatusException(500) })
        assertEquals(FailureKind.NETWORK, failureOf { throw java.net.UnknownHostException("x") })
        assertEquals(FailureKind.BAD_FORMAT, failureOf { "{bozuk" })
        assertEquals(FailureKind.BAD_FORMAT, failureOf { throw TooLargeException() })
    }

    @Test
    fun emptyRemoteListNeverReplacesTheLastGoodOne() {
        repository { json("a") }.refresh()
        val empty = repository { json() }
        assertEquals(FailureKind.BAD_FORMAT, (empty.refresh() as RefreshResult.Failed).kind)
        assertEquals(listOf("a"), ids(empty))
    }

    @Test
    fun bundledListFillsOnlyTheFirstOfflineStart() {
        val offline = { throw IOException("internet yok") }
        val first = CachedChannelRepository(file, offline) { json("yedek") }
        assertEquals(ListOrigin.BUNDLED, first.load().origin)
        assertEquals(listOf("yedek"), ids(first))
        assertTrue(!file.exists())

        repository { json("uzak") }.refresh()
        val later = CachedChannelRepository(file, offline) { json("yedek") }
        assertEquals(ListOrigin.CACHE, later.load().origin)
        assertEquals(listOf("uzak"), ids(later))
    }

    @Test
    fun missingBundledListIsNotAnError() {
        val repository = CachedChannelRepository(file, { json("a") }) { throw IOException("asset yok") }
        assertEquals(ListOrigin.NONE, repository.load().origin)
    }

    @Test
    fun noticeNamesTheCauseAndWhichListIsShown() {
        val notFound = listNotice(RefreshResult.Failed(FailureKind.NOT_FOUND, "404"), ListOrigin.BUNDLED)
        val offline = listNotice(RefreshResult.Failed(FailureKind.NETWORK, "x"), ListOrigin.CACHE)
        val broken = listNotice(RefreshResult.Failed(FailureKind.BAD_FORMAT, "Kanal dizisi yok"), ListOrigin.NONE)
        assertTrue(notFound, "404" in notFound && "yedek liste" in notFound)
        assertTrue(offline, "İnternet" in offline && "son kaydedilen" in offline)
        assertTrue(broken, "biçimi hatalı" in broken && "Kanal dizisi yok" in broken)
    }
}
