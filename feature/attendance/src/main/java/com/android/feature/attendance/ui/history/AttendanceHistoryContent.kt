package com.android.feature.attendance.ui.history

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import com.android.core.designsystem.components.ButtonCustom
import com.android.core.designsystem.components.Dimens
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.CustomTypography
import com.android.core.designsystem.theme.InputBorderLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.Primary16
import com.android.core.designsystem.theme.Spacing
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.attendance.R
import com.android.feature.attendance.domain.model.AttendanceOutcome
import com.android.feature.attendance.ui.components.AttendanceCard
import com.android.feature.attendance.ui.components.AttendanceTopBar
import com.android.feature.attendance.ui.components.DisclosureCaret
import com.android.feature.attendance.ui.components.InsetDivider
import com.android.feature.attendance.ui.components.SheetDragHandle
import com.android.feature.attendance.ui.components.SkeletonBlock
import com.android.feature.attendance.ui.components.StatusBadge
import com.android.feature.attendance.ui.components.TopBarIconAction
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
    initialMonthPickerOpen: Boolean = false,
    initialFilterOpen: Boolean = false
) {
    var showMonthPicker by rememberSaveable { mutableStateOf(initialMonthPickerOpen) }
    var showFilter by rememberSaveable { mutableStateOf(initialFilterOpen) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDefaultLight)
    ) {
        AttendanceTopBar(title = "Riwayat presensi", onBack = onBack) {
            TopBarIconAction(
                icon = R.drawable.ic_ph_calendar_dots,
                contentDescription = "Pilih bulan",
                onClick = { showMonthPicker = true }
            )
            Box {
                TopBarIconAction(
                    icon = R.drawable.ic_ph_funnel,
                    contentDescription = "Filter status",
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
                    title = "Gagal memuat",
                    body = uiState.error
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
        Text(text = "Pilih periode", style = MaterialTheme.typography.titleLarge, color = TextPrimaryLight)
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

/** Figma "History (empty)": an icon, a title and why, centred. */
@Composable
private fun EmptyState(title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_ph_calendar_blank),
            contentDescription = null,
            tint = TextSecondaryLight,
            modifier = Modifier.size(Spacing.xxxl)
        )
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimaryLight, textAlign = TextAlign.Center)
        Text(text = body, style = CustomTypography.rowBody, color = TextSecondaryLight, textAlign = TextAlign.Center)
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
private const val STACKED_FONT_SCALE = 1.5f
private const val SKELETON_ROWS = 6
private val SKELETON_TITLE = Spacing.xxxxl * 3
private val SKELETON_CAPTION = Spacing.xxxxl * 2
private val SKELETON_BADGE = Spacing.xxxxl + Spacing.xs
