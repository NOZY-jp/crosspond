package sh.zeron.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import sh.zeron.android.design.ZIcon
import sh.zeron.android.design.ZIcons
import uniffi.zeron_core.ReplyTarget

/** What the agent says when a reply cannot queue or steer behind a live turn (upstream #597). */
internal const val REPLY_BUSY_NOTICE = "A reply sends when this turn ends"

/**
 * Whether sending now would be refused because a reply only rides a fresh
 * run: Queue and Steer have no `replyTo`, so the draft and quote stay put
 * until the turn ends.
 */
internal fun replyBusyNotice(replyStaged: Boolean, running: Boolean): String? =
    if (replyStaged && running) REPLY_BUSY_NOTICE else null

/** Who a target names, in the same words as iOS `ReplyStrip` (issue #138). */
internal fun replyWho(target: ReplyTarget): String {
    val name = target.name
    return when {
        target.role == "user" -> "You"
        !name.isNullOrEmpty() -> "@" + name.lowercase()
        target.role == "system" -> "this chat"
        else -> "the agent"
    }
}

internal fun replyHeader(target: ReplyTarget): String = "REPLYING TO " + replyWho(target).uppercase()

/**
 * The composer's answer block above the capsule, as iOS `ReplyStrip` draws
 * it: accent bar, who it answers, one quoted line, and a cancel button.
 */
@Composable
fun ReplyStrip(target: ReplyTarget, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = composerContainer(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(2.dp)
                    .height(26.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(1.dp)),
            )
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    replyHeader(target),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    target.excerpt,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onCancel, modifier = Modifier.size(32.dp)) {
                ZIcon(
                    ZIcons.Close,
                    "Cancel reply",
                    Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.outline,
                )
            }
        }
    }
}
