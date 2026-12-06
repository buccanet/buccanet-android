package chat.buccanet.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.io.FileOutputStream
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** The device blob holds the MLS keys: it is sealed with an AES key that never leaves the Android Keystore. */
class SecureStore(context: Context) {
    private val file = File(context.filesDir, "device.bin")

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    @Synchronized
    fun save(state: ByteArray) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val sealed = cipher.iv + cipher.doFinal(state)
        // The blob reaches the disk before it replaces the old one, so a sudden stop leaves
        // either the old blob or the new one, never an empty file.
        val tmp = File(file.parentFile, "device.bin.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(sealed)
            out.fd.sync()
        }
        tmp.renameTo(file)
    }

    /** Sets aside the blob of a device the relay forgot, keeping the newest archives only. */
    @Synchronized
    fun archive() {
        val folder = file.parentFile ?: return
        if (!file.exists()) return
        file.renameTo(File(folder, "$ARCHIVE_PREFIX${System.currentTimeMillis()}.bin"))
        folder.listFiles { candidate -> candidate.name.startsWith(ARCHIVE_PREFIX) }
            ?.sortedByDescending { it.name }
            ?.drop(ARCHIVES_KEPT)
            ?.forEach { it.delete() }
    }

    /** Erases the device: its blob, the archives of forgotten devices, and the Keystore key that sealed them. */
    @Synchronized
    fun erase() {
        val folder = file.parentFile ?: return
        folder.listFiles { candidate -> candidate.name.startsWith("device") }?.forEach { it.delete() }
        KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(ALIAS)
    }

    @Synchronized
    fun load(): ByteArray? {
        if (!file.exists()) return null
        val sealed = file.readBytes()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, sealed, 0, IV_BYTES))
        return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "buccanet-device"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val ARCHIVE_PREFIX = "device-forgotten-"
        const val ARCHIVES_KEPT = 3
    }
}
