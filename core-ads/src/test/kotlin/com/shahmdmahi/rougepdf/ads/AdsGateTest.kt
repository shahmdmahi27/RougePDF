package com.shahmdmahi.rougepdf.ads

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AdsGateTest {

    @Test
    fun returnsFalseWhenAdFreeResolvesInTime() = runTest {
        val stream = flow {
            emit(null)
            delay(50)
            emit(true)
        }
        assertThat(AdsGate.awaitShouldRequestAds(stream, timeoutMs = 500)).isFalse()
    }

    @Test
    fun returnsTrueWhenFreeResolvesInTime() = runTest {
        val stream = flow {
            emit(null)
            delay(50)
            emit(false)
        }
        assertThat(AdsGate.awaitShouldRequestAds(stream, timeoutMs = 500)).isTrue()
    }

    @Test
    fun failsClosedOnTimeoutWhenBillingIsUnresolved() = runTest {
        val stream = flow<Boolean?> {
            emit(null)
            delay(5_000)
        }
        assertThat(AdsGate.awaitShouldRequestAds(stream, timeoutMs = 200)).isFalse()
    }
}
