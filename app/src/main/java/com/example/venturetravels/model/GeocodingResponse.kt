package com.example.venturetravels.model

import android.content.Context

data class GeocodingResponse(
    val features: List<Feature>
)

data class Feature(
    val text: String,
    val place_name: String,
    val center: List<Double>,
    val context: List<FeatureContext>? = null
)

data class FeatureContext(
    val id: String,
    val text: String,
    val short_code: String? = null
)
