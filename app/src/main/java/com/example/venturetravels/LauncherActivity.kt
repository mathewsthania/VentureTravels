package com.example.venturetravels

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.venturetravels.utils.PrefManager
import com.google.firebase.auth.FirebaseAuth

class LauncherActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefManager = PrefManager(this)
        val auth = FirebaseAuth.getInstance()
        val currentUser = auth.currentUser

        // Check both PrefManager AND Firebase auth state
        if (prefManager.isLoggedIn() && currentUser != null) {
            // User is logged in and Firebase session is active
            startActivity(Intent(this, MainActivity::class.java))
        } else {

            if (prefManager.isLoggedIn() && currentUser == null) {
                // PrefManager says logged in but Firebase session is gone
                prefManager.setLoggedIn(false)

                //clears biometric settings
                val prefs = getSharedPreferences("biometric_prefs", MODE_PRIVATE)
                prefs.edit().apply {
                    putBoolean("biometric_enabled", false)
                    remove("saved_email")
                    apply()
                }
            }

            startActivity(Intent(this, WelcomeActivity::class.java))
        }

        finish()
    }
}