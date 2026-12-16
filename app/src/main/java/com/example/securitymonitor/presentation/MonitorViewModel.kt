package com.example.securitymonitor.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.securitymonitor.data.MonitorPreferences
import com.example.securitymonitor.data.MonitorSettings
import com.example.securitymonitor.data.SecurityRepository
import com.example.securitymonitor.data.ThemeMode
import com.example.securitymonitor.domain.model.Severity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class SmsPermission(val label: String, val explanation: String) {
    NOT_REQUESTED("Sin conceder", "Concede el permiso para capturar SMS de los números autorizados."),
    GRANTED("Concedido", "Android ha concedido el permiso de recepción de SMS."),
    DENIED("Denegado", "Puedes volver a solicitar el permiso de recepción de SMS."),
    RESTRICTED("Restringido", "Una política de Android impide conceder el permiso en este dispositivo."),
    BLOCKED_OR_DENIED(
        "Sin conceder",
        "Android puede haber bloqueado la solicitud por una denegación o por una restricción de instalación. Revisa los ajustes de la aplicación."
    )
}

data class HistoryFilters(
    val query: String = "",
    val severity: Severity? = null,
    val branchCode: String? = null,
    val pendingOnly: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MonitorViewModel(
    private val repository: SecurityRepository,
    private val preferences: MonitorPreferences
) : ViewModel() {
    companion object {
        private val subscription = SharingStarted.WhileSubscribed(5_000)
    }

    val feedback = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val settings = preferences.settings.reportReadError().stateIn(viewModelScope, subscription, MonitorSettings())
    val senders = repository.senders.reportReadError().stateIn(viewModelScope, subscription, emptyList())
    val branchCodes = repository.branchCodes.reportReadError().stateIn(viewModelScope, subscription, emptyList())
    val recentEvents = repository.recentEvents.reportReadError().stateIn(viewModelScope, subscription, emptyList())
    val lastReal = repository.lastRealEvent.reportReadError().stateIn(viewModelScope, subscription, null)
    val allStats = repository.stats().reportReadError().stateIn(viewModelScope, subscription, null)
    val todayStats = settings.flatMapLatest { settings ->
        val zone = ZoneId.of(settings.zoneId)
        flow {
            while (true) {
                val today = Instant.now().atZone(zone).toLocalDate()
                val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
                val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                emit(start to end)
                delay((end - System.currentTimeMillis()).coerceIn(1, 60_000))
            }
        }.distinctUntilChanged().flatMapLatest { (start, end) -> repository.stats(start, end).reportReadError() }
    }.reportReadError().stateIn(viewModelScope, subscription, null)

    val filters = MutableStateFlow(HistoryFilters())
    val events = filters.flatMapLatest {
        repository.filteredEvents(it.severity, it.branchCode, it.query, it.pendingOnly).reportReadError()
    }.stateIn(viewModelScope, subscription, null)

    fun event(id: Long) = repository.event(id).reportReadError()

    private fun <T> Flow<T>.reportReadError() = catch {
        feedback.emit("No se pudieron leer los datos locales.")
    }

    fun runAction(success: String? = null, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
                success?.let { feedback.emit(it) }
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                feedback.emit(error.message ?: "Revisa los datos ingresados.")
            } catch (_: Exception) {
                feedback.emit("No se pudo completar la operación. Inténtalo de nuevo.")
            }
        }
    }

    fun saveSender(
        id: Long?,
        code: String,
        branch: String,
        number: String,
        carrier: String,
        enabled: Boolean,
        onError: (String) -> Unit,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            try {
                repository.saveSender(id, code, branch, number, carrier.ifBlank { null }, enabled)
            } catch (error: CancellationException) {
                throw error
            } catch (error: IllegalArgumentException) {
                onError(error.message ?: "Revisa los datos ingresados.")
                return@launch
            } catch (_: Exception) {
                onError("No se pudo guardar el remitente. Inténtalo de nuevo.")
                return@launch
            }
            onSaved()
            feedback.emit("Remitente guardado")
        }
    }

    fun setSenderEnabled(id: Long, enabled: Boolean) = runAction {
        repository.setSenderEnabled(id, enabled)
    }

    fun setTheme(theme: ThemeMode) = runAction { preferences.setTheme(theme) }
    fun setZone(zone: String) = runAction("Zona horaria guardada") { preferences.setZone(zone) }
    fun markPermissionRequested() = runAction { preferences.setPermissionRequested(true) }
    fun clearEvents() = runAction("Eventos eliminados") { repository.clearEvents() }
    fun markReviewed(id: Long) = runAction("Evento marcado como revisado") { repository.markReviewed(id) }
    fun preview(message: String, zoneId: String) = repository.preview(message, ZoneId.of(zoneId))
    fun simulate(senderId: Long, message: String) = runAction("Simulación guardada") {
        repository.simulate(senderId, message)
    }
}
