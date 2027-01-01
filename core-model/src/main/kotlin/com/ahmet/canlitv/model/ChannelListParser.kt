package com.ahmet.canlitv.model

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.net.URI

class InvalidChannelList(message: String) : Exception(message)

data class ParsedChannelList(val channels: List<Channel>, val warnings: List<String>)

/**
 * Uzaktaki `channels.json` dosyasını okur. Belge bozuksa [InvalidChannelList] atar;
 * tek bir kanal veya alan bozuksa yalnız o parça atlanır. İzin bilgisi eksikse UNVERIFIED sayılır.
 */
object ChannelListParser {

    private const val SCHEMA_VERSION = 1
    private val idPattern = Regex("[a-z0-9][a-z0-9-]*")
    private val youtubeHosts = setOf("youtube.com", "www.youtube.com", "youtu.be")

    fun parse(text: String): ParsedChannelList {
        val root = runCatching { Json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: throw InvalidChannelList("Geçerli bir JSON nesnesi değil")
        if (root.int("schemaVersion") != SCHEMA_VERSION) throw InvalidChannelList("Bilinmeyen şema sürümü")
        val items = root["channels"] as? JsonArray ?: throw InvalidChannelList("Kanal dizisi yok")

        val warnings = mutableListOf<String>()
        val channels = LinkedHashMap<String, Channel>()
        items.forEachIndexed { index, item ->
            val channel = (item as? JsonObject)?.let(::channel)
            when {
                channel == null -> warnings += "${index + 1}. kayıt eksik veya hatalı"
                channel.id in channels -> warnings += "Yinelenen kimlik: ${channel.id}"
                else -> channels[channel.id] = channel
            }
        }
        if (items.isNotEmpty() && channels.isEmpty()) throw InvalidChannelList("Hiçbir kanal okunamadı")
        return ParsedChannelList(channels.values.toList(), warnings)
    }

    private fun channel(json: JsonObject): Channel? {
        val id = json.string("id")?.takeIf(idPattern::matches) ?: return null
        val name = json.string("name") ?: return null
        val category = json.string("category")?.takeIf { c -> Categories.all.any { it.id == c } } ?: return null
        return Channel(
            id = id,
            name = name,
            categoryId = category,
            isActive = (json.string("status") ?: "active") == "active",
            sources = (json["sources"] as? JsonArray).orEmpty()
                .mapNotNull { (it as? JsonObject)?.let(::source) },
            livePageUrl = json.url("livePageUrl"),
            logoUrl = json.url("logoUrl"),
            officialUrl = json.url("officialUrl"),
            youtubeUrl = json.url("youtubeUrl")?.takeIf { URI(it).host.lowercase() in youtubeHosts },
            country = json.string("country"),
            language = json.string("language"),
            order = json.int("order") ?: Int.MAX_VALUE,
        )
    }

    private fun source(json: JsonObject): Source? {
        val type = when (json.string("type")) {
            "hls" -> SourceType.HLS
            "dash" -> SourceType.DASH
            "mp4" -> SourceType.MP4
            "youtube" -> SourceType.YOUTUBE
            "web", "web_page" -> SourceType.WEB
            "unavailable" -> SourceType.UNAVAILABLE
            else -> return null
        }
        val url = when (type) {
            SourceType.UNAVAILABLE -> ""
            SourceType.YOUTUBE -> json.url("url")?.takeIf { YouTubeRef.parse(it) != null } ?: return null
            else -> json.url("url") ?: return null
        }
        val permission = json["permission"] as? JsonObject
        return Source(
            id = json.string("id") ?: url.ifEmpty { "unavailable" },
            type = type,
            url = url,
            priority = json.int("priority") ?: 1,
            openInApp = (json["openInApp"] as? JsonPrimitive)?.let { !it.isString && it.content == "true" } == true,
            permission = Permission(
                status = when (permission?.string("status")) {
                    "allowed" -> PermissionStatus.ALLOWED
                    "denied" -> PermissionStatus.DENIED
                    else -> PermissionStatus.UNVERIFIED
                },
                evidenceUrl = permission?.url("evidenceUrl"),
                verifiedAt = permission?.string("verifiedAt"),
            ),
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.takeIf { it.isNotEmpty() }

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()

    private fun JsonObject.url(key: String): String? = string(key)?.takeIf(PlaybackPolicy::isHttpsUrl)
}
