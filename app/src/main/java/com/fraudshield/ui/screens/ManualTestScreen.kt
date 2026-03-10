package com.fraudshield.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.data.model.ClassificationResult
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.viewmodel.FraudShieldViewModel
import com.fraudshield.viewmodel.UiEvent
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.ml.ScamClassificationEngine

private data class SampleMsg(val text: String, val isSpam: Boolean)

private val SAMPLES = listOf(
    SampleMsg("URGENT: Your account suspended. Verify KYC: http://bit.ly/secure-now", true),
    SampleMsg("Congratulations! You've won £1000. Reply WIN to claim your reward now!", true),
    SampleMsg("Your OTP is 847291. Valid for 10 mins. Do NOT share with anyone.", true),
    SampleMsg("FREE entry to win FA Cup tickets! Text FA to 87121. T&Cs apply.", true),
    SampleMsg("Hey, are you free for lunch today? Let me know!", false),
    SampleMsg("Your parcel will arrive tomorrow between 9am-12pm.", false)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualTestScreen(
    viewModel: FraudShieldViewModel,
    onNavigateBack: () -> Unit
) {
    var messageInput by remember { mutableStateOf("") }
    var senderInput  by remember { mutableStateOf("") }
    val testResult    by viewModel.testResult.collectAsStateWithLifecycle()
    val isClassifying by viewModel.isClassifying.collectAsStateWithLifecycle()
    val uiEvent       by viewModel.uiEvent.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val focusManager      = LocalFocusManager.current

    LaunchedEffect(uiEvent) {
        if (uiEvent is UiEvent.Error) {
            snackbarHostState.showSnackbar((uiEvent as UiEvent.Error).message)
            viewModel.clearUiEvent()
        }
    }

    fun runAnalysis() {
        focusManager.clearFocus()
        viewModel.classifyManualMessage(
            messageText  = messageInput,
            senderHint   = senderInput.ifBlank { "Manual Test" }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier.size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrandBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.BugReport, contentDescription = null,
                                tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                        Text("Analyze Message", fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (testResult != null) {
                        TextButton(onClick = {
                            viewModel.clearTestResult()
                            messageInput = ""; senderInput = ""
                        }) { Text("Clear", color = BrandBlue, fontWeight = FontWeight.SemiBold) }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost   = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(Modifier.height(2.dp))

            // ── Input card ────────────────────────────────────────────────
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = senderInput,
                    onValueChange = { senderInput = it },
                    label = { Text("Sender (optional)") },
                    placeholder = { Text("+44 7700 900123 or SHORT_CODE") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = {
                        Icon(Icons.Filled.Person, contentDescription = null,
                            modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (senderInput.isNotEmpty()) {
                            IconButton(onClick = { senderInput = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear",
                                    modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )

                OutlinedTextField(
                    value = messageInput,
                    onValueChange = { messageInput = it },
                    label = { Text("Message body") },
                    placeholder = { Text("Paste or type the SMS message here...") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 130.dp),
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (messageInput.isNotBlank()) runAnalysis() }
                    ),
                    trailingIcon = {
                        if (messageInput.isNotEmpty()) {
                            IconButton(onClick = { messageInput = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear",
                                    modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                )

                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${messageInput.length} characters",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (messageInput.isNotBlank()) {
                        Text("Press Analyze ↓",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandBlue)
                    }
                }

                Button(
                    onClick = { if (messageInput.isNotBlank()) runAnalysis() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = messageInput.isNotBlank() && !isClassifying,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                    contentPadding = PaddingValues(vertical = 14.dp)
                ) {
                    AnimatedContent(
                        targetState = isClassifying,
                        label = "btnContent"
                    ) { loading ->
                        if (loading) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp),
                                    color = Color.White, strokeWidth = 2.dp)
                                Text("Analyzing...", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Search, contentDescription = null,
                                    modifier = Modifier.size(18.dp))
                                Text("Analyze Message", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }

            // ── Result ────────────────────────────────────────────────────
            AnimatedVisibility(
                visible = testResult != null,
                enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                exit  = slideOutVertically() + fadeOut()
            ) {
                testResult?.let { result ->
                    TestResultSection(
                        result = result,
                        originalMessage = messageInput,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // ── Samples ───────────────────────────────────────────────────
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader(title = "Quick Samples")
                SAMPLES.forEach { sample ->
                    SampleButton(sample = sample, onClick = { messageInput = sample.text })
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun TestResultSection(
    result: ClassificationResult,
    originalMessage: String,
    modifier: Modifier = Modifier
) {
    val isSpam = result.label == "SPAM"
    val reasons = remember(originalMessage) {
        extractRiskReasons(originalMessage, result.riskScore, result.label)
    }
    val accentColor = riskColor(result.riskScore)
    val bgGradient = if (isSpam)
        listOf(Color(0xFF200A0A), Color(0xFF2D0F0F))
    else
        listOf(Color(0xFF0A1A0A), Color(0xFF0C2010))

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {

        SectionHeader(title = "Analysis Result")

        // Verdict card
        Card(
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(bgGradient))
                    .padding(20.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RiskBadge(prediction = result.label, riskScore = result.riskScore)

                            // Show scam category in test results
                            val scamCategory = if (result.label == "SPAM") {
                                val engine = ScamClassificationEngine()
                                engine.classify(originalMessage, result.riskScore)
                            } else null

                            if (scamCategory != null) {
                                ScamCategoryBadge(category = scamCategory)
                            }
                        }
                        Text(
                            text = if (isSpam) "Spam Detected" else "Message is Safe",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            ScorePill(label = "ML Score",
                                value = "${(result.mlSpamScore * 100).toInt()}%",
                                color = accentColor)
                            ScorePill(label = "Risk Score",
                                value = "${result.riskScore.toInt()}%",
                                color = accentColor)
                        }
                    }
                    RiskScoreIndicator(riskScore = result.riskScore, size = 88.dp)
                }
            }
        }

        // Why is this risky?
        if (reasons.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isSpam) "WHY IS THIS SPAM?" else "SAFETY SUMMARY",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.sp
                )
                reasons.forEach { reason ->
                    RiskReasonCard(reason = reason)
                }
            }
        }
    }
}

@Composable
private fun ScorePill(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(label, style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(0.5f), fontSize = 10.sp)
        Text(value, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun SampleButton(sample: SampleMsg, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (sample.isSpam) DangerRed.copy(0.25f)
            else SafeGreen.copy(0.25f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (sample.isSpam) DangerRedTint else SafeGreenTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (sample.isSpam) Icons.Filled.Warning
                    else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = if (sample.isSpam) DangerRed else SafeGreen,
                    modifier = Modifier.size(15.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (sample.isSpam) "Spam example" else "Legitimate example",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sample.isSpam) DangerRed else SafeGreen,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = sample.text.take(60) + if (sample.text.length > 60) "…" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp))
        }
    }
}