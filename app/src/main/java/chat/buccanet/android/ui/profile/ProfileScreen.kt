package chat.buccanet.android.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.SessionState
import chat.buccanet.android.ui.Avatar
import chat.buccanet.android.ui.LegalLinks
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.ownFace
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.SecondaryButton
import chat.buccanet.android.ui.theme.Spacing

/** The large avatar at the top of the profile. */
private val IdentityAvatarSize = 128.dp

/**
 * Shows this person's photo and name, then this device. Choose photo opens the system photo picker, Remove photo takes
 * it away, Privacy opens what the person shares, Delete this device deletes the device, and the Terms of Use and the
 * Privacy Policy open in the browser.
 */
@Composable
fun ProfileScreen(session: Session, onBack: () -> Unit, onPrivacy: () -> Unit) {
    val state by session.state.collectAsState()
    val editor = rememberPhotoEditor(session)
    val picker = rememberLauncherForActivityResult(PickVisualMedia()) { picked -> picked?.let(editor::choose) }
    Scaffold(
        topBar = { ProfileBar(onBack) },
        snackbarHost = { NoticeHost(session) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.XL, vertical = Spacing.XL),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.L),
        ) {
            Identity(state)
            ActionButton(
                onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                busy = editor.busy,
                modifier = Modifier.fillMaxWidth().padding(top = Spacing.S).testTag("choose-photo"),
            ) { Text(stringResource(R.string.profile_choose_photo)) }
            if (state.ownPhoto != null) {
                SecondaryButton(onClick = editor::remove, modifier = Modifier.fillMaxWidth().testTag("remove-photo")) {
                    Text(stringResource(R.string.profile_remove_photo))
                }
            }
            PrivacyRow(onPrivacy)
            DeleteDeviceSection(session)
            LegalLinks(Modifier.padding(top = Spacing.S))
        }
    }
}

/** Shows the large avatar, the name, and who sees the photo. */
@Composable
private fun Identity(state: SessionState) {
    Avatar(state.ownFace(), IdentityAvatarSize)
    Text(state.myName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        stringResource(R.string.profile_photo_audience),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

/** The profile's top bar, whose back arrow returns to the chats. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.profile_title)) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.profile_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** The way to the privacy screen, with what it holds. */
@Composable
private fun PrivacyRow(onPrivacy: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onPrivacy).padding(vertical = Spacing.S).testTag("open-privacy"),
    ) {
        Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.titleMedium)
        Text(
            stringResource(R.string.privacy_open_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
