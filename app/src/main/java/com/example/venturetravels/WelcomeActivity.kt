package com.example.venturetravels

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity

class WelcomeActivity : AppCompatActivity() {
    private lateinit var imageView: ImageView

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
    private val handler = Handler(Looper.getMainLooper())
    private val runnable = object : Runnable {
        override fun run() {
            imageView.setImageResource(images[index])
            index = (index + 1) % images.size
            handler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_welcome)

        imageView = findViewById(R.id.imageView)

        // start slideshow
        handler.post(runnable)

        // button click → go to MainActivity (which shows SignInFragment)
        findViewById<androidx.appcompat.widget.AppCompatButton>(R.id.exploreButton).setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(runnable)
    }
}