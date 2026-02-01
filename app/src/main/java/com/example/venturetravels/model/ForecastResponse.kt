package com.example.venturetravels.model

data class ForecastResponse(
    val city: City,
    val list: List<ForecastItem>
)

data class City(
    val name: String,
    val country: String?,
    val sunrise: Long?,
    val sunset: Long?
)

data class ForecastItem(
    val dt_txt: String,
    val main: WeatherMain,
    val weather: List<WeatherInfo>,
    val visibility: Int? = null,
    val rain: Rain? = null,
    val snow: Snow? = null
)

data class WeatherMain(
    val temp: Double,
    val humidity: Int,
    val temp_min: Double? = null,
    val temp_max: Double? = null
)

data class WeatherInfo(
    val description: String,
    val icon: String
)

data class Rain(val `3h`: Double? = null)
data class Snow(val `3h`: Double? = null)
