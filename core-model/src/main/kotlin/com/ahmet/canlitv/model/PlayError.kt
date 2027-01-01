package com.ahmet.canlitv.model

/** Oynatma hatası: kullanıcıya gösterilecek metin ve yeniden denemeye değip değmeyeceği. */
data class PlayError(val kind: Kind, val httpStatus: Int? = null) {

    enum class Kind { HTTP, NO_INTERNET, UNREACHABLE, TIMEOUT, UNSUPPORTED, OFFLINE, SSL, INVALID_URL, NOT_EMBEDDABLE, OTHER }

    val message: String
        get() = when (kind) {
            Kind.HTTP -> when (httpStatus) {
                403 -> "Sunucu erişime izin vermedi (403). Yayın bölgeye veya üyeliğe kapalı olabilir."
                404 -> "Yayın adresi bulunamadı (404). Kaldırılmış veya değişmiş olabilir."
                in 500..599 -> "Yayın sunucusunda hata var ($httpStatus). Daha sonra yeniden deneyin."
                else -> "Yayın sunucusu isteği reddetti ($httpStatus)."
            }
            Kind.NO_INTERNET -> "İnternet bağlantısı yok. Ağ ayarlarınızı kontrol edin."
            Kind.UNREACHABLE -> "Yayın sunucusuna ulaşılamadı."
            Kind.TIMEOUT -> "Yayın zamanında yanıt vermedi (zaman aşımı)."
            Kind.UNSUPPORTED -> "Bu yayın biçimi bu cihazda oynatılamıyor."
            Kind.OFFLINE -> "Yayın şu anda çevrimdışı veya sona erdi."
            Kind.SSL -> "Güvenli bağlantı kurulamadı (SSL). Cihazın tarih ve saat ayarını kontrol edin."
            Kind.INVALID_URL -> "Yayın adresi geçersiz."
            Kind.NOT_EMBEDDABLE -> "YouTube bu yayının uygulama içinde oynatılmasına izin vermiyor " +
                "(yayıncı kısıtlaması veya YouTube'un oturum doğrulaması olabilir)."
            Kind.OTHER -> "Yayın açılamadı."
        }

    val retryable: Boolean
        get() = when (kind) {
            Kind.HTTP -> httpStatus == 408 || httpStatus == 429 || (httpStatus ?: 0) >= 500
            Kind.NO_INTERNET, Kind.UNREACHABLE, Kind.TIMEOUT, Kind.OFFLINE, Kind.OTHER -> true
            Kind.UNSUPPORTED, Kind.SSL, Kind.INVALID_URL, Kind.NOT_EMBEDDABLE -> false
        }
}
