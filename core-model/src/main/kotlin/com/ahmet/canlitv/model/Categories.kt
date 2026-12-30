package com.ahmet.canlitv.model

data class Category(val id: String, val title: String)

object Categories {
    val all = listOf(
        Category("ulusal", "Ulusal"),
        Category("haber", "Haber"),
        Category("spor", "Spor"),
        Category("muzik", "Müzik"),
        Category("belgesel", "Belgesel ve Kültür"),
        Category("cocuk", "Çocuk"),
        Category("uluslararasi", "Uluslararası"),
        Category("yerel", "Yerel"),
    )

    /** Kategorinin yayında olan kanalları, liste sırasıyla. */
    fun channelsIn(channels: List<Channel>, categoryId: String): List<Channel> =
        channels.filter { it.isActive && it.categoryId == categoryId }.sortedWith(compareBy({ it.order }, { it.name }))
}
