package com.android.feature.attendance.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.ActionOrange
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Neutral16
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceMapCard
import com.android.feature.attendance.ui.components.AttendanceOverlayTopBar
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.EvidenceThumbnail
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.ListRow
import com.android.feature.attendance.ui.components.MAP_HEIGHT
import com.android.feature.attendance.ui.components.MarkerStyle
import com.android.feature.attendance.ui.components.TopBarIconAction
import com.android.feature.attendance.ui.components.SkeletonBlock
import com.android.feature.attendance.ui.components.StackedRow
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
    onOpenEvidence: (LeaveUi) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLoading = model.body is AttendanceBody.Loading
    val refreshState = rememberPullToRefreshState()
    val topBarBottom = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + TOP_BAR_CLEARANCE
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = refreshState,
            modifier = Modifier.fillMaxSize(),
            // Below the see-through top bar, not under it: the indicator clips at its own top edge,
            // so it slides out from the bar's bottom edge.
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = refreshState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topBarBottom)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
            ) {
                // The map grows by exactly as far as the spinner has come down, so the cards move with
                // the spinner and stay held down while it spins (SG-202). While the first config
                // loads, the same full-bleed shape pulses in grey, with no zone and no dot.
                val pulse = rememberSkeletonPulse(isLoading)
                FullBleedMap(
                    model = model,
                    isDark = isDark,
                    stretch = PullToRefreshDefaults.PositionalThreshold * refreshState.distanceFraction,
                    skeletonAlpha = pulse.takeIf { isLoading }
                )
                Column(
                    modifier = Modifier.padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md)
                ) {
                    when (val body = model.body) {
                        AttendanceBody.Loading -> LoadingBody(pulse)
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
                            LeaveCard(body.leave, onOpenEvidence = { onOpenEvidence(body.leave) })
                            if (body.leave.canCancel) {
                                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                    // Figma "Leave": the outlined error button, Material's form of the
                                    // iOS tinted destructive capsule.
                                    ButtonCustom(
                                        text = "Batalkan Laporan",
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
            TopBarIconAction(R.drawable.ic_ph_calendar_dots, "Jadwal presensi", onOpenSchedule, enabled = model.hasSchedule)
            TopBarIconAction(R.drawable.ic_ph_clock_counter_clockwise, "Riwayat presensi", onOpenHistory)
        }
    }
}

/** Figma "Map": edge to edge from the top of the screen, fading into the page where the cards start. */
@Composable
private fun FullBleedMap(model: AttendanceScreenModel, isDark: Boolean, stretch: Dp, skeletonAlpha: (() -> Float)?) {
    val height = MAP_HEIGHT + MAP_EXTRA_HEIGHT + TOP_BAR_CLEARANCE + stretch + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // The fade is a mask on the map, not a colour laid over it: in dark mode the page background is
    // transparent (the app-root gradient shows through), so there is no colour to fade towards.
    val fade = Modifier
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
    if (skeletonAlpha != null) {
        SkeletonBlock(
            modifier = fade
                .fillMaxWidth()
                .height(height)
                .graphicsLayer { alpha = skeletonAlpha() }
                .semantics { contentDescription = "Memuat peta" },
            radius = 0.dp,
            strong = false
        )
        return
    }
    AttendanceMapCard(
        position = model.position,
        fallbackCentre = model.mapFallback,
        isDark = isDark,
        zones = model.zones,
        height = height,
        shape = RectangleShape,
        modifier = fade
    )
}

/**
 * The alpha the loading skeleton breathes with, so a slow load reads as working, not frozen. Handed
 * out as a lambda read in the draw layer, so the pulse never recomposes the page.
 */
@Composable
private fun rememberSkeletonPulse(active: Boolean): () -> Float {
    if (!active) return { 1f }
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha = transition.animateFloat(
        initialValue = 1f,
        targetValue = SKELETON_PULSE_LOW,
        animationSpec = infiniteRepeatable(tween(SKELETON_PULSE_MILLIS), RepeatMode.Reverse),
        label = "skeleton alpha"
    )
    return { alpha.value }
}

private const val SKELETON_PULSE_LOW = 0.45f
private const val SKELETON_PULSE_MILLIS = 900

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

/**
 * The main button, the grey "Tidak Bisa Hadir" under it while the day can still be reported, and the
 * line under both that says why the button is off (Figma "Not open yet").
 */
@Composable
internal fun ActionBlock(action: ActionUi, onAction: (ActionIntent) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        ButtonCustom(
            text = action.label,
            onClick = { onAction(action.intent) },
            enabled = action.enabled,
            isFullWidth = true,
            backgroundColor = if (action.isReport) ActionOrange else Primary
        )
        if (action.offersReport) {
            // Figma's Filled button on status/neutral-subtle: the Button set has no Tonal variant.
            ButtonCustom(
                text = "Tidak Bisa Hadir",
                onClick = { onAction(ActionIntent.REPORT_ABSENCE) },
                isFullWidth = true,
                backgroundColor = Neutral16,
                textColor = TextPrimaryLight
            )
        }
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

/**
 * Figma "Card / Leave": the declared status, its dates, the letter behind it, and what was filed
 * with it, in the iOS order. The attachment opens full screen on a tap.
 */
@Composable
private fun LeaveCard(leave: LeaveUi, onOpenEvidence: () -> Unit) {
    AttendanceCard {
        ValueRow(label = "Status", value = leave.status)
        InsetDivider()
        ValueRow(label = "Tanggal", value = leave.dateRange)
        leave.letterNumber?.let { number ->
            InsetDivider()
            ValueRow(label = "Surat", value = number)
        }
        if (leave.photo != null) {
            InsetDivider()
            ListRow(label = "Foto", verticalPadding = Spacing.xs) {
                EvidenceThumbnail(model = leave.photo, isPdf = leave.isPdf, onClick = onOpenEvidence)
            }
        }
        leave.note?.let { note ->
            InsetDivider()
            StackedRow(label = "Keterangan", value = note)
        }
    }
}

/** Figma "Loading": the cards' shapes in grey, pulsing with the map's place above them. */
@Composable
private fun LoadingBody(pulse: () -> Float) {
    Column(
        modifier = Modifier
            .graphicsLayer { alpha = pulse() }
            .semantics { contentDescription = "Memuat presensi" },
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
