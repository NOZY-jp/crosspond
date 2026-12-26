package sh.zeron.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionPlacementTest {
    private val pinned = listOf("chat-a", "chat-b", "chat-c")

    @Test
    fun pinning_from_outside_places_at_first_middle_and_end() {
        // First position: before the first pin.
        val first = sessionDropSlotFor(
            target = SessionDropTarget.Pinned,
            targetRows = pinned,
            draggedId = "chat-x",
            source = SessionDropTarget.Recent,
            anchorRowId = "chat-a",
            afterAnchor = false,
        )!!
        assertEquals("first", SessionDropSlot(SessionDropTarget.Pinned, null, "chat-a"), first)
        assertEquals(
            SessionDropAction.PinAt(null, "chat-a"),
            sessionDropAction(SessionDropTarget.Recent, first),
        )

        // Middle position: between chat-a and chat-b.
        val middle = sessionDropSlotFor(
            target = SessionDropTarget.Pinned,
            targetRows = pinned,
            draggedId = "chat-x",
            source = SessionDropTarget.Section("section-mobile"),
            anchorRowId = "chat-b",
            afterAnchor = false,
        )!!
        assertEquals("middle", SessionDropSlot(SessionDropTarget.Pinned, "chat-a", "chat-b"), middle)
        assertEquals(
            SessionDropAction.PinAt("chat-a", "chat-b"),
            sessionDropAction(SessionDropTarget.Section("section-mobile"), middle),
        )

        // End position: after the last pin.
        val end = sessionDropSlotFor(
            target = SessionDropTarget.Pinned,
            targetRows = pinned,
            draggedId = "chat-x",
            source = SessionDropTarget.Recent,
            anchorRowId = "chat-c",
            afterAnchor = true,
        )!!
        assertEquals("end", SessionDropSlot(SessionDropTarget.Pinned, "chat-c", null), end)
        assertEquals(
            SessionDropAction.PinAt("chat-c", null),
            sessionDropAction(SessionDropTarget.Recent, end),
        )
    }

    @Test
    fun reordering_within_pinned_uses_move_pin_with_merged_neighbours() {
        // Move chat-c to the top: survivors are chat-a, chat-b.
        val top = sessionDropSlotFor(
            target = SessionDropTarget.Pinned,
            targetRows = pinned,
            draggedId = "chat-c",
            source = SessionDropTarget.Pinned,
            anchorRowId = "chat-a",
            afterAnchor = false,
        )!!
        assertEquals(SessionDropSlot(SessionDropTarget.Pinned, null, "chat-a"), top)
        assertEquals(
            SessionDropAction.MovePin(null, "chat-a"),
            sessionDropAction(SessionDropTarget.Pinned, top),
        )

        // Move chat-a into the middle, after chat-b: survivors are chat-b, chat-c.
        val middle = sessionDropSlotFor(
            target = SessionDropTarget.Pinned,
            targetRows = pinned,
            draggedId = "chat-a",
            source = SessionDropTarget.Pinned,
            anchorRowId = "chat-b",
            afterAnchor = true,
        )!!
        assertEquals(SessionDropSlot(SessionDropTarget.Pinned, "chat-b", "chat-c"), middle)
        assertEquals(
            SessionDropAction.MovePin("chat-b", "chat-c"),
            sessionDropAction(SessionDropTarget.Pinned, middle),
        )
    }

    @Test
    fun placing_in_a_section_uses_place_session_at_first_middle_and_end() {
        val section = SessionDropTarget.Section("section-p0")
        val rows = listOf("chat-tabs", "chat-errored")

        val first = sessionDropSlotFor(section, rows, "chat-home", null, "chat-tabs", false)!!
        assertEquals(SessionDropSlot(section, null, "chat-tabs"), first)
        assertEquals(
            SessionDropAction.Place("section-p0", null, "chat-tabs"),
            sessionDropAction(null, first),
        )

        val afterFirst = sessionDropSlotFor(section, rows, "chat-home", null, "chat-tabs", true)!!
        assertEquals(SessionDropSlot(section, "chat-tabs", "chat-errored"), afterFirst)
        assertEquals(
            SessionDropAction.Place("section-p0", "chat-tabs", "chat-errored"),
            sessionDropAction(null, afterFirst),
        )

        val end = sessionDropSlotFor(section, rows, "chat-home", null, "chat-errored", true)!!
        assertEquals(SessionDropSlot(section, "chat-errored", null), end)
        assertEquals(
            SessionDropAction.Place("section-p0", "chat-errored", null),
            sessionDropAction(null, end),
        )
    }

    @Test
    fun dropping_on_chats_only_changes_membership() {
        val recentSlot = SessionDropSlot(SessionDropTarget.Recent, null, "chat-home")
        assertEquals(
            SessionDropAction.Unpin,
            sessionDropAction(SessionDropTarget.Pinned, recentSlot),
        )
        assertEquals(
            SessionDropAction.Place(null, null, null),
            sessionDropAction(SessionDropTarget.Section("section-p0"), recentSlot),
        )
        assertEquals(
            SessionDropAction.None,
            sessionDropAction(SessionDropTarget.Recent, recentSlot),
        )
        // Chats orders itself: a drag within it has no slot.
        assertNull(
            sessionDropSlotFor(
                SessionDropTarget.Recent,
                listOf("chat-home", "chat-veil"),
                "chat-home",
                SessionDropTarget.Recent,
                "chat-veil",
                true,
            ),
        )
    }

    @Test
    fun dropping_on_the_headers_places_at_the_top_and_a_self_anchor_is_no_slot() {
        val slot = sessionDropSlotFor(
            SessionDropTarget.Section("section-p0"),
            listOf("chat-tabs", "chat-errored"),
            "chat-home",
            null,
            anchorRowId = null,
            afterAnchor = false,
        )!!
        assertEquals(SessionDropSlot(SessionDropTarget.Section("section-p0"), null, "chat-tabs"), slot)

        assertNull(
            sessionDropSlotFor(
                SessionDropTarget.Pinned,
                pinned,
                "chat-a",
                SessionDropTarget.Pinned,
                "chat-a",
                true,
            ),
        )
    }
}
