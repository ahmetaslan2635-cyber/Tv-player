package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Library
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LibraryStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "kitaplik.txt")

    @Test
    fun favoritesAndHistorySurviveARestart() {
        val saved = Library().toggleFavorite("a").watched("b").watched("c")
        LibraryStore(file).save(saved)
        assertEquals(saved, LibraryStore(file).load())
    }

    @Test
    fun missingOrDamagedFileGivesAUsableLibrary() {
        assertEquals(Library(), LibraryStore(file).load())
        file.writeText("bozuk satır\nF\ta\nX\tq\nF\t\nF\ta\nR\tb")
        assertEquals(Library(listOf("a"), listOf("b")), LibraryStore(file).load())
    }

    @Test
    fun unwritableLocationDoesNotCrash() {
        LibraryStore(File(folder.newFile("dosya"), "alt/x.txt")).save(Library().toggleFavorite("a"))
    }
}
