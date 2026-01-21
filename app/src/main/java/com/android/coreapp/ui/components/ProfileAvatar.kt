package com.android.coreapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.android.coreapp.ui.theme.AvatarDefaultLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.Primary

@Composable
fun ProfileAvatar(
    name: String?,
    photoUrl: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(AvatarDefaultLight),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name?.take(2)?.uppercase() ?: "User",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = CustomFontFamily,
            color = Primary
        )
    }
}