package com.ahmet.canlitv.model

import java.util.Locale

object Channels {

    /** Kayıtlı kimlikleri güncel listeyle eşleştirir; listede olmayan veya kapalı kanal gösterilmez. */
    fun byIds(channels: List<Channel>, ids: List<String>): List<Channel> {
        val active = channels.filter { it.isActive }.associateBy { it.id }
        return ids.mapNotNull(active::get)
    }

    /** Listede [step] kadar ilerideki kanal; sondan başa sarar. Gidecek yer yoksa null. */
    fun neighbor(channels: List<Channel>, id: String, step: Int): Channel? {
        val index = channels.indexOfFirst { it.id == id }
        if (index < 0 || channels.size < 2) return null
        return channels[(index + step).mod(channels.size)]
    }

    /** Ada göre arama. [categoryId] null ise tüm kategoriler. */
    fun search(channels: List<Channel>, query: String, categoryId: String?): List<Channel> {
        val wanted = fold(query)
        val tight = wanted.replace(" ", "")
        return channels.filter { channel ->
            if (!channel.isActive || (categoryId != null && channel.categoryId != categoryId)) return@filter false
            val name = fold(channel.name)
            wanted in name || tight in name.replace(" ", "")
        }.sortedWith(compareBy { fold(it.name) })
    }

    /**
     * Karşılaştırma biçimi: büyük/küçük harf ve Türkçe işaretler yok sayılır
     * ("IŞIK", "ışık" ve "isik" aynıdır). Cihazın dil ayarından etkilenmez.
     */
    private fun fold(text: String): String = buildString {
        text.trim().forEach { char ->
            append(
                when (char) {
                    'İ', 'I', 'ı', 'î', 'Î' -> 'i'
                    'Ş', 'ş' -> 's'
                    'Ğ', 'ğ' -> 'g'
                    'Ü', 'ü', 'û', 'Û' -> 'u'
                    'Ö', 'ö' -> 'o'
                    'Ç', 'ç' -> 'c'
                    'â', 'Â' -> 'a'
                    else -> char
                },
            )
        }
    }.lowercase(Locale.ROOT)
}
