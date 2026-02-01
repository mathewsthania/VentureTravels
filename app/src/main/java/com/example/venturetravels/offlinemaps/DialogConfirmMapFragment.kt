package com.example.venturetravels.offlinemaps

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.venturetravels.R
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

class DialogConfirmMapFragment : Fragment() {

    private lateinit var mapView: MapView
    private lateinit var gMap: GoogleMap
    private lateinit var txtMapSize: TextView
    private lateinit var btnCancel: Button
    private lateinit var btnDownload: Button

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_dialog_confirm_map, container, false)

        mapView = view.findViewById(R.id.mapView)
        btnCancel = view.findViewById(R.id.btnCancel)
        btnDownload = view.findViewById(R.id.btnDownload)

        mapView.onCreate(savedInstanceState)
        //mapView.getMapAsync(this)

        btnCancel.setOnClickListener {
            parentFragmentManager.popBackStack() // go back
        }

        btnDownload.setOnClickListener {
            // handle actual download logic later
        }

        return view
    }

    fun onMapReady(googleMap: GoogleMap) {
        gMap = googleMap
        gMap.uiSettings.isZoomControlsEnabled = false
        gMap.uiSettings.isScrollGesturesEnabled = true

        val nyc = LatLng(40.7128, -74.0060)
        gMap.moveCamera(CameraUpdateFactory.newLatLngZoom(nyc, 10f))
        gMap.addMarker(MarkerOptions().position(nyc).title("New York City"))
    }

    // map lifecycle
    override fun onResume() { super.onResume(); mapView.onResume() }
    override fun onPause() { super.onPause(); mapView.onPause() }
    override fun onDestroy() { super.onDestroy(); mapView.onDestroy() }
    override fun onLowMemory() { super.onLowMemory(); mapView.onLowMemory() }
}

