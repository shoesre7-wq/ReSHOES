package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ReShoesDarkColorScheme = darkColorScheme(
    primary = AppColors.Primary,
    onPrimary = AppColors.TextInverted,
    primaryContainer = AppColors.PrimaryTint,
    onPrimaryContainer = AppColors.PrimaryHover,
    secondary = AppColors.Secondary,
    onSecondary = AppColors.TextPrimary,
    secondaryContainer = AppColors.SurfaceElevated,
    onSecondaryContainer = AppColors.TextPrimary,
    tertiary = AppColors.Info,
    onTertiary = AppColors.TextInverted,
    tertiaryContainer = AppColors.InfoContainer,
    onTertiaryContainer = AppColors.Info,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.SurfacePrimary,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceSecondary,
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceContainerLowest = AppColors.Background,
    surfaceContainerLow = AppColors.SurfacePrimary,
    surfaceContainer = AppColors.SurfaceSecondary,
    surfaceContainerHigh = AppColors.SurfaceElevated,
    surfaceContainerHighest = AppColors.ModalBackground,
    outline = AppColors.BorderStrong,
    outlineVariant = AppColors.BorderDefault,
    error = AppColors.Error,
    onError = AppColors.TextInverted,
    errorContainer = AppColors.ErrorContainer,
    onErrorContainer = AppColors.Error
)

private val ReShoesShapes = Shapes(
    extraSmall = RoundedCornerShape(AppRadius.Sm),
    small = RoundedCornerShape(AppRadius.Md),
    medium = RoundedCornerShape(AppRadius.Card),
    large = RoundedCornerShape(AppRadius.Modal),
    extraLarge = RoundedCornerShape(AppSpacing.Lg)
)

@Composable
fun ReShoesTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ReShoesDarkColorScheme,
        typography = Typography,
        shapes = ReShoesShapes,
        content = content
    )
}
