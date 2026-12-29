package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// NEXVORA Minimal Premium Colour System
val ElectricBlue = Color(0xFF2563EB)
val RoyalViolet = Color(0xFF4F46E5)
val NeonCyan = Color(0xFF0EA5E9)
val MidnightNavy = Color(0xFF111827)
val MidnightNavyDeep = Color(0xFF0B0F17)
val PureWhite = Color(0xFFFFFFFF)
val SoftGrey = Color(0xFFF7F8FA)

// Semantic Aliases (kept stable across screens)
val BrandBlue = ElectricBlue
val BrandBlueDeep = Color(0xFF1D4ED8)
val BrandViolet = Color(0xFF4F46E5)
val BrandPurple = Color(0xFF4338CA)
val BrandCyan = Color(0xFF0284C7)
val BrandCyanDeep = Color(0xFF0369A1)
val BrandOrange = Color(0xFFD97706)
val BrandPink = Color(0xFFDC2626)

// Light Theme Tokens
val LightPrimary = ElectricBlue
val LightPrimaryContainer = Color(0xFFEFF6FF)
val LightOnPrimaryContainer = Color(0xFF1E3A8A)

val LightSecondary = Color(0xFF475569)
val LightSecondaryContainer = Color(0xFFF1F5F9)
val LightOnSecondaryContainer = Color(0xFF0F172A)

val LightTertiary = Color(0xFF0284C7)
val LightTertiaryContainer = Color(0xFFF0F9FF)
val LightOnTertiaryContainer = Color(0xFF0C4A6E)

val LightBackground = SoftGrey
val LightSurface = PureWhite
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightOutline = Color(0xFFD1D5DB)
val LightTextPrimary = Color(0xFF0F172A)
val LightTextSecondary = Color(0xFF64748B)

// Dark Theme Tokens
val DarkPrimary = Color(0xFF60A5FA)
val OnDarkPrimary = Color(0xFF0B1120)
val DarkPrimaryContainer = Color(0xFF172554)
val OnDarkPrimaryContainer = Color(0xFFDBEAFE)

val DarkSecondary = Color(0xFF94A3B8)
val OnDarkSecondary = Color(0xFF0F172A)
val DarkSecondaryContainer = Color(0xFF1E293B)
val OnDarkSecondaryContainer = Color(0xFFE2E8F0)

val DarkTertiary = Color(0xFF38BDF8)
val OnDarkTertiary = Color(0xFF082F49)

val DarkBackground = MidnightNavyDeep
val DarkSurface = Color(0xFF131926)
val DarkSurfaceVariant = Color(0xFF1C2536)
val DarkOutline = Color(0xFF283347)
val DarkTextPrimary = Color(0xFFF8FAFC)
val DarkTextSecondary = Color(0xFF94A3B8)

// Status Colors
val StatusGreen = Color(0xFF10B981)
val StatusAmber = Color(0xFFF59E0B)
val StatusRed = Color(0xFFEF4444)

// Unified Minimal Button Palettes (kept for call-site compatibility, no rainbow clutter)
val GradientKeyboard = listOf(ElectricBlue, ElectricBlue)
val GradientVoice = listOf(ElectricBlue, ElectricBlue)
val GradientScanner = listOf(ElectricBlue, ElectricBlue)
val GradientControl = listOf(MidnightNavy, MidnightNavy)
val GradientPrimaryCta = listOf(ElectricBlue, ElectricBlue)
val GradientVoiceTheme = listOf(ElectricBlue, ElectricBlue)
val GradientScannerTheme = listOf(ElectricBlue, ElectricBlue)
