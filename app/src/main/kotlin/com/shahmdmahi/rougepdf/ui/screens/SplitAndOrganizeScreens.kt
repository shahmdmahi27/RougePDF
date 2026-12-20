package com.shahmdmahi.rougepdf.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolProgressOverlay
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun SplitScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: SplitViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_split)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.consumePendingUri()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(state.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }

                if (state.pageCount > 0) {
                    Text(
                        text = pluralStringResource(R.plurals.page_count, state.pageCount, state.pageCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                        FilterChip(
                            selected = state.tab == SplitTab.RANGES,
                            onClick = { viewModel.setTab(SplitTab.RANGES) },
                            label = { Text(stringResource(R.string.split_mode_ranges)) },
                        )
                        FilterChip(
                            selected = state.tab == SplitTab.EVERY_N,
                            onClick = { viewModel.setTab(SplitTab.EVERY_N) },
                            label = { Text(stringResource(R.string.split_mode_every_n)) },
                        )
                        FilterChip(
                            selected = state.tab == SplitTab.EXTRACT,
                            onClick = { viewModel.setTab(SplitTab.EXTRACT) },
                            label = { Text(stringResource(R.string.split_mode_extract)) },
                        )
                    }

                    when (state.tab) {
                        SplitTab.RANGES -> {
                            OutlinedTextField(
                                value = state.rangeExpression,
                                onValueChange = viewModel::setRangeExpression,
                                label = { Text(stringResource(R.string.split_ranges_hint)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        SplitTab.EVERY_N -> {
                            OutlinedTextField(
                                value = state.everyNText,
                                onValueChange = viewModel::setEveryN,
                                label = { Text(stringResource(R.string.split_every_n_hint)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        SplitTab.EXTRACT -> {
                            val renderer = viewModel.pageRenderer()
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 96.dp),
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                            ) {
                                items(count = state.pageCount, key = { it }) { pageIdx ->
                                    val selected = state.selectedPages.contains(pageIdx)
                                    Surface(
                                        modifier = Modifier.clickable { viewModel.togglePage(pageIdx) },
                                        shape = RougeRadii.Small,
                                        border = BorderStroke(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                        ),
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            ThumbnailImage(
                                                pageIndex = pageIdx,
                                                render = { renderer?.renderPage(pageIdx, 200) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(0.75f),
                                            )
                                            Text(
                                                text = "${pageIdx + 1}",
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(RougeSpacing.Xs),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (state.tab != SplitTab.EXTRACT) {
                        Box(modifier = Modifier.weight(1f))
                    }

                    Button(
                        onClick = { viewModel.executeSplit(title, onResultReady) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.split_action))
                    }
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}

@Composable
fun OrganizeScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: OrganizeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_organize)
    val minOneText = stringResource(R.string.organize_min_one)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    LaunchedEffect(Unit) {
        viewModel.consumePendingUri()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(
            title = title,
            onBack = onBack,
            actions = {
                if (state.pages.isNotEmpty()) {
                    TextButton(onClick = viewModel::reset) {
                        Text(stringResource(R.string.action_reset))
                    }
                }
            },
        ) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                state.notice?.let { ToolErrorBanner(it) }

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(state.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }

                if (state.pages.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.organize_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val renderer = viewModel.pageRenderer()
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 152.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = RougeSpacing.Xs),
                        horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                    ) {
                        itemsIndexed(state.pages, key = { _, item -> item.id }) { index, item ->
                            Surface(
                                shape = RougeRadii.Medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(RougeSpacing.Sm),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(RougeSpacing.Xs),
                                ) {
                                    ThumbnailImage(
                                        pageIndex = item.sourcePageIndex,
                                        render = { renderer?.renderPage(item.sourcePageIndex, 220) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(0.75f)
                                            .graphicsLayer { rotationZ = item.rotationDegrees.toFloat() },
                                    )
                                    Text(
                                        text = "#${index + 1} (p.${item.sourcePageIndex + 1})",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Row(horizontalArrangement = Arrangement.SpaceEvenly) {
                                        IconButton(onClick = { viewModel.moveEarlier(index) }, enabled = index > 0) {
                                            Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.action_move_up))
                                        }
                                        IconButton(onClick = { viewModel.moveLater(index) }, enabled = index < state.pages.lastIndex) {
                                            Icon(Icons.Default.ArrowForward, contentDescription = stringResource(R.string.action_move_down))
                                        }
                                        IconButton(onClick = { viewModel.rotate(index, -90) }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.RotateLeft,
                                                contentDescription = stringResource(R.string.action_rotate_left),
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.SpaceEvenly) {
                                        IconButton(onClick = { viewModel.rotate(index, 90) }) {
                                            Icon(
                                                Icons.AutoMirrored.Filled.RotateRight,
                                                contentDescription = stringResource(R.string.action_rotate_right),
                                            )
                                        }
                                        IconButton(onClick = { viewModel.duplicate(index) }) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = stringResource(R.string.action_duplicate))
                                        }
                                        IconButton(onClick = { viewModel.delete(index, minOneText) }) {
                                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_remove))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { viewModel.save(title, onResultReady) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.organize_action))
                    }
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}

@Composable
private fun ThumbnailImage(
    pageIndex: Int,
    render: suspend () -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    var bmp by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pageIndex) {
        bmp = render()
    }
    val current = bmp
    if (current != null && !current.isRecycled) {
        Image(
            bitmap = current.asImageBitmap(),
            contentDescription = "Page ${pageIndex + 1}",
            contentScale = ContentScale.Fit,
            modifier = modifier,
        )
    } else {
        Surface(modifier = modifier, color = MaterialTheme.colorScheme.surfaceVariant) {}
    }
}
