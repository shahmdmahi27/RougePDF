package com.shahmdmahi.rougepdf

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SmokeTest {
    @Test
    fun packageIdMatchesBrand() {
        assertThat(BuildConfig.APPLICATION_ID).isEqualTo("com.shahmdmahi.rougepdf")
    }
}
