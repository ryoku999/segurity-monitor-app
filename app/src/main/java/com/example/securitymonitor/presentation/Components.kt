package com.example.securitymonitor.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.securitymonitor.data.SecurityEvent
import com.example.securitymonitor.domain.model.EventType
import com.example.securitymonitor.domain.model.ParseStatus
import com.example.securitymonitor.domain.model.Severity
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val EventType.label: String
    get() = when (this) {
        EventType.ROBBERY_ALARM -> "Alarma de robo"
        EventType.ROBBERY_VERIFIED -> "Robo verificado"
        EventType.PANIC_ALARM -> "Alarma de pánico"
        EventType.INTRUSION_ALARM -> "Alarma de intrusión"
        EventType.PERIODIC_TEST_FAILED -> "Prueba periódica con problema"
        EventType.COMMUNICATION_FAILURE -> "Fallo de comunicación"
        EventType.DISARMED_AFTER_ALARM -> "Desarmado después de alarma"
        EventType.ROBBERY_RESTORED -> "Restablecimiento de alarma de robo"
        EventType.COMMUNICATION_RESTORED -> "Comunicación restablecida"
        EventType.SYSTEM_ARMED -> "Sistema armado"
        EventType.SYSTEM_DISARMED -> "Sistema desarmado"
        EventType.UNKNOWN -> "Evento desconocido"
    }

internal val Severity.label: String
    get() = when (this) {
        Severity.CRITICAL -> "Crítica"
        Severity.HIGH -> "Alta"
        Severity.MEDIUM -> "Media"
        Severity.INFO -> "Informativa"
        Severity.UNKNOWN -> "Desconocida"
    }

internal val ParseStatus.label: String
    get() = when (this) {
        ParseStatus.PARSED -> "Procesado"
        ParseStatus.PARTIAL -> "Procesado parcialmente"
        ParseStatus.UNRECOGNIZED -> "Formato desconocido"
    }

private val displayedTimestamp = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT)

internal fun Long.displayTime(zoneId: String): String =
    Instant.ofEpochMilli(this).atZone(ZoneId.of(zoneId)).format(displayedTimestamp)

@Composable
internal fun MonitorList(content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun Muted(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

@Composable
internal fun SeverityBadge(severity: Severity) {
    val (background, foreground) = when (severity) {
        Severity.CRITICAL -> Color(0xFFFFE2E2) to Color(0xFF991B1B)
        Severity.HIGH -> Color(0xFFFFE9CE) to Color(0xFF854006)
        Severity.MEDIUM -> Color(0xFFDEEAFF) to Color(0xFF194698)
        Severity.INFO -> Color(0xFFDCF3E3) to Color(0xFF166534)
        Severity.UNKNOWN -> Color(0xFFE7ECF1) to Color(0xFF414E5D)
    }
    Surface(color = background, contentColor = foreground, shape = RoundedCornerShape(8.dp)) {
        Text(severity.label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun EventCard(event: SecurityEvent, zone: String, onOpen: (Long) -> Unit) {
    Card(onClick = { onOpen(event.id) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(event.eventType.label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                SeverityBadge(event.severity)
            }
            Muted(listOfNotNull("${event.branchCode} · ${event.branchName}", event.area).joinToString(" · "))
            event.description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Muted((event.occurredAt ?: event.receivedAt).displayTime(zone))
            Muted(buildString {
                if (event.isSimulated) append("Simulación · ")
                append(if (event.isReviewed) "Revisado" else "Pendiente de revisión")
            })
        }
    }
}

@Composable
internal fun <T> ChoiceMenu(
    label: String,
    value: T,
    options: List<T>,
    title: (T) -> String,
    onSelect: (T) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }) { Text("$label · ${title(value)}") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(title(option)) }, onClick = {
                    open = false
                    onSelect(option)
                })
            }
        }
    }
}
