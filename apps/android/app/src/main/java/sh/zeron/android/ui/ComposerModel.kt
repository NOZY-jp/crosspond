package sh.zeron.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.zeron_core.FileMatch
import uniffi.zeron_core.OutgoingAttachment
import uniffi.zeron_core.ReplyTarget
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** An image staged in the composer before sending (JPEG, long side ≤ 2560px). */
class StagedImage(val id: String, val name: String, val bytes: ByteArray, val thumb: ImageBitmap) {
    val outgoing get() = OutgoingAttachment(name, "image/jpeg", bytes)
}

/**
 * What's being composed: the prompt (with its cursor, for `@` mentions),
 * staged images, and the mention tokens it shows.
 */
@Stable
class ComposerModel(initial: String = "") {
    var value by mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    val images = mutableStateListOf<StagedImage>()
    /** The message this draft answers (issue #3): the snapshot sent as `replyTo`. */
    var replyTarget by mutableStateOf<ReplyTarget?>(null)
    /** `@name` shown in the composer → the file or bot it stands for. */
    private val mentions = MentionIndex()

    val text: String get() = value.text
    val hasContent: Boolean get() = value.text.isNotBlank() || images.isNotEmpty()

    fun setText(s: String) {
        value = TextFieldValue(s, TextRange(s.length))
    }

    fun clear() {
        setText("")
        images.clear()
        mentions.reset()
        replyTarget = null
    }

    /** The `@query` being typed at the cursor: its start offset and query. */
    fun activeQuery(): Pair<Int, String>? {
        val t = value.text
        if (!value.selection.collapsed) return null
        val cursor = value.selection.start
        var i = cursor - 1
        while (i >= 0) {
            val c = t[i]
            if (c == '@') {
                val before = if (i > 0) t[i - 1] else ' '
                return if (before == ' ' || before == '\n') i to t.substring(i + 1, cursor) else null
            }
            if (c == ' ' || c == '\n') return null
            i--
        }
        return null
    }

    /** Reserve the bot handles on offer so file tokens step around them. */
    fun reserveBotHandles(handles: Iterable<String>) = mentions.reserve(handles)

    /** Replace the `@query` with the candidate's token (files get a parent
     * folder on basename clashes; bots keep their textual `@handle`). */
    fun insertMention(candidate: MentionCandidate) {
        val (start, _) = activeQuery() ?: return
        val token = when (candidate) {
            is MentionCandidate.Bot -> mentions.tokenForBot(candidate.handle)
            is MentionCandidate.File -> mentions.tokenFor(candidate.file)
        }
        val t = value.text
        val cursor = value.selection.start
        val next = t.substring(0, start) + token + " " + t.substring(cursor)
        value = TextFieldValue(next, TextRange(start + token.length + 1))
    }

    fun insertMention(file: FileMatch) = insertMention(MentionCandidate.File(file))

    /** The live file tokens present in the draft, for warning filtering. */
    fun fileTokens(): List<String> = mentions.activeFileTokens(value.text)

    /** The text to send: live file tokens become canonical `zeron-file:` links;
     * bot tokens stay textual so the send's `MentionBots` can find them. */
    fun encoded(): String = mentions.encode(value.text).trim()
}

object Staging {
    const val MAX_IMAGES = 8
    private const val MAX_SIDE = 2560
    private const val MAX_BYTES = 24 * 1024 * 1024

    /** Decode, downscale and JPEG-encode a picked image (off the main thread). */
    suspend fun stage(context: Context, uri: Uri): StagedImage? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = min(1f, MAX_SIDE.toFloat() / max(w, h))
                if (scale < 1f) decoder.setTargetSize((w * scale).roundToInt(), (h * scale).roundToInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            stage(bitmap)
        }.getOrNull()
    }

    fun stage(bitmap: Bitmap): StagedImage? {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
        val bytes = out.toByteArray()
        if (bytes.size > MAX_BYTES) return null
        val t = 180f / max(bitmap.width, bitmap.height)
        val thumb = if (t < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * t).roundToInt(), (bitmap.height * t).roundToInt(), true) else bitmap
        val id = UUID.randomUUID().toString()
        return StagedImage(id, "image-${id.take(8)}.jpg", bytes, thumb.asImageBitmap())
    }
}
