package com.shahmdmahi.rougepdf.ads

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InterstitialPolicyTest {

    @Test
    fun neverShowsOnFirstCompletedTask() {
        val policy = InterstitialPolicy()
        policy.recordCompletedTask()
        assertThat(policy.canShowOnReturnHome(isAdFree = false, canRequestAds = true, nowEpochMs = 10_000L)).isFalse()
    }

    @Test
    fun enforcesIntervalAndSessionCap() {
        val policy = InterstitialPolicy(minIntervalMs = 180_000L, maxPerSession = 3)
        policy.recordCompletedTask()
        policy.recordCompletedTask()

        assertThat(policy.canShowOnReturnHome(false, true, 1_000L)).isTrue()
        policy.recordShown(1_000L)

        // Blocked before 3 minutes elapse
        assertThat(policy.canShowOnReturnHome(false, true, 180_999L)).isFalse()
        assertThat(policy.canShowOnReturnHome(false, true, 181_000L)).isTrue()
        policy.recordShown(181_000L)

        assertThat(policy.canShowOnReturnHome(false, true, 400_000L)).isTrue()
        policy.recordShown(400_000L)

        // Blocked after 3 shown in session
        assertThat(policy.canShowOnReturnHome(false, true, 900_000L)).isFalse()
    }

    @Test
    fun blocksWhenAdFreeOrNoConsent() {
        val policy = InterstitialPolicy()
        policy.recordCompletedTask()
        policy.recordCompletedTask()
        assertThat(policy.canShowOnReturnHome(isAdFree = true, canRequestAds = true, nowEpochMs = 1_000L)).isFalse()
        assertThat(policy.canShowOnReturnHome(isAdFree = false, canRequestAds = false, nowEpochMs = 1_000L)).isFalse()
    }
}
