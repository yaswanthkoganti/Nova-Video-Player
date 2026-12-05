package com.nova.player.data

import android.os.Environment
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Media repository - scans device storage for videos
 */
class MediaRepo {
    data class VideoItem(
        val id: String,
        val path: String,
        val title: String,
        val duration: Long = -1L,
        val fileSize: Long = -1L,
        val width: Int = -1,
        val height: Int = -1,
        val fileModifiedTime: Long = 0L,
        val isExternalStorageContent: Boolean = false,
        val folderPath: String = "",
        val filename: String = ""
    )

    companion object {
        // Common external storage locations
        const val EXTERNAL_STORAGE_PATH = Environment.getExternalStorageDirectory().absolutePath
        const val DOWNLOADS_PATH = File(Environment.getExternalStorageDirectory(), "Downloads").absolutePath

        val COMMON_VIDEO_EXTENSIONS = setOf(".mp4", ".webm", ".mkv", ".mov", ".avi", ".wmv", ".flv", ".m4v")
        val SUPPORTED_MIME_TYPES = setOf(
            "video/mp4", "video/webm", "video/x-matroska", "video/quicktime", "video/x-msvideo"
        )
    }

    private var knownFolders = mutableSetOf<String>()

    init {
        // Pre-populate common folders
        updateKnownFolders()
    }

    suspend fun scanLibrary(): List<VideoItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<VideoItem>()

        // Scan known folders first
        for (folder in knownFolders) {
            scanFolderRecursive(folder, results)
        }

        // Also scan raw External Storage if not already scanned
        if (!knownFolders.contains(EXTERNAL_STORAGE_PATH)) {
            scanFolderRecursive(EXTERNAL_STORAGE_PATH, results)
        }

        sortByFilename(results)
    }

    suspend fun scanFolderRecursive(folderPath: String, results: MutableList<VideoItem>) {
        val folder = File(folderPath)

        if (!folder.exists() || !folder.isDirectory) return

        val files = folder.listFiles()?.filter { it.isFile } ?: return

        for (file in files) {
            val extension = file.extension.lowercase()

            if (COMMON_VIDEO_EXTENSIONS.contains(extension)) {
                try {
                    val videoItem = buildVideoItem(file)
                    results.add(videoItem)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else {
                // Recurse into subdirectories
                val subdir = File(folderPath, file.name)
                if (subdir.isDirectory && !subdir.canReadEntry()) {
                    scanFolderRecursive(subdir.absolutePath, results)
                }
            }
        }
    }

    private fun buildVideoItem(file: File): VideoItem {
        val stat = file.statSync()

        return VideoItem(
            id = hashCode(file.path),
            path = file.absolutePath,
            title = extractTitle(file.name),
            duration = getVideoDuration(file.absolutePath),
            fileSize = stat.size,
            width = getFileDimensions(file.absolutePath)?.first ?: -1,
            height = getFileDimensions(file.absolutePath)?.second ?: -1,
            fileModifiedTime = stat.mtimeNs / 1_000_000,
            isExternalStorageContent = true,
            folderPath = file.parent?.let { normalizePath(it) } ?: "",
            filename = file.name
        )
    }

    private fun extractTitle(filename: String): String {
        val nameWithoutExt = filename.substringBeforeLast(".")

        // Try to parse common patterns
        return when {
            nameWithoutExt.contains("ep ") -> {
                regexReplace(nameWithoutExt) { match, _ ->
                    if ("ep".equals(match.value, ignoreCase = true)) {
                        match.groupValues[2]
                    } else {
                        match.value
                    }
                }
            }
            nameWithoutExt.contains("[") -> {
                // Format: Name[Episode 1]
                nameWithoutExt.substringAfterLast("]")
            }
            else -> filename
        }
    }

    private fun regexReplace(input: String, handler: (MatchResult, MatchResult.Regex) -> String): String {
        return input.replace(Regex("\\s+([0-9]+).*"), "\\$handler($it, $it)")
    }

    private fun normalizePath(path: String): String {
        return if (path == EXTERNAL_STORAGE_PATH || path.endsWith("/Android")) {
            "" // Don't show these as top-level folders
        } else {
            path
        }
    }

    private fun hashCode(value: String): String {
        var h = 0.toLong()
        value.forEach {
            h = 31L * h + it.code
        }
        return formatHashCode(h)
    }

    private fun formatHashCode(h: Long): String {
        return String.format("%08x", abs(h.toInt()))
    }

    private fun sortByFilename(list: List<VideoItem>): List<VideoItem> {
        return list.sortedWith(compareBy(
            { naturalSort(it.filename, "") },
            { it.folderPath },
            { it.fileModifiedTime desc }
        ))
    }

    private fun naturalSort(a: String, b: String): Int {
        val partsA = a.split("\\D+".toRegex())
        val partsB = b.split("\\D+".toRegex())

        return when {
            partsA.size != partsB.size -> partsA.size.compareTo(partsB.size)
            else -> partsA.zip(partsB).mapIndexed { index, pair ->
                if (!pair.first.isDigit() && !pair.second.isDigit()) {
                    pair.first.compare(pair.second)
                } else {
                    pair.first.toIntOrNull()?.compareTo(pair.second.toIntOrNull()) ?: 0
                }
            }.fold(0) { acc, diff -> if (diff != 0) diff else acc }
        }
    }

    /**
     * Check if a location is in allowed content folders
     */
    private fun canReadEntry(directory: File): Boolean {
        val normalized = directory.normalize()

        return !normalized.contains("DCIM") && // Allow photos
               !normalized.contains("Pictures") && // Allow pictures
               !normalized.contains("Movies") && // Allow movies
               !normalized.contains("Download") && // Allow downloads
               !normalized.startsWith("/sdcard/")
    }

    /**
     * Get video dimensions without decoding
     */
    private fun getFileDimensions(filePath: String): Pair<Int, Int>? {
        return try {
            FileInputStream(filePath).use { stream ->
                ExifInterface(stream).attributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0) to
                        ExifInterface(stream).attributeInt(ExifInterface.TAG_IMAGE_HEIGHT, 0)
            }
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Estimate video duration without transcoding
     */
    private fun getVideoDuration(filePath: String): Long {
        return try {
            FileInputStream(filePath).use { stream ->
                var size = stream.available().toLong() * 1000

                // Rough estimate based on bitrate (6 Mbps = 750KB/s typical for SD)
                (size * 1000 / 8000000).coerceAtLeast(1000)
            }
        } catch (e: Exception) {
            -1L
        }
    }

    private fun updateKnownFolders() {
        val storageDir = Environment.getExternalStorageDirectory()

        listOf(
            storageDir,
            File(storageDir, "Download"),
            File(storageDir, "Movies"),
            File(storageDir, "DCIM"),
            File(storageDir, "Pictures"),
            File(storageDir, "Documents"),
            File(storageDir, "Music"),
            File(storageDir, "TV Shows"),
            File(storageDir, "Shows"),
            "/storage/emulated/0/Android/media/"
        ).forEach { folder ->
            if (Folder.isValid(folder)) {
                knownFolders.add(normalizePath(folder.absolutePath))
            }
        }
    }

    class Folder {
        companion object {
            fun isValid(folder: File?): Boolean {
                return folder?.exists() == true && folder.isDirectory
            }
        }
    }
}

fun normalizePath(path: String): String {
    return path.trimEnd('/').replace('\\', '/')
}
