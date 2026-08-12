package com.android.feature.attendance.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Info
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Success
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.TrackLight
import com.android.core.designsystem.theme.WarningDark
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.AttendanceUiState

// ============================================================================
// SYARAT PRESENSI — what today's punch still needs.
//
// Three tiers, in the order they matter:
//
//   1. THE HERO. The single unsatisfied requirement standing between the reader
//      and the button below. It gets a full card with the affordance drawn on
//      it, because it is the thing to do next — not a row to scan past.
//   2. THE ROWS. Everything else that is required: already satisfied (so it
//      reads back what was chosen) or still waiting behind the hero.
//   3. THE OPTIONAL. A quiet link, never a row. What is optional must not look
//      like an obligation, and — this is what the previous version got wrong —
//      must never wear a green check for having done nothing. A check here means
//      satisfied, so an untouched optional photo shows no check at all.
//
// A tier only exists when the server's config or the current zone status calls
// for it. Nothing here is a client-invented rule.
// ============================================================================

/** Which requirement, if any, is currently the one blocking the punch. */
private enum class HeroKind { REASON, PHOTO }

@Composable
fun RequirementChecklist(
    uiState: AttendanceUiState,
    onCapturePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenReasonPicker: () -> Unit,
    onMemoChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Once today is done there is nothing left to satisfy, so the whole group goes away rather than
    // lingering as a read-only form. Same predicate the action bar uses, so the bar can't be
    // reporting a finished day while these rows still ask for things.
    if (uiState.isDayComplete) return

    val showReason = uiState.requiresReason
    val photoRequired = uiState.isPhotoRequired
    val captured = uiState.capturedPhotoUri
    val cameraAvailable = uiState.isCameraAvailable

    val reasonSatisfied = uiState.selectedReason != null
    val photoSatisfied = captured != null

    // The counter speaks for *obligations only*. Counting the optional note in it would report the
    // reader as incomplete for declining something nobody asked for.
    val requiredStates = buildList {
        if (showReason) add(reasonSatisfied)
        if (photoRequired) add(photoSatisfied)
    }

    // Exactly one hero at a time: the first obligation still outstanding, in the order they gate the
    // punch. A second outstanding one drops to a row rather than competing for the same attention.
    val hero = when {
        showReason && !reasonSatisfied -> HeroKind.REASON
        photoRequired && !photoSatisfied -> HeroKind.PHOTO
        else -> null
    }

    val showReasonRow = showReason && hero != HeroKind.REASON
    val showPhotoRow = photoSatisfied || (photoRequired && hero != HeroKind.PHOTO)
    // A camera the device doesn't have is not an invitation — the required case still has to be
    // explained (the punch cannot be made), but there is nothing to offer when it is optional.
    val showPhotoLink = !photoRequired && !photoSatisfied && cameraAvailable
    // The note lives in the reason sheet while a status is being declared, so it is not offered
    // twice — see AttendanceUiState.reasonNote for why the two fields stay distinct.
    val showMemo = !showReason

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ChecklistHeader(
            title = uiState.role.requirementsTitle(isOutsideZone = showReason),
            satisfied = requiredStates.count { it },
            total = requiredStates.size
        )

        when (hero) {
            HeroKind.REASON -> ReasonHero(uiState = uiState, onClick = onOpenReasonPicker)
            HeroKind.PHOTO -> PhotoHero(available = cameraAvailable, onClick = onCapturePhoto)
            null -> Unit
        }

        if (showReasonRow || showPhotoRow) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(BackgroundPaperLight)
            ) {
                if (showReasonRow) {
                    ReasonRow(uiState = uiState, onClick = onOpenReasonPicker)
                }
                if (showPhotoRow) {
                    if (showReasonRow) RowDivider()
                    PhotoRow(
                        uiState = uiState,
                        onCapture = onCapturePhoto,
                        onRemove = onRemovePhoto
                    )
                }
            }
        }

        if (showPhotoLink || showMemo) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (showPhotoLink) {
                    OptionalLink(
                        icon = R.drawable.ic_camera_24,
                        text = "Tambah foto (opsional)",
                        onClick = onCapturePhoto
                    )
                }
                if (showMemo) {
                    MemoSection(value = uiState.memo, onValueChange = onMemoChanged)
                }
            }
        }
    }
}

// ---- header -----------------------------------------------------------------

/**
 * The title, and how far along the obligations are.
 *
 * The count is the piece that was missing: the rows used to state their own status one by one and
 * left the reader to work out whether that added up to a punch. It is hidden entirely when there is
 * nothing mandatory today, because "0 dari 0" reports a hurdle that doesn't exist.
 */
@Composable
private fun ChecklistHeader(title: String, satisfied: Int, total: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(),
            modifier = Modifier.weight(1f),
            fontFamily = CustomFontFamily,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            color = TextSecondaryLight
        )

        if (total > 0) {
            val complete = satisfied == total
            val tone = if (complete) Success else TextSecondaryLight
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (complete) Success.copy(alpha = 0.12f) else TrackLight)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (complete) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check_circle_24),
                        contentDescription = null,
                        tint = Success,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = if (complete) "Semua siap" else "$satisfied dari $total siap",
                    fontFamily = CustomFontFamily,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tone
                )
            }
        }
    }
}

// ---- heroes -----------------------------------------------------------------

/**
 * The card version of a requirement: what to do, why, and the whole surface as the target.
 *
 * The dashed edge is doing real work — it reads as a slot still to be filled, which a solid card
 * cannot say without a sentence. It is dropped once the thing is done, since by then the row form
 * carries it.
 */
@Composable
private fun RequirementHero(
    icon: Int,
    tone: Color,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
    isMandatory: Boolean
) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(BackgroundPaperLight)
            .dashedBorder(tone.copy(alpha = 0.45f), 18.dp)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(tone.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = tone,
                modifier = Modifier.size(24.dp)
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontFamily = CustomFontFamily,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimaryLight
            )
            if (isMandatory) {
                Spacer(Modifier.width(7.dp))
                MandatoryChip()
            }
        }

        Text(
            text = subtitle,
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = TextSecondaryLight,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun PhotoHero(available: Boolean, onClick: () -> Unit) {
    RequirementHero(
        // Nothing the reader can do about a missing camera, so it never gets the tone that means
        // "fix this" — and it is not offered as a tap that would open nothing.
        icon = if (available) R.drawable.ic_camera_24 else R.drawable.ic_camera_slash_24,
        tone = if (available) Primary else TextDisabledLight,
        title = if (available) "Ambil foto presensi" else "Kamera tidak tersedia",
        subtitle = if (available) {
            "Ketuk untuk membuka kamera. Fotonya tersimpan di perangkat dan dikirim saat online."
        } else {
            "Presensi ini mewajibkan foto, tapi kamera perangkat tidak bisa dipakai."
        },
        onClick = if (available) onClick else null,
        isMandatory = available
    )
}

@Composable
private fun ReasonHero(uiState: AttendanceUiState, onClick: () -> Unit) {
    val routine = uiState.role.outsideZoneIsRoutine
    RequirementHero(
        icon = R.drawable.ic_location_24,
        tone = if (routine) Info else WarningDark,
        title = if (routine) "Pilih status dinas luar" else "Pilih status di luar area",
        subtitle = if (routine) {
            "Kamu berada di luar area sekolah. Pilih status yang sesuai supaya presensi ini bisa dikirim."
        } else {
            "Kamu berada di luar area sekolah. Presensi masuk dari luar area harus punya status."
        },
        onClick = onClick,
        isMandatory = true
    )
}

// ---- rows -------------------------------------------------------------------

@Composable
private fun ReasonRow(uiState: AttendanceUiState, onClick: () -> Unit) {
    val reason = uiState.selectedReason
    val tone = if (uiState.role.outsideZoneIsRoutine) Info else WarningDark

    RequirementRow(
        onClick = onClick,
        leading = { RowIcon(R.drawable.ic_location_24, tone) },
        label = if (uiState.role.outsideZoneIsRoutine) "Status dinas luar" else "Status di luar area",
        // The keterangan is optional, so it's shown when written and never reported as missing —
        // this row used to say "keterangan belum diisi" about a field nothing required.
        value = when {
            reason == null -> "Pilih status"
            uiState.reasonNote.isNotBlank() -> "${reason.label} · ${uiState.reasonNote}"
            else -> reason.label
        },
        valueColor = if (reason == null) tone else TextSecondaryLight,
        isSatisfied = reason != null,
        isMandatory = true
    )
}

@Composable
private fun PhotoRow(
    uiState: AttendanceUiState,
    onCapture: () -> Unit,
    onRemove: () -> Unit
) {
    val required = uiState.isPhotoRequired
    val captured = uiState.capturedPhotoUri

    if (captured == null) {
        // Only reachable while another requirement is holding the hero slot; the photo is still
        // owed, so it says so and stays tappable.
        RequirementRow(
            onClick = if (uiState.isCameraAvailable) onCapture else null,
            leading = {
                RowIcon(
                    if (uiState.isCameraAvailable) R.drawable.ic_camera_24 else R.drawable.ic_camera_slash_24,
                    if (uiState.isCameraAvailable) Error else TextDisabledLight
                )
            },
            label = "Foto",
            value = if (uiState.isCameraAvailable) "Belum diambil" else "Kamera tidak tersedia",
            valueColor = if (uiState.isCameraAvailable) Error else TextSecondaryLight,
            isSatisfied = false,
            isMandatory = required
        )
        return
    }

    RequirementRow(
        // Retaking means removing first — one X, no second hidden gesture on the thumbnail.
        onClick = null,
        leading = {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TrackLight)
            ) {
                AsyncImage(
                    model = captured,
                    contentDescription = "Foto presensi",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (uiState.isUploadingPhoto) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                    }
                }
            }
        },
        label = "Foto",
        value = when {
            uiState.isUploadingPhoto -> "Mengunggah…"
            uiState.uploadedPhotoKey != null -> "Siap dikirim"
            // Capture is what the rule asks for; delivery can wait for a connection.
            else -> "Tersimpan di perangkat, dikirim saat online"
        },
        isSatisfied = !uiState.isUploadingPhoto,
        isMandatory = required,
        trailing = {
            // 44dp of target around an 18dp glyph: this used to be a 30dp box, below the smallest
            // control anyone should have to hit, on the one action that destroys work.
            Icon(
                painter = painterResource(R.drawable.ic_close_24),
                contentDescription = "Hapus foto",
                tint = TextSecondaryLight,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onRemove() }
                    .padding(13.dp)
            )
        }
    )
}

// ---- optional ---------------------------------------------------------------

/**
 * An offer, not an obligation: no card, no status, and no check to earn by ignoring it.
 */
@Composable
private fun OptionalLink(
    icon: Int,
    text: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(9.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            fontFamily = CustomFontFamily,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondaryLight,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        trailing?.invoke()
    }
}

/**
 * The optional note, collapsed until wanted.
 *
 * The open state is now the reader's alone. It used to be `expanded || value.isNotBlank()`, which
 * meant the header stopped being able to close the field the moment anything was typed into it —
 * the one time someone would want it out of the way. What survives instead is the text itself: a
 * collapsed note shows its content on the link, so closing it never looks like losing it.
 */
@Composable
private fun MemoSection(value: String, onValueChange: (String) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(value.isNotBlank()) }
    val reducedMotion = rememberReducedMotion()
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 180),
        label = "memoChevron"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        OptionalLink(
            icon = R.drawable.ic_description_24,
            // Labelled even when collapsed, so a closed note reads as a note rather than as a
            // stray sentence sitting under the requirements.
            text = if (value.isBlank()) "Tambah catatan (opsional)" else "Catatan: $value",
            onClick = { expanded = !expanded },
            trailing = {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_down_24),
                    contentDescription = if (expanded) "Tutup catatan" else "Buka catatan",
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(18.dp).rotate(rotation)
                )
            }
        )

        AnimatedVisibility(visible = expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, bottom = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundPaperLight)
                        .border(1.dp, DividerLight, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Ada yang perlu diketahui soal kehadiran hari ini?",
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextSecondaryLight.copy(alpha = 0.6f)
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        textStyle = TextStyle(
                            fontFamily = CustomFontFamily,
                            fontSize = 13.sp,
                            color = TextPrimaryLight
                        ),
                        cursorBrush = SolidColor(Primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

// ---- shared row -------------------------------------------------------------

/**
 * One requirement. States what it is, where it stands, and — when there's something to do — where
 * tapping goes.
 *
 * The trailing check means satisfied and nothing else. It used to be handed out for `!isRequired`
 * too, so an untouched optional photo and an empty note both sat there wearing the same green tick
 * as a photo that had actually been taken.
 */
@Composable
private fun RequirementRow(
    label: String,
    value: String,
    isSatisfied: Boolean,
    isMandatory: Boolean,
    leading: @Composable () -> Unit,
    onClick: (() -> Unit)?,
    valueColor: Color = TextSecondaryLight,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(start = 16.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label,
                    fontFamily = CustomFontFamily,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimaryLight
                )
                if (isMandatory && !isSatisfied) {
                    Spacer(Modifier.width(7.dp))
                    MandatoryChip()
                }
            }
            Text(
                text = value,
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            trailing != null -> trailing()
            isSatisfied -> Icon(
                painter = painterResource(R.drawable.ic_check_circle_24),
                contentDescription = null,
                tint = Success,
                modifier = Modifier.size(20.dp)
            )
            onClick != null -> Icon(
                painter = painterResource(R.drawable.ic_arrow_forward_24),
                contentDescription = null,
                tint = TextSecondaryLight,
                modifier = Modifier.size(18.dp)
            )
            else -> Spacer(Modifier.width(4.dp))
        }
    }
}

@Composable
private fun MandatoryChip() {
    Text(
        text = "WAJIB",
        fontFamily = CustomFontFamily,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = Error,
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(Error.copy(alpha = 0.10f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}

@Composable
private fun RowIcon(resId: Int, tint: Color) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(tint.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(resId),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun RowDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 66.dp)
            .height(1.dp)
            .background(DividerLight)
    )
}

/**
 * A dashed outline drawn inside the shape's own bounds.
 *
 * `Modifier.border` cannot dash, and stroking on the edge would clip half the line away against the
 * `clip` above it — so the rect is inset by half the stroke width.
 */
private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, width: Dp = 1.5.dp): Modifier =
    drawBehind {
        val strokePx = width.toPx()
        val inset = strokePx / 2
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(cornerRadius.toPx()),
            style = Stroke(
                width = strokePx,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(11f, 9f), 0f)
            )
        )
    }
