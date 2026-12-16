package com.example.securitymonitor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF163550),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDAE9F6),
    onPrimaryContainer = Color(0xFF112C43),
    secondary = Color(0xFF426580),
    secondaryContainer = Color(0xFFDEEAF3),
    onSecondaryContainer = Color(0xFF223D51),
    background = Color(0xFFF2F6FA),
    surface = Color(0xFFFAFCFF),
    onSurface = Color(0xFF142536),
    onSurfaceVariant = Color(0xFF42566A),
    surfaceVariant = Color(0xFFDDE7EF),
    outline = Color(0xFF6D8092),
    outlineVariant = Color(0xFFCBD8E3)
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA8CDF0),
    onPrimary = Color(0xFF163550),
    primaryContainer = Color(0xFF234764),
    onPrimaryContainer = Color(0xFFDBEEFF),
    secondary = Color(0xFFAAC7DE),
    secondaryContainer = Color(0xFF2C485C),
    onSecondaryContainer = Color(0xFFD7E8F5),
    background = Color(0xFF101B25),
    surface = Color(0xFF172531),
    onSurface = Color(0xFFE3EDF5),
    onSurfaceVariant = Color(0xFFB7C9D8),
    surfaceVariant = Color(0xFF293C4C),
    outline = Color(0xFF92A6B7),
    outlineVariant = Color(0xFF405466)
)

@Composable
fun SecurityMonitorTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) Dark else Light,
        typography = Typography,
        content = content
    )
}
