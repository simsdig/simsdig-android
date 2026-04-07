package com.android.coreapp.ui.screen.school.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.domain.model.School
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchoolListBottomSheet(
    schools: List<School>,
    searchQuery: String,
    selectedSchool: School?,
    onSchoolSelected: (School) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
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
                items(filteredSchools, key = { it.id }) { school ->
                    val isSelected = selectedSchool?.id == school.id

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSchoolSelected(school) }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = school.logoResId),
                            contentDescription = school.name,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Fit
                        )

                        Spacer(modifier = Modifier.width(16.dp))

                        Text(
                            text = school.name,
                            fontSize = 15.sp,
                            fontFamily = CustomFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) Primary else TextPrimaryLight,
                            modifier = Modifier.weight(1f)
                        )

                        if (isSelected) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_check_circle_24),
                                contentDescription = "Dipilih",
                                tint = Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                if (filteredSchools.isEmpty()) {
                    item {
                        Text(
                            text = "Sekolah tidak ditemukan",
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            // Search bar (fixed bottom)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = {
                    Text(
                        text = "Cari sekolah...",
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        color = TextSecondaryLight.copy(alpha = 0.6f)
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search_24),
                        contentDescription = null,
                        tint = TextSecondaryLight,
                        modifier = Modifier.size(22.dp)
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .navigationBarsPadding()
                    .imePadding(),
                shape = RoundedCornerShape(12.dp),
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    fontFamily = CustomFontFamily
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = InputBorderLight
                )
            )
        }
    }
}
