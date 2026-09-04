package com.android.feature.classroster.ui.list

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.WindowWidth
import com.android.core.designsystem.adaptive.columns
import com.android.core.designsystem.adaptive.rememberWindowWidth
import com.android.core.designsystem.components.CoreSearchBar
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.feature.classroster.domain.model.SchoolClass
import com.android.feature.classroster.ui.components.ClassCard
import com.android.feature.classroster.ui.components.ClassRosterEmptyState
import com.android.feature.classroster.ui.components.ClassRosterErrorState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClassRosterListContent(
    uiState: ClassRosterListUiState,
    onQueryChange: (String) -> Unit,
    onAcademicYearChange: (String?) -> Unit,
    onClassClick: (SchoolClass) -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val windowWidth = rememberWindowWidth()

    // The search pill caps itself at 640dp, so on a tablet it would float centred while the year
    // chips still started at the left margin. Putting the two controls on one line keeps them
    // attached to each other and gives the pill a slot it fills instead.
    val filtersShareALine = windowWidth != WindowWidth.COMPACT

    // Two cards, not three: at the low end of EXPANDED (a 852dp unfolded foldable) three columns
    // leave about 260dp per card, which truncates the homeroom-teacher line the card exists to show.
    val classColumns = windowWidth.columns(compact = 1, medium = 2, expanded = 2)

    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kelola Kelas",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (filtersShareALine) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CoreSearchBar(
                            query = uiState.query,
                            onQueryChange = onQueryChange,
                            placeholder = "Cari nama kelas",
                            modifier = Modifier.weight(1f),
                        )
                        if (uiState.academicYears.isNotEmpty()) {
                            AcademicYearChips(
                                academicYears = uiState.academicYears,
                                selectedAcademicYear = uiState.selectedAcademicYear,
                                onAcademicYearChange = onAcademicYearChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                            )
                        }
                    }
                } else {
                    CoreSearchBar(
                        query = uiState.query,
                        onQueryChange = onQueryChange,
                        placeholder = "Cari nama kelas",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    )

                    if (uiState.academicYears.isNotEmpty()) {
                        AcademicYearChips(
                            academicYears = uiState.academicYears,
                            selectedAcademicYear = uiState.selectedAcademicYear,
                            onAcademicYearChange = onAcademicYearChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                        )
                    }
                }

                PullToRefreshBox(
                    isRefreshing = uiState.refreshing,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        uiState.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Primary)
                        }

                        uiState.showError -> ClassRosterErrorState(
                            message = uiState.error ?: "Terjadi kesalahan",
                            onRetry = onRetry,
                            modifier = Modifier.fillMaxSize(),
                        )

                        uiState.isEmpty -> ClassRosterEmptyState(
                            icon = Icons.Outlined.Groups,
                            title = "Belum ada kelas",
                            message = if (uiState.query.isBlank()) {
                                "Belum ada data rombel untuk ditampilkan."
                            } else {
                                "Tidak ada kelas yang cocok dengan pencarianmu."
                            },
                            modifier = Modifier.fillMaxSize(),
                        )

                        else -> LazyVerticalGrid(
                            columns = GridCells.Fixed(classColumns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(uiState.classes, key = { it.id }) { schoolClass ->
                                ClassCard(schoolClass = schoolClass, onClick = { onClassClick(schoolClass) })
                            }
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                Spacer(modifier = Modifier.height(80.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The academic-year filter. One row of chips, scrollable when they outrun the space given. */
@Composable
private fun AcademicYearChips(
    academicYears: List<String>,
    selectedAcademicYear: String?,
    onAcademicYearChange: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selectedAcademicYear == null,
            onClick = { onAcademicYearChange(null) },
            label = { Text("Semua tahun", fontFamily = CustomFontFamily, fontSize = 13.sp) },
            colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = Primary.copy(alpha = 0.12f),
                selectedLabelColor = Primary,
            ),
        )
        academicYears.forEach { year ->
            FilterChip(
                selected = selectedAcademicYear == year,
                onClick = { onAcademicYearChange(year) },
                label = { Text(year, fontFamily = CustomFontFamily, fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Primary.copy(alpha = 0.12f),
                    selectedLabelColor = Primary,
                ),
            )
        }
    }
}
