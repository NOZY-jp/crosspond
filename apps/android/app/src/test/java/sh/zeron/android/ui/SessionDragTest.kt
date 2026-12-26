package sh.zeron.android.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sh.zeron.android.core.SessionDropSlot
import sh.zeron.android.core.SessionDropTarget

class SessionDragTest {
    @Test
    fun a_group_without_a_drop_target_cannot_start_a_drag() {
        val controller = SessionDragController()
        // Activity shelves and project groups have no drop target (iOS dropTarget is nil).
        assertFalse(controller.canStartDrag("activity.list"))
        assertFalse(
            controller.begin(
                "activity.list",
                "chat-visuals",
                SessionDropTarget.Recent,
                Offset(600f, 1450f),
            ),
        )
        assertNull(controller.drag)

        controller.bindGroup(
            SessionDropGroup("pinned", SessionDropTarget.Pinned, listOf("chat-veil", "chat-picker")),
        )
        assertTrue(controller.canStartDrag("pinned"))
        assertTrue(
            controller.begin(
                "pinned",
                "chat-veil",
                SessionDropTarget.Pinned,
                Offset(533f, 927f),
            ),
        )
        assertNotNull(controller.drag)
    }

    @Test
    fun a_header_drop_places_at_the_top_and_keeps_the_header_anchor() {
        val controller = SessionDragController()
        val pinnedId = "pinned"
        controller.bindGroup(
            SessionDropGroup(pinnedId, SessionDropTarget.Pinned, listOf("chat-veil", "chat-picker")),
        )
        controller.registerHeader(pinnedId, Rect(0f, 100f, 1000f, 150f))
        assertTrue(
            controller.begin(pinnedId, "chat-x", SessionDropTarget.Recent, Offset(500f, 120f)),
        )
        controller.moveBy(1f, 0f)
        val drop = controller.drag?.drop
        assertNotNull(drop)
        assertEquals(pinnedId, drop?.groupId)
        assertNull(drop?.anchorRowId)
        assertEquals(
            SessionDropSlot(SessionDropTarget.Pinned, after = null, before = "chat-veil"),
            drop?.slot,
        )
        assertEquals(150f, controller.dropLineY(drop))
    }
}
