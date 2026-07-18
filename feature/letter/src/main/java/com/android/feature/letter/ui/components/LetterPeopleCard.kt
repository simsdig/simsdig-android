package com.android.feature.letter.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import com.android.feature.letter.R
import com.android.feature.letter.ui.components.ProfileAvatar
import com.android.core.designsystem.theme.*
import com.android.feature.letter.domain.model.UserInfo

@Composable
fun LetterPeopleCard(
    applicant: UserInfo?,
    reviewer: UserInfo?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BackgroundPaperLight),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_person_24),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = Primary
                )
                Text(
                    text = "Pihak Terkait",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (applicant != null) {
                    PersonItem(
                        person = applicant,
                        role = "PEMOHON",
                        roleColor = Secondary
                    )
                }

                if (reviewer != null) {
                    PersonItem(
                        person = reviewer,
                        role = "PENINJAU",
                        roleColor = Success,
                        isReviewer = true
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonItem(
    person: UserInfo,
    role: String,
    roleColor: Color,
    isReviewer: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = BackgroundBodySolid.copy(alpha = 0.4f),
        shape = RoundedCornerShape(12.dp)
        // Border removed
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileAvatar(
                name = person.name,
                photoUrl = person.image,
                modifier = Modifier.size(40.dp)
            )
            
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = role,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = roleColor,
                        fontFamily = CustomFontFamily,
                        letterSpacing = 0.5.sp
                    )
                    
                    if (isReviewer) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_verified_24),
                            contentDescription = "Verified",
                            modifier = Modifier.size(14.dp),
                            tint = Success
                        )
                    }
                }
                
                Text(
                    text = person.name ?: "Unknown",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                
                if (!person.email.isNullOrEmpty()) {
                    Text(
                        text = person.email!!,
                        fontSize = 11.sp,
                        color = TextSecondaryLight,
                        fontFamily = CustomFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
