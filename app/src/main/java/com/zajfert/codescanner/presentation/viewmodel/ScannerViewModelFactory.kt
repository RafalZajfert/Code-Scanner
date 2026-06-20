package com.zajfert.codescanner.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.zajfert.codescanner.domain.usecase.ClassifyScannedCodeUseCase

class ScannerViewModelFactory(
    private val classifyScannedCode: ClassifyScannedCodeUseCase,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(ScannerViewModel::class.java)) {
            "Unsupported ViewModel class: ${modelClass.name}"
        }

        return ScannerViewModel(classifyScannedCode) as T
    }
}


