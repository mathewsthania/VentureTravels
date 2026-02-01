package com.example.venturetravels.fragments.Weather

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.fragments.Weather.HourlyWeatherAdapter
import com.example.venturetravels.model.WeatherDay

class WeatherDetailFragment : Fragment() {

    companion object {
        private const val ARG_WEATHER = "weather"

        fun newInstance(weather: WeatherDay): WeatherDetailFragment {
            val fragment = WeatherDetailFragment()
            val bundle = Bundle()
            bundle.putParcelable(ARG_WEATHER, weather)
            fragment.arguments = bundle
            return fragment
        }
    }

    private var weather: WeatherDay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        weather = arguments?.getParcelable(ARG_WEATHER)
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_weather_detail, container, false)
        val dayText = view.findViewById<TextView>(R.id.tv_day)
        val hourlyRecycler = view.findViewById<RecyclerView>(R.id.recycler_hourly)

        dayText.text = weather?.day
        hourlyRecycler.layoutManager = LinearLayoutManager(requireContext())
        weather?.hourly?.let {
            hourlyRecycler.adapter = HourlyWeatherAdapter(it)
        }

        return view
    }
}