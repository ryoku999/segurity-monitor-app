package com.example.securitymonitor.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.securitymonitor.SecurityMonitorApplication
import java.nio.ByteBuffer
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val app = context.applicationContext as? SecurityMonitorApplication ?: return
        val receivedAt = System.currentTimeMillis()
        val pending = goAsync()
        worker.launch {
            try {
                withTimeout(8_000) {
                    val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                    val first = parts.firstOrNull() ?: return@withTimeout
                    val address = first.originatingAddress
                    if (address == null || parts.any { it.originatingAddress != address }) {
                        return@withTimeout
                    }
                    app.container.repository.ingest(
                        originatingAddress = address,
                        receivedAt = receivedAt,
                        smsTimestamp = first.timestampMillis.takeIf { it > 0 },
                        transportFingerprint = fingerprint(intent),
                    ) {
                        parts.joinToString(separator = "") { it.messageBody.orEmpty() }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                Log.w("SecurityMonitor", "No se pudo procesar una entrega SMS.")
            } finally {
                pending.finish()
            }
        }
    }

    @Suppress("DEPRECATION") // The platform stores its SMS PDUs as an array of binary parts.
    private fun fingerprint(intent: Intent): String? {
        val pdus = intent.extras?.get("pdus") as? Array<*> ?: return null
        if (pdus.isEmpty()) return null
        val digest = MessageDigest.getInstance("SHA-256")
        for (part in pdus) {
            val bytes = part as? ByteArray ?: return null
            digest.update(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(bytes.size).array())
            digest.update(bytes)
        }
        return digest.digest().joinToString(separator = "") { "%02x".format(it) }
    }

    private companion object {
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
