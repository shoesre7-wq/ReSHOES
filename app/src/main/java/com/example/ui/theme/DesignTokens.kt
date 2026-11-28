package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Global Design System Tokens — ReShoes Professional Business UI
 * Official ReShoes Brand Palette:
 * - Deep Navy:  #06243A (navigation, identity, headers, primary actions)
 * - Dark Navy:  #031827 (top status strip, deep contrast accents, photo scrim)
 * - Brand Gold: #F5C744 (high-priority CTA & active brand accents only)
 * - Soft Gold:  #E7B83F (subtle gold accent & secondary highlight)
 * - Pure White: #FFFFFF (cards, forms, modals, crisp workspace surfaces)
 * - Off White:  #F4F6F7 (workspace canvas, nested cards, alternating rows)
 * - Cool Gray:  #D9E0E5 (1dp hairline borders & dividers)
 * - Slate Gray: #667887 (secondary metadata & captions)
 */
object AppColors {
    // 1. Official ReShoes Brand Primitives
    val DeepNavy = Color(0xFF06243A)
    val DarkNavy = Color(0xFF031827)
    val BrandGold = Color(0xFFF5C744)
    val SoftGold = Color(0xFFE7B83F)
    val GoldContainer = Color(0xFFFEF7DC)
    val OnNavyPrimary = Color(0xFFFFFFFF)
    val OnNavySecondary = Color(0xFFC2D0DC)
    val OnNavyMuted = Color(0xFF8EA5B8)
    val OnNavyDivider = Color(0xFF143852)
    val PhotoScrim = Color(0xFF031827)

    // 2. Background & Surface Hierarchy (Clean Professional Light Workspace)
    val Background = Color(0xFFF4F6F7)        // Off White workspace
    val SurfacePrimary = Color(0xFFFFFFFF)    // Pure White cards & panels
    val SurfaceSecondary = Color(0xFFF4F6F7)  // Off White nested containers
    val SurfaceElevated = Color(0xFFEBF0F4)   // Subtle cool tint for summary bars
    val ModalBackground = Color(0xFFFFFFFF)   // Pure White dialogs & sheets

    // 3. Typography Colors (WCAG 2.2 AA >= 4.5:1 on White & Off White)
    val TextPrimary = Color(0xFF06243A)       // Deep Navy (~15.4:1 on white)
    val TextSecondary = Color(0xFF516474)     // Deepened Slate (~6.1:1 on white, ~5.6:1 on off-white)
    val TextMuted = Color(0xFF667887)         // Official Slate Gray (~4.55:1 on white)
    val TextDisabled = Color(0xFF9AA8B3)
    val TextInverted = Color(0xFFFFFFFF)      // Pure White on Navy & Semantic buttons

    // 4. Brand & Interaction Colors
    val Primary = Color(0xFF06243A)           // Deep Navy primary buttons & active states
    val PrimaryHover = Color(0xFF0B3A5C)      // Crisp Navy highlight for codes, links & totals on light UI
    val PrimaryPressed = Color(0xFF031827)    // Dark Navy pressed state
    val PrimaryTint = Color(0xFFE8EFF5)       // Soft Navy tint for selected pills & badges
    val Secondary = Color(0xFFFFFFFF)         // Pure White secondary button fill
    val FocusRing = Color(0xFF06243A)         // Deep Navy focus outline

    // 5. Semantic Status Colors (Light-mode calibrated, WCAG AA >= 4.5:1)
    val Success = Color(0xFF15803D)           // Green (success / approved / paid)
    val SuccessContainer = Color(0xFFECFDF3)
    val Warning = Color(0xFFB86209)           // Orange (warning / attention / pending)
    val WarningContainer = Color(0xFFFFF7E6)
    val Error = Color(0xFFDC2626)             // Red (error / overdue / rework / destructive)
    val ErrorContainer = Color(0xFFFEF2F2)
    val Info = Color(0xFF0369A1)              // Info blue (waiting / neutral status)
    val InfoContainer = Color(0xFFEFF6FF)
    val AccentPurple = Color(0xFF6D28D9)      // Claimed task badge accent
    val AccentPurpleContainer = Color(0xFFF5F3FF)

    // 6. Border & Divider Tokens
    val BorderDefault = Color(0xFFD9E0E5)     // Official Cool Gray
    val BorderStrong = Color(0xFFBCC8D2)      // Stronger border for buttons & inputs
    val DividerSubtle = Color(0xFFE4E9EE)     // Hairline divider inside cards

    // Utility: QR high-contrast light pad for optical scanner reliability
    val QrPaperLight = Color(0xFFFFFFFF)
}

/**
 * Strict 4dp Spacing Scale: 4, 8, 12, 16, 20, 24dp.
 */
object AppSpacing {
    val Xxs: Dp = 4.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 8.dp
    val Md: Dp = 12.dp
    val Lg: Dp = 16.dp
    val Xl: Dp = 20.dp
    val Xxl: Dp = 24.dp
}

/**
 * Clean, understated border radii (8-12dp cards, 12-16dp modals).
 */
object AppRadius {
    val Sm: Dp = 4.dp
    val Md: Dp = 8.dp
    val Lg: Dp = 8.dp
    val Card: Dp = 10.dp
    val Modal: Dp = 14.dp
    val Pill: Dp = 999.dp
}

object AppElevation {
    val None: Dp = 0.dp
    val Subtle: Dp = 1.dp
    val Raised: Dp = 2.dp
    val Modal: Dp = 4.dp
}

/**
 * Standardized Material Outlined Icon Scale:
 * - Table / inline: 16dp
 * - Buttons: 18dp
 * - Main navigation: 20-22dp
 */
object AppIconSize {
    val Xs: Dp = 14.dp
    val Sm: Dp = 16.dp
    val Default: Dp = 18.dp
    val Nav: Dp = 20.dp
    val Lg: Dp = 22.dp
    val EmptyHero: Dp = 24.dp
}

object AppComponentSize {
    val MinTouchTarget: Dp = 48.dp
    val ButtonHeight: Dp = 42.dp
    val CompactButtonHeight: Dp = 36.dp
    val InputHeight: Dp = 48.dp
    val TopBarHeight: Dp = 48.dp
    val NavBarHeight: Dp = 56.dp
    val BorderHairline: Dp = 1.dp
    val MaxContentWidth: Dp = 960.dp
}

object AppMotion {
    const val FastMs: Int = 120
    const val StandardMs: Int = 200
    const val EmphasizedMs: Int = 260
}

object AppBreakpoints {
    val CompactSmall: Dp = 360.dp
    val CompactStandard: Dp = 390.dp
    val CompactLarge: Dp = 430.dp
    val TabletRail: Dp = 640.dp
    val DesktopWide: Dp = 1200.dp
}

object AppAccessibility {
    // WCAG 2.2 AA: >= 4.5:1 normal text, >= 3.0:1 large text & UI borders, >= 48dp touch targets
    const val MinContrastNormalText: Float = 4.5f
    const val MinContrastLargeText: Float = 3.0f
    val MinTouchTargetDp: Dp = 48.dp
}
