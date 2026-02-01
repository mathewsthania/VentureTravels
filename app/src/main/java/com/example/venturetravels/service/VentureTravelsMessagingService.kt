package com.example.venturetravels.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.venturetravels.MainActivity
import com.example.venturetravels.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class VentureTravelsMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "VTMessaging"

        // Notification channels
        private const val CHANNEL_WEATHER = "weather_alerts"
        private const val CHANNEL_TRAVEL = "travel_updates"
        private const val CHANNEL_GENERAL = "general_notifications"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "New FCM token generated: $token")
        sendTokenToFirestore(token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        Log.d(TAG, "Message received from: ${message.from}")

        // Handle data payload
        if (message.data.isNotEmpty()) {
            Log.d(TAG, "Message data: ${message.data}")
            handleDataMessage(message.data)
        }

        // Handle notification payload
        message.notification?.let {
            Log.d(TAG, "Notification: ${it.title} - ${it.body}")
            val type = message.data["type"] ?: "general"
            showNotification(it.title, it.body, type, message.data)
        }
    }

    private fun handleDataMessage(data: Map<String, String>) {
        val title = data["title"] ?: "Venture Travels"
        val body = data["body"] ?: "You have a new notification"
        val type = data["type"] ?: "general"

        showNotification(title, body, type, data)
    }

    private fun showNotification(
        title: String?,
        body: String?,
        type: String,
        data: Map<String, String> = emptyMap()
    ) {
        val notificationManager =
            getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create channels
        createNotificationChannels(notificationManager)

        // Determine channel based on type
        val channelId = when (type) {
            "weather", "weather_alert" -> CHANNEL_WEATHER
            "travel", "itinerary", "trip" -> CHANNEL_TRAVEL
            else -> CHANNEL_GENERAL
        }

        // Create intent with extra data
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("notification_type", type)
            data.forEach { (key, value) ->
                putExtra(key, value)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            System.currentTimeMillis().toInt(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // Build notification
        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle(title ?: "Venture Travels")
            .setContentText(body ?: "You have a new notification")
            .setSmallIcon(R.drawable.ic_notification)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .apply {
                // Add custom styling based on type
                when (type) {
                    "weather", "weather_alert" -> {
                        setColor(getColor(R.color.notification_color))
                        setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    }
                    "travel", "itinerary" -> {
                        setColor(getColor(R.color.notification_color))
                    }
                }
            }
            .build()

        notificationManager.notify(System.currentTimeMillis().toInt(), notification)
    }

    private fun createNotificationChannels(manager: NotificationManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Weather Alerts Channel
            val weatherChannel = NotificationChannel(
                CHANNEL_WEATHER,
                "Weather Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notifications for weather alerts and forecasts"
                enableVibration(true)
                enableLights(true)
            }

            // Travel Updates Channel
            val travelChannel = NotificationChannel(
                CHANNEL_TRAVEL,
                "Travel Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifications for itinerary and travel updates"
                enableVibration(true)
            }

            // General Channel
            val generalChannel = NotificationChannel(
                CHANNEL_GENERAL,
                "General Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "General app notifications"
            }

            manager.createNotificationChannel(weatherChannel)
            manager.createNotificationChannel(travelChannel)
            manager.createNotificationChannel(generalChannel)
        }
    }

    private fun sendTokenToFirestore(token: String) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return

        val userRef = FirebaseFirestore.getInstance()
            .collection("users")
            .document(userId)

        val tokenData = mapOf(
            "fcmToken" to token,
            "tokenUpdatedAt" to com.google.firebase.Timestamp.now()
        )

        userRef.update(tokenData)
            .addOnSuccessListener {
                Log.d(TAG, "FCM token saved to Firestore")
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Failed to save FCM token, attempting set", e)
                // If update fails, try setting (user doc might not exist)
                userRef.set(tokenData, com.google.firebase.firestore.SetOptions.merge())
            }
    }
}