package com.android.feature.extracurricular.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.adaptive.readingWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.Warning
import com.android.feature.extracurricular.domain.model.ExtracurricularDetail
import com.android.feature.extracurricular.ui.JoinState
import com.android.feature.extracurricular.ui.components.ButtonCustom
import com.android.feature.extracurricular.ui.components.ContactLinks
import com.android.feature.extracurricular.ui.components.FaqItem
import com.android.feature.extracurricular.ui.components.HtmlText
import com.android.feature.extracurricular.ui.components.MemberItem
import com.android.feature.extracurricular.ui.components.ProfileAvatar
import com.android.feature.extracurricular.ui.components.ProgramCard
import com.android.feature.extracurricular.ui.components.ScheduleRow
import com.android.feature.extracurricular.ui.components.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtracurricularDetailContent(
    uiState: ExtracurricularDetailUiState,
    onBack: () -> Unit,
    onApplyClick: () -> Unit,
    onConfirmApply: () -> Unit,
    onDismissConfirm: () -> Unit,
    onRetry: () -> Unit,
    onManageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = uiState.detail?.title ?: "Detail Ekstrakurikuler",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
                actions = {
                    if (uiState.canManage) {
                        IconButton(onClick = onManageClick) {
                            Icon(
                                imageVector = Icons.Outlined.ManageAccounts,
                                contentDescription = "Kelola ekstrakurikuler",
                                tint = Primary,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
        bottomBar = {
            if (uiState.detail != null && uiState.showJoinBar) {
                BottomCtaBar(
                    joinState = uiState.joinState,
                    isJoining = uiState.isJoining,
                    rejectionNote = uiState.rejectionNote,
                    canJoin = uiState.canJoin,
                    onApplyClick = onApplyClick,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.detail == null -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }

                uiState.showError -> {
                    DetailError(
                        message = uiState.error ?: "Terjadi kesalahan",
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                    )
                }

                uiState.detail != null -> {
                    DetailBody(detail = uiState.detail, joinState = uiState.joinState)
                }
            }
        }
    }

    if (uiState.showConfirm && uiState.canJoin && uiState.detail != null) {
        ConfirmJoinSheet(
            title = uiState.detail.title,
            onConfirm = onConfirmApply,
            onDismiss = onDismissConfirm,
        )
    }
}

@Composable
private fun DetailBody(detail: ExtracurricularDetail, joinState: JoinState) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            HeroBanner(imageUrl = detail.imageUrl)
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .readingWidth()
            ) {
                Text(
                    text = detail.title,
                    fontFamily = CustomFontFamily,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                )
                if (detail.shortDescription.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = detail.shortDescription,
                        fontFamily = CustomFontFamily,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = TextSecondaryLight,
                    )
                }
                MembershipPill(joinState = joinState, modifier = Modifier.padding(top = 10.dp))
            }
        }

        if (detail.advisorName.isNotBlank()) {
            item {
                AdvisorRow(name = detail.advisorName, photoUrl = detail.advisorPhotoUrl)
            }
        }

        if (detail.contentHtml.isNotBlank()) {
            item {
                Section(title = "Tentang") {
                    HtmlText(html = detail.contentHtml)
                }
            }
        }

        detail.visionHtml?.let { vision ->
            item {
                Section(title = "Visi") { HtmlText(html = vision) }
            }
        }

        detail.missionHtml?.let { mission ->
            item {
                Section(title = "Misi") { HtmlText(html = mission) }
            }
        }

        if (detail.schedules.isNotEmpty()) {
            item {
                Section(title = "Jadwal Latihan") {
                    detail.schedules.forEach { ScheduleRow(schedule = it) }
                }
            }
        }

        if (detail.programs.isNotEmpty()) {
            item {
                Section(title = "Program") {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        detail.programs.forEach { ProgramCard(program = it) }
                    }
                }
            }
        }

        // The advisor's record carries the review queue too; this page only ever shows the roster.
        val members = detail.approvedMembers
        if (members.isNotEmpty()) {
            item {
                Section(title = "Anggota") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        members.forEach { MemberItem(member = it) }
                    }
                }
            }
        }

        if (detail.faqs.isNotEmpty()) {
            item {
                Section(title = "FAQ") {
                    detail.faqs.forEachIndexed { index, faq ->
                        FaqItem(faq = faq)
                        if (index < detail.faqs.lastIndex) {
                            HorizontalDivider(color = TextSecondaryLight.copy(alpha = 0.15f))
                        }
                    }
                }
            }
        }

        if (detail.hasContact) {
            item {
                Section(title = "Kontak") {
                    ContactLinks(detail = detail)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun HeroBanner(imageUrl: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            // Same measure as the body below it, so the banner reads as the head of this page
            // rather than a 1240dp letterbox strip above a column of text.
            .readingWidth()
            .height(200.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Primary.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Groups,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(64.dp),
            )
        }
    }
}

@Composable
private fun AdvisorRow(name: String, photoUrl: String?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .readingWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProfileAvatar(name = name, photoUrl = photoUrl, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.size(12.dp))
        Column {
            Text(
                text = "Pembina",
                fontFamily = CustomFontFamily,
                fontSize = 12.sp,
                color = TextSecondaryLight,
            )
            Text(
                text = name,
                fontFamily = CustomFontFamily,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
            )
        }
    }
}

@Composable
private fun Section(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            // Every section of the club's page — Tentang, Visi, Misi, Jadwal, Program, Anggota,
            // FAQ, Kontak — goes through here, so one cap bounds the prose, the schedule rows and
            // the member strip together instead of each growing to the width of a tablet.
            .readingWidth(),
    ) {
        SectionTitle(text = title)
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun BottomCtaBar(
    joinState: JoinState,
    isJoining: Boolean,
    rejectionNote: String?,
    canJoin: Boolean,
    onApplyClick: () -> Unit,
) {
    // The bar itself stays full-bleed so its surface still reaches both edges; only what sits on
    // it is bounded, so "Ajukan Bergabung" is a button rather than a 1240dp band of colour.
    Surface(color = BackgroundPaperLight, shadowElevation = 8.dp) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .contentWidth(),
        ) {
            when (joinState) {
                JoinState.Joined -> JoinStatusBanner(
                    color = Success,
                    icon = Icons.Filled.CheckCircle,
                    text = "Sudah Bergabung",
                )

                JoinState.Pending -> JoinStatusBanner(
                    color = Warning,
                    icon = Icons.Filled.Schedule,
                    text = "Menunggu Persetujuan",
                )

                // A rejection is no longer the end of it: the server revives the same row when a
                // turned-down applicant applies again (CR-663 era), so the door reopens here. The
                // advisor's note stays on screen — it is the reason to answer before re-applying.
                JoinState.Rejected -> Column {
                    JoinStatusBanner(
                        color = Error,
                        icon = Icons.Filled.Cancel,
                        text = "Pengajuan Ditolak",
                    )
                    if (!rejectionNote.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = rejectionNote,
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = TextSecondaryLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (canJoin) {
                        Spacer(modifier = Modifier.height(10.dp))
                        ButtonCustom(
                            text = if (isJoining) "Memproses..." else "Ajukan Lagi",
                            onClick = onApplyClick,
                            isFullWidth = true,
                            enabled = !isJoining,
                            animatedText = true,
                        )
                    }
                }

                JoinState.Idle -> ButtonCustom(
                    text = if (isJoining) "Memproses..." else "Ajukan Bergabung",
                    onClick = onApplyClick,
                    isFullWidth = true,
                    enabled = !isJoining,
                    animatedText = true,
                )
            }
        }
    }
}

@Composable
private fun JoinStatusBanner(
    color: Color,
    icon: ImageVector,
    text: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.12f)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            color = color,
        )
    }
}

@Composable
private fun MembershipPill(
    joinState: JoinState,
    modifier: Modifier = Modifier,
) {
    if (joinState == JoinState.Idle) return
    val color: Color = when (joinState) {
        JoinState.Joined -> Success
        JoinState.Rejected -> Error
        else -> Warning
    }
    val icon: ImageVector = when (joinState) {
        JoinState.Joined -> Icons.Filled.CheckCircle
        JoinState.Rejected -> Icons.Filled.Cancel
        else -> Icons.Filled.Schedule
    }
    val text = when (joinState) {
        JoinState.Joined -> "Sudah bergabung"
        JoinState.Rejected -> "Pengajuan ditolak"
        else -> "Menunggu persetujuan"
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            fontFamily = CustomFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = color,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfirmJoinSheet(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BackgroundPaperLight,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Ajukan Bergabung",
                fontFamily = CustomFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Ajukan bergabung ke \"$title\"? Pengajuanmu akan ditinjau oleh pembina.",
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 21.sp,
                color = TextSecondaryLight,
            )
            Spacer(modifier = Modifier.height(20.dp))
            ButtonCustom(
                text = "Ya, Ajukan",
                onClick = onConfirm,
                isFullWidth = true,
            )
            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Batal",
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = TextSecondaryLight,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun DetailError(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .contentWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = message,
            fontFamily = CustomFontFamily,
            fontSize = 14.sp,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp,
        )
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(onClick = onRetry) {
            Text(text = "Coba lagi", fontFamily = CustomFontFamily, fontWeight = FontWeight.SemiBold)
        }
    }
}
