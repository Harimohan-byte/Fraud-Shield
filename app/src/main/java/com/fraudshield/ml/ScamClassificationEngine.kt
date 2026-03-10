package com.fraudshield.ml

import com.fraudshield.data.model.ScamCategory
import java.util.Locale

/**
 * ScamClassificationEngine
 *
 * Hybrid rule-based + extensible ML classifier for categorizing scam messages.
 * Uses keyword pattern matching with support for English and Hindi/Hinglish.
 *
 * Architecture:
 * - Stateless: No side effects, pure classification function
 * - Extensible: Easy to add new categories or integrate ML models
 * - Multi-lingual: Supports transliterated Hindi keywords
 *
 * Future Enhancement:
 * - Replace keyword matching with fine-tuned BERT/DistilBERT model
 * - Add confidence scores per category
 * - Support regional languages (Tamil, Telugu, Bengali, etc.)
 */
class ScamClassificationEngine {

    companion object {
        // Keyword patterns for each scam category
        // Using lowercase for case-insensitive matching

        private val ELECTRICITY_PATTERNS = listOf(
            // English
            "electricity", "electric bill", "power bill", "bijli", "pending bill",
            "disconnect", "power cut", "overdue", "outstanding bill",
            // Hindi/Hinglish
            "bijli bill", "bijli ka bill", "bill jama", "connection cut"
        )

        private val LOTTERY_PATTERNS = listOf(
            // English
            "lottery", "won", "winner", "prize", "congratulations", "jackpot",
            "lucky draw", "bumper prize", "reward", "claim", "inaam",
            // Hindi/Hinglish
            "jeet", "jeete", "inaam jeeta", "lucky winner", "badhai",
            "claim karo", "inam jitna"
        )

        private val BANK_KYC_PATTERNS = listOf(
            // English
            "kyc", "know your customer", "account blocked", "account suspended",
            "verify bank", "update kyc", "deactivated", "bank details",
            "pan card", "aadhar", "verification pending",
            // Hindi/Hinglish
            "khata band", "account band", "verify karo", "update karo",
            "documents upload", "bank se call"
        )

        private val LOAN_PATTERNS = listOf(
            // English
            "loan approved", "instant loan", "low interest", "personal loan",
            "quick loan", "no documents", "easy loan", "credit card",
            "emi", "apply now", "loan offer",
            // Hindi/Hinglish
            "karza", "karz milega", "turant loan", "aasan loan",
            "documents nahi chahiye", "rupay milega"
        )

        private val INVESTMENT_PATTERNS = listOf(
            // English
            "investment", "double money", "guaranteed return", "profit",
            "trading", "earn money", "make money", "bitcoin", "crypto",
            "stock tips", "sureshot", "scheme", "mlm", "network marketing",
            // Hindi/Hinglish
            "paisa dugna", "paisa kamao", "dhan", "munafa pakka",
            "income guarantee", "ghar baithe kamai"
        )

        private val OTP_PATTERNS = listOf(
            // English
            "otp", "one time password", "verification code", "share otp",
            "send otp", "code", "pin", "verify otp", "confirm otp",
            "security code", "2fa", "authentication",
            // Hindi/Hinglish
            "otp bhejo", "otp share karo", "code batao", "password do"
        )

        private val DELIVERY_PATTERNS = listOf(
            // English
            "delivery", "courier", "parcel", "package", "shipment",
            "delivery failed", "address incomplete", "customs charges",
            "redelivery", "tracking", "order",
            // Hindi/Hinglish
            "parcel aaya", "delivery pending", "courier boy", "address galat",
            "saman", "packet", "package deliver"
        )
    }

    /**
     * Classifies a message into a scam category using keyword pattern matching.
     *
     * @param message The SMS message content
     * @param riskScore The overall spam risk score (0-100)
     * @return ScamCategory enum value
     */
    fun classify(message: String, riskScore: Float): ScamCategory {
        val lowerMessage = message.lowercase(Locale.ROOT)

        // Multi-pass scoring: count matches for each category
        val categoryScores = mutableMapOf<ScamCategory, Int>()

        // Score each category based on keyword matches
        categoryScores[ScamCategory.ELECTRICITY_BILL_SCAM] =
            countMatches(lowerMessage, ELECTRICITY_PATTERNS)

        categoryScores[ScamCategory.LOTTERY_PRIZE_SCAM] =
            countMatches(lowerMessage, LOTTERY_PATTERNS)

        categoryScores[ScamCategory.BANK_KYC_SCAM] =
            countMatches(lowerMessage, BANK_KYC_PATTERNS)

        categoryScores[ScamCategory.LOAN_APP_SCAM] =
            countMatches(lowerMessage, LOAN_PATTERNS)

        categoryScores[ScamCategory.INVESTMENT_SCAM] =
            countMatches(lowerMessage, INVESTMENT_PATTERNS)

        categoryScores[ScamCategory.OTP_THEFT_SCAM] =
            countMatches(lowerMessage, OTP_PATTERNS)

        categoryScores[ScamCategory.DELIVERY_SCAM] =
            countMatches(lowerMessage, DELIVERY_PATTERNS)

        // Get the category with the highest score
        val bestMatch = categoryScores.maxByOrNull { it.value }

        // If we have a clear match (at least 1 keyword), return that category
        return if (bestMatch != null && bestMatch.value > 0) {
            bestMatch.key
        } else if (riskScore >= 50f) {
            // If high risk but no specific pattern, mark as unknown scam
            ScamCategory.UNKNOWN_SCAM
        } else {
            // Low risk, no pattern match
            ScamCategory.UNKNOWN_SCAM
        }
    }

    /**
     * Counts how many patterns from the list are present in the message.
     * Uses substring matching (not whole word) for flexibility with Hinglish.
     */
    private fun countMatches(message: String, patterns: List<String>): Int {
        return patterns.count { pattern ->
            message.contains(pattern, ignoreCase = true)
        }
    }

    /**
     * Extracts matched keywords for explainability.
     * Returns up to 3 matched keywords for display in UI.
     */
    fun getMatchedKeywords(message: String, category: ScamCategory): List<String> {
        val lowerMessage = message.lowercase(Locale.ROOT)

        val patterns = when (category) {
            ScamCategory.ELECTRICITY_BILL_SCAM -> ELECTRICITY_PATTERNS
            ScamCategory.LOTTERY_PRIZE_SCAM -> LOTTERY_PATTERNS
            ScamCategory.BANK_KYC_SCAM -> BANK_KYC_PATTERNS
            ScamCategory.LOAN_APP_SCAM -> LOAN_PATTERNS
            ScamCategory.INVESTMENT_SCAM -> INVESTMENT_PATTERNS
            ScamCategory.OTP_THEFT_SCAM -> OTP_PATTERNS
            ScamCategory.DELIVERY_SCAM -> DELIVERY_PATTERNS
            ScamCategory.UNKNOWN_SCAM -> emptyList()
        }

        return patterns
            .filter { lowerMessage.contains(it, ignoreCase = true) }
            .take(3)
    }
}

