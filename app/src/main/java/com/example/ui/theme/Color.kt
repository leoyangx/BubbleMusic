package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Commercial "Midnight Vinyl" Unified Surface Ladder (Zero mismatched grays, zero neon box borders)
val CanvasBase = Color(0xFF0A0B0E)       // Primary dark charcoal canvas
val SurfaceLevel1 = Color(0xFF14161B)    // Standard cards, search bar, chart panels
val SurfaceLevel2 = Color(0xFF1D2028)    // Bottom sheets, elevated cards, selected rows
val SurfaceLevel3 = Color(0xFF282C36)    // Subtle pills, pressed states, secondary buttons
val HairlineDivider = Color(0x0FFFFFFF)  // 6% white structural hairline

// Backward-compatible semantic aliases mapped to the unified surface ladder
val ObsidianBase = CanvasBase
val ObsidianSurface = SurfaceLevel1
val ObsidianElevated = SurfaceLevel2

val GlassWhite10 = Color(0x14FFFFFF)
val GlassWhite16 = Color(0x22FFFFFF)
val GlassWhite24 = Color(0x33FFFFFF)
val GlassDark65 = Color(0xAD0A0B0E)
val GlassDark82 = Color(0xDB0D0F14)

// Disciplined Brand Accents (< 5% screen area: refined emerald mint, warm champagne gold, crimson heart)
val SodaMint = Color(0xFF2EE6B8)
val SodaCyan = Color(0xFF39DCC8)
val SodaGold = Color(0xFFE8C48E)         // Hi-Res / Lossless / Black Vinyl VIP luxury accent
val SodaViolet = Color(0xFF8B6CFF)
val SodaCoral = Color(0xFFFF4D6D)        // Heart / Favorite crimson
val SodaAmber = Color(0xFFF5B971)

// Four-tier Commercial Ink Hierarchy
val InkPrimary = Color(0xF2FFFFFF)       // 95% white — softened for OLED comfort
val InkSecondary = Color(0x9EFFFFFF)     // 62% white — artists, subtitles
val InkMuted = Color(0x61FFFFFF)         // 38% white — durations, metadata, placeholders
val InkFaint = Color(0x3DFFFFFF)         // 24% white — subtle icons & disabled cues
