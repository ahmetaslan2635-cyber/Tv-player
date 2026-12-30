package com.ahmet.canlitv.model

import java.net.URI

/**
 * Hangi kaynağın oynatılabileceğine tek karar veren yer.
 * Şüpheli her durumda kaynak oynatılmaz.
 */
object PlaybackPolicy {

    fun isPlayable(source: Source): Boolean =
        source.permission.status == PermissionStatus.ALLOWED &&
            isHttpsUrl(source.permission.evidenceUrl) &&
            isDate(source.permission.verifiedAt) &&
            isHttpsUrl(source.url)

    fun isHttpsUrl(url: String?): Boolean {
        if (url == null) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) && !uri.host.isNullOrBlank()
    }

    private val datePattern = Regex("""(\d{4})-(\d{2})-(\d{2})""")

    private fun isDate(value: String?): Boolean {
        val match = datePattern.matchEntire(value ?: return false) ?: return false
        val (_, month, day) = match.destructured
        return month.toInt() in 1..12 && day.toInt() in 1..31
    }

    /** Kanal seçilince ne yapılacağı. */
    fun resolve(channel: Channel): PlayTarget {
        if (!channel.isActive) return PlayTarget.Blocked
        val playable = playableSources(channel)
        val streams = playable.filter { it.type == SourceType.HLS || it.type == SourceType.DASH }
        if (streams.isNotEmpty()) return PlayTarget.Stream(streams)
        val page = playable.firstOrNull { it.type == SourceType.WEB_PAGE }
        if (page != null) return PlayTarget.InAppPage(page.url)
        val official = channel.livePageUrl?.takeIf(::isHttpsUrl)
        val youtube = channel.youtubeUrl?.takeIf(::isHttpsUrl)
        return if (official != null || youtube != null) {
            PlayTarget.ExternalPage(official, youtube)
        } else {
            PlayTarget.Blocked
        }
    }

    /** İzinli kaynaklar, denenecek sırayla (küçük priority önce). */
    fun playableSources(channel: Channel): List<Source> =
        if (!channel.isActive) {
            emptyList()
        } else {
            channel.sources.filter(::isPlayable).sortedBy { it.priority }
        }
}

sealed class PlayTarget {
    data class Stream(val sources: List<Source>) : PlayTarget()
    data class InAppPage(val url: String) : PlayTarget()
    data class ExternalPage(val url: String?, val youtubeUrl: String? = null) : PlayTarget()
    object Blocked : PlayTarget()
}
