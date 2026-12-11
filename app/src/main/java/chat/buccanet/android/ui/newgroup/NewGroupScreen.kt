package chat.buccanet.android.ui.newgroup

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.conversation.invitedNotice
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.launch

/** What each step is called under the screen's title. */
@StringRes
private fun GroupStep.label(): Int = when (this) {
    GroupStep.PEOPLE -> R.string.newgroup_people
    GroupStep.DETAILS -> R.string.newgroup_details
    GroupStep.SETTINGS -> R.string.info_settings
}

/**
 * Making a group by steps: its people, then its name, photo and description, then its settings. Back goes to the
 * step before with every choice kept, and leaves from the first. Create makes the group in one call, checked before
 * the room exists, and opens it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewGroupScreen(session: Session, onBack: () -> Unit, onCreated: (String) -> Unit) {
    val state by session.state.collectAsState()
    var choices by remember { mutableStateOf(GroupChoices()) }
    var photo by remember { mutableStateOf(ByteArray(0)) }
    val back: () -> Unit = { choices.previous?.let { choices = choices.copy(step = it) } ?: onBack() }
    BackHandler(onBack = back)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { StepTitle(choices.step) },
                navigationIcon = {
                    IconButton(onClick = back, modifier = Modifier.testTag("group-back")) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
                    }
                },
            )
        },
        bottomBar = {
            GroupActions(session, choices, photo, onNext = { next -> choices = choices.copy(step = next) }, onCreated)
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        val body = Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()
        when (choices.step) {
            GroupStep.PEOPLE -> PeopleStep(
                state.contacts.filter { !it.blocked },
                choices.people,
                onToggle = { choices = choices.toggled(it) },
                body,
            )

            GroupStep.DETAILS -> DetailsStep(choices, photo, DetailsChange({ choices = it }, { photo = it }), body)

            GroupStep.SETTINGS -> SettingsStep(choices, onChoices = { choices = it }, body)
        }
    }
}

@Composable
private fun StepTitle(step: GroupStep) {
    Column {
        Text(stringResource(R.string.dialogs_new_room))
        Text(
            stringResource(
                R.string.newgroup_step,
                step.ordinal + 1,
                GroupStep.entries.size,
                stringResource(step.label()),
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Next while a step follows, Create on the last; a line above says what holds the person back. */
@Composable
private fun GroupActions(
    session: Session,
    choices: GroupChoices,
    photo: ByteArray,
    onNext: (GroupStep) -> Unit,
    onCreated: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val create = {
        busy = true
        error = null
        scope.launch {
            runCatching { session.gatherings.createGroup { policy -> choices.draft(policy, photo) } }
                .onSuccess { room ->
                    val invited = session.state.value.contacts.filter { it.personId in choices.people }.map { it.name }
                    if (invited.isNotEmpty()) session.notify(invitedNotice(resources, invited))
                    room?.let { onCreated(it.roomId) }
                }
                .onFailure { error = failureText(it) }
            busy = false
        }
    }
    val next = choices.next
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(Spacing.L),
        verticalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        val hint = error ?: R.string.newgroup_name_needed.takeIf { !choices.ready }
        val tone = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        hint?.let { Text(stringResource(it), color = tone) }
        ActionButton(
            onClick = { if (next != null) onNext(next) else create() },
            enabled = choices.ready,
            busy = busy,
            modifier = Modifier.fillMaxWidth().testTag(if (next != null) "group-next" else "group-create"),
        ) {
            Text(commandLabel(stringResource(if (next != null) R.string.newgroup_next else R.string.newgroup_create)))
        }
    }
}
