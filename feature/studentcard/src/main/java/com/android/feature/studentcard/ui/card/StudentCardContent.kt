package com.android.feature.studentcard.ui.card

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.feature.studentcard.ui.card.components.CardBlockerCard
import com.android.feature.studentcard.ui.card.components.CardPreview
import com.android.feature.studentcard.ui.card.components.CardStatusBadge

private val CONTENT_INSET = 16.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentCardContent(
    uiState: StudentCardUiState,
    onBackClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onFixProfileClick: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Kartu Pelajar",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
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
        containerColor = BackgroundDefaultLight,
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Primary)
            }
            return@Scaffold
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CONTENT_INSET, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            CardStatusBadge(status = uiState.status)

            uiState.card?.let { document ->
                CardPreview(document = document)

                ButtonCustom(
                    text = if (uiState.isDownloading) "Menyimpan..." else "Unduh PDF",
                    onClick = onDownloadClick,
                    enabled = uiState.canDownload,
                    modifier = Modifier.fillMaxWidth(),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }

            uiState.refusal?.let { refusal ->
                ReasonCard(message = refusal.message)
            }

            if (uiState.blockers.isNotEmpty()) {
                CardBlockerCard(
                    title = "Lengkapi data berikut dulu",
                    blockers = uiState.blockers,
                )
            }

            if (uiState.isEmpty) {
                ReasonCard(message = "Kartu pelajar belum bisa ditampilkan. Coba buka lagi sebentar lagi.")
            }

            if (uiState.showProfileAction) {
                ButtonCustom(
                    text = "Lengkapi Profil",
                    onClick = onFixProfileClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (uiState.showRetryAction || uiState.isEmpty) {
                ButtonCustom(
                    text = "Coba Lagi",
                    onClick = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ReasonCard(message: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BackgroundPaperLight)
            .padding(16.dp),
    ) {
        Text(
            text = message,
            fontSize = 14.sp,
            fontFamily = CustomFontFamily,
            color = TextPrimaryLight,
        )
    }
}
