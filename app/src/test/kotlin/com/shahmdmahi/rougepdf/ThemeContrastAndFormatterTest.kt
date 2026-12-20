package com.shahmdmahi.rougepdf

import com.google.common.truth.Truth.assertThat
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.ui.theme.RougeColors
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class ThemeContrastAndFormatterTest {

    private fun linearize(channel: Float): Double = if (channel <= 0.03928f) channel / 12.92 else ((channel + 0.055) / 1.055).pow(2.4)

    private fun relativeLuminance(color: androidx.compose.ui.graphics.Color): Double = 0.2126 * linearize(color.red) + 0.7152 * linearize(color.green) + 0.0722 * linearize(color.blue)

    private fun contrastRatio(
        fg: androidx.compose.ui.graphics.Color,
        bg: androidx.compose.ui.graphics.Color,
    ): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    @Test
    fun rougePaletteMeetsWcagAaContrast() {
        assertThat(contrastRatio(RougeColors.LightOnBackground, RougeColors.LightBackground)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.LightOnSurface, RougeColors.LightSurface)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.LightOnSurfaceVariant, RougeColors.LightSurface)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.LightOnPrimary, RougeColors.LightPrimary)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.LightPrimary, RougeColors.LightBackground)).isAtLeast(4.5)

        assertThat(contrastRatio(RougeColors.DarkOnBackground, RougeColors.DarkBackground)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.DarkOnSurface, RougeColors.DarkSurface)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.DarkOnSurfaceVariant, RougeColors.DarkSurface)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.DarkOnPrimary, RougeColors.DarkPrimary)).isAtLeast(4.5)
        assertThat(contrastRatio(RougeColors.DarkPrimary, RougeColors.DarkBackground)).isAtLeast(4.5)
    }

    @Test
    fun byteFormatterFormatsExpectedUnits() {
        assertThat(ByteFormatter.format(0)).isEqualTo("0 B")
        assertThat(ByteFormatter.format(512)).isEqualTo("512 B")
        assertThat(ByteFormatter.format(1024)).isEqualTo("1 KB")
        assertThat(ByteFormatter.format(1024L * 1024L)).isEqualTo("1 MB")
    }
}
