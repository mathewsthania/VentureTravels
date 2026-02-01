package com.example.venturetravels.model

data class RatesResponse(
    val disclaimer: String,
    val license: String,
    val timestamp: Long,
    val base: String,
    val rates: Map<String, Double>
)

data class ConvertResponse(
    val success: Boolean,
    val result: Double? = null,
    val error: String? = null
)
