package com.fraudshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fraudshield.ui.components.*
import com.fraudshield.ui.theme.*
import com.fraudshield.utils.toFormattedDate
import com.fraudshield.viewmodel.FraudShieldViewModel
enum class CallFilter { ALL, BLOCKED, ALLOWED }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    viewModel: FraudShieldViewModel,
    onNavigateBack: () -> Unit
) {
    val callLogs by viewModel.callLogs.collectAsStateWithLifecycle()
    val blacklist by viewModel.blacklistedNumbers.collectAsStateWithLifecycle()
    val totalCalls by viewModel.totalCallCount.collectAsStateWithLifecycle()
    val blockedCount by viewModel.blockedCallCount.collectAsStateWithLifecycle()

    var activeFilter by remember { mutableStateOf(CallFilter.ALL) }
    var showBlacklistSheet by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredCalls = remember(callLogs, activeFilter) {
        when (activeFilter) {
            CallFilter.ALL     -> callLogs
            CallFilter.BLOCKED -> callLogs.filter { it.isBlacklisted }
            CallFilter.ALLOWED -> callLogs.filter { !it.isBlacklisted }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Call Protection", fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleMedium)
                        Text("$blockedCount blocked · ${totalCalls - blockedCount} allowed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { showBlacklistSheet = true }) {
                        Badge(
                            containerColor = DangerRed,
                            contentColor = Color.White
                        ) {
                            Text("${blacklist.size}", fontSize = 10.sp,
                                fontWeight = FontWeight.Bold)
                        }
                        Icon(Icons.Filled.Block, contentDescription = "Blacklist",
                            tint = MaterialTheme.colorScheme.onSurface)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = BrandBlue,
                contentColor = Color.White
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Block Number", fontWeight = FontWeight.Bold)
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            // Filter tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                listOf(
                    Triple(CallFilter.ALL, "All", totalCalls),
                    Triple(CallFilter.BLOCKED, "Blocked", blockedCount),
                    Triple(CallFilter.ALLOWED, "Allowed", totalCalls - blockedCount)
                ).forEach { (filter, label, count) ->
                    val selected = activeFilter == filter
                    val color = when (filter) {
                        CallFilter.BLOCKED -> DangerRed
                        CallFilter.ALLOWED -> SafeGreen
                        else -> BrandBlue
                    }
                    Box(
                        modifier = Modifier.weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) MaterialTheme.colorScheme.surface
                            else Color.Transparent)
                            .clickable { activeFilter = filter }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(label, style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) color
                                else MaterialTheme.colorScheme.onSurfaceVariant)
                            if (count > 0) {
                                Surface(shape = CircleShape,
                                    color = if (selected) color.copy(0.15f) else Color.Transparent) {
                                    Text(count.toString(), style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) color
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }

            if (filteredCalls.isEmpty()) {
                EmptyState(
                    icon = {
                        Icon(Icons.Filled.PhoneDisabled, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp))
                    },
                    title = "No Calls Yet",
                    subtitle = "Incoming calls will be automatically screened",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCalls, key = { it.id }) { call ->
                        CallLogCard(call = call)
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // Blacklist bottom sheet
    if (showBlacklistSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBlacklistSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            BlacklistSheet(
                blacklist = blacklist,
                onRemove = { number -> viewModel.removeFromBlacklist(number) },
                onClose = { showBlacklistSheet = false }
            )
        }
    }

    // Add to blacklist dialog
    if (showAddDialog) {
        AddBlacklistDialog(
            onConfirm = { number -> viewModel.addToBlacklist(number, "USER_REPORTED") },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
private fun CallLogCard(call: com.fraudshield.data.db.entities.CallLog) {
    val isBlocked = call.isBlacklisted
    val accentColor = if (isBlocked) DangerRed else SafeGreen

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(
            1.dp, if (isBlocked) DangerRed.copy(0.3f) else MaterialTheme.colorScheme.outline)
    ) {
        Column {
            Box(
                modifier = Modifier.fillMaxWidth().height(3.dp)
                    .background(if (isBlocked) DangerRed else SafeGreen.copy(0.4f))
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (isBlocked) DangerRedTint else SafeGreenTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isBlocked) Icons.Filled.PhoneDisabled
                        else Icons.Filled.Phone,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(call.callerNumber, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface)
                    Text(call.timestamp.toFormattedDate(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(shape = RoundedCornerShape(6.dp), color = accentColor) {
                        Text(call.action, style = MaterialTheme.typography.labelSmall,
                            color = Color.White, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                    if (call.riskScore > 0f) {
                        Text("${call.riskScore.toInt()}% risk",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlacklistSheet(
    blacklist: List<com.fraudshield.data.db.entities.BlacklistedNumber>,
    onRemove: (String) -> Unit,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Blacklist", style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold)
                Text("${blacklist.size} blocked number${if (blacklist.size != 1) "s" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        }
        HorizontalDivider()
        LazyColumn(modifier = Modifier.heightIn(max = 500.dp)) {
            if (blacklist.isEmpty()) {
                item {
                    EmptyState(
                        icon = {
                            Icon(Icons.Filled.Block, contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp))
                        },
                        title = "No Blocked Numbers",
                        subtitle = "Add numbers to automatically block their calls"
                    )
                }
            } else {
                items(blacklist, key = { it.number }) { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.number, style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold)
                            Text(entry.reason.replace("_", " "),
                                style = MaterialTheme.typography.labelSmall,
                                color = DangerRed)
                        }
                        IconButton(onClick = { onRemove(entry.number) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove",
                                tint = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (blacklist.last() != entry) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AddBlacklistDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var number by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Block, contentDescription = null, tint = DangerRed) },
        title = { Text("Block Number", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter a phone number to block all calls from it:",
                    style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = number,
                    onValueChange = { number = it },
                    label = { Text("Phone Number") },
                    placeholder = { Text("+1234567890") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (number.isNotBlank()) { onConfirm(number); onDismiss() } },
                enabled = number.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
            ) {
                Text("Block", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

