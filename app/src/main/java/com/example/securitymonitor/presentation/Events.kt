package com.example.securitymonitor.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securitymonitor.domain.model.Severity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun HistoryScreen(model: MonitorViewModel, openEvent: (Long) -> Unit) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val filters by model.filters.collectAsStateWithLifecycle()
    val branches by model.branchCodes.collectAsStateWithLifecycle()
    val events by model.events.collectAsStateWithLifecycle()
    MonitorList {
        item {
            OutlinedTextField(
                filters.query,
                { model.filters.value = filters.copy(query = it) },
                Modifier.fillMaxWidth(),
                label = { Text("Buscar por descripción, área o SMS") },
                singleLine = true
            )
        }
        item {
            ChoiceMenu("Prioridad", filters.severity, listOf(null) + Severity.entries,
                { it?.label ?: "Todas" }) { model.filters.value = filters.copy(severity = it) }
        }
        item {
            ChoiceMenu("Sucursal", filters.branchCode, listOf(null) + branches,
                { it ?: "Todas" }) { model.filters.value = filters.copy(branchCode = it) }
        }
        item {
            FilterChip(filters.pendingOnly, {
                model.filters.value = filters.copy(pendingOnly = !filters.pendingOnly)
            }, label = { Text("Pendientes de revisión") })
        }
        val current = events
        when {
            current == null -> item { CircularProgressIndicator() }
            current.isEmpty() -> item { Panel { Muted("No hay eventos que coincidan con estos filtros.") } }
            else -> items(current, key = { it.id }) { EventCard(it, settings.zoneId, openEvent) }
        }
    }
}

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)

@Composable
internal fun DetailScreen(model: MonitorViewModel, id: Long) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val eventFlow = remember(model, id) { model.event(id) }
    val event by eventFlow.collectAsStateWithLifecycle(initialValue = null)
    val current = event
    MonitorList {
        if (current == null) {
            item { Panel { Muted("El evento todavía no está disponible o fue eliminado.") } }
            return@MonitorList
        }
        item {
            Panel {
                SectionTitle(current.eventType.label)
                SeverityBadge(current.severity)
                Muted(if (current.isSimulated) "Simulación local" else "SMS recibido")
                DetailField("Procesamiento", current.parseStatus.label)
                DetailField("Revisión", if (current.isReviewed) "Revisado" else "Pendiente de revisión")
            }
        }
        item {
            Panel {
                SectionTitle("Datos del evento")
                DetailField("Sucursal", current.branchName)
                DetailField("Código", current.branchCode)
                DetailField("Remitente", current.senderPhoneNumber)
                DetailField("Área", current.area)
                DetailField("Fecha declarada", current.eventDate?.let { LocalDate.parse(it).format(dateFormat) })
                DetailField("Hora declarada", current.eventTime?.take(5))
                DetailField("Capturado por la aplicación", current.receivedAt.displayTime(settings.zoneId))
                DetailField("Marca temporal del SMS", current.smsTimestamp?.displayTime(settings.zoneId))
                DetailField("Responsable", current.performedBy)
                DetailField("Descripción", current.description)
            }
        }
        item {
            Panel {
                SectionTitle("SMS original")
                androidx.compose.foundation.text.selection.SelectionContainer { Text(current.rawMessage) }
            }
        }
        if (!current.isReviewed) item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = { model.markReviewed(id) }) { Text("Marcar como revisado") }
                Muted("La revisión solo registra que un operador leyó el evento.")
            }
        }
    }
}

@Composable
internal fun DetailField(label: String, value: String?) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(value ?: "Sin datos", Modifier.weight(1.2f), style = MaterialTheme.typography.bodyMedium)
    }
}
