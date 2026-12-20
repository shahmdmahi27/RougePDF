package com.shahmdmahi.rougepdf.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Library
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val libraries = remember(context) {
        val rawId = context.resources.getIdentifier("aboutlibraries", "raw", context.packageName)
        if (rawId == 0) {
            emptyList()
        } else {
            runCatching {
                val json = context.resources.openRawResource(rawId).bufferedReader().use { it.readText() }
                Libs.Builder().withJson(json).build().libraries.sortedBy { it.name.lowercase() }
            }.getOrDefault(emptyList())
        }
    }
    var selected by remember { mutableStateOf<Library?>(null) }

    ToolScaffold(title = stringResource(R.string.settings_licenses), onBack = onBack) { modifier ->
        if (libraries.isEmpty()) {
            Text(
                text = stringResource(R.string.licenses_empty),
                modifier = modifier.padding(RougeSpacing.Lg),
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
            ) {
                items(libraries, key = { it.uniqueId }) { lib ->
                    val licenseLabel = lib.licenses.joinToString(", ") { it.name }.ifBlank { "License" }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = lib },
                        shape = RougeRadii.Medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(RougeSpacing.Md)) {
                            Text(
                                text = "${lib.name} ${lib.artifactVersion.orEmpty()}".trim(),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = licenseLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    selected?.let { lib ->
        val body = lib.licenses.joinToString("\n\n") { lic ->
            buildString {
                appendLine(lic.name)
                lic.url?.let { appendLine(it) }
                lic.licenseContent?.takeIf { it.isNotBlank() }?.let { appendLine(it.take(1600)) }
            }
        }
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(lib.name) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(body.ifBlank { lib.website.orEmpty() }, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { selected = null }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    ToolScaffold(title = stringResource(R.string.settings_privacy_policy), onBack = onBack) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(RougeSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
        ) {
            Text(
                text = stringResource(R.string.privacy_policy_local_title),
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = stringResource(R.string.privacy_policy_local_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
