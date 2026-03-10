package com.fraudshield.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ══════════════════════════════════════════════════════════════════════════════
// CYBERSECURITY THEME - Dark, Professional, Modern
// ══════════════════════════════════════════════════════════════════════════════

// ── Dark Theme Colors (Primary) ──────────────────────────────────────────────
val CyberDarkBg        = Color(0xFF0A0E1A)   // Deep navy-black background
val CyberDarkSurface   = Color(0xFF151B2E)   // Elevated surfaces
val CyberDarkCard      = Color(0xFF1A2235)   // Cards
val CyberAccentBlue    = Color(0xFF00D9FF)   // Neon cyan accent
val CyberAccentPurple  = Color(0xFF9D4EDD)   // Electric purple
val CyberAccentGreen   = Color(0xFF00FF88)   // Matrix green

// ── Danger Colors ────────────────────────────────────────────────────────────
val DangerRed        = Color(0xFFFF3B5C)     // Critical alerts - bright red
val DangerRedSoft    = Color(0xFFFF6B88)     // High risk - softer red
val DangerRedTint    = Color(0xFF2D1419)     // Container dark red
val DangerRedGlow    = Color(0x33FF3B5C)     // Glow effect

// ── Warning Colors ───────────────────────────────────────────────────────────
val WarnOrange       = Color(0xFFFF9D00)     // Medium risk
val WarnOrangeTint   = Color(0xFF2D2310)     // Container
val WarnOrangeGlow   = Color(0x33FF9D00)     // Glow

// ── Safe Colors ──────────────────────────────────────────────────────────────
val SafeGreen        = Color(0xFF00FF88)     // Safe/verified
val SafeGreenSoft    = Color(0xFF33FFB8)     // Lighter safe
val SafeGreenTint    = Color(0xFF0D2D20)     // Container
val SafeGreenGlow    = Color(0x3300FF88)     // Glow

// ── Neutrals ─────────────────────────────────────────────────────────────────
val CyberGray900     = Color(0xFF0F1419)
val CyberGray800     = Color(0xFF1A2030)
val CyberGray700     = Color(0xFF2D3748)
val CyberGray600     = Color(0xFF4A5568)
val CyberGray400     = Color(0xFF9CA3AF)
val CyberGray200     = Color(0xFFE5E7EB)
val CyberGray100     = Color(0xFFF3F4F6)

// ── Brand Colors ─────────────────────────────────────────────────────────────
val BrandNavy        = Color(0xFF0A1628)
val BrandBlue        = Color(0xFF00D9FF)     // Neon cyan
val BrandBlueMid     = Color(0xFF3B8FFF)
val BrandBlueLight   = Color(0xFF7EC8FF)

// Legacy aliases
val SpamRed          = DangerRed
val SpamRedLight     = DangerRedSoft
val SpamRedContainer = DangerRedTint
val HamGreen         = SafeGreen
val HamGreenLight    = SafeGreenSoft
val HamGreenContainer = SafeGreenTint
val WarningAmber     = WarnOrange
val WarningAmberContainer = WarnOrangeTint
val PrimaryBlue      = BrandBlue
val PrimaryBlueLight = BrandBlueMid
val Slate900 = CyberGray900
val Slate800 = CyberGray800
val Slate700 = CyberGray700
val Slate600 = CyberGray600
val Slate400 = CyberGray400
val Slate200 = CyberGray200
val Slate100 = CyberGray100
val Slate50  = Color(0xFFF9FAFB)

private val DarkColorScheme = darkColorScheme(
    primary           = CyberAccentBlue,
    onPrimary         = Color(0xFF0A0E1A),
    primaryContainer  = Color(0xFF003D4D),
    onPrimaryContainer= CyberAccentBlue,
    secondary         = CyberGray400,
    onSecondary       = CyberDarkBg,
    secondaryContainer= CyberGray700,
    error             = DangerRed,
    onError           = Color.White,
    errorContainer    = DangerRedTint,
    background        = CyberDarkBg,
    onBackground      = Color(0xFFE8ECF1),
    surface           = CyberDarkSurface,
    onSurface         = Color(0xFFE8ECF1),
    surfaceVariant    = CyberDarkCard,
    onSurfaceVariant  = CyberGray400,
    outline           = CyberGray700,
    outlineVariant    = CyberGray800
)

@Composable
fun FraudShieldTheme(
    darkTheme: Boolean = true,  // Always dark for cybersecurity aesthetic
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
