package chat.buccanet.android.ui.privacy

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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import chat.buccanet.android.R
import chat.buccanet.android.Session
import chat.buccanet.android.ui.NoticeHost
import chat.buccanet.android.ui.theme.SectionTitle
import chat.buccanet.android.ui.theme.Spacing

/** What the person's choices leave out, in the order people ask about them. */
private val Exceptions = listOf(
    R.string.privacy_exception_delivery,
    R.string.privacy_exception_large,
    R.string.privacy_exception_voice,
)

/**
 * What this person shares while using Buccanet: typing, read receipts, being online and link previews, then the
 * cases these choices do not reach, said as rules of their own.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyScreen(session: Session, onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.privacy_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.profile_back))
                    }
                },
            )
        },
        snackbarHost = { NoticeHost(session) },
    ) { padding ->
        Column(
            Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()
                .verticalScroll(rememberScrollState()).padding(bottom = Spacing.XL),
        ) {
            PrivacySection(session)
            SectionTitle(stringResource(R.string.privacy_exceptions_title))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Spacing.L).testTag("privacy-exceptions"),
                verticalArrangement = Arrangement.spacedBy(Spacing.M),
            ) {
                Exceptions.forEach {
                    Text(
                        stringResource(it),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
