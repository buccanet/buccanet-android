package chat.buccanet.android

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Decoded photos kept in memory; a photo id is the hash of its image, so a cached bitmap stays right. */
private const val CACHED_PHOTOS = 64

/**
 * Profile photos: this device's own, set and removed from the profile screen, and the photos of
 * members and contacts, each decoded once and kept by its id.
 */
class Photos internal constructor(private val session: Session) {
    private val state get() = session.mutable
    private val cache = LruCache<String, Bitmap>(CACHED_PHOTOS)
    private val loading = Mutex()

    /** The bitmap of a photo already decoded, for the first frame of an avatar. */
    fun cached(id: String): Bitmap? = cache.get(id)

    /** The bitmap of a photo, or null when this device does not hold its image. */
    suspend fun bitmap(id: String): Bitmap? = loading.withLock {
        cache.get(id)?.let { return@withLock it }
        val instance = session.client ?: return@withLock null
        val bytes = session.core { instance.photo(id) } ?: return@withLock null
        val decoded = withContext(Dispatchers.Default) { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }
        decoded?.also { cache.put(id, it) }
    }

    suspend fun refreshOwn() {
        val instance = session.client ?: return
        val own = session.core { instance.ownPhoto() }
        state.update { it.copy(ownPhoto = own) }
    }

    /** Makes a picked image this device's photo; it reaches every room of the device. */
    suspend fun choose(resolver: ContentResolver, picked: Uri) {
        val instance = session.client ?: return
        val bytes = withContext(Dispatchers.IO) { encodePhoto(resolver, picked) }
        val id = session.core { instance.setPhoto(bytes) }
        state.update { it.copy(ownPhoto = id) }
        session.refreshRooms()
    }

    suspend fun remove() {
        val instance = session.client ?: return
        session.core { instance.removePhoto() }
        state.update { it.copy(ownPhoto = null) }
        session.refreshRooms()
    }
}
