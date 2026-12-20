package com.shahmdmahi.rougepdf.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ui.components.FlagSecureEffect
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val InvertColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

@Composable
fun ViewerScreen(
    initialUriString: String?,
    onBack: () -> Unit,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showJumpDialog by remember { mutableStateOf(false) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) viewModel.openUri(uri.toString())
    }

    LaunchedEffect(initialUriString) {
        if (!initialUriString.isNullOrBlank()) {
            viewModel.openUri(initialUriString)
        }
    }

    LaunchedEffect(listState, state.pageCount) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx -> viewModel.updateCurrentPage(idx) }
    }

    if (state.needsPassword) {
        FlagSecureEffect()
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (zoomScale * zoomChange).coerceIn(1f, 4f)
        zoomScale = next
        panOffset = if (next > 1f) {
            Offset(
                x = (panOffset.x + panChange.x).coerceIn(-600f, 600f),
                y = (panOffset.y + panChange.y).coerceIn(-600f, 600f),
            )
        } else {
            Offset.Zero
        }
    }

    ToolScaffold(
        title = state.displayName.ifBlank { stringResource(R.string.tool_view) },
        onBack = onBack,
        actions = {
            if (state.isReady) {
                IconButton(onClick = viewModel::toggleThumbnails) {
                    Icon(Icons.Default.ViewCarousel, contentDescription = stringResource(R.string.viewer_thumbnails))
                }
                IconButton(onClick = viewModel::toggleNightMode) {
                    Icon(Icons.Default.Brightness4, contentDescription = stringResource(R.string.viewer_night_mode))
                }
            }
            IconButton(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                Icon(Icons.Default.FolderOpen, contentDescription = stringResource(R.string.action_pick_pdf))
            }
        },
    ) { modifier ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(if (state.nightMode) Color(0xFF101010) else MaterialTheme.colorScheme.background),
        ) {
            when {
                state.isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                state.missingFile -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(RougeSpacing.Xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                    ) {
                        ToolErrorBanner(stringResource(R.string.error_file_missing))
                        Button(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                            Text(stringResource(R.string.action_pick_pdf))
                        }
                    }
                }

                state.error != null -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(RougeSpacing.Xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                    ) {
                        ToolErrorBanner(pdfErrorMessage(state.error!!))
                        Button(onClick = { picker.launch(arrayOf("application/pdf")) }) {
                            Text(stringResource(R.string.action_pick_pdf))
                        }
                    }
                }

                state.needsPassword -> {
                    ViewerPasswordPrompt(
                        wrongPassword = state.wrongPassword,
                        onUnlock = viewModel::unlockAndOpen,
                        onCancel = onBack,
                    )
                }

                !state.isReady -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(RougeSpacing.Xl),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                    ) {
                        Text(stringResource(R.string.tool_view_desc), style = MaterialTheme.typography.bodyLarge)
                        Button(
                            onClick = { picker.launch(arrayOf("application/pdf")) },
                            modifier = Modifier.height(RougeSpacing.MinTouchTarget),
                        ) {
                            Text(stringResource(R.string.action_pick_pdf))
                        }
                    }
                }

                else -> {
                    val renderer = viewModel.renderer()
                    Column(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            if (zoomScale > 1.2f) {
                                                zoomScale = 1f
                                                panOffset = Offset.Zero
                                            } else {
                                                zoomScale = 2f
                                            }
                                        },
                                    )
                                }
                                .transformable(state = transformState, enabled = zoomScale > 1.01f)
                                .graphicsLayer {
                                    scaleX = zoomScale
                                    scaleY = zoomScale
                                    translationX = panOffset.x
                                    translationY = panOffset.y
                                },
                            contentPadding = PaddingValues(RougeSpacing.Sm),
                            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                        ) {
                            items(count = state.pageCount, key = { it }) { pageIdx ->
                                PdfRenderedPage(
                                    pageIndex = pageIdx,
                                    widthPx = 1080,
                                    nightMode = state.nightMode,
                                    render = { renderer?.renderPage(pageIdx, 1080) },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }

                        if (state.showThumbnails && renderer != null) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(vertical = RougeSpacing.Sm),
                                contentPadding = PaddingValues(horizontal = RougeSpacing.Md),
                                horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                            ) {
                                items(count = state.pageCount, key = { "thumb_$it" }) { idx ->
                                    val selected = idx == state.currentPageIndex
                                    Surface(
                                        modifier = Modifier
                                            .width(64.dp)
                                            .clickable {
                                                scope.launch { listState.scrollToItem(idx) }
                                            },
                                        shape = RougeRadii.Small,
                                        border = BorderStroke(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                        ),
                                    ) {
                                        PdfRenderedPage(
                                            pageIndex = idx,
                                            widthPx = 160,
                                            nightMode = state.nightMode,
                                            render = { renderer.renderPage(idx, 160) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Page counter pill tapping opens jump-to-page dialog.
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = if (state.showThumbnails) 112.dp else RougeSpacing.Lg)
                            .clickable { showJumpDialog = true },
                        shape = RougeRadii.Pill,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.viewer_page_indicator,
                                state.currentPageIndex + 1,
                                state.pageCount,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = RougeSpacing.Lg, vertical = RougeSpacing.Sm),
                        )
                    }
                }
            }
        }
    }

    if (showJumpDialog && state.pageCount > 0) {
        var input by remember { mutableStateOf("${state.currentPageIndex + 1}") }
        AlertDialog(
            onDismissRequest = { showJumpDialog = false },
            title = { Text(stringResource(R.string.viewer_jump_title)) },
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it.filter(Char::isDigit) },
                    label = { Text(stringResource(R.string.viewer_jump_hint, state.pageCount)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val page = input.toIntOrNull()?.coerceIn(1, state.pageCount) ?: 1
                        scope.launch { listState.scrollToItem(page - 1) }
                        showJumpDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showJumpDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PdfRenderedPage(
    pageIndex: Int,
    widthPx: Int,
    nightMode: Boolean,
    render: suspend () -> Bitmap?,
    modifier: Modifier = Modifier,
) {
    var bitmap by remember(pageIndex, widthPx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(pageIndex, widthPx) {
        bitmap = render()
    }
    Surface(
        modifier = modifier,
        color = if (nightMode) Color(0xFF141414) else Color.White,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        val current = bitmap
        if (current != null && !current.isRecycled) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                colorFilter = if (nightMode) InvertColorFilter else null,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.707f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun ViewerPasswordPrompt(
    wrongPassword: Boolean,
    onUnlock: (CharArray) -> Unit,
    onCancel: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(RougeSpacing.Xl),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.viewer_unlock_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        Spacer(Modifier.height(RougeSpacing.Sm))
        Text(
            text = stringResource(R.string.viewer_unlock_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(RougeSpacing.Lg))
        if (wrongPassword) {
            ToolErrorBanner(stringResource(R.string.error_wrong_password))
            Spacer(Modifier.height(RougeSpacing.Md))
        }
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text(stringResource(R.string.password_label)) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(RougeSpacing.Lg))
        Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Md)) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = {
                    val chars = password.toCharArray()
                    password = ""
                    onUnlock(chars)
                },
                enabled = password.isNotEmpty(),
            ) {
                Text(stringResource(R.string.unlock_action))
            }
        }
    }
}
