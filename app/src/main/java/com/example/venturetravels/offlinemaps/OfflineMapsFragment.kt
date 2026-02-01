package com.example.venturetravels.offlinemaps

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R
import java.io.File
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable

class OfflineMapsFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_offline_maps, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<View>(R.id.btnBack).setOnClickListener {
            findNavController().navigateUp()
        }

        view.findViewById<View>(R.id.fabAddMap).setOnClickListener {
            findNavController()
                .navigate(R.id.action_offlineMapsFragment_to_downloadMapFragment)
        }

        loadOfflineMaps()
    }

    private fun loadOfflineMaps() {
        val prefs = requireContext().getSharedPreferences("offline_maps", 0)
        val all = prefs.all

        val container = view?.findViewById<LinearLayout>(R.id.offlineMapsContainer) ?: return
        container.removeAllViews()

        for ((regionId, value) in all) {
            val text = value as? String ?: continue
            val parts = text.split("|")

            if (parts.size < 4) continue

            val city = parts[0]
            val country = parts[1]
            addOfflineMapItem(container, regionId, city, country)
        }
    }

    private fun addOfflineMapItem(
        container: LinearLayout,
        regionId: String,
        city: String,
        country: String
    ) {
        val item = layoutInflater.inflate(R.layout.item_offline_map, container, false)

        item.findViewById<TextView>(R.id.cityName).text = city
        item.findViewById<TextView>(R.id.countryName).text = country

        // Load lat/lon
        val prefs = requireContext().getSharedPreferences("offline_maps", 0)
        val fullText = prefs.getString(regionId, "")!!
        val parts = fullText.split("|")
        val lat = parts[2].toDouble()
        val lon = parts[3].toDouble()

        // opens the options dialog
        item.setOnClickListener {
            showMapOptionsDialog(regionId, lat, lon)
        }

        container.addView(item)
    }

    // -----------------------------------------------------
    // SHOW OPTIONS DIALOG (View Map / Delete Map)
    // -----------------------------------------------------
    private fun showMapOptionsDialog(regionId: String, lat: Double, lon: Double) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_map_options, null)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        // VIEW MAP BUTTON
        dialogView.findViewById<View>(R.id.btnViewDetails).setOnClickListener {
            dialog.dismiss()

            val bundle = Bundle().apply {
                putString("regionId", regionId)
                putDouble("lat", lat)
                putDouble("lon", lon)
            }

            findNavController().navigate(
                R.id.action_offlineMapsFragment_to_offlineMapViewerFragment,
                bundle
            )
        }

        // DELETE BUTTON
        dialogView.findViewById<View>(R.id.btnDelete).setOnClickListener {
            dialog.dismiss()
            showDeleteDialog(regionId)
        }

        dialog.show()
    }

    // DELETE CONFIRMATION DIALOG
    private fun showDeleteDialog(regionId: String) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_delete_map, null)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        dialogView.findViewById<View>(R.id.btnCancel).setOnClickListener {
            dialog.dismiss()
        }

        dialogView.findViewById<View>(R.id.btnYes).setOnClickListener {
            deleteOfflineMap(regionId)
            dialog.dismiss()
        }

        dialog.show()
    }

    // DELETE LOGIC
    private fun deleteOfflineMap(regionId: String) {

        // Remove SharedPreferences
        val prefs = requireContext().getSharedPreferences("offline_maps", 0)
        prefs.edit().remove(regionId).apply()

        // Remove tile region
        val tileStore = com.mapbox.common.TileStore.create()
        tileStore.removeTileRegion(regionId) { _ -> }

        // Remove thumbnail
        val file = File(requireContext().filesDir, "$regionId.png")
        if (file.exists()) file.delete()

        loadOfflineMaps()
    }
}
