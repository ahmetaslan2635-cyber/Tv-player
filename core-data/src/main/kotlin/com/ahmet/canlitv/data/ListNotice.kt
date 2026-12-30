package com.ahmet.canlitv.data

/** Liste güncellenemediğinde ekranda görünen açıklama: neden ve hangi listenin gösterildiği. */
fun listNotice(failure: RefreshResult.Failed, showing: ListOrigin): String {
    val cause = when (failure.kind) {
        FailureKind.NOT_FOUND ->
            "404: Kanal listesi adreste bulunamadı (depo özel veya dosya yolu yanlış olabilir)."
        FailureKind.SERVER -> "Liste sunucusu hata verdi: ${failure.detail}."
        FailureKind.NETWORK -> "İnternet bağlantısı kurulamadı."
        FailureKind.BAD_FORMAT -> "Kanal listesinin biçimi hatalı: ${failure.detail}."
    }
    val list = when (showing) {
        ListOrigin.CACHE -> "Cihazda son kaydedilen liste gösteriliyor."
        ListOrigin.BUNDLED -> "APK içindeki yedek liste gösteriliyor."
        ListOrigin.NONE -> "Gösterilecek kayıtlı liste yok."
    }
    return "$cause $list"
}
