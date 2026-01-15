package com.android.coreapp.ui.screen.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import java.io.ByteArrayOutputStream
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import com.android.coreapp.R
import com.android.coreapp.ui.components.CustomButton
import com.android.coreapp.ui.components.CustomDatePickerDialog
import com.android.coreapp.ui.components.CustomDropdownField
import com.android.coreapp.ui.components.ImageCropDialog
import com.android.coreapp.ui.components.PhoneNumberField
import com.android.coreapp.ui.theme.AvatarDefaultLight
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.InputBorderLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

// UI Constants
private object EditProfileScreenConstants {
    val CONTENT_HORIZONTAL_PADDING = 20.dp
    val CONTENT_VERTICAL_PADDING = 16.dp
    val SECTION_SPACING = 16.dp
    val HEADER_SPACING = 24.dp
    val AVATAR_SIZE = 80.dp
    val AVATAR_BORDER = 3.dp
    val ICON_SIZE = 20.dp
    val ICON_CONTAINER_SIZE = 40.dp
    val ICON_CONTAINER_RADIUS = 10.dp
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileScreen(
    modifier: Modifier = Modifier,
    navController: NavController,
    viewModel: EditProfileViewModel = koinViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    var selectedField by remember { mutableStateOf<EditProfileField?>(null) }
    var editingValue by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showBottomSheet by remember { mutableStateOf(false) }
    var showSuccessToast by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showUploadSuccessToast by remember { mutableStateOf(false) }
    var showUploadErrorToast by remember { mutableStateOf(false) }
    var uploadErrorMessage by remember { mutableStateOf("") }
    var showCropDialog by remember { mutableStateOf(false) }
    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFileName by remember { mutableStateOf("") }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        uri?.let {
            try {
                val mimeType = context.contentResolver.getType(uri)
                val allowedMimeTypes = listOf("image/jpeg", "image/jpg", "image/png", "image/webp")

                if (mimeType !in allowedMimeTypes) {
                    uploadErrorMessage = "Format file tidak didukung. Gunakan JPG, PNG, atau WebP"
                    showUploadErrorToast = true
                    return@rememberLauncherForActivityResult
                }

                val filename = context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    cursor.moveToFirst()
                    cursor.getString(nameIndex)
                } ?: "profile_image_${System.currentTimeMillis()}.jpg"

                val inputStream = context.contentResolver.openInputStream(uri)
                val originalBitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()

                if (originalBitmap != null) {
                    selectedBitmap = originalBitmap
                    selectedFileName = filename
                    showCropDialog = true
                } else {
                    uploadErrorMessage = "Gagal memuat gambar"
                    showUploadErrorToast = true
                }
            } catch (e: Exception) {
                uploadErrorMessage = "Gagal memproses gambar: ${e.message}"
                showUploadErrorToast = true
            }
        }
    }

    LaunchedEffect(uiState.saveSuccess) {
        if (uiState.saveSuccess) {
            showSuccessToast = true
            viewModel.clearSaveSuccess()
        }
    }

    LaunchedEffect(uiState.uploadImageSuccess) {
        if (uiState.uploadImageSuccess) {
            showUploadSuccessToast = true
            viewModel.clearUploadImageStatus()
        }
    }

    LaunchedEffect(uiState.uploadImageError) {
        uiState.uploadImageError?.let { error ->
            uploadErrorMessage = error
            showUploadErrorToast = true
            viewModel.clearUploadImageStatus()
        }
    }

    LaunchedEffect(showSuccessToast) {
        if (showSuccessToast) {
            delay(2000)
            showSuccessToast = false
        }
    }

    LaunchedEffect(showUploadSuccessToast) {
        if (showUploadSuccessToast) {
            delay(2000)
            showUploadSuccessToast = false
        }
    }

    LaunchedEffect(showUploadErrorToast) {
        if (showUploadErrorToast) {
            delay(3000)
            showUploadErrorToast = false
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
                    IconButton(onClick = { navController.popBackStack() }) {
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
                    // Error state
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
                                text = uiState.error ?: "Terjadi kesalahan",
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight,
                                textAlign = TextAlign.Center
                            )
                            CustomButton(
                                text = "Coba Lagi",
                                onClick = { viewModel.retry() }
                            )
                        }
                    }
                }

                uiState.currentUser != null -> {
                    val currentUser = uiState.currentUser!!
                    val userInfo = currentUser.user

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .verticalScroll(scrollState)
                            .padding(
                                horizontal = EditProfileScreenConstants.CONTENT_HORIZONTAL_PADDING,
                                vertical = EditProfileScreenConstants.HEADER_SPACING
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier.size(120.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(100.dp)
                                    .clip(CircleShape)
                                    .border(
                                        EditProfileScreenConstants.AVATAR_BORDER,
                                        Primary,
                                        CircleShape
                                    )
                                    .background(AvatarDefaultLight),
                                contentAlignment = Alignment.Center
                            ) {
                                if (!userInfo.image.isNullOrEmpty()) {
                                    AsyncImage(
                                        model = userInfo.image,
                                        contentDescription = "Foto Profil",
                                        modifier = Modifier
                                            .size(94.dp)
                                            .clip(CircleShape),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Text(
                                        text = userInfo.name.take(2).uppercase(),
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CustomFontFamily,
                                        color = Primary
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .align(Alignment.BottomEnd)
                                    .offset(x = (-4).dp, y = (-4).dp)
                                    .clip(CircleShape)
                                    .background(Primary)
                                    .clickable {
                                        imagePickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (uiState.isUploadingImage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_camera_24),
                                        contentDescription = "Ganti Foto",
                                        tint = Color.White,
                                        modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
                                    )
                                }
                            }
                        }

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
                                        if (field.isEditable) {
                                            selectedField = field
                                            editingValue = field.value
                                            validationError = null
                                            showBottomSheet = true
                                        }
                                    }
                                )
                                Spacer(modifier = Modifier.height(EditProfileScreenConstants.SECTION_SPACING))
                            }
                        }

                        Spacer(modifier = Modifier.height(EditProfileScreenConstants.SECTION_SPACING))
                    }
                }
            }


            AnimatedVisibility(
                visible = showSuccessToast,
                enter = fadeIn() + scaleIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                ),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = innerPadding.calculateTopPadding() + 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Success)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check_circle_24),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Berhasil disimpan",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily,
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showUploadSuccessToast,
                enter = fadeIn() + scaleIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                ),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = innerPadding.calculateTopPadding() + 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Success)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_check_circle_24),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Foto berhasil diperbarui",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily,
                            color = Color.White
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showUploadErrorToast,
                enter = fadeIn() + scaleIn(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                ),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = innerPadding.calculateTopPadding() + 16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Error)
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_error_24),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = uploadErrorMessage,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = CustomFontFamily,
                            color = Color.White,
                            maxLines = 2
                        )
                    }
                }
            }

            if (uiState.isSaving) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(BackgroundPaperLight)
                            .padding(24.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                color = Primary,
                                modifier = Modifier.size(EditProfileScreenConstants.ICON_CONTAINER_SIZE)
                            )
                            Text(
                                text = "Menyimpan...",
                                fontSize = 14.sp,
                                fontFamily = CustomFontFamily,
                                color = TextPrimaryLight
                            )
                        }
                    }
                }
            }
        }

        // Edit Bottom Sheet
        if (showBottomSheet && selectedField != null) {
            ModalBottomSheet(
                onDismissRequest = {
                    showBottomSheet = false
                    selectedField = null
                },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .imePadding()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 32.dp)
                ) {
                    Text(
                        text = "Edit ${selectedField!!.label}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    when (selectedField!!.fieldType) {
                        FieldType.PHONE -> {
                            PhoneNumberField(
                                label = selectedField!!.label,
                                value = editingValue,
                                onValueChange = { newValue ->
                                    editingValue = newValue
                                    validationError = selectedField!!.validator(newValue)
                                },
                                isError = validationError != null,
                                errorMessage = validationError,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        FieldType.DATE -> {
                            OutlinedTextField(
                                value = editingValue,
                                onValueChange = { },
                                readOnly = true,
                                label = {
                                    Text(
                                        text = selectedField!!.label,
                                        fontFamily = CustomFontFamily
                                    )
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showDatePicker = true }) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_calendar_24),
                                            contentDescription = "Pilih Tanggal",
                                            tint = Primary
                                        )
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showDatePicker = true },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Primary,
                                    unfocusedBorderColor = InputBorderLight,
                                    errorBorderColor = Error,
                                    focusedLabelColor = Primary,
                                    cursorColor = Primary,
                                    disabledTextColor = TextPrimaryLight,
                                    disabledBorderColor = InputBorderLight,
                                    disabledLabelColor = TextSecondaryLight
                                ),
                                enabled = false
                            )
                        }
                        FieldType.DROPDOWN -> {
                            val currentIndex = selectedField!!.optionValues.indexOf(editingValue)
                            val displayValue = if (currentIndex >= 0 && currentIndex < selectedField!!.options.size) {
                                selectedField!!.options[currentIndex]
                            } else {
                                editingValue
                            }

                            CustomDropdownField(
                                label = selectedField!!.label,
                                value = displayValue,
                                options = selectedField!!.options,
                                onValueChange = { newDisplayValue ->
                                    val selectedIndex = selectedField!!.options.indexOf(newDisplayValue)
                                    editingValue = if (selectedIndex >= 0 && selectedIndex < selectedField!!.optionValues.size) {
                                        selectedField!!.optionValues[selectedIndex]
                                    } else {
                                        newDisplayValue
                                    }
                                    validationError = null
                                },
                                isError = validationError != null,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        FieldType.NUMBER, FieldType.NIK, FieldType.NISN -> {
                            OutlinedTextField(
                                value = editingValue,
                                onValueChange = { newValue ->
                                    if (newValue.all { it.isDigit() } || newValue.isEmpty()) {
                                        editingValue = newValue
                                        validationError = selectedField!!.validator(newValue)
                                    }
                                },
                                label = {
                                    Text(
                                        text = selectedField!!.label,
                                        fontFamily = CustomFontFamily
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = selectedField!!.placeholder,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight.copy(alpha = 0.6f)
                                    )
                                },
                                isError = validationError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Primary,
                                    unfocusedBorderColor = InputBorderLight,
                                    errorBorderColor = Error,
                                    focusedLabelColor = Primary,
                                    cursorColor = Primary
                                )
                            )
                        }
                        else -> {
                            // Default text field (TEXT, EMAIL)
                            OutlinedTextField(
                                value = editingValue,
                                onValueChange = { newValue ->
                                    editingValue = newValue
                                    validationError = selectedField!!.validator(newValue)
                                },
                                label = {
                                    Text(
                                        text = selectedField!!.label,
                                        fontFamily = CustomFontFamily
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = selectedField!!.placeholder,
                                        fontFamily = CustomFontFamily,
                                        color = TextSecondaryLight.copy(alpha = 0.6f)
                                    )
                                },
                                isError = validationError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = selectedField!!.keyboardType),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Primary,
                                    unfocusedBorderColor = InputBorderLight,
                                    errorBorderColor = Error,
                                    focusedLabelColor = Primary,
                                    cursorColor = Primary
                                )
                            )
                        }
                    }

                    // Validation Error
                    AnimatedVisibility(visible = validationError != null) {
                        Row(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_error_24),
                                contentDescription = null,
                                tint = Error,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = validationError ?: "",
                                fontSize = 12.sp,
                                fontFamily = CustomFontFamily,
                                color = Error
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    sheetState.hide()
                                    showBottomSheet = false
                                    selectedField = null
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Batal",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = CustomFontFamily,
                                color = TextSecondaryLight
                            )
                        }

                        CustomButton(
                            text = "Simpan",
                            onClick = {
                                val error = selectedField!!.validator(editingValue)
                                if (error == null) {
                                    viewModel.updateField(selectedField!!.id, editingValue)
                                    viewModel.saveProfile()
                                    scope.launch {
                                        sheetState.hide()
                                        showBottomSheet = false
                                        selectedField = null
                                    }
                                } else {
                                    validationError = error
                                }
                            },
                            enabled = validationError == null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Date Picker Dialog
        if (showDatePicker && selectedField != null) {
            CustomDatePickerDialog(
                initialDate = editingValue.takeIf { it.isNotBlank() },
                onDateSelected = { selectedDate ->
                    editingValue = selectedDate
                    validationError = null
                },
                onDismiss = {
                    showDatePicker = false
                }
            )
        }

        // Image Crop Dialog
        if (showCropDialog && selectedBitmap != null) {
            ImageCropDialog(
                bitmap = selectedBitmap!!,
                onDismiss = {
                    showCropDialog = false
                    selectedBitmap?.recycle()
                    selectedBitmap = null
                },
                onCropComplete = { croppedBitmap ->
                    try {
                        val outputStream = ByteArrayOutputStream()
                        var quality = 90
                        var imageBytes: ByteArray

                        do {
                            outputStream.reset()
                            croppedBitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
                            imageBytes = outputStream.toByteArray()
                            quality -= 10
                        } while (imageBytes.size > 5 * 1024 * 1024 && quality > 10)

                        outputStream.close()
                        croppedBitmap.recycle()
                        selectedBitmap?.recycle()

                        viewModel.uploadImage(imageBytes, selectedFileName)

                        showCropDialog = false
                        selectedBitmap = null
                    } catch (e: Exception) {
                        uploadErrorMessage = "Gagal mengupload gambar: ${e.message}"
                        showUploadErrorToast = true
                        showCropDialog = false
                        selectedBitmap?.recycle()
                        selectedBitmap = null
                    }
                }
            )
        }
    }
}

/**
 * Komponen untuk menampilkan section profil dengan title dan list field
 */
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
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            color = DividerLight
        )

        // Section Fields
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
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = DividerLight
                )
            }
        }
    }
}

/**
 * Komponen untuk menampilkan field profil dengan ikon dan nilai
 * Dapat diklik jika field editable
 */
@Composable
private fun ProfileFieldItem(
    field: EditProfileField,
    icon: Painter,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val displayValue = if (field.value.isBlank()) {
        field.placeholder
    } else {
        getDisplayValue(field)
    }

    val valueColor = when {
        field.value.isBlank() -> TextSecondaryLight.copy(alpha = 0.6f)
        !field.isEditable -> TextSecondaryLight
        else -> TextPrimaryLight
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon Container
        Box(
            modifier = Modifier
                .size(EditProfileScreenConstants.ICON_CONTAINER_SIZE)
                .clip(RoundedCornerShape(EditProfileScreenConstants.ICON_CONTAINER_RADIUS))
                .background(if (field.isEditable) Primary.copy(alpha = 0.1f) else DividerLight),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = icon,
                contentDescription = null,
                tint = if (field.isEditable) Primary else TextSecondaryLight,
                modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = field.label,
                fontSize = 12.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = displayValue,
                fontSize = 15.sp,
                fontWeight = if (field.value.isBlank()) FontWeight.Normal else FontWeight.Medium,
                fontFamily = CustomFontFamily,
                color = valueColor
            )
        }

        if (field.isEditable) {
            Icon(
                painter = painterResource(id = R.drawable.ic_edit_24),
                contentDescription = "Edit ${field.label}",
                tint = Primary.copy(alpha = 0.7f),
                modifier = Modifier.size(EditProfileScreenConstants.ICON_SIZE)
            )
        }
    }
}

/**
 * Helper function untuk mendapatkan display value dari field
 * Menangani format khusus untuk dropdown dan number field
 */
private fun getDisplayValue(field: EditProfileField): String {
    if (field.value.isBlank()) return field.placeholder

    return when (field.fieldType) {
        FieldType.DROPDOWN -> {
            val index = field.optionValues.indexOf(field.value)
            if (index >= 0 && index < field.options.size) {
                field.options[index]
            } else {
                field.value
            }
        }
        FieldType.NUMBER -> {
            when (field.id) {
                "height" -> "${field.value} cm"
                "weight" -> "${field.value} kg"
                "distance" -> "${field.value} km"
                "travelTime" -> "${field.value} menit"
                else -> field.value
            }
        }
        else -> field.value
    }
}