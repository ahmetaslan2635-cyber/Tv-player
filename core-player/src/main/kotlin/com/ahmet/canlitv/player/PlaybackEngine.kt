package com.ahmet.canlitv.player

/** Oynatıcıların ortak denetimi. */
interface PlaybackEngine {
    fun start()
    fun play()
    fun pause()
    fun retry()
    fun release()
}

sealed class PlayerState {
    object Loading : PlayerState()
    object Playing : PlayerState()
    object Paused : PlayerState()
    data class Failed(val message: String) : PlayerState()
}
