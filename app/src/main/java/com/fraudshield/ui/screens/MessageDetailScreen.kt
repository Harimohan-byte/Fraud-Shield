package com.fraudshield.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.utils.toFormattedDate
import com.fraudshield.viewmodel.FraudShieldViewModel
import com.fraudshield.viewmodel.UiEvent
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.data.model.toColor
import com.fraudshield.data.model.toContainerColor
import com.fraudshield.ui.components.ScamCategoryBadge
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageDetailScreen(
    viewModel: FraudShieldViewModel,
    onNavigateBack: () -> Unit
) {
    val message by viewModel.selectedMessage.collectAsStateWithLifecycle()
    val uiEvent  by viewModel.uiEvent.collectAsStateWithLifecycle()

    var showReportDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiEvent) {
        when (val e = uiEvent) {
            is UiEvent.Success -> { snackbarHostState.showSnackbar(e.message); viewModel.clearUiEvent() }
            is UiEvent.Error   -> { snackbarHostState.showSnackbar("Error: ${e.message}"); viewModel.clearUiEvent() }
            else -> {}
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Message Detail", fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }, enabled = message != null) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.error)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = { if (message != null) DetailBottomBar(message!!, onReport = { showReportDialog = true }) },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->

        if (message == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Message not found", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val msg = message!!
            val isSpam = msg.prediction == "SPAM"
            val reasons = remember(msg.id) {
                extractRiskReasons(msg.message, msg.riskScore, msg.prediction)
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // ── Verdict Hero ──────────────────────────────────────────
                VerdictHero(msg = msg, isSpam = isSpam)

                // ── Message Body ──────────────────────────────────────────
                DetailSection(title = "Message Content") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(16.dp),
                            lineHeight = 22.sp
                        )
                    }
                }
                // ── NEW: Scam Category Details ────────────────────────────
                val scamCategory = msg.scamCategory?.let { ScamCategory.fromString(it) }
                if (scamCategory != null) {
                    DetailSection(title = "Scam Type Identified") {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = scamCategory.severity.toContainerColor()
                            ),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp, scamCategory.severity.toColor().copy(0.3f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = null,
                                        tint = scamCategory.severity.toColor(),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = scamCategory.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = scamCategory.severity.toColor()
                                    )
                                }
                                Text(
                                    text = scamCategory.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scamCategory.severity.toColor().copy(0.8f),
                                    lineHeight = 18.sp
                                )
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 6.dp),
                                    color = scamCategory.severity.toColor().copy(0.2f)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Severity:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = scamCategory.severity.toColor()
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = scamCategory.severity.toColor().copy(0.15f)
                                    ) {
                                        Text(
                                            text = scamCategory.severity.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = scamCategory.severity.toColor(),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                // ── Why Is This Risky? ← KEY SECTION ─────────────────────
                if (reasons.isNotEmpty()) {
                    DetailSection(
                        title = if (isSpam) "Why is this risky?" else "Safety Check"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            reasons.forEach { reason ->
                                RiskReasonCard(reason = reason)
                            }
                        }
                    }
                }

                // ── Score Breakdown ───────────────────────────────────────
                DetailSection(title = "Risk Score Breakdown") {
                    ScoreBreakdownCard(msg = msg, isSpam = isSpam)
                }

                // ── Sender ────────────────────────────────────────────────
                DetailSection(title = "Sender Information") {
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("From", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(msg.sender, style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface)
                            }
                            Column(horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Received", style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(msg.timestamp.toFormattedDate(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(90.dp))
            }
        }
    }

    // ── Dialogs ───────────────────────────────────────────────────────────────
    if (showReportDialog && message != null) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            icon = { Icon(Icons.Filled.Flag, contentDescription = null, tint = DangerRed) },
            title = { Text("Report Number", fontWeight = FontWeight.Bold) },
            text = {
                Text("Report ${message!!.sender} to the community?\n\n" +
                        "Only the phone number is shared — your message content stays private.",
                    style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp)
            },
            confirmButton = {
                Button(onClick = { viewModel.reportNumber(message!!.sender); showReportDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)) {
                    Text("Report", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteDialog && message != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = { Icon(Icons.Filled.Delete, contentDescription = null,
                tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Message", fontWeight = FontWeight.Bold) },
            text = { Text("Remove this message from your local log? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteMessage(message!!.id); showDeleteDialog = false; onNavigateBack() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Delete", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun VerdictHero(msg: FlaggedMessage, isSpam: Boolean) {
    val gradientColors = if (isSpam)
        listOf(Color(0xFF1A0A0A), Color(0xFF3B0C0C))
    else
        listOf(Color(0xFF0A1A0A), Color(0xFF0B3010))

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(gradientColors))
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RiskBadge(prediction = msg.prediction, riskScore = msg.riskScore)
                        val scamCategory = msg.scamCategory?.let { ScamCategory.fromString(it) }
                        if (scamCategory != null) {
                            ScamCategoryBadge(category = scamCategory)
                        }
                    }
                    Text(
                        text = if (isSpam) "Spam Detected" else "Message Safe",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = if (isSpam)
                            "This message shows signs of fraud or spam"
                        else
                            "No spam indicators found in this message",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(0.65f),
                        lineHeight = 18.sp
                    )
                }
                RiskScoreIndicator(riskScore = msg.riskScore, size = 88.dp)
            }
        }
    }
}

@Composable
private fun DetailSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader(title = title)
        content()
    }
}

@Composable
private fun ScoreBreakdownCard(msg: FlaggedMessage, isSpam: Boolean) {
    val accentColor = riskColor(msg.riskScore)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Final score row
            Row(modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Final Risk Score", style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Text("${msg.riskScore.toInt()}%", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold, color = accentColor)
            }

            // Progress bar
            Box(modifier = Modifier.fillMaxWidth().height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)) {
                Box(modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth((msg.riskScore / 100f).coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor))
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(0.5f))

            // Threshold explanation
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(8.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (isSpam) DangerRed else SafeGreen))
                Text(
                    text = if (isSpam)
                        "Score ≥ 50% → classified as SPAM"
                    else
                        "Score < 50% → classified as SAFE",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Score scale reference
            Row(modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    Triple("0–39%",  "Minimal",  SafeGreen),
                    Triple("40–59%", "Medium",   WarnOrange),
                    Triple("60–79%", "High",     DangerRedSoft),
                    Triple("80%+",   "Critical", DangerRed)
                ).forEach { (range, label, color) ->
                    val isActive = when (label) {
                        "Minimal"  -> msg.riskScore < 40f
                        "Medium"   -> msg.riskScore in 40f..59f
                        "High"     -> msg.riskScore in 60f..79f
                        else       -> msg.riskScore >= 80f
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(6.dp),
                        color = if (isActive) color.copy(0.15f) else Color.Transparent,
                        border = if (isActive)
                            androidx.compose.foundation.BorderStroke(1.dp, color.copy(0.4f))
                        else null
                    ) {
                        Column(
                            modifier = Modifier.padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall,
                                color = if (isActive) color else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 9.sp)
                            Text(range, style = MaterialTheme.typography.labelSmall,
                                color = (if (isActive) color else MaterialTheme.colorScheme.onSurfaceVariant)
                                    .copy(0.7f),
                                fontSize = 8.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailBottomBar(message: FlaggedMessage, onReport: () -> Unit) {
    Surface(shadowElevation = 12.dp, color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onReport,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Icon(Icons.Filled.Flag, contentDescription = null,
                    modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("Report ${message.sender}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
    }
}