package com.agcompanies.bookverse.features.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.features.reader.application.ReaderColorTheme
import com.agcompanies.bookverse.features.reader.application.ReaderFontFamily
import com.agcompanies.bookverse.features.reader.application.ReaderPreferences
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettingsSheet(
    preferences: ReaderPreferences,
    onFontSizeChange: (Float) -> Unit,
    onFontFamilyChange: (ReaderFontFamily) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onColorThemeChange: (ReaderColorTheme) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var fontDropdownExpanded by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.PageHorizontal, vertical = AppSpacing.Medium),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.Medium),
        ) {
            Text(
                text = stringResource(R.string.reader_appearance_title),
                style = MaterialTheme.typography.titleLarge,
            )

            Text(
                text = stringResource(R.string.reader_font_size, preferences.fontSize.toInt()),
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = preferences.fontSize,
                onValueChange = onFontSizeChange,
                valueRange = 16f..34f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.PrimaryDark,
                    activeTrackColor = AppColors.Primary,
                ),
            )

            Text(
                text = stringResource(R.string.reader_font_family),
                style = MaterialTheme.typography.labelLarge,
            )
            Box {
                val currentFamilyLabel = when (preferences.fontFamily) {
                    ReaderFontFamily.SYSTEM -> stringResource(R.string.reader_font_system)
                    ReaderFontFamily.SERIF -> stringResource(R.string.reader_font_serif)
                    ReaderFontFamily.NASTALIQ -> stringResource(R.string.reader_font_nastaliq)
                }
                OutlinedButton(
                    onClick = { fontDropdownExpanded = true },
                    shape = RoundedCornerShape(AppRadii.Small),
                    border = BorderStroke(1.dp, AppColors.Border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize(),
                ) {
                    Text(currentFamilyLabel, color = AppColors.TextPrimary)
                }
                DropdownMenu(
                    expanded = fontDropdownExpanded,
                    onDismissRequest = { fontDropdownExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reader_font_system)) },
                        onClick = {
                            fontDropdownExpanded = false
                            onFontFamilyChange(ReaderFontFamily.SYSTEM)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reader_font_serif)) },
                        onClick = {
                            fontDropdownExpanded = false
                            onFontFamilyChange(ReaderFontFamily.SERIF)
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.reader_font_nastaliq)) },
                        onClick = {
                            fontDropdownExpanded = false
                            onFontFamilyChange(ReaderFontFamily.NASTALIQ)
                        },
                    )
                }
            }

            val formattedLineHeight = String.format(Locale.US, "%.1f", preferences.lineHeight)
            Text(
                text = stringResource(R.string.reader_line_spacing, formattedLineHeight),
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = preferences.lineHeight,
                onValueChange = onLineHeightChange,
                valueRange = 1.4f..2.5f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.PrimaryDark,
                    activeTrackColor = AppColors.Primary,
                ),
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val themes = listOf(
                    ReaderColorTheme.LIGHT to stringResource(R.string.reader_theme_light),
                    ReaderColorTheme.SEPIA to stringResource(R.string.reader_theme_sepia),
                    ReaderColorTheme.DARK to stringResource(R.string.reader_theme_dark),
                )
                themes.forEachIndexed { index, (theme, label) ->
                    SegmentedButton(
                        selected = preferences.colorTheme == theme,
                        onClick = { onColorThemeChange(theme) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themes.size),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = AppColors.Secondary,
                            activeContentColor = AppColors.DeepTeal,
                        ),
                    ) {
                        Text(label)
                    }
                }
            }

            Text(
                text = stringResource(R.string.reader_brightness, (preferences.brightness * 100).toInt()),
                style = MaterialTheme.typography.labelLarge,
            )
            Slider(
                value = preferences.brightness,
                onValueChange = onBrightnessChange,
                valueRange = 0.55f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = AppColors.PrimaryDark,
                    activeTrackColor = AppColors.Primary,
                ),
            )
            Spacer(Modifier.height(AppSpacing.Large))
        }
    }
}
