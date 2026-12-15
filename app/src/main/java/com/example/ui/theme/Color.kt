package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Original Aether Midnight-Indigo, Electric-Indigo & Electric-Cyan Brand Palette
val AetherVoid = Color(0xFF0A081E)              // Deep midnight indigo-purple canvas
val AetherNight = Color(0xFF131034)             // Elevated midnight indigo dock / sheet / popover base
val AetherSurface = Color(0xFF191642)           // Translucent indigo card & grouped container surface
val AetherSurfaceElevated = Color(0xFF282368)   // Pressed / highlighted indigo surface

// Midnight-Indigo Panel & Crisp Lavender Hairline Border Tokens
val AetherGlassPanel = Color(0xEB15123A)          // Clean translucent midnight-indigo panel
val AetherGlassPanelStrong = Color(0xF5131036)    // Elevated popover / sheet / dialog surface
val AetherGlassSurface = AetherGlassPanel
val AetherGlassBorder = Color(0x478A80FF)         // Crisp lavender-indigo hairline border
val AetherGlassBorderSubtle = Color(0x368E85FF)   // Refined lavender-indigo separator hairline
val AetherGlassBorderFocused = Color(0xFF28DEF5)  // High-contrast electric cyan TV focus rim
val AetherPillInactive = Color(0xEB1A1745)        // Deep midnight-indigo pill fill

// iOS / tvOS Surface & Rim Compatibility Tokens
val AetherIosGlassFillTop = Color(0xFF1B1746)
val AetherIosGlassFillBottom = Color(0xFF16133B)
val AetherIosGlassRimTop = Color(0x3D9B92FF)
val AetherIosGlassRimBottom = Color(0x1F9B92FF)
val AetherHeroStageBg = Color(0xFF332D8A)         // Rich royal-indigo live stage card top stop
val AetherHeroStageBgDeep = Color(0xFF231E66)     // Rich royal-indigo live stage card bottom stop

// Active & Focused Pill Tokens (Segmented Bar, Filter Chips & All Interactive Pills)
val AetherPillActiveBg = Color(0xFF5D50FF)        // Signature electric indigo active fill
val AetherPillActiveInk = Color(0xFFFFFFFF)       // Crisp white bold label on electric indigo
val AetherPillFocusedBg = Color(0xFFFFFFFF)       // Pure white fill on cursor / D-Pad focus
val AetherPillFocusedInk = Color(0xFF0E0B28)      // High-contrast deep midnight-indigo ink on pure white pill

// Signature Electric Indigo & Electric Cyan Brand Accents
val AetherIndigo = Color(0xFF5D50FF)              // Signature electric indigo
val AetherIndigoLight = Color(0xFF8378FF)         // Luminous lavender-indigo highlight
val AetherIndigoDeep = Color(0xFF3B2FD9)          // Deep royal indigo stop
val AetherIndigoGlow = Color(0x455D50FF)
val AetherIndigoSubtle = Color(0x305D50FF)

val AetherAccent = AetherIndigo                   // Primary CTA button fill (electric indigo)
val AetherAccentDeep = AetherIndigoDeep
val AetherAccentSubtle = AetherIndigoSubtle
val AetherOnAccent = Color(0xFFFFFFFF)            // Crisp white ink on electric indigo CTAs

// Interactive Control Tokens
val AetherButtonRest = Color(0xEB1A1745)            // Deep midnight indigo at rest
val AetherButtonFocused = Color(0xFF342E8A)         // Highlighted indigo on TV D-Pad focus
val AetherButtonSelected = Color(0xFF322B84)        // Rich active indigo capsule highlight
val AetherButtonSelectedFocused = Color(0xFF4F45DE) // Elevated active + focused indigo highlight
val AetherButtonBorderRest = Color(0x389A8FFF)      // Crisp indigo hairline border at rest
val AetherButtonBorderFocused = Color(0xFF28DEF5)   // Crisp electric cyan focus ring

val AetherTeal = Color(0xFF26DDF5)                // Signature electric cyan accent
val AetherTealDeep = Color(0xFF0EA5C6)            // Deep cyan stop
val AetherTealGlow = Color(0x4226DDF5)
val AetherTealSubtle = Color(0x2826DDF5)
val AetherOnTeal = Color(0xFF0A081E)              // Deep midnight-indigo ink on bright cyan badges/checks

// Player & Broadcast Live Accent Tokens
val AetherPrimeBlue = Color(0xFF5D50FF)
val AetherPrimeBlueDeep = Color(0xFF3B2FD9)
val AetherPrimeBlueGlow = Color(0x425D50FF)
val AetherPrimeBlueSubtle = Color(0x2D5D50FF)
val AetherOnAirOrange = Color(0xFFFF6B4A)
val AetherProgressAmber = Color(0xFFFFB340)
val AetherProgressAmberLight = Color(0xFFFFD180)
val AetherFrostedLogoPlate = Color.Transparent
val AetherFrostedPill = Color(0x2BFFFFFF)
val AetherFrostedPopover = Color(0xF5120F34)

// Minimal Translucent Midnight-Indigo Player Control Tokens
val AetherPlayerGlassRest = Color(0xDE100E2E)       // Deep midnight-indigo translucent pill over video
val AetherPlayerGlassSelected = Color(0xEC2B266D)   // Elevated active indigo pill
val AetherPlayerGlassBorder = Color(0x4F635CA8)     // Crisp lavender-indigo hairline border over video
val AetherPlayerGlassFocusedBg = Color(0xFFFFFFFF)  // Pure crisp white focus fill (matches VOD & Live OSD)
val AetherPlayerGlassFocusedInk = Color(0xFF0E0B28) // Deep midnight indigo ink on white focus

// Semantic Aliases
val AetherWhite = Color(0xFFFFFFFF)
val AetherWhiteSoft = Color(0xFFF3F3FA)
val AetherCyan = AetherTeal
val AetherCyanMuted = AetherTealDeep
val AetherViolet = AetherIndigoLight
val AetherVioletDeep = Color(0xFF252059)
val AetherCoral = Color(0xFFFF6B6B)

val AetherIconGradient = listOf(AetherIndigo, AetherTeal)

// Dedicated Intro Animation Colors (original Aether brand palette)
val AetherIntroBlue = Color(0xFF22D3EE)
val AetherIntroViolet = Color(0xFF7B6CFF)
val AetherIntroCoral = Color(0xFFFF6B6B)
val AetherIntroBgDark = Color(0xFF0A081E)
val AetherIntroNebulaCore = Color(0xFF2B2268)
val AetherIntroNebulaMid = Color(0xFF151238)
val AetherIntroIndigoLight = Color(0xFF8E7BFF)
val AetherIntroIndigoBase = Color(0xFF7B6CFF)
val AetherIntroIndigoDeep = Color(0xFF5B4CFF)
val AetherIntroCyanBright = Color(0xFF3DE0FF)
val AetherIntroCyanDeep = Color(0xFF22D3EE)
val AetherIntroRingIce = Color(0xFF7CE8FF)

// High-Contrast Typography Hierarchy (Pure White + Cool Lavender-Slate Grays)
val AetherTextPrimary = Color(0xFFFFFFFF)         // Pure Crisp White
val AetherTextSecondary = Color(0xFFC2BFE3)       // Soft Cool Lavender Secondary Text
val AetherTextMuted = Color(0xFF8884B3)           // Refined Muted Caption Slate

// Status & Semantic Colors
val AetherLiveRed = Color(0xFFFF4060)
val AetherStarGold = Color(0xFFF8C038)
val AetherSuccess = Color(0xFF26DDF5)
val AetherWarning = Color(0xFFFFB340)
val AetherError = Color(0xFFFF5E7E)

// Navigation Capsule, Active Pill & Live Broadcast Tokens
val AetherCapsuleDockBg = Color(0xE8131036)         // Translucent midnight-indigo top/bottom capsule shell
val AetherCapsuleDockBorder = Color(0x408F86FF)     // Crisp lavender-indigo hairline rim
val AetherActiveTabPillBg = Color(0xFFFFFFFF)       // Pure crisp white active top/bottom nav pill
val AetherActiveTabPillInk = Color(0xFF100D30)      // Deep midnight-indigo label ink on white pill
val AetherActiveTabPillIconInk = Color(0xFF3E34CC)  // Signature indigo icon ink on white pill
val AetherActiveTabPillBorder = Color(0x529C91FF)   // Subtle lavender hairline on active pill
val AetherLiveBadgeBg = Color(0xE60D0B24)           // Dark midnight-indigo live badge over cards
val AetherLiveRowTint = Color(0xFF28236E)           // Rich royal-indigo tint for currently on-air card
val AetherLiveRowFocusedTint = Color(0xFF322C88)    // Elevated royal-indigo tint on focus for on-air card

// Sports Broadcaster Broadcast Stage Palette (DAZN, Sky Sport, Prime Video, Eurosport)
val SportDaznObsidian = Color(0xFF090C0D)
val SportDaznCharcoal = Color(0xFF141B19)
val SportDaznVolt = Color(0xFFE1FF00)
val SportDaznVoltSoft = Color(0x3AE1FF00)
val SportDaznBorder = Color(0x66E1FF00)

val SportSkyNavyDeep = Color(0xFF061334)
val SportSkyRoyal = Color(0xFF0E3078)
val SportSkyRed = Color(0xFFE51937)
val SportSkyBlue = Color(0xFF22A6FF)
val SportSkyBorder = Color(0x6622A6FF)

val SportPrimeDeep = Color(0xFF071B2E)
val SportPrimeCyan = Color(0xFF00A8E1)

val SportEurosportNavy = Color(0xFF0C153A)
val SportEurosportCrimson = Color(0xFFE5004E)

val SportRaiDeep = Color(0xFF0B1F4A)
val SportRaiBlue = Color(0xFF1B75FF)

