package com.ahmet.canlitv.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ahmet.canlitv.model.PlaybackPolicy
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType

private const val TIMEOUT_MS = 15_000L
private const val RETRY_DELAY_MS = 2_000L
private const val MAX_RETRIES = 2

/**
 * HLS/DASH oynatıcısı. İzni doğrulanmamış kaynağı burada da eler.
 * [release] oynatıcıyı ve ağ bağlantılarını kapatır; [start] yeniden kurar.
 */
class LivePlayer(
    context: Context,
    sources: List<Source>,
    private val onState: (PlayerState) -> Unit,
) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val usable = sources.filter {
        PlaybackPolicy.isPlayable(it) && (it.type == SourceType.HLS || it.type == SourceType.DASH)
    }
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var view: PlayerView? = null
    private var sourceIndex = 0
    private var retries = 0
    private var timeoutArmed = false

    private val timeout = Runnable {
        timeoutArmed = false
        failed("Yayın zamanında yanıt vermedi. İnternet bağlantınızı kontrol edin.")
    }

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    onState(PlayerState.Loading)
                    armTimeout()
                }
                Player.STATE_READY -> {
                    cancelTimeout()
                    retries = 0
                    emitReady()
                }
                Player.STATE_ENDED -> failed("Yayın sona erdi veya kesildi.")
                else -> Unit
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (player?.playbackState == Player.STATE_READY) emitReady()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player?.seekToDefaultPosition()
                player?.prepare()
            } else {
                failed(describe(error))
            }
        }
    }

    fun createView(context: Context): View = PlayerView(context).also {
        it.useController = false
        it.isFocusable = false
        it.descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
        it.player = player
        view = it
    }

    override fun start() {
        if (player != null) return
        if (usable.isEmpty()) {
            onState(PlayerState.Failed("Bu yayın için doğrulanmış izin yok; oynatılmadı."))
            return
        }
        val created = ExoPlayer.Builder(appContext).build()
        created.setAudioAttributes(AudioAttributes.DEFAULT, true)
        created.addListener(listener)
        player = created
        view?.player = created
        sourceIndex = 0
        retries = 0
        load()
    }

    override fun play() {
        val current = player ?: return
        // Canlı yayında duraklatma sonrası güncel ana dönülür.
        current.seekToDefaultPosition()
        current.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun retry() {
        handler.removeCallbacksAndMessages(null)
        timeoutArmed = false
        sourceIndex = 0
        retries = 0
        if (player == null) start() else load()
    }

    override fun release() {
        handler.removeCallbacksAndMessages(null)
        timeoutArmed = false
        view?.player = null
        player?.removeListener(listener)
        player?.release()
        player = null
    }

    private fun load() {
        val current = player ?: return
        val source = usable[sourceIndex]
        onState(PlayerState.Loading)
        current.stop()
        current.setMediaItem(
            MediaItem.Builder()
                .setUri(source.url)
                .setMimeType(
                    if (source.type == SourceType.HLS) MimeTypes.APPLICATION_M3U8 else MimeTypes.APPLICATION_MPD,
                )
                .build(),
        )
        current.prepare()
        current.playWhenReady = true
        armTimeout()
    }

    private fun failed(message: String) {
        cancelTimeout()
        handler.removeCallbacksAndMessages(null)
        // Bekleme sırasında eski bağlantının araya girmesini önler.
        player?.stop()
        when {
            retries < MAX_RETRIES -> {
                retries++
                onState(PlayerState.Loading)
                handler.postDelayed({ load() }, RETRY_DELAY_MS)
            }
            sourceIndex + 1 < usable.size -> {
                sourceIndex++
                retries = 0
                handler.post { load() }
            }
            else -> {
                onState(PlayerState.Failed(message))
            }
        }
    }

    private fun emitReady() {
        onState(if (player?.playWhenReady == true) PlayerState.Playing else PlayerState.Paused)
    }

    private fun armTimeout() {
        if (timeoutArmed) return
        timeoutArmed = true
        handler.postDelayed(timeout, TIMEOUT_MS)
    }

    private fun cancelTimeout() {
        timeoutArmed = false
        handler.removeCallbacks(timeout)
    }

    private fun describe(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> "Bağlantı kurulamadı. İnternet bağlantınızı kontrol edin."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        -> "Yayın sunucusu yayını vermedi (kaldırılmış veya erişime kapalı olabilir)."
        in 3000..4999 -> "Bu yayın biçimi televizyonda oynatılamadı."
        else -> "Yayın açılamadı (hata ${error.errorCode})."
    }
}
