package com.example.jsync.presentation.model

import com.example.jsync.domain.model.ModelDownloadState
import com.example.jsync.domain.model.ModelRepository
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class ModelDownloaderViewModelTest {

    private lateinit var downloadStateFlow: MutableStateFlow<ModelDownloadState>
    private lateinit var modelRepository: ModelRepository
    private lateinit var viewModel: ModelDownloaderViewModel

    @Before
    fun setUp() {
        downloadStateFlow = MutableStateFlow(ModelDownloadState.Idle)
        modelRepository = mockk(relaxed = true)
        every { modelRepository.downloadState } returns downloadStateFlow

        viewModel = ModelDownloaderViewModel(modelRepository)
    }

    @Test
    fun init_refreshesDownloadStatus() {
        verify(exactly = 1) { modelRepository.refreshDownloadStatus() }
        assertEquals(ModelDownloadState.Idle, viewModel.uiState.value)
    }

    @Test
    fun startDownload_delegatesToRepositoryForegroundService() {
        viewModel.startDownload()
        verify(exactly = 1) { modelRepository.startDownload() }
    }

    @Test
    fun cancelDownload_delegatesToRepositoryForegroundService() {
        viewModel.cancelDownload()
        verify(exactly = 1) { modelRepository.cancelDownload() }
    }

    @Test
    fun retryDownload_restartsDownloadViaRepository() {
        viewModel.retryDownload()
        verify(exactly = 1) { modelRepository.startDownload() }
    }

    @Test
    fun uiState_reflectsProgressSuccessAndCancellationFromRepository() {
        val downloading = ModelDownloadState.Downloading(
            downloadedBytes = 512L,
            totalBytes = 1024L,
            progress = 0.5f
        )
        downloadStateFlow.value = downloading
        assertEquals(downloading, viewModel.uiState.value)

        downloadStateFlow.value = ModelDownloadState.Idle
        assertEquals(ModelDownloadState.Idle, viewModel.uiState.value)

        downloadStateFlow.value = ModelDownloadState.Success
        assertEquals(ModelDownloadState.Success, viewModel.uiState.value)
    }
}
