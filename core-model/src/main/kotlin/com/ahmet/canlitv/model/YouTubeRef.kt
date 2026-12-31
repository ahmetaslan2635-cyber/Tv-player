package com.ahmet.canlitv.model

import java.net.URI

/** YouTube'un resmî gömülü oynatıcısında açılabilecek bir kanal veya video. Yayın adresi çıkarılmaz. */
sealed class YouTubeRef {
    data class LiveChannel(val channelId: String) : YouTubeRef()
    data class Video(val videoId: String) : YouTubeRef()

    /** [origin] uygulamanın kendini tanıttığı adrestir. */
    fun embedUrl(origin: String): String {
        val start = when (this) {
            is LiveChannel -> "https://www.youtube.com/embed/live_stream?channel=$channelId&"
            is Video -> "https://www.youtube.com/embed/$videoId?"
        }
        return start + "enablejsapi=1&autoplay=1&playsinline=1&rel=0&fs=0&origin=$origin"
    }

    companion object {
        private val hosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com")
        private val channelPath = Regex("/channel/(UC[A-Za-z0-9_-]{22})/?(live)?")
        private val videoPath = Regex("/(?:live|embed)/([A-Za-z0-9_-]{11})")
        private val videoQuery = Regex("(?:^|&)v=([A-Za-z0-9_-]{11})(?:&|$)")
        private val videoId = Regex("/([A-Za-z0-9_-]{11})")

        fun parse(url: String): YouTubeRef? {
            val uri = runCatching { URI(url) }.getOrNull() ?: return null
            if (!PlaybackPolicy.isHttpsUrl(url)) return null
            val path = uri.path.orEmpty()
            return when (uri.host.lowercase()) {
                "youtu.be" -> videoId.matchEntire(path)?.let { Video(it.groupValues[1]) }
                in hosts -> channelPath.matchEntire(path)?.let { LiveChannel(it.groupValues[1]) }
                    ?: videoPath.matchEntire(path)?.let { Video(it.groupValues[1]) }
                    ?: uri.query?.takeIf { path == "/watch" }
                        ?.let(videoQuery::find)?.let { Video(it.groupValues[1]) }
                else -> null
            }
        }
    }
}
