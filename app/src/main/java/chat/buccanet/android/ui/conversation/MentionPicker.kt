package chat.buccanet.android.ui.conversation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.MemberInfo
import uniffi.buccanet_ffi.RoomInfo

/** The `@` word the person is typing: where it starts, where the cursor is, and what follows the `@`. */
data class MentionQuery(val start: Int, val end: Int, val word: String)

/** The words that name every member, which room admins may write. */
val EveryoneWords = listOf("all", "everyone")

/** The `@` word right before the cursor, when the `@` opens a word and no space follows it. */
fun mentionQuery(text: CharSequence, cursor: Int): MentionQuery? {
    if (cursor <= 0 || cursor > text.length) return null
    var at = cursor - 1
    while (at >= 0 && text[at] != '@') {
        if (text[at].isWhitespace()) return null
        at--
    }
    if (at < 0 || (at > 0 && !text[at - 1].isWhitespace())) return null
    return MentionQuery(at, cursor, text.substring(at + 1, cursor))
}

/** One choice of the picker: a member by name, or the word that names everyone. */
sealed interface MentionChoice {
    val insert: String

    class Person(val member: MemberInfo) : MentionChoice {
        override val insert get() = member.name
    }

    class Everyone(override val insert: String) : MentionChoice
}

/** The members a group's `@` word may name, one per person and never the person writing, then `@all` for admins. */
fun mentionChoices(room: RoomInfo, word: String): List<MentionChoice> {
    if (room.peer != null) return emptyList()
    val people = room.members.filterNot { it.own }.distinctBy { it.personId ?: it.deviceId }
        .filter { it.name.contains(word, ignoreCase = true) || word.isEmpty() }
        .map { MentionChoice.Person(it) }
    val everyone = if (room.admin) EveryoneWords.filter { it.startsWith(word, ignoreCase = true) } else emptyList()
    return people + everyone.map { MentionChoice.Everyone(it) }
}

/** The members matching the `@` word, anchored over the composer, at most a few rows tall. */
@Composable
fun MentionPicker(choices: List<MentionChoice>, onPick: (MentionChoice) -> Unit, modifier: Modifier = Modifier) {
    if (choices.isEmpty()) return
    Surface(
        modifier.fillMaxWidth().padding(horizontal = Spacing.S),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
    ) {
        Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState()).testTag("mention-picker")) {
            choices.forEach { choice -> ChoiceRow(choice, onPick) }
        }
    }
}

@Composable
private fun ChoiceRow(choice: MentionChoice, onPick: (MentionChoice) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onPick(choice) }.padding(horizontal = Spacing.L, vertical = Spacing.S)
            .testTag("mention-choice"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        when (choice) {
            is MentionChoice.Person -> {
                Avatar(choice.member.face(), 32.dp)
                Text(choice.member.name, style = MaterialTheme.typography.bodyLarge)
            }

            is MentionChoice.Everyone -> Column {
                Text("@${choice.insert}", style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.mention_everyone_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
