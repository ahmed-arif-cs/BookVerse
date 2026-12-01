package com.agcompanies.bookverse.core.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val BookVerseLightColorScheme = lightColorScheme(
    primary = AppColors.PrimaryDark,
    onPrimary = AppColors.Surface,
    primaryContainer = AppColors.Secondary,
    onPrimaryContainer = AppColors.DeepTeal,
    secondary = AppColors.Primary,
    onSecondary = AppColors.Surface,
    secondaryContainer = AppColors.Secondary,
    onSecondaryContainer = AppColors.DeepTeal,
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.Background,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.Border,
    error = AppColors.Error,
    onError = AppColors.Surface,
)

private val BookVerseShapes = Shapes(
    small = RoundedCornerShape(AppRadii.Small),
    medium = RoundedCornerShape(AppRadii.Card),
    large = RoundedCornerShape(AppRadii.Large),
)

val LocalReduceEffects = staticCompositionLocalOf { false }

@Composable
fun BookVerseTheme(
    isUrdu: Boolean = false,
    reduceEffects: Boolean = false,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalReduceEffects provides reduceEffects) {
        MaterialTheme(
            colorScheme = BookVerseLightColorScheme,
            typography = bookVerseTypography(isUrdu = isUrdu),
            shapes = BookVerseShapes,
            content = content,
        )
    }
}
