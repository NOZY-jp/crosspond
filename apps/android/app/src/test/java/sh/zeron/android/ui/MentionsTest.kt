package sh.zeron.android.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import uniffi.zeron_core.FileMatch

/** `@` mentions: bot and file tokens never collide, and draft warnings clear. */
class MentionsTest {
    private fun file(path: String, isDir: Boolean = false) = FileMatch(path, isDir)

    private fun bot(
        id: String,
        name: String,
        handle: String,
        detail: String = "$name · MacBook Pro",
        archived: Boolean = false,
    ) = MentionBot(id, handle, name, detail, archived)

    private val link: (FileMatch) -> String =
        { "[${it.path.substringAfterLast('/')}](zeron-file:${it.path})" }

    @Test
    fun bot_token_stays_textual() {
        val index = MentionIndex()
        val token = index.tokenForBot("hermes")
        assertEquals("@hermes", token)
        assertEquals("@hermes what's the queue?", index.encode("$token what's the queue?", link))
    }

    @Test
    fun file_token_becomes_a_link() {
        val index = MentionIndex()
        val token = index.tokenFor(file("crates/proto/src/transcript.rs"))
        assertEquals("@transcript.rs", token)
        assertEquals(
            "[transcript.rs](zeron-file:crates/proto/src/transcript.rs) please",
            index.encode("$token please", link),
        )
    }

    @Test
    fun file_named_like_a_bot_gets_its_folder() {
        val index = MentionIndex()
        index.reserve(listOf("hermes"))
        assertEquals("@bots/hermes", index.tokenFor(file("bots/hermes")))
        assertEquals(
            "[hermes](zeron-file:bots/hermes) hi",
            index.encode("@bots/hermes hi", link),
        )
    }

    @Test
    fun bots_are_not_rewritten_by_a_later_file() {
        val index = MentionIndex()
        index.reserve(listOf("atlas"))
        index.tokenForBot("atlas")
        assertEquals("@atlas and @atlas.rs", index.encode("@atlas and @atlas.rs", link))
    }

    @Test
    fun root_file_named_like_a_bot_keeps_the_other_kind() {
        val index = MentionIndex()
        index.reserve(listOf("hermes"))
        assertEquals("@hermes", index.tokenForBot("hermes"))
        assertEquals("@/hermes", index.tokenFor(file("hermes")))
        assertEquals(
            "@hermes look at [hermes](zeron-file:hermes)",
            index.encode("@hermes look at @/hermes", link),
        )
    }

    @Test
    fun root_file_first_then_bot_does_not_eat_the_file_token() {
        val index = MentionIndex()
        index.reserve(listOf("hermes"))
        assertEquals("@/hermes", index.tokenFor(file("hermes")))
        assertEquals("@hermes", index.tokenForBot("hermes"))
        assertEquals(
            "[hermes](zeron-file:hermes) then @hermes",
            index.encode("@/hermes then @hermes", link),
        )
    }

    @Test
    fun two_files_sharing_a_basename_diverge() {
        val index = MentionIndex()
        assertEquals("@main.rs", index.tokenFor(file("src/a/main.rs")))
        assertEquals("@b/main.rs", index.tokenFor(file("src/b/main.rs")))
    }

    @Test
    fun clearing_the_draft_resets_tokens_and_bot_handles() {
        val index = MentionIndex()
        index.reserve(listOf("hermes"))
        assertEquals("@/hermes", index.tokenFor(file("hermes")))
        index.reset()
        assertEquals("@hermes", index.tokenFor(file("hermes")))
    }

    @Test
    fun query_only_after_a_word_boundary() {
        val model = ComposerModel("mail me at a@b.com")
        assertNull(model.activeQuery())
        model.setText("ask @her")
        assertEquals("her", model.activeQuery()?.second)
    }

    @Test
    fun composer_inserts_a_bot_handle_and_keeps_it_textual() {
        val model = ComposerModel("ask @her")
        model.reserveBotHandles(listOf("hermes"))
        model.insertMention(MentionCandidate.Bot("bot-hermes", "hermes", "Hermes", "Hermes · MacBook Pro"))
        assertEquals("ask @hermes ", model.text)
        assertEquals("ask @hermes", model.encoded())
    }

    @Test
    fun suggestions_offer_bots_first_sorted_without_archived_then_files() {
        val bots = listOf(
            bot("veil", "Veil", "veil"),
            bot("hermes", "Hermes", "hermes"),
            bot("atlas", "Atlas", "atlas"),
            bot("old", "Old", "old", archived = true),
        )
        val files = listOf(file("crates/mobile/src/layout/mod.rs"), file("README.md"))
        val found = mentionCandidates("", bots, files)
        assertEquals(
            listOf("atlas", "hermes", "veil"),
            found.filterIsInstance<MentionCandidate.Bot>().map { it.handle },
        )
        assertEquals(2, found.filterIsInstance<MentionCandidate.File>().size)

        val byName = mentionCandidates("herm", bots, files)
        assertTrue(byName.filterIsInstance<MentionCandidate.Bot>().all { it.handle == "hermes" })
        assertTrue(mentionCandidates("old", bots, emptyList()).isEmpty())
    }

    @Test
    fun a_valid_handled_spelling_has_no_warning() {
        val bots = listOf(bot("ada", "Ada Lovelace", "ada-lovelace"))
        assertTrue(draftMentionWarnings(listOf("ada-lovelace", "AdaLovelace", "ada_lovelace."), bots).isEmpty())
        assertTrue(draftMentionWarnings(emptyList(), bots).isEmpty())
    }

    @Test
    fun unknown_and_ambiguous_handles_warn_in_the_engines_words() {
        val bots = listOf(
            bot("ada1", "Ada One", "ada"),
            bot("ada2", "Ada Two", "ada"),
            bot("hermes", "Hermes", "hermes"),
            bot("old", "Old", "old", archived = true),
        )
        val warnings = draftMentionWarnings(listOf("ghost", "ada", "old", "hermes"), bots)
        assertEquals(
            listOf(
                "@ghost: no bot by that name",
                "@ada: more than one bot by that name (Ada One, Ada Two)",
                "@old: no bot by that name",
            ),
            warnings.map { it.describe },
        )
    }

    @Test
    fun selected_file_tokens_are_not_warned_as_unknown_bots() {
        val handles = listOf("mod.rs", "bots", "ghost")
        assertEquals(
            listOf("ghost"),
            botHandlesNotFileMentions(handles, listOf("@mod.rs", "@bots/hermes")),
        )
    }

    @Test
    fun composer_tracks_live_file_tokens() {
        val model = ComposerModel("look at @lay")
        model.insertMention(file("crates/mobile/src/layout/mod.rs"))
        assertEquals(listOf("@mod.rs"), model.fileTokens())
        model.clear()
        assertTrue(model.fileTokens().isEmpty())
    }

    @Test
    fun a_subbot_mention_whose_parent_exists_is_left_to_the_host() {
        val bots = listOf(bot("ada", "Ada", "ada"))
        assertTrue(draftMentionWarnings(listOf("ada:implementer"), bots).isEmpty())
        assertEquals(
            "@ghost:worker: no bot by that name",
            draftMentionWarnings(listOf("ghost:worker"), bots).single().describe,
        )
    }
}
