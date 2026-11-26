package com.android.feature.announcement.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.announcement.R
import com.android.feature.announcement.domain.model.PostAttachment
import java.util.Locale
import com.android.core.designsystem.R as DesignR

@Composable
fun AttachmentDocumentList(
    documents: List<PostAttachment>,
    onDocumentClick: (PostAttachment) -> Unit,
    modifier: Modifier = Modifier
) {
    if (documents.isEmpty()) return

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        documents.forEach { document ->
            DocumentRow(document = document, onClick = { onDocumentClick(document) })
        }
    }
}

@Composable
private fun DocumentRow(document: PostAttachment, onClick: () -> Unit) {
    // The Surface takes the click, so the ripple keeps to its rounded shape and TalkBack hears a button.
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        color = Primary16,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(BackgroundPaperLight, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = DesignR.drawable.ic_description_24),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = Primary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = document.fileName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight,
                    fontFamily = CustomFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = documentKind(document.fileName),
                    fontSize = 11.sp,
                    color = TextSecondaryLight,
                    fontFamily = CustomFontFamily
                )
            }

            Icon(
                painter = painterResource(id = R.drawable.ic_arrow_forward_24),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = Primary
            )
        }
    }
}

/** "PDF", "DOCX" and so on, or "Dokumen" when the name has no extension. */
internal fun documentKind(fileName: String): String =
    fileName.substringAfterLast('.', missingDelimiterValue = "")
        .takeIf { it.isNotBlank() && it.length <= 5 }
        ?.uppercase(Locale.ROOT)
        ?: "Dokumen"
