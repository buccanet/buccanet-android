package chat.buccanet.android.media

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager

/** The outputs that mean the person listens on headphones, where the earpiece never takes over. */
private val Headphones = setOf(
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_BLE_HEADSET,
)

/**
 * Follows the proximity sensor while a voice message plays: with the phone at the ear, the sound moves to the earpiece
 * and the screen goes dark; away from the ear, both come back. Headphones keep the sound and nothing switches.
 * [onNear] tells the player to change its audio for the earpiece or the loudspeaker.
 */
class Earpiece(context: Context, private val onNear: (Boolean) -> Unit) : SensorEventListener {
    private val sensors = context.getSystemService(SensorManager::class.java)
    private val audio = context.getSystemService(AudioManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val sensor: Sensor? = sensors?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    private var screenOff: PowerManager.WakeLock? = null
    private var listening = false
    private var near = false

    /** Starts following the sensor, while a voice message plays. */
    fun start() {
        val proximity = sensor ?: return
        if (listening) return
        listening = sensors.registerListener(this, proximity, SensorManager.SENSOR_DELAY_NORMAL)
    }

    /** Stops following the sensor and gives the sound back to the loudspeaker and the screen back to the person. */
    fun stop() {
        if (listening) sensors.unregisterListener(this)
        listening = false
        if (near) moveTo(false)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val proximity = sensor ?: return
        val close = event.values.firstOrNull()?.let { it < proximity.maximumRange } ?: false
        if (close == near) return
        if (close && headphones()) return
        moveTo(close)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun headphones(): Boolean = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in Headphones }

    private fun moveTo(ear: Boolean) {
        near = ear
        if (ear) toEarpiece() else toSpeaker()
        holdScreenOff(ear)
        onNear(ear)
    }

    private fun toEarpiece() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.availableCommunicationDevices.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                ?.let(audio::setCommunicationDevice)
        } else {
            audio.mode = AudioManager.MODE_IN_COMMUNICATION
            @Suppress("DEPRECATION")
            audio.isSpeakerphoneOn = false
        }
    }

    private fun toSpeaker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.clearCommunicationDevice()
        } else {
            audio.mode = AudioManager.MODE_NORMAL
        }
    }

    /** Darkens the screen while the phone is at the ear, so a cheek touches nothing. Needs WAKE_LOCK. */
    private fun holdScreenOff(hold: Boolean) {
        if (!hold) {
            screenOff?.takeIf { it.isHeld }?.release()
            screenOff = null
            return
        }
        if (!power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) return
        screenOff = power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "buccanet:voice").apply {
            setReferenceCounted(false)
            acquire(MAX_EAR_MS)
        }
    }

    private companion object {
        /** The longest a voice message keeps the screen dark, past which the lock lets go by itself. */
        const val MAX_EAR_MS = 30 * 60 * 1000L
    }
}
