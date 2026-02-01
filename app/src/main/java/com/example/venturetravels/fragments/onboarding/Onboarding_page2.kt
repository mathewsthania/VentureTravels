package com.example.venturetravels.fragments.onboarding

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R

class Onboarding_page2 : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_onboarding_page2, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        view.findViewById<ImageButton>(R.id.btnNext)?.setOnClickListener {
            // Go to page 3
            findNavController().navigate(R.id.onboardingPage3Fragment)
        }

        view.findViewById<TextView>(R.id.btnSkip)?.setOnClickListener {
            // Skip to language selection
            findNavController().navigate(R.id.languageFragment)
        }
    }
}
