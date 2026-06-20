package com.zajfert.codescanner.presentation.components

import android.util.Log
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zajfert.codescanner.data.scanner.BarcodeAnalyzer
import java.util.concurrent.Executors

@Composable
fun ScannerCameraPreview(
    modifier: Modifier = Modifier,
    isScanning: Boolean,
    isTorchEnabled: Boolean,
    onTorchAvailabilityChanged: (Boolean) -> Unit,
    onCodeScanned: (rawValue: String, formatDisplayName: String) -> Unit,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val currentIsScanning = rememberUpdatedState(isScanning)
    val currentTorchEnabled = rememberUpdatedState(isTorchEnabled)
    val currentOnCodeScanned = rememberUpdatedState(onCodeScanned)
    val currentOnTorchAvailabilityChanged = rememberUpdatedState(onTorchAvailabilityChanged)

    DisposableEffect(lifecycleOwner, context) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val cameraExecutor = Executors.newSingleThreadExecutor()
        val analyzer = BarcodeAnalyzer(
            shouldAnalyze = { currentIsScanning.value },
            onCodeScanned = { rawValue, formatDisplayName ->
                currentOnCodeScanned.value(rawValue, formatDisplayName)
            },
        )
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder()
                .build()
                .also { it.surfaceProvider = previewView.surfaceProvider }

            val imageAnalysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { it.setAnalyzer(cameraExecutor, analyzer) }

            try {
                cameraProvider?.unbindAll()
                boundCamera = cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageAnalysis,
                )
                val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                currentOnTorchAvailabilityChanged.value(hasFlash)
                boundCamera?.cameraControl?.enableTorch(hasFlash && currentTorchEnabled.value)
            } catch (error: Exception) {
                Log.e(TAG, "Unable to bind camera use cases.", error)
                boundCamera = null
                currentOnTorchAvailabilityChanged.value(false)
            }
        }

        cameraProviderFuture.addListener(listener, mainExecutor)

        onDispose {
            analyzer.close()
            boundCamera = null
            currentOnTorchAvailabilityChanged.value(false)
            cameraProvider?.unbindAll()
            cameraExecutor.shutdown()
        }
    }

    LaunchedEffect(boundCamera, isTorchEnabled) {
        val camera = boundCamera ?: return@LaunchedEffect
        val hasFlash = camera.cameraInfo.hasFlashUnit()
        currentOnTorchAvailabilityChanged.value(hasFlash)
        camera.cameraControl.enableTorch(hasFlash && isTorchEnabled)
    }

    AndroidView(
        modifier = modifier,
        factory = { previewView },
    )
}

private const val TAG = "ScannerCameraPreview"


