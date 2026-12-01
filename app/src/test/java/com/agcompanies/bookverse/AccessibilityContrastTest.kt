package com.agcompanies.bookverse

import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.ContrastChecker
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityContrastTest {

    @Test
    fun `mint theme primary text, buttons, glass surface, and reader themes satisfy accessible contrast`() {
        val primaryOnBg = ContrastChecker.contrastRatio(AppColors.TextPrimary, AppColors.Background)
        val primaryOnSurface = ContrastChecker.contrastRatio(AppColors.TextPrimary, AppColors.Surface)
        val primaryOnGlass = ContrastChecker.contrastRatio(
            AppColors.TextPrimary,
            ContrastChecker.compositeOver(AppColors.GlassSurface, AppColors.Background),
        )
        val whiteOnPrimaryDark = ContrastChecker.contrastRatio(AppColors.Surface, AppColors.PrimaryDark)
        val deepTealOnSecondary = ContrastChecker.contrastRatio(AppColors.DeepTeal, AppColors.Secondary)
        val sepiaContrast = ContrastChecker.contrastRatio(AppColors.ReaderSepiaText, AppColors.ReaderSepiaBackground)
        val darkReaderContrast = ContrastChecker.contrastRatio(AppColors.ReaderDarkText, AppColors.ReaderDarkBackground)
        val secondaryOnBg = ContrastChecker.contrastRatio(AppColors.TextSecondary, AppColors.Background)
        val secondaryOnSurface = ContrastChecker.contrastRatio(AppColors.TextSecondary, AppColors.Surface)

        println(
            "WCAG Contrast Report -> " +
                "TextPrimary/Bg=${"%.2f".format(primaryOnBg)}:1, " +
                "TextPrimary/Surface=${"%.2f".format(primaryOnSurface)}:1, " +
                "TextPrimary/Glass=${"%.2f".format(primaryOnGlass)}:1, " +
                "Surface/PrimaryDark=${"%.2f".format(whiteOnPrimaryDark)}:1, " +
                "DeepTeal/Secondary=${"%.2f".format(deepTealOnSecondary)}:1, " +
                "Sepia=${"%.2f".format(sepiaContrast)}:1, " +
                "DarkReader=${"%.2f".format(darkReaderContrast)}:1, " +
                "TextSecondary/Surface=${"%.2f".format(secondaryOnSurface)}:1, " +
                "TextSecondary/Bg=${"%.2f".format(secondaryOnBg)}:1",
        )

        assertTrue("TextPrimary on Background >= 4.5 (actual $primaryOnBg)", primaryOnBg >= 4.5)
        assertTrue("TextPrimary on Surface >= 4.5 (actual $primaryOnSurface)", primaryOnSurface >= 4.5)
        assertTrue("TextPrimary on Glass >= 4.5 (actual $primaryOnGlass)", primaryOnGlass >= 4.5)
        assertTrue("Surface on PrimaryDark >= 4.5 (actual $whiteOnPrimaryDark)", whiteOnPrimaryDark >= 4.5)
        assertTrue("DeepTeal on Secondary >= 4.5 (actual $deepTealOnSecondary)", deepTealOnSecondary >= 4.5)
        assertTrue("Sepia reader >= 4.5 (actual $sepiaContrast)", sepiaContrast >= 4.5)
        assertTrue("Dark reader >= 4.5 (actual $darkReaderContrast)", darkReaderContrast >= 4.5)
        assertTrue("TextSecondary on Surface >= 4.5 (actual $secondaryOnSurface)", secondaryOnSurface >= 4.5)
        assertTrue("TextSecondary on Background >= 4.5 (actual $secondaryOnBg)", secondaryOnBg >= 4.5)
    }
}
