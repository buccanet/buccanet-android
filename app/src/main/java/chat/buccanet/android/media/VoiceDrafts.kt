package chat.buccanet.android.media

import android.content.Context
import android.util.Base64
import java.io.File
import org.json.JSONObject

/** How long a voice draft nobody came back to stays on the phone. */
private const val KEPT_MS = 7L * 24 * 60 * 60 * 1000

/** The folder of filesDir that holds the voice drafts, one folder per room. */
private const val FOLDER = "voice-drafts"
private const val META = "draft.json"

/**
 * The voice message a person recorded in a room and left unsent, kept with its room on this phone until it is sent
 * or thrown away: its file, length, waveform and type. A draft nobody came back to for a week goes.
 */
class VoiceDrafts(context: Context) {
    private val root = File(context.filesDir, FOLDER)

    init {
        forgetOld(System.currentTimeMillis())
    }

    private fun folder(roomId: String) = File(root, roomId.filter { it.isLetterOrDigit() || it == '-' })

    /** Keeps a take as the room's draft, moving its file out of the cache. */
    fun save(roomId: String, take: VoiceTake) {
        val folder = folder(roomId).apply { mkdirs() }
        val kept = File(folder, "take.${take.file.extension}")
        // A draft restored and left again already sits in its folder; any other take replaces what was there.
        if (take.file.absoluteFile != kept.absoluteFile) {
            folder.listFiles()?.forEach { it.delete() }
            if (!take.file.renameTo(kept)) {
                take.file.copyTo(kept, overwrite = true)
                take.file.delete()
            }
        }
        val meta = JSONObject()
            .put("file", kept.name)
            .put("durationMs", take.durationMs)
            .put("mime", take.mime)
            .put("waveform", Base64.encodeToString(take.waveform, Base64.NO_WRAP))
            .put("savedAt", System.currentTimeMillis())
        File(folder, META).writeText(meta.toString())
    }

    /** The room's draft, or null when it has none or its file is gone. */
    fun load(roomId: String): VoiceTake? {
        val folder = folder(roomId)
        val meta = runCatching { JSONObject(File(folder, META).readText()) }.getOrNull() ?: return null
        val file = File(folder, meta.optString("file")).takeIf { it.exists() } ?: return null
        val waveform = Base64.decode(meta.optString("waveform"), Base64.NO_WRAP)
        return VoiceTake(file, meta.optLong("durationMs"), waveform, meta.optString("mime"))
    }

    /**
     * The draft was sent or thrown away. Only its record goes here: a sent take's file is read and deleted by the
     * sending, a thrown away one by the composer, and a folder left without a record goes at the next start.
     */
    fun clear(roomId: String) {
        File(folder(roomId), META).delete()
    }

    private fun forgetOld(now: Long) {
        root.listFiles()?.forEach { folder ->
            val saved = runCatching { JSONObject(File(folder, META).readText()).optLong("savedAt") }.getOrDefault(0L)
            if (now - saved > KEPT_MS) folder.deleteRecursively()
        }
    }
}
