package org.revoltecsolar.gplaystoreapk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
    state: UiState,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleSettings: () -> Unit,
    onDownloadTemplateChange: (String) -> Unit,
    onSaveTemplate: () -> Unit,
    onClearTemplate: () -> Unit,
    onRequestDownload: (PlayApp) -> Unit,
    onConfirmDownload: () -> Unit,
    onDismissDownload: () -> Unit,
    onOpenPlayStore: (PlayApp) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                actions = {
                    TextButton(onClick = onToggleSettings) {
                        Text(text = stringResource(R.string.settings_action))
                    }
                }
            )
        }
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .padding(contentPadding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text(text = stringResource(R.string.search_label)) },
                singleLine = true
            )
            Button(
                onClick = onSearch,
                enabled = !state.isSearching,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                if (state.isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(text = stringResource(R.string.search_action))
                }
            }

            if (state.showSettings) {
                SourceSettings(
                    template = state.downloadTemplate,
                    hasSavedTemplate = state.savedDownloadTemplate.isNotBlank(),
                    onTemplateChange = onDownloadTemplateChange,
                    onSave = onSaveTemplate,
                    onClear = onClearTemplate
                )
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(top = 8.dp),
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (state.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.hasSearched && state.results.isEmpty() && !state.isSearching) {
                    item {
                        Text(text = stringResource(R.string.empty_search_hint))
                    }
                }
                if (state.hasSearched && state.results.isEmpty() && !state.isSearching) {
                    item {
                        Text(text = stringResource(R.string.no_results))
                    }
                }
                items(items = state.results, key = { it.packageName }) { app ->
                    AppCard(
                        app = app,
                        onOpenPlayStore = onOpenPlayStore,
                        onRequestDownload = onRequestDownload
                    )
                }
            }
        }
    }

    state.pendingDownload?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissDownload,
            title = { Text(text = stringResource(R.string.download_dialog_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.download_dialog_text,
                        pending.app.name,
                        pending.url
                    )
                )
            },
            confirmButton = {
                Button(onClick = onConfirmDownload) {
                    Text(text = stringResource(R.string.confirm_download))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDownload) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun SourceSettings(
    template: String,
    hasSavedTemplate: Boolean,
    onTemplateChange: (String) -> Unit,
    onSave: () -> Unit,
    onClear: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.source_settings_title),
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = template,
                onValueChange = onTemplateChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                label = { Text(text = stringResource(R.string.template_label)) },
                minLines = 2,
                maxLines = 4
            )
            Text(
                text = stringResource(R.string.template_hint),
                modifier = Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onSave,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.save_source))
                }
                OutlinedButton(
                    onClick = onClear,
                    enabled = template.isNotBlank() || hasSavedTemplate,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.clear_source))
                }
            }
        }
    }
}

@Composable
private fun AppCard(
    app: PlayApp,
    onOpenPlayStore: (PlayApp) -> Unit,
    onRequestDownload: (PlayApp) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = app.iconUrl,
                    contentDescription = stringResource(R.string.app_icon_description, app.name),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    app.developer?.let { developer ->
                        Text(
                            text = developer,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onOpenPlayStore(app) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.play_store_action))
                }
                Button(
                    onClick = { onRequestDownload(app) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(text = stringResource(R.string.download_action))
                }
            }
        }
    }
}
