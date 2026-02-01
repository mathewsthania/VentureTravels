package com.example.venturetravels.model.language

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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class LanguageFragment : Fragment() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var adapter: LanguageAdapter
    private lateinit var btnContinue: Button

    private val languages = mutableListOf(
        Language("English UK", R.drawable.english_flag),
        Language("Afrikaans", R.drawable.southafrican_flag),
        Language("isiZulu", R.drawable.southafrican_flag),
        Language("Spanish", R.drawable.spanish_flag),
        Language("French", R.drawable.french_flag),
        Language("Italian", R.drawable.italian_flag),
        Language("Dutch", R.drawable.dutch_flag)
    )

    private var selectedIndex: Int = -1

    // Firebase
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val view = inflater.inflate(R.layout.fragment_languages, container, false)

        recyclerView = view.findViewById(R.id.recyclerLanguages)
        btnContinue = view.findViewById(R.id.btnContinue)

        adapter = LanguageAdapter(languages) { position ->
            if (selectedIndex != -1) {
                languages[selectedIndex].isSelected = false
            }
            selectedIndex = position
            languages[selectedIndex].isSelected = true
            adapter.notifyDataSetChanged()
        }

        recyclerView.layoutManager = LinearLayoutManager(requireContext())
        recyclerView.adapter = adapter

        btnContinue.setOnClickListener { onContinueTapped() }

        return view
    }

    private fun onContinueTapped() {
        if (selectedIndex == -1) {
            Toast.makeText(requireContext(), "Please select a language.", Toast.LENGTH_SHORT).show()
            return
        }

        val user = auth.currentUser
        if (user == null) {
            Toast.makeText(requireContext(), "You need to be signed in.", Toast.LENGTH_SHORT).show()
            return
        }

        val chosen = languages[selectedIndex].name
        setUiEnabled(false)

        firestore.collection("users")
            .document(user.uid)
            .set(mapOf("language" to chosen), SetOptions.merge())
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Language saved: $chosen", Toast.LENGTH_SHORT).show()
                // Navigate to PreferencesFragment (destination ID must exist in your nav_graph)
                findNavController().navigate(R.id.preferencesFragment)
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
