package com.example.securitymonitor.domain.parser

import com.example.securitymonitor.domain.model.EventType
import com.example.securitymonitor.domain.model.ParseStatus
import com.example.securitymonitor.domain.model.Severity
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmsParserTest {
    private val lima = ZoneId.of("America/Lima")
    private val receivedAt = Instant.parse("2026-12-16T15:00:30Z").toEpochMilli()
    private val smsTimestamp = Instant.parse("2026-12-16T15:00:07Z").toEpochMilli()

    @Test fun recognizesArmedAndDisarmedWithOperators() {
        val armed = parseExample("OFICINA Armado Por OPERADOR PRUEBA")
        assertEvent(armed.eventType, armed.severity, EventType.SYSTEM_ARMED, Severity.INFO)
        assertEquals("OPERADOR PRUEBA", armed.performedBy)
        val disarmed = parseExample("BOVEDA Desarmado Por ENCARGADO PRUEBA")
        assertEvent(disarmed.eventType, disarmed.severity, EventType.SYSTEM_DISARMED, Severity.INFO)
        assertEquals("ENCARGADO PRUEBA", disarmed.performedBy)
    }

    @Test fun recognizesAllCriticalEventTypes() {
        val examples = mapOf(
            "Alarma de Robo SENSOR DEMO" to EventType.ROBBERY_ALARM,
            "Robo Verificado" to EventType.ROBBERY_VERIFIED,
            "Alarma de Pánico PRUEBA" to EventType.PANIC_ALARM,
            "Alarma de Intrusión SENSOR PRUEBA" to EventType.INTRUSION_ALARM,
        )
        examples.forEach { (example, expected) ->
            val result = parseExample("OFICINA " + example)
            assertEvent(result.eventType, result.severity, expected, Severity.CRITICAL)
            assertEquals(ParseStatus.PARSED, result.parseStatus)
        }
        assertNull(parseExample("OFICINA Robo Verificado").description)
    }

    @Test fun recognizesPeriodicTestAndCommunicationEvents() {
        val periodic = parseExample("SUCURSAL DEMO Prueba periodica con problema")
        assertEvent(periodic.eventType, periodic.severity, EventType.PERIODIC_TEST_FAILED, Severity.HIGH)
        assertEquals("SUCURSAL DEMO", periodic.area)
        val failure = parseExample("Area Sistem Problema comunicador alternativo Comuni Alter.")
        assertEvent(failure.eventType, failure.severity, EventType.COMMUNICATION_FAILURE, Severity.HIGH)
        assertEquals("Comuni Alter.", failure.description)
        val restored = parseExample("Area Sistem Rein probl comunic altern Comuni Alter.")
        assertEvent(restored.eventType, restored.severity, EventType.COMMUNICATION_RESTORED, Severity.INFO)
    }

    @Test fun usesSpecificRulesAndKeepsKeywordsInDescription() {
        val restored = parseExample("OFICINA Rest. Alarma de Robo SENSOR DEMO")
        assertEvent(restored.eventType, restored.severity, EventType.ROBBERY_RESTORED, Severity.MEDIUM)
        assertEquals("OFICINA", restored.area)
        val disarmed = parseExample("OFICINA Desarmado Después de Alarma Por ENCARGADO")
        assertEvent(disarmed.eventType, disarmed.severity, EventType.DISARMED_AFTER_ALARM, Severity.HIGH)
        assertEquals("ENCARGADO", disarmed.performedBy)
        val panic = parseExample("OFICINA Alarma de Pánico tras alarma de robo")
        assertEquals(EventType.PANIC_ALARM, panic.eventType)
        assertEquals("tras alarma de robo", panic.description)
    }

    @Test fun keepsUnknownSecurityMessagesForReviewWithoutGuessingArea() {
        val result = parseExample("OFICINA Evento desconocido de prueba")
        assertEvent(result.eventType, result.severity, EventType.UNKNOWN, Severity.UNKNOWN)
        assertEquals(ParseStatus.UNRECOGNIZED, result.parseStatus)
        assertEquals("OFICINA Evento desconocido de prueba", result.description)
        assertEquals("2026-12-16", result.eventDate)
        assertNull(result.area)
    }

    @Test fun rejectsMessagesWithoutAnAnchoredSecurityPrefix() {
        assertNull(SmsParser.parse("Tu código OTP es 123456", receivedAt, smsTimestamp, lima))
        assertNull(SmsParser.parse("Hola, Sistema de Seguridad 12/16/26", receivedAt, smsTimestamp, lima))
        assertNull(SmsParser.parse("Sistema de SeguridadExtra 12/16/26", receivedAt, smsTimestamp, lima))
    }

    @Test fun recognizesPhrasesOnlyAtWordBoundaries() {
        assertEquals(EventType.UNKNOWN, parseExample("OFICINA alarma de robotic").eventType)
        assertEquals(EventType.UNKNOWN, parseExample("OFICINA rearmado por DEMO").eventType)
    }

    @Test fun preservesOriginalTextAndHandlesCaseAccentsAndWhitespace() {
        val raw = "\n sistema DE seguridad 12/16/26 \t10:00  ÁREA \n NORTE  ALARMA DE PÁNICO: Prueba "
        val result = parse(raw)
        assertEquals(EventType.PANIC_ALARM, result.eventType)
        assertEquals("ÁREA NORTE", result.area)
        assertEquals("Prueba", result.description)
        assertEquals(raw, result.rawMessage)
        assertEquals(EventType.PANIC_ALARM, parseExample("AREA alarma de panico prueba").eventType)
        assertEquals(EventType.INTRUSION_ALARM, parseExample("AREA Alarma de IntrusiÃ³n").eventType)
    }

    @Test fun invalidDateAndTimeRemainUnsetIndependently() {
        val invalidDate = parse("Sistema de Seguridad 02/29/26 10:00 OFICINA Alarma de Robo")
        assertEquals(ParseStatus.PARTIAL, invalidDate.parseStatus)
        assertEquals(EventType.ROBBERY_ALARM, invalidDate.eventType)
        assertEquals("OFICINA", invalidDate.area)
        assertNull(invalidDate.eventDate)
        assertEquals("10:00", invalidDate.eventTime)
        assertNull(invalidDate.occurredAt)

        val invalidTime = parse("Sistema de Seguridad 12/16/26 24:00 OFICINA Alarma de Robo")
        assertEquals(ParseStatus.PARTIAL, invalidTime.parseStatus)
        assertEquals("2026-12-16", invalidTime.eventDate)
        assertNull(invalidTime.eventTime)
        assertNull(invalidTime.occurredAt)
    }

    @Test fun interpretsDeclaredTimeInSourceZoneAndKeepsAllThreeInstants() {
        val result = parseExample("OFICINA Robo Verificado")
        assertEquals("2026-12-16", result.eventDate)
        assertEquals("10:00", result.eventTime)
        assertEquals(Instant.parse("2026-12-16T15:00:00Z").toEpochMilli(), result.occurredAt)
        assertEquals(smsTimestamp, result.smsTimestamp)
        assertEquals(receivedAt, result.receivedAt)
        val utc = requireNotNull(SmsParser.parse(result.rawMessage, receivedAt, null, ZoneId.of("UTC")))
        assertEquals(Instant.parse("2026-12-16T10:00:00Z").toEpochMilli(), utc.occurredAt)
        assertNull(utc.smsTimestamp)
    }

    @Test fun leavesAmbiguousLocalTimeWithoutInventingAnOffset() {
        val result = requireNotNull(SmsParser.parse(
            "Sistema de Seguridad 11/01/26 01:30 OFICINA Robo Verificado",
            receivedAt,
            smsTimestamp,
            ZoneId.of("America/New_York"),
        ))
        assertEquals(ParseStatus.PARTIAL, result.parseStatus)
        assertEquals("2026-11-01", result.eventDate)
        assertEquals("01:30", result.eventTime)
        assertNull(result.occurredAt)
    }

    private fun parseExample(body: String) = parse("Sistema de Seguridad 12/16/26 10:00 " + body)
    private fun parse(raw: String) = requireNotNull(SmsParser.parse(raw, receivedAt, smsTimestamp, lima))

    private fun assertEvent(type: EventType, severity: Severity, expectedType: EventType, expectedSeverity: Severity) {
        assertEquals(expectedType, type)
        assertEquals(expectedSeverity, severity)
    }
}
