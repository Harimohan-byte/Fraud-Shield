package com.fraudshield.data.model

/**
 * Represents the deserialized structure of model.json stored in assets/.
 * Used by SpamClassifier to load Multinomial Naive Bayes parameters.
 */
data class NaiveBayesModel(
    val class_priors: Map<String, Double>,
    val word_log_probabilities: Map<String, Map<String, Double>>,
    val vocabulary_size: Int,
    val version: String,
    val trained_on: String,
    val accuracy: Double
)

/**
 * Holds the full classification result including the ML score and hybrid risk score.
 */
data class ClassificationResult(
    val label: String,           // "SPAM" or "HAM"
    val mlSpamScore: Double,     // Raw ML posterior probability (0.0-1.0)
    val riskScore: Float,        // Final hybrid risk score (0-100)
    val riskFactors: List<String> // Human-readable explanation of what contributed to the score
)
