package com.ahmet.canlitv.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryAndSearchTest {

    private fun channel(id: String, name: String = id, category: String = "haber", active: Boolean = true) =
        Channel(id, name, category, active)

    @Test
    fun favoriteTogglesOnAndOff() {
        val once = Library().toggleFavorite("a").toggleFavorite("b")
        assertEquals(listOf("a", "b"), once.favorites)
        assertEquals(listOf("b"), once.toggleFavorite("a").favorites)
    }

    @Test
    fun lastWatchedComesFirstWithoutDuplicates() {
        val library = Library().watched("a").watched("b").watched("a")
        assertEquals(listOf("a", "b"), library.recents)
    }

    @Test
    fun historyIsLimitedAndCanBeClearedWithoutTouchingFavorites() {
        val full = (1..30).fold(Library().toggleFavorite("f")) { library, i -> library.watched("c$i") }
        assertEquals(Library.RECENT_LIMIT, full.recents.size)
        assertEquals("c30", full.recents.first())
        assertEquals(Library(favorites = listOf("f")), full.clearRecents())
    }

    @Test
    fun savedIdsAreMatchedAgainstTheCurrentList() {
        val channels = listOf(channel("b", "Yeni Ad"), channel("c", active = false), channel("a"))
        val resolved = Channels.byIds(channels, listOf("a", "silinmis", "c", "b"))
        assertEquals(listOf("a", "b"), resolved.map { it.id })
        assertEquals("Yeni Ad", resolved[1].name)
    }

    private val names = listOf("İzmir TV", "Işık TV", "Şans", "Dağ TV", "Ülke TV", "Özel", "Çocuk", "Dream Türk", "TV 8")
    private val list = names.mapIndexed { i, n -> channel("k$i", n, if (n == "Çocuk") "cocuk" else "haber") }

    private fun found(query: String, category: String? = null) =
        Channels.search(list, query, category).map { it.name }

    @Test
    fun turkishLettersAndCaseDoNotMatter() {
        mapOf(
            "izmir" to "İzmir TV", "İZMİR" to "İzmir TV", "IŞIK" to "Işık TV", "ışık" to "Işık TV",
            "ŞANS" to "Şans", "dağ" to "Dağ TV", "ülke" to "Ülke TV", "ÖZEL" to "Özel", "çocuk" to "Çocuk",
        ).forEach { (query, name) -> assertEquals(query, listOf(name), found(query)) }
    }

    @Test
    fun plainLettersFindTurkishNamesAndSpacesAreOptional() {
        assertEquals(listOf("Dream Türk"), found("dream turk"))
        assertEquals(listOf("TV 8"), found("tv8"))
        assertEquals(listOf("Işık TV"), found("isik"))
    }

    @Test
    fun categoryNarrowsTheResult() {
        assertEquals(listOf("Çocuk"), found("", "cocuk"))
        assertTrue(found("izmir", "cocuk").isEmpty())
        assertEquals(names.size, found("  ").size)
    }

    @Test
    fun searchSkipsInactiveChannels() {
        assertTrue(Channels.search(listOf(channel("x", active = false)), "", null).isEmpty())
    }
}
