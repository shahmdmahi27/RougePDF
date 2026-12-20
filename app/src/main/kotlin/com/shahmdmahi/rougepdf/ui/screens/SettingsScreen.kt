package com.shahmdmahi.rougepdf.ui.screens

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.shahmdmahi.rougepdf.BuildConfig
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.billing.Entitlement
import com.shahmdmahi.rougepdf.billing.RemoveAdsProduct
import com.shahmdmahi.rougepdf.data.AppSettings
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.engine.PageSizePreset
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing
import com.shahmdmahi.rougepdf.ui.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    cacheBytes: Long,
    privacyOptionsRequired: Boolean,
    entitlement: Entitlement,
    product: RemoveAdsProduct?,
    billingMessage: String?,
    onThemeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onDefaultPageSizeChange: (PageSizePreset) -> Unit,
    onClearCache: () -> Unit,
    onOpenPrivacyOptions: () -> Unit,
    onBuyRemoveAds: () -> Unit,
    onRestorePurchase: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenAdInspector: () -> Unit,
    onDebugEeaConsentChange: (Boolean) -> Unit,
) {
    var showAbout by remember { mutableStateOf(false) }
    var cacheClearedBanner by remember { mutableStateOf(false) }
    val currentLocales = AppCompatDelegate.getApplicationLocales()
    val currentLang = if (currentLocales.isEmpty) "" else currentLocales.get(0)?.language.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(RougeSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Lg),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        // Appearance
        SettingsSection(title = stringResource(R.string.settings_appearance)) {
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Xs),
            ) {
                FilterChip(
                    selected = settings.themeMode == ThemeMode.SYSTEM,
                    onClick = { onThemeChange(ThemeMode.SYSTEM) },
                    label = { Text(stringResource(R.string.theme_system)) },
                )
                FilterChip(
                    selected = settings.themeMode == ThemeMode.DARK,
                    onClick = { onThemeChange(ThemeMode.DARK) },
                    label = { Text(stringResource(R.string.theme_dark)) },
                )
                FilterChip(
                    selected = settings.themeMode == ThemeMode.LIGHT,
                    onClick = { onThemeChange(ThemeMode.LIGHT) },
                    label = { Text(stringResource(R.string.theme_light)) },
                )
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(R.string.settings_dynamic_color_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = settings.dynamicColor, onCheckedChange = onDynamicColorChange)
                }
            }

            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Xs),
            ) {
                FilterChip(
                    selected = currentLang.isEmpty(),
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) },
                    label = { Text(stringResource(R.string.language_system)) },
                )
                FilterChip(
                    selected = currentLang == "en",
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en")) },
                    label = { Text(stringResource(R.string.language_en)) },
                )
                FilterChip(
                    selected = currentLang == "bn",
                    onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("bn")) },
                    label = { Text(stringResource(R.string.language_bn)) },
                )
            }

            Text(stringResource(R.string.settings_default_page_size), style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                FilterChip(
                    selected = settings.defaultPageSize == PageSizePreset.A4,
                    onClick = { onDefaultPageSizeChange(PageSizePreset.A4) },
                    label = { Text(stringResource(R.string.page_size_a4)) },
                )
                FilterChip(
                    selected = settings.defaultPageSize == PageSizePreset.LETTER,
                    onClick = { onDefaultPageSizeChange(PageSizePreset.LETTER) },
                    label = { Text(stringResource(R.string.page_size_letter)) },
                )
            }
        }

        // Storage
        SettingsSection(title = stringResource(R.string.settings_storage)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_clear_cache), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.settings_cache_size, ByteFormatter.format(cacheBytes)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = {
                        onClearCache()
                        cacheClearedBanner = true
                    },
                ) {
                    Text(stringResource(R.string.action_clear))
                }
            }
            if (cacheClearedBanner) {
                Text(
                    text = stringResource(R.string.settings_cache_cleared),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        // Privacy & Ads / Billing
        SettingsSection(title = stringResource(R.string.settings_privacy_monetization)) {
            if (privacyOptionsRequired) {
                SettingsRow(
                    title = stringResource(R.string.settings_privacy_options),
                    subtitle = stringResource(R.string.settings_privacy_options_desc),
                    onClick = onOpenPrivacyOptions,
                )
            }

            if (BuildConfig.BILLING_UI_ENABLED) {
                Text(
                    text = stringResource(R.string.remove_ads_copy),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (entitlement == Entitlement.AdFree) {
                    Text(
                        text = stringResource(R.string.remove_ads_active),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                } else {
                    Button(
                        onClick = onBuyRemoveAds,
                        enabled = product != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(
                            product?.let {
                                stringResource(R.string.remove_ads_buy_with_price, it.formattedPrice)
                            } ?: stringResource(R.string.remove_ads_unavailable),
                        )
                    }
                }
                OutlinedButton(
                    onClick = onRestorePurchase,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.restore_purchase))
                }
                billingMessage?.let { msg ->
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // About
        SettingsSection(title = stringResource(R.string.settings_about)) {
            SettingsRow(title = stringResource(R.string.settings_licenses), onClick = onOpenLicenses)
            SettingsRow(title = stringResource(R.string.settings_privacy_policy), onClick = onOpenPrivacyPolicy)
            SettingsRow(title = stringResource(R.string.settings_about_app), onClick = { showAbout = true })
        }

        if (BuildConfig.DEBUG) {
            SettingsSection(title = stringResource(R.string.settings_debug_tools)) {
                SettingsRow(title = stringResource(R.string.settings_ad_inspector), onClick = onOpenAdInspector)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.settings_debug_eea_consent), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = settings.debugEeaConsent, onCheckedChange = onDebugEeaConsentChange)
                }
            }
        }

        Spacer(Modifier.height(RougeSpacing.Lg))
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text(stringResource(R.string.settings_about_app)) },
            text = { Text(stringResource(R.string.about_body, BuildConfig.VERSION_NAME)) },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RougeRadii.Large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(RougeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RougeSpacing.MinTouchTarget)
            .clickable(onClick = onClick)
            .padding(vertical = RougeSpacing.Xs),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge)
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
