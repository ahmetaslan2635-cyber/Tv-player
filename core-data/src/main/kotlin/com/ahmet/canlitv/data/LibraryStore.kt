package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Library
import java.io.File

/** Favoriler ve geçmiş küçük bir metin dosyasında tutulur: her satır `F` veya `R`, sekme, kimlik. */
class LibraryStore(private val file: File) {

    fun load(): Library {
        val lines = runCatching { file.readLines() }.getOrDefault(emptyList())
        fun ids(tag: String) = lines
            .mapNotNull { line -> line.split('\t').takeIf { it.size == 2 && it[0] == tag }?.get(1) }
            .filter { it.isNotBlank() }
            .distinct()
        return Library(favorites = ids("F"), recents = ids("R").take(Library.RECENT_LIMIT))
    }

    /** Yazma hatası uygulamayı durdurmaz; o oturumda bellekteki bilgi kullanılır. */
    fun save(library: Library) {
        runCatching {
            file.parentFile?.mkdirs()
            val temp = File(file.path + ".tmp")
            temp.writeText(
                (library.favorites.map { "F\t$it" } + library.recents.map { "R\t$it" }).joinToString("\n"),
            )
            if (!temp.renameTo(file)) {
                temp.copyTo(file, overwrite = true)
                temp.delete()
            }
        }
    }
}
