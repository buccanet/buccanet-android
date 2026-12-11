package chat.buccanet.android.ui.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.theme.presetCase

/**
 * Add a friend: share a one time name, show the contact code, or add someone by their name, their
 * link or their code. [onOpen] opens the direct chat with the friend just added.
 */
@Composable
fun AddFriendScreen(session: Session, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val name = rememberFriendName(session)
    val adder = rememberFriendAdder(session)
    Scaffold(
        topBar = { AddFriendBar(onBack) },
        snackbarHost = { NoticeHost(session) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().imePadding()
                .verticalScroll(rememberScrollState()).padding(bottom = Spacing.XXL),
            verticalArrangement = Arrangement.spacedBy(Spacing.XS),
        ) {
            FriendNameSection(name)
            ContactCodeSection(session)
            AddByNameSection(session, adder, onOpen)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFriendBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(presetCase(stringResource(R.string.friends_title))) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.friends_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}
