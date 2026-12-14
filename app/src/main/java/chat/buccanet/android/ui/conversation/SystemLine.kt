package chat.buccanet.android.ui.conversation

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.Spacing
import chat.buccanet.android.ui.wallpaper.LocalRoomLook
import uniffi.buccanet_ffi.SystemEvent

private const val HOUR = 3_600
private const val DAY = 24 * HOUR

/** A disappearing time in words: 24 hours, 7 days, 90 days; a day or less reads in hours. */
@Composable
fun disappearingWords(secs: Int): String = when {
    secs > DAY && secs % DAY == 0 -> pluralStringResource(R.plurals.duration_days, secs / DAY, secs / DAY)
    else -> pluralStringResource(R.plurals.duration_hours, secs / HOUR, secs / HOUR)
}

/** This device's id, so the line of its own arrival reads "You joined". */
val LocalOwnDevice = staticCompositionLocalOf<String> { error("BuccanetApp provides this device's id") }

/** What happened to the room, in a sentence. */
@Composable
fun systemWords(event: SystemEvent): String = when (event) {
    is SystemEvent.MemberJoined -> if (event.deviceId == LocalOwnDevice.current) {
        stringResource(R.string.system_you_joined)
    } else {
        stringResource(R.string.system_joined, event.name)
    }

    is SystemEvent.MemberLeft -> stringResource(R.string.system_left, event.name)

    is SystemEvent.AdminAdded -> stringResource(R.string.system_admin_added, event.name)

    is SystemEvent.AdminRemoved -> stringResource(R.string.system_admin_removed, event.name)

    is SystemEvent.TitleChanged -> stringResource(R.string.system_title, event.title)

    SystemEvent.DescriptionChanged -> stringResource(R.string.system_description)

    SystemEvent.PhotoChanged -> stringResource(R.string.system_photo)

    is SystemEvent.AdminsOnly ->
        stringResource(if (event.on) R.string.system_admins_only_on else R.string.system_admins_only_off)

    is SystemEvent.Disappearing -> if (event.secs == 0u) {
        stringResource(R.string.system_disappearing_off)
    } else {
        stringResource(R.string.system_disappearing_on, disappearingWords(event.secs.toInt()))
    }

    is SystemEvent.HistorySharing ->
        stringResource(if (event.on) R.string.system_history_on else R.string.system_history_off)
}

/** What happened to the room, as a quiet centred line among the messages, apart from any author. */
@Composable
fun SystemLine(event: SystemEvent, time: String) {
    val colors = MaterialTheme.colorScheme
    val look = LocalRoomLook.current?.takeIf { it.onWallpaper }
    Box(Modifier.fillMaxWidth().padding(vertical = Spacing.S), contentAlignment = Alignment.Center) {
        Text(
            "${systemWords(event)} · $time",
            Modifier.background(look?.chip ?: colors.surfaceContainer, MaterialTheme.shapes.small)
                .padding(horizontal = Spacing.M, vertical = Spacing.XS).testTag("system-line"),
            style = MaterialTheme.typography.labelMedium,
            color = look?.onChip ?: colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
