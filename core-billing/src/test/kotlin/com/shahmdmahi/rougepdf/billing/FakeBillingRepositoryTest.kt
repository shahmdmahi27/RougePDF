package com.shahmdmahi.rougepdf.billing

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FakeBillingRepositoryTest {

    @Test
    fun purchasePendingAndRefundTransitionsAreConsistent() {
        val repo = FakeBillingRepository(initialEntitlement = Entitlement.Free)
        assertThat(repo.entitlement.value).isEqualTo(Entitlement.Free)

        repo.simulatePending()
        assertThat(repo.entitlement.value).isEqualTo(Entitlement.Free)

        repo.simulatePurchase()
        assertThat(repo.entitlement.value).isEqualTo(Entitlement.AdFree)

        repo.simulateRefund()
        assertThat(repo.entitlement.value).isEqualTo(Entitlement.Free)
    }
}
