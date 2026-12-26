package sh.zeron.android.core

import uniffi.zeron_core.SessionRow

/**
 * Where a dragged session lands. Pinned and the user's sections keep a placed
 * order (shared with desktop); Chats is the recent list, ordered by activity,
 * so only membership moves there. The Android half of iOS
 * `SessionDropTarget` in `SessionListController.swift`.
 */
sealed interface SessionDropTarget {
    data object Pinned : SessionDropTarget
    data class Section(val id: String) : SessionDropTarget
    data object Recent : SessionDropTarget
}

/** A drop between two neighbours (either may be null at the ends). */
data class SessionDropSlot(
    val target: SessionDropTarget,
    val after: String?,
    val before: String?,
)

/** The shared-core call a drop makes. */
sealed interface SessionDropAction {
    /** `pinSessionAt`: pin between neighbours in Pinned. */
    data class PinAt(val after: String?, val before: String?) : SessionDropAction

    /** `movePin`: reorder a pin between neighbours. */
    data class MovePin(val after: String?, val before: String?) : SessionDropAction

    /** `placeSession`: place a session in a section (or `null`: back to Chats). */
    data class Place(val sectionId: String?, val after: String?, val before: String?) : SessionDropAction

    /** `unpinSession`: take a pin out of Pinned and back to Chats. */
    data object Unpin : SessionDropAction

    /** No change: a drag within Chats, which is ordered by activity. */
    data object None : SessionDropAction
}

/** Where the row lives now, matching iOS's `currentTarget`. */
fun sourceTargetFor(row: SessionRow): SessionDropTarget = when {
    row.pinned -> SessionDropTarget.Pinned
    row.sectionId != null -> SessionDropTarget.Section(row.sectionId!!)
    else -> SessionDropTarget.Recent
}

/**
 * Neighbours for inserting `draggedId` into `rows` at `anchorRowId` (before
 * it, or after it when [afterAnchor]; null anchor means the top of the list).
 * The dragged row is removed from the list first, as the core does, so a
 * same-list reorder gets the survivors on either side of the slot. Null when
 * the anchor is the dragged row itself or is not in the list.
 */
fun sessionInsertionNeighbours(
    rows: List<String>,
    draggedId: String,
    anchorRowId: String?,
    afterAnchor: Boolean,
): Pair<String?, String?>? {
    val others = rows.filter { it != draggedId }
    if (others.isEmpty()) return null to null
    if (anchorRowId == null) return null to others.first()
    if (anchorRowId == draggedId) return null
    val at = others.indexOf(anchorRowId)
    if (at < 0) return null
    val index = if (afterAnchor) at + 1 else at
    return others.getOrNull(index - 1) to others.getOrNull(index)
}

/**
 * The slot a drop at `anchorRowId` in `targetRows` means, or null when a drop
 * is refused (dragging within Chats, which activity orders itself).
 */
fun sessionDropSlotFor(
    target: SessionDropTarget,
    targetRows: List<String>,
    draggedId: String,
    source: SessionDropTarget?,
    anchorRowId: String?,
    afterAnchor: Boolean,
): SessionDropSlot? {
    if (target == SessionDropTarget.Recent && source == SessionDropTarget.Recent) return null
    val (after, before) = sessionInsertionNeighbours(targetRows, draggedId, anchorRowId, afterAnchor)
        ?: return null
    return SessionDropSlot(target, after, before)
}

/** Which shared Rust core positioned-pin call a drop makes, if any. */
fun sessionDropAction(
    source: SessionDropTarget?,
    slot: SessionDropSlot?,
): SessionDropAction {
    val slot = slot ?: return SessionDropAction.None
    return when (val target = slot.target) {
        SessionDropTarget.Pinned -> {
            if (source == SessionDropTarget.Pinned) {
                SessionDropAction.MovePin(slot.after, slot.before)
            } else {
                SessionDropAction.PinAt(slot.after, slot.before)
            }
        }
        is SessionDropTarget.Section -> SessionDropAction.Place(target.id, slot.after, slot.before)
        SessionDropTarget.Recent -> when (source) {
            SessionDropTarget.Pinned -> SessionDropAction.Unpin
            is SessionDropTarget.Section -> SessionDropAction.Place(null, null, null)
            else -> SessionDropAction.None
        }
    }
}
