package com.example.venturetravels.repo

data class UiPlace(
    val id: String,
    val title: String,
    val description: String? = null,
    val address: String? = null,
    val rating: Double? = null,
    val reviewCount: Int? = null,
    val lat: Double? = null,
    val lng: Double? = null,
    val photoUrl: String? = null,
    val photo2: String? = null,
    val photo3: String? = null,
    val phone: String? = null,
    val hours: String? = null
)
