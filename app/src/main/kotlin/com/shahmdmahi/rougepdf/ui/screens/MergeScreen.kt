package com.shahmdmahi.rougepdf.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolProgressOverlay
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun MergeScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: MergeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_merge)

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        viewModel.addUris(uris)
    }

    LaunchedEffect(Unit) {
        viewModel.consumePendingUris()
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
                    Text(stringResource(R.string.action_add_pdfs))
                }

                if (state.items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.merge_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = RougeSpacing.Xs),
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                    ) {
                        itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                            Surface(
                                shape = RougeRadii.Medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = RougeSpacing.Md, vertical = RougeSpacing.Sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = pluralStringResource(R.plurals.page_count, item.pageCount, item.pageCount) +
                                                "  |  " + ByteFormatter.format(item.sizeBytes),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.moveUp(index) }, enabled = index > 0) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = stringResource(R.string.action_move_up))
                                    }
                                    IconButton(onClick = { viewModel.moveDown(index) }, enabled = index < state.items.lastIndex) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = stringResource(R.string.action_move_down))
                                    }
                                    IconButton(onClick = { viewModel.removeItem(index) }) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_remove))
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(RougeSpacing.Xs))
                Button(
                    onClick = { viewModel.merge(title, onResultReady) },
                    enabled = state.items.size >= 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.merge_action))
                }
            }
        }

        if (state.isLoading) {
            ToolProgressOverlay(progress = state.progress, onCancel = viewModel::cancel)
        }
    }
}
