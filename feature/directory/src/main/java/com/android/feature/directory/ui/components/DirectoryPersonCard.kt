package com.android.feature.directory.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryKind
import com.android.feature.directory.domain.model.DirectoryPerson

/**
 * One directory row: avatar, name, and the two identifiers that actually distinguish people of
 * this [kind] — rombel + NISN for siswa, status kepegawaian + NIP for guru/tendik.
 */
@Composable
fun DirectoryPersonCard(
    person: DirectoryPerson,
    kind: DirectoryKind,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DirectoryAvatar(imageUrl = person.imageUrl)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = person.name.ifBlank { "Tanpa nama" },
                    fontFamily = CustomFontFamily,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                val primaryLine = when (kind) {
                    DirectoryKind.STUDENT -> person.className?.let { "Rombel $it" } ?: "Belum punya rombel"
                    else -> person.employmentStatusLabel ?: "Status kepegawaian belum diisi"
                }
                Text(
                    text = primaryLine,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    color = TextSecondaryLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                val secondaryLine = when (kind) {
                    DirectoryKind.STUDENT -> listOfNotNull(
                        person.nisn?.let { "NISN $it" },
                        person.nipd?.let { "NIPD $it" },
                    ).joinToString(" · ")

                    else -> listOfNotNull(
                        person.nip?.let { "NIP $it" },
                        person.email,
                    ).joinToString(" · ")
                }
                if (secondaryLine.isNotBlank()) {
                    Text(
                        text = secondaryLine,
                        fontFamily = CustomFontFamily,
                        fontSize = 12.sp,
                        color = TextSecondaryLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun DirectoryAvatar(imageUrl: String?, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Primary.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center,
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
