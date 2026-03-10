package com.fraudshield.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fraudshield.ui.theme.*
import com.fraudshield.utils.toRiskLevel
import com.fraudshield.data.model.ScamCategory
import com.fraudshield.data.model.toColor
import com.fraudshield.data.model.toContainerColor

// ─────────────────────────────────────────────────────────────────────────────
// Risk Score Circular Indicator
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun RiskScoreIndicator(
    riskScore: Float,
    modifier: Modifier = Modifier,
    size: Dp = 100.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = riskScore / 100f,
        animationSpec = tween(durationMillis = 900),
        label = "riskProgress"
    )
    val color = riskColor(riskScore)
    val trackColor = color.copy(alpha = 0.12f)

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = color,
            strokeWidth = 7.dp,
            trackColor = trackColor,
            strokeCap = StrokeCap.Round
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${riskScore.toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = color,
                fontSize = (size.value * 0.2f).sp
            )
            Text(
                text = riskScore.toRiskLevel().uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.75f),
                fontSize = (size.value * 0.1f).sp,
                letterSpacing = 0.5.sp
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Risk Badge
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun RiskBadge(
    prediction: String,
    riskScore: Float,
    modifier: Modifier = Modifier
) {
    val (bg, text, label) = when {
        prediction == "SPAM" && riskScore >= 80f ->
            Triple(DangerRed, Color.White, "CRITICAL")
        prediction == "SPAM" && riskScore >= 60f ->
            Triple(DangerRedSoft, Color.White, "HIGH RISK")
        prediction == "SPAM" ->
            Triple(WarnOrange, Color.White, "SPAM")
        else ->
            Triple(SafeGreen, Color.White, "SAFE")
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            color = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Risk Reason Chip  ← NEW — shown in message list + detail
// ─────────────────────────────────────────────────────────────────────────────

enum class RiskReasonType {
    URL, OTP, FINANCIAL, URGENCY, ML_MODEL, REPORTED, SAFE
}

data class RiskReason(
    val type: RiskReasonType,
    val label: String,
    val detail: String
)

/**
 * Extracts structured risk reasons from message content.
 * Used both in the list preview and the detail explanation card.
 */
fun extractRiskReasons(message: String, riskScore: Float, prediction: String): List<RiskReason> {
    val lower = message.lowercase()
    val reasons = mutableListOf<RiskReason>()

    if (Regex("""https?://|www\.|bit\.ly|tinyurl""", RegexOption.IGNORE_CASE).containsMatchIn(message)) {
        reasons.add(RiskReason(RiskReasonType.URL,
            "Suspicious URL",
            "Contains a web link — a common phishing tactic to steal credentials"))
    }
    if (Regex("""\b(otp|one.?time|verification code|pin|2fa|auth code)\b""",
            RegexOption.IGNORE_CASE).containsMatchIn(message)) {
        reasons.add(RiskReason(RiskReasonType.OTP,
            "OTP / Verification Request",
            "Asking for a one-time password — legitimate services never request this via SMS"))
    }
    val freeTerms = listOf("free", "won", "winner", "prize", "win", "congratulations",
        "reward", "claim", "lucky", "jackpot", "lottery", "selected", "cash")
    val foundFree = freeTerms.filter { lower.contains(it) }
    if (foundFree.isNotEmpty()) {
        reasons.add(RiskReason(RiskReasonType.ML_MODEL,
            "\"Free\" / Prize Language",
            "Uses terms like: ${foundFree.take(3).joinToString(", ")} — classic lure tactics"))
    }
    val bankTerms = listOf("bank", "account", "credit", "debit", "transaction",
        "payment", "transfer", "wallet", "upi", "kyc", "loan")
    val foundBank = bankTerms.filter { lower.contains(it) }
    if (foundBank.isNotEmpty()) {
        reasons.add(RiskReason(RiskReasonType.FINANCIAL,
            "Financial Keywords",
            "References: ${foundBank.take(3).joinToString(", ")} — possible financial fraud"))
    }
    val urgencyTerms = listOf("urgent", "immediately", "expires", "deadline",
        "hurry", "limited", "act now", "final notice", "last chance")
    val foundUrgency = urgencyTerms.filter { lower.contains(it) }
    if (foundUrgency.isNotEmpty()) {
        reasons.add(RiskReason(RiskReasonType.URGENCY,
            "Urgency / Pressure Tactics",
            "Creates artificial urgency: ${foundUrgency.take(2).joinToString(", ")}"))
    }
    if (prediction == "SPAM" && riskScore >= 40f && reasons.isEmpty()) {
        reasons.add(RiskReason(RiskReasonType.ML_MODEL,
            "AI Spam Pattern Detected",
            "The on-device Naive Bayes model flagged the word pattern as spam-like"))
    }
    if (prediction == "HAM" && reasons.isEmpty()) {
        reasons.add(RiskReason(RiskReasonType.SAFE,
            "No Threats Detected",
            "No suspicious patterns, URLs, or spam language found"))
    }
    return reasons
}

@Composable
fun RiskReasonChip(reason: RiskReason, modifier: Modifier = Modifier) {
    val (icon, bg, fg) = when (reason.type) {
        RiskReasonType.URL       -> Triple(Icons.Filled.Link,         DangerRedTint,   DangerRed)
        RiskReasonType.OTP       -> Triple(Icons.Filled.Lock,         WarnOrangeTint,  WarnOrange)
        RiskReasonType.FINANCIAL -> Triple(Icons.Filled.AccountBalance,Color(0xFFF0F9FF), Color(0xFF0369A1))
        RiskReasonType.URGENCY   -> Triple(Icons.Filled.Timer,        WarnOrangeTint,  WarnOrange)
        RiskReasonType.ML_MODEL  -> Triple(Icons.Filled.Psychology,   DangerRedTint,   DangerRed)
        RiskReasonType.REPORTED  -> Triple(Icons.Filled.Flag,         DangerRedTint,   DangerRed)
        RiskReasonType.SAFE      -> Triple(Icons.Outlined.CheckCircle,SafeGreenTint,   SafeGreen)
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, fg.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null,
                tint = fg, modifier = Modifier.size(14.dp))
            Text(text = reason.label, style = MaterialTheme.typography.labelSmall,
                color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun RiskReasonCard(reason: RiskReason, modifier: Modifier = Modifier) {
    val (icon, bg, fg) = when (reason.type) {
        RiskReasonType.URL       -> Triple(Icons.Filled.Link,         DangerRedTint,   DangerRed)
        RiskReasonType.OTP       -> Triple(Icons.Filled.Lock,         WarnOrangeTint,  WarnOrange)
        RiskReasonType.FINANCIAL -> Triple(Icons.Filled.AccountBalance,Color(0xFFF0F9FF), Color(0xFF0369A1))
        RiskReasonType.URGENCY   -> Triple(Icons.Filled.Timer,        WarnOrangeTint,  WarnOrange)
        RiskReasonType.ML_MODEL  -> Triple(Icons.Filled.Psychology,   DangerRedTint,   DangerRed)
        RiskReasonType.REPORTED  -> Triple(Icons.Filled.Flag,         DangerRedTint,   DangerRed)
        RiskReasonType.SAFE      -> Triple(Icons.Outlined.CheckCircle,SafeGreenTint,   SafeGreen)
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = androidx.compose.foundation.BorderStroke(1.dp, fg.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(fg.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null,
                    tint = fg, modifier = Modifier.size(18.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(text = reason.label, style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold, color = fg)
                Text(text = reason.detail, style = MaterialTheme.typography.bodySmall,
                    color = fg.copy(alpha = 0.8f), lineHeight = 18.sp)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Stat Card
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun StatCard(
    title: String,
    value: String,
    subtitle: String = "",
    color: Color = MaterialTheme.colorScheme.primary,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = null,
                        tint = color, modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(text = value, style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold, color = color)
            Text(text = title, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium, letterSpacing = 0.3.sp)
            if (subtitle.isNotBlank()) {
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall,
                    color = color.copy(alpha = 0.7f))
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Section Header
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp
        )
        trailing?.invoke()
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Empty State
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun EmptyState(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) { icon() }
        Spacer(modifier = Modifier.height(20.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = subtitle, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, lineHeight = 20.sp)
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Helpers
// ─────────────────────────────────────────────────────────────────────────────

fun riskColor(score: Float): Color = when {
    score >= 80f -> DangerRed
    score >= 60f -> DangerRedSoft
    score >= 40f -> WarnOrange
    else         -> SafeGreen
}

@Composable
fun RiskFactorItem(factor: String, isSpam: Boolean, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (isSpam) Icons.Filled.Warning else Icons.Outlined.CheckCircle,
            contentDescription = null,
            tint = if (isSpam) WarnOrange else SafeGreen,
            modifier = Modifier.size(16.dp).padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = factor, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface, lineHeight = 18.sp)
    }
}

@Composable
fun LoadingOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun ScamCategoryBadge(
    category: ScamCategory?,
    modifier: Modifier = Modifier
) {
    if (category == null) return

    val bgColor = category.severity.toContainerColor()
    val textColor = category.severity.toColor()

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, textColor.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(textColor)
            )
            Text(
                text = category.displayName,
                style = MaterialTheme.typography.labelSmall,
                color = textColor,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            )
        }
    }
}
