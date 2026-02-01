package com.example.venturetravels.auth

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.example.venturetravels.MainActivity
import com.example.venturetravels.R
import com.firebase.ui.auth.AuthUI
import com.firebase.ui.auth.IdpResponse
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var firebaseUIResultLauncher: ActivityResultLauncher<Intent>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        // If already logged in, navigate directly to MainActivity
        auth.currentUser?.let { navigateToMain() }

        setupFirebaseUIResultLauncher()
        setupButtons()
    }

    /** Activity Result Launcher for FirebaseUI login */
    private fun setupFirebaseUIResultLauncher() {
        firebaseUIResultLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val response = IdpResponse.fromResultIntent(result.data)
            if (result.resultCode == RESULT_OK) {
                // Login successful
                navigateToMain()
            } else {
                // Login failed
                Toast.makeText(
                    this,
                    "Login failed: ${response?.error?.message ?: "Unknown error"}",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /** Setup login buttons */
    private fun setupButtons() {
        val btnGoogle: Button = findViewById(R.id.btnGoogleSignIn)
        val btnGitHub: Button = findViewById(R.id.btnGitHubSignIn)

        // Launch FirebaseUI login with selected provider
        btnGoogle.setOnClickListener { signInWithFirebaseUI(AuthUI.IdpConfig.GoogleBuilder().build()) }
        btnGitHub.setOnClickListener { signInWithFirebaseUI(AuthUI.IdpConfig.GitHubBuilder().build()) }
    }

    /** Launch FirebaseUI login with specified provider */
    private fun signInWithFirebaseUI(provider: AuthUI.IdpConfig) {
        val providers = arrayListOf(provider)
        val signInIntent = AuthUI.getInstance()
            .createSignInIntentBuilder()
            .setAvailableProviders(providers)
            .build()
        firebaseUIResultLauncher.launch(signInIntent)
    }

    /** Navigate to MainActivity */
    private fun navigateToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}