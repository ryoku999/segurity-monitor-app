package com.example.securitymonitor.data

import androidx.room.withTransaction
import com.example.securitymonitor.core.PhoneNumbers
import com.example.securitymonitor.domain.model.ParsedSms
import com.example.securitymonitor.domain.model.Severity
import com.example.securitymonitor.domain.parser.SmsParser
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.first

class SecurityRepository(
    private val database: MonitorDatabase,
    private val settings: MonitorPreferences,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val senderDao = database.senders()
    private val eventDao = database.events()

    val senders = senderDao.observeAll()
    val events = filteredEvents()
    val recentEvents = eventDao.observeRecent()
    val lastRealEvent = eventDao.observeLastReceivedSms()
    val branchCodes = eventDao.observeBranchCodes()

    fun event(id: Long) = eventDao.observe(id)

    fun filteredEvents(
        severity: Severity? = null,
        branchCode: String? = null,
        query: String = "",
        pendingOnly: Boolean = false,
    ) = eventDao.observeFiltered(severity, branchCode, query.trim(), pendingOnly)

    fun stats(start: Long = Long.MIN_VALUE, end: Long = Long.MAX_VALUE) =
        eventDao.observeStats(start, end)

    suspend fun saveSender(
        id: Long?,
        branchCode: String,
        branchName: String,
        phoneNumber: String,
        carrier: String?,
        enabled: Boolean,
    ) {
        require(branchCode.isNotBlank()) { "Ingresa el código de sucursal." }
        require(branchName.isNotBlank()) { "Ingresa el nombre de sucursal." }
        val normalized = requireNotNull(PhoneNumbers.normalize(phoneNumber)) {
            "Ingresa un número telefónico válido."
        }
        database.withTransaction {
            val matching = senderDao.findByNumber(normalized)
            require(matching == null || matching.id == id) { "El número ya está registrado." }
            val saved = id?.let { requireNotNull(senderDao.find(it)) { "El remitente no existe." } }
            val now = clock.millis()
            val sender = AuthorizedSender(
                id = saved?.id ?: 0,
                branchCode = branchCode.trim(),
                branchName = branchName.trim(),
                phoneNumber = normalized,
                carrier = carrier?.trim()?.ifEmpty { null },
                enabled = enabled,
                createdAt = saved?.createdAt ?: now,
                updatedAt = now,
            )
            if (saved == null) senderDao.insert(sender) else senderDao.update(sender)
        }
    }

    suspend fun setSenderEnabled(id: Long, enabled: Boolean) =
        senderDao.setEnabled(id, enabled, clock.millis())

    suspend fun markReviewed(id: Long) = eventDao.markReviewed(id)

    suspend fun clearEvents() = eventDao.deleteAll()

    fun preview(message: String, zone: ZoneId): ParsedSms? =
        parseAdmitted(message, clock.millis(), null, zone)

    suspend fun simulate(senderId: Long, message: String): Long {
        val zone = configuredZone()
        return database.withTransaction {
            val sender = requireNotNull(senderDao.find(senderId)?.takeIf { it.enabled }) {
                "Selecciona un remitente habilitado."
            }
            val parsed = requireNotNull(preview(message, zone)) {
                "El mensaje de prueba debe tener un prefijo de seguridad válido."
            }
            eventDao.insert(parsed.toEvent(sender, null, isSimulated = true))
        }
    }

    internal suspend fun ingest(
        originatingAddress: String?,
        receivedAt: Long,
        smsTimestamp: Long?,
        transportFingerprint: String?,
        message: () -> String,
    ): Long? {
        val phone = originatingAddress?.let(PhoneNumbers::normalize) ?: return null
        val zone = configuredZone()
        return database.withTransaction {
            val sender = senderDao.findByNumber(phone)?.takeIf { it.enabled }
                ?: return@withTransaction null
            if (transportFingerprint != null && eventDao.isRecentReplay(
                    transportFingerprint,
                    receivedAt - REPLAY_WINDOW_MILLIS,
                    receivedAt + REPLAY_WINDOW_MILLIS,
                )
            ) return@withTransaction null

            val parsed = parseAdmitted(message(), receivedAt, smsTimestamp, zone)
                ?: return@withTransaction null
            eventDao.insert(parsed.toEvent(sender, transportFingerprint, isSimulated = false))
        }
    }

    private suspend fun configuredZone() = ZoneId.of(settings.settings.first().zoneId)

    private fun parseAdmitted(message: String, receivedAt: Long, smsTimestamp: Long?, zone: ZoneId): ParsedSms? {
        if (verificationCode.containsMatchIn(message)) return null
        return SmsParser.parse(message, receivedAt, smsTimestamp, zone)
    }

    private fun ParsedSms.toEvent(sender: AuthorizedSender, transport: String?, isSimulated: Boolean) =
        SecurityEvent(
            senderId = sender.id,
            senderPhoneNumber = sender.phoneNumber,
            branchCode = sender.branchCode,
            branchName = sender.branchName,
            rawMessage = rawMessage,
            eventDate = eventDate,
            eventTime = eventTime,
            occurredAt = occurredAt,
            smsTimestamp = smsTimestamp,
            receivedAt = receivedAt,
            area = area,
            eventType = eventType,
            severity = severity,
            description = description,
            performedBy = performedBy,
            parseStatus = parseStatus,
            fingerprint = UUID.randomUUID().toString(),
            transportFingerprint = transport,
            createdAt = clock.millis(),
            isSimulated = isSimulated,
        )

    private companion object {
        const val REPLAY_WINDOW_MILLIS = 10_000L
        val verificationCode = Regex(
            """\b(?:otp|2fa|c[oó]digo\s+(?:(?:de|para)\s+)?(?:verificaci[oó]n|acceso|seguridad)|(?:verification|passcode|one[- ]time)\s+code)\b""",
            RegexOption.IGNORE_CASE,
        )
    }
}
