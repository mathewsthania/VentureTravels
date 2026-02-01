package com.example.venturetravels

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class TripReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val tripName = intent.getStringExtra("TRIP_NAME") ?: return
        val tripDate = intent.getLongExtra("TRIP_DATE", 0L)

        showTripReminderNotification(context, tripName, tripDate)
    }

    private fun showTripReminderNotification(context: Context, tripName: String, tripDate: Long) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create intent to open app when notification is tapped
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, "TRIP_REMINDERS")
            .setSmallIcon(R.drawable.ic_launcher_foreground) // We'll fix this icon later
            .setContentTitle("🧳 Trip Reminder")
            .setContentText("Your trip to $tripName is tomorrow!")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(tripName.hashCode(), notification)
    }
}