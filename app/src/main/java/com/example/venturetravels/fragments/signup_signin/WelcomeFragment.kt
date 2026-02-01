package com.example.venturetravels.fragments.signup_signin

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.widget.AppCompatButton
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.example.venturetravels.R

class WelcomeFragment : Fragment() {

    private lateinit var imageView: ImageView
    private val handler = Handler(Looper.getMainLooper())

    private val images = arrayOf(
        R.drawable.slideshow_image1,
        R.drawable.slideshow_image2,
        R.drawable.slideshow_image3,
        R.drawable.slideshow_image4,
        R.drawable.slideshow_image5,
        R.drawable.slideshow_image6,
        R.drawable.slideshow_image7,
        R.drawable.slideshow_image8,
        R.drawable.slideshow_image9,
        R.drawable.slideshow_image10,
        R.drawable.slideshow_image11
    )

    private var index = 0
    private val slideshow = object : Runnable {
        override fun run() {
            imageView.setImageResource(images[index])
            index = (index + 1) % images.size
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_welcome, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        imageView = view.findViewById(R.id.imageView)
        view.findViewById<AppCompatButton>(R.id.exploreButton).setOnClickListener {
            // mark onboarding done so we don't show welcome again
            requireContext().getSharedPreferences("onboarding", 0)
                .edit().putBoolean("seen_welcome", true).apply()

            // go to Sign In (nav_graph action clears Welcome from back stack)
            findNavController().navigate(R.id.action_welcomeFragment_to_signInFragment)
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(slideshow)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(slideshow)
    }
}
