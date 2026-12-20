package com.shahmdmahi.rougepdf.billing

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EntitlementCacheTest {

    @Test
    fun roundTripsCachedAdFreeFlag() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cache = EntitlementCache(context)
        assertThat(cache.readCachedAdFree()).isNull()
        cache.writeCachedAdFree(true)
        assertThat(cache.readCachedAdFree()).isTrue()
        cache.writeCachedAdFree(false)
        assertThat(cache.readCachedAdFree()).isFalse()
    }
}
