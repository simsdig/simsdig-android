package com.android.feature.lms.ui.teacher.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Topic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.theme.BackgroundBodySolid
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.lms.domain.model.Topic as TopicModel

/** Sentinel id for the ungrouped "Tanpa topik" bucket — matches [com.android.feature.lms.ui.coursedetail.ClassworkSection]. */
private const val UntopicedId = "untopiced"

/**
 * Sheet to pick a destination topic for the explicit "Pindah ke topik lain" move action — the
 * reliable alternative to drag-past-edge hand-off (see `ClassworkSectionList`'s doc comment).
 * [currentTopicId] (the item's current section id, `"untopiced"` for the ungrouped bucket) is
 * excluded from the list — moving an item "into" its own topic isn't a real action. "Tanpa topik"
 * is always offered first regardless of whether it currently holds any items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToTopicSheet(
    topics: List<TopicModel>,
    currentTopicId: String?,
    onDismiss: () -> Unit,
    onSelect: (topicId: String, title: String) -> Unit,
) {
    val options = buildList {
        if (currentTopicId != UntopicedId) add("Tanpa topik" to UntopicedId)
        topics.sortedBy { it.order }
            .filter { it.id != currentTopicId }
            .forEach { add(it.title to it.id) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = BackgroundBodySolid,
        sheetState = rememberModalBottomSheetState(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Pindah ke topik lain",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.size(14.dp))
            LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                items(options, key = { (_, id) -> id }) { (title, id) ->
                    TopicOption(title = title, onClick = { onSelect(id, title) })
                    Spacer(Modifier.size(10.dp))
                }
            }
            Spacer(Modifier.size(8.dp))
        }
    }
}

@Composable
private fun TopicOption(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            // Paper, not `background` — the latter is transparent in dark mode so the root
            // gradient showed straight through what is supposed to be an opaque card.
            .background(BackgroundPaperLight)
            .border(1.dp, DividerLight, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(imageVector = Icons.Filled.Topic, contentDescription = null, tint = Primary, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(18.dp),
        )
    }
}
