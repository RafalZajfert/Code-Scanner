package com.zajfert.codescanner.domain.usecase

import com.zajfert.codescanner.domain.model.ScannedCode
import com.zajfert.codescanner.domain.repository.ScanContentClassifierRepository

class ClassifyScannedCodeUseCase(
    private val repository: ScanContentClassifierRepository,
) {
    operator fun invoke(rawValue: String, formatDisplayName: String): ScannedCode {
        val sanitizedValue = rawValue.trim()
        val classification = repository.classify(sanitizedValue)

        return ScannedCode(
            rawValue = sanitizedValue,
            formatDisplayName = formatDisplayName,
            contentType = classification.type,
            title = classification.title,
            description = classification.description,
            fields = classification.fields,
            actions = classification.actions,
            webViewUrl = classification.webViewUrl,
        )
    }
}


