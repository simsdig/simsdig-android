package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.feature.letter.R
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.letter.domain.model.UserInfo

/**
 * The names the letter carries, exactly as the server listed them.
 *
 * The applicant is one of those names now and arrives inside `recipients` — on letters filed before
 * the change too, which were backfilled (CR-741). So nothing is prepended here: the list is
 * rendered as it came, and [applicantId] only decides which row wears the "Pemohon" mark. Matched
 * by id rather than by position, because an old row need not lead with them.
 */
@Composable
fun LetterRecipientsCard(recipients: List<UserInfo>, applicantId: String? = null) {
    var isExpanded by remember { mutableStateOf(false) }
    val displayRecipients = if (isExpanded) recipients else recipients.take(5)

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    text = "Nama dalam Surat",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
            }
            
            HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
            
            displayRecipients.forEachIndexed { index, recipient ->
                RecipientItem(
                    recipient = recipient,
                    isApplicant = applicantId != null && recipient.id == applicantId
                )
                if (index < displayRecipients.lastIndex) {
                    HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                }
            }

            if (recipients.size > 5) {
                Text(
                    text = if (isExpanded) "Sembunyikan" else "Lihat lebih banyak (+${recipients.size - 5})",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Primary,
                    fontFamily = CustomFontFamily,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isExpanded = !isExpanded }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun RecipientItem(recipient: UserInfo, isApplicant: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(Primary16, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (recipient.name ?: "?").take(1).uppercase(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Primary,
                fontFamily = CustomFontFamily
            )
        }
        
        Column(modifier = Modifier.weight(1f)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = recipient.name ?: "Unknown",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily
                )
                if (isApplicant) {
                    Text(
                        text = "Pemohon",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Primary,
                        fontFamily = CustomFontFamily,
                        modifier = Modifier
                            .background(Primary16, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            if (!recipient.email.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = recipient.email ?: "-",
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
