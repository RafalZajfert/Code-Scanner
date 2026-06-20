package com.zajfert.codescanner.presentation.model

import com.zajfert.codescanner.domain.model.ScannedCode

data class ScannerUiState(
    val hasCameraPermission: Boolean? = null,
    val hasRequestedCameraPermission: Boolean = false,
    val isTorchAvailable: Boolean = false,
    val isTorchEnabled: Boolean = false,
    val isScanning: Boolean = true,
    val lastScannedCode: ScannedCode? = null,
    val destination: ScannerDestination = ScannerDestination.HOME,
)


