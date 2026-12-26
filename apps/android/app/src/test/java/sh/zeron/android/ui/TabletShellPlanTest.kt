package sh.zeron.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabletShellPlanTest {
    private val vertical = FoldingHinge(350f, 0f, 370f, 800f, HingeAxis.Vertical, separating = true)
    private val horizontal = FoldingHinge(0f, 300f, 800f, 320f, HingeAxis.Horizontal, separating = true)

    private fun assertAvoids(plan: TabletShellPlan, hinge: FoldingHinge) {
        listOfNotNull(plan.sidebar, plan.main, plan.inspector).forEach { pane ->
            assertFalse("pane $pane straddles hinge $hinge", pane.intersects(hinge))
        }
    }

    @Test
    fun without_a_hinge_panes_keep_the_ordinary_row() {
        val plan = planTabletShell(1200f, 800f, null, sidebarShown = true, inspectorShown = true, sidebarWidth = 320f)
        assertEquals(PaneRect(0f, 0f, 320f, 800f), plan.sidebar)
        assertEquals(PaneRect(320f, 0f, 800f, 800f), plan.main)
        assertEquals(PaneRect(800f, 0f, 1200f, 800f), plan.inspector)
    }

    @Test
    fun a_vertical_hinge_puts_the_sidebar_left_and_session_right() {
        val plan = planTabletShell(720f, 800f, vertical, sidebarShown = true, inspectorShown = false, sidebarWidth = 320f)
        assertNotNull(plan.sidebar)
        assertNull(plan.inspector)
        assertTrue(plan.sidebar!!.right <= vertical.left)
        assertTrue(plan.main.left >= vertical.right)
        assertAvoids(plan, vertical)
    }

    @Test
    fun a_vertical_hinge_splits_the_session_and_inspector_when_the_sidebar_is_hidden() {
        val plan = planTabletShell(720f, 800f, vertical, sidebarShown = false, inspectorShown = true, sidebarWidth = 320f)
        assertNull(plan.sidebar)
        assertTrue(plan.main.right <= vertical.left)
        assertTrue(plan.inspector!!.left >= vertical.right)
        assertAvoids(plan, vertical)
    }

    @Test
    fun three_panes_avoid_a_vertical_hinge() {
        val centered = FoldingHinge(640f, 0f, 660f, 800f, HingeAxis.Vertical, separating = true)
        val plan = planTabletShell(1300f, 800f, centered, sidebarShown = true, inspectorShown = true, sidebarWidth = 380f)
        assertNotNull(plan.sidebar)
        assertNotNull(plan.inspector)
        assertTrue(plan.main.width >= 280f)
        assertTrue(plan.inspector!!.width >= 120f)
        assertAvoids(plan, centered)
    }

    @Test
    fun a_zero_width_hinge_still_splits_at_its_line() {
        val fold = FoldingHinge(360f, 0f, 360f, 800f, HingeAxis.Vertical, separating = false)
        val plan = planTabletShell(720f, 800f, fold, sidebarShown = false, inspectorShown = false, sidebarWidth = 320f)
        assertNull(plan.sidebar)
        assertNull(plan.inspector)
        assertEquals(360f, plan.main.right, 0.01f)
        assertAvoids(plan, fold)
    }

    @Test
    fun a_horizontal_hinge_keeps_panes_in_one_hinge_free_band() {
        val lower = planTabletShell(800f, 800f, horizontal, sidebarShown = true, inspectorShown = false, sidebarWidth = 320f)
        assertTrue(lower.sidebar!!.top >= horizontal.bottom)
        assertTrue(lower.main.top >= horizontal.bottom)
        assertAvoids(lower, horizontal)

        val lowHinge = FoldingHinge(0f, 600f, 800f, 620f, HingeAxis.Horizontal, separating = true)
        val upper = planTabletShell(800f, 800f, lowHinge, sidebarShown = true, inspectorShown = false, sidebarWidth = 320f)
        assertTrue(upper.sidebar!!.bottom <= lowHinge.top)
        assertTrue(upper.main.bottom <= lowHinge.top)
        assertAvoids(upper, lowHinge)
    }

    @Test
    fun a_single_session_avoids_the_hinge() {
        val plan = planTabletShell(720f, 800f, vertical, sidebarShown = false, inspectorShown = false, sidebarWidth = 320f)
        assertNull(plan.sidebar)
        assertNull(plan.inspector)
        assertAvoids(plan, vertical)
    }
}
