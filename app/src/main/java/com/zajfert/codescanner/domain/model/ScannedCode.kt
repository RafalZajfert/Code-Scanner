package com.zajfert.codescanner.domain.model

data class ScannedCode(
    val rawValue: String,
    val formatDisplayName: String,
    val contentType: ScanContentType,
    val title: String,
    val description: String,
    val fields: List<ScanField> = emptyList(),
    val actions: List<ScanAction> = emptyList(),
    val webViewUrl: String? = null,
)


