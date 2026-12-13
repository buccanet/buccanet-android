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
import javax.crypto.spec.SecretKeySpec

/**
 * The device blob holds the MLS keys. It is sealed with a data key of its own, and the data key is sealed with an AES
 * key that never leaves the Android Keystore. Both sit in one file, replaced in one rename. The data key stays
 * unwrapped in memory while the app runs, so a save is one AES pass in the app instead of a Keystore operation over
 * the whole blob, and the core saves several times for each message.
 */
class SecureStore(context: Context) {
    private val folder = context.filesDir
    private val file = File(folder, "device-state.bin")

    /** The blob of an earlier version, sealed with the Keystore key itself: read once, then replaced. */
    private val sealedByKeystore = File(folder, "device.bin")

    /** The data key, and the same key as the Keystore sealed it, written at the head of every blob. */
    private class DataKey(val key: SecretKey, val wrapped: ByteArray)

    private var data: DataKey? = null

    @Synchronized
    fun save(state: ByteArray) {
        val data = data ?: newDataKey().also { data = it }
        val sealed = traced("Buccanet seal") { data.wrapped + seal(data.key, state) }
        // The blob reaches the disk before it replaces the old one, so a sudden stop leaves
        // either the old blob or the new one, never an empty file.
        val tmp = File(folder, "device-state.bin.tmp")
        FileOutputStream(tmp).use { out ->
            traced("Buccanet write") { out.write(sealed) }
            traced("Buccanet sync") { out.fd.sync() }
        }
        tmp.renameTo(file)
        if (sealedByKeystore.exists()) sealedByKeystore.delete()
    }

    @Synchronized
    fun load(): ByteArray? = when {
        file.exists() -> openWithDataKey(file.readBytes())
        sealedByKeystore.exists() -> open(keystoreKey(), sealedByKeystore.readBytes())
        else -> null
    }

    /** Sets aside the blob of a device the relay forgot, keeping the newest archives only. */
    @Synchronized
    fun archive() {
        val current = listOf(file, sealedByKeystore).firstOrNull { it.exists() } ?: return
        current.renameTo(File(folder, "$ARCHIVE_PREFIX${System.currentTimeMillis()}.bin"))
        data = null
        folder.listFiles { candidate -> candidate.name.startsWith(ARCHIVE_PREFIX) }
            ?.sortedByDescending { it.name }
            ?.drop(ARCHIVES_KEPT)
            ?.forEach { it.delete() }
    }

    /** Erases the device: its blob, the archives of forgotten devices, and the Keystore key that sealed them. */
    @Synchronized
    fun erase() {
        folder.listFiles { candidate -> candidate.name.startsWith("device") }?.forEach { it.delete() }
        data = null
        KeyStore.getInstance(KEYSTORE).apply { load(null) }.deleteEntry(ALIAS)
    }

    private fun openWithDataKey(sealed: ByteArray): ByteArray {
        val wrapped = sealed.copyOfRange(0, WRAPPED_BYTES)
        val key = SecretKeySpec(open(keystoreKey(), wrapped), DATA_KEY_ALGORITHM)
        data = DataKey(key, wrapped)
        return open(key, sealed.copyOfRange(WRAPPED_BYTES, sealed.size))
    }

    private fun newDataKey(): DataKey {
        val key = KeyGenerator.getInstance(DATA_KEY_ALGORITHM).apply { init(DATA_KEY_BITS) }.generateKey()
        return DataKey(key, seal(keystoreKey(), key.encoded))
    }

    private fun keystoreKey(): SecretKey {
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

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "buccanet-device"
        const val DATA_KEY_ALGORITHM = "AES"
        const val DATA_KEY_BITS = 256
        const val ARCHIVE_PREFIX = "device-forgotten-"
        const val ARCHIVES_KEPT = 3

        /** The data key as the Keystore sealed it: its nonce, the 32 bytes of the key, and the tag. */
        const val WRAPPED_BYTES = IV_BYTES + DATA_KEY_BITS / 8 + TAG_BITS / 8
    }
}

private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val IV_BYTES = 12
private const val TAG_BITS = 128

/** Seals [plain] with AES-GCM under a fresh random nonce the cipher picks, written ahead of the sealed bytes. */
private fun seal(key: SecretKey, plain: ByteArray): ByteArray {
    val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key) }
    return cipher.iv + cipher.doFinal(plain)
}

/** Opens what [seal] sealed, nonce first. */
private fun open(key: SecretKey, sealed: ByteArray): ByteArray {
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 0, IV_BYTES))
    return cipher.doFinal(sealed, IV_BYTES, sealed.size - IV_BYTES)
}
