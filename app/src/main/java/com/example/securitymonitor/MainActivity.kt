package com.example.securitymonitor

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.example.securitymonitor.presentation.MonitorRoot
import com.example.securitymonitor.presentation.SmsPermission
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val permission = Manifest.permission.RECEIVE_SMS
    private val permissionState = MutableStateFlow(SmsPermission.NOT_REQUESTED)
    private val permissionRequest = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshPermission() }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SecurityMonitorApplication).container
        setContent {
            MonitorRoot(
                container,
                permissionState,
                onRequestPermission = { permissionRequest.launch(permission) },
                onOpenSystemSettings = ::openSystemSettings,
                onDarkThemeChanged = ::updateSystemBars,
            )
        }
    }

    private fun updateSystemBars(dark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermission()
    }

    private fun refreshPermission() {
        permissionState.value = when {
            checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ->
                SmsPermission.GRANTED
            packageManager.isPermissionRevokedByPolicy(permission, packageName) ->
                SmsPermission.RESTRICTED
            shouldShowRequestPermissionRationale(permission) -> SmsPermission.DENIED
            else -> SmsPermission.NOT_REQUESTED
        }
    }

    private fun openSystemSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts(
            "package", packageName, null
        )))
    }
}
