package sh.zeron.android.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Stable
import sh.zeron.android.transcript.TranscriptState

/** One chat's UI state that survives fold/unfold and activity recreation (iOS keeps its SessionViewController). */
@Stable
class SessionUi(val transcript: TranscriptState, val draft: ComposerModel)

/**
 * Retains a chat's transcript viewport and composer draft while the shell moves
 * between the split and phone layouts. Leaving a chat releases it after a short
 * grace period; re-entering inside that window (a fold/unfold or configuration
 * change) reuses the same state, including the scroll anchor and staged draft.
 */
class SessionUiStore<T : Any>(
    private val releaseDelayMs: Long = 5_000L,
    private val schedule: (delayMs: Long, block: () -> Unit) -> Unit = { delayMs, block ->
        Handler(Looper.getMainLooper()).postDelayed(block, delayMs)
    },
    private val onClose: (T) -> Unit = {},
) {
    private class Entry<T : Any>(val value: T) {
        var active = 0
        var generation = 0L
        var cleanup: (() -> Unit)? = null
    }

    private val entries = HashMap<String, Entry<T>>()

    /** The chat's retained state; [create] runs only on first use. */
    fun acquire(chatId: String, create: () -> T): T {
        val entry = entries.getOrPut(chatId) { Entry(create()) }
        entry.generation++
        entry.cleanup = null
        entry.active++
        return entry.value
    }

    /**
     * One screen stopped using [value]. With another screen still holding the
     * chat nothing is torn down; otherwise teardown and [onClose] wait out the
     * release grace period so a rebind can cancel them.
     */
    fun release(chatId: String, value: T, cleanup: () -> Unit) {
        val entry = entries[chatId]
        if (entry == null || entry.value !== value) {
            runCatching(cleanup)
            return
        }
        entry.active = (entry.active - 1).coerceAtLeast(0)
        if (entry.active > 0) return
        val generation = ++entry.generation
        entry.cleanup = cleanup
        schedule(releaseDelayMs) {
            if (entry.active > 0 || entry.generation != generation) return@schedule
            if (entries[chatId] === entry) entries.remove(chatId)
            entry.cleanup = null
            runCatching { onClose(value) }
            runCatching(cleanup)
        }
    }

    /** Sign-out/host change: close every retained entry now. */
    fun clear() {
        for (entry in entries.values) {
            entry.active = 0
            entry.generation++
            entry.cleanup = null
            runCatching { onClose(entry.value) }
        }
        entries.clear()
    }
}
