package com.fraudshield.data.db.dao

import androidx.room.*
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.data.db.entities.ReportedNumber
import com.fraudshield.data.db.entities.CallLog
import com.fraudshield.data.db.entities.BlacklistedNumber
import kotlinx.coroutines.flow.Flow
import com.fraudshield.data.db.entities.FraudReport

@Dao
interface FlaggedMessageDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFlaggedMessage(message: FlaggedMessage): Long

    @Query("SELECT * FROM flagged_messages ORDER BY timestamp DESC")
    fun getAllFlaggedMessages(): Flow<List<FlaggedMessage>>

    @Query("SELECT * FROM flagged_messages WHERE id = :id")
    suspend fun getMessageById(id: Long): FlaggedMessage?

    @Query("SELECT COUNT(*) FROM flagged_messages")
    fun getTotalFlaggedCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM flagged_messages WHERE prediction = 'SPAM'")
    fun getSpamCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM flagged_messages WHERE prediction = 'HAM'")
    fun getHamCount(): Flow<Int>

    @Query("DELETE FROM flagged_messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)

    @Query("DELETE FROM flagged_messages")
    suspend fun deleteAllMessages()

    @Query(
        """
        SELECT sender, COUNT(*) as count 
        FROM flagged_messages 
        WHERE prediction = 'SPAM' 
        GROUP BY sender 
        ORDER BY count DESC 
        LIMIT 5
        """
    )
    fun getTopSpamSenders(): Flow<List<SenderCount>>
}

data class SenderCount(
    val sender: String,
    val count: Int
)

@Dao
interface ReportedNumberDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateReportedNumber(number: ReportedNumber)

    @Query("SELECT * FROM reported_numbers ORDER BY reportCount DESC")
    fun getAllReportedNumbers(): Flow<List<ReportedNumber>>

    @Query("SELECT * FROM reported_numbers WHERE number = :number")
    suspend fun getReportedNumber(number: String): ReportedNumber?

    @Query("UPDATE reported_numbers SET reportCount = reportCount + 1, lastUpdated = :timestamp WHERE number = :number")
    suspend fun incrementReportCount(number: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM reported_numbers ORDER BY reportCount DESC LIMIT 5")
    fun getTopReportedNumbers(): Flow<List<ReportedNumber>>

    @Query("SELECT reportCount FROM reported_numbers WHERE number = :number")
    suspend fun getReportCountForNumber(number: String): Int?
}

@Dao
interface CallLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCallLog(log: CallLog): Long

    @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
    fun getAllCallLogs(): Flow<List<CallLog>>

    @Query("SELECT * FROM call_logs WHERE isBlacklisted = 1 ORDER BY timestamp DESC")
    fun getBlockedCalls(): Flow<List<CallLog>>

    @Query("SELECT COUNT(*) FROM call_logs WHERE isBlacklisted = 1")
    fun getBlockedCallCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM call_logs")
    fun getTotalCallCount(): Flow<Int>

    @Query("DELETE FROM call_logs WHERE id = :id")
    suspend fun deleteCallLog(id: Long)

    @Query("DELETE FROM call_logs")
    suspend fun clearAllLogs()
}

@Dao
interface BlacklistDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addToBlacklist(number: BlacklistedNumber)

    @Query("SELECT * FROM blacklisted_numbers WHERE number = :number")
    suspend fun isNumberBlacklisted(number: String): BlacklistedNumber?

    @Query("SELECT * FROM blacklisted_numbers ORDER BY lastSeenTimestamp DESC")
    fun getAllBlacklistedNumbers(): Flow<List<BlacklistedNumber>>

    @Query("SELECT COUNT(*) FROM blacklisted_numbers")
    fun getBlacklistCount(): Flow<Int>

    @Query("DELETE FROM blacklisted_numbers WHERE number = :number")
    suspend fun removeFromBlacklist(number: String)

    @Query("UPDATE blacklisted_numbers SET reportCount = reportCount + 1, lastSeenTimestamp = :timestamp WHERE number = :number")
    suspend fun incrementBlacklistCount(number: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM blacklisted_numbers WHERE reason = 'USER_REPORTED' ORDER BY addedTimestamp DESC")
    fun getUserReportedNumbers(): Flow<List<BlacklistedNumber>>
}

@Dao
interface FraudReportDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFraudReport(report: FraudReport): Long

    @Query("SELECT * FROM fraud_reports WHERE syncedToFirebase = 0")
    suspend fun getUnsyncedReports(): List<FraudReport>

    @Query("UPDATE fraud_reports SET syncedToFirebase = 1 WHERE id = :id")
    suspend fun markAsSynced(id: Long)

    @Query("SELECT * FROM fraud_reports ORDER BY timestamp DESC LIMIT 100")
    fun getRecentReports(): Flow<List<FraudReport>>

    @Query("SELECT scamCategory, COUNT(*) as count FROM fraud_reports GROUP BY scamCategory ORDER BY count DESC")
    suspend fun getCategoryDistribution(): List<CategoryCount>

    @Query("SELECT city, COUNT(*) as count FROM fraud_reports WHERE city IS NOT NULL GROUP BY city ORDER BY count DESC LIMIT 10")
    suspend fun getTopCities(): List<CityCount>

    @Query("SELECT COUNT(*) FROM fraud_reports")
    fun getTotalReportsCount(): Flow<Int>
}

// Data classes for aggregations
data class CategoryCount(val scamCategory: String, val count: Int)
data class CityCount(val city: String, val count: Int)