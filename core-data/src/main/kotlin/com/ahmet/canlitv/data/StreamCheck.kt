package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.ChannelStatus
import com.ahmet.canlitv.model.ChannelStatuses
import com.ahmet.canlitv.model.CheckRecord
import com.ahmet.canlitv.model.PlayOption
import com.ahmet.canlitv.model.PlaybackPolicy
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType
import com.ahmet.canlitv.model.YouTubeRef
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class Fetched(val code: Int, val bytes: ByteArray)

/** En çok [maxBytes] kadarını okuyan HTTPS GET. Bağlantı kurulamazsa IOException atar. */
fun interface Fetcher {
    fun get(url: String, maxBytes: Int): Fetched
}

private const val TIMEOUT_MS = 10_000
private const val TEXT_BYTES = 512_000
private const val SEGMENT_BYTES = 4_096
private const val USER_AGENT = "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Safari/537.36"

val httpsFetcher = Fetcher { url, maxBytes ->
    require(url.startsWith("https://")) { "Yalnız HTTPS" }
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.useCaches = false
        connection.setRequestProperty("User-Agent", USER_AGENT)
        val code = connection.responseCode
        val out = ByteArrayOutputStream()
        if (code in 200..299) {
            connection.inputStream.use { input ->
                val buffer = ByteArray(8192)
                while (out.size() < maxBytes) {
                    val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - out.size()))
                    if (count < 0) break
                    out.write(buffer, 0, count)
                }
            }
        }
        Fetched(code, out.toByteArray())
    } finally {
        connection.disconnect()
    }
}

/**
 * Bir kanalı oynatmadan denetler. Yalnız doğrudan yayında gerçek görüntü verisi alınırsa
 * "çalışıyor" denir; sayfa ve YouTube için erişilebilirlik oynatma kanıtı sayılmaz.
 */
class StreamCheck(
    private val fetcher: Fetcher = httpsFetcher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private class Result(val status: ChannelStatus, val detail: String)

    fun check(channel: Channel): CheckRecord {
        val result = try {
            when (val option = PlaybackPolicy.options(channel).firstOrNull()) {
                null -> Result(ChannelStatus.NO_STREAM_AVAILABLE, PlaybackPolicy.unavailableReason(channel))
                is PlayOption.Direct -> direct(option.sources.first())
                is PlayOption.YouTube -> youtube(option.ref)
                is PlayOption.Web -> page(option.url)
            }
        } catch (e: Exception) {
            Result(ChannelStatus.TEMPORARILY_OFFLINE, "Bağlanılamadı: ${e.message ?: e.javaClass.simpleName}")
        }
        return CheckRecord(result.status, clock(), result.detail, ChannelStatuses.key(channel))
    }

    private fun refused(code: Int): Result? = when {
        code in 200..299 -> null
        code in ChannelStatuses.restrictedCodes ->
            Result(ChannelStatus.ACCESS_RESTRICTED, "Sunucu erişimi reddetti (HTTP $code)")
        else -> Result(ChannelStatus.TEMPORARILY_OFFLINE, "Sunucu yanıtı HTTP $code")
    }

    private fun broken(detail: String) = Result(ChannelStatus.TEMPORARILY_OFFLINE, detail)

    private fun youtube(ref: YouTubeRef): Result {
        if (ref !is YouTubeRef.Video) {
            return Result(ChannelStatus.UNVERIFIED, "YouTube kanal yayını yalnız oynatılarak denenebilir")
        }
        val url = "https://www.youtube.com/oembed?format=json&url=https://www.youtube.com/watch?v=${ref.videoId}"
        return refused(fetcher.get(url, TEXT_BYTES).code)
            ?: Result(ChannelStatus.UNVERIFIED, "YouTube videosu gömmeye açık görünüyor; oynatılarak denenmedi")
    }

    private fun page(url: String): Result = refused(fetcher.get(url, SEGMENT_BYTES).code)
        ?: Result(ChannelStatus.EMBED_ONLY, "Yayıncı sayfası açılıyor (HTTP 200); içindeki video denetlenemez")

    private fun direct(source: Source): Result = when (source.type) {
        SourceType.HLS -> hls(source.url, 0)
        SourceType.MP4 -> media(source.url)
        else -> {
            val response = fetcher.get(source.url, TEXT_BYTES)
            refused(response.code)
                ?: if ("<MPD" in response.bytes.decodeToString()) {
                    Result(ChannelStatus.UNVERIFIED, "DASH bildirimi okundu; oynatılarak denenmedi")
                } else {
                    broken("Yanıt bir DASH bildirimi değil")
                }
        }
    }

    private fun hls(url: String, depth: Int): Result {
        val response = fetcher.get(url, TEXT_BYTES)
        refused(response.code)?.let { return it }
        val text = response.bytes.decodeToString()
        if (!text.startsWith("#EXTM3U")) return broken("Yanıt bir HLS listesi değil")
        val lines = text.lines().map { it.trim() }
        val first = lines.firstOrNull { it.isNotEmpty() && !it.startsWith("#") }
            ?: return broken("HLS listesinde yayın parçası yok")
        val next = URI(url).resolve(first).toString()
        if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) {
            return if (depth < 2) hls(next, depth + 1) else broken("HLS listesi iç içe")
        }
        return media(next)
    }

    private fun media(url: String): Result {
        val response = fetcher.get(url, SEGMENT_BYTES)
        refused(response.code)?.let { return it }
        return if (looksLikeVideo(response.bytes)) {
            Result(ChannelStatus.VERIFIED_PLAYABLE, "Görüntü verisi alındı")
        } else {
            broken("Yanıt video verisi değil")
        }
    }

    /** MPEG-TS eşitleme baytı veya MP4 kutu adı. */
    private fun looksLikeVideo(bytes: ByteArray): Boolean =
        bytes.isNotEmpty() && (
            bytes[0] == 0x47.toByte() ||
                bytes.size >= 8 && String(bytes, 4, 4, Charsets.ISO_8859_1) in setOf("ftyp", "styp", "moof", "sidx")
            )
}

/** Kanalları arka planda, aynı anda en çok [parallel] tanesini denetler. */
class CheckRun(private val check: StreamCheck, private val parallel: Int = 4) {
    private val pool = Executors.newFixedThreadPool(parallel)

    fun start(channels: List<Channel>, onResult: (Channel, CheckRecord) -> Unit) {
        channels.forEach { channel -> pool.execute { onResult(channel, check.check(channel)) } }
        pool.shutdown()
    }

    fun cancel() {
        pool.shutdownNow()
    }

    fun await() {
        pool.awaitTermination(2, TimeUnit.MINUTES)
    }
}
