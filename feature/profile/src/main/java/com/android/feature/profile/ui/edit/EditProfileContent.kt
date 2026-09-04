package com.android.feature.profile.ui.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.profile.R
import com.android.feature.profile.ui.components.ImageCropDialog
import com.android.feature.profile.ui.components.LoadingOverlay
import com.android.feature.profile.ui.components.ProfileAvatar
import com.android.feature.profile.ui.components.identityLine
import com.android.core.common.user.editor.EditProfileField
import com.android.core.common.user.editor.FieldIcon
import com.android.core.common.user.editor.FieldSection
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.LocationLevel
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import com.android.core.designsystem.adaptive.AdaptivePreviews
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.userfield.CountryPickerBottomSheet
import com.android.core.designsystem.components.userfield.EditFieldSheet
import com.android.core.designsystem.components.userfield.GuardianToggle
import com.android.core.designsystem.components.userfield.LocationPickerBottomSheet
import com.android.core.designsystem.components.userfield.ProfileFieldFamilyCard
import com.android.core.designsystem.components.userfield.ProfileFieldSectionCard
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CoreAppTheme
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.common.Constant
import kotlin.math.roundToInt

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
    actions: EditProfileActions,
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
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            // The bar keeps its full-width surface and shadow; the two buttons sit
                            // in the same 640dp column as the fields above them.
                            .contentWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { actions.onDiscardAllChanges() },
                            enabled = !uiState.isSavingAll,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (uiState.isSavingAll) Primary.copy(alpha = 0.4f) else Primary
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Primary),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = "Batalkan",
                                fontFamily = CustomFontFamily,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        ButtonCustom(
                            text = if (uiState.isSavingAll) "Menyimpan..." else "Simpan",
                            onClick = { actions.onSaveAllChanges() },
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
                                onClick = { actions.onRetry() }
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

                    val sectionCompletions = visibleSections.associateWith {
                        sectionCompletion(uiState.fieldsBySection[it].orEmpty())
                    }
                    val totalEditable = sectionCompletions.values.sumOf { it.total }
                    val totalFilled = sectionCompletions.values.sumOf { it.filled }
                    val completionPercent = if (totalEditable == 0) 1f else totalFilled.toFloat() / totalEditable
                    val emptyFieldCount = totalEditable - totalFilled

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        // Student record header — ID-card layout + completeness meter
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(BackgroundPaperLight)
                                .padding(horizontal = 16.dp, vertical = 20.dp)
                                // The paper band stays edge to edge; the avatar, the name and the
                                // completeness meter inside it are capped, so the meter does not
                                // become a metre-long ribbon on a tablet.
                                .contentWidth(),
                            verticalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProfileAvatar(
                                    imageUrl = userInfo.image?.let { Constant.getAssetUrl(it) },
                                    name = userInfo.name,
                                    isUploading = uiState.isUploadingImage,
                                    onCameraClick = onPickImageClick,
                                    size = 72.dp
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = userInfo.name,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CustomFontFamily,
                                        color = TextPrimaryLight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(5.dp))
                                    Text(
                                        text = identityLine(uiState.currentUser),
                                        fontSize = 11.sp,
                                        letterSpacing = 0.8.sp,
                                        fontWeight = FontWeight.Medium,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Ubah Foto",
                                        fontSize = 13.sp,
                                        fontFamily = CustomFontFamily,
                                        color = Primary,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { onPickImageClick() }
                                    )
                                }
                            }

                            CompletionMeter(
                                percent = completionPercent,
                                emptyCount = emptyFieldCount
                            )
                        }

                        HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

                        // Material 3 Secondary Tab Row
                        if (visibleSections.isNotEmpty()) {
                            ScrollableTabRow(
                                // Paper is painted across the full width, the tabs themselves are
                                // capped: the section switcher stays over the card it controls
                                // rather than running away from it on a wide window.
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(BackgroundPaperLight)
                                    .contentWidth(),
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
                                    val comp = sectionCompletions[section] ?: SectionCompletion(0, 0)
                                    Tab(
                                        selected = selected,
                                        onClick = { selectedTabIndex = index },
                                        unselectedContentColor = TextSecondaryLight,
                                        selectedContentColor = Primary,
                                        text = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = section.title,
                                                    fontSize = 14.sp,
                                                    fontFamily = CustomFontFamily,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                    maxLines = 1
                                                )
                                                if (comp.hasEditable) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    if (comp.isComplete) {
                                                        Icon(
                                                            painter = painterResource(id = R.drawable.ic_check_circle_24),
                                                            contentDescription = "Lengkap",
                                                            tint = Success,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = "${comp.filled}/${comp.total}",
                                                            fontSize = 11.sp,
                                                            fontFamily = CustomFontFamily,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) Primary else TextSecondaryLight.copy(alpha = 0.7f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                        }

                        // Active section content — only one section shown at a time.
                        // Pull-to-refresh hanya membungkus daftar field; header & tab tetap diam
                        // agar indikator refresh terlihat (tidak tertutup header) & gestur tertangkap.
                        PullToRefreshBox(
                            isRefreshing = uiState.isRefreshing,
                            onRefresh = { actions.onRefresh() },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (activeSection == FieldSection.ADDRESS) {
                                    item {
                                        ProfileFieldSectionCard(
                                            fields = activeSectionFields,
                                            onFieldClick = { field ->
                                                actions.onSelectField(field.id)
                                            },
                                            notice = "Alamat belum disimpan, tekan Simpan di bawah"
                                                .takeIf { uiState.isAddressDirty },
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else if (activeSection == FieldSection.FAMILY_INFO && activeSectionFields.isNotEmpty()) {
                                    item {
                                        ProfileFieldFamilyCard(
                                            fields = activeSectionFields,
                                            onFieldClick = { field ->
                                                actions.onSelectField(field.id)
                                            },
                                            guardianToggle = GuardianToggle(
                                                enabled = uiState.isGuardianEnabled,
                                                onToggle = { actions.onToggleGuardian() },
                                            ),
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                } else if (activeSectionFields.isNotEmpty()) {
                                    item {
                                        ProfileFieldSectionCard(
                                            fields = activeSectionFields,
                                            onFieldClick = { field ->
                                                actions.onSelectField(field.id)
                                            },
                                            modifier = Modifier.padding(16.dp)
                                        )
                                    }
                                }
                                item { Spacer(modifier = Modifier.height(24.dp)) }
                            }
                        }
                    }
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
                onDismissRequest = { actions.onDismissSheet() },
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
                    onValueChange = { actions.onUpdateFieldValue(it) },
                    onCancel = { actions.onDismissSheet() },
                    onSave = { actions.onSaveField() },
                    onClear = { actions.onClearActiveField() },
                    onDateClick = { actions.onShowDatePicker() },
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
                onSearchQueryChanged = { actions.onSearchLocation(it) },
                onItemSelected = { actions.onSelectLocation(level, it) },
                onLevelSelected = { actions.onOpenLocationPicker(it) },
                onClearLocation = { actions.onClearLocation(it) },
                onDismiss = { actions.onDismissLocationPicker() },
                onRetry = { actions.onRetryLocationLoad(level) }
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
                onSearchQueryChanged = { actions.onSearchCountry(it) },
                onItemSelected = { actions.onSelectCountry(it) },
                onDismiss = { actions.onDismissCountryPicker() },
                onRetry = { actions.onRetryCountriesLoad() }
            )
        }

        // Crop dialog
        if (uiState.isCropDialogVisible && uiState.tempCropBitmap != null) {
            ImageCropDialog(
                bitmap = uiState.tempCropBitmap,
                onDismiss = { actions.onDismissCropDialog() },
                onCropComplete = { croppedBitmap ->
                    // JPEG re-encoding is CPU-bound; the ViewModel does it off the main thread.
                    actions.onImageCropped(croppedBitmap, uiState.tempFileName)
                }
            )
        }
    }
}

@Composable
private fun CompletionMeter(
    percent: Float,
    emptyCount: Int,
    modifier: Modifier = Modifier
) {
    val safePercent = percent.coerceIn(0f, 1f)
    val isComplete = emptyCount <= 0
    val barColor = if (isComplete) Success else Primary
    val animatedPercent by animateFloatAsState(
        targetValue = safePercent,
        animationSpec = tween(durationMillis = 650),
        label = "completionMeter"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = "Kelengkapan data",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
            val displayPercent = if (isComplete) 100 else (safePercent * 100).roundToInt().coerceIn(0, 99)
            Text(
                text = "$displayPercent%",
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = CustomFontFamily,
                color = barColor
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DividerLight)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedPercent)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(barColor)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (isComplete) "Semua data sudah lengkap" else "$emptyCount data belum diisi",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            fontFamily = CustomFontFamily,
            color = if (isComplete) Success else TextSecondaryLight
        )
    }
}

private data class SectionCompletion(val filled: Int, val total: Int) {
    val hasEditable: Boolean get() = total > 0
    val isComplete: Boolean get() = total > 0 && filled >= total
}

private fun EditProfileField.isFilled(): Boolean =
    value.isNotBlank() && value != "-"

private fun sectionCompletion(fields: List<EditProfileField>): SectionCompletion {
    val editable = fields.filter { it.isEditable }
    return SectionCompletion(
        filled = editable.count { it.isFilled() },
        total = editable.size
    )
}

private val PreviewUser = CurrentUser(
    user = UserInfo(
        id = "u-1",
        name = "Siti Rahma Wulandari",
        nickname = null,
        email = "siti.rahma@sman1samarinda.sch.id",
        image = null,
        emailVerified = true,
        active = true,
        secondaryEmail = null,
        createdAt = null,
        updatedAt = null
    ),
    profile = UserProfile.General,
    type = UserType.GENERAL
)

private val PreviewActions = EditProfileActions(
    onRefresh = {},
    onRetry = {},
    onSelectField = {},
    onUpdateFieldValue = {},
    onSaveField = {},
    onSaveAllChanges = {},
    onDiscardAllChanges = {},
    onDismissSheet = {},
    onShowDatePicker = {},
    onClearActiveField = {},
    onToggleGuardian = {},
    onSearchLocation = {},
    onSelectLocation = { _, _ -> },
    onOpenLocationPicker = {},
    onClearLocation = {},
    onDismissLocationPicker = {},
    onRetryLocationLoad = {},
    onSearchCountry = {},
    onSelectCountry = {},
    onDismissCountryPicker = {},
    onRetryCountriesLoad = {},
    onDismissCropDialog = {},
    onImageCropped = { _, _ -> }
)

@AdaptivePreviews
@Composable
private fun EditProfileContentPreview() {
    CoreAppTheme(darkTheme = false) {
        EditProfileContent(
            uiState = EditProfileUiState(
                currentUser = PreviewUser,
                hasPendingChanges = true,
                fieldsBySection = mapOf(
                    FieldSection.ACCOUNT_INFO to listOf(
                        EditProfileField(
                            id = "name",
                            label = "Nama lengkap",
                            value = "Siti Rahma Wulandari",
                            icon = FieldIcon.PERSON
                        ),
                        EditProfileField(
                            id = "email",
                            label = "Email",
                            value = "siti.rahma@sman1samarinda.sch.id",
                            icon = FieldIcon.EMAIL,
                            isEditable = false
                        ),
                        EditProfileField(
                            id = "phone",
                            label = "Nomor telepon",
                            value = "",
                            icon = FieldIcon.PHONE
                        )
                    ),
                    FieldSection.PERSONAL_INFO to listOf(
                        EditProfileField(
                            id = "gender",
                            label = "Jenis kelamin",
                            value = "Perempuan",
                            icon = FieldIcon.GENDER
                        )
                    )
                )
            ),
            actions = PreviewActions,
            onBackClick = {},
            onPickImageClick = {}
        )
    }
}
