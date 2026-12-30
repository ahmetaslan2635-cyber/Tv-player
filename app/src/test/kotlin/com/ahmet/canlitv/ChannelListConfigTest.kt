package com.ahmet.canlitv

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.ahmet.canlitv.data.ListOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChannelListConfigTest {

    @Test
    fun firstStartWithoutInternetShowsTheBundledList() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val loaded = AppContainer.channelRepository(context).load()
        assertEquals(ListOrigin.BUNDLED, loaded.origin)
        assertTrue(loaded.channels.size > 20)
    }

    @Test
    fun listAddressIsHttpsAndCarriesNoCredentials() {
        val url = java.net.URI(BuildConfig.CHANNEL_LIST_URL)
        assertEquals("https", url.scheme)
        assertEquals(null, url.userInfo)
        assertEquals(null, url.query)
    }
}
