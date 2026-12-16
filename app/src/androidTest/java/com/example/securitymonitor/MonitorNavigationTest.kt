package com.example.securitymonitor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MonitorNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun displaysDashboardAndOpensEventHistory() {
        compose.onNodeWithText("Central de monitoreo de seguridad").assertIsDisplayed()
        compose.onNodeWithText("Eventos").performClick()
        compose.onNodeWithText("Buscar por descripción, área o SMS").assertIsDisplayed()
    }
}
