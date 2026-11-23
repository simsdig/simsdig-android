package com.android.feature.letter.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.android.core.common.Resource
import com.android.core.common.files.ResolveAssetUrlUseCase
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.components.preview.FilePreviewDialog
import com.android.core.designsystem.components.preview.rememberDownloadFile
import com.android.core.designsystem.components.toast.ToastManager
import com.android.core.designsystem.components.toast.ToastType
import com.android.feature.letter.domain.model.disposition.ChipTone
import com.android.feature.letter.domain.model.disposition.DispositionStatusChip
import com.android.feature.letter.domain.model.request.LetterValidity
import com.android.feature.letter.ui.disposition.components.DispositionChip
import com.android.feature.letter.util.downloadFile
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

const val INVALID_CHIP_LABEL = "Tidak berlaku"

/** The "Tidak berlaku" chip; the error tone is the only thing that says the letter no longer holds. */
@Composable
fun InvalidLetterChip(modifier: Modifier = Modifier) {
    DispositionChip(DispositionStatusChip(INVALID_CHIP_LABEL, ChipTone.ERROR), modifier)
}

/**
 * A signed letter with Lihat and Unduh. [fileKey] is the storage key the asset resolver turns into a
 * short-lived URL; [invalidNote] explains why an INVALID letter no longer holds.
 */
@Composable
fun SignedLetterCard(
    title: String,
    fileKey: String,
    validity: LetterValidity?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    invalidNote: String? = null,
    resolveAssetUrl: ResolveAssetUrlUseCase = koinInject(),
) {
    var showPreview by remember { mutableStateOf(false) }
    val fileName = fileKey.substringAfterLast('/')
    val download = rememberDownloadFile(enqueue = ::downloadFile)
    val scope = rememberCoroutineScope()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Dimens.CARD_CORNER_RADIUS),
        shadowElevation = 1.dp,
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (validity == LetterValidity.INVALID) InvalidLetterChip()
            }
            detail?.takeIf { it.isNotBlank() }?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (validity == LetterValidity.INVALID && invalidNote != null) {
                Text(text = invalidNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { showPreview = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Lihat", modifier = Modifier.padding(start = 6.dp))
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            when (val result = resolveAssetUrl(fileKey)) {
                                is Resource.Success -> download(result.data.orEmpty(), fileName)
                                else -> ToastManager.showToastGlobal(
                                    result.message ?: "Gagal mengunduh berkas",
                                    ToastType.ERROR,
                                )
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Unduh", modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }

    if (showPreview) {
        FilePreviewDialog(
            reference = fileKey,
            title = fileName,
            onDismiss = { showPreview = false },
            onDownload = { url ->
                download(url, fileName)
                showPreview = false
            },
        )
    }
}
