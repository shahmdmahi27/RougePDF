package com.shahmdmahi.rougepdf.billing

import android.app.Activity
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

const val REMOVE_ADS_PRODUCT_ID: String = "remove_ads"

sealed interface Entitlement {
    data object Unknown : Entitlement
    data object Free : Entitlement
    data object AdFree : Entitlement
}

data class RemoveAdsProduct(
    val productId: String = REMOVE_ADS_PRODUCT_ID,
    val formattedPrice: String,
    val offerToken: String,
)

sealed interface PurchaseUiEvent {
    data object Purchased : PurchaseUiEvent
    data object AlreadyOwned : PurchaseUiEvent
    data object Pending : PurchaseUiEvent
    data object Cancelled : PurchaseUiEvent
    data class Error(val message: String) : PurchaseUiEvent
}

interface BillingRepository {
    val entitlement: StateFlow<Entitlement>
    val product: StateFlow<RemoveAdsProduct?>
    val events: SharedFlow<PurchaseUiEvent>

    fun start()
    fun refresh()
    fun launchPurchase(activity: Activity)
    fun restorePurchases()
    fun dispose()
}
