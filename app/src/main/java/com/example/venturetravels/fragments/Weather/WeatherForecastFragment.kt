package com.example.venturetravels.fragments.Weather

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.SearchView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.venturetravels.R
import com.example.venturetravels.api.RetrofitClient
import com.example.venturetravels.fragments.Weather.DayForecastAdapter
import com.example.venturetravels.model.DayForecast
import com.example.venturetravels.model.ForecastResponse
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.collections.iterator
import kotlin.collections.plusAssign
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.round

class WeatherForecastFragment : Fragment() {

    // Top bar
    private lateinit var backArrow: ImageView
    private lateinit var titleText: TextView

    // Search
    private lateinit var searchView: SearchView

    // Hero card
    private lateinit var heroIcon: ImageView
    private lateinit var timeText: TextView
    private lateinit var conditionText: TextView
    private lateinit var tempText: TextView
    private lateinit var cityText: TextView

    // Details
    private lateinit var sunriseTime: TextView
    private lateinit var sunsetTime: TextView
    private lateinit var precipitationText: TextView
    private lateinit var precipDay: TextView
    private lateinit var visibilityText: TextView
    private lateinit var visibilityClarity: TextView
    private lateinit var humidityText: TextView
    private lateinit var dewPointText: TextView

    // 5-day
    private lateinit var rvDaily: RecyclerView
    private lateinit var dayAdapter: DayForecastAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val v = inflater.inflate(R.layout.fragment_weather_forecast, container, false)

        backArrow          = v.findViewById(R.id.imageView11)
        titleText          = v.findViewById(R.id.textView31)
        searchView         = v.findViewById(R.id.searchView)

        heroIcon           = v.findViewById(R.id.imageView8)
        timeText           = v.findViewById(R.id.weatherCardTimeText)
        conditionText      = v.findViewById(R.id.weatherCardConditionText)
        tempText           = v.findViewById(R.id.weatherCardTempText)
        cityText           = v.findViewById(R.id.weatherCardCityText)

        sunriseTime        = v.findViewById(R.id.sunriseTime)
        sunsetTime         = v.findViewById(R.id.sunsetTime)
        precipitationText  = v.findViewById(R.id.precipitationText)
        precipDay          = v.findViewById(R.id.precipDay)
        visibilityText     = v.findViewById(R.id.visibilityText)
        visibilityClarity  = v.findViewById(R.id.visibilityClarity)
        humidityText       = v.findViewById(R.id.humidityText)
        dewPointText       = v.findViewById(R.id.dewPointText)

        rvDaily            = v.findViewById(R.id.rvDaily)
        rvDaily.layoutManager =
            LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        dayAdapter = DayForecastAdapter(emptyList())
        rvDaily.adapter = dayAdapter

        backArrow.setOnClickListener { findNavController().navigateUp() }

        searchView.queryHint = "eg. London, Paris"
        searchView.isIconified = false
        searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                val q = query?.trim().orEmpty()
                if (q.isNotEmpty()) fetchForecast(q) else toast("Please enter a location")
                return true
            }
            override fun onQueryTextChange(newText: String?) = false
        })

        // Optional preload:
        // fetchForecast("Paris")

        return v
    }

    private fun fetchForecast(city: String) {
        RetrofitClient.instance.getFiveDayForecast(city).enqueue(object :
            Callback<ForecastResponse> {
            override fun onResponse(call: Call<ForecastResponse>, response: Response<ForecastResponse>) {
                val body = response.body()
                if (!response.isSuccessful || body == null) {
                    toast("City not found")
                    return
                }

                // City label + current time
                val cityLabel = buildString {
                    append(body.city.name)
                    body.city.country?.let { append(", ").append(it) }
                }
                cityText.text = cityLabel
                timeText.text = SimpleDateFormat("EEE, HH:mm", Locale.getDefault()).format(Date())

                // CURRENT-ish = first slot
                val first = body.list.firstOrNull()
                if (first != null && first.weather.isNotEmpty()) {
                    val tempC = first.main.temp
                    tempText.text = String.Companion.format(Locale.getDefault(), "%.0f°C", tempC)

                    val desc = first.weather[0].description
                    conditionText.text = desc.replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    }

                    val iconUrl = "https://openweathermap.org/img/wn/${first.weather[0].icon}@2x.png"
                    Glide.with(requireContext()).load(iconUrl).into(heroIcon)

                    humidityText.text = "${first.main.humidity}%"

                    val visMeters = first.visibility ?: 0
                    val visKm = visMeters / 1000.0
                    visibilityText.text = if (visMeters > 0) "${trimNum(visKm)}km" else "—"
                    visibilityClarity.text = when {
                        visKm >= 10 -> "Clear view"
                        visKm >= 5  -> "Good"
                        visKm > 0   -> "Hazy"
                        else        -> "Unknown"
                    }

                    val mm = (first.rain?.`3h` ?: 0.0) + (first.snow?.`3h` ?: 0.0)
                    precipitationText.text = if (mm > 0) String.Companion.format(Locale.getDefault(), "%.1fmm", mm) else "0mm"
                    precipDay.text = "Today"

                    val dew = approximateDewPointC(tempC, first.main.humidity.toDouble())
                    dewPointText.text = if (dew != null) "Dew point is ${dew}°" else "—"
                } else {
                    tempText.text = "—"
                    conditionText.text = "—"
                    heroIcon.setImageDrawable(null)
                    humidityText.text = "—"
                    visibilityText.text = "—"
                    visibilityClarity.text = "—"
                    precipitationText.text = "—"
                    dewPointText.text = "—"
                }

                // Sunrise/sunset
                body.city.sunrise?.let { sunriseTime.text = epochToTime(it) } ?: run { sunriseTime.text = "—" }
                body.city.sunset ?.let { sunsetTime.text  = "Sunset ${epochToTime(it)}" } ?: run { sunsetTime.text = "Sunset —" }

                // ======= Build 5-day list =======
                dayAdapter.submit(buildFiveDay(body))
            }

            override fun onFailure(call: Call<ForecastResponse>, t: Throwable) {
                toast("Error: ${t.message}")
            }
        })
    }

    private fun buildFiveDay(body: ForecastResponse): List<DayForecast> {
        val byDay = body.list.groupBy { it.dt_txt.substring(0, 10) }
            .toSortedMap()

        val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
        val inFmt  = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())

        val result = mutableListOf<DayForecast>()
        for ((date, entries) in byDay) {
            val max = entries.maxOf { it.main.temp_max ?: it.main.temp }
            val min = entries.minOf { it.main.temp_min ?: it.main.temp }

            val noonEntry = entries.minByOrNull { e ->
                val d = runCatching { inFmt.parse(e.dt_txt) }.getOrNull() ?: Date()
                val cal = Calendar.getInstance().apply { time = d }
                val hour = cal.get(Calendar.HOUR_OF_DAY)
                abs(hour - 12)
            } ?: entries.first()

            val icon = noonEntry.weather.firstOrNull()?.icon ?: "01d"
            val iconUrl = "https://openweathermap.org/img/wn/${icon}@2x.png"

            val dayName = runCatching {
                val any = inFmt.parse("${date} 12:00:00")!!
                dayFmt.format(any)
            }.getOrDefault(date)

            result += DayForecast(
                dayName = dayName,
                maxC = round(max).toInt(),
                minC = round(min).toInt(),
                iconUrl = iconUrl
            )

            if (result.size == 5) break
        }

        return result
    }

    private fun epochToTime(epochSeconds: Long): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochSeconds * 1000
        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        return fmt.format(cal.time)
    }

    private fun approximateDewPointC(tempC: Double?, rhPercent: Double?): Int? {
        if (tempC == null || rhPercent == null || rhPercent <= 0.0 || rhPercent > 100.0) return null
        val a = 17.62
        val b = 243.12
        val gamma = (a * tempC) / (b + tempC) + ln(rhPercent / 100.0)
        val dew = (b * gamma) / (a - gamma)
        return round(dew).toInt()
    }

    private fun trimNum(value: Double): String {
        return if (value % 1.0 == 0.0) value.toInt().toString()
        else String.Companion.format(Locale.getDefault(), "%.1f", value)
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
}