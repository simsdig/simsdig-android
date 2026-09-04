package com.android.coreapp.ui.screen.home.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import kotlinx.coroutines.delay

@Composable
fun UpdateDetailSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animationProgress = remember { Animatable(0f) }
    
    LaunchedEffect(Unit) {
        delay(50)
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = 600,
                easing = FastOutSlowInEasing
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // One bounded, centred column wherever this is hosted, so the release note does not
            // read as a full-width sheet on a tablet. A no-op on a phone.
            .contentWidth()
            .padding(24.dp)
            .verticalScroll(rememberScrollState())
    ) {
        StaggeredFadeIn(progress = animationProgress.value, index = 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Update Versi 1.0",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = CustomFontFamily,
                        color = TextPrimaryLight
                    )
                    Text(
                        text = "6 Februari 2026",
                        fontSize = 14.sp,
                        fontFamily = CustomFontFamily,
                        color = TextSecondaryLight
                    )
                }
                
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(Success.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_verified_24),
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        StaggeredFadeIn(progress = animationProgress.value, index = 1) {
            Text(
                text = "Apa yang baru?",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val items = listOf(
            Triple(R.drawable.ic_description_24, "Sistem Manajemen Surat", "Kini Anda dapat membuat, melacak, dan mengelola surat secara digital dengan lebih cepat."),
            Triple(R.drawable.ic_person_24, "Manajemen Profil", "Pembaruan pada sistem identitas dan pengaturan akun pengguna."),
        )

        items.forEachIndexed { index, item ->
            StaggeredFadeIn(progress = animationProgress.value, index = index + 2) {
                UpdateItem(
                    icon = item.first,
                    title = item.second,
                    description = item.third
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))

        StaggeredFadeIn(progress = animationProgress.value, index = items.size + 2) {
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Text(
                    text = "Mengerti",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = CustomFontFamily,
                    color = WhiteNeutral,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
        
        Spacer(modifier = Modifier.height(20.dp))
    }
}

/**
 * Wrapper untuk animasi staggered yang lebih efisien menggunakan graphicsLayer.
 * Tanpa layout pass, sehingga jauh lebih smooth.
 */
@Composable
fun StaggeredFadeIn(
    progress: Float,
    index: Int,
    content: @Composable () -> Unit
) {
    // Hitung delay individual berdasarkan index (0.1f per item)
    val itemDelay = index * 0.12f
    val itemProgress = ((progress - itemDelay) / (1f - itemDelay)).coerceIn(0f, 1f)
    
    // Easing masuk yang halus
    val easedProgress = FastOutSlowInEasing.transform(itemProgress)

    Box(
        modifier = Modifier
            .graphicsLayer {
                alpha = easedProgress
                // Bergerak naik dari 30.dp (atau pixel sesuai density) ke 0.dp
                translationY = (1f - easedProgress) * 40f 
            }
    ) {
        content()
    }
}

@Composable
fun UpdateItem(
    icon: Int,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Primary.copy(alpha = 0.1f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(22.dp)
            )
        }
        
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = CustomFontFamily,
                color = TextPrimaryLight
            )
            Text(
                text = description,
                fontSize = 13.sp,
                fontFamily = CustomFontFamily,
                color = TextSecondaryLight,
                lineHeight = 19.sp
            )
        }
    }
}
