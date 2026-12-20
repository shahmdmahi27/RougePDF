package com.shahmdmahi.rougepdf.billing

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BillingPurchaseEvaluatorTest {

    @Test
    fun purchasedRecordGrantsAdFreeAndQueuesAcknowledgement() {
        val result = BillingPurchaseEvaluator.evaluate(
            listOf(
                PurchaseRecordSnapshot(
                    productIds = listOf(REMOVE_ADS_PRODUCT_ID),
                    isPurchased = true,
                    isPending = false,
                    isAcknowledged = false,
                    purchaseToken = "tok_123",
                ),
            ),
        )
        assertThat(result.hasActiveEntitlement).isTrue()
        assertThat(result.tokensToAcknowledge).containsExactly("tok_123")
        assertThat(result.hasPendingPurchase).isFalse()
        assertThat(
            BillingPurchaseEvaluator.reconcileEntitlement(true, Entitlement.Free, result),
        ).isEqualTo(Entitlement.AdFree)
    }

    @Test
    fun pendingRecordDoesNotGrantAdFree() {
        val result = BillingPurchaseEvaluator.evaluate(
            listOf(
                PurchaseRecordSnapshot(
                    productIds = listOf(REMOVE_ADS_PRODUCT_ID),
                    isPurchased = false,
                    isPending = true,
                    isAcknowledged = false,
                    purchaseToken = "tok_pending",
                ),
            ),
        )
        assertThat(result.hasActiveEntitlement).isFalse()
        assertThat(result.tokensToAcknowledge).isEmpty()
        assertThat(result.hasPendingPurchase).isTrue()
        assertThat(
            BillingPurchaseEvaluator.reconcileEntitlement(true, Entitlement.Free, result),
        ).isEqualTo(Entitlement.Free)
    }

    @Test
    fun refundRevertsToFreeAndOfflineKeepsCached() {
        val empty = BillingPurchaseEvaluator.evaluate(emptyList())
        assertThat(
            BillingPurchaseEvaluator.reconcileEntitlement(
                querySucceeded = true,
                previous = Entitlement.AdFree,
                evaluation = empty,
            ),
        ).isEqualTo(Entitlement.Free)

        assertThat(
            BillingPurchaseEvaluator.reconcileEntitlement(
                querySucceeded = false,
                previous = Entitlement.AdFree,
                evaluation = empty,
            ),
        ).isEqualTo(Entitlement.AdFree)
    }
}
