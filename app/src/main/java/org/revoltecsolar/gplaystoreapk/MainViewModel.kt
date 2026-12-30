package org.revoltecsolar.gplaystoreapk

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val query: String = "",
    val results: List<PlayApp> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val message: String? = null,
    val showSettings: Boolean = false,
    val downloadTemplate: String = "",
    val savedDownloadTemplate: String = "",
    val pendingDownload: PendingDownload? = null
)

data class PendingDownload(
    val app: PlayApp,
    val url: String
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val preferences = application.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val playStoreClient = PlayStoreClient()
    private val downloader = ApkDownloader(application)
    private var searchJob: Job? = null
    private val storedTemplate = preferences.getString(TEMPLATE_KEY, "").orEmpty()
    private val _uiState = MutableStateFlow(
        UiState(
            downloadTemplate = storedTemplate,
            savedDownloadTemplate = storedTemplate
        )
    )

    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun search() {
        val query = _uiState.value.query.trim()
        if (query.isBlank()) {
            showMessage(getString(R.string.query_required))
            return
        }
        if (query.length > MAX_QUERY_LENGTH) {
            showMessage(getString(R.string.query_too_long))
            return
        }

        searchJob?.cancel()
        _uiState.update {
            it.copy(
                results = emptyList(),
                isSearching = true,
                hasSearched = false,
                message = null
            )
        }
        searchJob = viewModelScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {
                    playStoreClient.search(query)
                }
                _uiState.update {
                    it.copy(
                        results = results,
                        isSearching = false,
                        hasSearched = true,
                        message = null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        results = emptyList(),
                        isSearching = false,
                        hasSearched = true,
                        message = getString(
                            R.string.search_failed,
                            error.message ?: getString(R.string.unknown_error)
                        )
                    )
                }
            }
        }
    }

    fun onToggleSettings() {
        _uiState.update { it.copy(showSettings = !it.showSettings, message = null) }
    }

    fun onDownloadTemplateChange(template: String) {
        _uiState.update { it.copy(downloadTemplate = template, message = null) }
    }

    fun saveDownloadTemplate() {
        val template = _uiState.value.downloadTemplate.trim()
        if (template.isEmpty()) {
            clearDownloadTemplate()
            return
        }

        try {
            ApkUrlTemplate(template)
            preferences.edit().putString(TEMPLATE_KEY, template).apply()
            _uiState.update {
                it.copy(
                    downloadTemplate = template,
                    savedDownloadTemplate = template,
                    message = getString(R.string.source_saved)
                )
            }
        } catch (error: IllegalArgumentException) {
            showMessage(
                getString(
                    R.string.source_invalid,
                    error.message ?: getString(R.string.unknown_error)
                )
            )
        }
    }

    fun clearDownloadTemplate() {
        preferences.edit().remove(TEMPLATE_KEY).apply()
        _uiState.update {
            it.copy(
                downloadTemplate = "",
                savedDownloadTemplate = "",
                pendingDownload = null,
                message = getString(R.string.source_removed)
            )
        }
    }

    fun requestDownload(app: PlayApp) {
        val template = _uiState.value.savedDownloadTemplate
        if (template.isBlank()) {
            _uiState.update {
                it.copy(
                    showSettings = true,
                    message = getString(R.string.source_required)
                )
            }
            return
        }

        try {
            val url = ApkUrlTemplate(template).expand(app)
            _uiState.update { it.copy(pendingDownload = PendingDownload(app, url), message = null) }
        } catch (error: IllegalArgumentException) {
            showMessage(
                getString(
                    R.string.source_invalid,
                    error.message ?: getString(R.string.unknown_error)
                )
            )
        }
    }

    fun confirmDownload() {
        val pending = _uiState.value.pendingDownload ?: return
        try {
            downloader.enqueue(pending.app, pending.url)
            _uiState.update {
                it.copy(
                    pendingDownload = null,
                    message = getString(R.string.download_started)
                )
            }
        } catch (error: Exception) {
            _uiState.update {
                it.copy(
                    pendingDownload = null,
                    message = getString(
                        R.string.download_failed,
                        error.message ?: getString(R.string.unknown_error)
                    )
                )
            }
        }
    }

    fun dismissDownload() {
        _uiState.update { it.copy(pendingDownload = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }

    private fun getString(resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    companion object {
        private const val PREFERENCES_NAME = "download_settings"
        private const val TEMPLATE_KEY = "https_url_template"
        private const val MAX_QUERY_LENGTH = 100
    }
}
