package com.fraudshield.repository

data class FirebaseFraudReport(
    val phoneNumber: String = "",
    val scamCategory: String = "",
    val riskScore: Float = 0f,
    val city: String = "",
    val state: String = "",
    val timestamp: Long = 0L
)

data class FirebaseCityHeatmap(
    val city: String = "",
    val state: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val totalReports: Long = 0L,
    val categories: Map<String, Long> = emptyMap(),
    val lastUpdated: Long = 0L
)

data class FirebaseCategoryCount(
    val scamCategory: String,
    val count: Long
)

data class FirebaseCityCount(
    val city: String,
    val count: Long
)

