package com.ahmet.canlitv.model

/**
 * HLS, DASH, MP4: doğrudan yayın (izin gerekir). YOUTUBE: YouTube'un resmî gömülü oynatıcısı.
 * WEB: yayıncının resmî sayfası. UNAVAILABLE: kanal açılamaz.
 */
enum class SourceType { HLS, DASH, MP4, YOUTUBE, WEB, UNAVAILABLE }

enum class PermissionStatus { ALLOWED, DENIED, UNVERIFIED }

data class Permission(
    val status: PermissionStatus = PermissionStatus.UNVERIFIED,
    val evidenceUrl: String? = null,
    val verifiedAt: String? = null,
)

data class Source(
    val id: String,
    val type: SourceType,
    val url: String,
    val priority: Int,
    val permission: Permission = Permission(),
    /** Yalnız WEB: kanala basınca yayıncı sayfası sormadan uygulama içinde açılır. */
    val openInApp: Boolean = false,
)

data class Channel(
    val id: String,
    val name: String,
    val categoryId: String,
    val isActive: Boolean = true,
    val sources: List<Source> = emptyList(),
    /** Herkese açık resmî canlı yayın sayfası; uygulama içinde, değiştirilmeden açılır. */
    val livePageUrl: String? = null,
    val logoUrl: String? = null,
    /** Yayıncının resmî adresi. */
    val officialUrl: String? = null,
    /** Yayıncının resmî YouTube kanalı. Kanal kimliği içeriyorsa gömülü oynatılabilir. */
    val youtubeUrl: String? = null,
    val country: String? = null,
    val language: String? = null,
    /** Küçük olan önce gösterilir. */
    val order: Int = Int.MAX_VALUE,
)
