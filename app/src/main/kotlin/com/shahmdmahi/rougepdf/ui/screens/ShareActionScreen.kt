package com.shahmdmahi.rougepdf.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.navigation.RougeRoute
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun ShareActionScreen(
    sharedUriString: String,
    onSelectAction: (RougeRoute) -> Unit,
    onBack: () -> Unit,
) {
    ToolScaffold(title = stringResource(R.string.app_name), onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(RougeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
        ) {
            Text(
                text = stringResource(R.string.share_choose_action),
                style = MaterialTheme.typography.titleLarge,
            )
            Button(
                onClick = { onSelectAction(RougeRoute.Viewer(sharedUriString)) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_view))
            }
            OutlinedButton(
                onClick = { onSelectAction(RougeRoute.Compress) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_compress))
            }
            OutlinedButton(
                onClick = { onSelectAction(RougeRoute.Split) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_split))
            }
            OutlinedButton(
                onClick = { onSelectAction(RougeRoute.Organize) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_organize))
            }
            OutlinedButton(
                onClick = { onSelectAction(RougeRoute.Protect) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_protect))
            }
            OutlinedButton(
                onClick = { onSelectAction(RougeRoute.Unlock) },
                modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.tool_unlock))
            }
        }
    }
}
