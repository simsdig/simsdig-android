package com.android.coreapp.ui.screen.profile.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.domain.model.currentuser.LocationItem
import com.android.domain.model.currentuser.LocationLevel
import com.android.domain.model.currentuser.UserAddress

private fun LocationLevel.label(): String = when (this) {
    LocationLevel.PROVINCE -> "Provinsi"
    LocationLevel.REGENCY -> "Kab/Kota"
    LocationLevel.DISTRICT -> "Kecamatan"
    LocationLevel.VILLAGE -> "Kelurahan/Desa"
}

private fun LocationLevel.title(): String = when (this) {
    LocationLevel.PROVINCE -> "Pilih Provinsi"
    LocationLevel.REGENCY -> "Pilih Kabupaten/Kota"
    LocationLevel.DISTRICT -> "Pilih Kecamatan"
    LocationLevel.VILLAGE -> "Pilih Kelurahan/Desa"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerBottomSheet(
    selectedAddress: UserAddress?,
    currentLevel: LocationLevel,
    items: List<LocationItem>,
    isLoading: Boolean,
    errorMessage: String?,
    searchQuery: String,
    onSearchQueryChanged: (String) -> Unit,
    onItemSelected: (LocationItem) -> Unit,
    onLevelSelected: (LocationLevel) -> Unit,
    onClearLocation: (LocationLevel) -> Unit,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val filteredItems = if (searchQuery.isBlank()) items
    else items.filter { it.name.contains(searchQuery, ignoreCase = true) }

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
            // Breadcrumb row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                LocationLevel.entries.forEachIndexed { index, level ->
                    if (level.ordinal > currentLevel.ordinal) return@forEachIndexed

                    val selectedName = when (level) {
                        LocationLevel.PROVINCE -> selectedAddress?.province?.name
                        LocationLevel.REGENCY -> selectedAddress?.regency?.name
                        LocationLevel.DISTRICT -> selectedAddress?.district?.name
                        LocationLevel.VILLAGE -> selectedAddress?.village?.name
                    }

                    val isActive = level == currentLevel
                    val label = if (!isActive && selectedName != null) selectedName else level.label()

                    if (index > 0) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                            contentDescription = null,
                            tint = TextSecondaryLight.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                        fontFamily = CustomFontFamily,
                        color = if (isActive) Primary else TextSecondaryLight,
                        modifier = if (!isActive && selectedName != null) {
                            Modifier.clickable { onLevelSelected(level) }
                        } else Modifier
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = currentLevel.title(),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight
                )
                val hasSelection = when (currentLevel) {
                    LocationLevel.PROVINCE -> selectedAddress?.province != null
                    LocationLevel.REGENCY -> selectedAddress?.regency != null
                    LocationLevel.DISTRICT -> selectedAddress?.district != null
                    LocationLevel.VILLAGE -> selectedAddress?.village != null
                }
                if (hasSelection) {
                    TextButton(onClick = { onClearLocation(currentLevel) }) {
                        Text(
                            text = "Hapus pilihan",
                            fontSize = 13.sp,
                            fontFamily = CustomFontFamily,
                            color = androidx.compose.ui.graphics.Color(0xFFD32F2F)
                        )
                    }
                }
            }

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            Box(modifier = Modifier.weight(1f)) {
                when {
                    isLoading -> CircularProgressIndicator(
                        color = Primary,
                        modifier = Modifier
                            .size(40.dp)
                            .align(Alignment.Center)
                    )
                    errorMessage != null -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Text(
                            text = errorMessage,
                            fontSize = 14.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onRetry,
                            modifier = Modifier.padding(top = 16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            Text(
                                text = "Coba Lagi",
                                fontFamily = CustomFontFamily,
                                color = androidx.compose.ui.graphics.Color.White
                            )
                        }
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp)
                    ) {
                        items(filteredItems, key = { it.code }) { item ->
                            val selectedCode = when (currentLevel) {
                                LocationLevel.PROVINCE -> selectedAddress?.province?.code
                                LocationLevel.REGENCY -> selectedAddress?.regency?.code
                                LocationLevel.DISTRICT -> selectedAddress?.district?.code
                                LocationLevel.VILLAGE -> selectedAddress?.village?.code
                            }
                            val isSelected = selectedCode == item.code

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onItemSelected(item) }
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.name,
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

                        if (filteredItems.isEmpty()) {
                            item {
                                Text(
                                    text = "Tidak ditemukan",
                                    fontSize = 14.sp,
                                    fontFamily = CustomFontFamily,
                                    color = TextSecondaryLight,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChanged,
                placeholder = {
                    Text(
                        text = "Cari...",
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
