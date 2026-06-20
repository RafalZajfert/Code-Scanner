package com.zajfert.codescanner.data.scanner

import android.os.SystemClock
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

class BarcodeAnalyzer(
    private val shouldAnalyze: () -> Boolean,
    private val onCodeScanned: (rawValue: String, formatDisplayName: String) -> Unit,
) : ImageAnalysis.Analyzer {

    private val scanner = BarcodeScanning.getClient(scannerOptions)
    private var isProcessingFrame = false
    private var lastReportedValue: String? = null
    private var lastReportedAtMillis: Long = 0L

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !shouldAnalyze() || isProcessingFrame) {
            imageProxy.close()
            return
        }

        isProcessingFrame = true
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                val barcode = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@addOnSuccessListener
                val rawValue = barcode.rawValue?.trim().orEmpty()
                val now = SystemClock.elapsedRealtime()
                val isFreshResult = rawValue != lastReportedValue || now - lastReportedAtMillis > reportCooldownMillis

                if (rawValue.isNotBlank() && isFreshResult) {
                    lastReportedValue = rawValue
                    lastReportedAtMillis = now
                    onCodeScanned(rawValue, barcode.format.asDisplayName())
                }
            }
            .addOnCompleteListener {
                isProcessingFrame = false
                imageProxy.close()
            }
    }

    fun close() {
        scanner.close()
    }

    private companion object {
        const val reportCooldownMillis = 1_200L
        val scannerOptions: BarcodeScannerOptions = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
    }
}

private fun Int.asDisplayName(): String = when (this) {
    Barcode.FORMAT_AZTEC -> "Aztec"
    Barcode.FORMAT_CODABAR -> "Codabar"
    Barcode.FORMAT_CODE_39 -> "Code 39"
    Barcode.FORMAT_CODE_93 -> "Code 93"
    Barcode.FORMAT_CODE_128 -> "Code 128"
    Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
    Barcode.FORMAT_EAN_8 -> "EAN-8"
    Barcode.FORMAT_EAN_13 -> "EAN-13"
    Barcode.FORMAT_ITF -> "ITF"
    Barcode.FORMAT_PDF417 -> "PDF417"
    Barcode.FORMAT_QR_CODE -> "QR Code"
    Barcode.FORMAT_UPC_A -> "UPC-A"
    Barcode.FORMAT_UPC_E -> "UPC-E"
    else -> "Unknown"
}


