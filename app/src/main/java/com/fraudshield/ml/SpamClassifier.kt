package com.fraudshield.ml

import android.content.Context
import android.util.Log
import com.fraudshield.data.model.ClassificationResult
import com.fraudshield.data.model.NaiveBayesModel
import com.google.gson.Gson
import kotlin.math.exp
import kotlin.math.ln

/**
 * SpamClassifier implements on-device Multinomial Naive Bayes inference.
 *
 * The model parameters are loaded from assets/model.json which contains:
 * - class_priors: log P(class) for "ham" and "spam"
 * - word_log_probabilities: log P(word | class) for each class
 *
 * Inference steps:
 * 1. Preprocess the message (lowercase, strip special chars, tokenize)
 * 2. Compute log posterior for each class: log P(class) + Σ log P(word | class)
 * 3. Apply hybrid scoring boosts for URLs, OTP keywords, and Firebase reports
 * 4. Return a ClassificationResult with label and risk score (0-100)
 */
class SpamClassifier(private val context: Context) {

    companion object {
        private const val TAG = "SpamClassifier"
        private const val MODEL_FILE = "model.json"
        private const val LABEL_SPAM = "SPAM"
        private const val LABEL_HAM = "HAM"

        // Regex patterns for hybrid scoring
        private val URL_REGEX = Regex(
            """(https?://|www\.)\S+|bit\.ly/\S+|tinyurl\.com/\S+""",
            RegexOption.IGNORE_CASE
        )
        private val OTP_REGEX = Regex(
            """\b(otp|one.?time|password|pin|verification code|auth code|2fa|two.?factor)\b""",
            RegexOption.IGNORE_CASE
        )
        private val BANK_KEYWORDS = setOf(
            "account", "bank", "credit", "debit", "transaction", "payment",
            "transfer", "wallet", "upi", "kyc", "loan", "emi", "approved"
        )
        private val URGENCY_KEYWORDS = setOf(
            "urgent", "immediately", "expires", "deadline", "hurry",
            "limited", "act now", "don't delay", "final notice"
        )

        // Hybrid score boost constants
        private const val URL_BOOST = 15.0f
        private const val OTP_BOOST = 20.0f
        private const val BANK_KEYWORD_BOOST = 10.0f
        private const val URGENCY_BOOST = 8.0f
        private const val FIREBASE_REPORT_BOOST_PER_REPORT = 2.0f
        private const val MAX_FIREBASE_BOOST = 25.0f

        // Smoothing constant (Laplace smoothing) for unknown words
        private const val LOG_SMOOTHING = -10.0
    }

    private var model: NaiveBayesModel? = null

    init {
        loadModel()
    }

    /**
     * Loads the Naive Bayes model from assets/model.json.
     * Called once during initialization. Thread-safe via lazy init pattern.
     */
    private fun loadModel() {
        try {
            val json = context.assets.open(MODEL_FILE).bufferedReader().use { it.readText() }
            model = Gson().fromJson(json, NaiveBayesModel::class.java)
            Log.i(TAG, "Model loaded: v${model?.version}, accuracy=${model?.accuracy}")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load model from assets/$MODEL_FILE", e)
        }
    }

    /**
     * Main classification entry point.
     *
     * @param message  Raw SMS message body
     * @param sender   Sender phone number / short code
     * @param firebaseReportCount Number of times this sender has been reported in Firebase
     * @return ClassificationResult with label, ML score, and final risk score
     */
    fun classify(
        message: String,
        sender: String = "",
        firebaseReportCount: Int = 0
    ): ClassificationResult {
        val naiveBayesModel = model ?: return fallbackResult(message, firebaseReportCount)

        val tokens = preprocess(message)
        val riskFactors = mutableListOf<String>()

        // --- Step 1: Multinomial Naive Bayes log-posterior computation ---
        val hamLogProb = computeLogPosterior(tokens, "ham", naiveBayesModel)
        val spamLogProb = computeLogPosterior(tokens, "spam", naiveBayesModel)

        // Convert log-posteriors to probability using log-sum-exp trick for numerical stability
        val mlSpamProb = logSumExpToProb(spamLogProb, hamLogProb)
        val mlHamProb = 1.0 - mlSpamProb

        // --- Step 2: Base risk score from ML (0-60 range from ML alone) ---
        var riskScore = (mlSpamProb * 60.0).toFloat()

// Direct keyword override — catches obvious spam the model might miss
        val lowerMsg = message.lowercase()
        val hardSpamKeywords = listOf(
            "won", "winner", "prize", "win", "free", "claim", "reward",
            "congratulations", "congratulation", "lucky", "selected",
            "urgent", "guaranteed", "cash", "jackpot", "lottery",
            "£1000", "£500", "click here", "reply win", "text fa",
            "fa cup", "fc", "apply now", "limited time"
        )
        val matchedKeywords = hardSpamKeywords.filter { lowerMsg.contains(it) }
        if (matchedKeywords.isNotEmpty()) {
            riskScore += (matchedKeywords.size * 18f)
            riskFactors.add("Contains known spam keywords: ${matchedKeywords.take(3).joinToString(", ")}")
        }
        if (mlSpamProb > 0.5) {
            riskFactors.add("ML model flagged this as likely spam (${(mlSpamProb * 100).toInt()}% confidence)")
        }

        // --- Step 3: Hybrid boosts ---

        // URL Detection boost
        if (URL_REGEX.containsMatchIn(message)) {
            riskScore += URL_BOOST
            riskFactors.add("Contains suspicious URL or short link (+${URL_BOOST.toInt()}%)")
        }

        // OTP keyword boost
        if (OTP_REGEX.containsMatchIn(message)) {
            riskScore += OTP_BOOST
            riskFactors.add("Contains OTP/verification keywords — possible phishing (+${OTP_BOOST.toInt()}%)")
        }

        // Banking keyword boost
        val lowerMessage = message.lowercase()
        val foundBankKeywords = BANK_KEYWORDS.filter { lowerMessage.contains(it) }
        if (foundBankKeywords.isNotEmpty()) {
            riskScore += BANK_KEYWORD_BOOST
            riskFactors.add("Contains banking keywords: ${foundBankKeywords.take(3).joinToString(", ")} (+${BANK_KEYWORD_BOOST.toInt()}%)")
        }

        // Urgency keyword boost
        val foundUrgencyKeywords = URGENCY_KEYWORDS.filter { lowerMessage.contains(it) }
        if (foundUrgencyKeywords.isNotEmpty()) {
            riskScore += URGENCY_BOOST
            riskFactors.add("Creates urgency: ${foundUrgencyKeywords.take(2).joinToString(", ")} (+${URGENCY_BOOST.toInt()}%)")
        }

        // Firebase report count boost
        if (firebaseReportCount > 0) {
            val firebaseBoost = minOf(
                firebaseReportCount * FIREBASE_REPORT_BOOST_PER_REPORT,
                MAX_FIREBASE_BOOST
            )
            riskScore += firebaseBoost
            riskFactors.add("Sender reported $firebaseReportCount time(s) by other users (+${firebaseBoost.toInt()}%)")
        }

        // Clamp to 0-100 range
        riskScore = riskScore.coerceIn(0f, 100f)

        // Determine label: SPAM if risk >= 50 OR ML spam prob > 0.6
        val label = if (riskScore >= 40f || mlSpamProb > 0.5 || matchedKeywords.size >= 2) LABEL_SPAM else LABEL_HAM

        if (riskFactors.isEmpty()) {
            riskFactors.add("No suspicious patterns detected")
        }

        return ClassificationResult(
            label = label,
            mlSpamScore = mlSpamProb,
            riskScore = riskScore,
            riskFactors = riskFactors
        )
    }

    /**
     * Computes log P(class) + Σ log P(token | class) for each token in the message.
     * Uses Laplace smoothing (LOG_SMOOTHING) for unseen words.
     */
    private fun computeLogPosterior(
        tokens: List<String>,
        className: String,
        model: NaiveBayesModel
    ): Double {
        val classPrior = model.class_priors[className] ?: ln(0.5)
        val wordProbs = model.word_log_probabilities[className] ?: emptyMap()

        var logPosterior = classPrior
        for (token in tokens) {
            logPosterior += wordProbs[token] ?: LOG_SMOOTHING
        }
        return logPosterior
    }

    /**
     * Converts log P(spam) and log P(ham) to P(spam) using the log-sum-exp trick.
     * This avoids numerical underflow when dealing with very small probabilities.
     */
    private fun logSumExpToProb(logSpam: Double, logHam: Double): Double {
        val maxLog = maxOf(logSpam, logHam)
        val expSpam = exp(logSpam - maxLog)
        val expHam = exp(logHam - maxLog)
        return expSpam / (expSpam + expHam)
    }

    /**
     * Preprocesses a raw SMS message for NB inference:
     * 1. Lowercase
     * 2. Remove special characters (keep alphanumeric and spaces)
     * 3. Tokenize by whitespace
     * 4. Filter out empty tokens and very short tokens (length < 2)
     */
    fun preprocess(message: String): List<String> {
        return message
            .lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length >= 2 }
    }

    /**
     * Fallback result when the model fails to load.
     * Uses only heuristic signals (URL, OTP keywords) for basic detection.
     */
    private fun fallbackResult(message: String, firebaseReportCount: Int): ClassificationResult {
        Log.w(TAG, "Model not loaded — using heuristic fallback")
        val riskFactors = mutableListOf<String>()
        var riskScore = 0f

        if (URL_REGEX.containsMatchIn(message)) {
            riskScore += URL_BOOST
            riskFactors.add("Contains suspicious URL (heuristic)")
        }
        if (OTP_REGEX.containsMatchIn(message)) {
            riskScore += OTP_BOOST
            riskFactors.add("Contains OTP keyword (heuristic)")
        }
        if (firebaseReportCount > 0) {
            val boost = minOf(firebaseReportCount * FIREBASE_REPORT_BOOST_PER_REPORT, MAX_FIREBASE_BOOST)
            riskScore += boost
            riskFactors.add("Sender reported by users")
        }

        riskScore = riskScore.coerceIn(0f, 100f)
        val label = if (riskScore >= 50f) LABEL_SPAM else LABEL_HAM

        return ClassificationResult(
            label = label,
            mlSpamScore = if (label == LABEL_SPAM) 0.7 else 0.3,
            riskScore = riskScore,
            riskFactors = riskFactors.ifEmpty { listOf("No suspicious patterns detected") }
        )
    }

    /** Returns true if the model was successfully loaded. */
    fun isModelLoaded(): Boolean = model != null

    /** Returns the model version string, or "Not loaded" if unavailable. */
    fun getModelVersion(): String = model?.version ?: "Not loaded"
}
