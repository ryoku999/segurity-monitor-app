package com.example.securitymonitor

import android.app.Application
import com.example.securitymonitor.core.AppContainer

class SecurityMonitorApplication : Application() {
    val container by lazy { AppContainer(this) }
}
