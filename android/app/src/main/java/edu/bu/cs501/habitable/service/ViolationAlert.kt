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
 * The "no heat" alert, posted when the 2-hour rule opens a heat issue.
 * Shared by the monitoring service (live readings) and Replay cold night,
 * so both paths tell the tenant the same way.
 *
 * Two action buttons go straight to the new issue: "Open issue", and "Add photo",
 * which also opens the camera so evidence is one tap from the alert. Both buttons
 * also appear on a paired Wear OS watch.
 */
object ViolationAlert {
    const val NOTIF_ID = 1002

    /** Extras MainActivity reads to open an issue (see MainActivity.deepLinkFrom). */
    const val EXTRA_ISSUE_ID = "edu.bu.cs501.habitable.ISSUE_ID"
    const val EXTRA_ADD_PHOTO = "edu.bu.cs501.habitable.ADD_PHOTO"

    fun post(context: Context, tempF: Double, issueId: Long? = null) {
        val app = context.applicationContext
        val openApp = pending(app, requestCode = 2, issueId = issueId, addPhoto = false)
        val builder = NotificationCompat.Builder(app, HabitableApp.CHANNEL_VIOLATIONS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(app.getString(R.string.notif_violation_title))
            .setContentText(app.getString(R.string.notif_violation_text, tempF))
            .setContentIntent(openApp)
            .setAutoCancel(true)
        if (issueId != null) {
            builder
                .addAction(R.drawable.ic_launcher_foreground, app.getString(R.string.notif_action_open_issue), openApp)
                .addAction(
                    R.drawable.ic_launcher_foreground,
                    app.getString(R.string.notif_action_add_photo),
                    pending(app, requestCode = 4, issueId = issueId, addPhoto = true),
                )
        }
        try {
            NotificationManagerCompat.from(app).notify(NOTIF_ID, builder.build())
        } catch (_: SecurityException) {
            // Notifications not allowed: the issue is still opened and shown in the app.
        }
    }

    internal fun pending(app: Context, requestCode: Int, issueId: Long?, addPhoto: Boolean): PendingIntent {
        val intent = Intent(app, MainActivity::class.java).apply {
            // Reuse the running app instead of stacking a second copy.
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (issueId != null) putExtra(EXTRA_ISSUE_ID, issueId)
            if (addPhoto) putExtra(EXTRA_ADD_PHOTO, true)
        }
        return PendingIntent.getActivity(app, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
