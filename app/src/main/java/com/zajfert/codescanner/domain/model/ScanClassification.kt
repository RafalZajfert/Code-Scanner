package com.zajfert.codescanner.domain.model

data class ScanClassification(
    val type: ScanContentType,
    val title: String,
    val description: String,
    val fields: List<ScanField> = emptyList(),
    val actions: List<ScanAction> = emptyList(),
    val webViewUrl: String? = null,
)


