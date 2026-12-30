package com.g2806.androidutilities.apps

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.text.Collator
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** An app of this phone. */
data class LocalApp(val name: String, val packageName: String, val size: Long, val parts: Int)

/** One APK file to send. */
class Part(val name: String, val size: Long, val open: () -> InputStream)

/** The apps of this phone that have an icon and did not come with it. */
class LocalApps(private val context: Context) {
    private val packages get() = context.packageManager
    private val icons = LruCache<String, ImageBitmap>(300)

    suspend fun list(): List<LocalApp> = withContext(Dispatchers.IO) {
        val order = Collator.getInstance()
        packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 && it.packageName != context.packageName }
            .map { app -> files(app).let { f -> LocalApp(app.loadLabel(packages).toString(), app.packageName, f.sumOf(File::length), f.size) } }
            .sortedWith { a, b -> order.compare(a.name, b.name) }
    }

    /** Its base APK and its splits. Throws when it has just been uninstalled. */
    fun parts(packageName: String): List<Part> {
        val app = try { packages.getApplicationInfo(packageName, 0) } catch (e: PackageManager.NameNotFoundException) { throw IOException(e) }
        return files(app).map { f -> Part(f.name, f.length()) { f.inputStream() } }
    }

    private fun files(app: ApplicationInfo) = (listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).map(::File)

    /** The app's name when this phone has the app, else null. */
    fun label(packageName: String): String? = try {
        packages.getApplicationInfo(packageName, PackageManager.MATCH_DISABLED_COMPONENTS).loadLabel(packages).toString().takeIf { it != packageName }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** The app's icon when this phone has the app, else null. */
    suspend fun icon(packageName: String): ImageBitmap? = icons[packageName] ?: withContext(Dispatchers.IO) {
        try {
            packages.getApplicationIcon(packageName).toBitmap(ICON, ICON).asImageBitmap().also { icons.put(packageName, it) }
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }

    private companion object { const val ICON = 128 }
}

/** What a picked file holds; [copy] is a temporary file to delete afterwards. */
class Picked(val parts: List<Part>, val copy: File?)

/**
 * A picked .apk, or an .apks as this app saves them (a zip with all the pieces of an app). An install needs the sizes
 * first, so a zip, or a source that does not know its size, is copied.
 */
fun ContentResolver.picked(uri: Uri, cache: File): Picked {
    val (name, size) = nameAndSize(uri, "app.apk")
    fun open() = openInputStream(uri) ?: throw IOException("The file could not be opened.")
    val set = name.endsWith(".apks", ignoreCase = true)
    if (size > 0 && !set) return Picked(listOf(Part(name, size, ::open)), null)
    val copy = File.createTempFile("picked", ".apk", cache)
    try {
        open().use { i -> copy.outputStream().use(i::copyTo) }
        if (!set) return Picked(listOf(Part(name, copy.length()) { copy.inputStream() }), copy)
        val zip = ZipFile(copy)
        val parts = zip.entries().asSequence().filter { it.name.endsWith(".apk") }.map { e -> Part(e.name.substringAfterLast('/'), e.size) { zip.getInputStream(e) } }.toList()
        if (parts.isEmpty()) throw IOException("$name: no APK inside")
        return Picked(parts, copy)
    } catch (e: IOException) {
        copy.delete()
        throw e
    }
}

/**
 * Saves an app in Download/Android Utilities: one piece as an .apk, several as an .apks (a zip) that this app installs.
 * [write] puts the piece of that number in the stream. Nothing is left when it fails.
 */
fun Context.saveApk(name: String, version: String, parts: List<Pair<String, Long>>, write: (Int, OutputStream) -> Unit) {
    val title = listOf(name, version).filter(String::isNotEmpty).joinToString(" ").replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
    val file = title + if (parts.size == 1) ".apk" else ".apks"
    saveFile(file, "application/octet-stream", FOLDER) { out ->
        if (parts.size == 1) write(0, out)
        else ZipOutputStream(out).use { zip ->
            // The pieces are compressed already.
            zip.setLevel(Deflater.NO_COMPRESSION)
            parts.forEachIndexed { i, (part, _) ->
                zip.putNextEntry(ZipEntry(part))
                write(i, zip)
                zip.closeEntry()
            }
        }
    }
}

private const val FOLDER = "Android Utilities"

/** Writes a file in Download (or Movies for a video), under a subfolder. Before Android 10, in the app's own folder. */
fun Context.saveFile(
    name: String, mime: String, folder: String = FOLDER,
    place: String = if (mime.startsWith("video/")) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_DOWNLOADS,
    write: (OutputStream) -> Unit,
) {
    val video = place == Environment.DIRECTORY_MOVIES
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        val target = generateSequence(1) { it + 1 }.map { File(getExternalFilesDir(place), if (it == 1) name else "${name.take(dot)} ($it)${name.drop(dot)}") }.first { !it.exists() }
        try { target.outputStream().use(write) } catch (e: Exception) { target.delete(); throw e }
        return
    }
    val collection = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
    val uri = contentResolver.insert(collection, ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.MIME_TYPE, mime)
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$place/$folder")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }) ?: throw IOException(name)
    try {
        (contentResolver.openOutputStream(uri) ?: throw IOException(name)).use(write)
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        contentResolver.delete(uri, null, null)
        throw e
    }
}

/** The name and size the picker gives of a file; the size is -1 when it does not know. */
fun ContentResolver.nameAndSize(uri: Uri, otherwise: String = "file"): Pair<String, Long> =
    query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
        if (c.moveToFirst()) (c.getString(0) ?: otherwise) to (if (c.isNull(1)) -1L else c.getLong(1)) else null
    } ?: (otherwise to -1L)
