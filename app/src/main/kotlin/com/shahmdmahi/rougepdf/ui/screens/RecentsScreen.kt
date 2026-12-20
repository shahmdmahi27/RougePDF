package com.shahmdmahi.rougepdf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ads.AnchoredBannerAdSlot
import com.shahmdmahi.rougepdf.ads.RecentsNativeAdItem
import com.shahmdmahi.rougepdf.data.RecentFileEntity
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun RecentsScreen(
    recents: List<RecentFileEntity>,
    bannerAdUnitId: String,
    nativeAdUnitId: String,
    canShowAds: Boolean,
    onOpenRecent: (String) -> Unit,
    onRemoveRecent: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RougeSpacing.Lg, vertical = RougeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.recents_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            if (recents.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(stringResource(R.string.recents_clear_all))
                }
            }
        }

        if (recents.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(RougeSpacing.Xl),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.recents_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = RougeSpacing.Lg, vertical = RougeSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
            ) {
                itemsIndexed(
                    items = recents,
                    key = { _, item -> item.uriString },
                ) { index, item ->
                    RecentRowCard(
                        entry = item,
                        onClick = { onOpenRecent(item.uriString) },
                        trailing = {
                            IconButton(onClick = { onRemoveRecent(item.uriString) }) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.action_remove),
                                )
                            }
                        },
                    )
                    // Single native ad strictly after the third recent item (index 2).
                    if (index == 2 && canShowAds) {
                        Spacer(Modifier.height(RougeSpacing.Sm))
                        RecentsNativeAdItem(
                            adUnitId = nativeAdUnitId,
                            canShowAds = true,
                        )
                    }
                }
            }
            if (canShowAds) {
                Spacer(Modifier.height(RougeSpacing.Sm))
                AnchoredBannerAdSlot(adUnitId = bannerAdUnitId, canShowAds = true)
            }
        }
    }
}
