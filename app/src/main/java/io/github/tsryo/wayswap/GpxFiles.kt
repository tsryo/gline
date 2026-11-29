package io.github.tsryo.wayswap

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException

/** An installed app that opens GPX files, as "Open in…" lists it. */
data class GpxApp(val label: String, val packageName: String, val activityName: String, val mimeType: String)

/** Route files in from other apps; GPX files out to them, the share sheet, or Downloads. */
object GpxFiles {
    private const val GPX_MIME = "application/gpx+xml"

    // Types GPX files commonly arrive as; an app's file filter may list any of them.
    private val VIEW_MIMES = listOf(GPX_MIME, "application/octet-stream", "application/xml", "text/xml")

    /** Route files are small; anything bigger than this isn't one. */
    private const val MAX_INCOMING_BYTES = 50 * 1024 * 1024

    /** Reads a file another app opened or shared with us: its bytes and its name, if it has one. */
    fun readIncoming(context: Context, uri: Uri): Pair<ByteArray, String?> {
        val resolver = context.contentResolver
        val name = displayName(resolver, uri)
        val bytes = try {
            resolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    if (out.size() > MAX_INCOMING_BYTES) throw ConversionException("That file is over 50 MB, too big to be a route.")
                }
                out.toByteArray()
            }
        } catch (e: IOException) {
            throw ConversionException("Couldn't read the file: ${e.message}")
        } catch (_: SecurityException) {
            throw ConversionException("The other app didn't let WaySwap read that file. Try sharing it instead.")
        } ?: throw ConversionException("Couldn't read the file.")
        return bytes to name
    }

    private fun displayName(resolver: ContentResolver, uri: Uri): String? =
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')

    /** The installed apps that open GPX files, by name, leaving out WaySwap itself. */
    fun gpxApps(context: Context): List<GpxApp> {
        val pm = context.packageManager
        val probe = Uri.parse("content://${context.packageName}.files/gpx/route.gpx")
        return VIEW_MIMES
            .flatMap { mime ->
                pm.queryIntentActivities(viewIntent(probe, mime), PackageManager.MATCH_DEFAULT_ONLY).map { it to mime }
            }
            .filter { (info, _) -> info.activityInfo.packageName != context.packageName }
            .distinctBy { (info, _) -> info.activityInfo.packageName }
            .map { (info, mime) -> GpxApp(info.loadLabel(pm).toString(), info.activityInfo.packageName, info.activityInfo.name, mime) }
            .sortedBy { it.label.lowercase() }
    }

    /** Opens the GPX in [app]; returns a message for the person if that failed. */
    fun openIn(context: Context, conversion: Conversion, app: GpxApp): String? {
        val intent = viewIntent(cacheUri(context, conversion), app.mimeType).setClassName(app.packageName, app.activityName)
        return try {
            context.startActivity(intent)
            null
        } catch (_: ActivityNotFoundException) {
            "${app.label} didn't open. Pick another app, or use Save."
        } catch (_: SecurityException) {
            "${app.label} didn't open. Pick another app, or use Save."
        }
    }

    fun share(context: Context, conversion: Conversion) {
        val uri = cacheUri(context, conversion)
        val send = Intent(Intent.ACTION_SEND)
            .setType(GPX_MIME)
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, conversion.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share GPX"))
    }

    /** Writes to Downloads/WaySwap, where other apps' own import pickers can find it. */
    fun saveToDownloads(context: Context, conversion: Conversion): String {
        val resolver = context.contentResolver
        val folder = "${Environment.DIRECTORY_DOWNLOADS}/WaySwap"
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, conversion.fileName)
            put(MediaStore.Downloads.MIME_TYPE, GPX_MIME)
            put(MediaStore.Downloads.RELATIVE_PATH, folder)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("Couldn't create the file in Downloads")
        resolver.openOutputStream(uri)?.use { it.write(conversion.gpx.toByteArray()) }
            ?: throw IOException("Couldn't write the file in Downloads")
        resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        return "Saved to $folder/${conversion.fileName}"
    }

    private fun viewIntent(uri: Uri, mime: String) =
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** The GPX as a file other apps can read through our FileProvider. */
    private fun cacheUri(context: Context, conversion: Conversion): Uri {
        val dir = File(context.cacheDir, "gpx").apply { mkdirs() }
        dir.listFiles()?.filter { it.name != conversion.fileName }?.forEach { it.delete() }
        val file = File(dir, conversion.fileName)
        file.writeText(conversion.gpx)
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }
}
