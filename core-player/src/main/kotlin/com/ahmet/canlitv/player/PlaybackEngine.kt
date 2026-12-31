package com.ahmet.canlitv.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.view.View
import com.ahmet.canlitv.model.PlayError

/** Oynatıcıların ortak denetimi. [release] her şeyi kapatır (ses dahil); [start] yeniden kurar. */
interface PlaybackEngine {
    val canPause: Boolean get() = true
    val canMute: Boolean get() = true

    /** Ekrana yerleştirilecek görünüm. Bir kez çağrılır. */
    fun createView(context: Context): View
    fun start()
    fun play() {}
    fun pause() {}
    fun retry()
    fun release()
    fun setMuted(muted: Boolean) {}

    /** Canlı yayının güncel anına döner. */
    fun goLive()

    /** null: otomatik kalite. */
    fun selectQuality(height: Int?) {}
}

sealed class PlayerState {
    object Loading : PlayerState()
    object Playing : PlayerState()
    object Paused : PlayerState()

    /** Resmî sayfa açıldı; oynatma sayfanın kendi düğmeleriyle yönetilir. */
    object Page : PlayerState()
    data class Failed(val error: PlayError) : PlayerState()
}

/** Seçilebilir görüntü yükseklikleri ve yayının canlı olup olmadığı. */
data class StreamInfo(val heights: List<Int> = emptyList(), val live: Boolean = true)

internal fun isOnline(context: Context): Boolean {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
    return runCatching {
        val network = manager.activeNetwork ?: return false
        // Yetenek bilgisi okunamazsa bağlantı var sayılır; gerçek hata zaten ayrıca yakalanır.
        manager.getNetworkCapabilities(network)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ?: true
    }.getOrDefault(true)
}
