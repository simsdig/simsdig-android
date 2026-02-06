package com.android.coreapp.ui.screen.letter.list

import androidx.compose.foundation.background
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.LetterCardShimmer
import com.android.coreapp.ui.screen.letter.components.CreateLetterFAB
import com.android.coreapp.ui.screen.letter.components.EmptyLetterState
import com.android.coreapp.ui.screen.letter.components.LetterCard
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.WhiteNeutral

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterListContent(
    uiState: LetterListState,
    onEvent: (LetterListEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Daftar Surat",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(LetterListEvent.NavigateBack) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        floatingActionButton = {
            CreateLetterFAB(
                onClick = { onEvent(LetterListEvent.NavigateToCreate) }
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { onEvent(LetterListEvent.UpdateSearchQuery(it)) },
                    modifier = Modifier.weight(1f),
                    placeholder = {
                        Text(
                            text = "Cari surat",
                            fontSize = 16.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_search_24),
                            contentDescription = "Cari",
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onEvent(LetterListEvent.UpdateSearchQuery("")) }) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_close_24),
                                    contentDescription = "Hapus",
                                    tint = TextSecondaryLight,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = WhiteNeutral,
                        focusedContainerColor = BackgroundPaperLight,
                        unfocusedContainerColor = BackgroundPaperLight
                    )
                )

                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(BackgroundPaperLight)
                            .clickable { onEvent(LetterListEvent.ToggleFilterMenu(true)) }
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_filter_24),
                            contentDescription = "Filter",
                            tint = if (uiState.selectedFilter != "Semua") Primary else TextSecondaryLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = uiState.selectedFilter,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily,
                            color = if (uiState.selectedFilter != "Semua") Primary else TextPrimaryLight
                        )
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_down_24),
                            contentDescription = null,
                            tint = TextSecondaryLight,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = uiState.isFilterMenuExpanded,
                        onDismissRequest = { onEvent(LetterListEvent.ToggleFilterMenu(false)) },
                        modifier = Modifier.background(BackgroundPaperLight)
                    ) {
                        uiState.filterOptions.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = option,
                                        fontSize = 14.sp,
                                        fontFamily = CustomFontFamily,
                                        fontWeight = if (option == uiState.selectedFilter) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (option == uiState.selectedFilter) Primary else TextPrimaryLight
                                    )
                                },
                                onClick = {
                                    onEvent(LetterListEvent.SelectFilter(option))
                                },
                                leadingIcon = {
                                    if (option == uiState.selectedFilter) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_check_24),
                                            contentDescription = null,
                                            tint = Primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            )
                        }
                    }
                }
            }

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { onEvent(LetterListEvent.Refresh) },
                modifier = Modifier
                    .fillMaxSize()
            ) {
                if (uiState.isLoading) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 20.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(5) {
                            LetterCardShimmer()
                        }
                    }
                } else if (uiState.filteredLetters.isEmpty()) {
                    EmptyLetterState(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            horizontal = 20.dp,
                            vertical = 8.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(uiState.filteredLetters, key = { it.id }) { letter ->
                            LetterCard(
                                letter = letter,
                                onClick = {
                                    onEvent(LetterListEvent.NavigateToDetail(letter.id))
                                }
                            )
                        }

                        item {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                }
            }
        }
    }
}