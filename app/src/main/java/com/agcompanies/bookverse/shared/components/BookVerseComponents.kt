package com.agcompanies.bookverse.shared.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agcompanies.bookverse.R
import com.agcompanies.bookverse.core.theme.AppColors
import com.agcompanies.bookverse.core.theme.AppRadii
import com.agcompanies.bookverse.core.theme.AppSpacing
import com.agcompanies.bookverse.core.theme.LocalReduceEffects
import com.agcompanies.bookverse.core.theme.UrduFontFamily
import com.agcompanies.bookverse.features.catalogue.domain.Book
import com.agcompanies.bookverse.features.catalogue.domain.BookLanguage

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = AppRadii.Card,
    showBorder: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reduceEffects = LocalReduceEffects.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgColor = if (reduceEffects) AppColors.Surface else AppColors.GlassSurface
    val border = if (showBorder) {
        BorderStroke(1.dp, if (reduceEffects) AppColors.Border else AppColors.GlassBorder)
    } else {
        null
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = bgColor,
        border = border,
        tonalElevation = if (reduceEffects) 0.dp else 2.dp,
        shadowElevation = if (reduceEffects) 0.dp else 4.dp,
        content = content,
    )
}

@Composable
fun BookCardSurface(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    GlassSurface(
        modifier = modifier,
        cornerRadius = AppRadii.Card,
        showBorder = true,
        content = content,
    )
}

enum class PillButtonVariant { PRIMARY, SECONDARY, OUTLINED }

@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PillButtonVariant = PillButtonVariant.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val contentPadding = PaddingValues(horizontal = AppSpacing.XLarge, vertical = AppSpacing.Medium)
    if (variant == PillButtonVariant.OUTLINED) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            border = BorderStroke(1.dp, AppColors.PrimaryDark),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppColors.PrimaryDark),
            contentPadding = contentPadding,
            modifier = modifier.minimumInteractiveComponentSize(),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.Small))
            }
            Text(label)
        }
    } else {
        val container = if (variant == PillButtonVariant.PRIMARY) AppColors.PrimaryDark else AppColors.Secondary
        val contentColor = if (variant == PillButtonVariant.PRIMARY) AppColors.Surface else AppColors.DeepTeal
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = container,
                contentColor = contentColor,
            ),
            contentPadding = contentPadding,
            modifier = modifier.minimumInteractiveComponentSize(),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.Small))
            }
            Text(label)
        }
    }
}

@Composable
fun BookCoverArt(
    book: Book,
    modifier: Modifier = Modifier,
) {
    val words = book.title.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
    val initials = words.joinToString("") { it.take(1).uppercase() }.ifEmpty { "BV" }
    val coverCd = stringResource(R.string.cd_book_cover, book.title)
    val isUrduBook = book.language == BookLanguage.UR

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(AppRadii.Card))
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(AppColors.Secondary, AppColors.Primary),
                ),
            )
            .semantics { contentDescription = coverCd },
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(AppSpacing.Small),
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = if (isUrduBook) UrduFontFamily else MaterialTheme.typography.headlineMedium.fontFamily,
                    color = AppColors.DeepTeal,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
            Spacer(Modifier.height(2.dp))
            val coverBadge = if (book.license.startsWith("MOCK")) {
                stringResource(R.string.cover_mock_badge)
            } else {
                book.format.extension.uppercase()
            }
            Text(
                text = coverBadge,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = AppColors.DeepTeal,
                    letterSpacing = 1.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun CatalogueBookCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val isUrduBook = book.language == BookLanguage.UR
    val titleStyle = if (isUrduBook) {
        MaterialTheme.typography.titleMedium.copy(
            fontFamily = UrduFontFamily,
            lineHeight = 28.sp,
        )
    } else {
        MaterialTheme.typography.titleMedium
    }
    val authorStyle = if (isUrduBook) {
        MaterialTheme.typography.bodyMedium.copy(
            fontFamily = UrduFontFamily,
            lineHeight = 24.sp,
        )
    } else {
        MaterialTheme.typography.bodyMedium
    }

    Card(
        shape = RoundedCornerShape(AppRadii.Card),
        colors = CardDefaults.cardColors(containerColor = AppColors.Surface),
        border = BorderStroke(1.dp, AppColors.Border),
        modifier = modifier
            .testTag("book_card_${book.id}")
            .minimumInteractiveComponentSize()
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(AppSpacing.Small),
        ) {
            BookCoverArt(
                book = book,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .aspectRatio(0.75f, matchHeightConstraintsFirst = false),
            )
            Spacer(Modifier.height(AppSpacing.Small))
            Text(
                text = book.title,
                style = titleStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = book.authorLabel,
                style = authorStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Spacer(Modifier.height(AppSpacing.XSmall))
                val badge = if (book.license.startsWith("MOCK")) {
                    stringResource(R.string.badge_mock_public_domain)
                } else {
                    book.license
                }
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelLarge.copy(color = AppColors.PrimaryDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (action != null) {
            Spacer(Modifier.width(AppSpacing.Medium))
            action()
        }
    }
}

@Composable
fun EmptyState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.AutoStories,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.XXLarge),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppColors.PrimaryDark,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(AppSpacing.Large))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppSpacing.Small))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ErrorState(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(AppSpacing.XXLarge),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = AppColors.Error,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(AppSpacing.Large))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(AppSpacing.Small))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun LoadingSkeleton(
    lines: Int = 3,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        for (i in 0 until lines) {
            val fraction = if (i == lines - 1) 0.62f else 1f
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(AppSpacing.Large)
                    .clip(RoundedCornerShape(AppRadii.Small))
                    .background(AppColors.Skeleton),
            )
            Spacer(Modifier.height(AppSpacing.Medium))
        }
    }
}
