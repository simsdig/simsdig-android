package com.android.feature.lms.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.feature.lms.domain.model.GroupMember
import com.android.feature.lms.ui.teacher.components.MemberAvatar

// [groupName] null on group work means the student is in no group of the set and works alone.
@Composable
internal fun CourseGroupSection(
    groupName: String?,
    members: List<GroupMember>,
    note: String,
    notInGroupText: String,
) {
    SectionContainer(title = "Kelompok") {
        if (groupName == null) {
            Text(
                text = notInGroupText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionContainer
        }
        Text(
            text = groupName.ifBlank { "Kelompok" },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (members.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                members.forEach { member ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MemberAvatar(imageUrl = member.imageUrl, size = 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
