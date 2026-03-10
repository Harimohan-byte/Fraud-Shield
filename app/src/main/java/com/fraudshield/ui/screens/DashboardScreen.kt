package com.fraudshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.viewmodel.DashboardStats
import com.fraudshield.viewmodel.FraudShieldViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: FraudShieldViewModel,
    onNavigateToMessages: () -> Unit
) {
    val stats by viewModel.dashboardStats.collectAsStateWithLifecycle()
    val topReported by viewModel.topReportedNumbers.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(BrandBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null,
                                tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("FraudShield", fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground)
                            Text("SMS Protection Active", style = MaterialTheme.typography.labelSmall,
                                color = SafeGreen, fontWeight = FontWeight.Medium)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {

            // ── Hero card ──────────────────────────────────────────────────
            item { HeroBannerCard(stats = stats) }

            // ── Stats row ─────────────────────────────────────────────────
            item {
                SectionHeader(title = "Overview")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatCard(
                        title = "Analyzed",
                        value = stats.totalMessages.toString(),
                        color = BrandBlue,
                        icon = Icons.Filled.Inbox,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Spam",
                        value = stats.spamCount.toString(),
                        subtitle = "${stats.spamPercentage.toInt()}%",
                        color = DangerRed,
                        icon = Icons.Filled.Warning,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        title = "Safe",
                        value = stats.hamCount.toString(),
                        color = SafeGreen,
                        icon = Icons.Filled.CheckCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // ── Spam rate card ────────────────────────────────────────────
            item { SpamRateCard(spamPercentage = stats.spamPercentage) }

            // ── Top senders ───────────────────────────────────────────────
            item {
                SectionHeader(
                    title = "Top Spam Senders",
                    trailing = {
                        TextButton(onClick = onNavigateToMessages,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                            Text("See all", style = MaterialTheme.typography.labelMedium,
                                color = BrandBlue)
                        }
                    }
                )
            }

            if (stats.topSenders.isEmpty()) {
                item {
                    EmptyState(
                        icon = {
                            Icon(Icons.Filled.MarkEmailRead, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp))
                        },
                        title = "All Clear",
                        subtitle = "No spam detected yet. Incoming SMS will be analyzed automatically."
                    )
                }
            } else {
                items(stats.topSenders) { sc ->
                    TopSenderRow(sender = sc.sender, count = sc.count)
                }
            }

            // ── Community reported ────────────────────────────────────────
            if (topReported.isNotEmpty()) {
                item {
                    SectionHeader(title = "Community Reports")
                    Spacer(Modifier.height(10.dp))
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(4.dp)) {
                            topReported.take(5).forEachIndexed { i, r ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("${i + 1}", style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.width(16.dp))
                                        Text(r.number, style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp),
                                        color = DangerRedTint) {
                                        Text("${r.reportCount} reports",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DangerRed, fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }
                                if (i < topReported.size - 1 && i < 4) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ── Model badge ───────────────────────────────────────────────
            item {
                Row(modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center) {
                    Surface(shape = RoundedCornerShape(20.dp),
                        color = if (viewModel.isModelLoaded()) SafeGreenTint else DangerRedTint,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp, if (viewModel.isModelLoaded())
                                SafeGreen.copy(0.3f) else DangerRed.copy(0.3f))) {
                        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape)
                                .background(if (viewModel.isModelLoaded()) SafeGreen else DangerRed))
                            Text(
                                text = if (viewModel.isModelLoaded())
                                    "NB Model v${viewModel.getModelVersion()} · On-device"
                                else "Model not loaded",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (viewModel.isModelLoaded()) SafeGreen else DangerRed,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun HeroBannerCard(stats: DashboardStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(listOf(BrandNavy, Color(0xFF1E3A8A)))
                )
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape)
                        .background(SafeGreenSoft))
                    Text("LIVE PROTECTION", style = MaterialTheme.typography.labelSmall,
                        color = SafeGreenSoft, fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp)
                }
                Text(
                    text = if (stats.spamCount == 0) "Your inbox is clean"
                    else "${stats.spamCount} threat${if (stats.spamCount > 1) "s" else ""} blocked",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    text = "Multinomial Naive Bayes · Firebase crowd intelligence · Real-time",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(0.6f),
                    lineHeight = 18.sp
                )
                if (stats.totalMessages > 0) {
                    LinearProgressIndicator(
                        progress = { (stats.spamPercentage / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                        color = if (stats.spamPercentage > 50) DangerRedSoft else SafeGreenSoft,
                        trackColor = Color.White.copy(0.15f),
                        strokeCap = StrokeCap.Round
                    )
                    Text(
                        text = "${stats.spamPercentage.toInt()}% spam rate across ${stats.totalMessages} messages",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(0.5f)
                    )
                }
            }
        }
    }
}

// Needed for StrokeCap in LinearProgressIndicator
private val StrokeCap = androidx.compose.ui.graphics.StrokeCap

@Composable
private fun SpamRateCard(spamPercentage: Float) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Spam Rate", style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface)
                Text(
                    text = when {
                        spamPercentage >= 60f -> "High — review your messages"
                        spamPercentage >= 30f -> "Moderate spam activity"
                        spamPercentage > 0f  -> "Low — mostly safe"
                        else -> "No messages analyzed yet"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                // Mini bar
                Box(modifier = Modifier.width(160.dp).height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((spamPercentage / 100f).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(riskColor(spamPercentage)))
                }
            }
            RiskScoreIndicator(riskScore = spamPercentage, size = 76.dp)
        }
    }
}

@Composable
private fun TopSenderRow(sender: String, count: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                    .background(DangerRedTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PersonOff, contentDescription = null,
                    tint = DangerRed, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(sender, style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("$count spam message${if (count > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            RiskBadge(prediction = "SPAM", riskScore = 75f)
        }
    }
}