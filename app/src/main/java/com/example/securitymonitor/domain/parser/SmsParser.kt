package com.example.securitymonitor.domain.parser

import com.example.securitymonitor.domain.model.EventType
import com.example.securitymonitor.domain.model.ParseStatus
import com.example.securitymonitor.domain.model.ParsedSms
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.util.Locale

object SmsParser {
    private val whitespace = Regex("""[\s\p{Z}]+""")
    private val prefix = Regex("""(?i)^Sistema de Seguridad(?= |$)""")
    private val dateToken = Regex("""^\d{1,4}/\d{1,2}/\d{1,4}(?= |$)""")
    private val timeToken = Regex("""^\d{1,2}:\d{1,2}(?= |$)""")
    private val dateFormat = DateTimeFormatter.ofPattern("MM/dd/uu", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    private data class Rule(val type: EventType, val pattern: String)

    private val rules = listOf(
        Rule(EventType.ROBBERY_RESTORED, """(?:rest\.?|restablecimiento(?: de)?) alarma de robo"""),
        Rule(EventType.COMMUNICATION_RESTORED, """(?:rein\.? probl\.? comunic\.? altern\.?|restablecimiento(?: de)? comunicaci[oó]n)"""),
        Rule(EventType.DISARMED_AFTER_ALARM, """desarmado despu[eé�]s de alarma"""),
        Rule(EventType.ROBBERY_ALARM, """alarma de robo"""),
        Rule(EventType.ROBBERY_VERIFIED, """robo verificado"""),
        Rule(EventType.PANIC_ALARM, """alarma de p[aá�]nico"""),
        Rule(EventType.INTRUSION_ALARM, """alarma de intrusi[oó�]n"""),
        Rule(EventType.PERIODIC_TEST_FAILED, """prueba peri[oó�]dica con problema(?:s)?"""),
        Rule(EventType.COMMUNICATION_FAILURE, """(?:problema comunicador alternativo|fallo de comunicaci[oó]n)"""),
        Rule(EventType.SYSTEM_DISARMED, """desarmado por"""),
        Rule(EventType.SYSTEM_ARMED, """armado por"""),
    )

    // Choosing the earliest match keeps an event phrase in the description
    // from overriding the event itself. Rule order breaks ties.
    private val eventPattern = Regex(
        rules.joinToString("|", """(?<!\S)(?:""", """)(?![\p{L}\p{N}_])""") { rule ->
            "(" + rule.pattern + ")"
        },
        RegexOption.IGNORE_CASE,
    )
    private val descriptionSeparators = setOf(':', ';', ',', '-', '–', '—')

    fun parse(
        rawMessage: String,
        receivedAt: Long,
        smsTimestamp: Long?,
        zone: ZoneId,
    ): ParsedSms? {
        val text = readableText(rawMessage)
        val header = prefix.find(text) ?: return null
        val payload = text.substring(header.range.last + 1).trimStart()
        val rawDate = dateToken.find(payload)
        val afterDate = payload.substring(rawDate?.value?.length ?: 0).trimStart()
        val rawTime = timeToken.find(afterDate)
        val body = afterDate.substring(rawTime?.value?.length ?: 0).trimStart()
        val date = rawDate?.value?.let(::parseDate)
        val time = rawTime?.value?.let(::parseTime)
        val localDateTime = if (date != null && time != null) date.atTime(time) else null
        val occurredAt = localDateTime?.let { local ->
            zone.rules.getValidOffsets(local).singleOrNull()?.let { offset ->
                local.toInstant(offset).toEpochMilli()
            }
        }

        val event = eventPattern.find(body)
        val type = event?.let { match ->
            rules[rules.indices.first { match.groups[it + 1] != null }].type
        } ?: EventType.UNKNOWN
        val area = event?.let { body.substring(0, it.range.first).trim().ifEmpty { null } }
        val description = when (event) {
            null -> body.ifEmpty { null }
            else -> body.substring(event.range.last + 1)
                .trimStart { it.isWhitespace() || it in descriptionSeparators }
                .ifEmpty { null }
        }
        val performedBy = when (type) {
            EventType.SYSTEM_ARMED, EventType.SYSTEM_DISARMED -> description
            EventType.DISARMED_AFTER_ALARM -> description
                ?.replaceFirst(Regex("""(?i)^por +"""), "")
            else -> null
        }
        val status = when {
            event == null -> ParseStatus.UNRECOGNIZED
            occurredAt == null || area == null -> ParseStatus.PARTIAL
            else -> ParseStatus.PARSED
        }
        return ParsedSms(
            rawMessage = rawMessage,
            eventDate = date?.toString(),
            eventTime = time?.toString(),
            occurredAt = occurredAt,
            smsTimestamp = smsTimestamp,
            receivedAt = receivedAt,
            area = area,
            eventType = type,
            description = description,
            performedBy = performedBy,
            parseStatus = status,
        )
    }

    private fun parseDate(text: String): LocalDate? = try {
        LocalDate.parse(text, dateFormat)
    } catch (_: DateTimeParseException) {
        null
    }

    private fun parseTime(text: String): LocalTime? = try {
        LocalTime.parse(text, timeFormat)
    } catch (_: DateTimeParseException) {
        null
    }

    private val encodingRepairs = "áéíóúüñÁÉÍÓÚÜÑ".flatMap { letter ->
        val bytes = letter.toString().toByteArray(Charsets.UTF_8)
        listOf(Charsets.ISO_8859_1, charset("windows-1252")).map { mistakenCharset ->
            String(bytes, mistakenCharset) to letter.toString()
        }
    }.distinct()

    private fun readableText(rawMessage: String): String {
        val repaired = encodingRepairs.fold(rawMessage) { text, (mistake, letter) ->
            text.replace(mistake, letter)
        }
        return whitespace.replace(Normalizer.normalize(repaired, Normalizer.Form.NFC), " ").trim()
    }
}
