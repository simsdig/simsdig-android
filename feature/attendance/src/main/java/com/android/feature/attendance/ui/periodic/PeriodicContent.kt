package com.android.feature.attendance.ui.periodic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BlackNeutral
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WhiteNeutral
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceTopBar
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.StackedRow
import com.android.feature.attendance.ui.components.StatusBadge
import com.android.feature.attendance.ui.components.StatusBadgeUi
import com.android.feature.attendance.ui.components.StatusTone
import com.android.feature.attendance.ui.components.THUMBNAIL_SIZE
import com.android.feature.attendance.ui.components.TimeRow
import com.android.feature.attendance.ui.components.ValueRow

/*
 * Figma "Periodic history" and "Periodic detail". Built to the design and previewed, but not on a
 * route yet: the `/me` endpoints return how many periods were met, not the taps themselves, so there is no list
 * to fill these with. They are wired when that part of SG-108 lands (the SG-127 scope says so).
 */

/** One period of the day: tapped, or missed. */
data class PeriodicTapUi(
    val id: String,
    /** "07.30". */
    val time: String,
    val isRecorded: Boolean,
    val photo: Any? = null,
    val note: String? = null,
    /** "20/09/2026 08.00" and "-1.2654, 116.8312", the stamp burnt into the detail photo. */
    val stampTime: String? = null,
    val stampPlace: String? = null
) {
    val badge: StatusBadgeUi
        get() = if (isRecorded) StatusBadgeUi("Tercatat", StatusTone.SUCCESS) else StatusBadgeUi("Terlewat", StatusTone.ERROR)
}

/** Figma "Periodic history": the day's periods, a tapped one opening its detail. */
@Composable
fun PeriodicHistoryContent(taps: List<PeriodicTapUi>, onBack: () -> Unit, onOpen: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        AttendanceTopBar(title = "Kehadiran Berkala", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl)
        ) {
            AttendanceCard {
                taps.forEachIndexed { index, tap ->
                    if (index > 0) InsetDivider(start = Dimens.CONTENT_HORIZONTAL_PADDING + THUMBNAIL_SIZE + Spacing.sm)
                    PeriodicRow(tap = tap, onOpen = { onOpen(tap.id) })
                }
            }
        }
    }
}

@Composable
private fun PeriodicRow(tap: PeriodicTapUi, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (tap.isRecorded) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = "${tap.time}, ${tap.badge.label}"
                if (tap.isRecorded) role = Role.Button
            }
            .padding(start = Dimens.CONTENT_HORIZONTAL_PADDING, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tap.photo != null) {
            AsyncImage(
                model = tap.photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(THUMBNAIL_SIZE)
                    .clip(RoundedCornerShape(BorderRadius.sm))
                    .background(SurfaceContainerHigh)
            )
        } else {
            Box(
                modifier = Modifier
                    .size(THUMBNAIL_SIZE)
                    .clip(RoundedCornerShape(BorderRadius.sm))
                    .background(TextDisabledLight.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_image_square),
                    contentDescription = null,
                    tint = TextSecondaryLight,
                    modifier = Modifier.size(Spacing.lg)
                )
            }
        }
        Text(text = tap.time, modifier = Modifier.weight(1f), style = CustomTypography.numberBase, color = TextPrimaryLight)
        StatusBadge(tap.badge)
        if (tap.isRecorded) DisclosureCaret()
    }
}

/** Figma "Periodic detail": the stamped photo, then the time, the status and the note. */
@Composable
fun PeriodicDetailContent(tap: PeriodicTapUi, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        AttendanceTopBar(title = "Detail Kehadiran", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(BorderRadius.lg))
                    .background(SurfaceContainerHigh)
            ) {
                AsyncImage(
                    model = tap.photo,
                    contentDescription = "Foto kehadiran berkala pukul ${tap.time}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (tap.stampTime != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(Spacing.md)
                            .clip(RoundedCornerShape(BorderRadius.md))
                            .background(BlackNeutral.copy(alpha = 0.62f))
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)
                    ) {
                        Text(text = tap.stampTime, style = MaterialTheme.typography.labelMedium, color = WhiteNeutral)
                        tap.stampPlace?.let {
                            Text(text = it, style = CustomTypography.rowCaption, color = WhiteNeutral.copy(alpha = 0.82f))
                        }
                    }
                }
            }
            AttendanceCard {
                TimeRow(label = "Jam", time = tap.time)
                InsetDivider()
                ValueRow(label = "Status", value = tap.badge.label)
                tap.note?.let {
                    InsetDivider()
                    StackedRow(label = "Catatan", value = it)
                }
            }
        }
    }
}
