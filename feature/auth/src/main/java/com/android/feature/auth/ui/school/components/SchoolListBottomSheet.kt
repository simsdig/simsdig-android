package com.android.feature.auth.ui.school.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.feature.auth.R
import com.android.feature.auth.ui.school.SchoolUiModel
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundGreyLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolListBottomSheet(
    schools: List<SchoolUiModel>,
    searchQuery: String,
    selectedSchool: SchoolUiModel?,
    isLoading: Boolean,
    errorMessage: String?,
    onSchoolSelected: (SchoolUiModel) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    val filteredSchools = if (searchQuery.isBlank()) {
        schools
    } else {
        schools.filter {
            it.name.contains(searchQuery, ignoreCase = true)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header
            Text(
                text = "Pilih Sekolah",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            // School list
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(filteredSchools, key = { it.npsn }) { school ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSchoolSelected(school) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = school.logoUrl?.takeIf { it.isNotEmpty() },
                            contentDescription = null,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Fit,
                            fallback = painterResource(R.drawable.simsdig_logo),
                            error = painterResource(R.drawable.simsdig_logo),
                            placeholder = painterResource(R.drawable.simsdig_logo)
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        Text(
                            text = school.name,
                            fontSize = 15.sp,
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryLight,
                            maxLines = 2,
                            modifier = Modifier.weight(1f)
                        )

                        Icon(
                            painter = painterResource(id = R.drawable.ic_caret_right_24),
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Three different empty sheets: the list is still on its way, it could not be
                // loaded at all, or it simply holds nothing the query matches. Only the middle one
                // is the user's to act on, and without the retry a dropped connection would leave
                // the picker empty until the app is killed.
                if (filteredSchools.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            when {
                                isLoading -> CircularProgressIndicator(
                                    modifier = Modifier.size(28.dp),
                                    strokeWidth = 2.dp
                                )

                                errorMessage != null -> {
                                    Text(
                                        text = errorMessage,
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        textAlign = TextAlign.Center
                                    )
                                    TextButton(onClick = onRetry) {
                                        Text(
                                            text = "Coba lagi",
                                            fontSize = 14.sp,
                                            fontFamily = CustomFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                else -> Text(
                                    text = "Sekolah tidak ditemukan",
                                    fontSize = 14.sp,
                                    fontFamily = CustomFontFamily,
                                    color = TextSecondaryLight,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            // Search bar (fixed bottom)
            CoreSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChanged,
                placeholder = "Cari sekolah...",
                containerColor = BackgroundGreyLight,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .imePadding()
            )
        }
    }
}
