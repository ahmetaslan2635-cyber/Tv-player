package com.ahmet.canlitv.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.ahmet.canlitv.model.PlayError
import com.ahmet.canlitv.model.PlaybackPolicy
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType

private const val TIMEOUT_MS = 15_000L
internal const val RETRY_DELAY_MS = 2_000L
internal const val MAX_RETRIES = 2

/** Doğrudan yayın (HLS, DASH, MP4) oynatıcısı. İzni doğrulanmamış kaynağı burada da eler. */
class LivePlayer(
    context: Context,
    sources: List<Source>,
    private val onState: (PlayerState) -> Unit,
    private val onInfo: (StreamInfo) -> Unit = {},
) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val usable = sources.filter {
        PlaybackPolicy.isPlayable(it) && it.type in setOf(SourceType.HLS, SourceType.DASH, SourceType.MP4)
    }
    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private var view: PlayerView? = null
    private var sourceIndex = 0
    private var retries = 0
    private var muted = false
    private var quality: Int? = null
    private var timeoutArmed = false

    private val timeout = Runnable {
        timeoutArmed = false
        failed(PlayError(if (isOnline(appContext)) PlayError.Kind.TIMEOUT else PlayError.Kind.NO_INTERNET))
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
                    publishInfo()
                    emitReady()
                }
                Player.STATE_ENDED -> failed(PlayError(PlayError.Kind.OFFLINE))
                else -> Unit
            }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (player?.playbackState == Player.STATE_READY) emitReady()
        }

        override fun onTracksChanged(tracks: Tracks) = publishInfo()

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player?.seekToDefaultPosition()
                player?.prepare()
            } else {
                failed(classifyPlaybackError(error, isOnline(appContext)))
            }
        }
    }

    override fun createView(context: Context): View = PlayerView(context).also {
        it.useController = false
        it.isFocusable = false
        it.descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
        it.player = player
        view = it
    }

    override fun start() {
        if (player != null) return
        if (usable.isEmpty()) {
            onState(PlayerState.Failed(PlayError(PlayError.Kind.INVALID_URL)))
            return
        }
        val created = ExoPlayer.Builder(appContext).build()
        created.setAudioAttributes(AudioAttributes.DEFAULT, true)
        created.volume = if (muted) 0f else 1f
        created.addListener(listener)
        player = created
        view?.player = created
        sourceIndex = 0
        retries = 0
        load()
    }

    override fun play() {
        val current = player ?: return
        // Canlı yayında duraklatma sonrası güncel ana dönülür; kayıt (MP4) kaldığı yerden sürer.
        if (current.isCurrentMediaItemLive) current.seekToDefaultPosition()
        current.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun goLive() {
        val current = player ?: return
        current.seekToDefaultPosition()
        current.play()
    }

    override fun setMuted(muted: Boolean) {
        this.muted = muted
        player?.volume = if (muted) 0f else 1f
    }

    override fun selectQuality(height: Int?) {
        val current = player ?: return
        quality = height
        val parameters = current.trackSelectionParameters.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
        if (height != null) {
            current.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.firstNotNullOfOrNull { group ->
                (0 until group.length)
                    .firstOrNull { group.isTrackSupported(it) && group.getTrackFormat(it).height == height }
                    ?.let { TrackSelectionOverride(group.mediaTrackGroup, it) }
            }?.let(parameters::setOverrideForType)
        }
        current.trackSelectionParameters = parameters.build()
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
        selectQuality(null)
        current.setMediaItem(
            MediaItem.Builder()
                .setUri(source.url)
                .setMimeType(
                    when (source.type) {
                        SourceType.HLS -> MimeTypes.APPLICATION_M3U8
                        SourceType.DASH -> MimeTypes.APPLICATION_MPD
                        else -> MimeTypes.VIDEO_MP4
                    },
                )
                .build(),
        )
        current.prepare()
        current.playWhenReady = true
        armTimeout()
    }

    private fun failed(error: PlayError) {
        cancelTimeout()
        handler.removeCallbacksAndMessages(null)
        // Bekleme sırasında eski bağlantının araya girmesini önler.
        player?.stop()
        when {
            error.retryable && retries < MAX_RETRIES -> {
                retries++
                onState(PlayerState.Loading)
                handler.postDelayed({ load() }, RETRY_DELAY_MS)
            }
            sourceIndex + 1 < usable.size -> {
                sourceIndex++
                retries = 0
                handler.post { load() }
            }
            else -> onState(PlayerState.Failed(error))
        }
    }

    private fun publishInfo() {
        val current = player ?: return
        val heights = current.currentTracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }.flatMap { group ->
            (0 until group.length).filter { group.isTrackSupported(it) }.map { group.getTrackFormat(it).height }
        }.filter { it > 0 }.distinct()
        onInfo(StreamInfo(heights, current.isCurrentMediaItemLive))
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
}
