package com.fraudshield.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Telephony
import android.telephony.SmsMessage
import android.util.Log
import com.fraudshield.service.SmsProcessingService

/**
 * SmsReceiver — intercepts incoming SMS on real devices.
 *
 * Real-device pitfalls solved here:
 * 1. Handles BOTH SMS_RECEIVED and SMS_DELIVER actions (some OEMs use one or the other)
 * 2. Acquires a WakeLock so the CPU stays on long enough to start the service
 * 3. Falls back to manual PDU parsing if Telephony helper returns null
 * 4. Delegates all heavy work to SmsProcessingService (foreground service)
 *    so Android doesn't kill the work when the screen turns off
 */
class SmsReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "SmsReceiver"
        private const val WAKE_LOCK_TAG = "FraudShield:SmsWakeLock"
        private const val WAKE_LOCK_TIMEOUT_MS = 10_000L  // 10 seconds max
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        // Accept both broadcast types — different OEMs fire different ones
        if (action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION &&
            action != "android.provider.Telephony.SMS_DELIVER") {
            return
        }

        Log.d(TAG, "SMS broadcast received: action=$action")

        // Acquire WakeLock — prevents CPU from sleeping before service starts
        val wakeLock = acquireWakeLock(context)

        try {
            val messages = extractMessages(intent)

            if (messages.isNullOrEmpty()) {
                Log.w(TAG, "No SMS messages extracted from intent")
                return
            }

            // Group multi-part messages by originating address
            val grouped = mutableMapOf<String, StringBuilder>()
            for (sms in messages) {
                val sender = sms.displayOriginatingAddress
                    ?: sms.originatingAddress
                    ?: "Unknown"
                grouped.getOrPut(sender) { StringBuilder() }
                    .append(sms.messageBody ?: "")
            }

            for ((sender, body) in grouped) {
                val messageBody = body.toString().trim()
                if (messageBody.isBlank()) continue

                Log.i(TAG, "SMS from $sender — starting SmsProcessingService")

                val serviceIntent = Intent(context, SmsProcessingService::class.java).apply {
                    putExtra(SmsProcessingService.EXTRA_SENDER, sender)
                    putExtra(SmsProcessingService.EXTRA_MESSAGE, messageBody)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error in SmsReceiver.onReceive", e)
        } finally {
            // Always release the WakeLock
            wakeLock?.let {
                if (it.isHeld) it.release()
            }
        }
    }

    /**
     * Extracts SmsMessage objects from the intent.
     * Tries the Telephony helper first, then falls back to manual PDU parsing.
     * Some Samsung / Xiaomi devices need the manual fallback.
     */
    private fun extractMessages(intent: Intent): Array<SmsMessage>? {
        // Method 1: Standard Telephony helper (works on most devices)
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (!messages.isNullOrEmpty()) return messages

        // Method 2: Manual PDU parsing fallback (required on some OEM ROMs)
        return try {
            val bundle = intent.extras ?: return null
            val pdus = bundle.get("pdus") as? Array<*> ?: return null
            val format = bundle.getString("format")

            pdus.mapNotNull { pdu ->
                pdu as? ByteArray ?: return@mapNotNull null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    SmsMessage.createFromPdu(pdu, format)
                } else {
                    @Suppress("DEPRECATION")
                    SmsMessage.createFromPdu(pdu)
                }
            }.toTypedArray()
        } catch (e: Exception) {
            Log.e(TAG, "PDU fallback parsing failed", e)
            null
        }
    }

    /**
     * Acquires a partial WakeLock timed to 10 seconds.
     * This keeps the CPU running just long enough for startForegroundService()
     * to complete. The service then maintains its own lifecycle.
     */
    private fun acquireWakeLock(context: Context): PowerManager.WakeLock? {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                WAKE_LOCK_TAG
            ).apply {
                acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not acquire WakeLock: ${e.message}")
            null
        }
    }
}