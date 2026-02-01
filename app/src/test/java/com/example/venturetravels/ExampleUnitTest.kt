package com.example.venturetravels

import com.example.venturetravels.model.City
import com.example.venturetravels.model.ConvertResponse
import com.example.venturetravels.model.DayForecast
import com.example.venturetravels.model.DayPlan
import com.example.venturetravels.model.ForecastItem
import com.example.venturetravels.model.ForecastResponse
import com.example.venturetravels.model.ItineraryItem
import com.example.venturetravels.model.RatesResponse
import com.example.venturetravels.model.Rain
import com.example.venturetravels.model.Snow
import com.example.venturetravels.model.WeatherInfo
import com.example.venturetravels.model.WeatherMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Core domain tests for VentureTravels.
 *
 * These tests cover:
 * - Itinerary planning (DayPlan + ItineraryItem)
 * - Weather forecast summarising (ForecastResponse -> daily highs/lows)
 * - Currency conversion result calculation (ConvertResponse)
 *
 * They run on the JVM (no Android device/emulator needed) and are
 * designed to reflect real app behaviour.
 */
class ExampleUnitTest {

    // -------- Itinerary / Trip planning --------

    @Test
    fun `day plan keeps itinerary items in added order`() {
        val plan = DayPlan(dayNumber = 1, date = "2025-11-15")

        plan.items.add(ItineraryItem(time = "08:00", description = "Check in at hotel"))
        plan.items.add(ItineraryItem(time = "10:00", description = "City walking tour"))
        plan.items.add(ItineraryItem(time = "13:00", description = "Lunch at local café"))

        assertEquals(3, plan.items.size)
        assertEquals("Check in at hotel", plan.items[0].description)
        assertEquals("City walking tour", plan.items[1].description)
        assertEquals("Lunch at local café", plan.items[2].description)
    }

    // -------- Weather forecast summarising --------

    /**
     * Small helper that mimics how the app would summarise a multi-day
     * forecast into per-day max/min values.
     */
    private fun toDailyForecasts(response: ForecastResponse): List<DayForecast> {
        // Group by the date prefix of dt_txt ("YYYY-MM-DD HH:MM:SS" → "YYYY-MM-DD")
        val grouped = response.list.groupBy { it.dt_txt.substring(0, 10) }

        return grouped.map { (date, itemsForDay) ->
            val temps = itemsForDay.map { it.main.temp }
            val maxC = temps.maxOrNull()?.toInt() ?: 0
            val minC = temps.minOrNull()?.toInt() ?: 0

            DayForecast(
                dayName = date,
                maxC = maxC,
                minC = minC,
                iconUrl = itemsForDay.first().weather.first().icon
            )
        }.sortedBy { it.dayName }
    }

    @Test
    fun `forecast response is summarised per day with correct max and min`() {
        val response = ForecastResponse(
            city = City(name = "Test City", country = "TC", sunrise = null, sunset = null),
            list = listOf(
                ForecastItem(
                    dt_txt = "2025-11-15 09:00:00",
                    main = WeatherMain(temp = 20.5, humidity = 60),
                    weather = listOf(WeatherInfo(description = "Sunny", icon = "01d")),
                    visibility = 10_000,
                    rain = Rain(`3h` = null),
                    snow = Snow(`3h` = null)
                ),
                ForecastItem(
                    dt_txt = "2025-11-15 15:00:00",
                    main = WeatherMain(temp = 26.0, humidity = 45),
                    weather = listOf(WeatherInfo(description = "Sunny", icon = "01d")),
                    visibility = 10_000,
                    rain = null,
                    snow = null
                ),
                ForecastItem(
                    dt_txt = "2025-11-16 09:00:00",
                    main = WeatherMain(temp = 18.0, humidity = 70),
                    weather = listOf(WeatherInfo(description = "Cloudy", icon = "02d")),
                    visibility = 9_000,
                    rain = null,
                    snow = null
                )
            )
        )

        val daily = toDailyForecasts(response)

        assertEquals(2, daily.size)

        val day1 = daily[0]
        assertEquals("2025-11-15", day1.dayName)
        assertEquals(26, day1.maxC)
        assertEquals(20, day1.minC)

        val day2 = daily[1]
        assertEquals("2025-11-16", day2.dayName)
        assertEquals(18, day2.maxC)
        assertEquals(18, day2.minC)
    }

    // -------- Currency conversion core logic --------

    /**
     * Simple pure function that models how currency conversion works:
     * convert an amount from a base currency into a target currency using
     * the rate from a RatesResponse.
     */
    private fun convertAmount(
        amount: Double,
        fromCurrency: String,
        toCurrency: String,
        rates: RatesResponse
    ): ConvertResponse {
        val fromRate = if (fromCurrency == rates.base) 1.0 else rates.rates[fromCurrency]
        val toRate = if (toCurrency == rates.base) 1.0 else rates.rates[toCurrency]

        if (fromRate == null || toRate == null) {
            return ConvertResponse(
                success = false,
                result = null,
                error = "Missing rate for $fromCurrency or $toCurrency"
            )
        }

        val baseAmount = amount / fromRate
        val result = baseAmount * toRate

        return ConvertResponse(
            success = true,
            result = result,
            error = null
        )
    }

    @Test
    fun `currency conversion from ZAR to EUR is calculated correctly`() {
        val rates = RatesResponse(
            disclaimer = "Test only",
            license = "Test",
            timestamp = 0L,
            base = "USD",
            rates = mapOf(
                "USD" to 1.0,
                "ZAR" to 18.0,   // 1 USD = 18 ZAR
                "EUR" to 0.9    // 1 USD = 0.9 EUR
            )
        )

        // 180 ZAR → ? EUR
        // 180 ZAR → 10 USD (180 / 18) → 9 EUR (10 * 0.9)
        val response = convertAmount(
            amount = 180.0,
            fromCurrency = "ZAR",
            toCurrency = "EUR",
            rates = rates
        )

        assertTrue(response.success)
        // Allow a tiny floating point tolerance
        assertEquals(9.0, response.result ?: 0.0, 0.0001)
    }
}
