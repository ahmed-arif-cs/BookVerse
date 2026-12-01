package com.agcompanies.bookverse.features.catalogue.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.agcompanies.bookverse.BuildConfig
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.app.CatalogueDebugState
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing

@Composable
fun CatalogueDebugControls(
    currentState: CatalogueDebugState,
    onSelectState: (CatalogueDebugState) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.DEBUG) return

    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            shape = RoundedCornerShape(AppRadii.Small),
            border = BorderStroke(1.dp, AppColors.Border),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("debug_state_button"),
        ) {
            Icon(
                imageVector = Icons.Outlined.BugReport,
                contentDescription = null,
                tint = AppColors.PrimaryDark,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(AppSpacing.Small))
            Text(
                text = "${stringResource(R.string.debug_state_label)}: ${currentState.name.lowercase()}",
                style = MaterialTheme.typography.labelLarge.copy(color = AppColors.PrimaryDark),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            CatalogueDebugState.entries.forEach { entry ->
                DropdownMenuItem(
                    text = { Text(entry.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    onClick = {
                        expanded = false
                        onSelectState(entry)
                    },
                    modifier = Modifier.testTag("debug_state_${entry.name.lowercase()}"),
                )
            }
        }
    }
}

@Composable
fun OfflineSimulationBanner(
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(AppRadii.Small),
        color = AppColors.Secondary,
        border = BorderStroke(1.dp, AppColors.Border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = AppSpacing.Large, vertical = AppSpacing.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.Small),
        ) {
            Icon(
                imageVector = Icons.Outlined.WifiOff,
                contentDescription = null,
                tint = AppColors.DeepTeal,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(color = AppColors.DeepTeal),
            )
        }
    }
}
