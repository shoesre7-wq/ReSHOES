package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val ReShoesLightColorScheme = lightColorScheme(
    primary = AppColors.Primary,
    onPrimary = AppColors.TextInverted,
    primaryContainer = AppColors.PrimaryTint,
    onPrimaryContainer = AppColors.DeepNavy,
    secondary = AppColors.BrandGold,
    onSecondary = AppColors.DeepNavy,
    secondaryContainer = AppColors.GoldContainer,
    onSecondaryContainer = AppColors.DeepNavy,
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
    surfaceContainerLowest = AppColors.SurfacePrimary,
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
        colorScheme = ReShoesLightColorScheme,
        typography = Typography,
        shapes = ReShoesShapes,
        content = content
    )
}
