package com.example.notifications

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.FocusDatabase
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class FocusReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val blockId = intent.getLongExtra(ScheduleAlarmManager.EXTRA_BLOCK_ID, -1L)
        val title = intent.getStringExtra(ScheduleAlarmManager.EXTRA_BLOCK_TITLE) ?: "Focus Block"
        val duration = intent.getIntExtra(ScheduleAlarmManager.EXTRA_BLOCK_DURATION, 25)
        val tag = intent.getStringExtra(ScheduleAlarmManager.EXTRA_BLOCK_TAG) ?: "General"

        ScheduleAlarmManager.createNotificationChannel(context)
        postReminderNotification(context, blockId, title, duration, tag)

        if (blockId > 0L) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val repo = FocusRepository(FocusDatabase.getInstance(context))
                    val block = repo.getScheduleBlockById(blockId)
                    if (block != null && block.isEnabled) {
                        if (block.daysOfWeekMask != 0) {
                            ScheduleAlarmManager.scheduleBlock(context, block)
                        } else {
                            repo.setScheduleBlockEnabled(block.id, false)
                        }
                    }
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private fun postReminderNotification(
        context: Context,
        blockId: Long,
        title: String,
        durationMinutes: Int,
        tagName: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasPermission) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (blockId % Int.MAX_VALUE).toInt(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, ScheduleAlarmManager.CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.notification_title_format, title))
            .setContentText(
                context.getString(R.string.notification_body_format, durationMinutes, tagName)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            (blockId % Int.MAX_VALUE).toInt(),
            notification
        )
    }
}
