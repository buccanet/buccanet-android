package chat.buccanet.android

import android.Manifest
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import chat.buccanet.android.media.RecorderState
import chat.buccanet.android.ui.theme.BuccanetTheme
import chat.buccanet.android.ui.theme.Preset
import chat.buccanet.android.ui.voice.VoiceComposing
import chat.buccanet.android.ui.voice.VoiceNotice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Another app taking the audio while a voice message records, as a call does: the recording pauses, its timer stops,
 * and the notice says why.
 */
@RunWith(AndroidJUnit4::class)
class VoiceFocusUiTest {
    @get:Rule
    val compose = createComposeRule()

    @get:Rule
    val microphone: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.RECORD_AUDIO)

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun anotherAppTakingTheAudioPausesTheRecordingWithItsNotice() {
        lateinit var voice: VoiceComposing
        compose.setContent {
            val scope = rememberCoroutineScope()
            voice = remember { VoiceComposing(context, scope) }
            BuccanetTheme(Preset.EVERYDAY) { VoiceNotice(voice) }
        }
        compose.runOnIdle { assertTrue("the microphone opens", voice.begin()) }
        compose.waitUntil(5_000) { voice.recorder.elapsedMs.value > 600 }

        val audio = context.getSystemService(AudioManager::class.java)
        val call = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).build())
            .build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(call))

        compose.waitUntil(5_000) { voice.recorder.state.value == RecorderState.PAUSED }
        compose.onNodeWithTag("voice-interrupted").assertIsDisplayed()
        val stopped = voice.recorder.elapsedMs.value
        Thread.sleep(1_200)
        assertEquals("the timer stops while paused", stopped, voice.recorder.elapsedMs.value)

        audio.abandonAudioFocusRequest(call)
        compose.runOnIdle { voice.cancel() }
    }
}
