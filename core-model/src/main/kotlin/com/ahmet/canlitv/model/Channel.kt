package com.ahmet.canlitv.model

enum class SourceType { HLS, DASH, YOUTUBE, WEB_PAGE }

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
)

data class Channel(
    val id: String,
    val name: String,
    val categoryId: String,
    val isActive: Boolean = true,
    val sources: List<Source> = emptyList(),
    /** Herkese açık resmî canlı yayın sayfası; yalnız TV tarayıcısında açılır. */
    val livePageUrl: String? = null,
    val logoUrl: String? = null,
    /** Yayıncının resmî adresi. */
    val officialUrl: String? = null,
    /** Yayıncının resmî YouTube kanalı; uygulama dışında açılır. */
    val youtubeUrl: String? = null,
    val country: String? = null,
    val language: String? = null,
    /** Küçük olan önce gösterilir. */
    val order: Int = Int.MAX_VALUE,
)
