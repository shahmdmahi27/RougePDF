package com.shahmdmahi.rougepdf.billing

data class PurchaseRecordSnapshot(
    val productIds: List<String>,
    val isPurchased: Boolean,
    val isPending: Boolean,
    val isAcknowledged: Boolean,
    val purchaseToken: String,
)

data class PurchaseEvaluationResult(
    val hasActiveEntitlement: Boolean,
    val tokensToAcknowledge: List<String>,
    val hasPendingPurchase: Boolean,
)

/** Pure evaluator for Play Billing purchase snapshots so state transitions are unit-testable. */
object BillingPurchaseEvaluator {

    fun evaluate(
        records: List<PurchaseRecordSnapshot>,
        targetProductId: String = REMOVE_ADS_PRODUCT_ID,
    ): PurchaseEvaluationResult {
        var active = false
        var pending = false
        val toAck = mutableListOf<String>()
        for (record in records) {
            if (!record.productIds.contains(targetProductId)) continue
            if (record.isPurchased) {
                active = true
                if (!record.isAcknowledged) {
                    toAck.add(record.purchaseToken)
                }
            } else if (record.isPending) {
                pending = true
            }
        }
        return PurchaseEvaluationResult(
            hasActiveEntitlement = active,
            tokensToAcknowledge = toAck,
            hasPendingPurchase = pending,
        )
    }

    fun reconcileEntitlement(
        querySucceeded: Boolean,
        previous: Entitlement,
        evaluation: PurchaseEvaluationResult,
    ): Entitlement {
        if (!querySucceeded) return previous
        return if (evaluation.hasActiveEntitlement) Entitlement.AdFree else Entitlement.Free
    }
}
