package com.shahmdmahi.rougepdf.billing

import android.app.Activity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/** Fake billing implementation for unit tests, debug toggles, and pre-payments-profile builds. */
class FakeBillingRepository(
    initialEntitlement: Entitlement = Entitlement.Free,
    initialProduct: RemoveAdsProduct? = RemoveAdsProduct(
        formattedPrice = "\$2.99",
        offerToken = "fake-offer-token",
    ),
) : BillingRepository {

    private val _entitlement = MutableStateFlow(initialEntitlement)
    override val entitlement: StateFlow<Entitlement> = _entitlement.asStateFlow()

    private val _product = MutableStateFlow(initialProduct)
    override val product: StateFlow<RemoveAdsProduct?> = _product.asStateFlow()

    private val _events = MutableSharedFlow<PurchaseUiEvent>(extraBufferCapacity = 4)
    override val events: SharedFlow<PurchaseUiEvent> = _events.asSharedFlow()

    override fun start() = Unit

    override fun refresh() = Unit

    override fun launchPurchase(activity: Activity) {
        simulatePurchase()
    }

    fun simulatePurchase() {
        _entitlement.value = Entitlement.AdFree
        _events.tryEmit(PurchaseUiEvent.Purchased)
    }

    fun simulatePending() {
        // Pending purchases do not grant AdFree entitlement.
        _events.tryEmit(PurchaseUiEvent.Pending)
    }

    fun simulateRefund() {
        _entitlement.value = Entitlement.Free
    }

    override fun restorePurchases() {
        if (_entitlement.value == Entitlement.AdFree) {
            _events.tryEmit(PurchaseUiEvent.AlreadyOwned)
        } else {
            _events.tryEmit(PurchaseUiEvent.Error("No active Remove ads purchase found."))
        }
    }

    override fun dispose() = Unit
}
