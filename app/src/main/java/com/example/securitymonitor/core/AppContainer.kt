package com.example.securitymonitor.core

import android.content.Context
import androidx.room.Room
import com.example.securitymonitor.data.MonitorDatabase
import com.example.securitymonitor.data.MonitorPreferences
import com.example.securitymonitor.data.SecurityRepository

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy {
        Room.databaseBuilder(appContext, MonitorDatabase::class.java, "security-monitor.db").build()
    }

    val preferences by lazy { MonitorPreferences(appContext) }
    val repository by lazy { SecurityRepository(database, preferences) }
}
