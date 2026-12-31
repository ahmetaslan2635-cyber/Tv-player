package com.ahmet.canlitv.player

import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import com.ahmet.canlitv.model.PlayError
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** ExoPlayer hatasını kullanıcıya anlatılabilecek hataya çevirir. */
fun classifyPlaybackError(error: PlaybackException, online: Boolean): PlayError {
    val causes = generateSequence(error.cause) { it.cause }.take(8).toList()
    causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()?.let {
        return PlayError(PlayError.Kind.HTTP, it.responseCode)
    }
    val kind = when {
        causes.any { it is SSLException } -> PlayError.Kind.SSL
        causes.any { it is MalformedURLException } -> PlayError.Kind.INVALID_URL
        error.errorCode in 3000..4999 -> PlayError.Kind.UNSUPPORTED
        !online -> PlayError.Kind.NO_INTERNET
        causes.any { it is SocketTimeoutException } ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
            error.errorCode == PlaybackException.ERROR_CODE_TIMEOUT -> PlayError.Kind.TIMEOUT
        causes.any { it is UnknownHostException } ||
            error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED -> PlayError.Kind.UNREACHABLE
        error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> return PlayError(PlayError.Kind.HTTP, 404)
        else -> PlayError.Kind.OTHER
    }
    return PlayError(kind)
}
