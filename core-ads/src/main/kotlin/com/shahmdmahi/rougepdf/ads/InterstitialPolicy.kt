package com.shahmdmahi.rougepdf.ads

/** Pure policy state machine governing interstitial frequency caps and eligibility rules. */
class InterstitialPolicy(
    private val minIntervalMs: Long = 180_000L,
    private val maxPerSession: Int = 3,
) {
    private var completedTasksInSession: Int = 0
    private var shownInSession: Int = 0
    private var lastShownEpochMs: Long? = null

    fun recordCompletedTask() {
        completedTasksInSession += 1
    }

    fun canShowOnReturnHome(
        isAdFree: Boolean,
        canRequestAds: Boolean,
        nowEpochMs: Long,
    ): Boolean {
        if (isAdFree || !canRequestAds) return false
        if (completedTasksInSession <= 1) return false
        if (shownInSession >= maxPerSession) return false
        val last = lastShownEpochMs ?: return true
        return (nowEpochMs - last) >= minIntervalMs
    }

    fun recordShown(nowEpochMs: Long) {
        shownInSession += 1
        lastShownEpochMs = nowEpochMs
    }

    fun resetSession() {
        completedTasksInSession = 0
        shownInSession = 0
        lastShownEpochMs = null
    }
}
