package com.example.venturetravels

import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import androidx.navigation.ui.setupWithNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager

class MainActivity : AppCompatActivity() {

    private lateinit var bottomNav: BottomNavigationView
    private var favWindow: FavActionsWindow? = null


    // Notification permission launcher
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            Log.d("MainActivity", "Notification permission granted")
            retrieveFCMToken()
        } else {
            Log.d("MainActivity", "Notification permission denied")
            Toast.makeText(
                this,
                "Enable notifications to receive weather alerts and travel updates",
                Toast.LENGTH_LONG
            ).show()
        }
    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
        val navController = navHost.navController

        // Dynamic start destination
        if (savedInstanceState == null) {
            val graph = navController.navInflater.inflate(R.navigation.nav_graph)
            val prefs = getSharedPreferences("onboarding", MODE_PRIVATE)
            val seenWelcome = prefs.getBoolean("seen_welcome", false)
            val isSignedIn = FirebaseAuth.getInstance().currentUser != null

            val startDest = when {
                !seenWelcome -> R.id.welcomeFragment
                isSignedIn -> R.id.nav_home
                else -> R.id.signInFragment
            }

            graph.setStartDestination(startDest)
            navController.graph = graph
            navController.handleDeepLink(intent)
        }

        bottomNav = findViewById(R.id.bottomNav)
        bottomNav.setupWithNavController(navController)

        // Popup: Plan → PlanTripFragment, Guide → Google Maps
        favWindow = FavActionsWindow(
            ctx = this,
            anchor = bottomNav,
            onPlanTrip = {
                runCatching { navController.navigate(R.id.planTripFragment) }
                    .onFailure {
                        Toast.makeText(this, "Plan Trip destination missing", Toast.LENGTH_SHORT).show()
                    }
            },
            onGuide = {
                // Open Google Maps "Explore" style search near current location
                val query = Uri.encode("things to do nearby")
                val geoUri = Uri.parse("geo:0,0?q=$query")

                val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                    setPackage("com.google.android.apps.maps")
                }

                try {
                    startActivity(mapsIntent)
                } catch (_: ActivityNotFoundException) {
                    startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                }
            }
        )

        // Create notification channels
        createNotificationChannels()


        // Show bottom bar only on top-level destinations
        val topLevel = setOf(
            R.id.nav_home, R.id.nav_settings, R.id.nav_favorite, R.id.nav_travel, R.id.nav_profile
        )
        navController.addOnDestinationChangedListener { _, dest, _ ->
            bottomNav.visibility = if (dest.id in topLevel) View.VISIBLE else View.GONE
            favWindow?.dismiss()
        }

        // Fixed listener: ensures icons highlight correctly
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_favorite -> {
                    favWindow?.show()
                    false // Do not mark as checked — popup only
                }
                else -> {
                    favWindow?.dismiss()
                    NavigationUI.onNavDestinationSelected(item, navController)
                    item.isChecked = true // Force highlight (pink icon active)
                    true
                }
            }
        }

        // When reselecting the favorite icon (already active)
        bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_favorite -> {
                    favWindow?.show()
                    false
                }
                else -> {
                    favWindow?.dismiss()
                    NavigationUI.onNavDestinationSelected(item, navController)
                    true
                }
            }
        }

        bottomNav.itemIconTintList = null

        // Request notification permission and get FCM token =====
        requestNotificationPermission()

        // Handle notification taps
        handleNotificationIntent(intent)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(NotificationManager::class.java)

            // Weather Alerts Channel
            val weatherChannel = NotificationChannel(
                "WEATHER_ALERTS",
                "Weather Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for extreme weather conditions"
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(weatherChannel)

            // Trip Reminders Channel
            val tripChannel = NotificationChannel(
                "TRIP_REMINDERS",
                "Trip Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for upcoming trips"
                enableLights(true)
                lightColor = android.graphics.Color.BLUE
                enableVibration(true)
            }
            notificationManager.createNotificationChannel(tripChannel)

            Log.d("MainActivity", "Notification channels created")
        }
    }


    override fun onPause() {
        super.onPause()
        favWindow?.dismiss()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            when {
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED -> {
                    // Permission already granted
                    retrieveFCMToken()
                }
                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) -> {
                    // Show explanation and request
                    Toast.makeText(
                        this,
                        "Allow notifications to receive weather alerts and travel updates",
                        Toast.LENGTH_LONG
                    ).show()
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                else -> {
                    // Request permission
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        } else {
            // Android 12 and below - no runtime permission needed
            retrieveFCMToken()
        }
    }

    private fun retrieveFCMToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                Log.w("MainActivity", "Fetching FCM token failed", task.exception)
                return@addOnCompleteListener
            }

            val token = task.result
            Log.d("MainActivity", "FCM Token: $token")

            // Token is automatically saved to Firestore in MessagingService.onNewToken()
        }
    }

    private fun handleNotificationIntent(intent: Intent?) {
        intent?.let {
            val notificationType = it.getStringExtra("notification_type")
            Log.d("MainActivity", "Notification type: $notificationType")

            // Handle different notification types
            when (notificationType) {
                "weather_alert" -> {
                    // Navigate to weather fragment if needed
                    val city = it.getStringExtra("city")
                    Log.d("MainActivity", "Weather alert for: $city")
                }
                "itinerary" -> {
                    // Navigate to itinerary/travel fragment
                    val dayNumber = it.getIntExtra("day_number", -1)
                    Log.d("MainActivity", "Itinerary reminder for day: $dayNumber")
                }
            }
        }
    }

    
}
