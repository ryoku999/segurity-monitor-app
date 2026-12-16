package com.example.securitymonitor.domain.model

enum class Severity {
    CRITICAL, HIGH, MEDIUM, INFO, UNKNOWN,
}

enum class EventType(val severity: Severity) {
    ROBBERY_ALARM(Severity.CRITICAL),
    ROBBERY_VERIFIED(Severity.CRITICAL),
    PANIC_ALARM(Severity.CRITICAL),
    INTRUSION_ALARM(Severity.CRITICAL),
    PERIODIC_TEST_FAILED(Severity.HIGH),
    COMMUNICATION_FAILURE(Severity.HIGH),
    DISARMED_AFTER_ALARM(Severity.HIGH),
    ROBBERY_RESTORED(Severity.MEDIUM),
    COMMUNICATION_RESTORED(Severity.INFO),
    SYSTEM_ARMED(Severity.INFO),
    SYSTEM_DISARMED(Severity.INFO),
    UNKNOWN(Severity.UNKNOWN),
}

enum class ParseStatus {
    PARSED, PARTIAL, UNRECOGNIZED,
}

data class ParsedSms(
    val rawMessage: String,
    val eventDate: String?,
    val eventTime: String?,
    val occurredAt: Long?,
    val smsTimestamp: Long?,
    val receivedAt: Long,
    val area: String?,
    val eventType: EventType,
    val description: String?,
    val performedBy: String?,
    val parseStatus: ParseStatus,
) {
    val severity: Severity get() = eventType.severity
}
