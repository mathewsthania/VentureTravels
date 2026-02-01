package com.example.venturetravels.offlinemaps

import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.RequiresApi
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import com.example.venturetravels.model.GeocodingResponse
import com.mapbox.common.TileRegionLoadOptions
import com.mapbox.common.TileStore

import com.mapbox.geojson.Geometry

// Mapbox (correct imports)
import com.mapbox.maps.MapView
import com.mapbox.maps.Style
import com.mapbox.maps.CameraOptions

import com.mapbox.geojson.Point
import com.mapbox.geojson.Polygon

import kotlin.getValue

class DownloadMapFragment : Fragment() {

    private lateinit var mapView: MapView
    private lateinit var recentContainer: LinearLayout
    private lateinit var searchInput: EditText

    private val prefs by lazy {
        requireContext().getSharedPreferences("recent_searches", 0)
    }

    private val tileStore by lazy {
        TileStore.create()
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_download_map, container, false)

        mapView = view.findViewById(R.id.mapView)

        // Load a basic style
        mapView.getMapboxMap().loadStyleUri(Style.MAPBOX_STREETS)

        searchInput = view.findViewById(R.id.search)
        recentContainer = view.findViewById(R.id.recentSearchesContainer)

        val searchBtn = view.findViewById<ImageView>(R.id.searchIcon)
        val backBtn = view.findViewById<ImageButton>(R.id.btnBack)

        backBtn.setOnClickListener { findNavController().navigateUp() }
        searchBtn.setOnClickListener { performSearch(searchInput.text.toString()) }

        loadAndDisplayRecentSearches()

        return view
    }

    // SEARCH FUNCTIONALITY
    private fun performSearch(query: String) {
        if (query.isBlank()) return

        val call = geocodingService.geocode(
            query,
            getString(R.string.mapbox_access_token)
        )

        call.enqueue(object : retrofit2.Callback<GeocodingResponse> {
            @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
            override fun onResponse(
                call: retrofit2.Call<GeocodingResponse>,
                response: retrofit2.Response<GeocodingResponse>
            ) {
                val body = response.body() ?: return
                if (body.features.isEmpty()) return

                val first = body.features.first()
                val lon = first.center[0]
                val lat = first.center[1]

                val point = Point.fromLngLat(lon, lat)
                moveCameraToLocation(point)

                // City comes from the "text" field
                val city = first.text

                // Look inside Mapbox context for the country object
                val country = first.context
                    ?.firstOrNull { it.id.startsWith("country") }
                    ?.text ?: ""

                addRecentSearch(city, country)

                showDownloadDialog(city, country, point)
            }

            override fun onFailure(
                call: retrofit2.Call<GeocodingResponse>,
                t: Throwable
            ) {
                println("Search error: $t")
            }
        })
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun showDownloadDialog(city: String, country: String, point: Point) {
        val dialog = DialogConfirmDownload(city, country) { confirmed ->
            if (confirmed) {
                downloadOfflineRegion(city, country, point)
            }
        }
        dialog.show(parentFragmentManager, "downloadConfirm")
    }


    private fun downloadOfflineRegion(city: String, country: String, point: Point) {
        val regionId = "region_${city}_${System.currentTimeMillis()}"

        val geometry = buildBoundingBox(point)

        val options = TileRegionLoadOptions.Builder()
            .geometry(geometry)
            .acceptExpired(true)
            .build()

        tileStore.loadTileRegion(regionId, options)

        println("Started download for $regionId")

        // ⬇include coordinates
        saveDownloadedMap(regionId, city, country, point)

    }

    // MOVE CAMERA TO SELECTED CITY
    private fun moveCameraToLocation(point: Point) {
        mapView.getMapboxMap().setCamera(
            CameraOptions.Builder()
                .center(point)
                .zoom(10.0)
                .build()
        )
    }

    // ADD RECENT SEARCH ITEM
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun addRecentSearch(city: String, country: String) {

        saveRecentSearch(city, country)

        val item = layoutInflater.inflate(
            R.layout.item_recent_search, recentContainer, false
        )

        item.findViewById<TextView>(R.id.cityName).text = city
        item.findViewById<TextView>(R.id.countryName).text = country

        item.setOnClickListener {
            searchInput.setText(city)
            performSearch(city)
        }

        recentContainer.addView(item)
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun saveRecentSearch(city: String, country: String) {
        val list = loadRecentSearches().toMutableList()

        val entry = "$city|$country"

        // prevent duplicates
        if (!list.contains(entry)) {
            list.add(0, entry)
        }

        // limit to last 10
        while (list.size > 10) list.removeLast()

        prefs.edit().putStringSet("searches", list.toSet()).apply()
    }

    private fun loadAndDisplayRecentSearches() {
        val list = loadRecentSearches()

        recentContainer.removeAllViews()

        for (entry in list) {
            val parts = entry.split("|")
            val city = parts[0]
            val country = parts[1]

            addRecentSearchToUI(city, country)
        }
    }

    private fun loadRecentSearches(): List<String> {
        return prefs.getStringSet("searches", emptySet())?.toList() ?: emptyList()
    }

    private fun addRecentSearchToUI(city: String, country: String) {
        val item = layoutInflater.inflate(
            R.layout.item_recent_search, recentContainer, false
        )

        item.findViewById<TextView>(R.id.cityName).text = city
        item.findViewById<TextView>(R.id.countryName).text = country

        item.setOnClickListener {
            searchInput.setText(city)
            performSearch(city)
        }

        recentContainer.addView(item)
    }

    private val retrofit by lazy {
        retrofit2.Retrofit.Builder()
            .baseUrl("https://api.mapbox.com/")
            .addConverterFactory(retrofit2.converter.gson.GsonConverterFactory.create())
            .build()
    }

    private val geocodingService by lazy {
        retrofit.create(MapboxGeocodingService::class.java)
    }


    private fun getSelectedBoundingBox(): List<Point> {

        val mapbox = mapView.getMapboxMap()
        val frame = requireView().findViewById<View>(R.id.selectionFrame)

        // Pixel coordinates of the selection box
        val left = frame.x
        val top = frame.y
        val right = frame.x + frame.width
        val bottom = frame.y + frame.height

        // Convert pixel → geographic coordinates
        val nw = mapbox.coordinateForPixel(
            com.mapbox.maps.ScreenCoordinate(left.toDouble(), top.toDouble())
        )
        val se = mapbox.coordinateForPixel(
            com.mapbox.maps.ScreenCoordinate(right.toDouble(), bottom.toDouble())
        )

        return listOf(nw, se)
    }

    private fun estimateMapSize(nw: Point, se: Point, callback: (Double) -> Unit) {
        val tileCount = 8000  // Approx for a 260×220 region at zoom ~10–14
        val avgTileSizeKB = 25.0

        val sizeMB = (tileCount * avgTileSizeKB) / 1024.0
        callback(sizeMB)
    }

    private fun buildBoundingBox(point: Point): Geometry {
        val lon = point.longitude()
        val lat = point.latitude()

        val bounds = listOf(
            Point.fromLngLat(lon - 0.1, lat + 0.1),
            Point.fromLngLat(lon + 0.1, lat + 0.1),
            Point.fromLngLat(lon + 0.1, lat - 0.1),
            Point.fromLngLat(lon - 0.1, lat - 0.1),
            Point.fromLngLat(lon - 0.1, lat + 0.1)
        )

        return Polygon.fromLngLats(listOf(bounds))
    }

    private fun saveDownloadedMap(id: String, city: String, country: String, point: Point) {
        val prefs = requireContext().getSharedPreferences("offline_maps", 0)
        val lat = point.latitude()
        val lon = point.longitude()
        prefs.edit().putString(id, "$city|$country|$lat|$lon").apply()
    }


    override fun onStart() {
        super.onStart()
        mapView.onStart()
    }

    override fun onStop() {
        super.onStop()
        mapView.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onDestroy() {
        super.onDestroy()
        mapView.onDestroy()
    }
}
