package com.example

import android.app.Application
import com.example.data.local.FocusDatabase
import com.example.data.remote.GroupsRepository
import com.example.data.repository.FocusRepository
import com.example.notifications.ScheduleAlarmManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusLockApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: FocusDatabase by lazy { FocusDatabase.getInstance(this) }
    val repository: FocusRepository by lazy { FocusRepository(database) }
    val groupsRepository: GroupsRepository by lazy { GroupsRepository(this) }

    override fun onCreate() {
        super.onCreate()
        ScheduleAlarmManager.createNotificationChannel(this)
        appScope.launch {
            repository.ensureDefaultsInitialized()
        }
    }
}
