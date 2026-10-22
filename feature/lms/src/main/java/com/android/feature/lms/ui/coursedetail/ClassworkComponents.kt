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
import kotlinx.coroutines.launch

private fun MaterialType.rowIcon(): ImageVector = when (this) {
    MaterialType.TEXT -> Icons.AutoMirrored.Filled.Article
    MaterialType.PDF -> Icons.Filled.PictureAsPdf
    MaterialType.AUDIO -> Icons.Filled.MusicNote
    MaterialType.VIDEO -> Icons.Filled.PlayCircle
    MaterialType.MEET_LINK -> Icons.Filled.VideoCall
}

/**
 * One Pembelajaran section: a collapsible "<topic>, x/n selesai" header over every item's row,
 * dividers between rows, all inside ONE solid card — iOS's `ClassworkSectionView`. The header used
 * to sit outside the card, transparent over the screen's (non-white) body background, so a topic
 * with several items visually read as two mismatched pieces; header and items now share a single
 * [LmsCard] so the whole topic is one uniform card in both themes. Collapse state is
 * local/ephemeral (resets on tab switch), matching iOS.
 *
 * [isTeacher] suppresses the student-relative completion dot and deadline urgency (iOS:
 * `ClassworkRow.isTeacher`). [canReorder] additionally enables long-press drag reordering within
 * the section — teacher-only, gated by the same course-teacher check iOS uses
 * (`CourseDetailView.canManageCourse`). [sectionDragHandle], when supplied, renders a drag handle
 * in the header itself so the whole topic can be reordered — see [ClassworkSectionList].
 * [onMoveItemUp]/[onMoveItemDown], when supplied, let an item dragged past this section's
 * top/bottom edge hand itself off to the neighboring topic — see [ClassworkSectionList].
 * [onRequestMove], when supplied, renders the explicit "pindah ke topik lain" action on every row.
 */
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

private val SettleAnimationSpec = tween<Float>(220)
private val DragLiftAnimationSpec = tween<Float>(120)

/**
 * Long-press drag-to-reorder for a plain (non-lazy) `Column` of [items] — shared by
 * classwork-row reordering within one topic ([ReorderableClassworkRows]) and by topic reordering
 * across the whole Pembelajaran list ([ClassworkSectionList]), so both get the identical
 * lift/haptics/reflow feel instead of two subtly different implementations. Not a `LazyColumn`
 * because there's no built-in `Modifier.animateItem()` to reflow a handful of items on a plain
 * `Column` — this hand-rolls the equivalent.
 *
 * A dragged item's handle tracks the accumulated vertical drag 1:1 (no animation — a dragged item
 * must feel directly attached to the finger); crossing half of a neighboring item's measured
 * height swaps the two in the working order and rebases the live offset so the dragged item
 * doesn't jump. A short haptic tick fires on drag start and on every swap, mirroring the tactile
 * feedback of native drag-reorder lists (e.g. iOS's UICollectionView reordering).
 *
 * Every OTHER item that gets displaced by that swap would otherwise just teleport to its new slot
 * the instant Compose relayouts the `Column` — so each item runs a small FLIP animation (First,
 * Last, Invert, Play): when [onGloballyPositioned] reports its position jumped without it being
 * the dragged item, it counter-offsets by exactly that jump and animates the counter-offset back
 * to zero, turning the teleport into a slide. The just-released item gets the same treatment on
 * `onDragEnd` — it settles from wherever the finger left it down to its slot instead of snapping.
 *
 * [itemContent] renders one item and is handed [DragScope] carrying: whether this item is
 * currently the one being dragged (drive a lift/elevation effect from it), the modifier that must
 * be applied to the item's root (drag offset + FLIP reflow — required), and the modifier that
 * must be applied to whatever the drag handle is (the actual long-press-drag detector).
 *
 * [onReorder] fires once per completed drag with the final order — the caller persists it and
 * reverts the working order on failure (optimistic, like iOS).
 *
 * [onDragPastTopEdge]/[onDragPastBottomEdge], when supplied, turn the first/last item's top/bottom
 * edge into a hand-off point instead of a dead stop: dragging past it invokes the callback with
 * that item and immediately ends this drag session (the item is expected to reappear, if at all,
 * in a DIFFERENT `DragReorderColumn` that the caller re-seeds via its own `items` — see
 * [ClassworkSectionList]'s cross-topic item move). Left `null` (the default) this edge is just a
 * dead stop, matching the original within-one-list-only behavior.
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
    var order by remember(items.map(keySelector)) { mutableStateOf(items) }
    LaunchedEffect(items) {
        // Re-seed only when the item *set* changes (refresh/add/remove) — an in-flight drag or a
        // just-applied reorder must not be stomped by this recomposition.
        if (items.map(keySelector).toSet() != order.map(keySelector).toSet()) order = items
    }

    val itemHeights = remember { mutableStateMapOf<Any, Int>() }
    var draggedKey by remember { mutableStateOf<Any?>(null) }
    val liveDragOffset = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    Column(modifier = modifier) {
        order.forEachIndexed { index, item ->
            val itemKey = keySelector(item)
            val isDragged = itemKey == draggedKey
            // Keyed by the item's own key, not loop position — a plain Column/forEachIndexed
            // otherwise rebinds each slot by index on every reorder, so the dragged item's slot
            // would suddenly hold a DIFFERENT item mid-swap. Since pointerInput below is keyed on
            // itemKey, that rebind would look like "the key changed" and cancel the in-progress
            // drag gesture coroutine right after the first swap. Keying the whole item by its key
            // keeps its composition (and the running gesture-detector) alive across the reorder,
            // only repositioned.
            key(itemKey) {
                val settleOffset = remember { Animatable(0f) }
                var lastPositionY by remember { mutableFloatStateOf(Float.NaN) }
                // Guards a past-edge hand-off from firing more than once: the callback ends this
                // drag session by clearing draggedKey, but the gesture's own coroutine only dies
                // once recomposition drops this item from `order` (via the caller re-seeding
                // `items`) — a stray onDrag tick can still land in the gap before that happens.
                var edgeHandled by remember { mutableStateOf(false) }

                val rootModifier = Modifier
                    .onGloballyPositioned { coords ->
                        itemHeights[itemKey] = coords.size.height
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
                    }

                val dragHandleModifier = Modifier.pointerInput(itemKey) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggedKey = itemKey
                            liveDragOffset.floatValue = 0f
                            edgeHandled = false
                        },
                        onDragEnd = {
                            // Already handed off to another section via onDragPastTopEdge/
                            // BottomEdge — that path fires its own commit; this one must NOT also
                            // call onReorder(order), which still holds this item and would
                            // re-persist the stale pre-move order for this section.
                            if (edgeHandled) return@detectDragGesturesAfterLongPress
                            val released = liveDragOffset.floatValue
                            draggedKey = null
                            onReorder(order)
                            scope.launch {
                                settleOffset.snapTo(released)
                                settleOffset.animateTo(0f, SettleAnimationSpec)
                            }
                        },
                        onDragCancel = {
                            if (edgeHandled) return@detectDragGesturesAfterLongPress
                            val released = liveDragOffset.floatValue
                            draggedKey = null
                            scope.launch {
                                settleOffset.snapTo(released)
                                settleOffset.animateTo(0f, SettleAnimationSpec)
                            }
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            if (edgeHandled) return@detectDragGesturesAfterLongPress
                            liveDragOffset.floatValue += dragAmount.y
                            val currentIndex = order.indexOfFirst { keySelector(it) == itemKey }
                            val ownHeight = itemHeights[itemKey] ?: return@detectDragGesturesAfterLongPress
                            if (liveDragOffset.floatValue > ownHeight / 2f) {
                                if (currentIndex < order.lastIndex) {
                                    val nextKey = keySelector(order[currentIndex + 1])
                                    val nextHeight = itemHeights[nextKey] ?: ownHeight
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    order = order.toMutableList().also { it.add(currentIndex + 1, it.removeAt(currentIndex)) }
                                    liveDragOffset.floatValue -= nextHeight
                                } else if (onDragPastBottomEdge != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    edgeHandled = true
                                    draggedKey = null
                                    onDragPastBottomEdge(item)
                                }
                            } else if (liveDragOffset.floatValue < -ownHeight / 2f) {
                                if (currentIndex > 0) {
                                    val prevKey = keySelector(order[currentIndex - 1])
                                    val prevHeight = itemHeights[prevKey] ?: ownHeight
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    order = order.toMutableList().also { it.add(currentIndex - 1, it.removeAt(currentIndex)) }
                                    liveDragOffset.floatValue += prevHeight
                                } else if (onDragPastTopEdge != null) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    edgeHandled = true
                                    draggedKey = null
                                    onDragPastTopEdge(item)
                                }
                            }
                        },
                    )
                }

                itemContent(item, index, DragScope(isDragged, rootModifier, dragHandleModifier))
            }
        }
    }
}

/** Per-item state/modifiers handed to a [DragReorderColumn] item — see that composable for details. */
internal class DragScope(
    val isDragged: Boolean,
    val rootModifier: Modifier,
    val dragHandleModifier: Modifier,
)

/**
 * Drag-to-reorder within one section, on top of [DragReorderColumn]: adds the lifted-card look
 * (rounded surface + shadow) to whichever row is being dragged, and a bigger 44dp touch target
 * around the small drag glyph — the glyph alone is well under Android's recommended minimum
 * touch-target size. [onMoveItemUp]/[onMoveItemDown] wire this section's top/bottom edge hand-off
 * to whatever the caller decides "the neighboring topic" means — see [ClassworkSectionList].
 */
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
 * The full Pembelajaran section list: the ungrouped "Tanpa topik" bucket (if any) pinned first and
 * never draggable — it isn't a real topic, so there is nothing for the backend to reorder — then
 * every real topic. When [canReorderSections] (teacher/owner only, same gate as [canReorderItems]),
 * topics themselves become long-press drag-to-reorder, using the exact same lift/haptics/reflow as
 * reordering items within a topic.
 *
 * Items can ALSO move between topics: dragging the first/last item of a section past its top/bottom
 * edge hands it off to the adjacent section (previous/next in display order — [neighborsOf]) via
 * [moveItem], which delegates to [onMoveItemToSection] — a single callback carrying both the source
 * (item removed) and destination (item appended, retagged with the destination's topicId) so the
 * ViewModel can persist the whole move as ONE atomic state update and ONE PATCH request. This used
 * to fire two independent [onReorderItems] calls (one per section) — each with its own optimistic
 * state and its own revert-on-error snapshot, so an error on the "remove from source" call reverted
 * the move even after the "add to destination" call had already succeeded, and a source topic left
 * with zero items sent an empty entries list that some backends reject outright. Only adjacent-topic
 * hand-off is supported (not an arbitrary jump across N topics) — matches the natural gesture of
 * dragging an item to the edge of its card into the card touching it.
 *
 * The drag hand-off above turned out to rarely fire correctly on-device (each topic's drag gesture
 * is a separate, isolated `pointerInput`, so Compose has no way to hand a live drag off into a
 * neighboring topic's card), so [onRequestMoveToTopic] offers the same "move to another topic" outcome
 * as an explicit, reliable per-row action instead — see the row's move button in [ClassworkRow].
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
    onReorderItems: (ClassworkSection, List<ClassworkItem>) -> Unit = { _, _ -> },
    onReorderSections: (List<ClassworkSection>) -> Unit = {},
    onMoveItemToSection: (ClassworkItem, ClassworkSection, ClassworkSection, Boolean) -> Unit = { _, _, _, _ -> },
    onRequestMoveToTopic: (ClassworkItem, ClassworkSection) -> Unit = { _, _ -> },
) {
    val untopiced = sections.firstOrNull { it.id == "untopiced" }
    val topicSections = sections.filter { it.id != "untopiced" }
    // Display order used only to find a section's neighbors for cross-topic item hand-off — a
    // snapshot of the CURRENT prop order, not whatever the topic-drag below is mid-reordering to
    // (the two gestures are never in flight at once on a single-touch screen, so this is exact).
    val orderedSections = listOfNotNull(untopiced) + topicSections

    fun neighborsOf(section: ClassworkSection): Pair<ClassworkSection?, ClassworkSection?> {
        val at = orderedSections.indexOfFirst { it.id == section.id }
        return orderedSections.getOrNull(at - 1) to orderedSections.getOrNull(at + 1)
    }

    fun moveItem(item: ClassworkItem, from: ClassworkSection, to: ClassworkSection, toFront: Boolean) {
        onMoveItemToSection(item, from, to, toFront)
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
                onReorder = { newOrder -> onReorderItems(section, newOrder) },
                onMoveItemDown = next?.let { n -> { item: ClassworkItem -> moveItem(item, section, n, toFront = true) } },
                onRequestMove = { item -> onRequestMoveToTopic(item, section) },
            )
            if (topicSections.isNotEmpty()) Spacer(Modifier.height(16.dp))
        }

        if (canReorderSections && topicSections.size > 1) {
            DragReorderColumn(
                items = topicSections,
                keySelector = { it.id },
                onReorder = onReorderSections,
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
                        onReorder = { newOrder -> onReorderItems(section, newOrder) },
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
                        onMoveItemUp = prev?.let { p -> { item: ClassworkItem -> moveItem(item, section, p, toFront = false) } },
                        onMoveItemDown = next?.let { n -> { item: ClassworkItem -> moveItem(item, section, n, toFront = true) } },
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
                    onMoveItemUp = prev?.let { p -> { item: ClassworkItem -> moveItem(item, section, p, toFront = false) } },
                    onMoveItemDown = next?.let { n -> { item: ClassworkItem -> moveItem(item, section, n, toFront = true) } },
                    onReorder = { newOrder -> onReorderItems(section, newOrder) },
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

/**
 * One classwork row: completion dot (students only), type icon, numbered title with the deadline
 * (assignments only) on its own line underneath — a trailing deadline squeezed onto the title's
 * row left too little width for the title itself, especially on narrower screens or longer topic
 * titles. Teachers never see the completion dot or urgency-tinted deadline (lateness is a
 * per-student fact, not a property of the assignment), and get a drag handle instead when
 * [dragHandle] is supplied. [onMoveClick], when supplied, renders a "pindah ke topik lain" button —
 * the reliable, explicit alternative to the drag-past-edge hand-off (see [ClassworkSectionList]).
 */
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
            // A returned tugas the teacher reopened is not overdue; anything else keeps the plain rule.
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

/**
 * Deadline reading — mirrors iOS's `ClassworkRow.deadline(_:)`/`neutralDeadline(_:)`: a student
 * gets an urgency-tinted relative label (overdue red, today/tomorrow amber, a few days out
 * neutral, then an absolute date once far enough away). A teacher always gets the neutral absolute
 * date — lateness is a per-student fact, never "Terlambat", never urgency-tinted for them. A past
 * deadline reads "Terlambat" only when [isOverdue] agrees, which a reopened returned tugas does not.
 */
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
