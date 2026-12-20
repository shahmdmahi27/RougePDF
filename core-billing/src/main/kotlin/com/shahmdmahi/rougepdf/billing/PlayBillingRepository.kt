package com.shahmdmahi.rougepdf.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Google Play Billing Library 9.2.1 implementation for the single non-consumable `remove_ads` product.
 * Note: validation is client-side only because RougePDF runs zero developer servers.
 */
class PlayBillingRepository(
    context: Context,
    private val cache: EntitlementCache = EntitlementCache(context.applicationContext),
) : BillingRepository,
    PurchasesUpdatedListener {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _entitlement = MutableStateFlow<Entitlement>(Entitlement.Unknown)
    override val entitlement: StateFlow<Entitlement> = _entitlement.asStateFlow()

    private val _product = MutableStateFlow<RemoveAdsProduct?>(null)
    override val product: StateFlow<RemoveAdsProduct?> = _product.asStateFlow()

    private val _events = MutableSharedFlow<PurchaseUiEvent>(extraBufferCapacity = 4)
    override val events: SharedFlow<PurchaseUiEvent> = _events.asSharedFlow()

    private var cachedDetails: ProductDetails? = null
    private var reconnectAttempt: Int = 0
    private var isStarted: Boolean = false

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build(),
        )
        .build()

    override fun start() {
        if (isStarted) {
            refresh()
            return
        }
        isStarted = true
        scope.launch {
            val cached = cache.readCachedAdFree()
            if (cached != null) {
                _entitlement.value = if (cached) Entitlement.AdFree else Entitlement.Free
            }
            connect()
        }
    }

    override fun refresh() {
        if (!billingClient.isReady) {
            connect()
            return
        }
        queryProductDetails()
        queryActivePurchases()
    }

    override fun restorePurchases() {
        if (!billingClient.isReady) {
            connect()
            return
        }
        queryActivePurchases(emitRestoreFeedback = true)
    }

    override fun launchPurchase(activity: Activity) {
        val details = cachedDetails
        val offerToken = _product.value?.offerToken
        if (details == null || offerToken.isNullOrBlank()) {
            _events.tryEmit(PurchaseUiEvent.Error("Product is unavailable. Check your connection and try again."))
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offerToken)
                        .build(),
                ),
            )
            .build()
        val result = billingClient.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _events.tryEmit(PurchaseUiEvent.Error(result.debugMessage.ifBlank { "Unable to start purchase." }))
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                handlePurchases(purchases.orEmpty(), isFromUserFlow = true)
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _events.tryEmit(PurchaseUiEvent.Cancelled)
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _events.tryEmit(PurchaseUiEvent.AlreadyOwned)
                queryActivePurchases()
            }

            else -> {
                _events.tryEmit(PurchaseUiEvent.Error(billingResult.debugMessage.ifBlank { "Purchase failed." }))
            }
        }
    }

    private fun connect() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryActivePurchases()
            return
        }
        billingClient.startConnection(
            object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        reconnectAttempt = 0
                        queryProductDetails()
                        queryActivePurchases()
                    } else {
                        scheduleReconnect()
                    }
                }

                override fun onBillingServiceDisconnected() {
                    scheduleReconnect()
                }
            },
        )
    }

    private fun scheduleReconnect() {
        reconnectAttempt += 1
        val delayMs = min(30_000L, 1_000L shl min(reconnectAttempt - 1, 5))
        scope.launch {
            delay(delayMs)
            if (isStarted) connect()
        }
    }

    private fun queryProductDetails() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(REMOVE_ADS_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        billingClient.queryProductDetailsAsync(params) { result, detailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val details = detailsResult.productDetailsList.firstOrNull { it.productId == REMOVE_ADS_PRODUCT_ID }
                ?: return@queryProductDetailsAsync
            val offer = details.oneTimePurchaseOfferDetailsList?.firstOrNull()
                ?: details.oneTimePurchaseOfferDetails
                ?: return@queryProductDetailsAsync
            val token = offer.offerToken ?: return@queryProductDetailsAsync
            cachedDetails = details
            _product.value = RemoveAdsProduct(
                productId = REMOVE_ADS_PRODUCT_ID,
                formattedPrice = offer.formattedPrice,
                offerToken = token,
            )
        }
    }

    private fun queryActivePurchases(emitRestoreFeedback: Boolean = false) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                // Keep cached entitlement when offline or Play cannot be reached.
                if (emitRestoreFeedback) {
                    _events.tryEmit(PurchaseUiEvent.Error("Could not reach Google Play to restore purchases."))
                }
                return@queryPurchasesAsync
            }
            val evaluation = evaluatePurchases(purchases)
            evaluation.tokensToAcknowledge.forEach { acknowledgeWithRetry(it) }
            val next = BillingPurchaseEvaluator.reconcileEntitlement(
                querySucceeded = true,
                previous = _entitlement.value,
                evaluation = evaluation,
            )
            updateEntitlement(adFree = next == Entitlement.AdFree)
            if (emitRestoreFeedback) {
                if (next == Entitlement.AdFree) {
                    _events.tryEmit(PurchaseUiEvent.AlreadyOwned)
                } else {
                    _events.tryEmit(PurchaseUiEvent.Error("No active Remove ads purchase found."))
                }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>, isFromUserFlow: Boolean): Boolean {
        val evaluation = evaluatePurchases(purchases)
        evaluation.tokensToAcknowledge.forEach { acknowledgeWithRetry(it) }
        if (evaluation.hasActiveEntitlement) {
            updateEntitlement(adFree = true)
            if (isFromUserFlow) _events.tryEmit(PurchaseUiEvent.Purchased)
        } else if (evaluation.hasPendingPurchase && isFromUserFlow) {
            _events.tryEmit(PurchaseUiEvent.Pending)
        }
        return evaluation.hasActiveEntitlement
    }

    private fun evaluatePurchases(purchases: List<Purchase>): PurchaseEvaluationResult = BillingPurchaseEvaluator.evaluate(
        purchases.map { purchase ->
            PurchaseRecordSnapshot(
                productIds = purchase.products,
                isPurchased = purchase.purchaseState == Purchase.PurchaseState.PURCHASED,
                isPending = purchase.purchaseState == Purchase.PurchaseState.PENDING,
                isAcknowledged = purchase.isAcknowledged,
                purchaseToken = purchase.purchaseToken,
            )
        },
    )

    private fun acknowledgeWithRetry(purchaseToken: String, attempt: Int = 1) {
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { result ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK && attempt < 5) {
                val delayMs = min(30_000L, 1_500L shl (attempt - 1))
                scope.launch {
                    delay(delayMs)
                    acknowledgeWithRetry(purchaseToken, attempt + 1)
                }
            }
        }
    }

    private fun updateEntitlement(adFree: Boolean) {
        _entitlement.value = if (adFree) Entitlement.AdFree else Entitlement.Free
        scope.launch {
            cache.writeCachedAdFree(adFree)
        }
    }

    override fun dispose() {
        isStarted = false
        runCatching { billingClient.endConnection() }
        scope.cancel()
    }
}
