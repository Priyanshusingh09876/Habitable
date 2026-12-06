package edu.bu.cs501.habitable.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import edu.bu.cs501.habitable.HabitableApp
import edu.bu.cs501.habitable.MainActivity
import edu.bu.cs501.habitable.R

/**
 * "Thermometer not heard" (known issue K2): posted once when the real thermometer
 * has been silent past SensorWatchdog's threshold, removed when readings resume
 * or monitoring stops. Uses the alerts channel, so it also reaches a paired watch.
 */
object SensorLostAlert {
    const val NOTIF_ID = 1003

    fun post(context: Context, silentMinutes: Int) {
        val app = context.applicationContext
        val open = PendingIntent.getActivity(
            app, 3, Intent(app, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = app.getString(R.string.notif_sensor_lost_text, silentMinutes)
        val n = NotificationCompat.Builder(app, HabitableApp.CHANNEL_VIOLATIONS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(app.getString(R.string.notif_sensor_lost_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTIF_ID, n)
        } catch (_: SecurityException) {
            // Notifications not allowed: the gap is still flagged on the next reading.
        }
    }

    fun cancel(context: Context) {
        NotificationManagerCompat.from(context.applicationContext).cancel(NOTIF_ID)
    }
}
