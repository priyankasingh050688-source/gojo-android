package com.gojo.assistant.service

import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.gojo.assistant.GojoApplication
import com.gojo.assistant.MainActivity
import com.gojo.assistant.R
import com.gojo.assistant.data.db.ActivityLogEntity
import com.gojo.assistant.data.db.GojoDatabase

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getLong(KEY_REMINDER_ID, -1L)
        val title = inputData.getString(KEY_TITLE).orEmpty().ifBlank { "GOJO Reminder" }

        val db = GojoDatabase.getInstance(applicationContext)
        if (reminderId > 0) {
            db.reminderDao().updateStatus(reminderId, "FIRED")
        }
        db.activityDao().insert(
            ActivityLogEntity(
                category = "PHONE_ACTION",
                title = "Reminder fired",
                detail = title,
                status = "VERIFIED",
            ),
        )

        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

        if (canNotify) {
            val tapIntent = PendingIntent.getActivity(
                applicationContext,
                reminderId.toInt(),
                Intent(applicationContext, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(applicationContext, GojoApplication.CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_gojo_tile)
                .setContentTitle("GOJO Reminder")
                .setContentText(title)
                .setAutoCancel(true)
                .setContentIntent(tapIntent)
                .build()

            NotificationManagerCompat.from(applicationContext)
                .notify((5000 + reminderId).toInt(), notification)
        }
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "reminder_id"
        const val KEY_TITLE = "reminder_title"
    }
}
