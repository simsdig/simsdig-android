package com.android.feature.auth.ui.school.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.components.CoreSearchBarStyle
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerLow
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.auth.R
import com.android.feature.auth.ui.school.SchoolUiModel

private val RowMinHeight = 48.dp
private val RowVerticalPadding = 10.dp
private val ThumbnailSize = 56.dp
private val ThumbnailStroke = 1.dp
private val ChevronSize = 20.dp
private val SpinnerSize = 28.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolListBottomSheet(
    schools: List<SchoolUiModel>,
    searchQuery: String,
    isLoading: Boolean,
    errorMessage: String?,
    onSchoolSelected: (SchoolUiModel) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredSchools = if (searchQuery.isBlank()) {
        schools
    } else {
        schools.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = BorderRadius.xlPlus, topEnd = BorderRadius.xlPlus),
        containerColor = SurfaceContainerLow,
        scrimColor = BottomSheetDefaults.ScrimColor,
        dragHandle = { BottomSheetDefaults.DragHandle(color = MaterialTheme.colorScheme.outline) },
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Text(
                text = "Pilih Sekolah",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimaryLight,
            )

            CoreSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChanged,
                placeholder = "Cari sekolah",
                style = CoreSearchBarStyle.Filled,
            )

            LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                items(filteredSchools, key = { it.npsn }) { school ->
                    SchoolRow(school = school, onClick = { onSchoolSelected(school) })
                }

                if (filteredSchools.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(Spacing.xxl),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
                        ) {
                            when {
                                isLoading -> CircularProgressIndicator(modifier = Modifier.size(SpinnerSize))

                                errorMessage != null -> {
                                    Text(
                                        text = errorMessage,
                                        style = CustomTypography.subtitle,
                                        color = TextSecondaryLight,
                                        textAlign = TextAlign.Center,
                                    )
                                    TextButton(onClick = onRetry) { Text(text = "Coba lagi") }
                                }

                                else -> Text(
                                    text = "Sekolah tidak ditemukan",
                                    style = CustomTypography.subtitle,
                                    color = TextSecondaryLight,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SchoolRow(
    school: SchoolUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = RowMinHeight)
            .clip(RoundedCornerShape(BorderRadius.md))
            .clickable(onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        val thumbnailShape = RoundedCornerShape(BorderRadius.xs)
        AsyncImage(
            model = school.logoUrl?.takeIf { it.isNotEmpty() },
            contentDescription = null,
            modifier = Modifier
                .size(ThumbnailSize)
                .clip(thumbnailShape)
                .border(ThumbnailStroke, MaterialTheme.colorScheme.outlineVariant, thumbnailShape),
            contentScale = ContentScale.Fit,
            fallback = painterResource(R.drawable.simsdig_logo),
            error = painterResource(R.drawable.simsdig_logo),
            placeholder = painterResource(R.drawable.simsdig_logo),
        )

        Text(
            text = school.name,
            style = CustomTypography.rowTitle,
            color = TextPrimaryLight,
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )

        Icon(
            painter = painterResource(id = R.drawable.ic_caret_right_24),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(ChevronSize),
        )
    }
}
