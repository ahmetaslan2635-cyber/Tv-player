package com.ahmet.canlitv

import com.ahmet.canlitv.model.Channel
import com.ahmet.canlitv.model.Permission
import com.ahmet.canlitv.model.PermissionStatus
import com.ahmet.canlitv.model.Source
import com.ahmet.canlitv.model.SourceType

/**
 * Yalnız oynatıcıyı denemek için. Gerçek kanal DEĞİLDİR ve kanal listesine girmez.
 */
object TestSamples {
    private const val APPLE = "https://developer.apple.com/streaming/examples/advanced-stream-hevc.html"
    private const val AXINOM = "https://github.com/Axinom/public-test-vectors"

    private fun sample(
        id: String,
        name: String,
        type: SourceType,
        url: String,
        evidence: String?,
        openInApp: Boolean = false,
    ) = Channel(
        id = id,
        name = name,
        categoryId = "test",
        sources = listOf(
            Source(
                id = id,
                type = type,
                url = url,
                priority = 1,
                openInApp = openInApp,
                permission = if (evidence == null) {
                    Permission()
                } else {
                    Permission(PermissionStatus.ALLOWED, evidence, "2026-12-29")
                },
            ),
        ),
    )

    val player = listOf(
        sample(
            "test:hls", "HLS denemesi", SourceType.HLS,
            "https://devstreaming-cdn.apple.com/videos/streaming/examples/bipbop_adv_example_hevc/master.m3u8",
            APPLE,
        ),
        sample(
            "test:dash", "DASH denemesi", SourceType.DASH,
            "https://media.axprod.net/TestVectors/Dash/not_protected_dash_1080p_h264/manifest.mpd",
            AXINOM,
        ),
        sample(
            "test:mp4", "MP4 denemesi", SourceType.MP4,
            // Kısa (döngüsüz) bir klip: bitince "yayın sona erdi" denmesi beklenir.
            "https://raw.githubusercontent.com/mdn/shared-assets/main/videos/flower.mp4",
            "https://github.com/mdn/shared-assets#readme",
        ),
        sample(
            "test:broken", "Hata denemesi", SourceType.HLS,
            "https://yayin.invalid/yok.m3u8", APPLE,
        ),
        sample(
            "test:unverified", "İzinsiz kaynak", SourceType.HLS,
            "https://yayin.invalid/izinsiz.m3u8", null,
        ),
    )

    val pages = listOf(
        sample("test:webview", "Uygulama içi sayfa", SourceType.WEB, "https://example.com/", null, openInApp = true),
    )
}
