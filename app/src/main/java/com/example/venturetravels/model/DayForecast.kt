package com.example.venturetravels.model

data class DayForecast(
    val dayName: String,   // Mon, Tue, ...
    val maxC: Int,
    val minC: Int,
    val iconUrl: String
)
