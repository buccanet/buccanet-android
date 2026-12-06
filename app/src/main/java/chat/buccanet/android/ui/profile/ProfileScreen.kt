package chat.buccanet.android.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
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

/**
 * This person's photo and name, then this device: Choose photo opens the system photo picker, Remove photo takes it
 * away, Delete this device deletes the device, and the Terms of Use and the Privacy Policy open in the browser.
 */
@Composable
fun ProfileScreen(session: Session, onBack: () -> Unit) {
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
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Identity(state)
            ActionButton(
                onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) },
                busy = editor.busy,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("choose-photo"),
            ) { Text("Choose photo") }
            if (state.ownPhoto != null) {
                SecondaryButton(onClick = editor::remove, modifier = Modifier.fillMaxWidth().testTag("remove-photo")) {
                    Text("Remove photo")
                }
            }
            DeleteDeviceSection(session)
            LegalLinks(Modifier.padding(top = 8.dp))
        }
    }
}

/** The large avatar, the name, and who sees the photo. */
@Composable
private fun Identity(state: SessionState) {
    Avatar(state.ownFace(), 128.dp)
    Text(state.myName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
    Text(
        "People in your rooms and your contacts see your photo next to your name.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text("Profile") },
        navigationIcon = {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), "Back to chats") }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}
