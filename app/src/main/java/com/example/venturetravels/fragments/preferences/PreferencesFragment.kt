package com.example.venturetravels.fragments.preferences

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.model.interest.Interest
import com.example.venturetravels.model.interest.InterestAdapter
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class PreferencesFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: InterestAdapter
    private lateinit var btnContinue: Button

    // Firebase
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    private val interests = mutableListOf(
        Interest("Sea and Beach", R.drawable.sea_and_beach_icon),
        Interest("Roadtrips", R.drawable.roadtrip_icon),
        Interest("Sustainability", R.drawable.sustainable_icon),
        Interest("Foodie", R.drawable.foodie_icon),
        Interest("Hiking", R.drawable.hiking_icon),
        Interest("Affordable", R.drawable.affordable_icon),
        Interest("City Trips", R.drawable.city_icon),
        Interest("Cruises", R.drawable.cruises_icon),
        Interest("Family Friendly Trips", R.drawable.family_friendly_icon),
        Interest("Romantic Travel", R.drawable.romantic_icon),
        Interest("Business Travel", R.drawable.business_icon),
        Interest("Spiritual and Religious Travel", R.drawable.spiritual_icon),
        Interest("Camping and Outdoors", R.drawable.camping_icon),
        Interest("Backpacking", R.drawable.backpacking_icon),
        Interest("Wildlife Travel", R.drawable.wildlife_icon),
        Interest("Spa and Wellness", R.drawable.spa_and_wellness_icon),
        Interest("Luxury Travel", R.drawable.luxury_icon),
        Interest("Relaxed Travel", R.drawable.relaxing_icon),
        Interest("Tech and Innovation", R.drawable.tech_icon),
        Interest("History & Culture", R.drawable.history_icon)
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_preferences, container, false)

        recyclerView = view.findViewById(R.id.recyclerInterests)
        btnContinue = view.findViewById(R.id.btnContinue)

        // MULTI-SELECT: toggle the clicked item's isSelected
        adapter = InterestAdapter(interests) { position ->
            interests[position].isSelected = !interests[position].isSelected
            adapter.notifyItemChanged(position)
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        btnContinue.setOnClickListener { saveAndGoHome() }

        return view
    }

    private fun saveAndGoHome() {
        val selected = interests.filter { it.isSelected }.map { it.name }
        if (selected.isEmpty()) {
            Toast.makeText(requireContext(), "Please select at least one interest.", Toast.LENGTH_SHORT).show()
            return
        }

        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(requireContext(), "You need to be signed in.", Toast.LENGTH_SHORT).show()
            return
        }

        setUiEnabled(false)

        // Save under users/{uid}/preferences.interests = [ ... ]
        val data = mapOf(
            "preferences" to mapOf(
                "interests" to selected,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        firestore.collection("users")
            .document(user.uid)
            .set(data, SetOptions.merge())
            .addOnSuccessListener {
                // Go to Home
                findNavController().navigate(R.id.nav_home)
            }
            .addOnFailureListener { e ->
                setUiEnabled(true)
                Toast.makeText(requireContext(), "Failed to save: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
    }

    private fun setUiEnabled(enabled: Boolean) {
        btnContinue.isEnabled = enabled
        recyclerView.isEnabled = enabled
        btnContinue.alpha = if (enabled) 1f else 0.6f
    }
}
