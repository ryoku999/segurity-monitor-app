package com.example.securitymonitor.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.lazy.items
import com.example.securitymonitor.BuildConfig
import com.example.securitymonitor.data.AuthorizedSender
import com.example.securitymonitor.data.ThemeMode
import java.time.ZoneId

@Composable
internal fun SettingsScreen(
    model: MonitorViewModel,
    permission: SmsPermission,
    onRequest: () -> Unit,
    onOpenSettings: () -> Unit,
    onSenders: () -> Unit,
    onDemo: () -> Unit
) {
    val settings by model.settings.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var editZone by rememberSaveable { mutableStateOf(false) }
    MonitorList {
        item {
            Panel {
                SectionTitle("Recepción de SMS")
                Text(permission.label)
                Muted(permission.explanation)
                when (permission) {
                    SmsPermission.NOT_REQUESTED, SmsPermission.DENIED ->
                        Button(onClick = onRequest) { Text("Solicitar permiso") }
                    SmsPermission.BLOCKED_OR_DENIED, SmsPermission.RESTRICTED ->
                        OutlinedButton(onClick = onOpenSettings) { Text("Abrir ajustes de Android") }
                    SmsPermission.GRANTED -> Unit
                }
            }
        }
        item {
            Panel {
                SectionTitle("Sucursales")
                Muted("Administra los números habilitados para enviar alertas a este dispositivo.")
                OutlinedButton(onClick = onSenders) { Text("Remitentes autorizados") }
            }
        }
        item {
            Panel {
                SectionTitle("Preferencias")
                ChoiceMenu("Tema", settings.theme, ThemeMode.entries, ::themeTitle, model::setTheme)
                Text("Zona horaria · ${settings.zoneId}")
                OutlinedButton(onClick = { editZone = true }) { Text("Cambiar zona horaria") }
            }
        }
        if (BuildConfig.DEBUG) item {
            Panel {
                SectionTitle("Herramienta de demostración")
                Muted("Previsualiza y guarda eventos ficticios identificados como simulaciones.")
                OutlinedButton(onClick = onDemo) { Text("Simular SMS") }
            }
        }
        item {
            Panel {
                SectionTitle("Datos de la prueba")
                Muted("Los eventos y los remitentes se guardan en este dispositivo. Esta aplicación funciona sin internet.")
                TextButton(onClick = { confirmDelete = true }) {
                    Text("Eliminar todos los eventos", color = MaterialTheme.colorScheme.error)
                }
            }
        }
        item {
            Panel {
                SectionTitle("Información")
                Text("Security Monitor · ${BuildConfig.VERSION_NAME}")
                Muted("Prueba de concepto de una central de monitoreo. Úsala con datos ficticios.")
            }
        }
    }
    if (editZone) ZoneDialog(settings.zoneId, onDismiss = { editZone = false }) {
        model.setZone(it)
        editZone = false
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("¿Eliminar todos los eventos?") },
            text = { Text("Se eliminarán los SMS admitidos y las simulaciones. Se conservarán los remitentes y las preferencias.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    model.clearEvents()
                }) { Text("Eliminar", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } }
        )
    }
}

private fun themeTitle(mode: ThemeMode): String = when (mode) {
    ThemeMode.SYSTEM -> "Según el sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
}

@Composable
private fun ZoneDialog(current: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var zone by rememberSaveable(current) { mutableStateOf(current) }
    val valid = zone.trim() in ZoneId.getAvailableZoneIds()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zona horaria de origen") },
        text = {
            OutlinedTextField(zone, { zone = it }, label = { Text("Zona IANA") }, singleLine = true,
                isError = !valid, supportingText = {
                    Text(if (valid) "Ejemplo: America/Lima" else "Ingresa una zona IANA válida, como America/Lima.")
                })
        },
        confirmButton = { TextButton(onClick = { onSave(zone.trim()) }, enabled = valid) { Text("Guardar") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
internal fun SendersScreen(model: MonitorViewModel) {
    val senders by model.senders.collectAsStateWithLifecycle()
    var editorOpen by rememberSaveable { mutableStateOf(false) }
    var editId by rememberSaveable { mutableStateOf<Long?>(null) }
    MonitorList {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("${senders.size} configurados", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { editId = null; editorOpen = true }) { Text("Agregar") }
            }
        }
        if (senders.isEmpty()) item {
            Panel { Muted("Agrega el número del teléfono emisor para admitir sus SMS de seguridad.") }
        }
        items(senders, key = { it.id }) { sender ->
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(sender.branchName, style = MaterialTheme.typography.titleMedium)
                        Muted("${sender.branchCode} · ${sender.phoneNumber}")
                        sender.carrier?.let { Muted(it) }
                        Muted(if (sender.enabled) "Habilitado" else "Deshabilitado")
                    }
                    Switch(
                        checked = sender.enabled,
                        onCheckedChange = { model.setSenderEnabled(sender.id, it) },
                        modifier = Modifier.semantics { contentDescription = "Habilitar ${sender.branchName}" }
                    )
                }
                TextButton(onClick = { editId = sender.id; editorOpen = true }) { Text("Editar") }
            }
        }
    }
    if (editorOpen) {
        val existing = senders.find { it.id == editId }
        if (editId == null || existing != null) SenderDialog(existing, model) { editorOpen = false }
    }
}

@Composable
private fun SenderDialog(sender: AuthorizedSender?, model: MonitorViewModel, onDismiss: () -> Unit) {
    var code by rememberSaveable(sender?.id) { mutableStateOf(sender?.branchCode.orEmpty()) }
    var branch by rememberSaveable(sender?.id) { mutableStateOf(sender?.branchName.orEmpty()) }
    var phone by rememberSaveable(sender?.id) { mutableStateOf(sender?.phoneNumber.orEmpty()) }
    var carrier by rememberSaveable(sender?.id) { mutableStateOf(sender?.carrier.orEmpty()) }
    var enabled by rememberSaveable(sender?.id) { mutableStateOf(sender?.enabled ?: true) }
    var error by rememberSaveable(sender?.id) { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(if (sender == null) "Nuevo remitente" else "Editar remitente") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("Código de sucursal") }, singleLine = true)
                OutlinedTextField(branch, { branch = it }, Modifier.fillMaxWidth(), label = { Text("Nombre de sucursal") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, Modifier.fillMaxWidth(), label = { Text("Número telefónico") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    supportingText = { Text("Admite formato nacional peruano o internacional.") })
                OutlinedTextField(carrier, { carrier = it }, Modifier.fillMaxWidth(), label = { Text("Operador (opcional)") }, singleLine = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Switch(enabled, { enabled = it }, Modifier.semantics { contentDescription = "Habilitar remitente" })
                    Text("Habilitado")
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && code.isNotBlank() && branch.isNotBlank() && phone.isNotBlank(),
                onClick = {
                    saving = true
                    error = null
                    model.saveSender(sender?.id, code, branch, phone, carrier, enabled, onError = {
                        saving = false
                        error = it
                    }, onSaved = onDismiss)
                }
            ) { Text(if (saving) "Guardando…" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancelar") } }
    )
}
