package chat.buccanet.android

import android.graphics.BitmapFactory
import chat.buccanet.android.media.thumbnail
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import uniffi.buccanet_ffi.LinkPreview

/** How much of a page and of its picture the preview reads at most, and how long it waits. */
private const val PAGE_BYTES = 256 * 1024
private const val PICTURE_BYTES = 2 * 1024 * 1024
private const val TIMEOUT_MS = 6_000

/** What a page says of itself in its Open Graph tags, or its title. */
data class PageFacts(val title: String?, val description: String?, val image: String?)

private val Meta = Regex("""<meta\s+[^>]*>""", RegexOption.IGNORE_CASE)
private val Title = Regex("""<title[^>]*>([^<]*)</title>""", RegexOption.IGNORE_CASE)

private fun attribute(tag: String, name: String): String? =
    Regex("""$name\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE).find(tag)?.groupValues?.get(1)

/** Reads og:title, og:description and og:image from a page's head, falling back on its title element. */
fun pageFacts(html: String): PageFacts {
    val tags = Meta.findAll(html).map { it.value }.toList()
    fun og(key: String) = tags.firstOrNull { tag ->
        val name = attribute(tag, "property") ?: attribute(tag, "name")
        name.equals("og:$key", ignoreCase = true)
    }?.let { attribute(it, "content") }?.let(::unescape)?.trim()?.takeIf { it.isNotEmpty() }
    val title =
        og("title") ?: Title.find(html)?.groupValues?.get(1)?.let(::unescape)?.trim()?.takeIf { it.isNotEmpty() }
    return PageFacts(title, og("description"), og("image"))
}

private fun unescape(text: String) =
    text.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">")

/**
 * Reads a link's page from this phone and makes its preview: title, description and a thumbnail of 8 KB at most.
 * Null when the page gives nothing to show. It runs only when the person allowed link previews.
 */
suspend fun fetchPreview(url: String): LinkPreview? = withContext(Dispatchers.IO) {
    val html =
        runCatching { read(url, PAGE_BYTES, "text/html") }.getOrNull()?.toString(Charsets.UTF_8)
            ?: return@withContext null
    val facts = pageFacts(html)
    if (facts.title == null && facts.description == null) return@withContext null
    val picture = facts.image?.let { runCatching { URL(URL(url), it).toString() }.getOrNull() }
        ?.let { runCatching { read(it, PICTURE_BYTES, "image/") }.getOrNull() }
        ?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
    LinkPreview(url, facts.title, facts.description, picture?.let(::thumbnail) ?: ByteArray(0))
}

/** At most [limit] bytes of a stream, read in chunks; Android 9 has no readNBytes. */
private fun upTo(stream: java.io.InputStream, limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val chunk = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val read = stream.read(chunk, 0, minOf(chunk.size, limit - out.size()))
        if (read < 0) break
        out.write(chunk, 0, read)
    }
    return out.toByteArray()
}

/** The first [limit] bytes of an https or http address whose type starts with [type]. */
private fun read(address: String, limit: Int, type: String): ByteArray? {
    val connection = URL(address).openConnection() as HttpURLConnection
    connection.connectTimeout = TIMEOUT_MS
    connection.readTimeout = TIMEOUT_MS
    connection.instanceFollowRedirects = true
    return try {
        if (connection.responseCode !in 200..299) return null
        if (connection.contentType?.startsWith(type, ignoreCase = true) != true) return null
        connection.inputStream.use { stream -> upTo(stream, limit) }
    } finally {
        connection.disconnect()
    }
}
