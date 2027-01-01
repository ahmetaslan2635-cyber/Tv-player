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

    private val directTypes = setOf(SourceType.HLS, SourceType.DASH, SourceType.MP4)

    /**
     * Kanalın uygulama içinde açılma yolları, denenecek sırayla. Boşsa kanal açılamaz.
     * Önce izinli doğrudan yayınlar, sonra listedeki YouTube ve resmî sayfa kaynakları (priority sırasıyla),
     * en sonda (listede yoksa) kanalın kendi YouTube ve canlı yayın adresleri.
     */
    fun options(channel: Channel): List<PlayOption> {
        if (!channel.isActive || channel.sources.any { it.type == SourceType.UNAVAILABLE }) return emptyList()
        val result = mutableListOf<PlayOption>()
        val direct = playableSources(channel).filter { it.type in directTypes }
        if (direct.isNotEmpty()) result += PlayOption.Direct(direct)
        channel.sources.sortedBy { it.priority }.forEach { source ->
            when (source.type) {
                SourceType.YOUTUBE -> YouTubeRef.parse(source.url)?.let { result += PlayOption.YouTube(it) }
                SourceType.WEB -> if (isHttpsUrl(source.url)) result += PlayOption.Web(source.url, source.openInApp)
                else -> Unit
            }
        }
        if (result.none { it is PlayOption.YouTube }) {
            channel.youtubeUrl?.let(YouTubeRef::parse)?.let { result += PlayOption.YouTube(it) }
        }
        channel.livePageUrl?.takeIf(::isHttpsUrl)?.let { url ->
            if (result.none { it is PlayOption.Web && it.url == url }) result += PlayOption.Web(url)
        }
        return result.distinct()
    }

    /** [options] boşken kullanıcıya gösterilecek açıklama. */
    fun unavailableReason(channel: Channel): String = when {
        channel.sources.any { it.type in directTypes } ->
            "Bu kaynağın yayın izni doğrulanmadığı için oynatma başlatılmadı."
        else -> "Bu kanal için geçerli bir yayın adresi yok."
    }

    /** İzinli kaynaklar, denenecek sırayla (küçük priority önce). */
    fun playableSources(channel: Channel): List<Source> =
        if (!channel.isActive) {
            emptyList()
        } else {
            channel.sources.filter(::isPlayable).sortedBy { it.priority }
        }
}

sealed class PlayOption {
    data class Direct(val sources: List<Source>) : PlayOption()
    data class YouTube(val ref: YouTubeRef) : PlayOption()
    data class Web(val url: String, val openInApp: Boolean = false) : PlayOption()
}
