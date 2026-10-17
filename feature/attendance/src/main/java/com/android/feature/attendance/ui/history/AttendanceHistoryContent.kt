package com.android.feature.attendance.ui.history

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.Elevation
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceDialog
import com.android.feature.attendance.ui.components.AttendanceTopBar
import com.android.feature.attendance.ui.components.DialogAction
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.SheetDragHandle
import com.android.feature.attendance.ui.components.SkeletonBlock
import com.android.feature.attendance.ui.components.StatusBadge
import com.android.feature.attendance.ui.components.TopBarIconAction
import com.android.feature.attendance.util.export.AttendanceExportFormat
import java.time.Month
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Riwayat presensi, stateless. The month picker and the filter menu open from the top bar; their
 * open state is the layout's own, since nothing outside the screen needs it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceHistoryContent(
    uiState: AttendanceHistoryUiState,
    onBack: () -> Unit,
    onSelectMonth: (YearMonth) -> Unit,
    onSelectFilter: (AttendanceOutcome?) -> Unit,
    onOpenDay: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onExport: (AttendanceExportFormat) -> Unit = {},
    onCancelExport: () -> Unit = {},
    onDismissExportError: () -> Unit = {},
    initialMonthPickerOpen: Boolean = false,
    initialFilterOpen: Boolean = false,
    initialDownloadOpen: Boolean = false
) {
    var showMonthPicker by rememberSaveable { mutableStateOf(initialMonthPickerOpen) }
    var showFilter by rememberSaveable { mutableStateOf(initialFilterOpen) }
    var showDownload by rememberSaveable { mutableStateOf(initialDownloadOpen) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        AttendanceTopBar(title = "Riwayat Presensi", onBack = onBack) {
            TopBarIconAction(
                icon = R.drawable.ic_ph_calendar,
                contentDescription = "Pilih Periode",
                onClick = { showMonthPicker = true }
            )
            Box {
                // The funnel fills while a status narrows the list, as iOS draws it.
                TopBarIconAction(
                    icon = if (uiState.isFiltered) R.drawable.ic_ph_funnel_fill else R.drawable.ic_ph_funnel,
                    contentDescription = "Filter Status",
                    onClick = { showFilter = true }
                )
                FilterMenu(
                    expanded = showFilter,
                    selected = uiState.filter,
                    onSelect = {
                        showFilter = false
                        onSelectFilter(it)
                    },
                    onDismiss = { showFilter = false }
                )
            }
            Box {
                TopBarIconAction(
                    icon = R.drawable.ic_ph_download_simple,
                    contentDescription = "Unduh Rekap",
                    onClick = { showDownload = true },
                    enabled = !uiState.isExporting
                )
                DownloadMenu(
                    expanded = showDownload,
                    onSelect = {
                        showDownload = false
                        onExport(it)
                    },
                    onDismiss = { showDownload = false }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = uiState.isLoading && uiState.records.isNotEmpty(),
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            val rows = uiState.rows
            when {
                uiState.isLoading && uiState.records.isEmpty() -> HistorySkeleton()
                uiState.error != null && uiState.records.isEmpty() -> EmptyState(
                    title = "Gagal Memuat",
                    body = uiState.error,
                    icon = R.drawable.ic_ph_warning_circle,
                    onRetry = onRefresh
                )
                rows.isEmpty() -> EmptyState(title = "Tidak ada data", body = uiState.emptyMessage)
                else -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl)
                ) {
                    AttendanceCard {
                        rows.forEachIndexed { index, row ->
                            if (index > 0) InsetDivider()
                            HistoryRow(row = row, onOpen = { onOpenDay(row.date) })
                        }
                    }
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthPickerSheet(
            selected = uiState.month,
            onApply = {
                showMonthPicker = false
                onSelectMonth(it)
            },
            onDismiss = { showMonthPicker = false }
        )
    }

    uiState.export?.let { export ->
        ExportProgressDialog(monthLabel = uiState.monthLabel, progress = export.progress, onCancel = onCancelExport)
    }

    uiState.exportError?.let { message ->
        AttendanceDialog(
            title = "Gagal",
            body = message,
            actions = listOf(DialogAction("OK", onClick = onDismissExportError)),
            onDismiss = onDismissExportError
        )
    }
}

/** Figma "History (download)": the month's recap as PDF, Excel or CSV, each with its file glyph. */
@Composable
private fun DownloadMenu(expanded: Boolean, onSelect: (AttendanceExportFormat) -> Unit, onDismiss: () -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(BorderRadius.sm),
        containerColor = BackgroundPaperLight
    ) {
        AttendanceExportFormat.entries.forEach { format ->
            DropdownMenuItem(
                text = { Text(text = format.label, style = CustomTypography.rowBody, color = TextPrimaryLight) },
                leadingIcon = {
                    Icon(painter = painterResource(format.icon), contentDescription = null, tint = TextSecondaryLight)
                },
                onClick = { onSelect(format) }
            )
        }
    }
}

/**
 * Figma "History (preparing)": "Menyiapkan File", the month, a determinate bar moved by the
 * download's real phases, and Batal. The Alert dialog has no slot for a bar, so it is drawn here on
 * the same surface.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ExportProgressDialog(monthLabel: String, progress: Float, onCancel: () -> Unit) {
    BasicAlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false)
    ) {
        ExportProgressCard(monthLabel = monthLabel, progress = progress, onCancel = onCancel)
    }
}

@Composable
internal fun ExportProgressCard(monthLabel: String, progress: Float, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(targetValue = progress, animationSpec = tween(PROGRESS_FILL_MILLIS), label = "export progress")
    Surface(
        modifier = modifier.widthIn(max = DIALOG_WIDTH),
        shape = MaterialTheme.shapes.extraLarge,
        color = BackgroundPaperLight,
        shadowElevation = Elevation.xl
    ) {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            Text(
                text = "Menyiapkan File",
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimaryLight
            )
            Text(
                text = "Rekap presensi $monthLabel sedang dibuat.",
                style = CustomTypography.rowBody,
                color = TextSecondaryLight
            )
            LinearProgressIndicator(
                progress = { shown },
                modifier = Modifier.fillMaxWidth(),
                color = Primary,
                trackColor = Primary16
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel, shape = RoundedCornerShape(BorderRadius.md)) {
                    Text(text = "Batal", style = MaterialTheme.typography.titleSmall, color = Primary)
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(row: HistoryRowUi, onOpen: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (row.isOpenable) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = "${row.title}, ${row.badge.label}, ${row.subtitle.replace(NO_VALUE, "tidak ada jam")}"
                if (row.isOpenable) role = Role.Button
            }
            .padding(start = Dimens.CONTENT_HORIZONTAL_PADDING, end = Spacing.md, top = Spacing.sm, bottom = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // At a large font the badge beside the date leaves the date too little room and splits it
        // mid-word, so from 150 % on it moves under the times instead.
        val stacked = LocalDensity.current.fontScale >= STACKED_FONT_SCALE
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxxs)) {
            Text(text = row.title, style = CustomTypography.rowBody, color = TextPrimaryLight)
            Text(text = row.subtitle, style = CustomTypography.rowCaption, color = TextSecondaryLight)
            if (stacked) StatusBadge(row.badge, modifier = Modifier.padding(top = Spacing.xxs))
        }
        if (!stacked) StatusBadge(row.badge)
        if (row.isOpenable) DisclosureCaret()
    }
}

/** Figma "History (filter)": a menu off the funnel, "Semua" and the seven statuses. */
@Composable
private fun FilterMenu(
    expanded: Boolean,
    selected: AttendanceOutcome?,
    onSelect: (AttendanceOutcome?) -> Unit,
    onDismiss: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(BorderRadius.sm),
        containerColor = BackgroundPaperLight
    ) {
        (listOf<AttendanceOutcome?>(null) + AttendanceHistoryUiState.FILTERS).forEach { option ->
            val isSelected = option == selected
            DropdownMenuItem(
                text = { Text(text = option?.label ?: "Semua", style = CustomTypography.rowBody, color = TextPrimaryLight) },
                leadingIcon = {
                    if (isSelected) {
                        Icon(painter = painterResource(R.drawable.ic_ph_check), contentDescription = null, tint = TextPrimaryLight)
                    } else {
                        Spacer(Modifier.size(Spacing.xl))
                    }
                },
                onClick = { onSelect(option) },
                modifier = Modifier.semantics { this.selected = isSelected }
            )
        }
    }
}

/** Figma "History (month picker)": a year stepper over a 3×4 grid of month chips. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthPickerSheet(selected: YearMonth, onApply: (YearMonth) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = BorderRadius.xxl, topEnd = BorderRadius.xxl),
        containerColor = BackgroundPaperLight,
        dragHandle = { SheetDragHandle() }
    ) {
        MonthPickerContent(selected = selected, onApply = onApply, onCancel = onDismiss)
    }
}

@Composable
internal fun MonthPickerContent(selected: YearMonth, onApply: (YearMonth) -> Unit, onCancel: () -> Unit) {
    var year by rememberSaveable { mutableIntStateOf(selected.year) }
    var month by rememberSaveable { mutableIntStateOf(selected.monthValue) }
    val locale = Locale("id", "ID")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Text(text = "Pilih Periode", style = MaterialTheme.typography.titleLarge, color = TextPrimaryLight)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { year -= 1 }) {
                Icon(painter = painterResource(R.drawable.ic_ph_caret_left), contentDescription = "Tahun sebelumnya", tint = TextPrimaryLight)
            }
            Text(text = year.toString(), style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight)
            IconButton(onClick = { year += 1 }) {
                Icon(painter = painterResource(R.drawable.ic_ph_caret_right), contentDescription = "Tahun berikutnya", tint = TextPrimaryLight)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Month.entries.chunked(MONTHS_PER_ROW).forEach { rowMonths ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    rowMonths.forEach { entry ->
                        val isSelected = entry.value == month
                        FilterChip(
                            selected = isSelected,
                            onClick = { month = entry.value },
                            label = {
                                Text(
                                    text = entry.getDisplayName(TextStyle.SHORT, locale).removeSuffix("."),
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.labelLarge,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                            },
                            leadingIcon = if (isSelected) {
                                { Icon(painter = painterResource(R.drawable.ic_ph_check), contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(BorderRadius.sm),
                            colors = FilterChipDefaults.filterChipColors(
                                labelColor = TextPrimaryLight,
                                selectedContainerColor = Primary16,
                                selectedLabelColor = Primary,
                                selectedLeadingIconColor = Primary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = InputBorderLight
                            )
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ButtonCustom(
                text = "Batal",
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                backgroundColor = BackgroundPaperLight,
                textColor = Primary,
                borderColor = Primary
            )
            ButtonCustom(
                text = "Terapkan",
                onClick = { onApply(YearMonth.of(year, month)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Figma "History (empty)": an icon, a title and why, centred. A failed load wears the warning glyph
 * and offers Coba Lagi, as iOS's error state does.
 */
@Composable
private fun EmptyState(
    title: String,
    body: String,
    @DrawableRes icon: Int = R.drawable.ic_ph_calendar_blank,
    onRetry: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically)
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(EMPTY_ICON_SIZE)
        )
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight, textAlign = TextAlign.Center)
        Text(text = body, style = CustomTypography.rowBody, color = TextSecondaryLight, textAlign = TextAlign.Center)
        onRetry?.let {
            ButtonCustom(text = "Coba Lagi", onClick = it, modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}

/** The list's shape in grey while the month loads, as the attendance skeleton draws a card. */
@Composable
private fun HistorySkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Spacing.md, end = Spacing.md, top = Spacing.xs)
            .semantics { contentDescription = "Memuat riwayat" }
    ) {
        AttendanceCard {
            repeat(SKELETON_ROWS) { index ->
                if (index > 0) InsetDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = Dimens.CONTENT_HORIZONTAL_PADDING, end = Spacing.md, top = Spacing.md, bottom = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        SkeletonBlock(Modifier.size(width = SKELETON_TITLE, height = Spacing.sm))
                        SkeletonBlock(Modifier.size(width = SKELETON_CAPTION, height = Spacing.sm))
                    }
                    SkeletonBlock(Modifier.size(width = SKELETON_BADGE, height = Spacing.xl), strong = false)
                }
            }
        }
    }
}

private const val MONTHS_PER_ROW = 4
private const val PROGRESS_FILL_MILLIS = 350
private val DIALOG_WIDTH = 312.dp
/** Figma "History (empty)": the calendar glyph at 48. */
private val EMPTY_ICON_SIZE = 48.dp
private const val STACKED_FONT_SCALE = 1.5f
private const val SKELETON_ROWS = 6
private val SKELETON_TITLE = Spacing.xxxxl * 3
private val SKELETON_CAPTION = Spacing.xxxxl * 2
private val SKELETON_BADGE = Spacing.xxxxl + Spacing.xs
