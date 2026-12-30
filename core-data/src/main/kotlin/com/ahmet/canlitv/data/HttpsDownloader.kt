package com.ahmet.canlitv.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

private const val MAX_BYTES = 1_000_000
private const val TIMEOUT_MS = 10_000

class HttpStatusException(val code: Int) : IOException("Sunucu yanıtı $code")

class TooLargeException : IOException("Dosya çok büyük")

/** Kanal listesini yalnız HTTPS üzerinden, boyut sınırıyla indirir. */
class HttpsDownloader(private val url: String) : () -> String {

    init {
        require(url.startsWith("https://")) { "Yalnız HTTPS" }
    }

    override fun invoke(): String = fetchHttps(url, MAX_BYTES).decodeToString()
}

/** HTTPS GET. Başarısız yanıt veya sınırı aşan dosya [IOException] olur. */
fun fetchHttps(url: String, maxBytes: Int, userAgent: String? = null): ByteArray {
    require(url.startsWith("https://")) { "Yalnız HTTPS" }
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.useCaches = false
        if (userAgent != null) connection.setRequestProperty("User-Agent", userAgent)
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw HttpStatusException(connection.responseCode)
        }
        return connection.inputStream.use { readLimited(it, maxBytes) }
    } finally {
        connection.disconnect()
    }
}

internal fun readLimited(input: InputStream, limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) return out.toByteArray()
        if (out.size() + count > limit) throw TooLargeException()
        out.write(buffer, 0, count)
    }
}
