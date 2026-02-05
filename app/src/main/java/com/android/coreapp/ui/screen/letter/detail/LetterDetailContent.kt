package com.android.coreapp.ui.screen.letter.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ButtonCustom
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.screen.letter.components.LetterDetailsCard
import com.android.coreapp.ui.screen.letter.components.LetterHistoryTimeline
import com.android.coreapp.ui.screen.letter.components.LetterInfoCard
import com.android.coreapp.ui.screen.letter.components.LetterPeopleCard
import com.android.coreapp.ui.screen.letter.components.LetterRecipientsCard
import com.android.coreapp.ui.screen.letter.components.LetterReplyCard
import com.android.coreapp.ui.screen.letter.components.LetterStatus
import com.android.coreapp.ui.screen.letter.components.LetterTimePeriodCard
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.domain.model.letter.LetterDetail
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LetterDetailContent(
    uiState: LetterDetailUiState,
    onEvent: (LetterDetailEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Surat",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { onEvent(LetterDetailEvent.NavigateBack) }) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_back),
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundPaperLight
                )
            )
        },
        containerColor = BackgroundDefaultLight
    ) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        LoadingAnimation(modifier = Modifier.size(120.dp))
                    }
                }
                
                uiState.letter != null -> {
                    LetterDetailView(
                        letter = uiState.letter,
                        onEvent = onEvent
                    )
                }
                
                uiState.error != null -> {
                    ErrorView(error = uiState.error)
                }
            }
        }
    }
}

@Composable
private fun LetterDetailView(
    letter: LetterDetail,
    onEvent: (LetterDetailEvent) -> Unit
) {
    val status = remember(letter.status) { mapStatus(letter.status) }
    val letterType = remember(letter.letterType) { mapLetterType(letter.letterType) }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        LetterInfoCard(
            subject = letter.subject ?: "Tanpa Subjek",
            letterNumber = letter.letterNumber ?: "-",
            letterType = letterType,
            status = status,
            approvalDate = letter.letterDate,
            letterResult = letter.letterResult,
            formatDate = ::formatDate
        )

        if (letter.applicant != null || letter.reviewer != null) {
            LetterPeopleCard(
                applicant = letter.applicant,
                reviewer = letter.reviewer
            )
        }

        if (!letter.beginDate.isNullOrEmpty() || !letter.endDate.isNullOrEmpty()) {
            val showTime = letterType == LetterType.EXIT_PERMIT || letterType == LetterType.CUSTOM
            LetterTimePeriodCard(
                startDate = letter.beginDate,
                endDate = letter.endDate,
                formatDate = ::formatDate,
                startTime = if (showTime) formatTime(letter.beginDate) else null,
                endTime = if (showTime) formatTime(letter.endDate) else null,
                isSingleDate = letterType == LetterType.EXIT_PERMIT
            )
        }

        LetterDetailsCard(
            reason = letter.reason,
            attachment = letter.attachment
        )

        if (!letter.recipients.isNullOrEmpty()) {
            LetterRecipientsCard(recipients = letter.recipients!!)
        }

        if (!letter.history.isNullOrEmpty()) {
            LetterHistoryTimeline(
                history = letter.history!!,
                mapStatus = ::mapStatus,
                formatTimestamp = ::formatTimestamp
            )
        }
        
        if (status == LetterStatus.REVISION && letter.id != null) {
            Spacer(modifier = Modifier.height(8.dp))
            ButtonCustom(
                text = "Perbaiki Surat",
                onClick = { onEvent(LetterDetailEvent.NavigateToRevise(letter.id!!)) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ErrorView(error: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_error_24),
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = Error
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Terjadi Kesalahan",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimaryLight,
            fontFamily = CustomFontFamily
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center
        )
    }
}

private fun mapStatus(status: String?): LetterStatus {
    return when (status?.uppercase()) {
        "PENDING" -> LetterStatus.PENDING
        "PROCESS" -> LetterStatus.PROCESS
        "APPROVED" -> LetterStatus.APPROVED
        "REJECTED" -> LetterStatus.REJECTED
        "REVISION" -> LetterStatus.REVISION
        "CANCELLED" -> LetterStatus.CANCELLED
        else -> LetterStatus.PENDING
    }
}

private fun mapLetterType(type: String?): LetterType {
    return when (type?.uppercase()) {
        "SURAT_TUGAS", "DUTY_ASSIGNMENT" -> LetterType.DUTY_ASSIGNMENT
        "SURAT_IZIN_KELUAR", "EXIT_PERMIT" -> LetterType.EXIT_PERMIT
        "SURAT_DISPENSASI", "DISPENSATION" -> LetterType.DISPENSATION
        "SURAT_KET_AKTIF", "ACTIVE_STUDENT" -> LetterType.ACTIVE_STUDENT
        "SURAT_REKOMENDASI", "RECOMMENDATION" -> LetterType.RECOMMENDATION
        else -> LetterType.CUSTOM
    }
}

private val INDONESIA_LOCALE = Locale.forLanguageTag("id-ID")

private fun formatDate(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"
    
    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd", INDONESIA_LOCALE),
        SimpleDateFormat("dd/MM/yyyy", INDONESIA_LOCALE),
        SimpleDateFormat("dd-MM-yyyy", INDONESIA_LOCALE)
    )
    
    val outputFormat = SimpleDateFormat("d MMM yyyy", INDONESIA_LOCALE)
    
    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(dateString)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }
    
    return dateString
}

private fun formatTimestamp(timestamp: String?): String {
    if (timestamp.isNullOrBlank()) return ""
    
    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE)
    )
    
    val outputFormat = SimpleDateFormat("d MMM, HH:mm", INDONESIA_LOCALE)
    
    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(timestamp)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }
    
    return timestamp
}

private fun formatTime(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"
    
    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE)
    )
    
    val outputFormat = SimpleDateFormat("HH:mm", INDONESIA_LOCALE)
    
    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(dateString)
            if (date != null) {
                return outputFormat.format(date)
            }
        } catch (_: Exception) {
            continue
        }
    }
    
    return "-"
}
