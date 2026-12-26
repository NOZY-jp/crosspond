package sh.zeron.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import sh.zeron.android.core.AppModel
import sh.zeron.android.design.ZIcon
import sh.zeron.android.design.ZIcons
import uniffi.zeron_core.SessionRow

/**
 * Pinned's edit mode (iOS's Pinned folder / desktop's drag): drag a row by
 * its handle to a chosen position. The drop names its surviving neighbours
 * and goes through the shared core's `movePin`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PinReorderSheet(model: AppModel, pinned: List<SessionRow>, onDismiss: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var rows by remember { mutableStateOf(pinned) }
    LaunchedEffect(pinned) { rows = pinned }

    val bounds = remember { HashMap<String, Rect>() }
    var rootTop by remember { mutableFloatStateOf(0f) }
    var dragRowId by remember { mutableStateOf<String?>(null) }
    var dragDy by remember { mutableFloatStateOf(0f) }
    var dropIndex by remember { mutableStateOf<Int?>(null) }
    val haptics = LocalHapticFeedback.current
    val lineColor = MaterialTheme.colorScheme.primary
    val others = rows.filter { it.id != dragRowId }
    val indicatorY = dropIndex?.let { index ->
        when {
            others.isEmpty() -> null
            index <= 0 -> bounds[others.first().id]?.top
            index < others.size -> {
                val prev = bounds[others[index - 1].id]
                val next = bounds[others[index].id]
                when {
                    prev != null && next != null -> (prev.bottom + next.top) / 2f
                    next != null -> next.top
                    else -> prev?.bottom
                }
            }
            else -> bounds[others.last().id]?.bottom
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Box(Modifier.fillMaxWidth().onGloballyPositioned { rootTop = it.boundsInWindow().top }) {
            Column(
                Modifier.fillMaxWidth().padding(bottom = 24.dp),
            ) {
                Text(
                    "Reorder pinned",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    modifier = Modifier.padding(start = 24.dp),
                )
                Text(
                    "Drag a row by its handle to choose its place. Pinned order is shared with desktop.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                ) {
                    rows.forEachIndexed { i, row ->
                        val dragging = dragRowId == row.id
                        val translationY = if (dragging) dragDy else 0f
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    this.translationY = translationY
                                    if (dragging) {
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        shadowElevation = 12.dp.toPx()
                                        shape = RoundedCornerShape(24.dp)
                                    }
                                }
                                .onGloballyPositioned { bounds[row.id] = it.boundsInWindow() }
                                .pointerInput(rows.map { it.id }) {
                                    var startPointerY = 0f
                                    var active = false
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { offset ->
                                            val b = bounds[row.id]
                                            if (b == null) return@detectDragGesturesAfterLongPress
                                            active = true
                                            startPointerY = b.top + offset.y
                                            dragRowId = row.id
                                            dragDy = 0f
                                            dropIndex = null
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        onDrag = { change, amount ->
                                            if (!active) return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            dragDy += amount.y
                                            val pointerY = startPointerY + dragDy
                                            val rest = rows.filter { it.id != row.id }
                                            var index = rest.size
                                            for (j in rest.indices) {
                                                val ob = bounds[rest[j].id] ?: continue
                                                if (pointerY < ob.center.y) {
                                                    index = j
                                                    break
                                                }
                                            }
                                            dropIndex = index
                                        },
                                        onDragEnd = {
                                            if (active) {
                                                val index = dropIndex
                                                val rest = rows.filter { it.id != row.id }
                                                if (index != null && rest.isNotEmpty()) {
                                                    val after = rest.getOrNull(index - 1)?.id
                                                    val before = rest.getOrNull(index)?.id
                                                    val moved = rows.toMutableList()
                                                    moved.removeAll { it.id == row.id }
                                                    moved.add(index.coerceIn(0, moved.size), row)
                                                    rows = moved
                                                    model.movePin(row.id, after, before)
                                                }
                                            }
                                            active = false
                                            dragRowId = null
                                            dragDy = 0f
                                            dropIndex = null
                                        },
                                        onDragCancel = {
                                            active = false
                                            dragRowId = null
                                            dragDy = 0f
                                            dropIndex = null
                                        },
                                    )
                                },
                        ) {
                            SegmentedListItem(
                                onClick = {},
                                shapes = segmentedShapes(i, rows.size),
                                colors = ListItemDefaults.segmentedColors(containerColor = cardColor()),
                                leadingContent = { HarnessTile(row) },
                                trailingContent = {
                                    ZIcon(ZIcons.Sort, "Drag to reorder", Modifier.padding(8.dp).size(22.dp))
                                },
                            ) {
                                Text(
                                    row.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
            val lineY = indicatorY?.minus(rootTop)
            if (dragRowId != null && lineY != null) {
                Canvas(Modifier.matchParentSize().zIndex(2f)) {
                    val inset = 24.dp.toPx()
                    drawLine(
                        color = lineColor,
                        start = Offset(inset, lineY),
                        end = Offset(size.width - inset, lineY),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}
