package com.shahmdmahi.rougepdf.ads

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Prevents flashing ads at paying users during cold start by waiting briefly
 * for billing entitlement resolution before allowing ad requests.
 */
object AdsGate {
    const val DEFAULT_WAIT_MS: Long = 1_500L

    suspend fun awaitShouldRequestAds(
        isAdFreeFlow: Flow<Boolean?>,
        timeoutMs: Long = DEFAULT_WAIT_MS,
    ): Boolean {
        val resolved = withTimeoutOrNull(timeoutMs) {
            isAdFreeFlow.filter { it != null }.first()
        }
        return resolved == false
    }
}
