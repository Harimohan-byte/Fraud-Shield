package com.fraudshield.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.fraudshield.data.model.ScamCategory
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import com.fraudshield.repository.FirebaseFraudReport
import com.fraudshield.repository.FirebaseCityHeatmap
import com.fraudshield.repository.FirebaseCategoryCount
import com.fraudshield.repository.FirebaseCityCount

/**
 * FirebaseRepository handles all interaction with Firebase Realtime Database.
 *
 * Privacy note: ONLY phone numbers and report counts are stored.
 * Full message bodies are NEVER uploaded to Firebase.
 *
 * Firebase DB Structure:
 * flagged_numbers/
 *   {sanitizedPhoneNumber}/
 *     reportCount: Int
 *     lastReported: Long (epoch ms)
 */
class FirebaseRepository {

    companion object {
        private const val TAG = "FirebaseRepository"
        private const val NODE_FLAGGED_NUMBERS = "flagged_numbers"
        private const val FIELD_REPORT_COUNT = "reportCount"
        private const val FIELD_LAST_REPORTED = "lastReported"
        private const val TIMEOUT_MS = 5000L
    }

    private val database: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance()
    }

    private val flaggedNumbersRef by lazy {
        database.getReference(NODE_FLAGGED_NUMBERS)
    }

    private val auth = FirebaseAuth.getInstance()

    init {
        // Sign in anonymously if not already signed in
        if (auth.currentUser == null) {
            auth.signInAnonymously()
                .addOnSuccessListener {
                    Log.i(TAG, "✅ Firebase Anonymous Auth successful: ${auth.currentUser?.uid}")
                }
                .addOnFailureListener { e ->
                    Log.e(TAG, "❌ Firebase Anonymous Auth failed", e)
                }
        } else {
            Log.i(TAG, "✅ Already signed in: ${auth.currentUser?.uid}")
        }
    }

    /**
     * Sanitizes a phone number for use as a Firebase key.
     * Firebase keys cannot contain: . $ # [ ] /
     */
    private fun sanitizeKey(phoneNumber: String): String {
        return phoneNumber.replace(Regex("[.\\$#\\[\\]/+\\s]"), "_")
    }

    /**
     * Atomically increments the report count for a phone number using a Firebase Transaction.
     * This ensures concurrent reports from different users are handled correctly.
     *
     * @param phoneNumber The sender's phone number to report
     * @return The new report count after incrementing, or null on failure
     */
    suspend fun reportNumber(phoneNumber: String): Int? {
        // Wait for auth to complete if needed
        if (auth.currentUser == null) {
            try {
                auth.signInAnonymously().await()
            } catch (e: Exception) {
                Log.e(TAG, "Auth failed before reportNumber", e)
                return null
            }
        }

        val safeKey = sanitizeKey(phoneNumber)
        val ref = flaggedNumbersRef.child(safeKey)

        return try {
            withTimeout(TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    ref.runTransaction(object : Transaction.Handler {
                        override fun doTransaction(currentData: MutableData): Transaction.Result {
                            val current = currentData.getValue(ReportedNumberFirebase::class.java)
                            if (current == null) {
                                currentData.value = ReportedNumberFirebase(
                                    reportCount = 1,
                                    lastReported = System.currentTimeMillis()
                                )
                            } else {
                                currentData.value = current.copy(
                                    reportCount = current.reportCount + 1,
                                    lastReported = System.currentTimeMillis()
                                )
                            }
                            return Transaction.success(currentData)
                        }

                        override fun onComplete(
                            error: DatabaseError?,
                            committed: Boolean,
                            snapshot: DataSnapshot?
                        ) {
                            if (error != null || !committed) {
                                Log.e(TAG, "Firebase transaction failed for $phoneNumber: ${error?.message}")
                                continuation.resumeWithException(
                                    Exception(error?.message ?: "Transaction not committed")
                                )
                            } else {
                                val newCount = snapshot
                                    ?.getValue(ReportedNumberFirebase::class.java)
                                    ?.reportCount ?: 1
                                Log.i(TAG, "✅ Reported $phoneNumber, new count: $newCount")
                                continuation.resume(newCount)
                            }
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "reportNumber failed for $phoneNumber", e)
            null
        }
    }

    /**
     * Fetches the current report count for a phone number from Firebase.
     *
     * @param phoneNumber The phone number to look up
     * @return The report count, or null if not found or on error
     */
    suspend fun getReportCount(phoneNumber: String): Int? {
        val safeKey = sanitizeKey(phoneNumber)
        val ref = flaggedNumbersRef.child(safeKey)

        return try {
            withTimeout(TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    ref.addListenerForSingleValueEvent(object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val data = snapshot.getValue(ReportedNumberFirebase::class.java)
                            continuation.resume(data?.reportCount)
                        }

                        override fun onCancelled(error: DatabaseError) {
                            Log.w(TAG, "Firebase read cancelled for $phoneNumber: ${error.message}")
                            continuation.resume(null)
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getReportCount timed out for $phoneNumber: ${e.message}")
            null
        }
    }

    /**
     * Fetches report counts for multiple phone numbers in a single read.
     *
     * @return Map of phone number to report count
     */
    suspend fun getAllReportedNumbers(): Map<String, Int> {
        return try {
            withTimeout(TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    flaggedNumbersRef.addListenerForSingleValueEvent(object : ValueEventListener {
                        override fun onDataChange(snapshot: DataSnapshot) {
                            val result = mutableMapOf<String, Int>()
                            for (child in snapshot.children) {
                                val data = child.getValue(ReportedNumberFirebase::class.java)
                                if (data != null) {
                                    result[child.key ?: ""] = data.reportCount
                                }
                            }
                            continuation.resume(result)
                        }

                        override fun onCancelled(error: DatabaseError) {
                            Log.w(TAG, "getAllReportedNumbers cancelled: ${error.message}")
                            continuation.resume(emptyMap())
                        }
                    })
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "getAllReportedNumbers failed: ${e.message}")
            emptyMap()
        }
    }

    /**
     * Reports fraud incident to Firebase with location data.
     * This powers the heatmap and fraud intelligence features.
     */
    suspend fun reportFraudIncident(
        phoneNumber: String,
        scamCategory: ScamCategory,
        riskScore: Float,
        city: String?,
        state: String?,
        latitude: Double?,
        longitude: Double?
    ): Boolean {
        return try {
            // Wait for auth
            if (auth.currentUser == null) {
                auth.signInAnonymously().await()
            }

            val timestamp = System.currentTimeMillis()
            val fraudReportsRef = database.getReference("fraud_reports")
            val reportId = fraudReportsRef.push().key ?: return false

            val report = mapOf(
                "phoneNumber" to phoneNumber,
                "scamCategory" to scamCategory.name,
                "riskScore" to riskScore,
                "city" to (city ?: "Unknown"),
                "state" to (state ?: "Unknown"),
                "timestamp" to timestamp
            )

            fraudReportsRef.child(reportId).setValue(report).await()

            if (city != null && state != null && latitude != null && longitude != null) {
                updateCityHeatmap(city, state, scamCategory, latitude, longitude)
            }

            Log.i(TAG, "✅ Fraud reported: $phoneNumber ($city) - ${scamCategory.displayName}")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to report fraud incident", e)
            false
        }
    }

    /**
     * Updates aggregated city-level heatmap data.
     * Uses Firebase transactions to handle concurrent updates safely.
     */
    private suspend fun updateCityHeatmap(
        city: String,
        state: String,
        category: ScamCategory,
        latitude: Double,
        longitude: Double
    ) {
        try {
            val cityKey = "${city}_${state}".replace(" ", "_")
            val heatmapRef = database.getReference("city_heatmap").child(cityKey)

            // Run transaction to increment counters atomically
            heatmapRef.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val currentMap = currentData.value as? Map<*, *>

                    if (currentMap == null) {
                        // First report for this city
                        currentData.value = mapOf(
                            "city" to city,
                            "state" to state,
                            "latitude" to latitude,
                            "longitude" to longitude,
                            "totalReports" to 1,
                            "categories" to mapOf(category.name to 1),
                            "lastUpdated" to System.currentTimeMillis()
                        )
                    } else {
                        // Increment existing
                        val totalReports = (currentMap["totalReports"] as? Long ?: 0L) + 1
                        val categories = (currentMap["categories"] as? Map<*, *>)?.toMutableMap()
                            ?: mutableMapOf()
                        val categoryCount = (categories[category.name] as? Long ?: 0L) + 1
                        categories[category.name] = categoryCount

                        currentData.value = mapOf(
                            "city" to city,
                            "state" to state,
                            "latitude" to latitude,
                            "longitude" to longitude,
                            "totalReports" to totalReports,
                            "categories" to categories,
                            "lastUpdated" to System.currentTimeMillis()
                        )
                    }

                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    currentData: DataSnapshot?
                ) {
                    if (error != null) {
                        Log.e(TAG, "Heatmap update failed: ${error.message}")
                    } else if (committed) {
                        Log.i(TAG, "🗺️ Heatmap updated for $city")
                    }
                }
            })

        } catch (e: Exception) {
            Log.e(TAG, "Error updating city heatmap", e)
        }
    }

    /**
     * Firebase data model for a reported number node.
     * Must be a data class with no-arg constructor for Firebase deserialization.
     */
    data class ReportedNumberFirebase(
        val reportCount: Int = 0,
        val lastReported: Long = 0L
    )
    /**
     * Fetches total fraud reports count from Firebase
     */
    suspend fun getTotalFraudReportsFromFirebase(): Int {
        return try {
            val snapshot = database.getReference("fraud_reports")
                .get()
                .await()

            snapshot.childrenCount.toInt()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get total fraud reports", e)
            0
        }
    }

    /**
     * Fetches category distribution from Firebase
     */
    suspend fun getCategoryDistributionFromFirebase(): List<FirebaseCategoryCount> {
        return try {
            val snapshot = database.getReference("fraud_reports")
                .get()
                .await()

            val categoryMap = mutableMapOf<String, Long>()

            for (child in snapshot.children) {
                val report = child.getValue(FirebaseFraudReport::class.java)
                if (report != null) {
                    categoryMap[report.scamCategory] =
                        (categoryMap[report.scamCategory] ?: 0L) + 1
                }
            }

            categoryMap.map { (category, count) ->
                FirebaseCategoryCount(category, count)
            }.sortedByDescending { it.count }

        } catch (e: Exception) {
            Log.e(TAG, "Failed to get category distribution", e)
            emptyList()
        }
    }

    /**
     * Fetches top cities from Firebase heatmap
     */
    suspend fun getTopCitiesFromFirebase(): List<FirebaseCityCount> {
        return try {
            val snapshot = database.getReference("city_heatmap")
                .get()
                .await()

            val cityList = mutableListOf<FirebaseCityCount>()

            for (child in snapshot.children) {
                val heatmap = child.getValue(FirebaseCityHeatmap::class.java)
                if (heatmap != null) {
                    cityList.add(FirebaseCityCount(heatmap.city, heatmap.totalReports))
                }
            }

            cityList.sortedByDescending { it.count }.take(10)

        } catch (e: Exception) {
            Log.e(TAG, "Failed to get top cities", e)
            emptyList()
        }
    }
}