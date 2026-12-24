package com.android.feature.lms.ui.coursedetail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.ui.components.LmsCard
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.formatDate
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun MaterialType.rowIcon(): ImageVector = when (this) {
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.PDF -> Icons.Filled.PictureAsPdf
    MaterialType.AUDIO -> Icons.Filled.MusicNote
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.MEET_LINK -> Icons.Filled.VideoCall
}

@Composable
internal fun ClassworkSectionCard(
    section: ClassworkSection,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenQuiz: (String) -> Unit = {},
    isTeacher: Boolean = false,
    canReorder: Boolean = false,
    onReorder: (List<ClassworkItem>) -> Unit = {},
    sectionDragHandle: (@Composable () -> Unit)? = null,
    onMoveItemUp: ((ClassworkItem) -> Unit)? = null,
    onMoveItemDown: ((ClassworkItem) -> Unit)? = null,
    onRequestMove: ((ClassworkItem) -> Unit)? = null,
) {
    var isExpanded by remember(section.id) { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(targetValue = if (isExpanded) 90f else 0f, label = "sectionChevron")

    LmsCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (sectionDragHandle != null) {
                    sectionDragHandle()
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = if (section.id == "untopiced") "Tanpa topik" else section.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${section.completedCount} / ${section.items.size} selesai",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp).rotate(chevronRotation - 90f),
                )
            }

            if (isExpanded && section.items.isNotEmpty()) {
                HorizontalHairline()
                val onClickFor: (ClassworkItem) -> Unit = { item ->
                    when (item) {
                        is ClassworkItem.MaterialWork -> onOpenMaterial(item.material.id)
                        is ClassworkItem.AssignmentWork -> onOpenAssignment(item.assignment.id)
                        is ClassworkItem.QuizWork -> onOpenQuiz(item.quiz.id)
                    }
                }
                if (canReorder) {
                    ReorderableClassworkRows(
                        items = section.items,
                        isTeacher = isTeacher,
                        onClick = onClickFor,
                        onReorder = onReorder,
                        onMoveItemUp = onMoveItemUp,
                        onMoveItemDown = onMoveItemDown,
                        onRequestMove = onRequestMove,
                    )
                } else {
                    section.items.forEachIndexed { index, item ->
                        if (index > 0) HorizontalHairline()
                        ClassworkRow(
                            item = item,
                            number = index + 1,
                            isTeacher = isTeacher,
                            onClick = { onClickFor(item) },
                            onMoveClick = onRequestMove?.let { fn -> { fn(item) } },
                        )
                    }
                }
            }
        }
    }
}

private const val SETTLE_MILLIS = 220
private val SettleAnimationSpec = tween<Float>(SETTLE_MILLIS)
private val DragLiftAnimationSpec = tween<Float>(120)

/**
 * Long-press drag-to-reorder for a plain `Column` (no `animateItem()` there, so displaced items
 * reflow with a hand-rolled FLIP animation). [onReorder] fires once per drag that changed the order; the
 * caller persists it and reverts on failure. The edge callbacks end the drag session and hand the item to
 * a different column.
 */
@Composable
internal fun <T : Any> DragReorderColumn(
    items: List<T>,
    keySelector: (T) -> Any,
    onReorder: (List<T>) -> Unit,
    modifier: Modifier = Modifier,
    onDragPastTopEdge: ((T) -> Unit)? = null,
    onDragPastBottomEdge: ((T) -> Unit)? = null,
    itemContent: @Composable (item: T, index: Int, scope: DragScope) -> Unit,
) {
    val state = remember { DragReorderState(items, keySelector) }
    // In composition, as rememberUpdatedState does it, so a new list is on screen in the same frame.
    state.sync(items)
    val currentOnReorder by rememberUpdatedState(onReorder)
    val currentOnPastTop by rememberUpdatedState(onDragPastTopEdge)
    val currentOnPastBottom by rememberUpdatedState(onDragPastBottomEdge)
    LaunchedEffect(state.draggedKey) {
        if (state.draggedKey != null) return@LaunchedEffect
        delay(SETTLE_MILLIS.toLong())
        state.settle()
    }

    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    Column(modifier = modifier) {
        state.order.forEachIndexed { index, item ->
            val itemKey = keySelector(item)
            val isDragged = itemKey == state.draggedKey
            // Keyed by item, not index: otherwise the first swap rebinds the slot and cancels the running drag gesture.
            key(itemKey) {
                val settleOffset = remember { Animatable(0f) }
                var lastPositionY by remember { mutableFloatStateOf(Float.NaN) }

                fun settleFrom(released: Float) {
                    scope.launch {
                        settleOffset.snapTo(released)
                        settleOffset.animateTo(0f, SettleAnimationSpec)
                    }
                }

                val rootModifier = Modifier
                    .onGloballyPositioned { coords ->
                        state.measured(itemKey, coords.size.height)
                        val newY = coords.positionInParent().y
                        if (!isDragged && !lastPositionY.isNaN() && lastPositionY != newY) {
                            val jump = lastPositionY - newY
                            scope.launch {
                                settleOffset.snapTo(settleOffset.value + jump)
                                settleOffset.animateTo(0f, SettleAnimationSpec)
                            }
                        }
                        lastPositionY = newY
                    }
                    .zIndex(if (isDragged) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragged) state.dragOffset else settleOffset.value
                    }

                // Runs from the row's first touch until the row is gone, so it may only use what stays current:
                // [state] and the callbacks above.
                val dragHandleModifier = Modifier.pointerInput(itemKey) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            state.start(itemKey)
                        },
                        onDragEnd = {
                            // Handed off already.
                            if (state.draggedKey != itemKey) return@detectDragGesturesAfterLongPress
                            val released = state.dragOffset
                            state.drop(itemKey)?.let { currentOnReorder(it) }
                            settleFrom(released)
                        },
                        onDragCancel = {
                            if (state.draggedKey != itemKey) return@detectDragGesturesAfterLongPress
                            val released = state.dragOffset
                            state.cancel(itemKey)
                            settleFrom(released)
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val step = state.drag(itemKey, dragAmount.y)
                            val takeOver = when (step) {
                                DragStep.PAST_TOP -> currentOnPastTop
                                DragStep.PAST_BOTTOM -> currentOnPastBottom
                                else -> null
                            }
                            if (step == DragStep.SWAPPED || takeOver != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (takeOver != null) state.handOff(itemKey)?.let(takeOver)
                        },
                    )
                }

                itemContent(item, index, DragScope(isDragged, rootModifier, dragHandleModifier))
            }
        }
    }
}

internal class DragScope(
    val isDragged: Boolean,
    val rootModifier: Modifier,
    val dragHandleModifier: Modifier,
)

@Composable
private fun ReorderableClassworkRows(
    items: List<ClassworkItem>,
    isTeacher: Boolean,
    onClick: (ClassworkItem) -> Unit,
    onReorder: (List<ClassworkItem>) -> Unit,
    onMoveItemUp: ((ClassworkItem) -> Unit)? = null,
    onMoveItemDown: ((ClassworkItem) -> Unit)? = null,
    onRequestMove: ((ClassworkItem) -> Unit)? = null,
) {
    DragReorderColumn(
        items = items,
        keySelector = { it.id },
        onReorder = onReorder,
        onDragPastTopEdge = onMoveItemUp,
        onDragPastBottomEdge = onMoveItemDown,
    ) { item, index, drag ->
        if (index > 0) HorizontalHairline()
        val elevation by animateDpAsState(if (drag.isDragged) 6.dp else 0.dp, label = "rowElevation")
        val scale by animateFloatAsState(if (drag.isDragged) 1.02f else 1f, animationSpec = DragLiftAnimationSpec, label = "rowScale")

        Surface(
            modifier = drag.rootModifier
                .fillMaxWidth()
                .graphicsLayer { scaleX = scale; scaleY = scale },
            shape = RoundedCornerShape(10.dp),
            color = if (drag.isDragged) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
            shadowElevation = elevation,
        ) {
            ClassworkRow(
                item = item,
                number = index + 1,
                isTeacher = isTeacher,
                onClick = { onClick(item) },
                onMoveClick = onRequestMove?.let { fn -> { fn(item) } },
                dragHandle = {
                    Box(
                        modifier = Modifier.size(44.dp).then(drag.dragHandleModifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DragHandle,
                            contentDescription = "Ubah urutan",
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        }
    }
}

/**
 * The ungrouped "Tanpa topik" bucket is pinned first and never draggable: it is not a real topic.
 * A cross-topic move is ONE [onMoveItemToSection] call so the ViewModel persists it as one atomic
 * update and one PATCH (two calls reverted a finished move on error and could send an empty entries
 * list). The drag hand-off rarely fires on-device (each topic has an isolated `pointerInput`), so
 * [onRequestMoveToTopic] is the reliable path.
 */
@Composable
internal fun ClassworkSectionList(
    sections: List<ClassworkSection>,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenQuiz: (String) -> Unit = {},
    isTeacher: Boolean = false,
    canReorderItems: Boolean = false,
    canReorderSections: Boolean = false,
    onReorderItems: (sectionId: String, itemIds: List<String>) -> Unit = { _, _ -> },
    onReorderSections: (sectionIds: List<String>) -> Unit = {},
    onMoveItemToSection: (itemId: String, toSectionId: String, toFront: Boolean) -> Unit = { _, _, _ -> },
    onRequestMoveToTopic: (ClassworkItem, ClassworkSection) -> Unit = { _, _ -> },
) {
    val untopiced = sections.firstOrNull { it.id == "untopiced" }
    val topicSections = sections.filter { it.id != "untopiced" }
    // Snapshot of the prop order: the item and topic drags never run at once on a single-touch screen.
    val orderedSections = listOfNotNull(untopiced) + topicSections

    fun neighborsOf(section: ClassworkSection): Pair<ClassworkSection?, ClassworkSection?> {
        val at = orderedSections.indexOfFirst { it.id == section.id }
        return orderedSections.getOrNull(at - 1) to orderedSections.getOrNull(at + 1)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        untopiced?.let { section ->
            val (_, next) = neighborsOf(section)
            ClassworkSectionCard(
                section = section,
                onOpenMaterial = onOpenMaterial,
                onOpenAssignment = onOpenAssignment,
                onOpenQuiz = onOpenQuiz,
                isTeacher = isTeacher,
                canReorder = canReorderItems,
                onReorder = { newOrder -> onReorderItems(section.id, newOrder.map { it.id }) },
                onMoveItemDown = next?.let { n -> { item: ClassworkItem -> onMoveItemToSection(item.id, n.id, true) } },
                onRequestMove = { item -> onRequestMoveToTopic(item, section) },
            )
            if (topicSections.isNotEmpty()) Spacer(Modifier.height(16.dp))
        }

        if (canReorderSections && topicSections.size > 1) {
            DragReorderColumn(
                items = topicSections,
                keySelector = { it.id },
                onReorder = { newOrder -> onReorderSections(newOrder.map { it.id }) },
            ) { section, index, drag ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                val elevation by animateDpAsState(if (drag.isDragged) 8.dp else 0.dp, label = "sectionElevation")
                val scale by animateFloatAsState(if (drag.isDragged) 1.01f else 1f, animationSpec = DragLiftAnimationSpec, label = "sectionScale")
                val (prev, next) = neighborsOf(section)

                Surface(
                    modifier = drag.rootModifier
                        .fillMaxWidth()
                        .graphicsLayer { scaleX = scale; scaleY = scale },
                    shape = RoundedCornerShape(16.dp),
                    color = if (drag.isDragged) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent,
                    shadowElevation = elevation,
                ) {
                    ClassworkSectionCard(
                        section = section,
                        onOpenMaterial = onOpenMaterial,
                        onOpenAssignment = onOpenAssignment,
                        onOpenQuiz = onOpenQuiz,
                        isTeacher = isTeacher,
                        canReorder = canReorderItems,
                        onReorder = { newOrder -> onReorderItems(section.id, newOrder.map { it.id }) },
                        sectionDragHandle = {
                            Box(
                                modifier = Modifier.size(44.dp).then(drag.dragHandleModifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DragIndicator,
                                    contentDescription = "Ubah urutan topik",
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        onMoveItemUp = prev?.let { p -> { item: ClassworkItem -> onMoveItemToSection(item.id, p.id, false) } },
                        onMoveItemDown = next?.let { n -> { item: ClassworkItem -> onMoveItemToSection(item.id, n.id, true) } },
                        onRequestMove = { item -> onRequestMoveToTopic(item, section) },
                    )
                }
            }
        } else {
            topicSections.forEachIndexed { index, section ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                val (prev, next) = neighborsOf(section)
                ClassworkSectionCard(
                    section = section,
                    onOpenMaterial = onOpenMaterial,
                    onOpenAssignment = onOpenAssignment,
                    onOpenQuiz = onOpenQuiz,
                    isTeacher = isTeacher,
                    canReorder = canReorderItems,
                    onMoveItemUp = prev?.let { p -> { item: ClassworkItem -> onMoveItemToSection(item.id, p.id, false) } },
                    onMoveItemDown = next?.let { n -> { item: ClassworkItem -> onMoveItemToSection(item.id, n.id, true) } },
                    onReorder = { newOrder -> onReorderItems(section.id, newOrder.map { it.id }) },
                    onRequestMove = { item -> onRequestMoveToTopic(item, section) },
                )
            }
        }
    }
}

@Composable
private fun HorizontalHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun ClassworkRow(
    item: ClassworkItem,
    number: Int,
    isTeacher: Boolean,
    onClick: () -> Unit,
    dragHandle: (@Composable () -> Unit)? = null,
    onMoveClick: (() -> Unit)? = null,
) {
    val (icon, tint) = when (item) {
        is ClassworkItem.MaterialWork -> item.material.type.rowIcon() to MaterialTheme.colorScheme.primary
        is ClassworkItem.AssignmentWork -> Icons.AutoMirrored.Filled.Assignment to LmsColors.Info
        is ClassworkItem.QuizWork -> Icons.Filled.Quiz to LmsColors.Warning
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (dragHandle != null) {
            dragHandle()
        }
        if (!isTeacher) {
            Icon(
                imageVector = if (item.isCompleted) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = if (item.isCompleted) "Selesai" else "Belum selesai",
                tint = if (item.isCompleted) LmsColors.Success else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp),
            )
        }
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "$number. ${item.title}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val dueDate = when (item) {
                is ClassworkItem.AssignmentWork -> item.assignment.dueDate
                is ClassworkItem.QuizWork -> item.quiz.dueAt
                is ClassworkItem.MaterialWork -> null
            }
            // A returned tugas the teacher reopened is not overdue.
            val isOverdue = (item as? ClassworkItem.AssignmentWork)?.assignment?.isOverdue ?: true
            dueDate?.takeIf { it.isNotBlank() }?.let {
                val deadline = deadlineLabel(it, isTeacher = isTeacher, isOverdue = isOverdue)
                Text(
                    text = deadline.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = deadline.color,
                    maxLines = 1,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        if (onMoveClick != null) {
            IconButton(onClick = onMoveClick, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DriveFileMove,
                    contentDescription = "Pindah ke topik lain",
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Icon(
            imageVector = Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(16.dp),
        )
    }
}

private data class DeadlineLabel(val text: String, val color: Color)

@Composable
private fun deadlineLabel(rawDueDate: String, isTeacher: Boolean, isOverdue: Boolean): DeadlineLabel {
    val neutral = DeadlineLabel("Tenggat ${formatDate(rawDueDate)}", MaterialTheme.colorScheme.onSurfaceVariant)
    if (isTeacher) return neutral
    val due = parseLocalDate(rawDueDate) ?: return neutral
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), due)
    return when {
        days < 0 && isOverdue -> DeadlineLabel("Terlambat", Error)
        days < 0 -> neutral
        days == 0L -> DeadlineLabel("Tenggat: hari ini", Warning)
        days == 1L -> DeadlineLabel("Tenggat: besok", Warning)
        days in 2..6 -> DeadlineLabel("Tenggat: $days hari lagi", MaterialTheme.colorScheme.onSurfaceVariant)
        else -> neutral
    }
}

private fun parseLocalDate(raw: String): LocalDate? = try {
    LocalDate.parse(raw.substringBefore('T'))
} catch (e: DateTimeParseException) {
    null
}
