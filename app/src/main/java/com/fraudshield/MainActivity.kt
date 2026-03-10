package com.fraudshield

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.fraudshield.ui.FraudShieldApp
import com.fraudshield.ui.theme.*
import com.fraudshield.utils.NotificationHelper
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private var smsPermissionsGranted by mutableStateOf(false)

    // All permissions we need
    private val smsPermissions = arrayOf(
        Manifest.permission.RECEIVE_SMS,
        Manifest.permission.READ_SMS
    )
    private val locationPermission = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION
    )
    private val notificationPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
            arrayOf(Manifest.permission.POST_NOTIFICATIONS)
        else emptyArray()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        smsPermissionsGranted =
            results[Manifest.permission.RECEIVE_SMS] == true &&
                    results[Manifest.permission.READ_SMS] == true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.createNotificationChannel(this)

        // Check current state
        smsPermissionsGranted = checkSmsPermissions()

        setContent {
            FraudShieldTheme {
                if (smsPermissionsGranted) {
                    // Request battery optimisation exemption silently after launch
                    LaunchedEffect(Unit) {
                        requestBatteryOptimizationExemption()
                        delay(2000)  // Wait 2 seconds
                        requestLocationPermission()  // NEW: Request location
                    }
                    FraudShieldApp()
                } else {
                    PermissionScreen(
                        onRequest = {
                            permissionLauncher.launch(
                                smsPermissions + notificationPermission
                            )
                        }
                    )
                }
            }
        }

        // Auto-request on first launch
        if (!smsPermissionsGranted) {
            permissionLauncher.launch(smsPermissions + notificationPermission)
        }
    }

    private fun checkSmsPermissions(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) ==
                PackageManager.PERMISSION_GRANTED

    /**
     * Asks the OS to exclude FraudShield from battery optimisation.
     * Without this, Android aggressively kills background processes and
     * the SMS BroadcastReceiver stops working after the screen is off.
     *
     * This is the #1 reason SMS detection silently stops on real devices.
     */
    private fun requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                try {
                    val intent = Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } catch (e: Exception) {
                    // Some devices don't support this intent — open general settings
                    try {
                        startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    } catch (_: Exception) {}
                }
            }
        }
    }
    private fun requestLocationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(locationPermission)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Permission Request Screen
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun PermissionScreen(onRequest: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Logo
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .then(
                        Modifier.padding(0.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(88.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = BrandBlue
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Shield,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "FraudShield",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                "On-device AI · SMS Protection",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 0.5.sp
            )

            Spacer(Modifier.height(36.dp))

            // Permission items card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        "Permissions Required",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    PermissionRow(
                        icon = Icons.Filled.Sms,
                        iconColor = BrandBlue,
                        title = "Receive SMS",
                        desc = "Intercept incoming messages for real-time analysis"
                    )
                    PermissionRow(
                        icon = Icons.Filled.Forum,
                        iconColor = BrandBlue,
                        title = "Read SMS",
                        desc = "Access message body content for spam detection"
                    )
                    PermissionRow(
                        icon = Icons.Filled.NotificationsActive,
                        iconColor = WarnOrange,
                        title = "Notifications",
                        desc = "Alert you instantly when spam is detected"
                    )
                    PermissionRow(
                        icon = Icons.Filled.BatteryFull,
                        iconColor = SafeGreen,
                        title = "Battery Optimisation",
                        desc = "Keep SMS detection running in the background"
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SafeGreenTint
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null,
                        tint = SafeGreen, modifier = Modifier.size(16.dp))
                    Text(
                        "Your messages are analyzed entirely on-device. " +
                                "Message content is never uploaded to any server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SafeGreen,
                        lineHeight = 18.sp
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Button(
                onClick = onRequest,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BrandBlue),
                contentPadding = PaddingValues(vertical = 15.dp)
            ) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Grant Permissions", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    desc: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .then(Modifier.padding(0.dp)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier.size(38.dp),
                shape = RoundedCornerShape(10.dp),
                color = iconColor.copy(alpha = 0.1f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null,
                        tint = iconColor, modifier = Modifier.size(19.dp))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
            Text(desc, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp)
        }
    }
}