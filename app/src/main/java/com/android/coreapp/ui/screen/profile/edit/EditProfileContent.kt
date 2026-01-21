package com.android.coreapp.ui.screen.profile.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.CustomButton
import com.android.coreapp.ui.components.CustomDatePickerDialog
import com.android.coreapp.ui.components.FormConstants
import com.android.coreapp.ui.components.ImageCropDialog
import com.android.coreapp.ui.components.LoadingOverlay
import com.android.coreapp.ui.screen.profile.components.EditFieldSheet
import com.android.coreapp.ui.screen.profile.components.ProfileAvatar
import com.android.coreapp.ui.screen.profile.components.ProfileFieldItem
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileContent(
    uiState: EditProfileUiState,
    onEvent: (EditProfileEvent) -> Unit,
    onBackClick: () -> Unit,
    onPickImageClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Handle Sheet Visibility based on State
    LaunchedEffect(uiState.isSheetVisible) {
        if (uiState.isSheetVisible) {
            sheetState.show()
        } else {
            sheetState.hide()
        }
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
                            CircularProgressIndicator(
                                color = Primary,
                                modifier = Modifier.size(48.dp)
                            )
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
                            CustomButton(
                                text = "Coba Lagi",
                                onClick = { onEvent(EditProfileEvent.Retry) }
                            )
                        }
                    }
                }

                uiState.currentUser != null -> {
                    val userInfo = uiState.currentUser.user
                    
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(scrollState)
                            .padding(
                                horizontal = FormConstants.CONTENT_HORIZONTAL_PADDING,
                                vertical = FormConstants.HEADER_SPACING
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ProfileAvatar(
                            imageUrl = userInfo.image,
                            name = userInfo.name,
                            isUploading = uiState.isUploadingImage,
                            onCameraClick = onPickImageClick
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Ketuk untuk mengganti foto",
                            fontSize = 12.sp,
                            fontFamily = CustomFontFamily,
                            color = TextSecondaryLight
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        val sectionOrder = listOf(
                            FieldSection.ACCOUNT_INFO,
                            FieldSection.PERSONAL_INFO,
                            FieldSection.EMPLOYMENT,
                            FieldSection.PHYSICAL_DATA,
                            FieldSection.ADDRESS,
                            FieldSection.OTHER_INFO,
                            FieldSection.FAMILY_INFO
                        )

                        sectionOrder.forEach { section ->
                            val sectionFields = uiState.fieldsBySection[section]
                            if (!sectionFields.isNullOrEmpty()) {
                                ProfileSectionCard(
                                    title = section.title,
                                    fields = sectionFields,
                                    onFieldClick = { field ->
                                        onEvent(EditProfileEvent.SelectField(field.id))
                                    }
                                )
                                Spacer(modifier = Modifier.height(FormConstants.SECTION_SPACING))
                            }
                        }

                        Spacer(modifier = Modifier.height(FormConstants.SECTION_SPACING))
                    }
                }
            }
            
            LoadingOverlay(
                isLoading = uiState.isSaving,
                message = "Menyimpan..."
            )
        }
        
        // Sheet
        if (uiState.isSheetVisible && uiState.activeField != null) {
            ModalBottomSheet(
                onDismissRequest = { onEvent(EditProfileEvent.DismissSheet) },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = FormConstants.HEADER_SPACING, topEnd = FormConstants.HEADER_SPACING),
                containerColor = BackgroundPaperLight,
                dragHandle = {
                    Box(
                        modifier = Modifier
                            .padding(vertical = 12.dp)
                            .width(FormConstants.ICON_CONTAINER_SIZE)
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
                    onDateClick = { onEvent(EditProfileEvent.ShowDatePicker) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = FormConstants.HEADER_SPACING)
                        .padding(bottom = 32.dp)
                 )
            }
        }

        if (uiState.isDatePickerVisible) {
             // We need to parse initial date from editingValue (which is display formatted) back to ISO for picker?
             // Or picker takes ISO? 
             // CustomDatePickerDialog takes "yyyy-MM-dd".
             // editingValue is "d MMMM yyyy".
             // We need helper to convert display -> "yyyy-MM-dd".
             // parseDisplayToIso returns full ISO. 
             // We can use parseDisplayToIso and substring? Or just make a helper in Utils.
             // Actually parseDisplayToIso returns "yyyy-MM-dd'T'..."
             // Let's modify CustomDatePickerDialog to accept Date object or Millis? No, I can't modify it easily without checking.
             // It accepts "yyyy-MM-dd".
             // So I need a "displayToSimpleIso" helper.
             // I'll inline it here using parseDisplayToIso and taking the first part.
             
             val isoFull = parseDisplayToIso(uiState.editingValue)
             val simpleIso = if(isoFull.contains("T")) isoFull.split("T")[0] else isoFull

            CustomDatePickerDialog(
                initialDate = simpleIso.takeIf { it.isNotBlank() },
                onDateSelected = { selectedDate ->
                    // selectedDate is yyyy-MM-dd
                    onEvent(EditProfileEvent.SelectDate(selectedDate))
                },
                onDismiss = {
                    onEvent(EditProfileEvent.DismissDatePicker)
                }
            )
        }
        
        // Crop Dialog
        if (uiState.isCropDialogVisible && uiState.tempCropBitmap != null) {
            ImageCropDialog(
                bitmap = uiState.tempCropBitmap,
                onDismiss = { onEvent(EditProfileEvent.DismissCropDialog) },
                onCropComplete = { croppedBitmap ->
                     // Convert to bytes here or in ViewModel?
                     // Bitmap -> Bytes is UI/Android logic.
                     // I'll do it here.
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
                         // Error handling?
                         onEvent(EditProfileEvent.DismissCropDialog)
                    }
                }
            )
        }
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    fields: List<EditProfileField>,
    onFieldClick: (EditProfileField) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormConstants.CARD_CORNER_RADIUS))
            .background(BackgroundPaperLight)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(
                horizontal = FormConstants.SECTION_HEADER_PADDING,
                vertical = 12.dp
            )
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = FormConstants.SECTION_HEADER_PADDING),
            color = DividerLight
        )

        fields.forEachIndexed { index, field ->
            ProfileFieldItem(
                field = field,
                icon = painterResource(id = field.icon),
                onClick = if (field.isEditable) {
                    { onFieldClick(field) }
                } else null
            )
            if (index < fields.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = FormConstants.SECTION_HEADER_PADDING),
                    color = DividerLight
                )
            }
        }
    }
}
