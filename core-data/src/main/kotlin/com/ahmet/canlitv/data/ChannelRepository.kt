package com.ahmet.canlitv.data

import com.ahmet.canlitv.model.Channel

interface ChannelRepository {
    fun channels(): List<Channel>
}

/** Aşama 2'ye kadar kullanılır. APK içinde kanal listesi bulunmaz. */
class EmptyChannelRepository : ChannelRepository {
    override fun channels(): List<Channel> = emptyList()
}
