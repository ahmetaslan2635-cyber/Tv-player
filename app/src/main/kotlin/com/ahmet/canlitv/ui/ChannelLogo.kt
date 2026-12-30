package com.ahmet.canlitv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.ahmet.canlitv.data.fetchHttps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private const val MAX_LOGO_BYTES = 2_000_000
private const val MAX_SIDE = 320
private const val USER_AGENT = "CanliTv/0.3 (https://github.com/ahmetaslan2635-cyber/tv-player)"

/** Küçük logo yükleyici: bellek ve disk önbelleği. Her hata yer tutucuya döner. */
private object LogoCache {
    private val memory = LruCache<String, Bitmap>(80)

    fun cached(url: String): Bitmap? = memory.get(url)

    fun load(context: Context, url: String): Bitmap? = cached(url) ?: runCatching {
        val name = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val file = File(context.cacheDir, "logos/$name")
        val bytes = if (file.isFile) {
            file.readBytes()
        } else {
            fetchHttps(url, MAX_LOGO_BYTES, USER_AGENT).also { downloaded ->
                if (decode(downloaded) != null) {
                    runCatching {
                        file.parentFile?.mkdirs()
                        file.writeBytes(downloaded)
                    }
                }
            }
        }
        decode(bytes)?.also { memory.put(url, it) }
    }.getOrNull()

    private fun decode(bytes: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        var sample = 1
        while (maxOf(options.outWidth, options.outHeight) / sample > MAX_SIDE) sample *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sample
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}

@Composable
fun ChannelLogo(url: String?, initials: String, color: Color) {
    val context = LocalContext.current.applicationContext
    val bitmap by produceState(url?.let(LogoCache::cached), url) {
        if (url != null && value == null) {
            value = withContext(Dispatchers.IO) { LogoCache.load(context, url) }
        }
    }
    val image = bitmap
    if (image == null) {
        Box(Modifier.size(52.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
            Text(initials, style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    } else {
        // Koyu logolar okunsun diye açık zemin.
        Box(Modifier.size(width = 112.dp, height = 52.dp).background(Color(0xFFE8EDF3), RoundedCornerShape(8.dp))) {
            Image(
                image.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().padding(4.dp),
                contentScale = ContentScale.Fit,
            )
        }
    }
}
