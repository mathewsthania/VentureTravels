package com.example.venturetravels.api

import com.example.venturetravels.model.ForecastResponse
import com.example.venturetravels.model.WeatherResponse
import retrofit2.Call
import retrofit2.http.GET
import retrofit2.http.Query

interface WeatherApiService {

    // Get current weather by city name
    @GET("weather")
    fun getCurrentWeather(
        @Query("q") city: String,
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String = "34ceae677eb1b75e244d6edf5f693b5f"
    ): Call<WeatherResponse>

    // 5-day / 3-hour forecast
    @GET("forecast")
    fun getFiveDayForecast(
        @Query("q") city: String,
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String = "34ceae677eb1b75e244d6edf5f693b5f"
    ): Call<ForecastResponse>

}
