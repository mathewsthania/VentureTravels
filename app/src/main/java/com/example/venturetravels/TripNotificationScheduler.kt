package com.example.venturetravels

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object TripNotificationScheduler {

    private const val TAG = "TripReminder"

    /**
     * @param departureDate epoch millis for the trip start date/time
     */
    fun scheduleTripReminder(
        context: Context,
        tripName: String,
        departureDate: Long
    ) {
        val nowMillis = System.currentTimeMillis()
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // Trip departure time
        val departureCal = Calendar.getInstance().apply { timeInMillis = departureDate }

        Log.d(TAG, "=== SCHEDULING DEBUG ===")
        Log.d(TAG, "Trip name: $tripName")
        Log.d(TAG, "Departure date: ${formatCal(departureCal)}")

        // If trip is already in the past, don't schedule anything
        if (departureCal.timeInMillis <= nowMillis) {
            Log.d(TAG, "❌ Trip departure is already in the past, not scheduling")
            return
        }

        // Original rule: 1 day before at 09:00
        val reminderCal = Calendar.getInstance().apply {
            timeInMillis = departureCal.timeInMillis
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        Log.d(TAG, "Initial reminder time: ${formatCal(reminderCal)}")
        Log.d(TAG, "Current time: ${formatCal(nowCal)}")

        // If that reminder time is already in the past, but the trip is still upcoming,
        // move the reminder to 1 minute from now.
        if (reminderCal.timeInMillis <= nowMillis) {
            reminderCal.timeInMillis = nowMillis + 60_000L // now + 1 minute
            Log.d(TAG, "⚠️ Reminder time was in the past, moving to: ${formatCal(reminderCal)}")
        }

        val reminderMillis = reminderCal.timeInMillis
        val minutesUntil = (reminderMillis - nowMillis) / 60000L

        Log.d(TAG, "Final reminder time: ${formatCal(reminderCal)}")
        Log.d(TAG, "Time until notification: $minutesUntil minutes")

        // Sanity check
        if (reminderMillis <= nowMillis) {
            Log.d(TAG, "❌ Reminder time is still not in the future, not scheduling")
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        // On Android 12+ we must have permission to schedule exact alarms
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (!alarmManager.canScheduleExactAlarms()) {
                Log.d(TAG, "❌ Cannot schedule exact alarms. Permission not granted.")
                Toast.makeText(
                    context,
                    "Please allow exact alarms so trip reminders can work",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
        }

        val intent = Intent(context, TripReminderReceiver::class.java).apply {
            putExtra("TRIP_NAME", tripName)
            putExtra("TRIP_DATE", departureDate)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            tripName.hashCode(), // unique-ish per trip
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                reminderMillis,
                pendingIntent
            )
        } else {
            alarmManager.setExact(
                AlarmManager.RTC_WAKEUP,
                reminderMillis,
                pendingIntent
            )
        }

        Log.d(TAG, "✅ Trip reminder scheduled successfully")
    }

    private fun formatCal(cal: Calendar): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return sdf.format(cal.time)
    }
}
