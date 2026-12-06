package edu.bu.cs501.habitable.service

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import edu.bu.cs501.habitable.HabitableApp
import edu.bu.cs501.habitable.R

/** "Mold risk" alert: posted once when MoldRisk opens a mold issue, with the same buttons as the heat alert. */
object MoldAlert {
    const val NOTIF_ID = 1004

    fun post(context: Context, humidityPct: Double, issueId: Long) {
        val app = context.applicationContext
        val open = ViolationAlert.pending(app, requestCode = 5, issueId = issueId, addPhoto = false)
        val text = app.getString(R.string.notif_mold_text, humidityPct)
        val n = NotificationCompat.Builder(app, HabitableApp.CHANNEL_VIOLATIONS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(app.getString(R.string.notif_mold_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .addAction(R.drawable.ic_launcher_foreground, app.getString(R.string.notif_action_open_issue), open)
            .addAction(
                R.drawable.ic_launcher_foreground,
                app.getString(R.string.notif_action_add_photo),
                ViolationAlert.pending(app, requestCode = 6, issueId = issueId, addPhoto = true),
            )
            .setAutoCancel(true)
            .build()
        try {
            NotificationManagerCompat.from(app).notify(NOTIF_ID, n)
        } catch (_: SecurityException) {
            // Notifications not allowed: the mold issue is still opened and shown in the app.
        }
    }
}
