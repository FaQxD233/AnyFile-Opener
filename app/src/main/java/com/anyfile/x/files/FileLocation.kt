package com.anyfile.x.files

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants

/** Where a file lives, for showing and copying: a file-system path when one can be derived. */
object FileLocation {

    private const val EXTERNAL_STORAGE = "com.android.externalstorage.documents"
    private const val DOWNLOADS = "com.android.providers.downloads.documents"
    private const val RAW_DOWNLOAD = "raw:"

    /** Where the system mounts files that an app serves by callbacks, such as cloud storage. */
    private const val APP_FUSE = "/mnt/appfuse/"
    private const val DELETED = " (deleted)"

    /** Shared storage as the system mounts it for itself. */
    private val USER_MOUNT = Regex("^/mnt/user/\\d+/")
    private val MEDIA_MOUNT = Regex("^/data/media/(\\d+)/")

    /** What the system tells about a file its provider has opened for this app. */
    data class OpenedFile(
        val path: String?,
        /** Epoch milliseconds. */
        val lastModified: Long?
    )

    /**
     * A path from the URI itself (file://, storage and download documents) or from the
     * provider's legacy `_data` column; null when neither tells one.
     */
    fun path(context: Context, uri: Uri, dataPath: String?): String? {
        if (uri.scheme == ContentResolver.SCHEME_FILE) return uri.path
        return documentPath(context, uri) ?: dataPath
    }

    /**
     * Opens [uri] and asks the system which file is behind it, for providers that keep the path
     * to themselves. The path may well be in a folder this app cannot enter. Null for streams.
     */
    fun openedFile(context: Context, uri: Uri): OpenedFile? = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { descriptor ->
            // Asks the descriptor, not the path: looking up a private path is denied.
            val stat = Os.fstat(descriptor.fileDescriptor)
            if (!OsConstants.S_ISREG(stat.st_mode)) return@use null
            OpenedFile(
                path = descriptorPath(Os.readlink("/proc/self/fd/${descriptor.fd}")),
                lastModified = stat.st_mtime.takeIf { it > 0 }?.times(1000)
            )
        }
    } catch (_: Exception) {
        null
    }

    /** The path a descriptor [link] stands for, as apps write it; null when no such file exists. */
    internal fun descriptorPath(link: String): String? {
        if (!link.startsWith("/") || link.startsWith(APP_FUSE) || link.endsWith(DELETED)) return null
        return link.replaceFirst(USER_MOUNT, "/storage/")
            .replaceFirst(MEDIA_MOUNT, "/storage/emulated/\$1/")
    }

    /** The URI in readable form. */
    fun readableUri(uri: Uri): String = Uri.decode(uri.toString())

    private fun documentPath(context: Context, uri: Uri): String? {
        val documentId = try {
            if (!DocumentsContract.isDocumentUri(context, uri)) return null
            DocumentsContract.getDocumentId(uri)
        } catch (_: Exception) {
            return null
        }
        return when (uri.authority) {
            EXTERNAL_STORAGE -> {
                // "primary:Download/a.bin", "1234-5678:Music/b.mp3" or "home:c.pdf".
                val root = documentId.substringBefore(':')
                val relative = documentId.substringAfter(':', "")
                @Suppress("DEPRECATION")
                val primary = Environment.getExternalStorageDirectory().path
                val base = when (root) {
                    "primary" -> primary
                    "home" -> "$primary/${Environment.DIRECTORY_DOCUMENTS}"
                    else -> "/storage/$root"
                }
                if (relative.isEmpty()) base else "$base/$relative"
            }
            DOWNLOADS -> documentId.takeIf { it.startsWith(RAW_DOWNLOAD) }?.removePrefix(RAW_DOWNLOAD)
            else -> null
        }
    }
}
