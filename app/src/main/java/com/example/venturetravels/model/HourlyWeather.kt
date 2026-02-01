package com.example.venturetravels.model


import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class HourlyWeather(
    val time: String,
    val temp: String,
    val description: String,
    val iconUrl: String
) : Parcelable
