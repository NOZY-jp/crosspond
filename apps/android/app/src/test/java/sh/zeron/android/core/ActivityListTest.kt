package sh.zeron.android.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zeron_core.ChatIndicator
import uniffi.zeron_core.SendState
import uniffi.zeron_core.SessionRow

class ActivityListTest {
    private fun row(
        id: String,
        indicator: ChatIndicator = ChatIndicator.IDLE,
        last: Long = 0,
        sleepUntil: Long? = null,
        wokeAt: Long? = null,
        pinned: Boolean = false,
        unseen: Boolean = false,
        sendState: SendState? = null,
    ) = SessionRow(
        id = id, revision = 0u, title = id, hasTitle = true, preview = null, project = null,
        deviceId = "mac", deviceName = null, deviceOnline = true, isCloud = false,
        harness = "claude-code", harnessLabel = null, model = null, modelLabel = null, reasoning = null,
        branch = null, cwd = null, indicator = indicator, hostIndicator = indicator,
        workingSinceMs = null, lastActivityMs = last, timeLabel = "", createdAtMs = 0,
        unseen = unseen, unreadCount = 0u, runningSubagents = 0u, workingSideChats = 0u,
        archived = false, pinned = pinned, sectionId = null, pullRequest = null, sendState = sendState,
        parentChatId = null, delegated = false, waitingOn = emptyList(), waitingSinceMs = null,
        childAsks = false, roomGen = 2u, sleepUntilMs = sleepUntil, wokeAtMs = wokeAt, waitsOnProcess = false,
        botId = null, isPlainSession = true, isBotConversation = false, isBotUserChat = false,
        isBotChildThread = false, empty = false,
    )

    @Test
    fun shelves_order_and_decorations_match_ios() {
        val now = 10_000_000L
        val rows = listOf(
            row("old", last = 1_000_000),
            row("new", last = 5_000_000),
            row("woke", last = 500_000, wokeAt = 9_000_000),
            row("running", ChatIndicator.WORKING, last = 9_500_000),
            row("waiting", ChatIndicator.WAITING, last = 9_400_000),
            row("later", sleepUntil = 50_000_000),
            row("soon", ChatIndicator.COMPLETED, sleepUntil = 12_000_000),
        )
        val page = ActivityList.page(rows, workingShelf = true, nowMs = now)
        // Woke came back last: it stands at the top, with the alarm.
        assertEquals(listOf("woke", "new", "old"), page.list.map { it.row.id })
        assertTrue(page.list.first().decoration.woke)
        // Under way, waiting too, fold into Working.
        assertEquals(listOf("running", "waiting"), page.working.map { it.row.id })
        // Asleep by how soon it wakes; its corner says when.
        assertEquals(listOf("soon", "later"), page.asleep.map { it.row.id })
        assertEquals(listOf("34m", "12h"), page.asleep.map { it.decoration.wakeLabel })
    }

    @Test
    fun working_shelf_off_keeps_work_in_the_list() {
        val rows = listOf(row("a", ChatIndicator.WORKING, last = 2), row("b", last = 1))
        val page = ActivityList.page(rows, workingShelf = false, nowMs = 0)
        assertEquals(listOf("a", "b"), page.list.map { it.row.id })
        assertTrue(page.working.isEmpty())
    }

    @Test
    fun woke_yields_to_asking_and_work() {
        val at = 10_000L
        assertFalse(ActivityList.decorate(row("a", ChatIndicator.AWAITING_INPUT, wokeAt = at), at).woke)
        assertFalse(ActivityList.decorate(row("b", ChatIndicator.WORKING, wokeAt = at), at).woke)
        assertTrue(ActivityList.decorate(row("c", ChatIndicator.COMPLETED, wokeAt = at), at).woke)
        assertFalse(ActivityList.decorate(row("d"), at).woke)
        assertTrue(ActivityList.decorate(row("e", ChatIndicator.IDLE, wokeAt = at), at).woke)
    }

    @Test
    fun wakes_in_countdown_uses_ceil_and_never_says_zero() {
        val now = 0L
        assertEquals("1m", ActivityList.wakesIn(10, now))
        assertEquals("45m", ActivityList.wakesIn(45 * 60_000L, now))
        assertEquals("3h", ActivityList.wakesIn(3 * 3_600_000L - 60_000L, now))
        assertEquals("2d", ActivityList.wakesIn(2 * 86_400_000L, now))
    }

    @Test
    fun duplicates_list_once() {
        val page = ActivityList.page(listOf(row("a"), row("a")), workingShelf = true, nowMs = 0)
        assertEquals(listOf("a"), page.list.map { it.row.id })
    }

    @Test
    fun auto_archive_leaves_what_needs_you_alone() {
        assertTrue(ActivityList.archivesWhenIdle(row("idle"), open = false))
        assertTrue(ActivityList.archivesWhenIdle(row("done", ChatIndicator.COMPLETED), open = false))
        assertFalse(ActivityList.archivesWhenIdle(row("open"), open = true))
        assertFalse(ActivityList.archivesWhenIdle(row("pinned", pinned = true), open = false))
        assertFalse(ActivityList.archivesWhenIdle(row("asleep", sleepUntil = 100), open = false))
        assertFalse(ActivityList.archivesWhenIdle(row("woke", wokeAt = 100), open = false))
        assertFalse(ActivityList.archivesWhenIdle(row("failed-send", sendState = SendState.FAILED), open = false))
        for (indicator in listOf(ChatIndicator.WORKING, ChatIndicator.WAITING, ChatIndicator.AWAITING_INPUT, ChatIndicator.ERRORED)) {
            assertFalse(ActivityList.archivesWhenIdle(row("busy", indicator), open = false))
        }
    }

    @Test
    fun archive_choices_and_labels_match_ios() {
        assertEquals(
            listOf("Never", "After 1 Day", "After 3 Days", "After 7 Days", "After 14 Days", "After 30 Days"),
            ActivityList.archiveAfterChoices.map(ActivityList::archiveAfterLabel),
        )
    }
}
