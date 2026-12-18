package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// NEXVORA Brand Colour System
val ElectricBlue = Color(0xFF1769FF)
val RoyalViolet = Color(0xFF8055FF)
val NeonCyan = Color(0xFF20C9E8)
val MidnightNavy = Color(0xFF111827)
val MidnightNavyDeep = Color(0xFF0A0F1D)
val PureWhite = Color(0xFFFFFFFF)
val SoftGrey = Color(0xFFF4F6FB)

// Semantic Aliases for NEXVORA Brand Tokens
val BrandBlue = ElectricBlue
val BrandBlueDeep = Color(0xFF0F4FCC)
val BrandViolet = RoyalViolet
val BrandPurple = Color(0xFF6B3FFF)
val BrandCyan = NeonCyan
val BrandCyanDeep = Color(0xFF0EA5C6)
val BrandOrange = Color(0xFFF97316)
val BrandPink = Color(0xFFEC4899)

// Light Theme Tokens
val LightPrimary = ElectricBlue
val LightPrimaryContainer = Color(0xFFE0ECFF)
val LightOnPrimaryContainer = MidnightNavy

val LightSecondary = RoyalViolet
val LightSecondaryContainer = Color(0xFFEDE8FF)
val LightOnSecondaryContainer = Color(0xFF24125E)

val LightTertiary = BrandCyanDeep
val LightTertiaryContainer = Color(0xFFD4F6FD)
val LightOnTertiaryContainer = Color(0xFF063947)

val LightBackground = SoftGrey
val LightSurface = PureWhite
val LightSurfaceVariant = Color(0xFFEBF0FA)
val LightOutline = Color(0xFFD5DDF0)
val LightTextPrimary = MidnightNavy
val LightTextSecondary = Color(0xFF4B5563)

// Dark Theme Tokens
val DarkPrimary = Color(0xFF5D98FF)
val OnDarkPrimary = Color(0xFF08204D)
val DarkPrimaryContainer = Color(0xFF123B8A)
val OnDarkPrimaryContainer = Color(0xFFDCE8FF)

val DarkSecondary = Color(0xFFA78BFF)
val OnDarkSecondary = Color(0xFF230E5C)
val DarkSecondaryContainer = Color(0xFF3E248C)
val OnDarkSecondaryContainer = Color(0xFFECE6FF)

val DarkTertiary = NeonCyan
val OnDarkTertiary = Color(0xFF06323E)

val DarkBackground = MidnightNavyDeep
val DarkSurface = MidnightNavy
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOutline = Color(0xFF334155)
val DarkTextPrimary = PureWhite
val DarkTextSecondary = Color(0xFF9CA3AF)

// Status Colors
val StatusGreen = Color(0xFF10B981)
val StatusAmber = Color(0xFFF59E0B)
val StatusRed = Color(0xFFEF4444)

// Gradient Palettes
val GradientKeyboard = listOf(ElectricBlue, Color(0xFF3B82F6), NeonCyan)
val GradientVoice = listOf(RoyalViolet, Color(0xFF6B3FFF), ElectricBlue)
val GradientScanner = listOf(BrandOrange, BrandPink, RoyalViolet)
val GradientControl = listOf(NeonCyan, ElectricBlue, RoyalViolet)
val GradientPrimaryCta = listOf(ElectricBlue, RoyalViolet, NeonCyan)
val GradientVoiceTheme = listOf(RoyalViolet, ElectricBlue)
val GradientScannerTheme = listOf(BrandOrange, BrandPink)
