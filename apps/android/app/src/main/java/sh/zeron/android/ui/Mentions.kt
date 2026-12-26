package sh.zeron.android.ui

import uniffi.zeron_core.FileMatch
import uniffi.zeron_core.WorkspaceSnapshot
import uniffi.zeron_core.fileMentionLink

/**
 * One `@` candidate: a bot (addressed by its handle, textual in the prompt)
 * or a workspace file (encoded to a canonical `zeron-file:` link on send).
 * The two kinds never share a token — see [MentionIndex].
 */
sealed interface MentionCandidate {
    data class Bot(val id: String, val handle: String, val name: String, val detail: String) : MentionCandidate
    data class File(val file: FileMatch) : MentionCandidate
}

/** What a live `@token` in the composer stands for. */
sealed interface MentionToken {
    data class File(val file: FileMatch) : MentionToken
    data class Bot(val handle: String) : MentionToken
}

/** A bot the composer can offer, label and resolve locally. */
data class MentionBot(
    val id: String,
    val handle: String,
    val name: String,
    val detail: String,
    val archived: Boolean = false,
)

/** A handle in the draft that no offer can resolve, in the engine's words. */
data class MentionWarning(val handle: String, val describe: String)

/**
 * `@` mentions: the composer shows `@name` tokens; file tokens become the
 * canonical `[name](zeron-file:path)` links the host resolves, bot tokens
 * stay textual so the send's `MentionBots` can find them. Mirrors iOS
 * `MentionIndex` (`apps/ios/Zeron/Composer/Mentions.swift`).
 */
class MentionIndex {
    private val tokens = LinkedHashMap<String, MentionToken>()
    /** Handles the bot list offers. A file whose basename is one of them is
     * disambiguated by its folder, so selecting a bot can never turn an
     * earlier file mention (or the reverse) into the other kind. */
    private val botHandles = HashSet<String>()

    fun reserve(handles: Iterable<String>) {
        for (handle in handles) botHandles.add(handle.lowercase())
    }

    /** Token for a file, disambiguated by parent folders on basename clashes
     * (with another file, or with a bot handle). */
    fun tokenFor(file: FileMatch): String {
        val parts = file.path.trim('/').split('/').filter { it.isNotEmpty() }
        var token = "@" + (parts.lastOrNull() ?: file.path)
        var depth = 1
        while (isTaken(token, file) && depth < parts.size) {
            depth++
            token = "@" + parts.takeLast(depth).joinToString("/")
        }
        if (isTaken(token, file)) {
            // A checkout-root file whose basename is a bot handle (or another
            // root file) has no parent folder left to disambiguate with. Keep
            // the leading slash — no handle can contain `/` — so the two
            // kinds never share a key and one never encodes as the other.
            token = "@/" + parts.joinToString("/")
        }
        tokens[token] = MentionToken.File(file)
        return token
    }

    /** Token for a bot: always its `@handle` (the handle is what the host
     * resolves; it is never rewritten). */
    fun tokenForBot(handle: String): String {
        val token = "@$handle"
        tokens[token] = MentionToken.Bot(handle)
        return token
    }

    private fun isTaken(token: String, file: FileMatch): Boolean {
        when (val existing = tokens[token]) {
            is MentionToken.File -> return existing.file.path != file.path
            is MentionToken.Bot -> return true
            null -> {}
        }
        return botHandles.contains(token.drop(1).lowercase())
    }

    /** Replace live file tokens with canonical links; bot tokens are left
     * exactly as typed. */
    fun encode(
        text: String,
        link: (FileMatch) -> String = { fileMentionLink(it.path, it.isDir) },
    ): String {
        var out = text
        for ((token, mention) in tokens.entries.sortedByDescending { it.key.length }) {
            if (mention !is MentionToken.File) continue
            if (out.contains(token)) out = out.replace(token, link(mention.file))
        }
        return out
    }

    /** The file tokens currently present in `text` (their `@…` keys). */
    fun activeFileTokens(text: String): List<String> =
        tokens.entries
            .filter { (token, mention) -> mention is MentionToken.File && text.contains(token) }
            .map { it.key }

    fun reset() {
        tokens.clear()
        botHandles.clear()
    }
}

/** The workspace's bots, as the composer offers them (archived ones included
 * here and filtered by the list/warning rules that need to know they exist). */
fun mentionBotList(workspace: WorkspaceSnapshot?): List<MentionBot> {
    val ws = workspace ?: return emptyList()
    val devices = ws.devices.associate { it.id to it.name }
    return ws.bots.map { bot ->
        val device = devices[bot.deviceId].orEmpty()
        MentionBot(
            id = bot.botId,
            handle = bot.handle,
            name = bot.name,
            detail = if (device.isEmpty()) bot.name else "${bot.name} · $device",
            archived = bot.archived,
        )
    }
}

/**
 * The `@` list: bots by handle (archived bots left out, as the engine never
 * resolves a mention of one), then workspace files — matching iOS
 * `SessionViewController.mentionSearch`. The caller caps the displayed rows.
 */
fun mentionCandidates(
    query: String,
    bots: List<MentionBot>,
    files: List<FileMatch>,
): List<MentionCandidate> {
    val matched = bots
        .filter { bot ->
            !bot.archived && (
                query.isEmpty() ||
                    bot.handle.contains(query, ignoreCase = true) ||
                    bot.name.contains(query, ignoreCase = true)
                )
        }
        .sortedBy { it.handle }
        .map { MentionCandidate.Bot(it.id, it.handle, it.name, it.detail) }
    return matched + files.map { MentionCandidate.File(it) }
}

/** Drop handles the parser reads out of a selected file token (`@mod.rs`,
 * `@bots/hermes`): those encode to `zeron-file:` links on send and are never
 * bot mentions. */
fun botHandlesNotFileMentions(handles: List<String>, fileTokens: Collection<String>): List<String> {
    if (fileTokens.isEmpty()) return handles
    return handles.filter { typed ->
        val at = "@$typed"
        fileTokens.none { it == at || it.startsWith("$at/") }
    }
}

/**
 * Handles a draft names that no active bot can resolve by name, in the same
 * words the engine's `MentionBots` answer uses (`zeron_proto::bot_mention`).
 * A `@parent:subbot` handle whose parent exists is left to the host, which
 * knows the subbot list; everything else unknown or ambiguous is warned about
 * while it is still in the draft, and editing the mention away clears it.
 */
fun draftMentionWarnings(handles: List<String>, bots: List<MentionBot>): List<MentionWarning> {
    val active = bots.filter { !it.archived }
    val out = ArrayList<MentionWarning>()
    val seen = HashSet<String>()
    for (typed in handles) {
        if (!seen.add(typed.lowercase())) continue
        val matched = active.filter { mentionMatches(typed, it.handle) }
        if (matched.isEmpty() && typed.contains(':')) {
            val parent = typed.substringBefore(':')
            if (active.any { mentionMatches(parent, it.handle) }) continue
        }
        when {
            matched.isEmpty() -> out += MentionWarning(typed, "@$typed: no bot by that name")
            matched.size > 1 -> out += MentionWarning(
                typed,
                "@$typed: more than one bot by that name (${matched.joinToString(", ") { it.name }})",
            )
        }
    }
    return out
}

/** The engine's handle match: same letters in any case, ignoring `-`/`_`
 * between them, and a trailing `.`/`:` belongs to the sentence. */
private fun mentionMatches(typed: String, handle: String): Boolean {
    val t = typed.trimEnd('.', ':').filter { it != '-' && it != '_' }.lowercase()
    val h = handle.filter { it != '-' && it != '_' }.lowercase()
    return t.isNotEmpty() && t == h
}
