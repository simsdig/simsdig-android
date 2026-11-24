package com.android.feature.letter.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.Dimens
import com.android.feature.letter.domain.model.disposition.ChipTone
import com.android.feature.letter.domain.model.disposition.DispositionStatusChip
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.ui.disposition.components.DispositionChip

enum class DocumentSource(val label: String) {
    /** The signed result of one of my own requests. */
    REQUEST("Dari pengajuan"),
    /** An outgoing letter someone shared with me. */
    SHARED("Dibagikan"),
}

/** One row of the Dokumen tab, whichever list it came from. */
data class DocumentRow(
    /** Unique across both sources, since a request id and an outgoing id may collide. */
    val key: String,
    /** The request id for [DocumentSource.REQUEST], the outgoing letter id for [DocumentSource.SHARED]. */
    val id: String,
    val title: String,
    val typeName: String,
    /** "421/001 · 20 Nov 2026"; empty when the letter has neither. */
    val detail: String,
    val source: DocumentSource,
    val validity: LetterValidity?,
    /** Milliseconds, 0 when the row has no date; the list is sorted on it, newest first. */
    val sortAt: Long,
)

@Composable
fun LetterDocumentRow(document: DocumentRow, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (document.typeName.isNotBlank()) {
                    Text(
                        text = document.typeName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (document.detail.isNotBlank()) {
                    Text(
                        text = document.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DispositionChip(DispositionStatusChip(document.source.label, ChipTone.INFO))
                    if (document.validity == LetterValidity.INVALID) InvalidLetterChip()
                }
            }
        }
    }
}
