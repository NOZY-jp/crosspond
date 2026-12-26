package sh.zeron.android.core

import uniffi.zeron_core.ChatIndicator
import uniffi.zeron_core.SendState
import uniffi.zeron_core.SessionRow

/**
 * Home Activity: the sessions list as one list of the chats that need you,
 * the one that came back last at the top, with Working, Asleep and Archived
 * shelves folded at its foot.
 *
 * The Android counterpart of iOS `ActivityList.swift` and the desktop
 * sidebar's `activity.luau`. What a chat is doing and its sleep are the
 * engine's (synced: a row's indicator, last activity, `sleepUntilMs`,
 * `wokeAtMs`); the view and its settings are this phone's.
 */
object ActivityList {
    /** Section ids used by the Sessions page while Activity is on. */
    object Section {
        const val LIST = "activity.list"
        const val WORKING = "activity.working"
        const val ASLEEP = "activity.asleep"
        const val ARCHIVED = "activity.archived"
        val shelves = setOf(WORKING, ASLEEP, ARCHIVED)
    }

    enum class Shelf { WORKING, ASLEEP }

    /** What Activity adds to an ordinary session row. */
    data class Decoration(
        /** Woken from sleep and not looked at since: the alarm corner. */
        val woke: Boolean = false,
        /** An asleep row's wake countdown ("45m", "3h", "2d"). */
        val wakeLabel: String? = null,
    )

    data class Entry(val row: SessionRow, val decoration: Decoration)

    data class Page(
        val list: List<Entry> = emptyList(),
        val working: List<Entry> = emptyList(),
        val asleep: List<Entry> = emptyList(),
    ) {
        val decorations: Map<String, Decoration>
            get() = (list + working + asleep).associate { it.row.id to it.decoration }
    }

    /** Settings → Activity's choices for Archive Idle Chats, in days (0: never). */
    val archiveAfterChoices = listOf(0, 1, 3, 7, 14, 30)

    /** Activity's Archived shelf shows this many first, then this many more a tap. */
    const val ARCHIVED_FIRST = 10
    const val ARCHIVED_STEP = 25

    fun archiveAfterLabel(days: Int): String = when (days) {
        0 -> "Never"
        1 -> "After 1 Day"
        else -> "After $days Days"
    }

    /**
     * The shelf a chat sits on, or null for the list itself: asleep while it
     * sleeps, Working while under way (Waiting reads as Working) when that
     * shelf is on.
     */
    fun shelf(row: SessionRow, workingShelf: Boolean): Shelf? {
        if (row.sleepUntilMs != null) return Shelf.ASLEEP
        if (workingShelf && (row.indicator == ChatIndicator.WORKING || row.indicator == ChatIndicator.WAITING)) {
            return Shelf.WORKING
        }
        return null
    }

    /**
     * A row as Activity draws it: woken from sleep and not looked at since,
     * the alarm, unless it's asking for you or under way; asleep, its corner
     * says when it wakes.
     */
    fun decorate(row: SessionRow, nowMs: Long): Decoration {
        val woke = row.wokeAtMs != null &&
            (row.indicator == ChatIndicator.IDLE || row.indicator == ChatIndicator.COMPLETED)
        val wakeLabel = row.sleepUntilMs?.let { wakesIn(it, nowMs) }
        return Decoration(woke = woke, wakeLabel = wakeLabel)
    }

    /**
     * Higher stands nearer the top: the list by when it last came back (its
     * own last move, or waking); Asleep by how soon it wakes.
     */
    fun rank(row: SessionRow, shelf: Shelf?): Long {
        if (shelf == Shelf.ASLEEP) return -(row.sleepUntilMs ?: 0L)
        return maxOf(row.lastActivityMs, row.wokeAtMs ?: Long.MIN_VALUE)
    }

    /** The list and its shelves from the active chats, each ranked and decorated. */
    fun page(rows: List<SessionRow>, workingShelf: Boolean, nowMs: Long): Page {
        val seen = HashSet<String>()
        val keyed = rows
            .filter { seen.add(it.id) }
            .map { row ->
                val shelf = shelf(row, workingShelf)
                Triple(rank(row, shelf), Entry(row, decorate(row, nowMs)), shelf)
            }
            .sortedWith(compareByDescending<Triple<Long, Entry, Shelf?>> { it.first }.thenBy { it.second.row.id })
        val list = ArrayList<Entry>()
        val working = ArrayList<Entry>()
        val asleep = ArrayList<Entry>()
        for ((_, entry, shelf) in keyed) {
            when (shelf) {
                Shelf.WORKING -> working.add(entry)
                Shelf.ASLEEP -> asleep.add(entry)
                null -> list.add(entry)
            }
        }
        return Page(list = list, working = working, asleep = asleep)
    }

    /** How soon `untilMs` is, as a row's corner says it: "45m", "3h", "2d". */
    fun wakesIn(untilMs: Long, nowMs: Long): String {
        val left = (untilMs - nowMs).coerceAtLeast(0L)
        if (left < 3_600_000L) return "${((left + 59_999L) / 60_000L).coerceAtLeast(1L)}m"
        if (left < 86_400_000L) return "${(left + 3_599_999L) / 3_600_000L}h"
        return "${(left + 86_399_999L) / 86_400_000L}d"
    }

    /**
     * Whether auto-archive may take a chat idle long enough: never one that's
     * pinned, open now, asleep, woken, waiting on you, failed to send, or
     * under way.
     */
    fun archivesWhenIdle(row: SessionRow, open: Boolean): Boolean {
        if (row.pinned || open || row.sleepUntilMs != null || row.wokeAtMs != null || row.sendState == SendState.FAILED) {
            return false
        }
        return when (row.indicator) {
            ChatIndicator.WORKING, ChatIndicator.WAITING, ChatIndicator.AWAITING_INPUT, ChatIndicator.ERRORED -> false
            ChatIndicator.IDLE, ChatIndicator.COMPLETED -> true
        }
    }
}
