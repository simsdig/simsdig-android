package com.android.feature.attendance.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextDisabledLight
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.core.designsystem.theme.WarningText
import com.android.feature.attendance.R

enum class MarkerStyle {
    ACTIVE,

    PENDING,

    DONE
}

enum class TimeTone {
    RECORDED,

    EMPTY,

    FLAGGED,

    QUEUED
}

data class TimelineRowUi(
    val label: String,
    val marker: MarkerStyle,
    val time: String = EMPTY_TIME,
    val timeTone: TimeTone = TimeTone.EMPTY,
    val flag: String? = null,
    val note: String? = null,
    val photo: Any? = null
) {
    companion object {
        const val EMPTY_TIME = "--.--"
    }
}

@Composable
internal fun TimelineCard(rows: List<TimelineRowUi>, modifier: Modifier = Modifier) {
    AttendanceCard(modifier = modifier) {
        rows.forEachIndexed { index, row ->
            if (index > 0) InsetDivider(start = TIMELINE_TEXT_INSET)
            TimelineRow(
                row = row,
                lineAbove = index > 0,
                lineBelow = index < rows.lastIndex
            )
        }
    }
}

@Composable
private fun TimelineRow(row: TimelineRowUi, lineAbove: Boolean, lineBelow: Boolean) {
    val lineColor = TextDisabledLight
    val spoken = buildString {
        append(row.label)
        append(", ")
        append(
            when (row.timeTone) {
                TimeTone.EMPTY -> "belum ada"
                TimeTone.QUEUED -> "${row.time}, menunggu dikirim"
                else -> row.time
            }
        )
        row.flag?.let { append(", ").append(it) }
        row.note?.let { append(", catatan: ").append(it) }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val x = (Dimens.CONTENT_HORIZONTAL_PADDING + MARKER_SIZE / 2).toPx()
                val centre = size.height / 2
                val clearance = (MARKER_SIZE / 2 + 0.5.dp).toPx()
                if (lineAbove) drawDots(lineColor, x, 0f, centre - clearance)
                if (lineBelow) drawDots(lineColor, x, centre + clearance, size.height)
            }
            .clearAndSetSemantics { contentDescription = spoken }
            .padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Spacing.md,
                top = Dimens.FIELD_VERTICAL_PADDING,
                bottom = Dimens.FIELD_VERTICAL_PADDING
            ),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimelineMarker(row.marker)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)
        ) {
            Text(text = row.label, style = CustomTypography.rowBody, color = TextPrimaryLight)
            row.flag?.let { Text(text = it, style = CustomTypography.rowCaption, color = WarningText) }
            row.note?.let { Text(text = it, style = CustomTypography.rowCaption, color = TextSecondaryLight) }
            row.photo?.let { photo ->
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = Spacing.xxs)
                        .size(THUMBNAIL_SIZE)
                        .clip(RoundedCornerShape(BorderRadius.sm))
                        .background(SurfaceContainerHigh)
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (row.timeTone == TimeTone.QUEUED) {
                Icon(
                    painter = painterResource(R.drawable.ic_ph_cloud_slash),
                    contentDescription = null,
                    tint = TextDisabledLight,
                    modifier = Modifier.size(Spacing.md)
                )
            }
            Text(
                text = row.time,
                style = CustomTypography.numberBase,
                color = when (row.timeTone) {
                    TimeTone.RECORDED -> TextPrimaryLight
                    TimeTone.FLAGGED -> Error
                    TimeTone.EMPTY, TimeTone.QUEUED -> TextDisabledLight
                }
            )
        }
    }
}

@Composable
internal fun TimelineMarker(style: MarkerStyle) {
    val color = if (style == MarkerStyle.ACTIVE) Primary else TextDisabledLight
    Canvas(modifier = Modifier.size(MARKER_SIZE)) {
        val stroke = 1.5.dp.toPx()
        if (style == MarkerStyle.PENDING) {
            drawCircle(color = color, radius = 5.dp.toPx() - stroke / 2, style = Stroke(width = stroke))
        } else {
            drawCircle(color = color, radius = 5.dp.toPx())
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDots(
    color: Color,
    x: Float,
    from: Float,
    to: Float
) {
    val radius = 1.dp.toPx()
    val pitch = 5.dp.toPx()
    var y = from + radius
    while (y + radius <= to) {
        drawCircle(color = color, radius = radius, center = Offset(x, y))
        y += pitch
    }
}
