package com.example.venturetravels.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class WeatherDay(
    val day: String,
    val hourly: List<HourlyWeather>
) : Parcelable
