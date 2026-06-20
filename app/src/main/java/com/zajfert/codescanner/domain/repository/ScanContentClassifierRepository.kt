package com.zajfert.codescanner.domain.repository

import com.zajfert.codescanner.domain.model.ScanClassification

interface ScanContentClassifierRepository {
    fun classify(rawValue: String): ScanClassification
}


