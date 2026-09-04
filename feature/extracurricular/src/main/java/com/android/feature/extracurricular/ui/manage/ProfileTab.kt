package com.android.feature.extracurricular.ui.manage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.extracurricular.domain.model.ExtracurricularDraft
import com.android.feature.extracurricular.ui.components.HtmlText
import com.android.feature.extracurricular.ui.components.SectionTitle

/**
 * The club record itself. Everything here is a plain field except the three rich-text blocks,
 * which are shown and not edited — see [ExtracurricularDraft].
 */
@Composable
fun ProfileTab(
    uiState: ExtracurricularManageUiState,
    callbacks: ManageCallbacks,
) {
    val draft = uiState.draft ?: return
    val enabled = uiState.isEditable

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            BannerField(
                imageUrl = draft.imageUrl,
                isUploading = uiState.uploading == ImageTarget.BANNER,
                enabled = enabled,
                onPick = { callbacks.onPickImage(ImageTarget.BANNER) },
                onRemove = callbacks.onBannerRemoved,
            )
        }

        item {
            FormSection(title = "Informasi Umum") {
                ManagedField(
                    label = "Judul",
                    value = draft.title,
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(title = it)) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "Deskripsi singkat",
                    value = draft.shortDescription,
                    enabled = enabled,
                    singleLine = false,
                    minLines = 3,
                    onValueChange = { callbacks.onDraftChange(draft.copy(shortDescription = it)) },
                )
            }
        }

        // Read-only, and the reason is worth stating on screen: these are stored as rich text and
        // this app has no editor for it, so silently offering a plain-text box would flatten
        // whatever formatting was written on the web.
        val club = uiState.club
        if (club != null) {
            val texts = listOfNotNull(
                club.contentHtml.takeIf { it.isNotBlank() }?.let { "Tentang" to it },
                club.visionHtml?.takeIf { it.isNotBlank() }?.let { "Visi" to it },
                club.missionHtml?.takeIf { it.isNotBlank() }?.let { "Misi" to it },
            )
            if (texts.isNotEmpty()) {
                item {
                    FormSection(title = "Teks Panjang") {
                        Text(
                            text = "Tentang, visi, dan misi disunting lewat web agar formatnya tidak hilang.",
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = TextSecondaryLight,
                        )
                        texts.forEach { (label, html) ->
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = label,
                                fontFamily = CustomFontFamily,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimaryLight,
                            )
                            HtmlText(html = html)
                        }
                    }
                }
            }
        }

        item {
            ListSectionHeader(title = "FAQ", enabled = enabled, onAdd = callbacks.onAddFaqClick)
        }
        if (uiState.faqs.isEmpty()) {
            item { EmptyHint(text = "Belum ada pertanyaan.") }
        } else {
            uiState.faqs.forEachIndexed { index, faq ->
                item(key = "faq-$index") {
                    EditableRow(
                        title = faq.question,
                        subtitle = faq.answer,
                        enabled = enabled,
                        onEdit = { callbacks.onEditFaqClick(index) },
                        onDelete = { callbacks.onDeleteFaq(index) },
                    )
                }
            }
        }

        item {
            FormSection(title = "Narahubung") {
                ManagedField(
                    label = "Nomor telepon",
                    value = draft.contactPhone.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(contactPhone = it.blankToNull())) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "Email",
                    value = draft.contactEmail.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(contactEmail = it.blankToNull())) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "Tautan pendaftaran",
                    value = draft.registrationUrl.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(registrationUrl = it.blankToNull())) },
                )
            }
        }

        item {
            FormSection(title = "Media Sosial") {
                ManagedField(
                    label = "Instagram",
                    value = draft.instagramUrl.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(instagramUrl = it.blankToNull())) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "WhatsApp",
                    value = draft.whatsappUrl.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(whatsappUrl = it.blankToNull())) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "YouTube",
                    value = draft.youtubeUrl.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(youtubeUrl = it.blankToNull())) },
                )
                Spacer(modifier = Modifier.height(12.dp))
                ManagedField(
                    label = "Facebook",
                    value = draft.facebookUrl.orEmpty(),
                    enabled = enabled,
                    onValueChange = { callbacks.onDraftChange(draft.copy(facebookUrl = it.blankToNull())) },
                )
            }
        }

        item {
            FormSection(title = "Pengaturan") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terbitkan",
                            fontFamily = CustomFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimaryLight,
                        )
                        Text(
                            text = if (draft.isPublished) {
                                "Terlihat oleh siswa dan menerima pendaftaran."
                            } else {
                                "Masih draf — belum terlihat oleh siswa."
                            },
                            fontFamily = CustomFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            color = TextSecondaryLight,
                        )
                    }
                    Switch(
                        checked = draft.isPublished,
                        enabled = enabled,
                        onCheckedChange = { callbacks.onDraftChange(draft.copy(isPublished = it)) },
                    )
                }
            }
        }
    }
}

private fun String.blankToNull(): String? = takeIf { it.isNotBlank() }

@Composable
private fun ManagedField(
    label: String,
    value: String,
    enabled: Boolean,
    onValueChange: (String) -> Unit,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = label, fontFamily = CustomFontFamily, fontSize = 13.sp) },
        textStyle = TextStyle(fontFamily = CustomFontFamily, fontSize = 14.sp, color = TextPrimaryLight),
        singleLine = singleLine,
        minLines = minLines,
    )
}

@Composable
private fun BannerField(
    imageUrl: String?,
    isUploading: Boolean,
    enabled: Boolean,
    onPick: () -> Unit,
    onRemove: () -> Unit,
) {
    FormSection(title = "Banner") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            when {
                isUploading -> CircularProgressIndicator()
                !imageUrl.isNullOrBlank() -> AsyncImage(
                    model = imageUrl,
                    contentDescription = "Banner ekstrakurikuler",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )

                else -> Icon(
                    imageVector = Icons.Outlined.Image,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(40.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onPick, enabled = enabled) {
                Text(
                    text = if (imageUrl.isNullOrBlank()) "Pilih Gambar" else "Ganti Gambar",
                    fontFamily = CustomFontFamily,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Primary,
                )
            }
            if (!imageUrl.isNullOrBlank()) {
                TextButton(onClick = onRemove, enabled = enabled) {
                    Text(
                        text = "Hapus",
                        fontFamily = CustomFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Error,
                    )
                }
            }
        }
    }
}

@Composable
private fun FormSection(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            // Every group on this tab is built here, banner included, so one cap keeps the
            // 160dp banner and the fields below it in a single readable column on a tablet.
            .contentWidth(),
    ) {
        SectionTitle(text = title)
        Spacer(modifier = Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun ListSectionHeader(
    title: String,
    enabled: Boolean,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle(text = title, modifier = Modifier.weight(1f))
        TextButton(onClick = onAdd, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Tambah",
                fontFamily = CustomFontFamily,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = Primary,
            )
        }
    }
}

@Composable
private fun EditableRow(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .contentWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = CustomFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = TextSecondaryLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onEdit, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = "Ubah",
                tint = TextSecondaryLight,
                modifier = Modifier.size(20.dp),
            )
        }
        IconButton(onClick = onDelete, enabled = enabled) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = "Hapus",
                tint = Error,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .contentWidth(),
        fontFamily = CustomFontFamily,
        fontSize = 13.sp,
        color = TextSecondaryLight,
    )
}
