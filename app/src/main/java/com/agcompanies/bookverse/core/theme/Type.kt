package com.agcompanies.bookverse.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.agcompanies.bookverse.R

val LatinFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val UrduFontFamily = FontFamily(
    Font(R.font.noto_nastaliq_urdu, FontWeight.Normal),
    Font(R.font.noto_nastaliq_urdu, FontWeight.Bold),
)

fun bookVerseTypography(isUrdu: Boolean): Typography {
    val family = if (isUrdu) UrduFontFamily else LatinFontFamily
    val lineHeightScale = if (isUrdu) 1.55f else 1.0f

    return Typography(
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 32.sp,
            lineHeight = (38f * lineHeightScale).sp,
            letterSpacing = if (isUrdu) 0.sp else (-0.5).sp,
            color = AppColors.TextPrimary,
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            lineHeight = (33f * lineHeightScale).sp,
            letterSpacing = if (isUrdu) 0.sp else (-0.3).sp,
            color = AppColors.TextPrimary,
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = (26f * lineHeightScale).sp,
            color = AppColors.TextPrimary,
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = (22f * lineHeightScale).sp,
            color = AppColors.TextPrimary,
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = (24f * lineHeightScale).sp,
            color = AppColors.TextPrimary,
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = (21f * lineHeightScale).sp,
            color = AppColors.TextSecondary,
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = (18f * lineHeightScale).sp,
            color = AppColors.TextPrimary,
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = 11.sp,
            lineHeight = (15f * lineHeightScale).sp,
            color = AppColors.TextSecondary,
        ),
    )
}
