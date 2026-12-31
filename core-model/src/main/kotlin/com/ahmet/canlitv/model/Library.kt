package com.ahmet.canlitv.model

/** Kullanıcının favorileri ve son izledikleri. Yalnız kanal kimlikleri tutulur. */
data class Library(
    val favorites: List<String> = emptyList(),
    /** En son izlenen ilk sırada. */
    val recents: List<String> = emptyList(),
) {
    fun toggleFavorite(id: String): Library =
        copy(favorites = if (id in favorites) favorites - id else favorites + id)

    fun watched(id: String): Library =
        copy(recents = (listOf(id) + (recents - id)).take(RECENT_LIMIT))

    fun clearRecents(): Library = copy(recents = emptyList())

    companion object {
        const val RECENT_LIMIT = 20
    }
}
