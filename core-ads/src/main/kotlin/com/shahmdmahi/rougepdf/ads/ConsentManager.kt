package com.shahmdmahi.rougepdf.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** Manages Google UMP consent gathering and gates MobileAds initialization. */
class ConsentManager(
    private val context: Context,
) {
    private val consentInformation: ConsentInformation by lazy {
        UserMessagingPlatform.getConsentInformation(context.applicationContext)
    }
    private val adsInitialized = AtomicBoolean(false)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    fun gatherConsent(
        activity: Activity,
        isAdFree: Boolean,
        debugEeaGeography: Boolean = false,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (isAdFree) {
            _canRequestAds.value = false
            _privacyOptionsRequired.value = false
            onComplete(false)
            return
        }

        val paramsBuilder = ConsentRequestParameters.Builder()
        if (debugEeaGeography) {
            val debugSettings = ConsentDebugSettings.Builder(activity)
                .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
                .build()
            paramsBuilder.setConsentDebugSettings(debugSettings)
        }
        val params = paramsBuilder.build()

        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    val allowed = consentInformation.canRequestAds()
                    _canRequestAds.value = allowed
                    _privacyOptionsRequired.value =
                        consentInformation.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
                    onComplete(allowed)
                }
            },
            {
                // Fail closed: if consent update fails, do not request ads.
                _canRequestAds.value = false
                _privacyOptionsRequired.value = false
                onComplete(false)
            },
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) {
            _canRequestAds.value = consentInformation.canRequestAds()
            _privacyOptionsRequired.value =
                consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
            onDismissed()
        }
    }

    suspend fun initializeMobileAdsIfAllowed(isAdFree: Boolean) {
        if (isAdFree || !_canRequestAds.value) return
        if (!adsInitialized.compareAndSet(false, true)) return
        withContext(Dispatchers.IO) {
            val config = RequestConfiguration.Builder()
                .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
                .build()
            MobileAds.setRequestConfiguration(config)
            MobileAds.initialize(context.applicationContext) {}
        }
    }

    fun openAdInspector(activity: Activity, onClosed: (String?) -> Unit = {}) {
        MobileAds.openAdInspector(activity) { error ->
            onClosed(error?.message)
        }
    }
}
