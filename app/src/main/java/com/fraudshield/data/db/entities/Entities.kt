package com.fraudshield.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "flagged_messages")
data class FlaggedMessage(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val sender: String,
    val message: String,
    val prediction: String,       // "SPAM" or "HAM"
    val riskScore: Float,         // 0.0 to 100.0
    val scamCategory: String? = null,  // NEW: Enum name of ScamCategory
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reported_numbers")
data class ReportedNumber(
    @PrimaryKey
    val number: String,
    val reportCount: Int = 0,
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "call_logs")
data class CallLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val callerNumber: String,
    val callerName: String? = null,
    val isBlacklisted: Boolean,
    val riskScore: Float,
    val action: String,          // "BLOCKED", "ALLOWED", "SCREENED"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "blacklisted_numbers")
data class BlacklistedNumber(
    @PrimaryKey
    val number: String,
    val reason: String,          // "USER_REPORTED", "AUTO_SPAM_SMS", "FIREBASE_THRESHOLD"
    val reportCount: Int = 1,
    val addedTimestamp: Long = System.currentTimeMillis(),
    val lastSeenTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "fraud_reports")
data class FraudReport(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val phoneNumber: String,
    val scamCategory: String,    // ScamCategory enum name
    val riskScore: Float,
    val city: String? = null,
    val state: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val syncedToFirebase: Boolean = false
)