package com.example.securitymonitor.presentation

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.securitymonitor.BuildConfig
import com.example.securitymonitor.core.AppContainer
import com.example.securitymonitor.data.ThemeMode
import com.example.securitymonitor.ui.theme.SecurityMonitorTheme
import kotlinx.coroutines.flow.StateFlow

@Composable
internal fun MonitorRoot(
    container: AppContainer,
    permissionState: StateFlow<SmsPermission>,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onDarkThemeChanged: (Boolean) -> Unit,
) {
    val model: MonitorViewModel = viewModel {
        MonitorViewModel(container.repository, container.preferences)
    }
    val settings by model.settings.collectAsStateWithLifecycle()
    val rawPermission by permissionState.collectAsStateWithLifecycle()
    val permission = if (rawPermission == SmsPermission.NOT_REQUESTED && settings.permissionRequested) {
        SmsPermission.BLOCKED_OR_DENIED
    } else rawPermission
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    SideEffect { onDarkThemeChanged(dark) }
    SecurityMonitorTheme(darkTheme = dark) {
        MonitorApp(
            model,
            permission,
            onRequestPermission = {
                onRequestPermission()
                model.markPermissionRequested()
            },
            onOpenSystemSettings = onOpenSystemSettings,
        )
    }
}

private enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Inicio", Icons.Default.Home),
    EVENTS("events", "Eventos", Icons.AutoMirrored.Filled.List),
    SETTINGS("settings", "Configuración", Icons.Default.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorApp(
    model: MonitorViewModel,
    permission: SmsPermission,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit
) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: Destination.HOME.route
    val tab = Destination.entries.firstOrNull { it.route == route }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) { model.feedback.collect { snackbar.showSnackbar(it) } }
    val openEvent: (Long) -> Unit = { nav.navigate("event/$it") }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(when (route) {
                        "home" -> "Security Monitor"
                        "senders" -> "Remitentes"
                        "event/{id}" -> "Detalle del evento"
                        "demo" -> "Simulación de SMS"
                        else -> tab?.label.orEmpty()
                    }, fontWeight = FontWeight.SemiBold)
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    if (tab == null) {
                        IconButton(onClick = { nav.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (tab != null) NavigationBar {
                Destination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == tab,
                        onClick = {
                            nav.navigate(destination.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, null) },
                        label = { Text(destination.label) }
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        NavHost(
            nav, Destination.HOME.route,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding)
        ) {
            composable(Destination.HOME.route) {
                HomeScreen(
                    model, permission, { nav.navigate("settings") }, { nav.navigate("senders") }, openEvent
                )
            }
            composable(Destination.EVENTS.route) { HistoryScreen(model, openEvent) }
            composable(Destination.SETTINGS.route) {
                SettingsScreen(
                    model, permission, onRequestPermission, onOpenSystemSettings,
                    onSenders = { nav.navigate("senders") },
                    onDemo = { if (BuildConfig.DEBUG) nav.navigate("demo") }
                )
            }
            composable("senders") { SendersScreen(model) }
            composable(
                "event/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) {
                it.arguments?.getLong("id")?.let { id -> DetailScreen(model, id) }
            }
            if (BuildConfig.DEBUG) composable("demo") { DemoScreen(model) }
        }
    }
}

@Composable
private fun HomeScreen(
    model: MonitorViewModel,
    permission: SmsPermission,
    openSettings: () -> Unit,
    openSenders: () -> Unit,
    openEvent: (Long) -> Unit
) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val senders by model.senders.collectAsStateWithLifecycle()
    val today by model.todayStats.collectAsStateWithLifecycle()
    val totals by model.allStats.collectAsStateWithLifecycle()
    val recent by model.recentEvents.collectAsStateWithLifecycle()
    val last by model.lastReal.collectAsStateWithLifecycle()
    val enabled = senders.count { it.enabled }
    MonitorList {
        item {
            Panel {
                SectionTitle("Central de monitoreo de seguridad")
                Text("Permiso de SMS · ${permission.label}", fontWeight = FontWeight.Medium)
                Muted("Remitentes habilitados · $enabled de ${senders.size}")
                Muted(when {
                    permission != SmsPermission.GRANTED -> "Recepción sin configurar"
                    enabled == 0 -> "Falta registrar un remitente habilitado"
                    last == null -> "Configurado · Aún sin recepción comprobada"
                    else -> "Recepción comprobada"
                })
                last?.let { event ->
                    TextButton(onClick = { openEvent(event.id) }) {
                        Text("Último SMS admitido · ${event.receivedAt.displayTime(settings.zoneId)}")
                    }
                }
                when {
                    permission != SmsPermission.GRANTED -> TextButton(onClick = openSettings) { Text("Configurar permiso") }
                    enabled == 0 -> TextButton(onClick = openSenders) { Text("Registrar remitente") }
                }
            }
        }
        item { SectionTitle("Actividad de hoy") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Metric("SMS admitidos", today?.total, Modifier.weight(1f))
                Metric("Críticas", today?.critical, Modifier.weight(1f))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Metric("Prioridad alta", today?.high, Modifier.weight(1f))
                Metric("Informativos", today?.info, Modifier.weight(1f))
            }
        }
        item { Metric("Pendientes de revisión en el historial", totals?.pending) }
        item { SectionTitle("Últimos cinco eventos") }
        if (recent.isEmpty()) item {
            Panel { Muted("Los SMS admitidos aparecerán aquí después de recibirlos.") }
        } else items(recent, key = { it.id }) { EventCard(it, settings.zoneId, openEvent) }
    }
}

@Composable
private fun Metric(label: String, value: Int?, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Text(value?.toString() ?: "—", style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
        Muted(label)
    }
}
