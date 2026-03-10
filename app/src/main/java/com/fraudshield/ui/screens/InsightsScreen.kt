package com.fraudshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.data.model.toColor
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.viewmodel.FraudShieldViewModel
import androidx.compose.material.icons.filled.Refresh
/**
 * InsightsScreen - Decentralized Fraud Intelligence Network
 *
 * Shows crowd-sourced fraud analytics:
 * - Total reports across all users
 * - Most common scam categories
 * - Top affected cities
 * - Trending patterns
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: FraudShieldViewModel,
    onNavigateBack: () -> Unit
) {
    val totalReports by viewModel.totalFraudReports.collectAsStateWithLifecycle()
    val categoryStats by viewModel.categoryDistribution.collectAsStateWithLifecycle()
    val cityStats by viewModel.topCities.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Fraud Intelligence",
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            "Decentralized Network",
                            style = MaterialTheme.typography.labelSmall,
                            color = BrandBlue,
                            fontWeight = FontWeight.Medium
                        )
                    }
                },
                actions = {
                    // Refresh button
                    IconButton(onClick = {
                        viewModel.refreshFraudIntelligence()  // ← NEW
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { /* TODO: Open Heatmap */ }) {
                        Icon(Icons.Filled.Map, contentDescription = "View Heatmap")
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            // ── Hero Banner ───────────────────────────────────────────────
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(0.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1A237E), Color(0xFF283593))
                                )
                            )
                            .padding(24.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(8.dp).clip(CircleShape)
                                        .background(Color(0xFF4CAF50))
                                )
                                Text(
                                    "LIVE INTELLIGENCE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF4CAF50),
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            }
                            Text(
                                "Community Protection Network",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Text(
                                "Crowd-sourced fraud detection powered by ${totalReports} community reports",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(0.7f),
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            // ── Total Reports Stat ────────────────────────────────────────
            item {
                SectionHeader(title = "Network Statistics")
                Spacer(Modifier.height(8.dp))
                StatCard(
                    title = "Total Community Reports",
                    value = totalReports.toString(),
                    subtitle = "Fraud attempts blocked across all users",
                    color = BrandBlue,
                    icon = Icons.Filled.Security
                )
            }

            // ── Category Distribution ─────────────────────────────────────
            if (categoryStats.isNotEmpty()) {
                item {
                    SectionHeader(title = "Scam Categories")
                    Spacer(Modifier.height(8.dp))
                }
                items(categoryStats) { stat ->
                    CategoryStatCard(
                        category = ScamCategory.fromString(stat.scamCategory),
                        count = stat.count.toInt(),  // ← Convert Long to Int
                        percentage = if (totalReports > 0)
                            (stat.count.toFloat() / totalReports * 100f) else 0f
                    )
                }
            }

            // ── Top Cities ────────────────────────────────────────────────
            if (cityStats.isNotEmpty()) {
                item {
                    SectionHeader(title = "Most Affected Cities")
                    Spacer(Modifier.height(8.dp))
                }
                items(cityStats) { city ->
                    CityStatRow(cityName = city.city, reportCount = city.count.toInt())  // ← Convert Long to Int
                }
            }

            // ── Empty State ───────────────────────────────────────────────
            if (totalReports == 0) {
                item {
                    EmptyState(
                        icon = {
                            Icon(
                                Icons.Filled.Insights,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(36.dp)
                            )
                        },
                        title = "Building Intelligence",
                        subtitle = "Report spam messages to contribute to the community protection network"
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CategoryStatCard(
    category: ScamCategory,
    count: Int,
    percentage: Float
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            category.severity.toColor().copy(0.2f)
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    category.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "$count reports • ${percentage.toInt()}% of total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = category.severity.toColor().copy(0.15f)
            ) {
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = category.severity.toColor(),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun CityStatRow(cityName: String, reportCount: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Filled.LocationCity,
                    contentDescription = null,
                    tint = DangerRed,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    cityName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = DangerRedTint
            ) {
                Text(
                    "$reportCount reports",
                    style = MaterialTheme.typography.labelSmall,
                    color = DangerRed,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}


