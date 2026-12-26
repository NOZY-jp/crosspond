package sh.zeron.android

import android.content.Intent
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import sh.zeron.android.core.SessionDropSlot
import sh.zeron.android.core.SessionDropTarget
import uniffi.zeron_core.WorkspaceSnapshot

/**
 * The real demo core on an emulator: positioned drops go through the shared
 * Rust core's `pinSessionAt` / `placeSession` (issue #7), landing at the first
 * and middle positions and surviving a workspace resync.
 */
@RunWith(AndroidJUnit4::class)
class PositionedPinTest {
    private fun waitWorkspace(
        model: sh.zeron.android.core.AppModel,
        what: String,
        predicate: (WorkspaceSnapshot) -> Boolean,
    ): WorkspaceSnapshot {
        val deadline = SystemClock.uptimeMillis() + 20_000
        while (SystemClock.uptimeMillis() < deadline) {
            val ws = model.workspace.value
            if (ws != null && predicate(ws)) return ws
            SystemClock.sleep(50)
        }
        throw AssertionError("timed out waiting for $what; workspace=${model.workspace.value}")
    }

    private fun pinnedIds(model: sh.zeron.android.core.AppModel): List<String> =
        model.workspace.value?.front?.pinned?.map { it.id }.orEmpty()

    private fun sectionIds(model: sh.zeron.android.core.AppModel, id: String): List<String> =
        model.workspace.value?.front?.sections?.firstOrNull { it.id == id }?.sessions?.map { it.id }.orEmpty()

    @Test
    fun positioned_pin_and_place_land_first_and_middle_then_survive_resync() {
        val app = ApplicationProvider.getApplicationContext<ZeronApplication>()
        val model = app.model
        if (!model.isDemo) model.signOut()
        val intent = Intent(app, MainActivity::class.java).apply { putExtra("demo", true) }
        ActivityScenario.launch<MainActivity>(intent).use {
            val initial = waitWorkspace(model, "demo pinned list") { it.front.pinned.size >= 2 }
            assertTrue("demo must be running", model.isDemo)
            val firstPin = initial.front.pinned.first().id
            val secondPin = initial.front.pinned[1].id
            val section = initial.front.sections.first { it.sessions.size >= 2 }
            val sectionMembers = section.sessions.map { it.id }

            // Two ordinary recent sessions to move with positioned drops.
            val recent = initial.front.recent.filter { it.id != firstPin && it.id != secondPin }
            val a = recent[0].id
            val b = recent[1].id
            val c = recent[2].id

            // pinSessionAt: first position in Pinned.
            model.applySessionDrop(
                a,
                SessionDropTarget.Recent,
                SessionDropSlot(SessionDropTarget.Pinned, after = null, before = firstPin),
            )
            waitWorkspace(model, "first pinned position") { ws ->
                ws.front.pinned.firstOrNull()?.id == a
            }

            // pinSessionAt: middle position (between a and the old first pin).
            model.applySessionDrop(
                b,
                SessionDropTarget.Recent,
                SessionDropSlot(SessionDropTarget.Pinned, after = a, before = firstPin),
            )
            val pinned = waitWorkspace(model, "middle pinned position") { ws ->
                val ids = ws.front.pinned.map { it.id }
                ids.size >= 3 && ids[0] == a && ids[1] == b && ids[2] == firstPin
            }
            assertEquals(
                listOf(a, b, firstPin),
                pinned.front.pinned.take(3).map { it.id },
            )

            // placeSession: first position in a user section.
            model.applySessionDrop(
                c,
                SessionDropTarget.Recent,
                SessionDropSlot(
                    SessionDropTarget.Section(section.id),
                    after = null,
                    before = sectionMembers.first(),
                ),
            )
            waitWorkspace(model, "first placed position") { ws ->
                val ids = ws.front.sections.first { it.id == section.id }.sessions.map { it.id }
                ids.firstOrNull() == c
            }

            // placeSession: middle position in the same section (between its two members).
            model.applySessionDrop(
                b,
                SessionDropTarget.Pinned,
                SessionDropSlot(
                    SessionDropTarget.Section(section.id),
                    after = sectionMembers.first(),
                    before = sectionMembers[1],
                ),
            )
            val placed = waitWorkspace(model, "middle placed position") { ws ->
                val ids = ws.front.sections.first { it.id == section.id }.sessions.map { it.id }
                ids.indexOf(b) == 2
            }
            assertEquals(
                listOf(c, sectionMembers.first(), b, sectionMembers[1]),
                placed.front.sections.first { it.id == section.id }.sessions.map { it.id },
            )
            assertFalse("a pinned session placed in a section leaves Pinned", b in pinnedIds(model))

            // The resynced workspace snapshot still names the same order.
            model.refreshWorkspace()
            assertEquals(listOf(a, firstPin), pinnedIds(model).filter { it == a || it == firstPin })
            assertTrue(a in pinnedIds(model))
            assertEquals(
                listOf(c, sectionMembers.first(), b, sectionMembers[1]),
                sectionIds(model, section.id),
            )
        }
    }
}
