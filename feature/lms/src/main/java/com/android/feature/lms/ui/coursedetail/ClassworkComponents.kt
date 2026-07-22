package com.android.feature.lms.ui.coursedetail

import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.android.core.designsystem.theme.Error
import com.android.core.designsystem.theme.Warning
import com.android.feature.lms.domain.model.MaterialType
import com.android.feature.lms.ui.components.LmsColors
import com.android.feature.lms.ui.components.formatDate
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.launch

private fun MaterialType.rowIcon(): ImageVector = when (this) {
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.LINK -> Icons.Filled.Link
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.DOCUMENT, MaterialType.OTHER -> Icons.Filled.Description
}

/**
 * One Pembelajaran section: a collapsible "<topic>, x/n selesai" header over a single borderless
 * card holding every item's row, dividers between rows — iOS's `ClassworkSectionView`. Collapse
 * state is local/ephemeral (resets on tab switch), matching iOS.
 *
 * [isTeacher] suppresses the student-relative completion dot and deadline urgency (iOS:
 * `ClassworkRow.isTeacher`). [canReorder] additionally enables long-press drag reordering within
 * the section — teacher-only, gated by the same course-teacher check iOS uses
 * (`CourseDetailView.canManageCourse`).
 */
@Composable
internal fun ClassworkSectionCard(
    section: ClassworkSection,
    onOpenMaterial: (String) -> Unit,
    onOpenAssignment: (String) -> Unit,
    modifier: Modifier = Modifier,
    isTeacher: Boolean = false,
    canReorder: Boolean = false,
    onReorder: (List<ClassworkItem>) -> Unit = {},
) {
    var isExpanded by remember(section.id) { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(targetValue = if (isExpanded) 90f else 0f, label = "sectionChevron")

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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

        if (isExpanded) {
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                    val onClickFor: (ClassworkItem) -> Unit = { item ->
                        when (item) {
                            is ClassworkItem.MaterialWork -> onOpenMaterial(item.material.id)
                            is ClassworkItem.AssignmentWork -> onOpenAssignment(item.assignment.id)
                        }
                    }
                    if (canReorder) {
                        ReorderableClassworkRows(
                            items = section.items,
                            isTeacher = isTeacher,
                            onClick = onClickFor,
                            onReorder = onReorder,
                        )
                    } else {
                        section.items.forEachIndexed { index, item ->
                            if (index > 0) HorizontalHairline()
                            ClassworkRow(
                                item = item,
                                number = index + 1,
                                isTeacher = isTeacher,
                                onClick = { onClickFor(item) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private val SettleAnimationSpec = tween<Float>(220)

/**
 * Long-press drag-to-reorder within one section — iOS's `ClassworkSectionView` drag/drop, adapted
 * to a plain `Column` (these rows aren't `LazyColumn` items, so there's no built-in
 * `Modifier.animateItem()` to reflow them). A row's drag handle tracks the accumulated vertical
 * drag 1:1 (no animation — a dragged row must feel directly attached to the finger); crossing half
 * of a neighboring row's measured height swaps the two in [order] and rebases the live offset so
 * the dragged row doesn't jump.
 *
 * Every OTHER row that gets displaced by that swap would otherwise just teleport to its new slot
 * the instant Compose relayouts the `Column` — so each row runs a small FLIP animation (First,
 * Last, Invert, Play): when [onGloballyPositioned] reports its position jumped without it being
 * the dragged row, it counter-offsets by exactly that jump and animates the counter-offset back to
 * zero, turning the teleport into a slide. The just-released row gets the same treatment on
 * `onDragEnd` — it settles from wherever the finger left it down to its slot instead of snapping.
 *
 * [onReorder] fires once per completed drag with the final order — the caller persists it and
 * reverts the working order on failure (optimistic, like iOS).
 */
@Composable
private fun ReorderableClassworkRows(
    items: List<ClassworkItem>,
    isTeacher: Boolean,
    onClick: (ClassworkItem) -> Unit,
    onReorder: (List<ClassworkItem>) -> Unit,
) {
    var order by remember(items.map { it.id }) { mutableStateOf(items) }
    LaunchedEffect(items) {
        // Re-seed only when the item *set* changes (refresh/add/remove) — an in-flight drag or a
        // just-applied reorder must not be stomped by this recomposition.
        if (items.map { it.id }.toSet() != order.map { it.id }.toSet()) order = items
    }

    val rowHeights = remember { mutableStateMapOf<String, Int>() }
    var draggedId by remember { mutableStateOf<String?>(null) }
    val liveDragOffset = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()

    Column {
        order.forEachIndexed { index, item ->
            if (index > 0) HorizontalHairline()
            val isDragged = item.id == draggedId
            // Keyed by item id, not loop position — a plain Column/forEachIndexed otherwise rebinds
            // each slot by index on every reorder, so the dragged row's slot would suddenly hold a
            // DIFFERENT item mid-swap. Since pointerInput below is keyed on item.id, that rebind
            // would look like "the key changed" and cancel the in-progress drag gesture coroutine
            // right after the first swap. Keying the whole row by item.id keeps its composition (and
            // the running gesture-detector) alive across the reorder, only repositioned.
            key(item.id) {
                val settleOffset = remember { Animatable(0f) }
                var lastPositionY by remember { mutableFloatStateOf(Float.NaN) }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            rowHeights[item.id] = coords.size.height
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
                            translationY = if (isDragged) liveDragOffset.floatValue else settleOffset.value
                        },
                ) {
                    ClassworkRow(
                        item = item,
                        number = index + 1,
                        isTeacher = isTeacher,
                        onClick = { onClick(item) },
                        dragHandle = {
                            Icon(
                                imageVector = Icons.Filled.DragHandle,
                                contentDescription = "Ubah urutan",
                                tint = MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .size(20.dp)
                                    .pointerInput(item.id) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                draggedId = item.id
                                                liveDragOffset.floatValue = 0f
                                            },
                                            onDragEnd = {
                                                val released = liveDragOffset.floatValue
                                                draggedId = null
                                                onReorder(order)
                                                scope.launch {
                                                    settleOffset.snapTo(released)
                                                    settleOffset.animateTo(0f, SettleAnimationSpec)
                                                }
                                            },
                                            onDragCancel = {
                                                val released = liveDragOffset.floatValue
                                                draggedId = null
                                                scope.launch {
                                                    settleOffset.snapTo(released)
                                                    settleOffset.animateTo(0f, SettleAnimationSpec)
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                liveDragOffset.floatValue += dragAmount.y
                                                val currentIndex = order.indexOfFirst { it.id == item.id }
                                                val ownHeight = rowHeights[item.id] ?: return@detectDragGesturesAfterLongPress
                                                if (liveDragOffset.floatValue > ownHeight / 2f && currentIndex < order.lastIndex) {
                                                    val nextId = order[currentIndex + 1].id
                                                    val nextHeight = rowHeights[nextId] ?: ownHeight
                                                    order = order.toMutableList().also { it.add(currentIndex + 1, it.removeAt(currentIndex)) }
                                                    liveDragOffset.floatValue -= nextHeight
                                                } else if (liveDragOffset.floatValue < -ownHeight / 2f && currentIndex > 0) {
                                                    val prevId = order[currentIndex - 1].id
                                                    val prevHeight = rowHeights[prevId] ?: ownHeight
                                                    order = order.toMutableList().also { it.add(currentIndex - 1, it.removeAt(currentIndex)) }
                                                    liveDragOffset.floatValue += prevHeight
                                                }
                                            },
                                        )
                                    },
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalHairline() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

/**
 * One classwork row: completion dot (students only), type icon, numbered title, trailing deadline
 * — iOS's `ClassworkRow`, single line, no per-item card. Teachers never see the completion dot or
 * urgency-tinted deadline (lateness is a per-student fact, not a property of the assignment), and
 * get a drag handle instead when [dragHandle] is supplied.
 */
@Composable
private fun ClassworkRow(
    item: ClassworkItem,
    number: Int,
    isTeacher: Boolean,
    onClick: () -> Unit,
    dragHandle: (@Composable () -> Unit)? = null,
) {
    val (icon, tint) = when (item) {
        is ClassworkItem.MaterialWork -> item.material.type.rowIcon() to MaterialTheme.colorScheme.primary
        is ClassworkItem.AssignmentWork -> Icons.AutoMirrored.Filled.Assignment to LmsColors.Info
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
        Text(
            text = "$number. ${item.title}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item is ClassworkItem.AssignmentWork) {
            item.assignment.dueDate?.takeIf { it.isNotBlank() }?.let {
                val deadline = deadlineLabel(it, isTeacher = isTeacher)
                Text(
                    text = deadline.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = deadline.color,
                    maxLines = 1,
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

/**
 * Deadline reading — mirrors iOS's `ClassworkRow.deadline(_:)`/`neutralDeadline(_:)`: a student
 * gets an urgency-tinted relative label (overdue red, today/tomorrow amber, a few days out
 * neutral, then an absolute date once far enough away). A teacher always gets the neutral absolute
 * date — lateness is a per-student fact, never "Terlambat", never urgency-tinted for them.
 */
@Composable
private fun deadlineLabel(rawDueDate: String, isTeacher: Boolean): DeadlineLabel {
    val neutral = DeadlineLabel("Tenggat ${formatDate(rawDueDate)}", MaterialTheme.colorScheme.onSurfaceVariant)
    if (isTeacher) return neutral
    val due = parseLocalDate(rawDueDate) ?: return neutral
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), due)
    return when {
        days < 0 -> DeadlineLabel("Terlambat", Error)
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
