package com.fraudshield.data.model

import androidx.compose.ui.graphics.Color

/**
 * Scam Category Enum
 *
 * Represents different types of fraud/spam messages detected by the system.
 * Each category has associated metadata for UI presentation and severity assessment.
 */
enum class ScamCategory(
    val displayName: String,
    val severity: ScamSeverity,
    val description: String
) {
    ELECTRICITY_BILL_SCAM(
        displayName = "Electricity Bill Scam",
        severity = ScamSeverity.HIGH,
        description = "Fake electricity bill payment demands with urgent threats"
    ),
    LOTTERY_PRIZE_SCAM(
        displayName = "Lottery/Prize Scam",
        severity = ScamSeverity.HIGH,
        description = "False claims of winning lottery, prizes, or rewards"
    ),
    BANK_KYC_SCAM(
        displayName = "Bank KYC Scam",
        severity = ScamSeverity.CRITICAL,
        description = "Fake bank account verification or KYC update requests"
    ),
    LOAN_APP_SCAM(
        displayName = "Loan App Scam",
        severity = ScamSeverity.MEDIUM,
        description = "Predatory loan offers with hidden charges or data theft"
    ),
    INVESTMENT_SCAM(
        displayName = "Investment Scam",
        severity = ScamSeverity.HIGH,
        description = "Fake investment schemes promising unrealistic returns"
    ),
    OTP_THEFT_SCAM(
        displayName = "OTP Theft Scam",
        severity = ScamSeverity.CRITICAL,
        description = "Attempts to steal one-time passwords or verification codes"
    ),
    DELIVERY_SCAM(
        displayName = "Delivery Scam",
        severity = ScamSeverity.MEDIUM,
        description = "Fake delivery notifications or courier service messages"
    ),
    UNKNOWN_SCAM(
        displayName = "Unknown Scam",
        severity = ScamSeverity.LOW,
        description = "Suspicious message not matching known scam patterns"
    );

    companion object {
        fun fromString(value: String?): ScamCategory {
            return values().find { it.name == value } ?: UNKNOWN_SCAM
        }
    }
}

enum class ScamSeverity {
    CRITICAL,  // Immediate financial threat (e.g., OTP theft, bank fraud)
    HIGH,      // High financial risk (e.g., lottery scam, investment fraud)
    MEDIUM,    // Moderate risk (e.g., delivery scam, loan apps)
    LOW        // Suspicious but unclear threat
}

/**
 * Extension function to get UI color based on severity
 */
fun ScamSeverity.toColor(): Color = when (this) {
    ScamSeverity.CRITICAL -> Color(0xFFDC2626) // Red-600
    ScamSeverity.HIGH     -> Color(0xFFEF4444) // Red-500
    ScamSeverity.MEDIUM   -> Color(0xFFF59E0B) // Amber-500
    ScamSeverity.LOW      -> Color(0xFFFBBF24) // Amber-400
}

fun ScamSeverity.toContainerColor(): Color = when (this) {
    ScamSeverity.CRITICAL -> Color(0xFFFEE2E2) // Red-100
    ScamSeverity.HIGH     -> Color(0xFFFEF2F2) // Red-50
    ScamSeverity.MEDIUM   -> Color(0xFFFFFBEB) // Amber-50
    ScamSeverity.LOW      -> Color(0xFFFEFCE8) // Amber-25
}


