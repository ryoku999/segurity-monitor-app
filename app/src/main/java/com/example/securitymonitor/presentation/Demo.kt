package com.example.securitymonitor.presentation

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.securitymonitor.data.AuthorizedSender

private val examples = linkedMapOf(
    "Armado" to "OFICINA Armado Por OPERADOR PRUEBA",
    "Desarmado" to "BOVEDA Desarmado Por ENCARGADO PRUEBA",
    "Robo" to "OFICINA Alarma de Robo SENSOR DEMO",
    "Robo verificado" to "OFICINA Robo Verificado",
    "Pánico" to "OFICINA Alarma de Pánico PRUEBA",
    "Intrusión" to "OFICINA Alarma de Intrusión SENSOR PRUEBA",
    "Prueba periódica" to "SUCURSAL DEMO Prueba periodica con problema",
    "Fallo de comunicación" to "Area Sistem Problema comunicador alternativo Comuni Alter.",
    "Comunicación restablecida" to "Area Sistem Rein probl comunic altern Comuni Alter.",
    "Alarma restablecida" to "OFICINA Rest. Alarma de Robo SENSOR DEMO",
    "Desarmado tras alarma" to "OFICINA Desarmado Después de Alarma ENCARGADO",
    "Desconocido" to "OFICINA Evento desconocido de prueba"
)

@Composable
internal fun DemoScreen(model: MonitorViewModel) {
    val allSenders by model.senders.collectAsStateWithLifecycle()
    val settings by model.settings.collectAsStateWithLifecycle()
    val enabled = allSenders.filter { it.enabled }
    var chosenSender by rememberSaveable { mutableStateOf<Long?>(null) }
    val sender = enabled.firstOrNull { it.id == chosenSender }
    var example by rememberSaveable { mutableStateOf<String?>(null) }
    var message by rememberSaveable { mutableStateOf("") }
    var previewMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val preview = previewMessage?.let { model.preview(it, settings.zoneId) }
    MonitorList {
        item {
            Panel {
                SectionTitle("Simulación local")
                Muted("Los eventos guardados aquí llevan la etiqueta Simulación.")
                if (enabled.isEmpty()) Muted("Registra y habilita un remitente desde Configuración.")
            }
        }
        item {
            ChoiceMenu<AuthorizedSender?>(
                "Remitente", sender, listOf(null) + enabled, { it?.branchName ?: "Seleccionar" }
            ) { chosenSender = it?.id }
        }
        item {
            ChoiceMenu("Ejemplo", example, listOf(null) + examples.keys,
                { it ?: "Seleccionar" }) {
                example = it
                it?.let { key -> message = "Sistema de Seguridad 12/16/26 10:00 ${examples.getValue(key)}" }
                previewMessage = null
            }
        }
        item {
            OutlinedTextField(message, {
                message = it
                previewMessage = null
            }, Modifier.fillMaxWidth(), minLines = 4, label = { Text("SMS ficticio") })
        }
        item {
            Button(onClick = { previewMessage = message }, enabled = message.isNotBlank()) { Text("Previsualizar") }
        }
        if (previewMessage != null) item {
            Panel {
                SectionTitle("Resultado del análisis")
                if (preview == null) {
                    Muted("El mensaje debe tener el prefijo «Sistema de Seguridad» y evitar textos de verificación.")
                } else {
                    Text(preview.eventType.label)
                    SeverityBadge(preview.severity)
                    DetailField("Procesamiento", preview.parseStatus.label)
                    DetailField("Área", preview.area)
                    DetailField("Descripción", preview.description)
                    DetailField("Responsable", preview.performedBy)
                    DetailField("Fecha y hora", preview.occurredAt?.displayTime(settings.zoneId))
                    Button(onClick = { sender?.let { model.simulate(it.id, message) } },
                        enabled = sender != null) { Text("Guardar como simulación") }
                }
            }
        }
    }
}
