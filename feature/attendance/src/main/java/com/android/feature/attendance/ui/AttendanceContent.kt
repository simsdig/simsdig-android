package com.android.feature.attendance.ui

import androidx.compose.foundation.background
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.ServiceOrange
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.SurfaceContainerHigh
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceMapCard
import com.android.feature.attendance.ui.components.AttendanceOverlayTopBar
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.ListRow
import com.android.feature.attendance.ui.components.MAP_HEIGHT
import com.android.feature.attendance.ui.components.MarkerStyle
import com.android.feature.attendance.ui.components.TopBarIconAction
import com.android.feature.attendance.ui.components.SkeletonBlock
import com.android.feature.attendance.ui.components.StackedRow
import com.android.feature.attendance.ui.components.THUMBNAIL_SIZE
import com.android.feature.attendance.ui.components.TIMELINE_TEXT_INSET
import com.android.feature.attendance.ui.components.TimelineCard
import com.android.feature.attendance.ui.components.TimelineMarker
import com.android.feature.attendance.ui.components.ValueRow

/**
 * The Presensi screen, stateless: everything it draws is in [model], and every tap goes out through
 * a lambda. [AttendanceScreen] owns the ViewModel, the sheets and the dialogs on top of it.
 *
 * @param memo the note being typed into the "Catatan" card, sent with the next punch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceContent(
    model: AttendanceScreenModel,
    memo: String,
    isRefreshing: Boolean,
    isDark: Boolean,
    onBack: () -> Unit,
    onOpenSchedule: () -> Unit,
    onOpenHistory: () -> Unit,
    onMemoChanged: (String) -> Unit,
    onAction: (ActionIntent) -> Unit,
    onCancelLeave: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasMap by rememberUpdatedState(model.body !is AttendanceBody.Loading)
    val maxStretchPx = with(LocalDensity.current) { MAP_MAX_STRETCH.toPx() }
    var stretchPx by remember { mutableFloatStateOf(0f) }
    val stretchConnection = remember(maxStretchPx) {
        MapStretchConnection(
            maxPx = maxStretchPx,
            enabled = { hasMap },
            get = { stretchPx },
            set = { stretchPx = it }
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(stretchConnection)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                if (hasMap) {
                    FullBleedMap(model = model, isDark = isDark, stretch = with(LocalDensity.current) { stretchPx.toDp() })
                } else {
                    Spacer(Modifier.statusBarsPadding().height(TOP_BAR_CLEARANCE))
                }
                Column(
                    modifier = Modifier.padding(
                        start = Spacing.md,
                        end = Spacing.md,
                        top = if (hasMap) 0.dp else Spacing.xs,
                        bottom = Spacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    when (val body = model.body) {
                        AttendanceBody.Loading -> LoadingBody()
                        is AttendanceBody.Punch -> {
                            DateCard(model.dateLabel)
                            TimelineCard(rows = body.timeline)
                            body.periodic?.let { PeriodicCard(it) }
                            if (body.showNote) NoteCard(memo = memo, onMemoChanged = onMemoChanged)
                            ActionBlock(action = body.action, onAction = onAction)
                        }
                        is AttendanceBody.DayOff -> {
                            DateCard(model.dateLabel)
                            AttendanceCard {
                                StackedCaption(title = body.title, caption = body.subtitle)
                            }
                        }
                        is AttendanceBody.Leave -> {
                            DateCard(model.dateLabel)
                            LeaveCard(body.leave)
                            if (body.leave.canCancel) {
                                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                    ButtonCustom(
                                        text = "Batalkan laporan",
                                        onClick = onCancelLeave,
                                        enabled = !body.leave.isCancelling,
                                        isFullWidth = true,
                                        backgroundColor = Color.Transparent,
                                        textColor = Error,
                                        borderColor = Error
                                    )
                                    Helper("Membatalkan hari ini dan tanggal berikutnya.")
                                }
                            }
                        }
                    }
                }
            }
        }
        AttendanceOverlayTopBar(title = "Presensi", onBack = onBack) {
            TopBarIconAction(R.drawable.ic_ph_calendar_dots, "Jadwal presensi", onOpenSchedule)
            TopBarIconAction(R.drawable.ic_ph_clock_counter_clockwise, "Riwayat presensi", onOpenHistory)
        }
    }
}

/** Figma "Map": edge to edge from the top of the screen, fading into the page where the cards start. */
@Composable
private fun FullBleedMap(model: AttendanceScreenModel, isDark: Boolean, stretch: Dp) {
    val height = MAP_HEIGHT + MAP_EXTRA_HEIGHT + TOP_BAR_CLEARANCE + stretch + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The fade is a mask on the map, not a colour laid over it: in dark mode the page background is
    // transparent (the app-root gradient shows through), so there is no colour to fade towards.
    AttendanceMapCard(
        position = model.position,
        fallbackCentre = model.mapFallback,
        isDark = isDark,
        zones = model.zones,
        height = height,
        shape = RectangleShape,
        modifier = Modifier
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val fadeStart = (1f - MAP_FADE_HEIGHT.toPx() / size.height).coerceIn(0f, 1f)
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = MAP_FADE_STOPS
                            .map { (at, alpha) -> (fadeStart + at * (1f - fadeStart)) to Color.Black.copy(alpha = 1f - alpha) }
                            .toTypedArray()
                    ),
                    blendMode = BlendMode.DstIn
                )
            }
    )
}

/**
 * Pulling the page down at its top grows the map instead of scrolling: the drag is eased (it moves
 * the map by [DRAG_RESISTANCE] of the finger), stops at [maxPx], and the map springs back on release.
 * Past the limit the leftover pull goes on to the pull-to-refresh above, so refreshing still works.
 */
private class MapStretchConnection(
    private val maxPx: Float,
    private val enabled: () -> Boolean,
    private val get: () -> Float,
    private val set: (Float) -> Unit
) : NestedScrollConnection {

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val current = get()
        if (!enabled() || source != NestedScrollSource.UserInput || available.y >= 0f || current <= 0f) return Offset.Zero
        val next = (current + available.y * DRAG_RESISTANCE).coerceAtLeast(0f)
        set(next)
        return Offset(0f, (next - current) / DRAG_RESISTANCE)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val current = get()
        if (!enabled() || source != NestedScrollSource.UserInput || available.y <= 0f || current >= maxPx) return Offset.Zero
        val next = (current + available.y * DRAG_RESISTANCE).coerceAtMost(maxPx)
        set(next)
        return Offset(0f, (next - current) / DRAG_RESISTANCE)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (get() > 0f) animate(get(), 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { value, _ -> set(value) }
        return Velocity.Zero
    }
}

private const val DRAG_RESISTANCE = 0.6f
private val MAP_MAX_STRETCH = 160.dp
/** What the full-bleed map adds to [MAP_HEIGHT], so it reads as tall as Figma's 406dp frame. */
private val MAP_EXTRA_HEIGHT = 60.dp
private val TOP_BAR_CLEARANCE = 64.dp
private val MAP_FADE_HEIGHT = 120.dp

/** An ease-in-out ramp, so the map melts into the page with no visible edge where the fade starts. */
/** An ease-in-out ramp of how much of the map is hidden, so it melts into the page with no visible edge. */
private val MAP_FADE_STOPS = listOf(0f to 0f, 0.2f to 0.08f, 0.4f to 0.3f, 0.6f to 0.6f, 0.8f to 0.88f, 1f to 1f)

/** Figma "Card / Date": today, in Title/Medium. */
@Composable
private fun DateCard(label: String) {
    AttendanceCard {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Dimens.FIELD_VERTICAL_PADDING),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimaryLight
        )
    }
}

/**
 * Figma "Card / Note": the note sent with the next punch. The card is the field — no box inside a
 * box — with "Catatan" as its placeholder.
 */
@Composable
private fun NoteCard(memo: String, onMemoChanged: (String) -> Unit) {
    AttendanceCard {
        Row(
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_ph_note),
                contentDescription = null,
                tint = TextSecondaryLight
            )
            BasicTextField(
                value = memo,
                onValueChange = onMemoChanged,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = "Catatan" },
                textStyle = CustomTypography.rowBody.copy(color = TextPrimaryLight),
                cursorBrush = SolidColor(Primary),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                decorationBox = { field ->
                    if (memo.isEmpty()) {
                        Text(text = "Catatan", style = CustomTypography.rowBody, color = TextSecondaryLight)
                    }
                    field()
                }
            )
        }
    }
}

/** Figma "Card / Periodic". Not a link yet: the periodic history has no server source to read. */
@Composable
private fun PeriodicCard(card: PeriodicCardUi) {
    AttendanceCard {
        Row(
            modifier = Modifier.padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Spacing.md,
                top = Dimens.FIELD_VERTICAL_PADDING,
                bottom = Dimens.FIELD_VERTICAL_PADDING
            ),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)) {
                Text(text = "Kehadiran berkala", style = CustomTypography.rowBody, color = TextPrimaryLight)
                Text(text = card.subtitle, style = CustomTypography.rowCaption, color = TextSecondaryLight)
            }
            DisclosureCaret()
        }
    }
}

/** The main button, and the line under it that says why it is off (Figma "Not open yet"). */
@Composable
internal fun ActionBlock(action: ActionUi, onAction: (ActionIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        ButtonCustom(
            text = action.label,
            onClick = { onAction(action.intent) },
            enabled = action.enabled,
            isFullWidth = true,
            backgroundColor = if (action.isReport) ServiceOrange else Primary
        )
        action.helper?.let { Helper(it) }
    }
}

@Composable
private fun Helper(text: String) {
    Text(text = text, style = CustomTypography.rowCaption, color = TextSecondaryLight)
}

/** A title over a caption in one card: Figma "Row / Libur". */
@Composable
private fun StackedCaption(title: String, caption: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.CONTENT_HORIZONTAL_PADDING,
                end = Spacing.md,
                top = Dimens.FIELD_VERTICAL_PADDING,
                bottom = Dimens.FIELD_VERTICAL_PADDING
            ),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)
    ) {
        Text(text = title, style = CustomTypography.rowBody, color = TextPrimaryLight)
        Text(text = caption, style = CustomTypography.rowCaption, color = TextSecondaryLight)
    }
}

/** Figma "Card / Leave": the declared status, its dates, and what was filed with it. */
@Composable
private fun LeaveCard(leave: LeaveUi) {
    AttendanceCard {
        ValueRow(label = "Status", value = leave.status)
        InsetDivider()
        ValueRow(label = "Tanggal", value = leave.dateRange)
        leave.photo?.let { photo ->
            InsetDivider()
            ListRow(label = "Foto", verticalPadding = Spacing.xs) {
                AsyncImage(
                    model = photo,
                    contentDescription = "Foto bukti",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(THUMBNAIL_SIZE)
                        .clip(RoundedCornerShape(BorderRadius.sm))
                        .background(SurfaceContainerHigh)
                )
            }
        }
        leave.note?.let { note ->
            InsetDivider()
            StackedRow(label = "Keterangan", value = note)
        }
        leave.letterNumber?.let { number ->
            InsetDivider()
            ValueRow(label = "Surat", value = number)
        }
    }
}

/** Figma "Loading": the cards' shapes in grey, no shimmer. */
@Composable
private fun LoadingBody() {
    Column(
        modifier = Modifier.semantics { contentDescription = "Memuat presensi" },
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        AttendanceCard {
            SkeletonBlock(
                modifier = Modifier
                    .padding(horizontal = Spacing.md, vertical = Spacing.lg)
                    .size(width = SKELETON_DATE_WIDTH, height = Spacing.sm)
            )
        }
        AttendanceCard {
            SkeletonTimelineRow(MarkerStyle.DONE)
            InsetDivider(start = TIMELINE_TEXT_INSET)
            SkeletonTimelineRow(MarkerStyle.PENDING)
        }
        AttendanceCard {
            Row(
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SkeletonBlock(modifier = Modifier.size(Spacing.xl), strong = false)
                SkeletonBlock(modifier = Modifier.size(width = SKELETON_NOTE_WIDTH, height = Spacing.sm))
            }
        }
        SkeletonBlock(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Spacing.xxxxl),
            radius = BorderRadius.md,
            strong = false
        )
    }
}

@Composable
private fun SkeletonTimelineRow(marker: MarkerStyle) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Dimens.CONTENT_HORIZONTAL_PADDING, end = Spacing.md, top = Spacing.md, bottom = Spacing.md),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TimelineMarker(marker)
        SkeletonBlock(modifier = Modifier.size(width = Spacing.xxxxl, height = Spacing.sm))
        Row(modifier = Modifier.weight(1f)) {}
        SkeletonBlock(modifier = Modifier.size(width = Spacing.xxxl, height = Spacing.sm))
    }
}

private val SKELETON_DATE_WIDTH = 240.dp - Spacing.lg
private val SKELETON_NOTE_WIDTH = Spacing.xxxxl + Spacing.sm
