package org.revoltecsolar.gplaystoreapk

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val state by viewModel.uiState.collectAsState()
            MaterialTheme {
                AppScreen(
                    state = state,
                    onQueryChange = viewModel::onQueryChange,
                    onSearch = viewModel::search,
                    onToggleSettings = viewModel::onToggleSettings,
                    onDownloadTemplateChange = viewModel::onDownloadTemplateChange,
                    onSaveTemplate = viewModel::saveDownloadTemplate,
                    onClearTemplate = viewModel::clearDownloadTemplate,
                    onRequestDownload = viewModel::requestDownload,
                    onConfirmDownload = viewModel::confirmDownload,
                    onDismissDownload = viewModel::dismissDownload,
                    onOpenPlayStore = ::openPlayStore
                )
            }
        }
    }

    private fun openPlayStore(app: PlayApp) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(app.playStoreUrl)))
        } catch (_: ActivityNotFoundException) {
            viewModel.showMessage(getString(R.string.no_browser))
        }
    }
}
