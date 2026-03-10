package com.fraudshield.repository

import android.util.Log
import com.fraudshield.data.db.FraudShieldDatabase
import com.fraudshield.data.db.dao.SenderCount
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.data.db.entities.ReportedNumber
import com.fraudshield.data.db.entities.CallLog
import com.fraudshield.data.db.entities.BlacklistedNumber
import kotlinx.coroutines.flow.Flow
import com.fraudshield.data.db.dao.CategoryCount
import com.fraudshield.data.db.dao.CityCount
/**
 * FraudShieldRepository is the single source of truth for the app.
 * It coordinates between the Room local database and Firebase Realtime Database.
 *
 * All ViewModel interactions go through this class.
 */
class FraudShieldRepository(
    private val database: FraudShieldDatabase,
    private val firebaseRepository: FirebaseRepository = FirebaseRepository()
) {

    companion object {
        private const val TAG = "FraudShieldRepository"
    }

    // ─── Flagged Messages ─────────────────────────────────────────────────────

    fun getAllFlaggedMessages(): Flow<List<FlaggedMessage>> =
        database.flaggedMessageDao().getAllFlaggedMessages()

    suspend fun getMessageById(id: Long): FlaggedMessage? =
        database.flaggedMessageDao().getMessageById(id)

    fun getTotalFlaggedCount(): Flow<Int> =
        database.flaggedMessageDao().getTotalFlaggedCount()

    fun getSpamCount(): Flow<Int> =
        database.flaggedMessageDao().getSpamCount()

    fun getHamCount(): Flow<Int> =
        database.flaggedMessageDao().getHamCount()

    fun getTopSpamSenders(): Flow<List<SenderCount>> =
        database.flaggedMessageDao().getTopSpamSenders()

    suspend fun saveMessage(message: FlaggedMessage): Long =
        database.flaggedMessageDao().insertFlaggedMessage(message)

    suspend fun deleteMessage(id: Long) =
        database.flaggedMessageDao().deleteMessage(id)

    // ─── Reported Numbers ─────────────────────────────────────────────────────

    // ─── Fraud Intelligence ───────────────────────────────────────────────

    fun getTotalFraudReports(): Flow<Int> =
        database.fraudReportDao().getTotalReportsCount()

    suspend fun getCategoryDistribution(): List<CategoryCount> =
        database.fraudReportDao().getCategoryDistribution()

    suspend fun getTopCities(): List<CityCount> =
        database.fraudReportDao().getTopCities()

    fun getAllReportedNumbers(): Flow<List<ReportedNumber>> =
        database.reportedNumberDao().getAllReportedNumbers()

    fun getTopReportedNumbers(): Flow<List<ReportedNumber>> =
        database.reportedNumberDao().getTopReportedNumbers()

    /**
     * Reports a phone number:
     * 1. Atomically increments reportCount in Firebase (transaction)
     * 2. Updates or inserts the number in local Room DB
     *
     * @param phoneNumber The phone number to report
     * @return The new Firebase report count, or null on failure
     */
    suspend fun reportNumber(phoneNumber: String): Result<Int> {
        return try {
            // Firebase transaction increment (privacy: only number is sent, no message)
            val newCount = firebaseRepository.reportNumber(phoneNumber)
                ?: return Result.failure(Exception("Firebase report failed"))

            // Sync to local Room DB
            val existing = database.reportedNumberDao().getReportedNumber(phoneNumber)
            if (existing != null) {
                database.reportedNumberDao().incrementReportCount(
                    number = phoneNumber,
                    timestamp = System.currentTimeMillis()
                )
            } else {
                database.reportedNumberDao().insertOrUpdateReportedNumber(
                    ReportedNumber(
                        number = phoneNumber,
                        reportCount = newCount,
                        lastUpdated = System.currentTimeMillis()
                    )
                )
            }

            Log.i(TAG, "Number $phoneNumber reported. Firebase count: $newCount")
            Result.success(newCount)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to report number $phoneNumber", e)
            Result.failure(e)
        }
    }


    /**
     * Fetches the Firebase report count for a sender.
     * Returns 0 if not found or on any error.
     */
    suspend fun getFirebaseReportCount(phoneNumber: String): Int {
        return try {
            firebaseRepository.getReportCount(phoneNumber) ?: 0
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch Firebase count for $phoneNumber: ${e.message}")
            0
        }
    }

    // ─── Call Logs ────────────────────────────────────────────────────────────

    fun getAllCallLogs(): Flow<List<CallLog>> =
        database.callLogDao().getAllCallLogs()

    fun getTotalCallCount(): Flow<Int> =
        database.callLogDao().getTotalCallCount()

    fun getBlockedCallCount(): Flow<Int> =
        database.callLogDao().getBlockedCallCount()

    // ─── Blacklist ────────────────────────────────────────────────────────────

    fun getAllBlacklistedNumbers(): Flow<List<BlacklistedNumber>> =
        database.blacklistDao().getAllBlacklistedNumbers()

    suspend fun addToBlacklist(number: String, reason: String) {
        database.blacklistDao().addToBlacklist(
            BlacklistedNumber(
                number = number,
                reason = reason,
                addedTimestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeFromBlacklist(number: String) {
        database.blacklistDao().removeFromBlacklist(number)
    }

    suspend fun isNumberBlacklisted(number: String): Boolean {
        return database.blacklistDao().isNumberBlacklisted(number) != null
    }
}
