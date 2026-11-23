package com.android.feature.letter.ui.create

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.letter.R
import com.android.feature.letter.domain.model.request.RequestType
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.request.form.RequestFormActions
import com.android.feature.letter.ui.request.form.RequestFormSections

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterCreateContent(
    uiState: LetterCreateUiState,
    formActions: RequestFormActions,
    onBack: () -> Unit,
    onSelectType: (RequestType) -> Unit,
    onRetryTypes: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.step == CreateStep.FORM) uiState.form.type?.name.orEmpty() else "Buat Surat Baru",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (uiState.step) {
                CreateStep.PICKER -> TypePicker(uiState, onSelectType, onRetryTypes)
                CreateStep.FORM -> CreateForm(uiState, formActions, onSubmit)
            }
        }
    }
}

@Composable
private fun TypePicker(
    uiState: LetterCreateUiState,
    onSelectType: (RequestType) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        uiState.isLoadingTypes -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Primary)
        }
        uiState.typesError != null -> PickerMessage(
            message = uiState.typesError,
            actionLabel = "Coba Lagi",
            onAction = onRetry,
        )
        uiState.isTypesEmpty -> PickerMessage(
            message = "Belum ada jenis surat yang bisa diajukan.",
            actionLabel = "Muat Ulang",
            onAction = onRetry,
        )
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.CONTENT_HORIZONTAL_PADDING, vertical = Dimens.CONTENT_VERTICAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Pilih jenis surat yang ingin diajukan",
                fontSize = 14.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
            )
            uiState.groups.forEach { group ->
                Text(
                    text = group.heading,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = CustomFontFamily,
                    color = TextPrimaryLight,
                    modifier = Modifier.padding(top = 8.dp),
                )
                group.types.forEach { type -> TypeCard(type) { onSelectType(type) } }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun TypeCard(type: RequestType, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        color = BackgroundPaperLight,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = type.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
            )
            type.description?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, fontSize = 13.sp, fontFamily = CustomFontFamily, color = TextSecondaryLight)
            }
            Text(
                text = if (type.fastLane) "Langsung diproses TU" else "Perlu persetujuan dulu",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = CustomFontFamily,
                color = Primary,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun PickerMessage(message: String, actionLabel: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            fontFamily = CustomFontFamily,
            color = TextSecondaryLight,
        )
        Spacer(Modifier.height(16.dp))
        ButtonCustom(text = actionLabel, onClick = onAction)
    }
}

@Composable
private fun CreateForm(
    uiState: LetterCreateUiState,
    formActions: RequestFormActions,
    onSubmit: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(
                    horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                    vertical = Dimens.HEADER_SPACING
                ),
            verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
        ) {
            RequestFormSections(
                state = uiState.form,
                errors = uiState.errors,
                notes = emptyMap(),
                recipientOptions = uiState.studentOptions,
                applicant = uiState.applicant,
                isSearchingRecipients = uiState.isSearchingRecipients,
                actions = formActions,
            )

            Spacer(modifier = Modifier.height(8.dp))

            ButtonCustom(
                text = if (uiState.isSubmitting) "Mengirim..." else "Kirim Pengajuan",
                onClick = onSubmit,
                enabled = !uiState.isSubmitting && !uiState.form.isUploading,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(24.dp))
        }

        if (uiState.isSubmitting) {
            Box(Modifier.fillMaxSize().clickable(enabled = false, onClick = {}))
        }

        LoadingOverlay(isLoading = uiState.isSubmitting, message = "Sedang mengirim...")
    }
}
