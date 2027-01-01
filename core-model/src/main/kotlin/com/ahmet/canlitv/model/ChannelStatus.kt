package com.ahmet.canlitv.model

/** Listede gösterilen renk. */
enum class StatusTone { GREEN, YELLOW, RED, GREY }

enum class ChannelStatus(val label: String, val tone: StatusTone) {
    /** Bu cihazda oynatıldı veya doğrudan yayından gerçek görüntü verisi alındı. */
    VERIFIED_PLAYABLE("Çalışıyor", StatusTone.GREEN),
    UNVERIFIED("Doğrulanmadı", StatusTone.YELLOW),
    TEMPORARILY_OFFLINE("Şu an çalışmıyor", StatusTone.RED),
    ACCESS_RESTRICTED("Erişim kısıtlı", StatusTone.GREY),

    /** Yalnız yayıncının kendi sayfasından izlenir. */
    EMBED_ONLY("Yayıncı sayfası", StatusTone.GREY),
    NO_STREAM_AVAILABLE("Yayın yok", StatusTone.RED),
}

/** Bir kanalın son denemesi veya denetimi. [key], sonucun hangi kaynaklara ait olduğunu söyler. */
data class CheckRecord(val status: ChannelStatus, val checkedAt: Long, val detail: String, val key: String)

object ChannelStatuses {

    /** Liste güncellenip kaynaklar değişince eski sonuç geçersiz olur. */
    fun key(channel: Channel): String = PlaybackPolicy.options(channel).toString().hashCode().toString(16)

    fun of(channel: Channel, record: CheckRecord?): ChannelStatus {
        val options = PlaybackPolicy.options(channel)
        return when {
            options.isEmpty() -> ChannelStatus.NO_STREAM_AVAILABLE
            record != null && record.key == key(channel) -> record.status
            options.all { it is PlayOption.Web } -> ChannelStatus.EMBED_ONLY
            else -> ChannelStatus.UNVERIFIED
        }
    }

    /** null: hata kanal hakkında bir şey söylemiyor. */
    fun from(error: PlayError): ChannelStatus? = when (error.kind) {
        PlayError.Kind.NO_INTERNET -> null
        PlayError.Kind.NOT_EMBEDDABLE -> ChannelStatus.ACCESS_RESTRICTED
        PlayError.Kind.HTTP ->
            if (error.httpStatus in restrictedCodes) ChannelStatus.ACCESS_RESTRICTED else ChannelStatus.TEMPORARILY_OFFLINE
        else -> ChannelStatus.TEMPORARILY_OFFLINE
    }

    /** Sonuç vermeyen bir denetim, gerçek oynatmanın gösterdiğini silmez. */
    fun merge(old: CheckRecord?, new: CheckRecord): CheckRecord {
        val inconclusive = new.status == ChannelStatus.UNVERIFIED || new.status == ChannelStatus.EMBED_ONLY
        val known = old != null && old.key == new.key &&
            (old.status == ChannelStatus.VERIFIED_PLAYABLE || old.status == ChannelStatus.ACCESS_RESTRICTED)
        return if (inconclusive && known) old!!.copy(checkedAt = new.checkedAt) else new
    }

    val restrictedCodes = setOf(401, 403, 451)
}
