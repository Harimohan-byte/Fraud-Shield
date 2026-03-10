package com.fraudshield.call

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import androidx.annotation.RequiresApi
import com.fraudshield.data.db.FraudShieldDatabase
import com.fraudshield.data.db.entities.BlacklistedNumber
import com.fraudshield.data.db.entities.CallLog
import com.fraudshield.repository.FirebaseRepository
import com.fraudshield.utils.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/**
 * CallScreeningService identifies and blocks spam calls on Android 10+.
 *
 * Flow:
 * 1. Incoming call triggers onScreenCall()
 * 2. Extract phone number
 * 3. Check local blacklist (Room)
 * 4. Check Firebase community reports (network call)
 * 5. Auto-blacklist if Firebase reports ≥ 5
 * 6. Block or allow call + log to Room + fire notification
 */
@RequiresApi(Build.VERSION_CODES.N)
class CallScreeningServiceImpl : CallScreeningService() {

    companion object {
        private const val TAG = "CallScreening"
        private const val FIREBASE_BLOCK_THRESHOLD = 5  // Auto-block after 5 community reports
    }

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    override fun onScreenCall(callDetails: Call.Details) {
        val phoneNumber = callDetails.handle?.schemeSpecificPart ?: run {
            Log.w(TAG, "Call has no phone number")
            respondToCall(callDetails, allowCall())
            return
        }

        Log.i(TAG, "📞 INCOMING CALL from: $phoneNumber")

        serviceScope.launch {
            try {
                val db = FraudShieldDatabase.getDatabase(applicationContext)
                val firebaseRepo = FirebaseRepository()

                // 1. Check local blacklist (instant)
                val blacklisted = db.blacklistDao().isNumberBlacklisted(phoneNumber)
                if (blacklisted != null) {
                    Log.i(TAG, "🚫 Locally blacklisted: $phoneNumber (${blacklisted.reason})")
                    blockCall(phoneNumber, blacklisted.reason, 100f, db, callDetails)
                    return@launch
                }

                // 2. Check Firebase community reports (network call)
                val firebaseReports = try {
                    firebaseRepo.getReportCount(phoneNumber) ?: 0
                } catch (e: Exception) {
                    Log.w(TAG, "Firebase check failed: ${e.message}")
                    0
                }

                Log.d(TAG, "Firebase reports for $phoneNumber: $firebaseReports")

                // 3. Auto-blacklist if Firebase reports exceed threshold
                if (firebaseReports >= FIREBASE_BLOCK_THRESHOLD) {
                    Log.i(TAG, "🚫 Auto-blacklisting $phoneNumber ($firebaseReports Firebase reports)")

                    // Add to local blacklist for future instant blocking
                    db.blacklistDao().addToBlacklist(
                        BlacklistedNumber(
                            number = phoneNumber,
                            reason = "FIREBASE_THRESHOLD",
                            reportCount = firebaseReports,
                            addedTimestamp = System.currentTimeMillis()
                        )
                    )

                    blockCall(
                        phoneNumber,
                        "Community reported ($firebaseReports reports)",
                        90f,
                        db,
                        callDetails
                    )
                    return@launch
                }

                // 4. Allow call but flag if suspicious (1-4 reports)
                val riskScore = (firebaseReports * 15f).coerceIn(0f, 60f)
                allowCall(phoneNumber, firebaseReports, riskScore, db, callDetails)

            } catch (e: Exception) {
                Log.e(TAG, "Error screening call from $phoneNumber", e)
                // On error, allow the call (fail-safe)
                withContext(Dispatchers.Main) {
                    respondToCall(callDetails, allowCall())
                }
            }
        }
    }

    /**
     * Blocks the call and logs it
     */
    private suspend fun blockCall(
        number: String,
        reason: String,
        riskScore: Float,
        db: FraudShieldDatabase,
        callDetails: Call.Details
    ) {
        // Log to Room database
        db.callLogDao().insertCallLog(
            CallLog(
                callerNumber = number,
                callerName = callDetails.callerDisplayName,
                isBlacklisted = true,
                riskScore = riskScore,
                action = "BLOCKED",
                timestamp = System.currentTimeMillis()
            )
        )

        // Fire notification on main thread
        withContext(Dispatchers.Main) {
            NotificationHelper.showCallBlockedNotification(
                context = applicationContext,
                callerNumber = number,
                reason = reason
            )
        }

        // Send block response to Android system
        withContext(Dispatchers.Main) {
            respondToCall(callDetails, blockCall())
        }

        Log.i(TAG, "✋ BLOCKED call from $number — $reason (risk: ${riskScore.toInt()}%)")
    }

    /**
     * Allows the call and logs it
     */
    private suspend fun allowCall(
        number: String,
        firebaseReports: Int,
        riskScore: Float,
        db: FraudShieldDatabase,
        callDetails: Call.Details
    ) {
        // Log to Room database
        db.callLogDao().insertCallLog(
            CallLog(
                callerNumber = number,
                callerName = callDetails.callerDisplayName,
                isBlacklisted = false,
                riskScore = riskScore,
                action = if (riskScore > 30f) "SCREENED" else "ALLOWED",
                timestamp = System.currentTimeMillis()
            )
        )

        // Show warning notification if suspicious (but not blocked)
        if (firebaseReports in 2..4) {
            withContext(Dispatchers.Main) {
                NotificationHelper.showSuspiciousCallNotification(
                    context = applicationContext,
                    callerNumber = number,
                    firebaseReports = firebaseReports
                )
            }
        }

        // Send allow response to Android system
        withContext(Dispatchers.Main) {
            respondToCall(callDetails, allowCall())
        }

        val status = when {
            riskScore > 30f -> "SCREENED"
            firebaseReports > 0 -> "ALLOWED (${firebaseReports} reports)"
            else -> "ALLOWED"
        }

        Log.i(TAG, "✅ $status: $number (risk: ${riskScore.toInt()}%)")
    }

    /**
     * Builds a CallResponse to allow the call
     */
    private fun allowCall(): CallResponse {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            CallResponse.Builder()
                .setDisallowCall(false)
                .setRejectCall(false)
                .build()
        } else {
            CallResponse.Builder().build()
        }
    }

    /**
     * Builds a CallResponse to block the call
     */
    private fun blockCall(): CallResponse {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            CallResponse.Builder()
                .setDisallowCall(true)
                .setRejectCall(true)
                .setSkipCallLog(false)  // Keep in call log for user review
                .setSkipNotification(false)  // Show notification
                .build()
        } else {
            CallResponse.Builder().build()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Cancel all coroutines when service is destroyed
        serviceJob.cancel()
    }
}