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

@Composable
fun ProfileAvatar(
    name: String?,
    photoUrl: String?,
    modifier: Modifier = Modifier
) {
    val initials = name
        ?.split("\\s+".toRegex())
        ?.filter { it.isNotBlank() }
        ?.take(2)
        ?.joinToString("") { it.first().uppercase() }
        ?.ifBlank { "U" }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(AvatarDefaultLight),
        contentAlignment = Alignment.Center
    ) {

        initials?.let {
            Text(
                text = it,
                fontSize = 18.sp,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}