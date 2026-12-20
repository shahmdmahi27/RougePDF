package com.shahmdmahi.rougepdf.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.engine.CompressionPreset
import com.shahmdmahi.rougepdf.engine.ExportImageFormat
import com.shahmdmahi.rougepdf.engine.ImageFitMode
import com.shahmdmahi.rougepdf.engine.MarginPreset
import com.shahmdmahi.rougepdf.engine.PageOrientation
import com.shahmdmahi.rougepdf.engine.PageSizePreset
import com.shahmdmahi.rougepdf.ui.components.FlagSecureEffect
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolProgressOverlay
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun ImageToPdfScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ImageToPdfViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_image_to_pdf)
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        viewModel.addImages(uris)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }

                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.action_add_images))
                }

                if (state.images.isNotEmpty()) {
                    Text(
                        text = pluralStringResource(R.plurals.image_count, state.images.size, state.images.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    state.images.forEachIndexed { index, item ->
                        Surface(
                            shape = RougeRadii.Medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RougeSpacing.Md, vertical = RougeSpacing.Xs),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${index + 1}. ${item.displayName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { viewModel.moveUp(index) }, enabled = index > 0) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.action_move_up))
                                }
                                IconButton(onClick = { viewModel.moveDown(index) }, enabled = index < state.images.lastIndex) {
                                    Icon(Icons.Default.ArrowDownward, contentDescription = stringResource(R.string.action_move_down))
                                }
                                IconButton(onClick = { viewModel.remove(index) }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
                                }
                            }
                        }
                    }
                }

                Text(stringResource(R.string.page_size_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.pageSize == PageSizePreset.A4, { viewModel.setPageSize(PageSizePreset.A4) }, { Text(stringResource(R.string.page_size_a4)) })
                    FilterChip(state.pageSize == PageSizePreset.LETTER, { viewModel.setPageSize(PageSizePreset.LETTER) }, { Text(stringResource(R.string.page_size_letter)) })
                    FilterChip(state.pageSize == PageSizePreset.FIT_IMAGE, { viewModel.setPageSize(PageSizePreset.FIT_IMAGE) }, { Text(stringResource(R.string.page_size_fit_image)) })
                }

                Text(stringResource(R.string.margin_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.margin == MarginPreset.NONE, { viewModel.setMargin(MarginPreset.NONE) }, { Text(stringResource(R.string.margin_none)) })
                    FilterChip(state.margin == MarginPreset.SMALL, { viewModel.setMargin(MarginPreset.SMALL) }, { Text(stringResource(R.string.margin_small)) })
                    FilterChip(state.margin == MarginPreset.MEDIUM, { viewModel.setMargin(MarginPreset.MEDIUM) }, { Text(stringResource(R.string.margin_medium)) })
                }

                Text(stringResource(R.string.orientation_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.orientation == PageOrientation.AUTO, { viewModel.setOrientation(PageOrientation.AUTO) }, { Text(stringResource(R.string.orientation_auto)) })
                    FilterChip(state.orientation == PageOrientation.PORTRAIT, { viewModel.setOrientation(PageOrientation.PORTRAIT) }, { Text(stringResource(R.string.orientation_portrait)) })
                    FilterChip(state.orientation == PageOrientation.LANDSCAPE, { viewModel.setOrientation(PageOrientation.LANDSCAPE) }, { Text(stringResource(R.string.orientation_landscape)) })
                }

                Text(stringResource(R.string.fit_mode_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.fitMode == ImageFitMode.FIT, { viewModel.setFitMode(ImageFitMode.FIT) }, { Text(stringResource(R.string.fit_mode_fit)) })
                    FilterChip(state.fitMode == ImageFitMode.FILL, { viewModel.setFitMode(ImageFitMode.FILL) }, { Text(stringResource(R.string.fit_mode_fill)) })
                    FilterChip(state.fitMode == ImageFitMode.CENTER, { viewModel.setFitMode(ImageFitMode.CENTER) }, { Text(stringResource(R.string.fit_mode_center)) })
                }

                Button(
                    onClick = { viewModel.createPdf(title, onResultReady) },
                    enabled = state.images.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.convert_action))
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}

@Composable
fun PdfToImagesScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: PdfToImagesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_pdf_to_images)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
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
                    Text(pluralStringResource(R.plurals.page_count, state.pageCount, state.pageCount), style = MaterialTheme.typography.bodySmall)
                }

                Text(stringResource(R.string.export_format_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.format == ExportImageFormat.PNG, { viewModel.setFormat(ExportImageFormat.PNG) }, { Text("PNG") })
                    FilterChip(state.format == ExportImageFormat.JPEG, { viewModel.setFormat(ExportImageFormat.JPEG) }, { Text("JPG") })
                }

                if (state.format == ExportImageFormat.JPEG) {
                    Text(stringResource(R.string.jpeg_quality_label, state.jpegQuality), style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = state.jpegQuality.toFloat(),
                        onValueChange = { viewModel.setQuality(it.toInt()) },
                        valueRange = 50f..100f,
                    )
                }

                OutlinedTextField(
                    value = state.pageExpression,
                    onValueChange = viewModel::setPageExpression,
                    label = { Text(stringResource(R.string.page_selection_optional)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = { viewModel.export(title, onResultReady) },
                    enabled = state.pageCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.export_images_action))
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}

@Composable
fun CompressScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: CompressViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_compress)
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
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.compress_honest_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
                        text = pluralStringResource(R.plurals.page_count, state.pageCount, state.pageCount) +
                            "  |  " + ByteFormatter.format(state.sizeBytes),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(state.preset == CompressionPreset.LIGHT, { viewModel.setPreset(CompressionPreset.LIGHT) }, { Text(stringResource(R.string.compress_preset_light)) })
                    FilterChip(state.preset == CompressionPreset.BALANCED, { viewModel.setPreset(CompressionPreset.BALANCED) }, { Text(stringResource(R.string.compress_preset_balanced)) })
                    FilterChip(state.preset == CompressionPreset.STRONG, { viewModel.setPreset(CompressionPreset.STRONG) }, { Text(stringResource(R.string.compress_preset_strong)) })
                }

                Button(
                    onClick = { viewModel.compress(title, onResultReady) },
                    enabled = state.pageCount > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.compress_action))
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}

@Composable
fun ProtectScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ProtectUnlockViewModel = hiltViewModel(),
) {
    FlagSecureEffect()
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_protect)
    val mismatchText = stringResource(R.string.password_mismatch)
    var userPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var ownerPassword by remember { mutableStateOf("") }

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
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.protect_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                state.validationMessage?.let { ToolErrorBanner(it) }

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(state.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }

                OutlinedTextField(
                    value = userPassword,
                    onValueChange = { userPassword = it },
                    label = { Text(stringResource(R.string.password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text(stringResource(R.string.password_confirm_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = ownerPassword,
                    onValueChange = { ownerPassword = it },
                    label = { Text(stringResource(R.string.password_owner_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.protect_allow_print))
                    Switch(checked = state.allowPrinting, onCheckedChange = viewModel::setAllowPrinting)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(stringResource(R.string.protect_allow_copy))
                    Switch(checked = state.allowCopyContent, onCheckedChange = viewModel::setAllowCopy)
                }

                Button(
                    onClick = {
                        val u = userPassword.toCharArray()
                        val c = confirmPassword.toCharArray()
                        val o = ownerPassword.toCharArray()
                        userPassword = ""
                        confirmPassword = ""
                        ownerPassword = ""
                        viewModel.protect(title, u, c, o, mismatchText, onResultReady)
                    },
                    enabled = state.displayName.isNotBlank() && userPassword.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.protect_action))
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = null, onCancel = viewModel::cancel)
        }
    }
}

@Composable
fun UnlockScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ProtectUnlockViewModel = hiltViewModel(),
) {
    FlagSecureEffect()
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_unlock)
    var password by remember { mutableStateOf("") }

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
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.unlock_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(state.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(
                    onClick = {
                        val pwd = password.toCharArray()
                        password = ""
                        viewModel.unlock(title, pwd, onResultReady)
                    },
                    enabled = state.displayName.isNotBlank() && password.isNotEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.unlock_action))
                }
            }
        }
        if (state.isLoading) {
            ToolProgressOverlay(progress = null, onCancel = viewModel::cancel)
        }
    }
}
