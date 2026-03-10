package com.fraudshield.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.fraudshield.data.db.FraudShieldDatabase
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.ml.SpamClassifier
import com.fraudshield.repository.FirebaseRepository
import com.fraudshield.utils.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import com.fraudshield.ml.ScamClassificationEngine
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.utils.LocationHelper

/**
 * SmsProcessingService runs as a foreground service to guarantee
 * SMS classification completes even when the app is in the background
 * or the device is in Doze mode.
 *
 * Android 8+ kills background processes aggressively. By starting
 * a short-lived foreground service we get a guaranteed execution window.
 */
class SmsProcessingService : Service() {

    companion object {
        private const val TAG = "SmsProcessingService"
        const val EXTRA_SENDER = "extra_sender"
        const val EXTRA_MESSAGE = "extra_message"
        private const val FOREGROUND_NOTIFICATION_ID = 9001
        private const val CHANNEL_ID = "fraud_shield_channel"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var jobsInFlight = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundWithNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val sender = intent?.getStringExtra(EXTRA_SENDER) ?: return START_NOT_STICKY
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: return START_NOT_STICKY

        jobsInFlight++
        Log.d(TAG, "Processing SMS from $sender (jobs in flight: $jobsInFlight)")

        serviceScope.launch {
            try {
                processMessage(sender, message)
            } finally {
                jobsInFlight--
                // Stop service when all jobs are done
                if (jobsInFlight <= 0) {
                    Log.d(TAG, "All SMS jobs complete, stopping service")
                    stopSelf(startId)
                }
            }
        }

        // START_REDELIVER_INTENT ensures the intent is redelivered if
        // the service is killed before finishing
        return START_REDELIVER_INTENT
    }

    private suspend fun processMessage(sender: String, messageBody: String) {
        try {
            val db = FraudShieldDatabase.getDatabase(applicationContext)
            val firebaseRepo = FirebaseRepository()

            // 1. Fetch Firebase report count
            val reportCount = try {
                firebaseRepo.getReportCount(sender) ?: 0
            } catch (e: Exception) {
                Log.w(TAG, "Firebase fetch failed for $sender, defaulting to 0")
                0
            }
// 2. Run ML classification
            val classifier = SpamClassifier(applicationContext)
            val result = classifier.classify(
                message = messageBody,
                sender = sender,
                firebaseReportCount = reportCount
            )

// 3. NEW: Classify scam category if spam
            val scamCategory = if (result.label == "SPAM") {
                val scamEngine = ScamClassificationEngine()
                scamEngine.classify(messageBody, result.riskScore)
            } else {
                null
            }

            Log.i(TAG, "Result: sender=$sender label=${result.label} " +
                    "risk=${result.riskScore}% category=${scamCategory?.displayName ?: "N/A"}")

// 4. Save to Room DB with scam category

            db.flaggedMessageDao().insertFlaggedMessage(
                FlaggedMessage(
                    sender = sender,
                    message = messageBody,
                    prediction = result.label,
                    riskScore = result.riskScore,
                    scamCategory = scamCategory?.name,  // NEW: Store category
                    timestamp = System.currentTimeMillis()
                )
            )

            // 5. Auto-blacklist if CRITICAL spam (risk ≥ 75%) or Firebase reports ≥ 5
            if (result.riskScore >= 75f || reportCount >= 5) {
                val existingBlacklist = db.blacklistDao().isNumberBlacklisted(sender)
                if (existingBlacklist == null) {
                    val reason = when {
                        reportCount >= 5 -> "FIREBASE_THRESHOLD"
                        else -> "AUTO_SPAM_SMS"
                    }
                    db.blacklistDao().addToBlacklist(
                        com.fraudshield.data.db.entities.BlacklistedNumber(
                            number = sender,
                            reason = reason,
                            reportCount = reportCount.coerceAtLeast(1),
                            addedTimestamp = System.currentTimeMillis()
                        )
                    )
                    Log.i(TAG, "✋ Auto-blacklisted $sender (reason: $reason)")
                } else {
                    db.blacklistDao().incrementBlacklistCount(sender)
                }
            }

            if (result.riskScore >= 75f && scamCategory != null) {
                try {
                    // Get location (cached, non-blocking, privacy-first)
                    val cityInfo = LocationHelper.getCityFromDevice(applicationContext)

                    // Report to Firebase
                    val firebaseRepo = FirebaseRepository()
                    firebaseRepo.reportFraudIncident(
                        phoneNumber = sender,
                        scamCategory = scamCategory,
                        riskScore = result.riskScore,
                        city = cityInfo?.city,
                        state = cityInfo?.state,
                        latitude = cityInfo?.latitude,
                        longitude = cityInfo?.longitude
                    )

                    Log.i(TAG, "📍 Fraud reported to heatmap: $sender in ${cityInfo?.city ?: "Unknown"}")
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to report to heatmap", e)
                    // Non-critical, continue
                }
            }

            // 6. Fire notification if SPAM
            if (result.label == "SPAM") {
                NotificationHelper.showSpamNotification(
                    context = applicationContext,
                    sender = sender,
                    riskScore = result.riskScore
                )
            }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to process SMS from $sender", e)
        }
    }

    /**
     * Shows a silent foreground notification required by Android 8+
     * to keep the service alive during background processing.
     * This notification is dismissed automatically when the service stops.
     */
    private fun startForegroundWithNotification() {
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("FraudShield")
            .setContentText("Analyzing incoming message...")
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .build()

        startForeground(FOREGROUND_NOTIFICATION_ID, notification)
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "SmsProcessingService destroyed")
    }
}
