package com.android.coreapp.ui.screen.letter.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.coreapp.R
import com.android.coreapp.ui.components.ProfileAvatar
import com.android.coreapp.ui.theme.BackgroundPaperLight
import com.android.coreapp.ui.theme.CustomFontFamily
import com.android.coreapp.ui.theme.DividerLight
import com.android.coreapp.ui.theme.Primary
import com.android.coreapp.ui.theme.Secondary
import com.android.coreapp.ui.theme.Success
import com.android.coreapp.ui.theme.TextPrimaryLight
import com.android.coreapp.ui.theme.TextSecondaryLight
import com.android.domain.model.letter.UserInfo

@Composable
fun LetterPeopleCard(
    applicant: UserInfo?,
    reviewer: UserInfo?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person_24),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Primary
                )
                Text(
                    text = "Pemohon & Peninjau",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            if (applicant != null) {
                PersonItem(
                    person = applicant,
                    role = "Pemohon",
                    roleColor = Secondary,
                    showCheckIcon = false
                )
            }
            
            if (applicant != null && reviewer != null) {
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            }

            if (reviewer != null) {
                PersonItem(
                    person = reviewer,
                    role = "Peninjau",
                    roleColor = Success,
                    showCheckIcon = true
                )
            }
        }
    }
}

@Composable
private fun PersonItem(
    person: UserInfo,
    role: String,
    roleColor: Color,
    showCheckIcon: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatar(
            name = person.name ?: "Unknown",
            photoUrl = person.image,
            modifier = Modifier.size(48.dp)
        )
        
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = role,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = roleColor,
                    fontFamily = CustomFontFamily
                )
                if (showCheckIcon) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_check_circle_24),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = Success
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = person.name ?: "-",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                fontFamily = CustomFontFamily
            )
            if (!person.email.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = person.email ?: "-",
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
