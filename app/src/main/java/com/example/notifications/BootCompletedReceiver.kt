package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.FocusDatabase
import com.example.data.repository.FocusRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = FocusRepository(FocusDatabase.getInstance(context))
                val enabledBlocks = repo.getEnabledScheduleBlocks()
                enabledBlocks.forEach { block ->
                    ScheduleAlarmManager.scheduleBlock(context, block)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
