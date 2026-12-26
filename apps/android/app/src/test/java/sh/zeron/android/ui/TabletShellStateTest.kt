package sh.zeron.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TabletShellStateTest {
    @Test
    fun the_shell_state_round_trips_through_saveable_encoding() {
        val state = TabletShellState()
        state.newSession()
        state.select("chat-1")
        state.sidebar = false
        state.searching = true
        state.settings = Routes.SETTINGS
        state.toggleCompanions("chat-1", CompanionSection.Agents)
        state.push("chat-1", InspectorPage.SideChat("side 1"))
        state.push("chat-1", InspectorPage.Terminal("term-1", chat = "chat-1"))
        state.push("chat-1", InspectorPage.Subagent("chat-1", "doc-1", "Title: with spaces & 記号", running = true))

        val restored = TabletShellState.decode(state.encode())
        assertNotNull(restored)
        assertEquals("chat-1", restored!!.selected)
        assertEquals(false, restored.sidebar)
        assertEquals(true, restored.searching)
        assertEquals(Routes.SETTINGS, restored.settings)
        assertEquals(1, restored.draftToken)
        assertEquals("chat-1", restored.inspectorChat)
        assertEquals(state.inspector.toList(), restored.inspector.toList())
    }

    @Test
    fun malformed_saved_state_is_ignored() {
        assertNull(TabletShellState.decode(""))
        assertNull(TabletShellState.decode("v1\n-\n1\n0\n-\n0"))
        assertNull(TabletShellState.decode("v1\n-\n1\n0\n-\n0\n-\np zzz\n"))
    }
}
