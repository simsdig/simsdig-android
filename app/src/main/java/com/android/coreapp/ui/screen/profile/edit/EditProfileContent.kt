package com.android.coreapp.ui.screen.profile.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.components.Dimens
import com.android.coreapp.ui.components.ImageCropDialog
import com.android.coreapp.ui.components.LoadingOverlay
import com.android.coreapp.ui.screen.profile.components.CountryPickerBottomSheet
import com.android.coreapp.ui.screen.profile.components.EditFieldSheet
import com.android.coreapp.ui.screen.profile.components.LocationPickerBottomSheet
import com.android.coreapp.ui.screen.profile.components.ProfileFieldItem
import com.android.coreapp.ui.screen.profile.components.ProfileAvatar
import com.android.domain.model.currentuser.LocationLevel
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.domain.common.Constant

private val SECTION_ORDER = listOf(
    FieldSection.ACCOUNT_INFO,
    FieldSection.STUDENT_IDENTITY,
    FieldSection.STUDENT_LIFE,
    FieldSection.PERSONAL_INFO,
    FieldSection.ADDRESS,
    FieldSection.PHYSICAL_DATA,
    FieldSection.OTHER_INFO,
    FieldSection.FAMILY_INFO,
    FieldSection.EDUCATION_HISTORY,
    FieldSection.MARITAL_INFO,
    FieldSection.EMPLOYMENT
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileContent(
    uiState: EditProfileUiState,
    onEvent: (EditProfileEvent) -> Unit,
    onBackClick: () -> Unit,
    onPickImageClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.isSheetVisible) {
        if (uiState.isSheetVisible) sheetState.show() else sheetState.hide()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Edit Profil",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight)
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = uiState.hasAnyPendingChanges,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                Surface(
                    shadowElevation = 12.dp,
                    color = BackgroundPaperLight
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEvent(EditProfileEvent.DiscardAllChanges) },
                            enabled = !uiState.isSavingAll,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Batalkan",
                                fontFamily = CustomFontFamily,
                                fontSize = 14.sp
                            )
                        }
                        ButtonCustom(
                            text = if (uiState.isSavingAll) "Menyimpan..." else "Simpan",
                            onClick = { onEvent(EditProfileEvent.SaveAllChanges) },
                            enabled = !uiState.isSavingAll,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            CircularProgressIndicator(color = Primary, modifier = Modifier.size(48.dp))
                            Text(
                                text = "Memuat data profil...",
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight
                            )
                        }
                    }
                }

                uiState.error != null && uiState.currentUser == null -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_error_24),
                                contentDescription = null,
                                tint = Error,
                                modifier = Modifier.size(64.dp)
                            )
                            Text(
                                text = uiState.error,
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight,
                                textAlign = TextAlign.Center
                            )
                            ButtonCustom(
                                text = "Coba Lagi",
                                onClick = { onEvent(EditProfileEvent.Retry) }
                            )
                        }
                    }
                }

                uiState.currentUser != null -> {
                    val userInfo = uiState.currentUser.user
                    val visibleSections = SECTION_ORDER.filter {
                        !uiState.fieldsBySection[it].isNullOrEmpty()
                    }
                    val safeTabIndex = if (visibleSections.isEmpty()) 0
                                       else selectedTabIndex.coerceIn(0, visibleSections.lastIndex)
                    val activeSection = visibleSections.getOrNull(safeTabIndex)
                    val activeSectionFields = activeSection?.let { uiState.fieldsBySection[it] } ?: emptyList()

                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing,
                        onRefresh = { onEvent(EditProfileEvent.Refresh) },
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {
                        // Prominent centered avatar header
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BackgroundPaperLight)
                                .padding(top = 24.dp, bottom = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatar(
                                imageUrl = userInfo.image?.let { Constant.getAssetUrl(it) },
                                name = userInfo.name,
                                isUploading = uiState.isUploadingImage,
                                onCameraClick = onPickImageClick,
                                modifier = Modifier.size(96.dp)
                            )
                            
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = userInfo.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = CustomFontFamily,
                                    color = TextPrimaryLight
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Ubah Foto Profil",
                                    fontSize = 14.sp,
                                    fontFamily = CustomFontFamily,
                                    color = Primary,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.clickable { onPickImageClick() }
                                )
                            }
                        }

                        HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                        // Material 3 Secondary Tab Row
                        if (visibleSections.isNotEmpty()) {
                            ScrollableTabRow(
                                selectedTabIndex = safeTabIndex,
                                containerColor = BackgroundPaperLight,
                                edgePadding = 16.dp,
                                divider = {},
                                indicator = { tabPositions ->
                                    if (safeTabIndex < tabPositions.size) {
                                        TabRowDefaults.SecondaryIndicator(
                                            modifier = Modifier.tabIndicatorOffset(tabPositions[safeTabIndex]),
                                            color = Primary,
                                            height = 2.5.dp
                                        )
                                    }
                                }
                            ) {
                                visibleSections.forEachIndexed { index, section ->
                                    val selected = safeTabIndex == index
                                    Tab(
                                        selected = selected,
                                        onClick = { selectedTabIndex = index },
                                        unselectedContentColor = TextSecondaryLight,
                                        selectedContentColor = Primary,
                                        text = {
                                            Text(
                                                text = section.title,
                                                fontSize = 14.sp,
                                                fontFamily = CustomFontFamily,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                        }

                        // Active section content — only one section shown at a time
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            if (activeSection == FieldSection.ADDRESS) {
                                item {
                                    AddressSectionCard(
                                        fields = activeSectionFields,
                                        isDirty = uiState.isAddressDirty,
                                        onFieldClick = { field ->
                                            onEvent(EditProfileEvent.SelectField(field.id))
                                        },
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else if (activeSection == FieldSection.FAMILY_INFO && activeSectionFields.isNotEmpty()) {
                                item {
                                    FamilySectionCard(
                                        fields = activeSectionFields,
                                        isGuardianEnabled = uiState.isGuardianEnabled,
                                        onFieldClick = { field ->
                                            onEvent(EditProfileEvent.SelectField(field.id))
                                        },
                                        onToggleGuardian = { onEvent(EditProfileEvent.ToggleGuardian) },
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            } else if (activeSectionFields.isNotEmpty()) {
                                item {
                                    SectionCard(
                                        fields = activeSectionFields,
                                        onFieldClick = { field ->
                                            onEvent(EditProfileEvent.SelectField(field.id))
                                        },
                                        modifier = Modifier.padding(16.dp)
                                    )
                                }
                            }
                            item { Spacer(modifier = Modifier.height(24.dp)) }
                        }
                        }
                    } // PullToRefreshBox
                }
            }

            LoadingOverlay(
                isLoading = uiState.isUploadingImage,
                message = "Mengunggah foto..."
            )
        }

        // Sheet for editable fields
        if (uiState.isSheetVisible && uiState.activeField != null) {
            ModalBottomSheet(
                onDismissRequest = { onEvent(EditProfileEvent.DismissSheet) },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                containerColor = BackgroundPaperLight,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(DividerLight)
                    )
                }
            ) {
                EditFieldSheet(
                    field = uiState.activeField!!,
                    value = uiState.editingValue,
                    validationError = uiState.validationError,
                    onValueChange = { onEvent(EditProfileEvent.UpdateFieldValue(it)) },
                    onCancel = { onEvent(EditProfileEvent.DismissSheet) },
                    onSave = { onEvent(EditProfileEvent.SaveProfile) },
                    onClear = { onEvent(EditProfileEvent.ClearActiveField) },
                    onDateClick = { onEvent(EditProfileEvent.ShowDatePicker) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp)
                )
            }
        }

        // Location picker
        if (uiState.isLocationPickerVisible && uiState.activeLocationLevel != null) {
            val level = uiState.activeLocationLevel
            val items = when (level) {
                LocationLevel.PROVINCE -> uiState.availableProvinces
                LocationLevel.REGENCY -> uiState.availableRegencies
                LocationLevel.DISTRICT -> uiState.availableDistricts
                LocationLevel.VILLAGE -> uiState.availableVillages
            }
            LocationPickerBottomSheet(
                selectedAddress = uiState.selectedAddress,
                currentLevel = level,
                items = items,
                isLoading = uiState.loadingLocationLevel == level,
                errorMessage = uiState.locationError,
                searchQuery = uiState.locationSearchQuery,
                onSearchQueryChanged = { onEvent(EditProfileEvent.SearchLocation(it)) },
                onItemSelected = { onEvent(EditProfileEvent.SelectLocation(level, it)) },
                onLevelSelected = { onEvent(EditProfileEvent.OpenLocationPicker(it)) },
                onClearLocation = { onEvent(EditProfileEvent.ClearLocation(it)) },
                onDismiss = { onEvent(EditProfileEvent.DismissLocationPicker) },
                onRetry = { onEvent(EditProfileEvent.RetryLocationLoad(level)) }
            )
        }

        // Country picker
        if (uiState.isCountryPickerVisible) {
            val selectedCountry = when (uiState.activeCountryPickerTarget) {
                CountryPickerTarget.NATIONALITY -> uiState.selectedNationality
                CountryPickerTarget.ADDRESS_COUNTRY -> uiState.selectedAddressCountry
            }
            val pickerTitle = when (uiState.activeCountryPickerTarget) {
                CountryPickerTarget.NATIONALITY -> "Pilih Kewarganegaraan"
                CountryPickerTarget.ADDRESS_COUNTRY -> "Pilih Negara"
            }
            CountryPickerBottomSheet(
                selectedCountry = selectedCountry,
                title = pickerTitle,
                items = uiState.availableCountries,
                isLoading = uiState.isLoadingCountries,
                errorMessage = uiState.countriesError,
                searchQuery = uiState.countriesSearchQuery,
                onSearchQueryChanged = { onEvent(EditProfileEvent.SearchCountry(it)) },
                onItemSelected = { onEvent(EditProfileEvent.SelectCountry(it)) },
                onDismiss = { onEvent(EditProfileEvent.DismissCountryPicker) },
                onRetry = { onEvent(EditProfileEvent.RetryCountriesLoad) }
            )
        }

        // Crop dialog
        if (uiState.isCropDialogVisible && uiState.tempCropBitmap != null) {
            ImageCropDialog(
                bitmap = uiState.tempCropBitmap,
                onDismiss = { onEvent(EditProfileEvent.DismissCropDialog) },
                onCropComplete = { croppedBitmap ->
                    try {
                        val outputStream = java.io.ByteArrayOutputStream()
                        var quality = 90
                        var imageBytes: ByteArray
                        do {
                            outputStream.reset()
                            croppedBitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, outputStream)
                            imageBytes = outputStream.toByteArray()
                            quality -= 10
                        } while (imageBytes.size > 5 * 1024 * 1024 && quality > 10)
                        outputStream.close()
                        croppedBitmap.recycle()
                        onEvent(EditProfileEvent.ImageCropped(imageBytes, uiState.tempFileName))
                    } catch (e: Exception) {
                        onEvent(EditProfileEvent.DismissCropDialog)
                    }
                }
            )
        }
    }
}

@Composable
private fun SectionCard(
    fields: List<EditProfileField>,
    onFieldClick: (EditProfileField) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(16.dp))
    ) {
        fields.forEachIndexed { index, field ->
            ProfileFieldItem(
                field = field,
                onClick = if (field.isEditable) { { onFieldClick(field) } } else null
            )
            if (index < fields.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp),
                    color = DividerLight,
                    thickness = 0.5.dp
                )
            }
        }
    }
}

@Composable
private fun AddressSectionCard(
    fields: List<EditProfileField>,
    isDirty: Boolean,
    onFieldClick: (EditProfileField) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(16.dp))
    ) {
        if (isDirty) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Warning.copy(alpha = 0.08f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_warning_24),
                    contentDescription = null,
                    tint = Warning,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Alamat belum disimpan, tekan Simpan di bawah",
                    fontSize = 12.sp,
                    fontFamily = CustomFontFamily,
                    color = Warning
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = DividerLight,
                thickness = 0.5.dp
            )
        }

        fields.forEachIndexed { index, field ->
            ProfileFieldItem(
                field = field,
                onClick = if (field.isEditable) { { onFieldClick(field) } } else null
            )
            if (index < fields.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 16.dp),
                    color = DividerLight,
                    thickness = 0.5.dp
                )
            }
        }
    }
}

@Composable
private fun FamilySectionCard(
    fields: List<EditProfileField>,
    isGuardianEnabled: Boolean,
    onFieldClick: (EditProfileField) -> Unit,
    onToggleGuardian: () -> Unit,
    modifier: Modifier = Modifier
) {
    val generalFields = fields.filter {
        !it.id.startsWith("father_") && !it.id.startsWith("mother_") && !it.id.startsWith("guardian_")
    }
    val fatherFields = fields.filter { it.id.startsWith("father_") }
    val motherFields = fields.filter { it.id.startsWith("mother_") }
    val guardianFields = fields.filter { it.id.startsWith("guardian_") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .border(width = 1.dp, color = DividerLight, shape = RoundedCornerShape(16.dp))
    ) {
        generalFields.forEachIndexed { index, field ->
            ProfileFieldItem(field = field, onClick = if (field.isEditable) { { onFieldClick(field) } } else null)
            if (index < generalFields.lastIndex || fatherFields.isNotEmpty() || motherFields.isNotEmpty() || guardianFields.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(start = 16.dp), color = DividerLight, thickness = 0.5.dp)
            }
        }

        if (fatherFields.isNotEmpty()) {
            FamilySubHeading(title = "Data Ayah")
            fatherFields.forEachIndexed { index, field ->
                ProfileFieldItem(field = field, onClick = if (field.isEditable) { { onFieldClick(field) } } else null)
                if (index < fatherFields.lastIndex || motherFields.isNotEmpty() || guardianFields.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp), color = DividerLight, thickness = 0.5.dp)
                }
            }
        }

        if (motherFields.isNotEmpty()) {
            FamilySubHeading(title = "Data Ibu")
            motherFields.forEachIndexed { index, field ->
                ProfileFieldItem(field = field, onClick = if (field.isEditable) { { onFieldClick(field) } } else null)
                if (index < motherFields.lastIndex || guardianFields.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp), color = DividerLight, thickness = 0.5.dp)
                }
            }
        }

        if (guardianFields.isNotEmpty()) {
            FamilySubHeading(
                title = "Data Wali",
                trailing = {
                    Text(
                        text = if (isGuardianEnabled) "Ada" else "Tidak Ada",
                        fontSize = 12.sp,
                        fontFamily = CustomFontFamily,
                        color = if (isGuardianEnabled) Primary else TextSecondaryLight
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(checked = isGuardianEnabled, onCheckedChange = { onToggleGuardian() })
                }
            )
            AnimatedVisibility(visible = isGuardianEnabled) {
                Column {
                    guardianFields.forEach { field ->
                        HorizontalDivider(modifier = Modifier.padding(start = 16.dp), color = DividerLight, thickness = 0.5.dp)
                        ProfileFieldItem(field = field, onClick = if (field.isEditable) { { onFieldClick(field) } } else null)
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilySubHeading(
    title: String,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(BackgroundDefaultLight)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}
