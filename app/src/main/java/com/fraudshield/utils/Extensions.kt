package com.fraudshield.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats a Unix epoch timestamp to a human-readable date string.
 */
fun Long.toFormattedDate(): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(this))
}

/**
 * Returns a short time string (e.g., "2:34 PM") for a timestamp.
 */
fun Long.toShortTime(): String {
    val sdf = SimpleDateFormat("hh:mm a", Locale.getDefault())
    return sdf.format(Date(this))
}

/**
 * Truncates a message to a maximum number of characters, appending "..." if truncated.
 */
fun String.truncate(maxLength: Int = 80): String {
    return if (length <= maxLength) this else "${take(maxLength)}..."
}

/**
 * Normalizes a phone number for display (strips country code prefix if known).
 */
fun String.normalizePhoneNumber(): String {
    return trim().replace(Regex("[^+\\d]"), "")
}

/**
 * Returns a risk level label based on a 0-100 float score.
 */
fun Float.toRiskLevel(): String = when {
    this >= 80f -> "Critical"
    this >= 60f -> "High"
    this >= 40f -> "Medium"
    this >= 20f -> "Low"
    else -> "Minimal"
}

/**
 * Returns true if this score should be classified as SPAM based on threshold.
 */
fun Float.isSpamRisk(): Boolean = this >= 50f
