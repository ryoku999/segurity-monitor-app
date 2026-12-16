package com.example.securitymonitor

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.securitymonitor.data.MonitorDatabase
import com.example.securitymonitor.data.MonitorPreferences
import com.example.securitymonitor.data.SecurityRepository
import com.example.securitymonitor.domain.model.Severity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SecurityRepositoryTest {
    private lateinit var database: MonitorDatabase
    private lateinit var repository: SecurityRepository

    @Before
    fun openDatabase() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, MonitorDatabase::class.java).build()
        repository = SecurityRepository(database, MonitorPreferences(context))
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun authorizationPrefixAndVerificationCodeAreCheckedBeforeSaving() = runBlocking {
        assertNull(repository.ingest(PHONE, CAPTURED_AT, SMS_TIME, "denied") {
            error("No se debe leer el cuerpo de un remitente sin autorización.")
        })
        registerSender()
        assertNull(ingest("Hola, mensaje personal", "personal"))
        assertNull(ingest("Sistema de Seguridad 12/16/26 10:00 Tu código de verificación es 123456", "otp"))
        assertTrue(repository.events.first().isEmpty())

        val id = repository.senders.first().single().id
        repository.setSenderEnabled(id, false)
        assertNull(repository.ingest(PHONE, CAPTURED_AT, SMS_TIME, "disabled") {
            error("No se debe leer el cuerpo de un remitente deshabilitado.")
        })
    }

    @Test
    fun sameTransportReplayIsIgnoredButIdenticalTextsCanCreateSeparateEvents() = runBlocking {
        registerSender()
        assertNotNull(ingest(ALERT, "first"))
        assertNull(ingest(ALERT, "first", CAPTURED_AT + 1_000))
        assertNotNull(ingest(ALERT, "another", CAPTURED_AT + 1_000))
        assertNotNull(ingest(ALERT, "first", CAPTURED_AT + 11_000))

        val events = repository.events.first()
        assertEquals(3, events.size)
        assertEquals(listOf(CAPTURED_AT + 11_000, CAPTURED_AT + 1_000, CAPTURED_AT), events.map { it.receivedAt })
        assertTrue(events.all { it.smsTimestamp == SMS_TIME && it.severity == Severity.CRITICAL })
    }

    @Test
    fun snapshotsReviewsAndSimulationsSurviveSenderEdits() = runBlocking {
        registerSender()
        val realId = requireNotNull(ingest(ALERT, "real"))
        val sender = repository.senders.first().single()
        assertEquals(PHONE, sender.phoneNumber)
        try {
            repository.saveSender(null, "0002", "Duplicado", PHONE, null, true)
            error("No se debió guardar un número duplicado.")
        } catch (_: IllegalArgumentException) {
            assertEquals(1, repository.senders.first().size)
        }
        repository.saveSender(sender.id, "0002", "Otra sucursal", PHONE, null, true)
        val demoId = repository.simulate(sender.id, ALERT)
        assertEquals(realId, repository.lastRealEvent.first()?.id)
        assertEquals(1, repository.stats().first().total)
        assertEquals(2, repository.stats().first().pending)
        assertEquals("0001", repository.event(realId).first()?.branchCode)
        assertTrue(requireNotNull(repository.event(demoId).first()).isSimulated)
        assertFalse(requireNotNull(repository.event(realId).first()).isSimulated)
        repository.markReviewed(realId)
        assertTrue(repository.filteredEvents(branchCode = "0001", pendingOnly = true).first().isEmpty())
        assertEquals(1, repository.filteredEvents(severity = Severity.CRITICAL, query = "sensor").first().count {
            !it.isSimulated
        })
        repository.clearEvents()
        assertTrue(repository.events.first().isEmpty())
        assertEquals("0002", repository.senders.first().single().branchCode)
    }

    private suspend fun registerSender() =
        repository.saveSender(null, "0001", "Sucursal Demo", "900 000 000", null, true)

    private suspend fun ingest(message: String, fingerprint: String, receivedAt: Long = CAPTURED_AT) =
        repository.ingest(PHONE, receivedAt, SMS_TIME, fingerprint) { message }

    private companion object {
        const val PHONE = "+51900000000"
        const val CAPTURED_AT = 1_797_518_400_000L
        const val SMS_TIME = CAPTURED_AT - 500
        const val ALERT = "Sistema de Seguridad 12/16/26 10:02 OFICINA Alarma de Robo SENSOR DEMO"
    }
}
