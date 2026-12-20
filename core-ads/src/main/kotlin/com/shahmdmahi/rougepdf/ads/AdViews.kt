package com.shahmdmahi.rougepdf.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import kotlin.math.min

/** Loads and shows interstitial ads exclusively on return-home transitions under [InterstitialPolicy]. */
class InterstitialAdController(
    private val context: Context,
    private val adUnitId: String,
    private val policy: InterstitialPolicy = InterstitialPolicy(),
) {
    private var loadedAd: InterstitialAd? = null
    private var isLoading: Boolean = false
    private var failureCount: Int = 0
    private val mainHandler = Handler(Looper.getMainLooper())

    fun preloadIfEligible(isAdFree: Boolean, canRequestAds: Boolean) {
        val blocked = isAdFree || !canRequestAds
        val busy = loadedAd != null || isLoading
        if (blocked || busy) return
        isLoading = true
        InterstitialAd.load(
            context.applicationContext,
            adUnitId,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    isLoading = false
                    failureCount = 0
                    loadedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    isLoading = false
                    loadedAd = null
                    failureCount += 1
                    val delayMs = min(32_000L, 2_000L shl min(failureCount - 1, 4))
                    mainHandler.postDelayed({ preloadIfEligible(isAdFree, canRequestAds) }, delayMs)
                }
            },
        )
    }

    fun recordCompletedTask(isAdFree: Boolean, canRequestAds: Boolean) {
        policy.recordCompletedTask()
        preloadIfEligible(isAdFree, canRequestAds)
    }

    fun maybeShowOnReturnHome(
        activity: Activity,
        isAdFree: Boolean,
        canRequestAds: Boolean,
        nowEpochMs: Long = System.currentTimeMillis(),
        onDone: () -> Unit,
    ) {
        val ad = loadedAd
        if (ad == null || !policy.canShowOnReturnHome(isAdFree, canRequestAds, nowEpochMs)) {
            onDone()
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                loadedAd = null
                preloadIfEligible(isAdFree, canRequestAds)
                onDone()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                loadedAd = null
                onDone()
            }
        }
        policy.recordShown(nowEpochMs)
        ad.show(activity)
    }

    fun clear() {
        mainHandler.removeCallbacksAndMessages(null)
        loadedAd = null
        isLoading = false
    }
}

/**
 * Anchored adaptive banner using GMA v25.x [AdSize.getLargeAnchoredAdaptiveBannerAdSize].
 * Reserves height while loading to avoid layout shifts, and collapses cleanly when ad-free or failed.
 */
@Composable
fun AnchoredBannerAdSlot(
    adUnitId: String,
    canShowAds: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!canShowAds) return

    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp.coerceAtLeast(320)
    val adSize = remember(context, screenWidthDp) {
        AdSize.getLargeAnchoredAdaptiveBannerAdSize(context, screenWidthDp)
    }
    var permanentlyFailed by remember(adUnitId) { mutableStateOf(false) }
    var retries by remember(adUnitId) { mutableStateOf(0) }

    val adView = remember(context, adUnitId, adSize) {
        AdView(context).apply {
            setAdSize(adSize)
            this.adUnitId = adUnitId
        }
    }

    DisposableEffect(adView) {
        val handler = Handler(Looper.getMainLooper())
        adView.adListener = object : AdListener() {
            override fun onAdLoaded() {
                retries = 0
                permanentlyFailed = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                if (retries >= 3) {
                    permanentlyFailed = true
                } else {
                    retries += 1
                    val delayMs = min(32_000L, 2_000L shl (retries - 1))
                    handler.postDelayed({ adView.loadAd(AdRequest.Builder().build()) }, delayMs)
                }
            }
        }
        adView.loadAd(AdRequest.Builder().build())
        onDispose {
            handler.removeCallbacksAndMessages(null)
            adView.destroy()
        }
    }

    if (permanentlyFailed) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(adSize.height.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
    }
}

/** Distinct native ad slot rendered only inside Recents after the third document item. */
@Composable
fun RecentsNativeAdItem(
    adUnitId: String,
    canShowAds: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!canShowAds) return

    val context = LocalContext.current
    var loadedNativeAd by remember(adUnitId) { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context, adUnitId) {
        var disposed = false
        val loader = AdLoader.Builder(context, adUnitId)
            .forNativeAd { nativeAd ->
                if (disposed) {
                    nativeAd.destroy()
                } else {
                    loadedNativeAd?.destroy()
                    loadedNativeAd = nativeAd
                }
            }
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build(),
            )
            .withAdListener(
                object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        // Collapse silently when no native ad fills.
                    }
                },
            )
            .build()
        loader.loadAd(AdRequest.Builder().build())
        onDispose {
            disposed = true
            loadedNativeAd?.destroy()
            loadedNativeAd = null
        }
    }

    val ad = loadedNativeAd ?: return
    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            LayoutInflater.from(ctx).inflate(R.layout.native_ad_recents, null) as NativeAdView
        },
        update = { adView ->
            bindNativeAd(adView, ad)
        },
    )
}

private fun bindNativeAd(view: NativeAdView, ad: NativeAd) {
    val headlineView = view.findViewById<TextView>(R.id.native_ad_headline)
    val bodyView = view.findViewById<TextView>(R.id.native_ad_body)
    val ctaView = view.findViewById<Button>(R.id.native_ad_cta)
    val iconView = view.findViewById<ImageView>(R.id.native_ad_icon)
    val advertiserView = view.findViewById<TextView>(R.id.native_ad_advertiser)
    val mediaView = view.findViewById<MediaView>(R.id.native_ad_media)

    view.headlineView = headlineView
    view.bodyView = bodyView
    view.callToActionView = ctaView
    view.iconView = iconView
    view.advertiserView = advertiserView
    view.mediaView = mediaView

    headlineView.text = ad.headline
    if (ad.body.isNullOrBlank()) {
        bodyView.visibility = View.GONE
    } else {
        bodyView.visibility = View.VISIBLE
        bodyView.text = ad.body
    }
    if (ad.callToAction.isNullOrBlank()) {
        ctaView.visibility = View.GONE
    } else {
        ctaView.visibility = View.VISIBLE
        ctaView.text = ad.callToAction
    }
    if (ad.icon == null) {
        iconView.visibility = View.GONE
    } else {
        iconView.visibility = View.VISIBLE
        iconView.setImageDrawable(ad.icon?.drawable)
    }
    advertiserView.text = ad.advertiser.orEmpty()
    mediaView.visibility = if (ad.mediaContent != null && ad.mediaContent!!.hasVideoContent()) {
        View.VISIBLE
    } else {
        View.GONE
    }
    view.setNativeAd(ad)
}
