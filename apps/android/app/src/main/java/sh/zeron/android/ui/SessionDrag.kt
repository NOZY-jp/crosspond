package sh.zeron.android.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import sh.zeron.android.core.SessionDropSlot
import sh.zeron.android.core.SessionDropTarget
import sh.zeron.android.core.sessionDropSlotFor

/** A group whose rows can receive a dragged session (Pinned, a section, Chats). */
data class SessionDropGroup(
    val id: String,
    val target: SessionDropTarget,
    /** Every row of the group, in order, including rows folded by the pager. */
    val rows: List<String>,
)

data class SessionDropVisual(
    val groupId: String,
    val slot: SessionDropSlot,
    /** The visible row the slot sits on, or null for a group's header. */
    val anchorRowId: String?,
    val afterAnchor: Boolean,
)

data class SessionDragState(
    val rowId: String,
    val source: SessionDropTarget,
    val startWindow: Offset,
    val pointerWindow: Offset,
    /** False until the finger actually moves after the long press. */
    val active: Boolean,
    val drop: SessionDropVisual?,
)

/**
 * Pointer and geometry bookkeeping for long-press drag-and-drop across the
 * Home list. Rows and headers register their window bounds while composed;
 * the drag uses those bounds to name the slot's neighbours, which the core's
 * positioned-pin calls take directly.
 */
class SessionDragController {
    private val groups = HashMap<String, SessionDropGroup>()
    private val rowBounds = HashMap<String, Rect>()
    private val rowGroup = HashMap<String, String>()
    private val headerBounds = HashMap<String, Rect>()

    var drag by mutableStateOf<SessionDragState?>(null)
        private set

    fun bindGroup(group: SessionDropGroup) {
        groups[group.id] = group
    }

    fun unbindGroup(id: String) {
        groups.remove(id)
        headerBounds.remove(id)
    }

    fun registerRow(rowId: String, groupId: String, bounds: Rect) {
        rowBounds[rowId] = bounds
        rowGroup[rowId] = groupId
    }

    fun unregisterRow(rowId: String) {
        rowBounds.remove(rowId)
        rowGroup.remove(rowId)
    }

    fun registerHeader(groupId: String, bounds: Rect) {
        headerBounds[groupId] = bounds
    }

    fun unregisterHeader(groupId: String) {
        headerBounds.remove(groupId)
    }

    fun rowRect(rowId: String): Rect? = rowBounds[rowId]

    /** iOS parity: a session can start a drag only from a group that is a drop target. */
    fun canStartDrag(groupId: String): Boolean = groups.containsKey(groupId)

    fun begin(groupId: String, rowId: String, source: SessionDropTarget, startWindow: Offset): Boolean {
        if (!canStartDrag(groupId)) return false
        drag = SessionDragState(rowId, source, startWindow, startWindow, active = false, drop = null)
        return true
    }

    fun moveBy(dx: Float, dy: Float) {
        val state = drag ?: return
        val pointer = state.pointerWindow + Offset(dx, dy)
        val active = state.active || dx != 0f || dy != 0f
        val drop = if (active) computeDrop(state.rowId, state.source, pointer.y) else state.drop
        drag = state.copy(pointerWindow = pointer, active = active, drop = drop)
    }

    fun cancel() {
        drag = null
    }

    /** Window Y of the insertion line for [drop], or null when it cannot be drawn. */
    fun dropLineY(drop: SessionDropVisual?): Float? {
        drop ?: return null
        val anchor = drop.anchorRowId
        if (anchor == null) return headerBounds[drop.groupId]?.bottom
        val bounds = rowBounds[anchor] ?: return null
        return if (drop.afterAnchor) bounds.bottom else bounds.top
    }

    private fun computeDrop(draggedId: String, source: SessionDropTarget, pointerY: Float): SessionDropVisual? {
        // A header names the top of its group.
        headerBounds.forEach { (groupId, bounds) ->
            val group = groups[groupId] ?: return@forEach
            if (pointerY >= bounds.top && pointerY <= bounds.bottom) {
                val slot = sessionDropSlotFor(
                    group.target,
                    group.rows,
                    draggedId,
                    source,
                    anchorRowId = null,
                    afterAnchor = false,
                ) ?: return@forEach
                return SessionDropVisual(groupId, slot, anchorRowId = null, afterAnchor = false)
            }
        }
        // Otherwise the nearest target row names the slot.
        var bestGroup: SessionDropGroup? = null
        var bestRow: String? = null
        var bestDistance = Float.MAX_VALUE
        rowBounds.forEach { (rowId, bounds) ->
            val groupId = rowGroup[rowId] ?: return@forEach
            val group = groups[groupId] ?: return@forEach
            if (rowId !in group.rows) return@forEach
            val distance = when {
                pointerY < bounds.top -> bounds.top - pointerY
                pointerY > bounds.bottom -> pointerY - bounds.bottom
                else -> 0f
            }
            if (distance < bestDistance) {
                bestDistance = distance
                bestGroup = group
                bestRow = rowId
            }
        }
        val group = bestGroup ?: return null
        val anchor = bestRow ?: return null
        val bounds = rowBounds[anchor] ?: return null
        val after = pointerY >= bounds.center.y
        val slot = sessionDropSlotFor(group.target, group.rows, draggedId, source, anchor, after) ?: return null
        return SessionDropVisual(group.id, slot, anchor, after)
    }
}
