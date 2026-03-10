package com.fraudshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.data.db.entities.FlaggedMessage
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.utils.toFormattedDate
import com.fraudshield.utils.truncate
import com.fraudshield.viewmodel.FraudShieldViewModel
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.data.model.toColor
import com.fraudshield.ui.components.ScamCategoryBadge
enum class MessageFilter { ALL, SPAM, HAM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlaggedMessagesScreen(
    viewModel: FraudShieldViewModel,
    onNavigateBack: () -> Unit,
    onMessageClick: (FlaggedMessage) -> Unit
) {
    val allMessages by viewModel.flaggedMessages.collectAsStateWithLifecycle()
    var activeFilter by remember { mutableStateOf(MessageFilter.ALL) }

    val filtered = remember(allMessages, activeFilter) {
        when (activeFilter) {
            MessageFilter.ALL  -> allMessages
            MessageFilter.SPAM -> allMessages.filter { it.prediction == "SPAM" }
            MessageFilter.HAM  -> allMessages.filter { it.prediction == "HAM" }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Message Log", fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("${filtered.size} message${if (filtered.size != 1) "s" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {

            // ── Filter tabs ───────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                listOf(
                    Triple(MessageFilter.ALL,  "All",  allMessages.size),
                    Triple(MessageFilter.SPAM, "Spam", allMessages.count { it.prediction == "SPAM" }),
                    Triple(MessageFilter.HAM,  "Safe", allMessages.count { it.prediction == "HAM"  })
                ).forEach { (filter, label, count) ->
                    val selected = activeFilter == filter
                    val accentColor = when (filter) {
                        MessageFilter.SPAM -> DangerRed
                        MessageFilter.HAM  -> SafeGreen
                        else               -> BrandBlue
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface
                            else Color.Transparent)
                            .clickable { activeFilter = filter }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) accentColor
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (count > 0) {
                                Surface(shape = RoundedCornerShape(20.dp),
                                    color = if (selected) accentColor.copy(0.12f)
                                    else Color.Transparent) {
                                    Text(count.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) accentColor
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                EmptyState(
                    icon = {
                        Icon(Icons.Filled.Inbox, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp))
                    },
                    title = when (activeFilter) {
                        MessageFilter.SPAM -> "No Spam Found"
                        MessageFilter.HAM  -> "No Safe Messages"
                        else               -> "No Messages Yet"
                    },
                    subtitle = when (activeFilter) {
                        MessageFilter.SPAM -> "No spam detected yet. Keep it up!"
                        MessageFilter.HAM  -> "No clean messages recorded"
                        else               -> "SMS messages will appear here automatically"
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { msg ->
                        MessageCard(
                            message = msg,
                            onClick = {
                                viewModel.selectMessage(msg)
                                onMessageClick(msg)
                            }
                        )
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
            }
        }
    }
}

@Composable
fun MessageCard(
    message: FlaggedMessage,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSpam = message.prediction == "SPAM"
    val reasons = remember(message.id) {
        extractRiskReasons(message.message, message.riskScore, message.prediction)
    }
    val accentColor = riskColor(message.riskScore)

    Card(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isSpam) accentColor.copy(0.25f) else MaterialTheme.colorScheme.outline
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {

            // ── Top strip ─────────────────────────────────────────────────
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(
                        if (isSpam) accentColor else SafeGreen.copy(0.4f)
                    )
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // ── Header row ────────────────────────────────────────────
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier.size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (isSpam) DangerRedTint
                                    else SafeGreenTint
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSpam) Icons.Filled.Warning
                                else Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (isSpam) DangerRed else SafeGreen,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(message.sender,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(message.timestamp.toFormattedDate(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        RiskBadge(prediction = message.prediction, riskScore = message.riskScore)
                        Text("${message.riskScore.toInt()}% risk",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor, fontWeight = FontWeight.SemiBold)
                    }
                }

                // ── Message preview ───────────────────────────────────────
                Text(
                    text = message.message.truncate(100),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )
                val scamCategory = message.scamCategory?.let { ScamCategory.fromString(it) }
                if (scamCategory != null) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ScamCategoryBadge(category = scamCategory)
                        Text(
                            text = scamCategory.severity.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = scamCategory.severity.toColor(),
                            fontWeight = FontWeight.Medium,
                            fontSize = 10.sp
                        )
                    }
                }
                // ── Risk reason chips ← NEW ────────────────────────────────
                if (isSpam && reasons.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(reasons) { reason ->
                            // ── Scam category badge ────────────────────────────────────
                            val scamCategory = message.scamCategory?.let { ScamCategory.fromString(it) }
                            if (scamCategory != null) {
                                ScamCategoryBadge(category = scamCategory)
                            }
                            RiskReasonChip(reason = reason)
                        }
                    }
                }
            }
        }
    }
}