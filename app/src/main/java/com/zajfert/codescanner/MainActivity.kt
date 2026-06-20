package com.zajfert.codescanner

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zajfert.codescanner.data.repository.ScanContentClassifierRepositoryImpl
import com.zajfert.codescanner.domain.usecase.ClassifyScannedCodeUseCase
import com.zajfert.codescanner.presentation.CodeScannerApp
import com.zajfert.codescanner.presentation.viewmodel.ScannerViewModel
import com.zajfert.codescanner.presentation.viewmodel.ScannerViewModelFactory
import com.zajfert.codescanner.ui.theme.CodeScannerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ScannerViewModel by viewModels {
        ScannerViewModelFactory(
            classifyScannedCode = ClassifyScannedCodeUseCase(
                repository = ScanContentClassifierRepositoryImpl(),
            ),
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CodeScannerTheme {
                CodeScannerApp(viewModel = viewModel)
            }
        }
    }
}

