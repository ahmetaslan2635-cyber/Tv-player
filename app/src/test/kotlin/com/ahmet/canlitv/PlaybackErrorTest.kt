package com.ahmet.canlitv

import android.net.Uri
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import com.ahmet.canlitv.model.PlayError
import com.ahmet.canlitv.player.classifyPlaybackError
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLHandshakeException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlaybackErrorTest {

    private fun classify(cause: Throwable?, code: Int, online: Boolean = true) =
        classifyPlaybackError(PlaybackException("x", cause, code), online)

    @Test
    fun httpStatusIsKept() {
        listOf(403, 404, 500).forEach { status ->
            val cause = HttpDataSource.InvalidResponseCodeException(
                status, null, null, emptyMap(), DataSpec(Uri.parse("https://example.org/a.m3u8")), ByteArray(0),
            )
            assertEquals(
                PlayError(PlayError.Kind.HTTP, status),
                classify(cause, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS),
            )
        }
    }

    @Test
    fun networkAndFormatFailuresAreTold() {
        val failed = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
        assertEquals(PlayError.Kind.SSL, classify(IOException(SSLHandshakeException("x")), failed).kind)
        assertEquals(PlayError.Kind.TIMEOUT, classify(SocketTimeoutException(), failed).kind)
        assertEquals(PlayError.Kind.UNREACHABLE, classify(UnknownHostException(), failed).kind)
        assertEquals(PlayError.Kind.NO_INTERNET, classify(UnknownHostException(), failed, online = false).kind)
        assertEquals(
            PlayError.Kind.UNSUPPORTED,
            classify(null, PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED).kind,
        )
    }
}
