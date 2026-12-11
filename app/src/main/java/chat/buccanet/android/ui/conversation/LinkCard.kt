package chat.buccanet.android.ui.conversation

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import uniffi.buccanet_ffi.LinkPreview

/**
 * A link's preview: its picture, title, description and site. In a bubble a tap opens the link; over the composer the
 * cross takes the preview off and leaves the link in the text.
 */
@Composable
fun LinkCard(preview: LinkPreview, ink: Color, modifier: Modifier = Modifier, onRemove: (() -> Unit)? = null) {
    val opener = LocalUriHandler.current
    val picture = remember(preview.thumbnail) {
        preview.thumbnail.takeIf { it.isNotEmpty() }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    }
    Row(
        modifier.clip(MaterialTheme.shapes.small).background(ink.copy(alpha = 0.08f))
            .clickable(enabled = onRemove == null) { runCatching { opener.openUri(preview.url) } }.testTag("link-card"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.S),
    ) {
        picture?.let { Image(it.asImageBitmap(), null, Modifier.size(56.dp), contentScale = ContentScale.Crop) }
        Column(
            Modifier.weight(1f).padding(vertical = Spacing.XS, horizontal = if (picture == null) Spacing.S else 0.dp),
        ) {
            preview.title?.let {
                Text(
                    it,
                    color = ink,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            preview.description?.let {
                Text(
                    it,
                    color = ink.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                site(preview.url),
                color = ink.copy(alpha = 0.6f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
            )
        }
        if (onRemove != null) {
            IconButton(onClick = onRemove, modifier = Modifier.testTag("link-card-remove")) {
                Icon(painterResource(R.drawable.ic_close), stringResource(R.string.link_preview_remove))
            }
        }
    }
}

/** The site of a link, as its card names it. */
fun site(url: String): String = runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull() ?: url
