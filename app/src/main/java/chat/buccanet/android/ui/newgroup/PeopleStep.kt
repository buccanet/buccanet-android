package chat.buccanet.android.ui.newgroup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.contacts.ContactPickRow
import chat.buccanet.android.ui.contacts.PickerNote
import chat.buccanet.android.ui.contacts.matching
import chat.buccanet.android.ui.face
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.Contact

/** The size of a chosen person's face in its chip. */
private val ChipAvatar = 24.dp

/**
 * The people of the new group: the chosen ones as chips that take a person back, above a search of the contacts.
 * The results keep their order whatever is chosen, so a row never moves under the finger.
 */
@Composable
fun PeopleStep(contacts: List<Contact>, chosen: List<String>, onToggle: (String) -> Unit, modifier: Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.M)) {
        if (contacts.isEmpty()) {
            PickerNote(R.string.newgroup_no_contacts)
            return@Column
        }
        ChosenChips(contacts.filter { it.personId in chosen }.sortedBy { chosen.indexOf(it.personId) }, onToggle)
        OutlinedTextField(
            query,
            { query = it },
            Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("people-search"),
            label = { Text(stringResource(R.string.members_add_people_search)) },
            singleLine = true,
        )
        val shown = matching(contacts, query)
        if (shown.isEmpty()) {
            PickerNote(R.string.members_add_people_no_match)
            return@Column
        }
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.personId }) { contact ->
                ContactPickRow(contact, contact.personId in chosen, onToggle = { onToggle(contact.personId) })
            }
        }
    }
}

/** The chosen people, each a chip whose tap takes them back; a line says so while nobody is chosen. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChosenChips(chosen: List<Contact>, onToggle: (String) -> Unit) {
    if (chosen.isEmpty()) {
        Text(
            stringResource(R.string.newgroup_nobody_yet),
            Modifier.padding(horizontal = Spacing.L),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("chosen-people"),
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        chosen.forEach { contact ->
            InputChip(
                selected = true,
                onClick = { onToggle(contact.personId) },
                label = { Text(contact.name, maxLines = 1) },
                avatar = { Avatar(contact.face(), ChipAvatar) },
                trailingIcon = {
                    Icon(
                        painterResource(R.drawable.ic_close),
                        stringResource(R.string.newgroup_remove_person, contact.name),
                        Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}
