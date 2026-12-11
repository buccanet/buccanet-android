package chat.buccanet.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.fromHtml
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.commandLabel

const val TERMS_URL = "https://buccanet.com/terms"
const val PRIVACY_URL = "https://buccanet.com/privacy"

/** Writes the line under onboarding's Start chatting, whose Terms of Use opens the terms in the browser. */
@Composable
fun TermsAgreement(modifier: Modifier = Modifier) {
    val link = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary))
    val text = AnnotatedString.fromHtml(stringResource(R.string.legal_agreement, TERMS_URL), linkStyles = link)
    Text(
        text,
        modifier.testTag("terms-agreement"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Offers the Terms of Use and the Privacy Policy, each opened in the browser. */
@Composable
fun LegalLinks(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = { uri.openUri(TERMS_URL) }, modifier = Modifier.testTag("terms")) {
            Text(commandLabel(stringResource(R.string.legal_terms)))
        }
        TextButton(onClick = { uri.openUri(PRIVACY_URL) }, modifier = Modifier.testTag("privacy")) {
            Text(commandLabel(stringResource(R.string.legal_privacy)))
        }
    }
}
