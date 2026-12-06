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
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import chat.buccanet.android.ui.theme.commandLabel

const val TERMS_URL = "https://buccanet.com/terms"
const val PRIVACY_URL = "https://buccanet.com/privacy"

/** The line under onboarding's Start chatting, whose Terms of Use opens the terms in the browser. */
@Composable
fun TermsAgreement(modifier: Modifier = Modifier) {
    val link = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary))
    val text = buildAnnotatedString {
        append("By continuing you agree to the ")
        withLink(LinkAnnotation.Url(TERMS_URL, link)) { append("Terms of Use") }
        append(".")
    }
    Text(
        text,
        modifier.testTag("terms-agreement"),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Terms of Use and Privacy Policy, each opened in the browser. */
@Composable
fun LegalLinks(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        TextButton(onClick = { uri.openUri(TERMS_URL) }, modifier = Modifier.testTag("terms")) {
            Text(commandLabel("Terms of Use"))
        }
        TextButton(onClick = { uri.openUri(PRIVACY_URL) }, modifier = Modifier.testTag("privacy")) {
            Text(commandLabel("Privacy Policy"))
        }
    }
}
