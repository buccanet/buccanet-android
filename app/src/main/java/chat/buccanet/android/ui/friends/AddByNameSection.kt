package chat.buccanet.android.ui.friends

import android.content.Context
import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.failureText
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Buccanet
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.commandLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import uniffi.buccanet_ffi.Contact

/** The sample friend name the field shows while empty. A handle reads the same in every language. */
private const val SAMPLE_FRIEND_NAME = "@funnyMonkey"

/**
 * Adding someone: a friend name or a contact link typed in, or a contact code scanned. [resources] words the
 * notice for a person who is already a contact.
 */
@Stable
class FriendAdder(
    private val session: Session,
    private val scope: CoroutineScope,
    private val resources: Resources,
) {
    var input by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set

    /** The string resource id of why the last add failed, or null. */
    var error by mutableStateOf<Int?>(null)
        private set

    /** The person the last add brought in, shown with Message. */
    var added by mutableStateOf<Contact?>(null)
        private set

    fun add() {
        when (val target = friendTarget(input)) {
            is FriendTarget.Link -> adding { session.people.addContactLink(target.link) }
            is FriendTarget.Name -> adding { session.people.claimHandle(target.name) }
            null -> Unit
        }
    }

    /** Opens the scanner; a code that holds a contact link adds its person. */
    fun scan(context: Context) {
        if (busy) return
        error = null
        scope.launch {
            val scanned = runCatching { scanCode(context) }.getOrElse {
                error = R.string.friends_scanner_unavailable
                return@launch
            }
            val target = scanned?.let(::friendTarget) ?: return@launch
            if (target is FriendTarget.Link) {
                adding { session.people.addContactLink(target.link) }
            } else {
                error = R.string.friends_code_no_link
            }
        }
    }

    private fun adding(call: suspend () -> Contact?) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            runCatching { call() }.onSuccess { contact ->
                input = ""
                if (contact == null) {
                    session.notify(resources.getString(R.string.friends_already_contact))
                } else {
                    added = contact
                }
            }.onFailure { error = failureText(it) }
            busy = false
        }
    }
}

@Composable
fun rememberFriendAdder(session: Session): FriendAdder {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    return remember { FriendAdder(session, scope, resources) }
}

/** Add by name: the field, Add, Scan a code, and the friend just added with Message. */
@Composable
fun AddByNameSection(session: Session, adder: FriendAdder, onOpen: (String) -> Unit) {
    val keyboard = LocalSoftwareKeyboardController.current
    val added = remember { BringIntoViewRequester() }
    // The friend just added shows below the field: the keyboard leaves and the card scrolls into view.
    LaunchedEffect(adder.added) {
        if (adder.added == null) return@LaunchedEffect
        keyboard?.hide()
        withFrameNanos { }
        added.bringIntoView()
    }
    SectionTitle(stringResource(R.string.friends_add_by_name_title))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = Spacing.L),
        verticalArrangement = Arrangement.spacedBy(Spacing.M),
    ) {
        FriendField(adder)
        AddActions(adder)
        adder.error?.let { ErrorLine(it) }
        adder.added?.let { AddedFriend(session, it, onOpen, Modifier.bringIntoViewRequester(added)) }
    }
}

/** Add, for what the field holds, and Scan a code. */
@Composable
private fun AddActions(adder: FriendAdder) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.S)) {
        ActionButton(
            onClick = adder::add,
            enabled = adder.input.isNotBlank(),
            busy = adder.busy,
            modifier = Modifier.weight(1f).testTag("claim-friend"),
        ) { Text(commandLabel(stringResource(R.string.common_add))) }
        SecondaryButton(onClick = { adder.scan(context) }, modifier = Modifier.weight(1f).testTag("scan-code")) {
            if (!Buccanet.terminal) {
                Icon(
                    painterResource(R.drawable.ic_qr_scan),
                    null,
                    Modifier.padding(end = Spacing.S).size(ButtonDefaults.IconSize),
                )
            }
            Text(commandLabel(stringResource(R.string.friends_scan_code)))
        }
    }
}

/** The field for a friend name or a contact link; the keyboard's Done key adds. */
@Composable
private fun FriendField(adder: FriendAdder) {
    OutlinedTextField(
        adder.input, { adder.input = it },
        Modifier.fillMaxWidth().testTag("friend-input"),
        label = { Text(stringResource(R.string.friends_input_label)) },
        placeholder = { Text(SAMPLE_FRIEND_NAME) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Uri,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { adder.add() }),
    )
}
