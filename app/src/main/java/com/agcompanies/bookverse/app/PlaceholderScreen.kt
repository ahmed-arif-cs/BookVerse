package com.agcompanies.bookverse.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.shared.components.EmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceholderScreen(
    titleKey: String,
    isStub: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = when (titleKey) {
        "achievements" -> stringResource(R.string.drawer_achievements)
        "help" -> stringResource(R.string.drawer_help)
        "about" -> stringResource(R.string.drawer_about)
        "share" -> stringResource(R.string.drawer_share)
        "rate_us" -> stringResource(R.string.drawer_rate_us)
        else -> stringResource(R.string.app_name)
    }

    Scaffold(
        modifier = modifier.testTag("placeholder_screen"),
        containerColor = AppColors.Background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(label) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = AppColors.Background,
                    titleContentColor = AppColors.TextPrimary,
                ),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyState(
                    title = if (isStub) {
                        stringResource(R.string.placeholder_stub_title, label)
                    } else {
                        stringResource(R.string.placeholder_coming_soon)
                    },
                    description = if (isStub) {
                        stringResource(R.string.placeholder_stub_desc)
                    } else {
                        stringResource(R.string.placeholder_coming_soon_desc, label)
                    },
                    icon = Icons.Outlined.Construction,
                )
            }
        }
    }
}
