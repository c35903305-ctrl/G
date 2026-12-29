package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// PRIMARY COLORS
val DeepEmerald = Color(0xFF103D2B)         // Brand Identity / Deep Emerald
val EmeraldPrimary = Color(0xFF176B45)      // Primary Buttons / Navigation
val EmeraldPressed = Color(0xFF103D2B)      // Pressed / Deep Brand
val EmeraldAccent = Color(0xFF32A875)       // Accent / Interactive Elements
val MintHighlight = Color(0xFF8CE0B2)       // Highlights / Progress Bars
val EmeraldSoft = Color(0xFFDDF8E9)         // Soft Green Backgrounds

// BACKGROUND & SURFACES (Light)
val LightBackground = Color(0xFFF5F9F6)       // Main App Background
val LightMainCard = Color(0xFFFFFFFF)         // Cards / Containers
val LightSecondarySurface = Color(0xFFEAF3ED) // Secondary Background
val LightBorder = Color(0xFFE1ECE4)           // Borders
val SoftShadowEmerald = Color(0x12103D2B)     // Soft Shadows (#103D2B12)

// TYPOGRAPHY (Light)
val LightMainText = Color(0xFF173629)         // Primary Text / Headings
val LightBodyText = Color(0xFF42574A)         // Body Text
val LightSecondaryText = Color(0xFF84958A)    // Secondary Text / Subtitles
val LightDisabledText = Color(0xFFB8C5BC)     // Disabled Text

// STATUS COLORS
val StatusSuccess = Color(0xFF229B62)       // Success / Earnings
val StatusWarning = Color(0xFFE5A23B)       // Warning / Pending
val StatusError = Color(0xFFDC5757)         // Error / Failed
val StatusInfo = Color(0xFF4B83C5)          // Information
val RoseError = StatusError
val RoseSoft = Color(0xFFFCECEC)

// DARK MODE
val GraphiteBg = Color(0xFF0C1912)          // Main Background
val GraphiteCard = Color(0xFF17271D)        // Card Background
val GraphiteSurface = Color(0xFF22392B)     // Secondary Surface
val EmeraldDarkPrimary = Color(0xFF45C58A)  // Primary Accent
val EmeraldDarkContainer = Color(0xFF1B3A29)
val PlatinumText = Color(0xFFF0F5F0)        // Primary Text
val PlatinumMuted = Color(0xFFA0B0A4)       // Secondary Text
val DarkBorder = Color(0xFF2D4033)          // Borders

// GLASSMORPHISM
val GlassLightFill = Color(0xCCFFFFFF)      // #FFFFFFCC
val GlassLightBorder = Color(0xB8FFFFFF)    // #FFFFFFB8
val GlassLightHighlight = Color(0xFFEDF7F0) // Glass gradient end

val GlassDarkFill = Color(0xCC17271D)
val GlassDarkBorder = Color(0xFF2D4033)
val GlassDarkHighlight = Color(0xFF22392B)

// GRADIENTS
val PrimaryEmeraldGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF103D2B), Color(0xFF176B45), Color(0xFF32A875)),
)
val MintGradient = Brush.linearGradient(
    colors = listOf(Color(0xFFDDF8E9), Color(0xFFB8EBCF), Color(0xFF8CE0B2)),
)
val GlassCardGradient = Brush.verticalGradient(
    colors = listOf(Color(0xFFFFFFFF), Color(0xFFEDF7F0)),
)

// Compatibility aliases used across screens
val GoldAccent = StatusWarning
val ElectricEmerald = StatusSuccess
val CyberCyan = StatusInfo
val RoyalIndigo = DeepEmerald
val AmberGold = StatusWarning
