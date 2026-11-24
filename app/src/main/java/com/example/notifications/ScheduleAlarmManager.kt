package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.R
import com.example.data.local.DayOfWeekMask
import com.example.data.local.ScheduleBlockEntity
import java.util.Calendar

object ScheduleAlarmManager {

    const val CHANNEL_ID = "focuslock_schedule_reminders"
    const val EXTRA_BLOCK_ID = "extra_block_id"
    const val EXTRA_BLOCK_TITLE = "extra_block_title"
    const val EXTRA_BLOCK_DURATION = "extra_block_duration"
    const val EXTRA_BLOCK_TAG = "extra_block_tag"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun scheduleBlock(context: Context, block: ScheduleBlockEntity) {
        cancelBlock(context, block.id)
        if (!block.isEnabled) return

        val triggerAtMillis = computeNextTriggerMillis(
            hour = block.hour,
            minute = block.minute,
            daysOfWeekMask = block.daysOfWeekMask
        ) ?: return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendingIntent = buildPendingIntent(context, block)

        val canUseExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }

        try {
            if (canUseExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    fun cancelBlock(context: Context, blockId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, FocusReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCodeForBlock(blockId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        daysOfWeekMask: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        val candidate = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        if (daysOfWeekMask == 0) {
            if (candidate.timeInMillis <= nowMillis + 1_000L) {
                candidate.add(Calendar.DAY_OF_YEAR, 1)
            }
            return candidate.timeInMillis
        }

        for (dayOffset in 0..7) {
            val check = (candidate.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            val maskBit = calendarDayToMaskBit(check.get(Calendar.DAY_OF_WEEK))
            if (DayOfWeekMask.isDaySelected(daysOfWeekMask, maskBit) &&
                check.timeInMillis > nowMillis + 1_000L
            ) {
                return check.timeInMillis
            }
        }
        return null
    }

    private fun calendarDayToMaskBit(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> DayOfWeekMask.MONDAY
        Calendar.TUESDAY -> DayOfWeekMask.TUESDAY
        Calendar.WEDNESDAY -> DayOfWeekMask.WEDNESDAY
        Calendar.THURSDAY -> DayOfWeekMask.THURSDAY
        Calendar.FRIDAY -> DayOfWeekMask.FRIDAY
        Calendar.SATURDAY -> DayOfWeekMask.SATURDAY
        Calendar.SUNDAY -> DayOfWeekMask.SUNDAY
        else -> DayOfWeekMask.MONDAY
    }

    private fun buildPendingIntent(context: Context, block: ScheduleBlockEntity): PendingIntent {
        val intent = Intent(context, FocusReminderReceiver::class.java).apply {
            putExtra(EXTRA_BLOCK_ID, block.id)
            putExtra(EXTRA_BLOCK_TITLE, block.title)
            putExtra(EXTRA_BLOCK_DURATION, block.durationMinutes)
            putExtra(EXTRA_BLOCK_TAG, block.tagName)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCodeForBlock(block.id),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun requestCodeForBlock(blockId: Long): Int = (blockId % Int.MAX_VALUE).toInt()
}
