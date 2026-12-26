package sh.zeron.android.core

import uniffi.zeron_core.ChatIndicator
import uniffi.zeron_core.SendState
import uniffi.zeron_core.SessionRow
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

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

    /**
     * One of Sleep's choices: what it's called, when it wakes as its subtitle
     * says it, and that moment (Unix ms).
     */
    data class Preset(
        val id: String,
        val title: String,
        val detail: String,
        val untilMs: Long,
    )

    /**
     * Sleep's choices, soonest first, one a minute: in an hour, in three, this
     * evening (6 PM, while it's still ahead), tomorrow at 9, next Monday at 9.
     * Each says when it wakes: its time, and its day where its name doesn't.
     * The iOS `ActivityList.presets` times, on this phone's calendar.
     */
    fun presets(
        nowMs: Long,
        zone: TimeZone = TimeZone.getDefault(),
        locale: Locale = Locale.getDefault(),
    ): List<Preset> {
        fun calendar(ms: Long): Calendar = Calendar.getInstance(zone).apply { timeInMillis = ms }
        val now = calendar(nowMs)
        val today = calendar(nowMs).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        fun at(days: Int, hour: Int): Long = calendar(today.timeInMillis).apply {
            add(Calendar.DAY_OF_YEAR, days)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        fun sameDay(a: Long, b: Long): Boolean {
            val ca = calendar(a)
            val cb = calendar(b)
            return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
                ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
        }
        val time = SimpleDateFormat("h:mm a", locale).apply { timeZone = zone }
        val weekday = SimpleDateFormat("EEE", locale).apply { timeZone = zone }
        val out = ArrayList<Preset>()
        fun add(id: String, title: String, untilMs: Long, namesDay: Boolean) {
            if (untilMs <= nowMs) return
            val detail = if (namesDay || sameDay(untilMs, nowMs)) {
                time.format(Date(untilMs))
            } else {
                "${weekday.format(Date(untilMs))} ${time.format(Date(untilMs))}"
            }
            out.add(Preset(id, title, detail, untilMs))
        }
        add("hour", "In 1 Hour", nowMs + 3_600_000L, namesDay = false)
        add("hours", "In 3 Hours", nowMs + 3 * 3_600_000L, namesDay = false)
        add("evening", "This Evening", at(0, 18), namesDay = true)
        add("tomorrow", "Tomorrow", at(1, 9), namesDay = true)
        // Monday: a week on from a Monday; the next one from any other day.
        val toMonday = (9 - now.get(Calendar.DAY_OF_WEEK)) % 7
        add("week", "Next Week", at(if (toMonday == 0) 7 else toMonday, 9), namesDay = false)
        out.sortBy { it.untilMs }
        val minutes = HashSet<Long>()
        return out.filter { minutes.add(it.untilMs / 60_000L) }
    }

    /** Where Custom… opens: tomorrow at 9 (a time already chosen, moved from there). */
    fun customStart(nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(zone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 9)
        }.timeInMillis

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
