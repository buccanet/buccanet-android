package chat.buccanet.android.ui.viewer

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.AttachmentKind
import uniffi.buccanet_ffi.AttachmentView

/** The folder of Pictures or Movies where saved media go. */
private const val SAVED_FOLDER = "Buccanet"

/** Where a saved attachment lands: Pictures for photos, Movies for videos. */
private fun AttachmentView.collection(): String =
    if (kind == AttachmentKind.VIDEO) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES

/** True when the phone keeps media in the shared collections without the storage permission, from Android 10. */
val savesWithoutPermission: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

/**
 * Offers an attachment to another app through the system's share sheet. The file goes through the app's FileProvider
 * with a read grant, so no other file of the app is reachable.
 */
fun share(context: Context, attachment: AttachmentView, file: File, title: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType(attachment.mime)
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/**
 * Saves an attachment to Pictures/Buccanet or Movies/Buccanet. From Android 10 the file goes through MediaStore and
 * shows in the gallery once written whole; on Android 9 it is written in the shared folder, which needs the storage
 * permission the viewer asks for first, and the media scanner announces it. Returns the folder it went to.
 */
suspend fun save(context: Context, attachment: AttachmentView, file: File): String = withContext(Dispatchers.IO) {
    val folder = "${attachment.collection()}/$SAVED_FOLDER"
    if (savesWithoutPermission) {
        saveToStore(context, attachment, file, folder)
    } else {
        saveToFolder(
            context,
            attachment,
            file,
        )
    }
    folder
}

private fun saveToStore(context: Context, attachment: AttachmentView, file: File, folder: String) {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, attachment.name ?: file.name)
        put(MediaStore.MediaColumns.MIME_TYPE, attachment.mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val collection = if (attachment.kind == AttachmentKind.VIDEO) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    } else {
        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }
    val uri = resolver.insert(collection, values) ?: error("the gallery refused the file")
    resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
        ?: error("the gallery gave no place to write")
    values.clear()
    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
    resolver.update(uri, values, null, null)
}

@Suppress("DEPRECATION")
private fun saveToFolder(context: Context, attachment: AttachmentView, file: File) {
    val shared = File(Environment.getExternalStoragePublicDirectory(attachment.collection()), SAVED_FOLDER)
    shared.mkdirs()
    val target = File(shared, attachment.name ?: file.name)
    file.copyTo(target, overwrite = true)
    MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf(attachment.mime), null)
}
