package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Global Design System Tokens — Premium Compact Dark UI
 * Single source of truth for Color, Spacing, Radius, Elevation, Icon,
 * Component Dimensions, Motion, Responsive Breakpoints, and Accessibility.
 */
object AppColors {
    // 4.1 Background & Surface Hierarchy (Layered dark surfaces — never pure #000000)
    val Background = Color(0xFF0B0F14)
    val SurfacePrimary = Color(0xFF111821)
    val SurfaceSecondary = Color(0xFF151E29)
    val SurfaceElevated = Color(0xFF1B2634)
    val ModalBackground = Color(0xFF202C3B)

    // 4.2 Typography Colors
    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFFA6B2C2)
    val TextMuted = Color(0xFF748195)
    val TextDisabled = Color(0xFF586575)
    val TextInverted = Color(0xFF0B0F14)

    // 4.3 Brand & Interaction Colors
    val Primary = Color(0xFF4F8CFF)
    val PrimaryHover = Color(0xFF6AA2FF)
    val PrimaryPressed = Color(0xFF3976E6)
    val PrimaryTint = Color(0xFF16253E)
    val Secondary = Color(0xFF28374B)
    val FocusRing = Color(0xFF78A8FF)

    // 4.4 Semantic Colors & Dark Tinted Surface Containers
    val Success = Color(0xFF27C58B)
    val SuccessContainer = Color(0xFF122C24)
    val Warning = Color(0xFFF4B84A)
    val WarningContainer = Color(0xFF2C2314)
    val Error = Color(0xFFF06A73)
    val ErrorContainer = Color(0xFF2F181C)
    val Info = Color(0xFF49B6D8)
    val InfoContainer = Color(0xFF132732)
    val AccentPurple = Color(0xFFA78BFA)
    val AccentPurpleContainer = Color(0xFF221D36)

    // 4.5 Border & Divider Tokens
    val BorderDefault = Color(0xFF263241)
    val BorderStrong = Color(0xFF344357)
    val DividerSubtle = Color(0xFF202B38)

    // Utility: QR high-contrast light pad for optical scanner reliability
    val QrPaperLight = Color(0xFFF8FAFC)
}

object AppSpacing {
    val Xxs: Dp = 4.dp
    val Xs: Dp = 8.dp
    val Sm: Dp = 12.dp
    val Md: Dp = 16.dp
    val Lg: Dp = 20.dp
    val Xl: Dp = 24.dp
    val Xxl: Dp = 32.dp
}

object AppRadius {
    val Sm: Dp = 8.dp
    val Md: Dp = 10.dp
    val Lg: Dp = 12.dp
    val Card: Dp = 14.dp
    val Modal: Dp = 16.dp
    val Pill: Dp = 999.dp
}

object AppElevation {
    val None: Dp = 0.dp
    val Subtle: Dp = 1.dp
    val Raised: Dp = 2.dp
    val Modal: Dp = 4.dp
}

object AppIconSize {
    val Xs: Dp = 14.dp
    val Sm: Dp = 16.dp
    val Default: Dp = 20.dp
    val Nav: Dp = 22.dp
    val Lg: Dp = 24.dp
    val EmptyHero: Dp = 28.dp
}

object AppComponentSize {
    val MinTouchTarget: Dp = 48.dp
    val ButtonHeight: Dp = 48.dp
    val CompactButtonHeight: Dp = 44.dp
    val InputHeight: Dp = 52.dp
    val TopBarHeight: Dp = 56.dp
    val NavBarHeight: Dp = 64.dp
    val BorderHairline: Dp = 1.dp
    val MaxContentWidth: Dp = 680.dp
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
    val TabletRail: Dp = 600.dp
}

object AppAccessibility {
    // WCAG 2.2 AA: >= 4.5:1 normal text, >= 3.0:1 large text & UI borders, >= 48dp touch targets
    const val MinContrastNormalText: Float = 4.5f
    const val MinContrastLargeText: Float = 3.0f
    val MinTouchTargetDp: Dp = 48.dp
}
