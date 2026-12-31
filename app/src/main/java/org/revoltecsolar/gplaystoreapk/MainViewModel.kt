package org.revoltecsolar.gplaystoreapk

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aurora.gplayapi.PlayException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UiState(
    val query: String = "",
    val results: List<PlayApp> = emptyList(),
    val isSearching: Boolean = false,
    val hasSearched: Boolean = false,
    val message: String? = null,
    val isResolvingDownload: Boolean = false,
    val pendingDownload: PendingDownload? = null,
    val downloadProgress: DownloadProgress? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AuroraPlayRepository(application)
    private var searchJob: Job? = null
    private var downloadJob: Job? = null
    private val _uiState = MutableStateFlow(UiState())

    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
    }

    fun search() {
        if (downloadJob?.isActive == true) return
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
                val results = repository.search(query)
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
                        message = errorMessage(error, R.string.search_failed_generic)
                    )
                }
            }
        }
    }

    fun requestDownload(app: PlayApp) {
        if (downloadJob?.isActive == true) return
        _uiState.update { it.copy(isResolvingDownload = true, message = null) }
        downloadJob = viewModelScope.launch {
            try {
                val pending = repository.resolveDownload(app.packageName)
                _uiState.update {
                    it.copy(
                        isResolvingDownload = false,
                        pendingDownload = pending,
                        message = null
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        isResolvingDownload = false,
                        message = errorMessage(error, R.string.download_resolution_failed)
                    )
                }
            }
        }
    }

    fun confirmDownload() {
        val pending = _uiState.value.pendingDownload ?: return
        if (downloadJob?.isActive == true) return
        val initialProgress = DownloadProgress(
            fileName = pending.files.first().name,
            fileIndex = 1,
            fileCount = pending.files.size,
            bytesDownloaded = 0L,
            totalBytes = pending.totalBytes
        )
        _uiState.update {
            it.copy(
                pendingDownload = null,
                downloadProgress = initialProgress,
                message = null
            )
        }
        downloadJob = viewModelScope.launch {
            try {
                val count = repository.download(pending) { progress ->
                    _uiState.update { current ->
                        if (current.downloadProgress == null) {
                            current
                        } else {
                            current.copy(downloadProgress = progress)
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        downloadProgress = null,
                        message = getQuantityString(
                            R.plurals.download_completed,
                            count,
                            count,
                            pending.app.packageName
                        )
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update {
                    it.copy(
                        downloadProgress = null,
                        message = errorMessage(error, R.string.download_failed_generic)
                    )
                }
            }
        }
    }

    fun dismissDownload() {
        _uiState.update { it.copy(pendingDownload = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(message = message) }
    }

    override fun onCleared() {
        searchJob?.cancel()
        downloadJob?.cancel()
        repository.close()
        super.onCleared()
    }

    private fun errorMessage(error: Exception, fallbackRes: Int): String = when (error) {
        is DownloadException -> error.message ?: getString(fallbackRes)
        is PlayException.AppNotPurchased -> getString(R.string.error_app_not_free)
        is PlayException.AppNotSupported -> getString(R.string.error_app_incompatible)
        is PlayException.RateLimited -> getString(R.string.error_rate_limited)
        is PlayException.Unauthorized,
        is PlayException.RequiresAccount -> getString(R.string.error_authorization)
        is SecurityException -> getString(R.string.error_storage)
        is IOException -> getString(R.string.error_network)
        else -> getString(fallbackRes)
    }

    private fun getString(resId: Int, vararg args: Any): String =
        getApplication<Application>().getString(resId, *args)

    private fun getQuantityString(resId: Int, quantity: Int, vararg args: Any): String =
        getApplication<Application>().resources.getQuantityString(resId, quantity, *args)

    companion object {
        private const val MAX_QUERY_LENGTH = 100
    }
}
