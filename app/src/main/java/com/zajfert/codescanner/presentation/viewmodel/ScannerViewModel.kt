package com.zajfert.codescanner.presentation.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.zajfert.codescanner.domain.usecase.ClassifyScannedCodeUseCase
import com.zajfert.codescanner.presentation.model.ScannerDestination
import com.zajfert.codescanner.presentation.model.ScannerUiState

class ScannerViewModel(
    private val classifyScannedCode: ClassifyScannedCodeUseCase,
) : ViewModel() {

    var uiState by mutableStateOf(ScannerUiState())
        private set

    fun onPermissionRequestLaunched() {
        uiState = uiState.copy(hasRequestedCameraPermission = true)
    }

    fun onCameraPermissionChanged(isGranted: Boolean) {
        uiState = uiState.copy(
            hasCameraPermission = isGranted,
            isTorchEnabled = if (isGranted) uiState.isTorchEnabled else false,
        )
    }

    fun onTorchAvailabilityChanged(isAvailable: Boolean) {
        uiState = uiState.copy(
            isTorchAvailable = isAvailable,
            isTorchEnabled = if (isAvailable) uiState.isTorchEnabled else false,
        )
    }

    fun onTorchToggle() {
        if (uiState.hasCameraPermission != true || !uiState.isTorchAvailable) return
        uiState = uiState.copy(isTorchEnabled = !uiState.isTorchEnabled)
    }

    fun onCodeScanned(rawValue: String, formatDisplayName: String) {
        if (!uiState.isScanning || rawValue.isBlank()) return

        uiState = uiState.copy(
            isTorchEnabled = false,
            isScanning = false,
            lastScannedCode = classifyScannedCode(rawValue, formatDisplayName),
            destination = ScannerDestination.DETAILS,
        )
    }

    fun onResumeScanning() {
        uiState = uiState.copy(
            isTorchEnabled = false,
            isScanning = true,
            lastScannedCode = null,
            destination = ScannerDestination.HOME,
        )
    }

    fun onBackFromDetails() {
        onResumeScanning()
    }

    fun onOpenWebView() {
        if (uiState.lastScannedCode?.webViewUrl == null) return
        uiState = uiState.copy(destination = ScannerDestination.WEB_VIEW)
    }

    fun onCloseWebView() {
        uiState = uiState.copy(destination = ScannerDestination.DETAILS)
    }
}


