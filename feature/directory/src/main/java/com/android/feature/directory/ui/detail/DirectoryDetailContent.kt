package com.android.feature.directory.ui.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.android.core.designsystem.adaptive.contentWidth
import com.android.core.designsystem.theme.BackgroundDefaultLight
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.CustomFontFamily
import com.android.core.designsystem.theme.DividerLight
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.TextPrimaryLight
import com.android.core.designsystem.theme.TextSecondaryLight
import com.android.feature.directory.domain.model.DirectoryRole
import com.android.feature.directory.domain.model.DirectoryUserDetail
import com.android.feature.directory.ui.components.DirectoryErrorState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectoryDetailContent(
    uiState: DirectoryDetailUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        containerColor = BackgroundDefaultLight,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Detail Pengguna",
                        fontFamily = CustomFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        color = TextPrimaryLight,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Kembali",
                            tint = TextPrimaryLight,
                        )
                    }
                },
                actions = {
                    // `PATCH /api/users/{userId}` is gated on `manage:user`, which the three
                    // directory permissions do not imply — Core's Operator role browses and reads
                    // but 403s on the write. Hiding the button beats offering a dead end.
                    if (uiState.canEdit && uiState.detail != null) {
                        IconButton(onClick = onEdit) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit data",
                                tint = Primary,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundPaperLight),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            PullToRefreshBox(
                isRefreshing = uiState.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }

                    uiState.showError -> DirectoryErrorState(
                        message = uiState.error ?: "Terjadi kesalahan",
                        onRetry = onRetry,
                        modifier = Modifier
                            .fillMaxSize()
                            .contentWidth(),
                    )

                    uiState.detail != null -> DetailBody(detail = uiState.detail)
                }
            }
        }
    }
}

/**
 * The record renders as one continuous sheet rather than a stack of floating cards: this is a
 * school file, and a file reads as a document. Sections are separated by a rule and a heading, not
 * by gaps and shadows, which also gives every value the full width of the screen — a long email or
 * street address no longer breaks across three lines.
 *
 * On a tablet the sheet is capped at [com.android.core.designsystem.components.Dimens
 * .MAX_CONTENT_WIDTH] and centred, block by block, so it reads as a page on a desk rather than a
 * strip of rows a metre wide. Every block is capped — the pinned index included — so the index's
 * own paper still covers exactly the rows scrolling under it. That cap is also what keeps
 * [INLINE_VALUE_MAX_LENGTH] honest: the "does this value fit beside its label" test was measured
 * against a phone-width row, and an uncapped 1280dp row would have made it meaningless.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DetailBody(detail: DirectoryUserDetail, modifier: Modifier = Modifier) {
    val blocks = remember(detail) { buildDetailBlocks(detail) }
    val indexPosition = remember(blocks) { blocks.indexOfFirst { it is DetailBlock.Index } }
    val entries = remember(blocks) {
        blocks.mapIndexedNotNull { position, block ->
            block.indexLabel()?.let { RecordIndexEntry(label = it, blockPosition = position) }
        }
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var indexHeightPx by remember { mutableIntStateOf(0) }

    // Which part of the record the reader is in. Derived from what is actually on screen rather
    // than stored, so it stays honest whether they got there by tapping the index or by scrolling.
    // The pinned index itself is skipped, and so is a section peeking out from under it.
    val activePosition by remember(entries, indexPosition) {
        derivedStateOf {
            val firstBelowIndex = listState.layoutInfo.visibleItemsInfo
                .firstOrNull { it.index > indexPosition && it.offset + it.size > indexHeightPx }
                ?.index
                ?: return@derivedStateOf entries.firstOrNull()?.blockPosition
            entries.lastOrNull { it.blockPosition <= firstBelowIndex }?.blockPosition
                ?: entries.firstOrNull()?.blockPosition
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 0.dp),
    ) {
        blocks.forEachIndexed { position, block ->
            when (block) {
                is DetailBlock.Index -> stickyHeader(key = block.key) {
                    RecordIndex(
                        entries = entries,
                        activePosition = activePosition,
                        onSelect = { target ->
                            scope.launch {
                                // Land the section below the pinned index, not behind it.
                                listState.animateScrollToItem(target, -indexHeightPx)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .contentWidth()
                            .onSizeChanged { indexHeightPx = it.height },
                    )
                }

                else -> item(key = block.key) {
                    val isFirstAfterIndex = position == indexPosition + 1
                    val blockModifier = Modifier.contentWidth()
                    when (block) {
                        is DetailBlock.Hero -> DirectoryDetailHero(block.detail, blockModifier)
                        is DetailBlock.Deactivated -> DeactivatedNotice(blockModifier)
                        is DetailBlock.NoProfile -> NoProfileNotice(blockModifier)
                        is DetailBlock.Roles -> DirectoryRolesBlock(block.roles, blockModifier)
                        is DetailBlock.Section -> SectionBlock(
                            section = block.section,
                            withTopRule = !isFirstAfterIndex,
                            modifier = blockModifier,
                        )

                        is DetailBlock.Index -> Unit
                    }
                }
            }
        }

        // Closes the sheet so the record has a visible end rather than fading into the background.
        item(key = "sheet-end") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .contentWidth(),
            ) {
                HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
                Spacer(
                    Modifier
                        .fillMaxWidth()
                        .height(40.dp),
                )
            }
        }
    }
}

/**
 * The record's own table of contents.
 *
 * Sections with nothing filled in never reach this screen, so the index is not decoration: it is a
 * true statement of what this particular person's record contains, and it tracks where the reader
 * is while they scroll.
 */
@Composable
private fun RecordIndex(
    entries: List<RecordIndexEntry>,
    activePosition: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val stripState = rememberLazyListState()
    val activeIndex = entries.indexOfFirst { it.blockPosition == activePosition }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) stripState.animateScrollToItem(activeIndex)
    }

    Column(modifier = modifier.background(BackgroundPaperLight)) {
        LazyRow(
            state = stripState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.blockPosition }) { position, entry ->
                RecordIndexChip(
                    label = entry.label,
                    selected = position == activeIndex,
                    onClick = { onSelect(entry.blockPosition) },
                )
            }
        }
        HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
    }
}

@Composable
private fun RecordIndexChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) Primary.copy(alpha = 0.12f) else Primary.copy(alpha = 0f),
        label = "recordIndexChipBackground",
    )
    val content by animateColorAsState(
        targetValue = if (selected) Primary else TextSecondaryLight,
        label = "recordIndexChipContent",
    )

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(
            text = label,
            fontFamily = CustomFontFamily,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = content,
        )
    }
}

/** A section's rule and eyebrow. Shared with the roles block. */
@Composable
fun SectionHeading(title: String, withTopRule: Boolean = true) {
    if (withTopRule) {
        HorizontalDivider(color = DividerLight, thickness = 0.5.dp)
    }
    Text(
        text = title.uppercase(),
        fontFamily = CustomFontFamily,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        // Grey, not primary: the blue on this screen belongs to the identity and to the active
        // index chip, which already names the section a reader is standing in.
        color = TextSecondaryLight,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun SectionBlock(
    section: DetailSection,
    withTopRule: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(BackgroundPaperLight),
    ) {
        SectionHeading(section.title, withTopRule = withTopRule)
        section.rows.forEachIndexed { position, row ->
            DetailRowItem(row)
            if (position < section.rows.lastIndex) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 20.dp),
                    color = DividerLight.copy(alpha = 0.5f),
                    thickness = 0.5.dp,
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

/**
 * A record is read by hunting for a value, so the value always leads in size and weight and the
 * label stays a quiet index into it.
 *
 * The layout follows the value: a short one (a date, a golongan darah, "Ya") sits beside its label
 * and keeps the record tight; a long one (an email, a street) takes the full width below its label
 * instead of breaking across three ragged lines. The reader never notices the rule — they only see
 * a record that never wraps awkwardly and never wastes a screen.
 */
@Composable
private fun DetailRowItem(row: DetailRow) {
    val value = row.value.orEmpty()

    if (value.length <= INLINE_VALUE_MAX_LENGTH) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = row.label,
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 17.sp,
                color = TextSecondaryLight,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryLight,
                modifier = Modifier
                    .weight(1.05f)
                    .padding(start = 12.dp),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            Text(
                text = row.label,
                fontFamily = CustomFontFamily,
                fontSize = 12.5.sp,
                color = TextSecondaryLight,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = value,
                fontFamily = CustomFontFamily,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = TextPrimaryLight,
            )
        }
    }
}

/** Beyond this the value stops fitting the right-hand column on a narrow phone. */
private const val INLINE_VALUE_MAX_LENGTH = 22

// === Record structure ===

private data class RecordIndexEntry(val label: String, val blockPosition: Int)

private sealed interface DetailBlock {
    val key: String

    data class Hero(val detail: DirectoryUserDetail) : DetailBlock {
        override val key = "hero"
    }

    data object Deactivated : DetailBlock {
        override val key = "deactivated"
    }

    data object NoProfile : DetailBlock {
        override val key = "no-profile"
    }

    /** The pinned table of contents. Sits after the identity, before the data. */
    data object Index : DetailBlock {
        override val key = "index"
    }

    data class Roles(val roles: List<DirectoryRole>) : DetailBlock {
        override val key = "roles"
    }

    data class Section(val section: DetailSection) : DetailBlock {
        override val key = "section-${section.title}"
    }
}

/** Only the parts a reader can jump to appear in the index; the hero and the notices are context. */
private fun DetailBlock.indexLabel(): String? = when (this) {
    is DetailBlock.Roles -> "Peran"
    is DetailBlock.Section -> section.title
    else -> null
}

private fun buildDetailBlocks(detail: DirectoryUserDetail): List<DetailBlock> = buildList {
    add(DetailBlock.Hero(detail))
    if (!detail.account.active) add(DetailBlock.Deactivated)
    if (detail.type == null) add(DetailBlock.NoProfile)
    add(DetailBlock.Index)

    val sections = buildDetailSections(detail)
    // Roles belong to the account, so they follow it rather than opening the record.
    sections.forEachIndexed { position, section ->
        add(DetailBlock.Section(section))
        if (position == 0 && detail.rolesAvailable) add(DetailBlock.Roles(detail.roles))
    }
    if (sections.isEmpty() && detail.rolesAvailable) add(DetailBlock.Roles(detail.roles))
}
