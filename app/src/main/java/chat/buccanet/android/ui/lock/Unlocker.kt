package chat.buccanet.android.ui.lock

import androidx.activity.compose.LocalActivity
import uniffi.buccanet_ffi.RoomInfo
import chat.buccanet.android.Session
import android.app.Activity
import android.view.WindowManager
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import chat.buccanet.android.R
import chat.buccanet.android.ui.theme.ActionButton
import chat.buccanet.android.ui.theme.Spacing
import kotlin.coroutines.resume
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Fingerprint or face, or the phone's PIN, pattern or password when there is no biometric. */
private const val ALLOWED = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

/**
 * Locks a room, or unlocks it. Locking needs the phone's own unlock to be set, and unlocking asks for it first.
 */
suspend fun Unlocker.toggleLock(session: Session, room: RoomInfo) {
    if (!available()) {
        session.notify(R.string.lock_needs_screen_lock)
        return
    }
    if (room.locked && !confirm()) return
    session.organizer.lock(room.roomId, !room.locked)
}

/** Asks for the phone's own unlock, through BiometricPrompt, before a locked room shows. */
class Unlocker(private val activity: FragmentActivity) {
    /** True when the phone has a screen lock or a biometric the prompt can ask for. */
    fun available(): Boolean =
        BiometricManager.from(activity).canAuthenticate(ALLOWED) == BiometricManager.BIOMETRIC_SUCCESS

    /** True once the person passed the phone's unlock; false when they cancelled or it failed. */
    suspend fun confirm(): Boolean = suspendCancellableCoroutine { done ->
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (done.isActive) done.resume(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (done.isActive) done.resume(false)
            }
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_prompt_title))
            .setSubtitle(activity.getString(R.string.lock_prompt_body))
            .setAllowedAuthenticators(ALLOWED)
            .build()
        prompt.authenticate(info)
        done.invokeOnCancellation { prompt.cancelAuthentication() }
    }
}

/** The unlocker of the app's activity, which a dialog's own context does not reach, so it comes from LocalActivity. */
@Composable
fun rememberUnlocker(): Unlocker {
    val activity = LocalActivity.current as FragmentActivity
    return remember(activity) { Unlocker(activity) }
}

/**
 * A locked room before the phone's unlock: no message shows, the prompt opens at once, and Unlock asks again after a
 * cancel. The screen stays out of screenshots and of the recent apps while the room is locked.
 */
@Composable
fun LockedRoom(onBack: () -> Unit, onUnlocked: () -> Unit) {
    val unlocker = rememberUnlocker()
    val ask = suspend { if (unlocker.confirm()) onUnlocked() }
    LaunchedEffect(Unit) { ask() }
    IconButton(
        onClick = onBack,
        modifier = Modifier.windowInsetsPadding(TopAppBarDefaults.windowInsets).padding(Spacing.XS),
    ) {
        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.conversation_back))
    }
    Column(
        Modifier.fillMaxSize().padding(Spacing.XXL).testTag("locked-room"),
        verticalArrangement = Arrangement.spacedBy(Spacing.L, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(painterResource(R.drawable.ic_lock), null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(R.string.lock_room_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.lock_room_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        val scope = rememberCoroutineScope()
        ActionButton(onClick = { scope.launch { ask() } }, modifier = Modifier.testTag("unlock")) {
            Text(stringResource(R.string.lock_unlock))
        }
    }
}

/** Keeps the window out of screenshots and of the recent apps' thumbnails while [secure] holds. */
@Composable
fun SecureWindow(secure: Boolean) {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(secure) {
        if (secure) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
