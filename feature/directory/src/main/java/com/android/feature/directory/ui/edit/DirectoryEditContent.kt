package com.android.feature.directory.ui.edit

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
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
import com.android.core.common.user.editor.FieldSection
import com.android.core.common.user.model.LocationLevel
import com.android.core.designsystem.R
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
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning

/**
 * Tab order. The same list the self-service editor uses, plus [FieldSection.WELFARE] — sections
 * with no fields for this person are dropped, so one order serves siswa, guru and tendik alike.
 */
private val SECTION_ORDER = listOf(
    FieldSection.ACCOUNT_INFO,
    FieldSection.STUDENT_IDENTITY,
    FieldSection.STUDENT_LIFE,
    FieldSection.PERSONAL_INFO,
    FieldSection.ADDRESS,
    FieldSection.PHYSICAL_DATA,
    FieldSection.OTHER_INFO,
    FieldSection.FAMILY_INFO,
    FieldSection.MARITAL_INFO,
    FieldSection.EDUCATION_HISTORY,
    FieldSection.WELFARE,
    FieldSection.EMPLOYMENT,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryEditContent(
    uiState: DirectoryEditUiState,
    actions: DirectoryEditActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTabIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(uiState.sheetVisible) {
        if (uiState.sheetVisible) sheetState.show() else sheetState.hide()
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Edit ${uiState.kind.title}",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            fontFamily = CustomFontFamily,
                            color = TextPrimaryLight,
                        )
                        uiState.detail?.account?.name?.takeIf { it.isNotBlank() }?.let { name ->
                            Text(
                                text = name,
                                fontSize = 12.sp,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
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
        bottomBar = {
            AnimatedVisibility(
                visible = uiState.hasChanges,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
            ) {
                Surface(shadowElevation = 12.dp, color = BackgroundPaperLight) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        // isFullWidth is left off, so ButtonCustom's own cap never applies — the
                        // width comes from this modifier and has to be capped here, or the Simpan
                        // bar is a metre-wide button over a 640dp form.
                        ButtonCustom(
                            text = if (uiState.saving) "Menyimpan..." else "Simpan Perubahan",
                            onClick = actions.onSave,
                            enabled = !uiState.saving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .contentWidth(),
                        )
                    }
                }
            }
        },
        containerColor = BackgroundDefaultLight,
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                uiState.loading -> LoadingState(modifier = Modifier.padding(innerPadding))

                uiState.showError -> ErrorState(
                    message = uiState.error.orEmpty(),
                    onRetry = actions.onRetry,
                    modifier = Modifier.padding(innerPadding),
                )

                uiState.detail != null -> {
                    val visibleSections = SECTION_ORDER.filter {
                        !uiState.fieldsBySection[it].isNullOrEmpty()
                    }
                    val safeIndex =
                        if (visibleSections.isEmpty()) 0
                        else selectedTabIndex.coerceIn(0, visibleSections.lastIndex)
                    val activeSection = visibleSections.getOrNull(safeIndex)
                    val sectionFields = activeSection?.let { uiState.fieldsBySection[it] }.orEmpty()

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        if (visibleSections.isNotEmpty()) {
                            ScrollableTabRow(
                                selectedTabIndex = safeIndex,
                                containerColor = BackgroundPaperLight,
                                edgePadding = 16.dp,
                                divider = {},
                                indicator = { tabPositions ->
                                    if (safeIndex < tabPositions.size) {
                                        TabRowDefaults.SecondaryIndicator(
                                            modifier = Modifier.tabIndicatorOffset(tabPositions[safeIndex]),
                                            color = Primary,
                                            height = 2.5.dp,
                                        )
                                    }
                                },
                            ) {
                                visibleSections.forEachIndexed { index, section ->
                                    val selected = safeIndex == index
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
                                                maxLines = 1,
                                            )
                                        },
                                    )
                                }
                            }
                            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                        }

                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            if (activeSection == FieldSection.WELFARE && !uiState.canManageAll) {
                                item {
                                    // The section cards below carry their own cap; this strip does
                                    // not, so it is capped here to line up with them.
                                    WelfareLockNotice(
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
                                            .contentWidth(),
                                    )
                                }
                            }
                            if (sectionFields.isNotEmpty()) {
                                item {
                                    when (activeSection) {
                                        FieldSection.ADDRESS -> ProfileFieldSectionCard(
                                            fields = sectionFields,
                                            onFieldClick = { actions.onSelectField(it.id) },
                                            notice = "Alamat belum disimpan, tekan Simpan di bawah"
                                                .takeIf { uiState.addressDirty },
                                            modifier = Modifier.padding(16.dp),
                                        )

                                        FieldSection.FAMILY_INFO, FieldSection.MARITAL_INFO ->
                                            ProfileFieldFamilyCard(
                                                fields = sectionFields,
                                                onFieldClick = { actions.onSelectField(it.id) },
                                                guardianToggle = uiState.guardianEnabled?.let { enabled ->
                                                    GuardianToggle(
                                                        enabled = enabled,
                                                        onToggle = actions.onToggleGuardian,
                                                    )
                                                },
                                                modifier = Modifier.padding(16.dp),
                                            )

                                        else -> ProfileFieldSectionCard(
                                            fields = sectionFields,
                                            onFieldClick = { actions.onSelectField(it.id) },
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(24.dp)) }
                        }
                    }
                }
            }
        }

        val activeField = uiState.activeField
        if (uiState.sheetVisible && activeField != null) {
            ModalBottomSheet(
                onDismissRequest = actions.onDismissSheet,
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
                            .background(DividerLight),
                    )
                },
            ) {
                EditFieldSheet(
                    field = activeField,
                    value = uiState.editingValue,
                    validationError = uiState.validationError,
                    onValueChange = actions.onUpdateFieldValue,
                    onCancel = actions.onDismissSheet,
                    onSave = actions.onSaveField,
                    onClear = actions.onClearActiveField,
                    onDateClick = {},
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 32.dp),
                )
            }
        }

        val level = uiState.activeLocationLevel
        if (uiState.locationPickerVisible && level != null) {
            LocationPickerBottomSheet(
                selectedAddress = uiState.address,
                currentLevel = level,
                items = when (level) {
                    LocationLevel.PROVINCE -> uiState.provinces
                    LocationLevel.REGENCY -> uiState.regencies
                    LocationLevel.DISTRICT -> uiState.districts
                    LocationLevel.VILLAGE -> uiState.villages
                },
                isLoading = uiState.loadingLocationLevel == level,
                errorMessage = uiState.locationError,
                searchQuery = uiState.locationQuery,
                onSearchQueryChanged = actions.onSearchLocation,
                onItemSelected = { actions.onSelectLocation(level, it) },
                onLevelSelected = actions.onOpenLocationPicker,
                onClearLocation = actions.onClearLocation,
                onDismiss = actions.onDismissLocationPicker,
                onRetry = { actions.onRetryLocationLoad(level) },
            )
        }

        if (uiState.countryPickerVisible) {
            CountryPickerBottomSheet(
                selectedCountry = when (uiState.countryTarget) {
                    DirectoryCountryTarget.NATIONALITY -> uiState.nationality
                    DirectoryCountryTarget.ADDRESS_COUNTRY -> uiState.addressCountry
                },
                title = when (uiState.countryTarget) {
                    DirectoryCountryTarget.NATIONALITY -> "Pilih Kewarganegaraan"
                    DirectoryCountryTarget.ADDRESS_COUNTRY -> "Pilih Negara"
                },
                items = uiState.countries,
                isLoading = uiState.loadingCountries,
                errorMessage = uiState.countriesError,
                searchQuery = uiState.countryQuery,
                onSearchQueryChanged = actions.onSearchCountry,
                onItemSelected = actions.onSelectCountry,
                onDismiss = actions.onDismissCountryPicker,
                onRetry = actions.onRetryCountriesLoad,
            )
        }
    }
}

/**
 * Says why the group above cannot be edited. Without it the fields read as merely empty, and an
 * operator would reasonably conclude the app is broken rather than that the permission is missing.
 */
@Composable
private fun WelfareLockNotice(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Warning.copy(alpha = 0.08f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_warning_24),
            contentDescription = null,
            tint = Warning,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Data KPS/PKH, KIP dan PIP hanya bisa diubah oleh admin penuh. " +
                "Perubahan dari akun ini akan diabaikan server.",
            fontSize = 12.sp,
            fontFamily = CustomFontFamily,
            color = Warning,
        )
    }
}

@Composable
private fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CircularProgressIndicator(color = Primary, modifier = Modifier.size(48.dp))
            Text(
                text = "Memuat data pengguna...",
                fontSize = 14.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
            )
        }
    }
}

@Composable
private fun ErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_error_24),
                contentDescription = null,
                tint = Error,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = message.ifBlank { "Gagal memuat data pengguna" },
                fontSize = 14.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                textAlign = TextAlign.Center,
            )
            ButtonCustom(text = "Coba Lagi", onClick = onRetry)
        }
    }
}
