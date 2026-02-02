package com.android.coreapp.ui.screen.letter.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.LoadingAnimation
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.screen.letter.components.LetterStatus
import com.android.coreapp.ui.screen.letter.components.LetterType
import com.android.coreapp.ui.theme.BackgroundDefaultLight
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Error
import com.android.coreapp.ui.theme.ErrorLight
import com.android.coreapp.ui.theme.Info
import com.android.coreapp.ui.theme.InfoLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.SuccessLight
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.coreapp.ui.theme.Warning
import com.android.coreapp.ui.theme.WarningLight
import com.android.domain.model.letter.History
import com.android.domain.model.letter.UserInfo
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
                        "Detail Surat",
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
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingAnimation(modifier = Modifier.size(150.dp))
                }
            } else if (uiState.letter != null) {
                val letter = uiState.letter
                val status = remember(letter.status) { mapStatus(letter.status) }
                val letterType = remember(letter.letterType) { mapType(letter.letterType) }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    // 1. Header Section (Hero)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Status Pill
                        StatusPill(status = status)
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        // Subject
                        Text(
                            text = letter.subject ?: "Tanpa Subjek",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = TextPrimaryLight,
                            textAlign = TextAlign.Center,
                            lineHeight = 30.sp
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Type
                        Text(
                            text = getLetterTypeText(letterType),
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            color = TextSecondaryLight,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    // 2. Date Range Card
                    DateRangeCard(
                        startDate = letter.beginDate,
                        endDate = letter.endDate,
                        status = status
                    )

                    // 3. Official Details Grid (Number & Date)
                    if (!letter.letterNumber.isNullOrEmpty() || !letter.letterDate.isNullOrEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            if (!letter.letterNumber.isNullOrEmpty()) {
                                MetaDataCard(
                                    label = "Nomor Surat",
                                    value = letter.letterNumber!!,
                                    icon = R.drawable.ic_badge_24,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (!letter.letterDate.isNullOrEmpty()) {
                                MetaDataCard(
                                    label = "Tanggal Surat",
                                    value = letter.letterDate!!,
                                    icon = R.drawable.ic_calendar_24,
                                    isDate = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 4. Reason / Description
                    SectionCard(title = "Keterangan", icon = R.drawable.ic_description_24) {
                        if (!letter.reason.isNullOrEmpty()) {
                            Text(
                                text = letter.reason!!,
                                fontFamily = CustomFontFamily,
                                fontSize = 15.sp,
                                color = TextPrimaryLight,
                                lineHeight = 24.sp
                            )
                        } else {
                            Text(
                                text = "Tidak ada keterangan tambahan.",
                                fontFamily = CustomFontFamily,
                                fontSize = 14.sp,
                                color = TextSecondaryLight,
                                fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                            )
                        }
                    }

                    // 5. Attachment (If exists)
                    if (!letter.attachment.isNullOrEmpty()) {
                        AttachmentCard(url = letter.attachment!!)
                    }

                    // 6. People (Tabs/Cards)
                    SectionCard(title = "Pihak Terkait", icon = R.drawable.ic_person_24) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            if (letter.applicant != null) {
                                UserProfileRow(
                                    role = "Pemohon",
                                    user = letter.applicant!!,
                                    isReviewer = false
                                )
                            }
                            
                            if (letter.reviewer != null) {
                                HorizontalDivider(color = BackgroundDefaultLight)
                                UserProfileRow(
                                    role = "Penyetuju",
                                    user = letter.reviewer!!,
                                    isReviewer = true
                                )
                            }
                        }
                    }

                    // 7. Timeline History
                    if (!letter.history.isNullOrEmpty()) {
                        Text(
                            text = "Riwayat Status",
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextPrimaryLight,
                            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                        )
                        
                        Card(
                            colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(20.dp)) {
                                letter.history!!.forEachIndexed { index, history ->
                                    ModernTimelineItem(
                                        history = history,
                                        isLast = index == letter.history!!.lastIndex,
                                        isFirst = index == 0
                                    )
                                }
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                }
            } else if (uiState.error != null) {
                ErrorState(error = uiState.error)
            }
        }
    }
}

// --- polished Components ---

@Composable
fun StatusPill(status: LetterStatus) {
    val animatedScale by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "statusScale"
    )

    AnimatedContent(
        targetState = status,
        transitionSpec = {
            (fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.8f))
                .togetherWith(fadeOut(animationSpec = tween(200)) + scaleOut(targetScale = 0.8f))
        },
        label = "statusTransition"
    ) { targetStatus ->
        val (targetColor, targetIcon, targetText) = getStatusInfo(targetStatus)

        Surface(
            color = targetColor.copy(alpha = 0.12f),
            shape = RoundedCornerShape(50),
            shadowElevation = 2.dp,
            modifier = Modifier.scale(animatedScale)
        ) {
            Row(
                modifier = Modifier
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                targetColor.copy(alpha = 0.15f),
                                targetColor.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                targetColor.copy(alpha = 0.4f),
                                targetColor.copy(alpha = 0.2f)
                            )
                        ),
                        shape = RoundedCornerShape(50)
                    )
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(targetColor.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = targetIcon),
                        contentDescription = null,
                        tint = targetColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = targetText,
                    color = targetColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun DateRangeCard(
    startDate: String?,
    endDate: String?,
    status: LetterStatus = LetterStatus.PENDING
) {
    // Dynamic color based on status
    val primaryColor = getStatusBackgroundColor(status)

    // Animated color for dynamic status changes
    val animatedColor by animateColorAsState(
        targetValue = primaryColor,
        animationSpec = tween(durationMillis = 400),
        label = "dateCardColor"
    )

    Card(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = animatedColor.copy(alpha = 0.3f),
                spotColor = animatedColor.copy(alpha = 0.2f)
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            animatedColor,
                            animatedColor.copy(alpha = 0.85f)
                        )
                    )
                )
                .fillMaxWidth()
        ) {
            // Decorative circles
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 8.dp, end = 16.dp)
                    .size(60.dp)
                    .background(Color.White.copy(alpha = 0.08f), CircleShape)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 4.dp, start = 24.dp)
                    .size(40.dp)
                    .background(Color.White.copy(alpha = 0.06f), CircleShape)
            )

            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar_24),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Mulai",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = parseAndFormatDate(startDate),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        letterSpacing = 0.3.sp
                    )
                }

                // Arrow indicator
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color.White.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                        contentDescription = "to",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_calendar_24),
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Selesai",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontFamily = CustomFontFamily,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = parseAndFormatDate(endDate),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = CustomFontFamily,
                        letterSpacing = 0.3.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MetaDataCard(
    label: String,
    value: String,
    icon: Int,
    isDate: Boolean = false,
    modifier: Modifier = Modifier
) {
    val displayValue = if (isDate) parseAndFormatDateFull(value) else value

    Card(
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.shadow(
            elevation = 2.dp,
            shape = RoundedCornerShape(16.dp),
            ambientColor = Primary.copy(alpha = 0.08f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Primary.copy(alpha = 0.12f),
                                Primary.copy(alpha = 0.05f)
                            )
                        ),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                color = TextSecondaryLight,
                fontFamily = CustomFontFamily,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.3.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = displayValue,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun SectionCard(
    title: String,
    icon: Int,
    accentColor: Color = Primary,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = accentColor.copy(alpha = 0.1f)
            )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.15f),
                                    accentColor.copy(alpha = 0.08f)
                                )
                            ),
                            shape = RoundedCornerShape(10.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = icon),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = title,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = TextPrimaryLight,
                    letterSpacing = 0.3.sp
                )
            }
            Spacer(modifier = Modifier.height(18.dp))
            content()
        }
    }
}

@Composable
fun AttachmentCard(url: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 2.dp,
                shape = RoundedCornerShape(16.dp),
                ambientColor = Primary.copy(alpha = 0.1f)
            ),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Primary.copy(alpha = 0.3f),
                    Primary.copy(alpha = 0.1f)
                )
            )
        )
    ) {
        Row(
            modifier = Modifier
                .clickable { /* TODO: Open Attachment */ }
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Primary.copy(alpha = 0.15f),
                                Primary.copy(alpha = 0.08f)
                            )
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_folder),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lampiran Dokumen",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Ketuk untuk melihat file",
                    fontSize = 13.sp,
                    color = Primary,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Medium
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(Primary.copy(alpha = 0.1f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun UserProfileRow(role: String, user: UserInfo, isReviewer: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ProfileAvatar(
            name = user.name,
            photoUrl = user.image,
            modifier = Modifier.size(48.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = role,
                    fontSize = 12.sp,
                    color = if (isReviewer) Primary else TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    fontWeight = FontWeight.Medium
                )
                if (isReviewer) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        painter = painterResource(id = R.drawable.ic_verified_24),
                        contentDescription = "Verified",
                        tint = Primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = user.name ?: "Unknown",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily
            )
            if (!user.email.isNullOrEmpty()) {
                Text(
                    text = user.email ?: "",
                    fontSize = 13.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }
        }
    }
}

@Composable
fun ModernTimelineItem(history: History, isLast: Boolean, isFirst: Boolean) {
    val status = remember(history.status) { mapStatus(history.status) }
    val (color, icon, _) = getStatusInfo(status)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(32.dp)
        ) {
            if (!isFirst) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(8.dp)
                        .background(BackgroundDefaultLight)
                )
            } else {
                 Spacer(modifier = Modifier.height(8.dp))
            }

            Box(
                modifier = Modifier
                    .size(24.dp)
                    .background(color.copy(alpha = 0.15f), CircleShape)
                    .border(2.dp, BackgroundPaperLight, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                 Icon(
                    painter = painterResource(id = icon),
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(12.dp)
                )
            }

            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(BackgroundDefaultLight)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Content
        Column(modifier = Modifier.padding(bottom = if (isLast) 0.dp else 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = history.status ?: "Updated",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
                Text(
                    text = formatTimestamp(history.timestamp),
                    fontSize = 11.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            
            if (history.actor != null) {
                Text(
                    text = "oleh ${history.actor?.name}",
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }

            if (!history.note.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = BackgroundDefaultLight.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(
                        topStart = 0.dp,
                        topEnd = 12.dp,
                        bottomStart = 12.dp,
                        bottomEnd = 12.dp
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = history.note ?: "",
                        fontSize = 13.sp,
                        color = TextPrimaryLight.copy(alpha = 0.8f),
                        fontFamily = CustomFontFamily,
                        modifier = Modifier.padding(10.dp),
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorState(error: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            painter = painterResource(id = R.drawable.ic_error_24),
            contentDescription = null,
            tint = Error,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Terjadi Kesalahan",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = TextPrimaryLight,
            fontFamily = CustomFontFamily
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = error,
            color = TextSecondaryLight,
            fontFamily = CustomFontFamily,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}

// --- Mappers ---

private fun mapStatus(status: String?): LetterStatus {
    return when (status?.uppercase()) {
        "PENDING" -> LetterStatus.PENDING
        "PROCESS" -> LetterStatus.PROCESS
        "APPROVED" -> LetterStatus.APPROVED
        "REJECTED" -> LetterStatus.REJECTED
        "REVISION" -> LetterStatus.REVISION
        else -> LetterStatus.PENDING
    }
}

private fun mapType(type: String?): LetterType {
    return when (type) {
        "EXIT_PERMIT" -> LetterType.EXIT_PERMIT
        "DISPENSATION" -> LetterType.DISPENSATION
        "RECOMMENDATION" -> LetterType.RECOMMENDATION
        "DUTY_ASSIGNMENT" -> LetterType.DUTY_ASSIGNMENT
        "ACTIVE_STUDENT" -> LetterType.ACTIVE_STUDENT
        else -> LetterType.CUSTOM
    }
}

private fun getStatusInfo(status: LetterStatus): Triple<Color, Int, String> {
    return when (status) {
        LetterStatus.PENDING -> Triple(TextSecondaryLight, R.drawable.ic_pending_24, "Menunggu")
        LetterStatus.PROCESS -> Triple(Warning, R.drawable.ic_process_24, "Diproses")
        LetterStatus.APPROVED -> Triple(Success, R.drawable.ic_check_circle_24, "Disetujui")
        LetterStatus.REJECTED -> Triple(Error, R.drawable.ic_cancel_24, "Ditolak")
        LetterStatus.REVISION -> Triple(Info, R.drawable.ic_revision_24, "Revisi")
    }
}

private fun getLetterTypeText(type: LetterType): String {
    return when (type) {
        LetterType.EXIT_PERMIT -> "Izin Keluar"
        LetterType.DISPENSATION -> "Dispensasi"
        LetterType.RECOMMENDATION -> "Rekomendasi"
        LetterType.ACTIVE_STUDENT -> "Aktif Siswa"
        LetterType.DUTY_ASSIGNMENT -> "Surat Tugas"
        LetterType.CUSTOM -> "Lainnya"
    }
}

// --- Date Parsing Utilities ---

// Indonesian locale for date formatting
private val INDONESIA_LOCALE = Locale.forLanguageTag("id-ID")

/**
 * Parse and format date string to readable Indonesian format
 * Supports: ISO 8601, yyyy-MM-dd, dd/MM/yyyy, dd-MM-yyyy
 */
private fun parseAndFormatDate(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd", INDONESIA_LOCALE),
        SimpleDateFormat("dd/MM/yyyy", INDONESIA_LOCALE),
        SimpleDateFormat("dd-MM-yyyy", INDONESIA_LOCALE),
        SimpleDateFormat("dd MMMM yyyy", INDONESIA_LOCALE)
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
            // Try next format
        }
    }

    return dateString // Return original if parsing fails
}

/**
 * Parse and format date with full detail (including time if available)
 */
private fun parseAndFormatDateFull(dateString: String?): String {
    if (dateString.isNullOrBlank()) return "-"

    val inputFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", INDONESIA_LOCALE),
        SimpleDateFormat("yyyy-MM-dd", INDONESIA_LOCALE),
        SimpleDateFormat("dd/MM/yyyy HH:mm", INDONESIA_LOCALE),
        SimpleDateFormat("dd/MM/yyyy", INDONESIA_LOCALE),
        SimpleDateFormat("dd-MM-yyyy", INDONESIA_LOCALE)
    )

    val outputFormatWithTime = SimpleDateFormat("d MMM yyyy, HH:mm", INDONESIA_LOCALE)
    val outputFormatDateOnly = SimpleDateFormat("d MMMM yyyy", INDONESIA_LOCALE)

    for (format in inputFormats) {
        try {
            format.isLenient = false
            val date = format.parse(dateString)
            if (date != null) {
                // Check if original has time component
                return if (dateString.contains("T") || dateString.contains(":")) {
                    outputFormatWithTime.format(date)
                } else {
                    outputFormatDateOnly.format(date)
                }
            }
        } catch (_: Exception) {
            // Try next format
        }
    }

    return dateString
}

/**
 * Format timestamp for timeline history
 */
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
            // Try next format
        }
    }

    return timestamp
}

// --- Status Color Gradients ---

private fun getStatusGradient(status: LetterStatus): Brush {
    return when (status) {
        LetterStatus.PENDING -> Brush.linearGradient(listOf(TextSecondaryLight, TextSecondaryLight.copy(alpha = 0.7f)))
        LetterStatus.PROCESS -> Brush.linearGradient(listOf(Warning, WarningLight))
        LetterStatus.APPROVED -> Brush.linearGradient(listOf(Success, SuccessLight))
        LetterStatus.REJECTED -> Brush.linearGradient(listOf(Error, ErrorLight))
        LetterStatus.REVISION -> Brush.linearGradient(listOf(Info, InfoLight))
    }
}

private fun getStatusBackgroundColor(status: LetterStatus): Color {
    return when (status) {
        LetterStatus.PENDING -> TextSecondaryLight
        LetterStatus.PROCESS -> Warning
        LetterStatus.APPROVED -> Success
        LetterStatus.REJECTED -> Error
        LetterStatus.REVISION -> Info
    }
}

