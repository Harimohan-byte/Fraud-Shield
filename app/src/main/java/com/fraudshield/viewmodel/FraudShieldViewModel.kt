package com.fraudshield.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.fraudshield.data.db.FraudShieldDatabase
import com.fraudshield.data.db.dao.SenderCount
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.data.db.entities.ReportedNumber
import com.fraudshield.data.db.entities.CallLog
import com.fraudshield.data.db.entities.BlacklistedNumber
import com.fraudshield.data.model.ClassificationResult
import com.fraudshield.ml.SpamClassifier
import com.fraudshield.repository.FraudShieldRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.fraudshield.repository.FirebaseRepository
import com.fraudshield.repository.FirebaseCategoryCount
import com.fraudshield.repository.FirebaseCityCount
data class DashboardStats(
    val totalMessages: Int = 0,
    val spamCount: Int = 0,
    val hamCount: Int = 0,
    val spamPercentage: Float = 0f,
    val topSenders: List<SenderCount> = emptyList()
)

sealed class UiEvent {
    data class Success(val message: String) : UiEvent()
    data class Error(val message: String) : UiEvent()
    object Idle : UiEvent()
}

class FraudShieldViewModel(application: Application) : AndroidViewModel(application) {

    private val db = FraudShieldDatabase.getDatabase(application)
    private val repository = FraudShieldRepository(db)
    private val classifier = SpamClassifier(application)

    // ─── Flagged Messages ─────────────────────────────────────────────────────

    val flaggedMessages: StateFlow<List<FlaggedMessage>> = repository
        .getAllFlaggedMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val spamMessages: StateFlow<List<FlaggedMessage>>
        get() = MutableStateFlow(flaggedMessages.value.filter { it.prediction == "SPAM" })

    // ─── Dashboard Stats ──────────────────────────────────────────────────────

    private val _dashboardStats = MutableStateFlow(DashboardStats())
    val dashboardStats: StateFlow<DashboardStats> = _dashboardStats.asStateFlow()

    // ─── Top Reported Numbers ─────────────────────────────────────────────────

    val topReportedNumbers: StateFlow<List<ReportedNumber>> = repository
        .getTopReportedNumbers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ─── Call Logs & Blacklist ────────────────────────────────────────────────

    val callLogs: StateFlow<List<CallLog>> = repository
        .getAllCallLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ─── Fraud Intelligence (Firebase) ───────────────────────────────────────────

    private val _totalFraudReports = MutableStateFlow(0)
    val totalFraudReports: StateFlow<Int> = _totalFraudReports.asStateFlow()

    private val _categoryDistribution = MutableStateFlow<List<FirebaseCategoryCount>>(emptyList())
    val categoryDistribution: StateFlow<List<FirebaseCategoryCount>> = _categoryDistribution.asStateFlow()

    private val _topCities = MutableStateFlow<List<FirebaseCityCount>>(emptyList())
    val topCities: StateFlow<List<FirebaseCityCount>> = _topCities.asStateFlow()
    val blacklistedNumbers: StateFlow<List<BlacklistedNumber>> = repository
        .getAllBlacklistedNumbers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalCallCount: StateFlow<Int> = repository
        .getTotalCallCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val blockedCallCount: StateFlow<Int> = repository
        .getBlockedCallCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    // ─── Manual Test Screen ───────────────────────────────────────────────────

    private val _testResult = MutableStateFlow<ClassificationResult?>(null)
    val testResult: StateFlow<ClassificationResult?> = _testResult.asStateFlow()

    private val _isClassifying = MutableStateFlow(false)
    val isClassifying: StateFlow<Boolean> = _isClassifying.asStateFlow()

    // ─── UI Events ────────────────────────────────────────────────────────────

    private val _uiEvent = MutableStateFlow<UiEvent>(UiEvent.Idle)
    val uiEvent: StateFlow<UiEvent> = _uiEvent.asStateFlow()

    // ─── Selected Message (for Detail screen) ─────────────────────────────────

    private val _selectedMessage = MutableStateFlow<FlaggedMessage?>(null)
    val selectedMessage: StateFlow<FlaggedMessage?> = _selectedMessage.asStateFlow()

    init {
        observeDashboardStats()
        loadFraudIntelligence()
    }

    /**
     * Observes Room streams and computes dashboard statistics reactively.
     */

    private fun loadFraudIntelligence() {
        viewModelScope.launch {
            try {
                val firebaseRepo = FirebaseRepository()

                // Fetch from Firebase instead of Room
                _totalFraudReports.value = firebaseRepo.getTotalFraudReportsFromFirebase()
                _categoryDistribution.value = firebaseRepo.getCategoryDistributionFromFirebase()
                _topCities.value = firebaseRepo.getTopCitiesFromFirebase()

                Log.i("ViewModel", "✅ Loaded fraud intelligence: ${_totalFraudReports.value} reports")
            } catch (e: Exception) {
                Log.e("ViewModel", "Failed to load fraud intelligence", e)
            }
        }
    }

    /**
     * Manually refresh fraud intelligence data from Firebase
     */
    fun refreshFraudIntelligence() {
        Log.i("ViewModel", "🔄 Manually refreshing fraud intelligence...")
        loadFraudIntelligence()
    }
    private fun observeDashboardStats() {
        viewModelScope.launch {
            repository.getTotalFlaggedCount().collect { total ->
                val current = _dashboardStats.value
                _dashboardStats.value = current.copy(totalMessages = total)
                updateSpamPercentage()
            }
        }
        viewModelScope.launch {
            repository.getSpamCount().collect { spam ->
                val current = _dashboardStats.value
                _dashboardStats.value = current.copy(spamCount = spam)
                updateSpamPercentage()
            }
        }
        viewModelScope.launch {
            repository.getHamCount().collect { ham ->
                val current = _dashboardStats.value
                _dashboardStats.value = current.copy(hamCount = ham)
                updateSpamPercentage()
            }
        }
        viewModelScope.launch {
            repository.getTopSpamSenders().collect { senders ->
                val current = _dashboardStats.value
                _dashboardStats.value = current.copy(topSenders = senders)
            }
        }
    }

    private fun updateSpamPercentage() {
        val stats = _dashboardStats.value
        val pct = if (stats.totalMessages > 0) {
            (stats.spamCount.toFloat() / stats.totalMessages.toFloat()) * 100f
        } else 0f
        _dashboardStats.value = stats.copy(spamPercentage = pct)
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    fun selectMessage(message: FlaggedMessage) {
        _selectedMessage.value = message
    }

    fun loadMessageById(id: Long) {
        viewModelScope.launch {
            _selectedMessage.value = repository.getMessageById(id)
        }
    }

    /**
     * Runs the spam classifier on a manually entered message (Test Screen).
     * Saves the result to Room DB for record-keeping.
     */
    fun classifyManualMessage(messageText: String, senderHint: String = "Manual Test") {
        if (messageText.isBlank()) {
            _uiEvent.value = UiEvent.Error("Please enter a message to analyze")
            return
        }

        viewModelScope.launch {
            _isClassifying.value = true
            _testResult.value = null
            try {
                // Fetch Firebase report count for sender hint
                val reportCount = repository.getFirebaseReportCount(senderHint)

                val result = classifier.classify(
                    message = messageText,
                    sender = senderHint,
                    firebaseReportCount = reportCount
                )
                _testResult.value = result

                // Persist to Room
                val flaggedMessage = FlaggedMessage(
                    sender = senderHint,
                    message = messageText,
                    prediction = result.label,
                    riskScore = result.riskScore,
                    timestamp = System.currentTimeMillis()
                )
                repository.saveMessage(flaggedMessage)

            } catch (e: Exception) {
                _uiEvent.value = UiEvent.Error("Classification failed: ${e.message}")
            } finally {
                _isClassifying.value = false
            }
        }
    }

    /**
     * Reports a phone number to Firebase and updates local Room DB.
     */
    fun reportNumber(phoneNumber: String) {
        viewModelScope.launch {
            val result = repository.reportNumber(phoneNumber)
            result.fold(
                onSuccess = { count ->
                    _uiEvent.value = UiEvent.Success("Number reported successfully (total reports: $count)")
                },
                onFailure = { error ->
                    _uiEvent.value = UiEvent.Error("Failed to report: ${error.message}")
                }
            )
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessage(id)
            if (_selectedMessage.value?.id == id) {
                _selectedMessage.value = null
            }
        }
    }

    fun clearTestResult() {
        _testResult.value = null
    }

    fun clearUiEvent() {
        _uiEvent.value = UiEvent.Idle
    }

    fun isModelLoaded(): Boolean = classifier.isModelLoaded()
    fun getModelVersion(): String = classifier.getModelVersion()

    // ─── Blacklist Management ─────────────────────────────────────────────────

    fun addToBlacklist(number: String, reason: String) {
        viewModelScope.launch {
            repository.addToBlacklist(number, reason)
            _uiEvent.value = UiEvent.Success("$number added to blacklist")
        }
    }

    fun removeFromBlacklist(number: String) {
        viewModelScope.launch {
            repository.removeFromBlacklist(number)
            _uiEvent.value = UiEvent.Success("$number removed from blacklist")
        }
    }
}
