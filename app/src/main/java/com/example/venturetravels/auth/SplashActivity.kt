package com.example.venturetravels.auth

import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatActivity
import com.example.venturetravels.MainActivity
import com.example.venturetravels.R
import com.example.venturetravels.WelcomeActivity
import com.google.firebase.auth.FirebaseAuth

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val prefs: SharedPreferences = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val hasSeenWelcome = prefs.getBoolean("hasSeenWelcome", false)
        val user = FirebaseAuth.getInstance().currentUser

        Handler(Looper.getMainLooper()).postDelayed({
            when {
                user != null -> {
                    // User is signed in → skip welcome, go to main
                    startActivity(Intent(this, MainActivity::class.java))
                }
                !hasSeenWelcome -> {
                    // First time / not signed in → show welcome
                    startActivity(Intent(this, WelcomeActivity::class.java))
                }
                else -> {
                    // Not signed in but already saw welcome → go to login (or reuse welcome)
                    startActivity(Intent(this, WelcomeActivity::class.java))
                }
            }
            finish()
        }, 1500) // 1.5 sec splash
    }
}