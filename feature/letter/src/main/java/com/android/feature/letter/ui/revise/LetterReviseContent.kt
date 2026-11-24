package com.android.feature.letter.ui.revise

import androidx.compose.foundation.background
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.Warning100
import com.android.core.designsystem.theme.Warning800
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.ButtonCustom
import com.android.feature.letter.ui.components.LoadingOverlay
import com.android.feature.letter.ui.request.form.RequestFormActions
import com.android.feature.letter.ui.request.form.RequestFormSections

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterReviseContent(
    uiState: LetterReviseUiState,
    formActions: RequestFormActions,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Perbaiki Pengajuan",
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
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(
                        horizontal = Dimens.CONTENT_HORIZONTAL_PADDING,
                        vertical = Dimens.HEADER_SPACING
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SECTION_SPACING)
            ) {
                if (uiState.hasTuNotes) TuNotesBanner(uiState)

                if (uiState.error != null && !uiState.isLoading) {
                    Text(
                        text = uiState.error,
                        fontSize = 14.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight,
                    )
                }

                RequestFormSections(
                    state = uiState.form,
                    errors = uiState.errors,
                    notes = uiState.itemNotes,
                    recipientOptions = uiState.studentOptions,
                    applicant = uiState.applicant,
                    isSearchingRecipients = uiState.isSearchingRecipients,
                    actions = formActions,
                )

                Spacer(modifier = Modifier.height(8.dp))

                ButtonCustom(
                    text = "Kirim Perbaikan",
                    onClick = onSubmit,
                    enabled = !uiState.isSubmitting && !uiState.isLoading && !uiState.form.isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            if (uiState.isSubmitting) {
                Box(Modifier.fillMaxSize().clickable(enabled = false, onClick = {}))
            }

            LoadingOverlay(
                isLoading = uiState.isLoading || uiState.isSubmitting,
                message = if (uiState.isLoading) "Memuat data..." else "Sedang mengirim..."
            )
        }
    }
}

/** What TU asked to be fixed: its note, then one line per item. */
@Composable
private fun TuNotesBanner(uiState: LetterReviseUiState) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.CARD_CORNER_RADIUS))
            .background(Warning100)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Catatan TU",
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CustomFontFamily,
            color = Warning800,
        )
        uiState.tuNote?.let {
            Text(text = it, fontSize = 13.sp, fontFamily = CustomFontFamily, color = TextPrimaryLight)
        }
        uiState.tuItems.forEach { item ->
            Text(
                text = "${item.item}: ${item.note}",
                fontSize = 13.sp,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight,
            )
        }
    }
}
