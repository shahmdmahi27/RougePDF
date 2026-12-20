package com.shahmdmahi.rougepdf.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.TextSnippet
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shahmdmahi.rougepdf.BuildConfig
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ads.AnchoredBannerAdSlot
import com.shahmdmahi.rougepdf.billing.Entitlement
import com.shahmdmahi.rougepdf.billing.RemoveAdsProduct
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.data.RecentFileEntity
import com.shahmdmahi.rougepdf.ui.navigation.RougeRoute
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

private data class ToolCardSpec(
    val route: RougeRoute,
    val titleRes: Int,
    val descRes: Int,
    val icon: ImageVector,
)

private val CoreTools = listOf(
    ToolCardSpec(RougeRoute.Viewer(null), R.string.tool_view, R.string.tool_view_desc, Icons.Default.Description),
    ToolCardSpec(RougeRoute.Merge, R.string.tool_merge, R.string.tool_merge_desc, Icons.AutoMirrored.Filled.MergeType),
    ToolCardSpec(RougeRoute.Split, R.string.tool_split, R.string.tool_split_desc, Icons.AutoMirrored.Filled.CallSplit),
    ToolCardSpec(RougeRoute.Organize, R.string.tool_organize, R.string.tool_organize_desc, Icons.Default.GridView),
    ToolCardSpec(RougeRoute.ImageToPdf, R.string.tool_image_to_pdf, R.string.tool_image_to_pdf_desc, Icons.Default.Collections),
    ToolCardSpec(RougeRoute.PdfToImages, R.string.tool_pdf_to_images, R.string.tool_pdf_to_images_desc, Icons.Default.Image),
    ToolCardSpec(RougeRoute.Compress, R.string.tool_compress, R.string.tool_compress_desc, Icons.Default.Compress),
    ToolCardSpec(RougeRoute.Protect, R.string.tool_protect, R.string.tool_protect_desc, Icons.Default.Lock),
    ToolCardSpec(RougeRoute.Unlock, R.string.tool_unlock, R.string.tool_unlock_desc, Icons.Default.LockOpen),
)

private val MoreTools = listOf(
    ToolCardSpec(RougeRoute.Watermark, R.string.tool_watermark, R.string.tool_watermark_desc, Icons.Default.WaterDrop),
    ToolCardSpec(RougeRoute.PageNumbers, R.string.tool_page_numbers, R.string.tool_page_numbers_desc, Icons.Default.FormatListNumbered),
    ToolCardSpec(RougeRoute.Sign, R.string.tool_sign, R.string.tool_sign_desc, Icons.Default.Draw),
    ToolCardSpec(RougeRoute.ExtractText, R.string.tool_extract_text, R.string.tool_extract_text_desc, Icons.Default.TextSnippet),
    ToolCardSpec(RougeRoute.ScanToPdf, R.string.tool_scan, R.string.tool_scan_desc, Icons.Default.DocumentScanner),
    ToolCardSpec(RougeRoute.EditMetadata, R.string.tool_metadata, R.string.tool_metadata_desc, Icons.Default.EditNote),
)

@Composable
fun HomeScreen(
    recents: List<RecentFileEntity>,
    entitlement: Entitlement,
    product: RemoveAdsProduct?,
    adUnitId: String,
    canShowAds: Boolean,
    onOpenTool: (RougeRoute) -> Unit,
    onOpenRecent: (String) -> Unit,
    onSeeAllRecents: () -> Unit,
    onBuyRemoveAds: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 158.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = RougeSpacing.Lg,
                end = RougeSpacing.Lg,
                top = RougeSpacing.Lg,
                bottom = RougeSpacing.Lg,
            ),
            horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(RougeSpacing.Xs)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.tagline),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(RougeSpacing.Xs))
                    Text(
                        text = stringResource(R.string.privacy_notice_short),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (BuildConfig.BILLING_UI_ENABLED && entitlement != Entitlement.AdFree) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "remove_ads_card") {
                    Surface(
                        shape = RougeRadii.Medium,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onBuyRemoveAds),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = RougeSpacing.MinTouchTarget)
                                .padding(horizontal = RougeSpacing.Md, vertical = RougeSpacing.Sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.remove_ads_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = product?.let {
                                        stringResource(R.string.remove_ads_buy_with_price, it.formattedPrice)
                                    } ?: stringResource(R.string.remove_ads_unavailable),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(R.string.action_open),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "section_core") {
                Text(
                    text = stringResource(R.string.home_section_core),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = RougeSpacing.Sm),
                )
            }

            items(CoreTools, key = { "core_${it.titleRes}" }) { spec ->
                ToolTile(spec = spec, onClick = { onOpenTool(spec.route) })
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "section_more") {
                Text(
                    text = stringResource(R.string.home_section_more),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = RougeSpacing.Sm),
                )
            }

            items(MoreTools, key = { "more_${it.titleRes}" }) { spec ->
                ToolTile(spec = spec, onClick = { onOpenTool(spec.route) })
            }

            item(span = { GridItemSpan(maxLineSpan) }, key = "section_recents") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = RougeSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.home_section_recent),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (recents.isNotEmpty()) {
                        TextButton(onClick = onSeeAllRecents) {
                            Text(stringResource(R.string.home_see_all))
                        }
                    }
                }
            }

            if (recents.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "recents_empty") {
                    Text(
                        text = stringResource(R.string.home_no_recents),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(recents.take(3), key = { "recent_${it.uriString}" }, span = { GridItemSpan(maxLineSpan) }) { item ->
                    RecentRowCard(entry = item, onClick = { onOpenRecent(item.uriString) })
                }
            }
        }

        if (canShowAds) {
            Spacer(Modifier.height(RougeSpacing.Sm))
            AnchoredBannerAdSlot(adUnitId = adUnitId, canShowAds = true)
        }
    }
}

@Composable
private fun ToolTile(
    spec: ToolCardSpec,
    onClick: () -> Unit,
) {
    Surface(
        shape = RougeRadii.Large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 108.dp)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(RougeSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
        ) {
            Surface(
                shape = RougeRadii.Small,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Text(
                text = stringResource(spec.titleRes),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(spec.descRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun RecentRowCard(
    entry: RecentFileEntity,
    onClick: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Surface(
        shape = RougeRadii.Medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = RougeSpacing.MinTouchTarget)
                .padding(horizontal = RougeSpacing.Md, vertical = RougeSpacing.Sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (entry.isEncrypted) Icons.Default.Lock else Icons.Default.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(RougeSpacing.Md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val pagesLabel = if (entry.pageCount > 0) {
                    pluralStringResource(R.plurals.page_count, entry.pageCount, entry.pageCount) + "  |  "
                } else {
                    ""
                }
                val encLabel = if (entry.isEncrypted) "  |  " + stringResource(R.string.recents_encrypted) else ""
                Text(
                    text = pagesLabel + ByteFormatter.format(entry.sizeBytes) + encLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            trailing()
        }
    }
}
