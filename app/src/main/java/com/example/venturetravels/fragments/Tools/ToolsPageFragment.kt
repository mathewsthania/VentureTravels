package com.example.venturetravels.fragments.Tools

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R

class ToolsPageFragment : Fragment() {

    private var cardWeather: LinearLayout? = null
    private var cardCurrency: LinearLayout? = null
    private var cardChecklist: LinearLayout? = null
    private var cardOffline: LinearLayout? = null
    private var cardSaved: LinearLayout? = null
    private var imgSavedTrips: ImageView? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_tools_page, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        cardWeather   = view.findViewById(R.id.cardWeather)
        cardCurrency  = view.findViewById(R.id.cardCurrency)
        cardChecklist = view.findViewById(R.id.cardChecklist)
        cardOffline   = view.findViewById(R.id.cardOffline)
        cardSaved     = view.findViewById(R.id.cardSaved)

        // Weather Forecast
        cardWeather?.setOnClickListener {
            findNavController().navigate(R.id.weatherForecastFragment)
        }

        // Currency Converter
        cardCurrency?.setOnClickListener {
            findNavController().navigate(R.id.currencyConverterFragment)
        }

        // Packing Checklist → PackingChecklistFragment
        cardChecklist?.setOnClickListener {
            findNavController().navigate(R.id.PackingChecklistFragment)
        }

        // Offline Maps
        cardOffline?.setOnClickListener {
            findNavController().navigate(R.id.offlineMapsFragment)
        }

        imgSavedTrips?.setOnClickListener {
            findNavController().navigate(R.id.savedTripsFragment)
        }
        cardSaved?.setOnClickListener {
            findNavController().navigate(R.id.savedTripsFragment)
        }
    }
}